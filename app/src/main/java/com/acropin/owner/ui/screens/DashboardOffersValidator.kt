package com.acropin.owner.ui.screens

import com.acropin.owner.data.model.OfferDiscountType
import java.util.Locale

data class OfferDraft(
    val id: String,
    val title: String = "",
    val code: String = "",
    val type: OfferDiscountType = OfferDiscountType.PERCENTAGE,
    val valueText: String = "10",
    val minSubtotalText: String = "",
    val memberOnly: Boolean = false,
    val description: String = "",
    val enabled: Boolean = true
)

data class OfferCardErrors(
    val codeError: String? = null,
    val valueError: String? = null,
    val minSubtotalError: String? = null
) {
    val isValid: Boolean
        get() = codeError == null && valueError == null && minSubtotalError == null
}

data class OffersFormValidation(
    val cardErrors: Map<String, OfferCardErrors> = emptyMap(),
    val welcomePointsError: String? = null,
    val reviewUrlError: String? = null
) {
    val isValid: Boolean
        get() = cardErrors.values.all { it.isValid } &&
            welcomePointsError == null &&
            reviewUrlError == null
}

object DashboardOffersValidator {

    private val CODE_PATTERN = Regex("^[A-Z0-9_-]{2,24}$")

    fun normalizeCodeInput(raw: String): String =
        raw.trim().uppercase(Locale.US)

    fun formatGuestPreview(draft: OfferDraft): String {
        val code = normalizeCodeInput(draft.code).ifEmpty { "OFFER" }
        val amount = draft.valueText.trim().toDoubleOrNull() ?: 0.0
        val amountDisplay = if (amount % 1.0 == 0.0) amount.toInt().toString() else amount.toString()
        val discountPhrase = if (draft.type == OfferDiscountType.PERCENTAGE) {
            "$amountDisplay% off"
        } else {
            "₹$amountDisplay off"
        }
        val minVal = draft.minSubtotalText.trim().toDoubleOrNull() ?: 0.0
        val minClause = if (minVal > 0.0) {
            val minDisplay = if (minVal % 1.0 == 0.0) minVal.toInt().toString() else minVal.toString()
            "on bills above ₹$minDisplay"
        } else {
            "on every order"
        }
        return "Guests will see: $code, $discountPhrase $minClause"
    }

    fun validate(
        drafts: List<OfferDraft>,
        welcomePointsText: String,
        reviewUrl: String
    ): OffersFormValidation {
        val enabledCodes = drafts
            .filter { it.enabled }
            .map { normalizeCodeInput(it.code) }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()

        val cardErrors = linkedMapOf<String, OfferCardErrors>()
        for (draft in drafts) {
            val code = normalizeCodeInput(draft.code)
            val codeErr = when {
                draft.enabled && code.isEmpty() -> "Enter an offer code to turn this offer on."
                code.isNotEmpty() && !CODE_PATTERN.matches(code) -> "Use 2-24 characters (A-Z, 0-9, _ or -)."
                draft.enabled && (enabledCodes[code] ?: 0) > 1 -> "Another active offer already uses this code."
                else -> null
            }
            val parsedValue = draft.valueText.trim().toDoubleOrNull()
            val valueErr = when {
                draft.enabled && (parsedValue == null || parsedValue <= 0.0) -> "Enter a discount above 0."
                parsedValue != null && draft.type == OfferDiscountType.PERCENTAGE && parsedValue > 90.0 -> "Percent discount must be 1 to 90."
                parsedValue != null && draft.type == OfferDiscountType.FLAT_AMOUNT && parsedValue < 1.0 -> "Fixed discount must be at least ₹1."
                else -> null
            }
            val parsedMin = draft.minSubtotalText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
            val minErr = if (draft.minSubtotalText.isNotBlank() && (parsedMin == null || parsedMin < 0.0)) {
                "Enter a valid bill amount or leave empty."
            } else {
                null
            }
            cardErrors[draft.id] = OfferCardErrors(codeErr, valueErr, minErr)
        }

        val pts = welcomePointsText.trim().ifEmpty { "0" }.toIntOrNull()
        val ptsErr = if (pts == null || pts < 0 || pts > 5000) {
            "Welcome points must be between 0 and 5000."
        } else {
            null
        }

        val trimmedUrl = reviewUrl.trim()
        val urlErr = if (trimmedUrl.isNotEmpty() && !trimmedUrl.startsWith("https://", ignoreCase = true) && !trimmedUrl.startsWith("http://", ignoreCase = true)) {
            "Enter a valid link starting with https://"
        } else {
            null
        }

        return OffersFormValidation(cardErrors, ptsErr, urlErr)
    }
}
