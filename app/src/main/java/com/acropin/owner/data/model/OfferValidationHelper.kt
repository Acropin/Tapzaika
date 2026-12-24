package com.acropin.owner.data.model

import java.net.URI
import java.util.Locale

data class OfferDraft(
    val id: String,
    val title: String = "",
    val code: String = "",
    val discountType: OfferDiscountType = OfferDiscountType.PERCENTAGE,
    val discountValueText: String = "10",
    val minSubtotalText: String = "",
    val memberOnly: Boolean = false,
    val description: String = "",
    val enabled: Boolean = true,
    // Preserved local-only fields not supported by backend DTOs:
    val autoApply: Boolean = false,
    val maxDiscountCap: Double = 0.0
) {
    fun toRestaurantOfferOrNull(): RestaurantOffer? {
        val cleanCode = OfferValidationHelper.normalizeCode(code)
        val parsedValue = discountValueText.trim().toDoubleOrNull() ?: 0.0
        val parsedMin = minSubtotalText.trim().toDoubleOrNull() ?: 0.0
        return RestaurantOffer(
            id = id,
            title = title.trim(),
            promoCode = cleanCode,
            discountType = discountType,
            discountValue = parsedValue,
            minOrderAmount = parsedMin.coerceAtLeast(0.0),
            maxDiscountCap = maxDiscountCap.coerceAtLeast(0.0),
            isActive = enabled,
            autoApply = autoApply,
            description = description.trim(),
            memberOnly = memberOnly
        )
    }

    companion object {
        fun fromRestaurantOffer(offer: RestaurantOffer): OfferDraft = OfferDraft(
            id = offer.id,
            title = offer.title,
            code = OfferValidationHelper.normalizeCode(offer.promoCode),
            discountType = offer.discountType,
            discountValueText = if (!offer.isActive && offer.discountValue <= 0.0) {
                ""
            } else {
                OfferValidationHelper.formatNumber(offer.discountValue)
            },
            minSubtotalText = if (offer.minOrderAmount > 0.0) {
                OfferValidationHelper.formatNumber(offer.minOrderAmount)
            } else {
                ""
            },
            memberOnly = offer.memberOnly,
            description = offer.description,
            enabled = offer.isActive,
            autoApply = offer.autoApply,
            maxDiscountCap = offer.maxDiscountCap
        )
    }
}

data class OfferFieldValidation(
    val codeError: String? = null,
    val valueError: String? = null,
    val minSubtotalError: String? = null
) {
    val hasError: Boolean
        get() = codeError != null || valueError != null || minSubtotalError != null
}

data class DiscountConfigValidationResult(
    val offerErrors: Map<String, OfferFieldValidation> = emptyMap(),
    val welcomePointsError: String? = null,
    val googleReviewUrlError: String? = null
) {
    val isValid: Boolean
        get() = offerErrors.values.none { it.hasError } &&
            welcomePointsError == null &&
            googleReviewUrlError == null

    val firstErrorMessage: String?
        get() {
            offerErrors.values.forEach { err ->
                err.codeError?.let { return it }
                err.valueError?.let { return it }
                err.minSubtotalError?.let { return it }
            }
            return welcomePointsError ?: googleReviewUrlError
        }
}

object OfferValidationHelper {

    private val VALID_CODE_REGEX = Regex("^[A-Z0-9_-]{2,24}$")

    /** Trims surrounding whitespace and uppercases; never silently strips invalid characters. */
    fun normalizeCode(raw: String): String =
        raw.trim().uppercase(Locale.US)

    fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    fun formatDiscountPhrase(
        discountType: OfferDiscountType,
        discountValue: Double,
        currencySymbol: String = "₹"
    ): String {
        val number = formatNumber(discountValue.coerceAtLeast(0.0))
        return if (discountType == OfferDiscountType.PERCENTAGE) {
            "$number% off"
        } else {
            "$currencySymbol$number off"
        }
    }

    fun formatAtAGlanceSummary(
        code: String,
        discountType: OfferDiscountType,
        discountValueText: String,
        currencySymbol: String = "₹"
    ): String {
        val cleanCode = normalizeCode(code).ifEmpty { "NEW OFFER" }
        val parsedValue = discountValueText.trim().toDoubleOrNull()
        val discountLabel = if (parsedValue != null && parsedValue > 0.0) {
            formatDiscountPhrase(discountType, parsedValue, currencySymbol)
        } else if (discountType == OfferDiscountType.PERCENTAGE) {
            "0% off"
        } else {
            "${currencySymbol}0 off"
        }
        return "$cleanCode, $discountLabel"
    }

    fun formatGuestPreview(
        draft: OfferDraft,
        currencySymbol: String = "₹"
    ): String {
        val cleanCode = normalizeCode(draft.code).ifEmpty { "YOURCODE" }
        val parsedValue = draft.discountValueText.trim().toDoubleOrNull() ?: 0.0
        val discountText = formatDiscountPhrase(draft.discountType, parsedValue, currencySymbol)
        val parsedMin = draft.minSubtotalText.trim().toDoubleOrNull() ?: 0.0
        val billClause = if (parsedMin > 0.0) {
            "on bills above $currencySymbol${formatNumber(parsedMin)}"
        } else {
            "on every order"
        }
        val memberSuffix = if (draft.memberOnly) " · Google sign-in only" else ""
        return "Guests will see: $cleanCode, $discountText $billClause$memberSuffix"
    }

