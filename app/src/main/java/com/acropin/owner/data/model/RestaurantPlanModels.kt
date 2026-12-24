package com.acropin.owner.data.model

import com.acropin.owner.data.remote.RestaurantPlanOptionDto
import com.acropin.owner.data.remote.RestaurantPlanResponseDto

object PlanIds {
    const val FREE = "free"
    const val PREMIUM = "premium"
    const val CUSTOM_THEME = "custom_theme"
    const val ULTRA_PREMIUM = "ultra_premium"
}

enum class RestaurantPlanTier(val id: String, val defaultLabel: String) {
    FREE(PlanIds.FREE, "Free"),
    PREMIUM(PlanIds.PREMIUM, "Premium"),
    ULTRA_PREMIUM(PlanIds.ULTRA_PREMIUM, "Ultra Premium");

    companion object {
        fun fromRaw(raw: String?): RestaurantPlanTier {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return when {
                normalized.contains("ultra") -> ULTRA_PREMIUM
                normalized.contains("premium") || normalized == "pro" -> PREMIUM
                else -> FREE
            }
        }
    }
}

data class RestaurantPlanScopeKey(
    val serverBaseUrl: String,
    val restaurantKey: String,
    val ownerEmail: String,
    val authTokenHash: Int
)

data class RestaurantPlanOption(
    val id: String,
    val title: String,
    val priceInr: Int,
    val billingPeriodLabel: String = "month",
    val summary: String = "",
    val entitlements: List<String> = emptyList(),
    val available: Boolean = true,
    val owned: Boolean = false,
    val active: Boolean = false
) {
    val formattedPriceTag: String
        get() = when {
            id == PlanIds.FREE || priceInr <= 0 -> "₹0"
            id == PlanIds.CUSTOM_THEME || billingPeriodLabel.contains("one", ignoreCase = true) ->
                "₹$priceInr one time"
            else -> "₹$priceInr/${billingPeriodLabel.ifBlank { "month" }}"
        }
}

