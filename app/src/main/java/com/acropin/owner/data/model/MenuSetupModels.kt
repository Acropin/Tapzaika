package com.acropin.owner.data.model

import kotlin.math.ceil
import kotlin.math.roundToLong

enum class MenuSetupPlanChoice {
    FREE,
    PREMIUM
}

enum class MenuDietaryType(val csvValue: String, val displayLabel: String) {
    VEG("veg", "Veg"),
    NON_VEG("non-veg", "Non-Veg"),
    EGG("egg", "Egg"),
    VEGAN("vegan", "Vegan"),
    UNKNOWN("unknown", "Unknown");

    fun toIsVegFlag(): Boolean = this == VEG || this == VEGAN || this == UNKNOWN

    fun conflictsWith(other: MenuDietaryType): Boolean {
        if (this == UNKNOWN || other == UNKNOWN) return false
        if (this == other) return false
        return when {
            (this == VEG || this == VEGAN) && (other == NON_VEG || other == EGG) -> true
            (other == VEG || other == VEGAN) && (this == NON_VEG || this == EGG) -> true
            this == VEGAN && other == VEG -> false
            this == EGG && other == NON_VEG -> true
            this == NON_VEG && other == EGG -> true
            else -> false
        }
    }

    companion object {
        fun fromRaw(raw: String?): MenuDietaryType {
            val v = raw?.trim()?.lowercase()?.replace("_", "-")?.replace(" ", "-") ?: return UNKNOWN
            return when (v) {
                "veg", "vegetarian", "pure-veg", "v" -> VEG
                "non-veg", "nonveg", "non-vegetarian", "meat", "chicken", "mutton", "fish", "seafood", "nv" -> NON_VEG
                "egg", "eggetarian", "contains-egg" -> EGG
                "vegan", "plant-based" -> VEGAN
                "", "unknown", "n/a", "-" -> UNKNOWN
                else -> UNKNOWN
            }
        }
    }
}

enum class ImageMatchStatus(val label: String) {
    MANUAL("Your photo"),
    EXACT_CANONICAL("Matched (canonical)"),
    EXACT_NORMALIZED("Matched (exact)"),
    VERIFIED_ALIAS("Matched (alias)"),
    HIGH_CONFIDENCE("Matched (high conf.)"),
    IMAGE_REQUESTED("Image requested"),
    UNMATCHED("No image yet")
}

data class ImportedMenuRow(
    val localId: String,
    val category: String,
    val itemName: String,
    val variant: String = "Regular",
    val price: Double? = null,
    val dietaryType: MenuDietaryType = MenuDietaryType.UNKNOWN,
    val description: String = "",
    val imageUrl: String = "",
    val imageMatchStatus: ImageMatchStatus = ImageMatchStatus.UNMATCHED,
    val hasManualImage: Boolean = false,
    val isAvailable: Boolean = true,
    val isDuplicate: Boolean = false,
    val validationIssue: String? = null,
    val includeOnPublish: Boolean = true
) {
    val displayName: String
        get() {
            val cleanVariant = variant.trim()
            return if (cleanVariant.isBlank() || cleanVariant.equals("Regular", ignoreCase = true)) {
                itemName.trim()
            } else {
                "${itemName.trim()} ($cleanVariant)"
            }
        }

    val needsPriceReview: Boolean
        get() = price == null || !price.isFinite() || price <= 0.0

    fun toMenuItem(): MenuItem = MenuItem(
        id = "",
        name = displayName,
        description = description.trim(),
        price = price ?: 0.0,
        category = category.trim().ifBlank { "Other" },
        isAvailable = isAvailable,
        imageUrl = imageUrl.trim(),
        isVeg = dietaryType.toIsVegFlag(),
        prepTimeMinutes = 15
    )
}

