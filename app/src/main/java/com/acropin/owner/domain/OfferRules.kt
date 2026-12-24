package com.acropin.owner.domain

import com.acropin.owner.data.model.DiscountConfigValidationResult
import com.acropin.owner.data.model.OfferDraft
import com.acropin.owner.data.model.OfferValidationHelper
import com.acropin.owner.data.model.RestaurantOffer

/**
 * Domain facade for restaurant offers, promo code formatting, and currency-aware validation.
 * Supported store currencies are strictly INR (₹) and USD ($).
 */
object OfferRules {
    val supportedCurrencies: List<String> = listOf("INR", "USD")
    val supportedLanguages: List<String> = listOf("en", "hi")

    fun normalizeCode(raw: String): String = OfferValidationHelper.normalizeCode(raw)

    fun validateDrafts(
        drafts: List<OfferDraft>,
        welcomeLoyaltyPointsText: String,
        googleReviewUrl: String,
        currencySymbol: String = "₹"
    ): DiscountConfigValidationResult = OfferValidationHelper.validateDrafts(
        drafts = drafts,
        welcomeLoyaltyPointsText = welcomeLoyaltyPointsText,
        googleReviewUrl = googleReviewUrl,
        currencySymbol = currencySymbol
    )

    fun validateOffers(
        offers: List<RestaurantOffer>,
        welcomeLoyaltyPoints: Int,
        googleReviewUrl: String,
        currencySymbol: String = "₹"
    ): DiscountConfigValidationResult = OfferValidationHelper.validateOffers(
        offers = offers,
        welcomeLoyaltyPoints = welcomeLoyaltyPoints,
        googleReviewUrl = googleReviewUrl,
        currencySymbol = currencySymbol
    )
}