data class RestaurantPlanInfo(
    val restaurantKey: String,
    val tier: RestaurantPlanTier,
    val planLabel: String,
    val expiryLabel: String? = null,
    val supportsManualRenewal: Boolean = false,
    val hasCustomThemeUnlock: Boolean = false,
    val customOfferStripEnabled: Boolean = false,
    val customOfferStripText: String = "",
    val whatsappOffersEnabled: Boolean = false,
    val options: List<RestaurantPlanOption> = defaultOptionsFor(tier, hasCustomThemeUnlock)
) {
    companion object {
        fun defaultOptionsFor(
            activeTier: RestaurantPlanTier,
            hasCustomThemeUnlock: Boolean
        ): List<RestaurantPlanOption> = listOf(
            RestaurantPlanOption(
                id = PlanIds.FREE,
                title = "Free",
                priceInr = 0,
                billingPeriodLabel = "month",
                summary = "Core QR menu to get started quickly.",
                entitlements = listOf(
                    "QR menu with ads",
                    "Public stock updates in 3-hour windows"
                ),
                available = true,
                owned = activeTier == RestaurantPlanTier.FREE,
                active = activeTier == RestaurantPlanTier.FREE
            ),
            RestaurantPlanOption(
                id = PlanIds.PREMIUM,
                title = "Premium",
                priceInr = 399,
                billingPeriodLabel = "month",
                summary = "Clean ad-free dining experience with faster menu updates.",
                entitlements = listOf(
                    "Ad-free QR menu",
                    "Public stock updates in 5-minute windows"
                ),
                available = true,
                owned = activeTier == RestaurantPlanTier.PREMIUM,
                active = activeTier == RestaurantPlanTier.PREMIUM
            ),
            RestaurantPlanOption(
                id = PlanIds.CUSTOM_THEME,
                title = "Custom restaurant theme",
                priceInr = 799,
                billingPeriodLabel = "one time",
                summary = "Upload your own venue backdrop directly onto your customer QR menu.",
                entitlements = listOf(
                    "Upload a restaurant photo backdrop",
                    "Applies live on your customer QR menu",
                    "One-time unlock, independent of monthly plans"
                ),
                available = true,
                owned = hasCustomThemeUnlock || activeTier == RestaurantPlanTier.ULTRA_PREMIUM,
                active = hasCustomThemeUnlock || activeTier == RestaurantPlanTier.ULTRA_PREMIUM
            ),
            RestaurantPlanOption(
                id = PlanIds.ULTRA_PREMIUM,
                title = "Ultra Premium",
                priceInr = 1499,
                billingPeriodLabel = "month",
                summary = "Full branding, custom offer strip, and opted-in WhatsApp offers.",
                entitlements = listOf(
                    "Ad-free QR menu",
                    "Public stock updates in 5-minute windows",
                    "1 custom restaurant theme unlock",
                    "Custom offer strip",
                    "WhatsApp offers for customers who opt in"
                ),
                available = true,
                owned = activeTier == RestaurantPlanTier.ULTRA_PREMIUM,
                active = activeTier == RestaurantPlanTier.ULTRA_PREMIUM
            )
        )

        fun fromDto(
            restaurantKey: String,
            dto: RestaurantPlanResponseDto
        ): RestaurantPlanInfo {
            val nested = dto.data ?: dto.subscription
            val rawTier = dto.tier ?: dto.plan ?: dto.planId
                ?: nested?.tier ?: nested?.plan ?: nested?.planId
            val tier = RestaurantPlanTier.fromRaw(rawTier)
            val label = (dto.planLabel ?: nested?.planLabel)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: tier.defaultLabel
            val expiry = (dto.expiryLabel ?: nested?.expiryLabel ?: dto.expiresAtIso ?: nested?.expiresAtIso ?: dto.expiresAt ?: nested?.expiresAt)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val hasCustomTheme = (dto.hasCustomThemeUnlock ?: nested?.hasCustomThemeUnlock
                ?: dto.customThemeOwned ?: nested?.customThemeOwned
                ?: dto.customThemeUnlocked ?: nested?.customThemeUnlocked) == true
                || tier == RestaurantPlanTier.ULTRA_PREMIUM
            val canRenew = (dto.canRenewManually ?: nested?.canRenewManually
                ?: dto.manualRenewalAvailable ?: nested?.manualRenewalAvailable) == true
                && tier != RestaurantPlanTier.FREE
            val stripEnabled = (dto.customOfferStripEnabled ?: nested?.customOfferStripEnabled
                ?: dto.offerStripEnabled ?: nested?.offerStripEnabled) == true
            val stripText = (dto.customOfferStripText ?: nested?.customOfferStripText
                ?: dto.offerStripText ?: nested?.offerStripText).orEmpty()
            val whatsappEnabled = (dto.whatsappOffersEnabled ?: nested?.whatsappOffersEnabled
                ?: dto.whatsappOptInOffersEnabled ?: nested?.whatsappOptInOffersEnabled) == true

            val rawOptions = dto.options ?: dto.plans ?: nested?.options ?: nested?.plans
            val mappedOptions = rawOptions
                ?.takeIf { it.isNotEmpty() }
                ?.mapNotNull { it.toDomainOption(tier, hasCustomTheme) }
                ?.takeIf { it.isNotEmpty() }
                ?: defaultOptionsFor(tier, hasCustomTheme)

            return RestaurantPlanInfo(
                restaurantKey = restaurantKey,
                tier = tier,
                planLabel = label,
                expiryLabel = expiry,
                supportsManualRenewal = canRenew,
                hasCustomThemeUnlock = hasCustomTheme,
                customOfferStripEnabled = stripEnabled,
                customOfferStripText = stripText,
                whatsappOffersEnabled = whatsappEnabled,
                options = mappedOptions
            )
        }

        private fun RestaurantPlanOptionDto.toDomainOption(
            activeTier: RestaurantPlanTier,
            hasCustomTheme: Boolean
        ): RestaurantPlanOption? {
            val resolvedId = (id ?: tier)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
            val defaultOption = defaultOptionsFor(activeTier, hasCustomTheme).firstOrNull { it.id == resolvedId }
            val resolvedPrice = priceInr ?: price ?: defaultOption?.priceInr ?: 0
            val resolvedPeriod = (billingPeriodLabel ?: billingCycle ?: defaultOption?.billingPeriodLabel ?: "month")
                .trim()
                .ifEmpty { if (isOneTime == true || resolvedId == PlanIds.CUSTOM_THEME) "one time" else "month" }
            val resolvedActive = active ?: (resolvedId == activeTier.id)
            val resolvedOwned = owned ?: (resolvedActive || (resolvedId == PlanIds.CUSTOM_THEME && hasCustomTheme))
            return RestaurantPlanOption(
                id = resolvedId,
                title = (title ?: name ?: defaultOption?.title ?: resolvedId).trim(),
                priceInr = resolvedPrice,
                billingPeriodLabel = resolvedPeriod,
                summary = (summary ?: description ?: defaultOption?.summary.orEmpty()).trim(),
                entitlements = entitlements?.takeIf { it.isNotEmpty() } ?: defaultOption?.entitlements.orEmpty(),
                available = available ?: isAvailable ?: true,
                owned = resolvedOwned,
                active = resolvedActive
            )
        }
    }
}

sealed interface RestaurantPlanState {
    data object Idle : RestaurantPlanState
    data class Loading(val scopeKey: RestaurantPlanScopeKey) : RestaurantPlanState
    data class Verified(val scopeKey: RestaurantPlanScopeKey, val plan: RestaurantPlanInfo) : RestaurantPlanState
    data class Error(val scopeKey: RestaurantPlanScopeKey, val message: String) : RestaurantPlanState
}

data class PlanCheckoutSession(
    val orderId: String,
    val planId: String,
    val planTitle: String,
    val amountInr: Int,
    val checkoutUrl: String
)

sealed interface PlanCheckoutState {
    data object Idle : PlanCheckoutState
    data class CreatingCheckout(val planId: String) : PlanCheckoutState
    data class ReadyForPayment(val session: PlanCheckoutSession) : PlanCheckoutState
    data class VerifyingPayment(val orderId: String, val planId: String) : PlanCheckoutState
    data class VerifiedSuccess(val message: String) : PlanCheckoutState
    data class Error(val message: String, val session: PlanCheckoutSession? = null) : PlanCheckoutState
}

sealed interface UltraPlanControlsSaveState {
    data object Idle : UltraPlanControlsSaveState
    data object Saving : UltraPlanControlsSaveState
    data class Success(val message: String) : UltraPlanControlsSaveState
    data class Error(val message: String) : UltraPlanControlsSaveState
}