data class MenuImportReport(
    val rows: List<ImportedMenuRow>,
    val duplicatesSkipped: Int = 0,
    val invalidRowsSkipped: Int = 0,
    val sourceFormat: String = "CSV"
) {
    val activeRows: List<ImportedMenuRow>
        get() = rows.filter { it.includeOnPublish && !it.isDuplicate }

    val totalMenuItems: Int
        get() = activeRows.size

    val categoriesDetected: Int
        get() = activeRows.map { it.category.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().size

    val pricesRequiringReview: Int
        get() = activeRows.count { it.needsPriceReview }

    val imagesMatched: Int
        get() = activeRows.count { it.imageUrl.isNotBlank() }

    val imagesUnavailable: Int
        get() = activeRows.count { it.imageUrl.isBlank() }

    val missingImageDishNames: List<String>
        get() = activeRows
            .filter { it.imageUrl.isBlank() }
            .map { it.itemName.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
}

/**
 * Integer-paise billing rules for the Acropin Menu Setup & Food Image plans.
 * ₹1 = 100 paise, ₹99 = 9900 paise.
 * Final payable amounts must always be computed and verified server-side.
 */
object MenuBillingCalculator {
    const val FREE_MONTHLY_PAISE: Long = 0L
    const val PREMIUM_MONTHLY_SUBSCRIPTION_PAISE: Long = 9_900L
    const val PHOTO_PROCESSING_PAISE_PER_SUCCESS: Long = 100L
    const val FOOD_LIBRARY_PORTAL_URL: String = "https://food-img.acropin.com"

    fun formatInrFromPaise(paise: Long): String {
        val safePaise = paise.coerceAtLeast(0L)
        val rupees = safePaise / 100L
        val remainder = safePaise % 100L
        return if (remainder == 0L) "₹$rupees" else "₹$rupees.${remainder.toString().padStart(2, '0')}"
    }

    fun rupeesToPaise(rupees: Double): Long = (rupees * 100.0).roundToLong()

    fun processingCostPaise(successfulPhotoCount: Int): Long =
        successfulPhotoCount.coerceAtLeast(0).toLong() * PHOTO_PROCESSING_PAISE_PER_SUCCESS

    fun initialTotalPaise(
        successfulPhotoCount: Int,
        isSubscriptionActive: Boolean
    ): Long {
        val subscription = if (isSubscriptionActive) 0L else PREMIUM_MONTHLY_SUBSCRIPTION_PAISE
        return subscription + processingCostPaise(successfulPhotoCount)
    }

    fun monthlyRenewalPaise(
        newSuccessfulPhotoCount: Int = 0
    ): Long = PREMIUM_MONTHLY_SUBSCRIPTION_PAISE + processingCostPaise(newSuccessfulPhotoCount)

    /**
     * Compute payable processing paise across tracked jobs while guarding against:
     * - Unfinished or failed jobs (never billed)
     * - Already-paid jobs (never double-billed)
     * - Duplicate job IDs / retry entries (billed at most once per unique job ID)
     */
    fun billableProcessingPaiseForJobs(jobs: List<PhotoJobBillingEntry>): Long {
        val uniqueCompletedUnpaid = jobs
            .filter { it.status == PhotoProcessingStatus.COMPLETED && !it.isPaid && !it.isAutomaticRetry }
            .distinctBy { it.jobId }
        return processingCostPaise(uniqueCompletedUnpaid.size)
    }

    fun estimateRemainingMinutesRange(
        remainingJobs: Int,
        observedSecondsPerJob: Int,
        concurrency: Int = 2
    ): Pair<Int, Int> {
        if (remainingJobs <= 0) return 0 to 0
        val effectiveConcurrency = concurrency.coerceAtLeast(1)
        val safeSeconds = observedSecondsPerJob.coerceIn(5, 180)
        val baseSeconds = (remainingJobs.toDouble() / effectiveConcurrency) * safeSeconds
        val minMinutes = ceil((baseSeconds * 0.8) / 60.0).toInt().coerceAtLeast(1)
        val maxMinutes = ceil((baseSeconds * 1.35) / 60.0).toInt().coerceAtLeast(minMinutes)
        return minMinutes to maxMinutes
    }
}

enum class PhotoProcessingStatus(val label: String) {
    UPLOADED("Uploaded"),
    QUEUED("Queued"),
    PROCESSING("Processing"),
    QUALITY_CHECK("Quality Check"),
    COMPLETED("Completed"),
    FAILED("Failed");

    val isTerminal: Boolean get() = this == COMPLETED || this == FAILED

    companion object {
        fun fromRaw(raw: String): PhotoProcessingStatus = when (raw.trim().lowercase()) {
            "uploaded" -> UPLOADED
            "queued" -> QUEUED
            "processing" -> PROCESSING
            "quality check", "quality_check" -> QUALITY_CHECK
            "completed", "done", "succeeded" -> COMPLETED
            "failed", "error" -> FAILED
            else -> QUEUED
        }
    }
}

data class PhotoJobBillingEntry(
    val jobId: String,
    val dishId: String,
    val status: PhotoProcessingStatus,
    val isPaid: Boolean = false,
    val isAutomaticRetry: Boolean = false
)

data class PhotoQueueSummary(
    val total: Int,
    val completed: Int,
    val processing: Int,
    val failed: Int,
    val remaining: Int,
    val progressFraction: Float,
    val currentCostPaise: Long,
    val estimatedMinMinutes: Int,
    val estimatedMaxMinutes: Int
) {
    companion object {
        fun fromJobs(
            jobs: List<PhotoJobBillingEntry>,
            observedSecondsPerJob: Int = 12,
            concurrency: Int = 2
        ): PhotoQueueSummary {
            val unique = jobs.distinctBy { it.jobId }
            val total = unique.size
            val completed = unique.count { it.status == PhotoProcessingStatus.COMPLETED }
            val failed = unique.count { it.status == PhotoProcessingStatus.FAILED }
            val processing = unique.count {
                it.status == PhotoProcessingStatus.PROCESSING || it.status == PhotoProcessingStatus.QUALITY_CHECK
            }
            val remaining = unique.count { !it.status.isTerminal }
            val fraction = if (total == 0) 0f else (completed + failed).toFloat() / total.toFloat()
            val costPaise = MenuBillingCalculator.billableProcessingPaiseForJobs(unique)
            val (minM, maxM) = MenuBillingCalculator.estimateRemainingMinutesRange(remaining, observedSecondsPerJob, concurrency)
            return PhotoQueueSummary(
                total = total,
                completed = completed,
                processing = processing,
                failed = failed,
                remaining = remaining,
                progressFraction = fraction.coerceIn(0f, 1f),
                currentCostPaise = costPaise,
                estimatedMinMinutes = minM,
                estimatedMaxMinutes = maxM
            )
        }
    }
}

/**
 * Customer QR menu image priority and subscription expiration fallback policy.
 * Private restaurant photos are preserved during retention — never deleted on expiry.
 */
object MenuImageEntitlementPolicy {
    enum class ImageSource {
        PAID_RESTAURANT_PHOTO,
        OWNER_SELECTED_LIBRARY_PHOTO,
        AUTO_MATCHED_LIBRARY_PHOTO,
        THEME_PLACEHOLDER
    }

    data class ResolvedMenuImage(val url: String?, val source: ImageSource)

    fun resolveForCustomerMenu(
        isPremiumActive: Boolean,
        paidRestaurantPhotoUrl: String?,
        ownerSelectedLibraryPhotoUrl: String?,
        autoMatchedLibraryPhotoUrl: String?
    ): ResolvedMenuImage {
        if (isPremiumActive && !paidRestaurantPhotoUrl.isNullOrBlank()) {
            return ResolvedMenuImage(paidRestaurantPhotoUrl, ImageSource.PAID_RESTAURANT_PHOTO)
        }
        if (!ownerSelectedLibraryPhotoUrl.isNullOrBlank()) {
            return ResolvedMenuImage(ownerSelectedLibraryPhotoUrl, ImageSource.OWNER_SELECTED_LIBRARY_PHOTO)
        }
        if (!autoMatchedLibraryPhotoUrl.isNullOrBlank()) {
            return ResolvedMenuImage(autoMatchedLibraryPhotoUrl, ImageSource.AUTO_MATCHED_LIBRARY_PHOTO)
        }
        return ResolvedMenuImage(null, ImageSource.THEME_PLACEHOLDER)
    }
}

val MENU_EXTRACTION_CSV_PROMPT: String = """
You are a professional restaurant menu data extraction assistant.

I am uploading photographs, screenshots or PDF files of my restaurant
menu.

Carefully inspect every page and extract all available menu items
and their exact current selling prices.

Return the result as clean UTF-8 CSV data that I can directly import
into my restaurant management application.

Use exactly these column headers:

category,item_name,variant,price,dietary_type

Instructions:

1. Extract every visible menu item.
2. Preserve the original dish name and spelling.
3. Preserve the exact selling price shown on the menu.
4. Preserve the original category.
5. If an item has different sizes or portions, create separate rows
   for each variant.
6. Keep price as a numeric value without currency symbols or commas.
7. Use veg, non-veg, egg, vegan or unknown for dietary_type.
8. Never guess dietary information.
9. Never invent missing menu items or prices.
10. Never generate descriptions, images or promotional text.
11. Remove exact duplicate rows.
12. Preserve different legitimate variants of the same dish.
13. If a price is unreadable, leave it empty for manual verification.
14. Follow standard CSV escaping for names containing commas or quotes.
15. Exclude restaurant addresses, contact details, taxes, advertisements
    and unrelated text.
16. Return only the CSV content without explanations or Markdown fences.
17. If supported, also provide a downloadable CSV file.

Example:

category,item_name,variant,price,dietary_type
Starter,Paneer Tikka,Regular,220,veg
Main Course,Dal Fry,Regular,160,veg
Main Course,Butter Chicken,Half,280,non-veg
Main Course,Butter Chicken,Full,480,non-veg
Beverages,Masala Chai,Regular,40,veg
""".trimIndent()

internal fun String.dishImage(): String =
    trim().takeUnless { it.substringBefore('?').substringBefore('#').endsWith("/pwa-192x192.png") }.orEmpty()