    fun validateDrafts(
        drafts: List<OfferDraft>,
        welcomeLoyaltyPointsText: String,
        googleReviewUrl: String,
        currencySymbol: String = "₹"
    ): DiscountConfigValidationResult {
        val activeCodeCounts = drafts
            .filter { it.enabled }
            .map { normalizeCode(it.code) }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()

        val offerErrors = linkedMapOf<String, OfferFieldValidation>()
        for (draft in drafts) {
            val cleanCode = normalizeCode(draft.code)
            val codeError = validateCode(
                cleanCode = cleanCode,
                enabled = draft.enabled,
                isDuplicateActive = draft.enabled && (activeCodeCounts[cleanCode] ?: 0) > 1
            )
            val valueError = validateValue(
                discountType = draft.discountType,
                rawValue = draft.discountValueText,
                enabled = draft.enabled,
                currencySymbol = currencySymbol
            )
            val minSubtotalError = validateMinSubtotal(draft.minSubtotalText)
            offerErrors[draft.id] = OfferFieldValidation(
                codeError = codeError,
                valueError = valueError,
                minSubtotalError = minSubtotalError
            )
        }

        val welcomePointsError = validateWelcomePoints(welcomeLoyaltyPointsText)
        val googleReviewUrlError = validateGoogleReviewUrl(googleReviewUrl)
        return DiscountConfigValidationResult(
            offerErrors = offerErrors,
            welcomePointsError = welcomePointsError,
            googleReviewUrlError = googleReviewUrlError
        )
    }

    fun validateOffers(
        offers: List<RestaurantOffer>,
        welcomeLoyaltyPoints: Int,
        googleReviewUrl: String,
        currencySymbol: String = "₹"
    ): DiscountConfigValidationResult {
        return validateDrafts(
            drafts = offers.map { OfferDraft.fromRestaurantOffer(it) },
            welcomeLoyaltyPointsText = welcomeLoyaltyPoints.toString(),
            googleReviewUrl = googleReviewUrl,
            currencySymbol = currencySymbol
        )
    }

    fun validateSingleDraft(
        draft: OfferDraft,
        otherDrafts: List<OfferDraft>,
        currencySymbol: String = "₹"
    ): OfferFieldValidation {
        val result = validateDrafts(
            drafts = listOf(draft) + otherDrafts.filterNot { it.id == draft.id },
            welcomeLoyaltyPointsText = "0",
            googleReviewUrl = "",
            currencySymbol = currencySymbol
        )
        return result.offerErrors[draft.id] ?: OfferFieldValidation()
    }

    private fun validateCode(
        cleanCode: String,
        enabled: Boolean,
        isDuplicateActive: Boolean
    ): String? {
        if (cleanCode.isEmpty()) {
            return if (enabled) "Enter an offer code for this active offer." else null
        }
        if (cleanCode.length < 2) {
            return "Use at least 2 characters for the offer code."
        }
        if (cleanCode.length > 24) {
            return "Offer code cannot be longer than 24 characters."
        }
        if (!VALID_CODE_REGEX.matches(cleanCode)) {
            return "Use only capital letters (A–Z), numbers (0–9), _ or -."
        }
        if (isDuplicateActive) {
            return "Another active offer already uses $cleanCode. Turn one off or change the code."
        }
        return null
    }

    private fun validateValue(
        discountType: OfferDiscountType,
        rawValue: String,
        enabled: Boolean,
        currencySymbol: String
    ): String? {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            return if (enabled) "Enter a discount amount above 0." else null
        }
        val parsed = trimmed.toDoubleOrNull()
            ?: return "Enter a valid number for the discount."
        if (parsed <= 0.0) {
            return if (enabled) "Discount must be greater than 0." else null
        }
        return when (discountType) {
            OfferDiscountType.PERCENTAGE -> when {
                parsed < 1.0 -> "Percent discount must be at least 1%."
                parsed > 90.0 -> "Percent discount cannot be more than 90%."
                else -> null
            }
            OfferDiscountType.FLAT_AMOUNT -> when {
                parsed < 1.0 -> "Fixed discount must be at least ${currencySymbol}1."
                else -> null
            }
        }
    }

    private fun validateMinSubtotal(rawMin: String): String? {
        val trimmed = rawMin.trim()
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.toDoubleOrNull()
            ?: return "Enter a valid bill amount or leave empty."
        if (parsed < 0.0) {
            return "Minimum bill amount cannot be less than 0."
        }
        return null
    }

    fun validateWelcomePoints(rawPoints: String): String? {
        val trimmed = rawPoints.trim()
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.toIntOrNull()
            ?: return "Enter a whole number between 0 and 5000."
        if (parsed !in 0..5000) {
            return "Welcome points must be between 0 and 5000."
        }
        return null
    }

    fun validateGoogleReviewUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val parsed = runCatching { URI.create(trimmed) }.getOrNull()
            ?: return "Enter a valid link starting with https://"
        val scheme = parsed.scheme?.lowercase(Locale.US).orEmpty()
        if (scheme != "https" || parsed.host.isNullOrBlank()) {
            return "Enter a valid link starting with https://"
        }
        return null
    }
}
