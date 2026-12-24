package com.acropin.owner

import com.acropin.owner.data.importer.StructuredMenuImporter
import com.acropin.owner.data.model.ImageMatchStatus
import com.acropin.owner.data.model.ImportedMenuRow
import com.acropin.owner.data.model.MENU_EXTRACTION_CSV_PROMPT
import com.acropin.owner.data.model.MenuBillingCalculator
import com.acropin.owner.data.model.MenuDietaryType
import com.acropin.owner.data.model.MenuImageEntitlementPolicy
import com.acropin.owner.data.model.PhotoJobBillingEntry
import com.acropin.owner.data.model.PhotoProcessingStatus
import com.acropin.owner.data.model.PhotoQueueSummary
import com.acropin.owner.data.remote.FoodImageLibrary
import com.acropin.owner.data.remote.LibraryPhoto
import com.acropin.owner.data.remote.MenuPortalLinks
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuSetupAndBillingTest {

    @Test
    fun extractionPromptContainsExactRequiredHeadersAndRules() {
        assertTrue(MENU_EXTRACTION_CSV_PROMPT.contains("category,item_name,variant,price,dietary_type"))
        assertTrue(MENU_EXTRACTION_CSV_PROMPT.contains("Paneer Tikka"))
        assertTrue(MENU_EXTRACTION_CSV_PROMPT.contains("Butter Chicken,Half,280,non-veg"))
        assertTrue(MENU_EXTRACTION_CSV_PROMPT.contains("Butter Chicken,Full,480,non-veg"))
    }

    @Test
    fun csvImportHandlesQuotesDuplicatesVariantsAndMissingPrices() {
        val csv = """
            category,item_name,variant,price,dietary_type
            Starter,"Paneer, Tikka",Regular,₹220,veg
            Starter,"Paneer, Tikka",Regular,₹220,veg
            Main Course,Butter Chicken,Half,280,non-veg
            Main Course,Butter Chicken,Full,480,non-veg
            Main Course,Dal Fry,Regular,,veg
            category,item_name,variant,price,dietary_type
            Beverages,Masala Chai,Regular,"1,040",veg
            Dessert, ,Regular,90,veg
        """.trimIndent()

        val report = StructuredMenuImporter.parseTextOrJson(csv, "CSV")
        assertEquals(5, report.totalMenuItems)
        assertEquals(1, report.duplicatesSkipped)
        assertEquals(1, report.invalidRowsSkipped)
        assertEquals(1, report.pricesRequiringReview)
        assertEquals(3, report.categoriesDetected)

        val dal = report.rows.first { it.itemName == "Dal Fry" }
        assertNull(dal.price)
        assertTrue(dal.needsPriceReview)

        val butterVariants = report.rows.filter { it.itemName == "Butter Chicken" }
        assertEquals(2, butterVariants.size)
        assertEquals(listOf("Half", "Full"), butterVariants.map { it.variant })

        val chai = report.rows.first { it.itemName == "Masala Chai" }
        assertEquals(1040.0, chai.price ?: 0.0, 0.001)
    }

    @Test
    fun tsvClipboardImportAndJsonFallbackWork() {
        val tsv = "Category\tItem Name\tPrice\tDietary\nStarters\tSpring Roll\tRs. 180\tveg"
        val report = StructuredMenuImporter.parseTextOrJson(tsv)
        assertEquals(1, report.totalMenuItems)
        assertEquals("Spring Roll", report.rows.single().itemName)
        assertEquals(180.0, report.rows.single().price ?: 0.0, 0.001)

        val json = """{"items":[{"name":"Gulab Jamun","price":120,"category":"Desserts","isVeg":true}]}"""
        val jsonReport = StructuredMenuImporter.parseTextOrJson(json)
        assertEquals("JSON", jsonReport.sourceFormat)
        assertEquals(1, jsonReport.totalMenuItems)
    }

    @Test
    fun xlsxImportParsesSharedStringsAndCells() {
        val xlsxBytes = buildMinimalXlsx(
            sharedStrings = listOf("category", "item_name", "variant", "price", "dietary_type", "Starter", "Veg Momos", "Regular", "veg"),
            rows = listOf(
                listOf("s" to "0", "s" to "1", "s" to "2", "s" to "3", "s" to "4"),
                listOf("s" to "5", "s" to "6", "s" to "7", "n" to "140", "s" to "8")
            )
        )
        val report = StructuredMenuImporter.parseBytes(xlsxBytes, "menu.xlsx")
        assertEquals("XLSX", report.sourceFormat)
        assertEquals(1, report.totalMenuItems)
        assertEquals("Veg Momos", report.rows.single().itemName)
        assertEquals(140.0, report.rows.single().price ?: 0.0, 0.001)
        assertEquals(MenuDietaryType.VEG, report.rows.single().dietaryType)
    }

    @Test
    fun imageMatchingPreservesManualPreventsDietaryConflictsAndReusesVariants() {
        val base = "https://food-img.acropin.com/api/images/food-assets"
        val photos = listOf(
            LibraryPhoto("Butter Chicken", "$base/butter-chicken.webp", setOf("butter chicken"), universalSlug = "butter-chicken", dietaryType = MenuDietaryType.NON_VEG),
            LibraryPhoto("Chicken Biryani", "$base/chicken-biryani.webp", setOf("chicken biryani"), dietaryType = MenuDietaryType.NON_VEG),
            LibraryPhoto("Chicken Burger", "$base/chicken-burger.webp", setOf("chicken burger"), dietaryType = MenuDietaryType.NON_VEG),
            LibraryPhoto("Plain Dosa", "$base/plain-dosa.webp", setOf("plain dosa"), dietaryType = MenuDietaryType.VEG),
            LibraryPhoto("Paneer Butter Masala", "$base/pbm.webp", setOf("paneer butter masala"), dietaryType = MenuDietaryType.VEG)
        )

        val rows = listOf(
            ImportedMenuRow("1", "Main", "Butter Chicken", "Half", 280.0, MenuDietaryType.NON_VEG),
            ImportedMenuRow("2", "Main", "Butter Chicken", "Full", 480.0, MenuDietaryType.NON_VEG),
            ImportedMenuRow("3", "Main", "Veg Biryani", "Regular", 200.0, MenuDietaryType.VEG),
            ImportedMenuRow("4", "Snacks", "Paneer Burger", "Regular", 150.0, MenuDietaryType.VEG),
            ImportedMenuRow("5", "South", "Masala Dosa", "Regular", 120.0, MenuDietaryType.VEG),
            ImportedMenuRow("6", "Main", "Paneer Makhani", "Regular", 260.0, MenuDietaryType.VEG),
            ImportedMenuRow("7", "Main", "Butter Chicken", "Custom", 300.0, MenuDietaryType.NON_VEG, imageUrl = "https://restaurant.example/own.webp", hasManualImage = true)
        )

        val matched = FoodImageLibrary.matchMenuImportRows(rows, photos).associateBy { it.localId }
        // Variants reuse same library asset
        assertEquals("$base/butter-chicken.webp", matched.getValue("1").imageUrl)
        assertEquals("$base/butter-chicken.webp", matched.getValue("2").imageUrl)
        // Dietary & style conflicts never auto-assign
        assertEquals("", matched.getValue("3").imageUrl)
        assertEquals("", matched.getValue("4").imageUrl)
        assertEquals("", matched.getValue("5").imageUrl)
        // Verified alias matches cleanly
        assertEquals("$base/pbm.webp", matched.getValue("6").imageUrl)
        assertEquals(ImageMatchStatus.VERIFIED_ALIAS, matched.getValue("6").imageMatchStatus)
        // Manual photo never overwritten
        assertEquals("https://restaurant.example/own.webp", matched.getValue("7").imageUrl)
        assertEquals(ImageMatchStatus.MANUAL, matched.getValue("7").imageMatchStatus)
    }

    @Test
    fun integerPaiseBillingRulesAndDuplicateProtection() {
        assertEquals(0L, MenuBillingCalculator.FREE_MONTHLY_PAISE)
        assertEquals(9_900L, MenuBillingCalculator.PREMIUM_MONTHLY_SUBSCRIPTION_PAISE)
        assertEquals(100L, MenuBillingCalculator.PHOTO_PROCESSING_PAISE_PER_SUCCESS)

        // Exact examples from specification
        assertEquals(10_900L, MenuBillingCalculator.initialTotalPaise(10, isSubscriptionActive = false))
        assertEquals(14_900L, MenuBillingCalculator.initialTotalPaise(50, isSubscriptionActive = false))
        assertEquals(19_900L, MenuBillingCalculator.initialTotalPaise(100, isSubscriptionActive = false))

        // Active subscription must not charge ₹99 again
        assertEquals(1_000L, MenuBillingCalculator.initialTotalPaise(10, isSubscriptionActive = true))
        // Next month renewal = ₹99 only unless new photos processed
        assertEquals(9_900L, MenuBillingCalculator.monthlyRenewalPaise(0))
        assertEquals("₹109", MenuBillingCalculator.formatInrFromPaise(10_900L))

        val jobs = listOf(
            PhotoJobBillingEntry("job-1", "d1", PhotoProcessingStatus.COMPLETED, isPaid = false),
            PhotoJobBillingEntry("job-1", "d1", PhotoProcessingStatus.COMPLETED, isPaid = false), // duplicate
            PhotoJobBillingEntry("job-2", "d2", PhotoProcessingStatus.COMPLETED, isPaid = true),  // already paid
            PhotoJobBillingEntry("job-3", "d3", PhotoProcessingStatus.FAILED, isPaid = false),    // failed
            PhotoJobBillingEntry("job-4", "d4", PhotoProcessingStatus.COMPLETED, isPaid = false, isAutomaticRetry = true),
            PhotoJobBillingEntry("job-5", "d5", PhotoProcessingStatus.PROCESSING, isPaid = false)
        )
        assertEquals(100L, MenuBillingCalculator.billableProcessingPaiseForJobs(jobs))
        val summary = PhotoQueueSummary.fromJobs(jobs, observedSecondsPerJob = 15, concurrency = 2)
        assertEquals(5, summary.total)
        assertEquals(3, summary.completed)
        assertEquals(1, summary.failed)
        assertEquals(1, summary.processing)
        assertEquals(1, summary.remaining)
    }

    @Test
    fun entitlementFallbackPreservesOrderAndPortalUrlRejectsSecrets() {
        val activePaid = MenuImageEntitlementPolicy.resolveForCustomerMenu(
            isPremiumActive = true,
            paidRestaurantPhotoUrl = "https://private/paid.webp",
            ownerSelectedLibraryPhotoUrl = "https://food-img.acropin.com/lib.webp",
            autoMatchedLibraryPhotoUrl = "https://food-img.acropin.com/auto.webp"
        )
        assertEquals(MenuImageEntitlementPolicy.ImageSource.PAID_RESTAURANT_PHOTO, activePaid.source)

        val expiredFallback = MenuImageEntitlementPolicy.resolveForCustomerMenu(
            isPremiumActive = false,
            paidRestaurantPhotoUrl = "https://private/paid.webp",
            ownerSelectedLibraryPhotoUrl = "https://food-img.acropin.com/lib.webp",
            autoMatchedLibraryPhotoUrl = "https://food-img.acropin.com/auto.webp"
        )
        assertEquals(MenuImageEntitlementPolicy.ImageSource.OWNER_SELECTED_LIBRARY_PHOTO, expiredFallback.source)

        val placeholder = MenuImageEntitlementPolicy.resolveForCustomerMenu(
            isPremiumActive = false,
            paidRestaurantPhotoUrl = null,
            ownerSelectedLibraryPhotoUrl = null,
            autoMatchedLibraryPhotoUrl = null
        )
        assertEquals(MenuImageEntitlementPolicy.ImageSource.THEME_PLACEHOLDER, placeholder.source)

        assertTrue(MenuPortalLinks.isSafePortalUrl("https://food-img.acropin.com/restaurant/demo"))
        assertFalse(MenuPortalLinks.isSafePortalUrl("https://food-img.acropin.com/restaurant/demo?token=secret123"))
        assertFalse(MenuPortalLinks.isSafePortalUrl("http://food-img.acropin.com/restaurant/demo"))
        assertFalse(MenuPortalLinks.isSafePortalUrl("https://evil.example/restaurant/demo"))

        val googleUrl = MenuPortalLinks.buildGoogleSignInUrl(
            restaurantSlug = "spice-garden",
            ownerEmail = "owner@spicegarden.in"
        )
        assertTrue(MenuPortalLinks.isSafePortalUrl(googleUrl))
        assertTrue(googleUrl.startsWith("https://food-img.acropin.com/auth/google?"))
        assertTrue(googleUrl.contains("role=owner"))
        assertTrue(googleUrl.contains("restaurant=spice-garden"))
        assertTrue(googleUrl.contains("login_hint=owner%40spicegarden.in"))
        assertTrue(googleUrl.contains("next=%2Frestaurant%2Fspice-garden"))

        val invalidEmailUrl = MenuPortalLinks.buildGoogleSignInUrl(
            restaurantSlug = "bad slug!",
            ownerEmail = "not-an-email"
        )
        assertTrue(MenuPortalLinks.isSafePortalUrl(invalidEmailUrl))
        assertFalse(invalidEmailUrl.contains("login_hint="))
        assertFalse(invalidEmailUrl.contains("restaurant="))
    }

    private fun buildMinimalXlsx(
        sharedStrings: List<String>,
        rows: List<List<Pair<String, String>>>
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            val ssXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8"?><sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
                sharedStrings.forEach { append("<si><t>$it</t></si>") }
                append("</sst>")
            }
            zip.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
            zip.write(ssXml.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8"?><worksheet><sheetData>""")
                rows.forEachIndexed { rIdx, row ->
                    append("""<row r="${rIdx + 1}">""")
                    row.forEachIndexed { cIdx, (type, value) ->
                        val colLetter = ('A' + cIdx)
                        if (type == "s") {
                            append("""<c r="$colLetter${rIdx + 1}" t="s"><v>$value</v></c>""")
                        } else {
                            append("""<c r="$colLetter${rIdx + 1}"><v>$value</v></c>""")
                        }
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zip.write(sheetXml.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }
        return baos.toByteArray()
    }
}
