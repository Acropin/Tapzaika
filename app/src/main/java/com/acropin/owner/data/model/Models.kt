package com.acropin.owner.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OrderItem(
    val dishId: String,
    val name: String,
    val price: Double,
    val quantity: Int,
    val notes: String? = null
)

enum class OrderStatus(val label: String) {
    RECEIVED("New Received"),
    IN_KITCHEN("In Kitchen"),
    READY_TO_SERVE("Ready to Serve"),
    DELIVERED("Delivered"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    fun nextAllowedActions(): List<OrderStatus> = when (this) {
        RECEIVED -> listOf(IN_KITCHEN, CANCELLED)
        IN_KITCHEN -> listOf(READY_TO_SERVE, CANCELLED)
        READY_TO_SERVE -> listOf(DELIVERED, COMPLETED)
        DELIVERED -> listOf(COMPLETED)
        COMPLETED -> emptyList()
        CANCELLED -> emptyList()
    }
}

enum class PaymentState(val label: String, val isAuthoritativeConfirmed: Boolean) {
    UNPAID("Unpaid", false),
    PENDING_VERIFICATION("Verification Pending", false),
    CASH_PAID("Cash Collected", true),
    UPI_VERIFIED("Bank Confirmed (UPI)", true),
    FAILED("Payment Failed", false);

    fun warningNotice(): String? = when (this) {
        PENDING_VERIFICATION -> "CAUTION: Bank confirmation pending. Never release payment-gated orders based on customer screenshots, app returns, or typed UTRs."
        UNPAID -> "Payment not recorded. Collect at counter or await authoritative webhook confirmation."
        else -> null
    }
}

enum class PaymentMethod(val label: String) {
    UNSET("Not Selected"),
    CASH("Cash at Counter"),
    UPI_DIRECT("Direct UPI"),
    CARD("Card / Terminal")
}

@JsonClass(generateAdapter = true)
data class Order(
    val id: String,
    val tableNumber: String,
    val customerName: String,
    val customerPhone: String? = null,
    val items: List<OrderItem>,
    val subtotal: Double,
    val taxAmount: Double,
    val totalAmount: Double,
    val status: OrderStatus,
    val paymentState: PaymentState,
    val paymentMethod: PaymentMethod = PaymentMethod.UNSET,
    val createdAt: Long = System.currentTimeMillis(),
    val notes: String? = null,
    val isAttentionRequired: Boolean = false,
    val staffReleased: Boolean = false,
    val isRotatingQrApproved: Boolean = false,
    val sessionId: String? = null
)

@JsonClass(generateAdapter = true)
data class MenuItem(
    val id: String,
    val name: String,
    val description: String,
    val price: Double,
    val category: String,
    val isAvailable: Boolean = true,
    val imageUrl: String = "",
    val isVeg: Boolean = true,
    val prepTimeMinutes: Int = 15,
    val spicyLevel: Int = 1
)

@JsonClass(generateAdapter = true)
data class DiningTable(
    val tableNumber: String,
    val zone: String,
    val capacity: Int,
    val qrPayload: String,
    val isAssigned: Boolean = true,
    val lastScannedAt: Long? = null,
    val tableToken: String = "",
    val tokenRotatedAt: Long = System.currentTimeMillis(),
    val serverId: String? = null,
    val active: Boolean = true
)

@JsonClass(generateAdapter = true)
data class RestaurantSettings(
    val restaurantId: String = "rest_acropin_01",
    val businessSlug: String = "",
    val ownerName: String = "",
    val name: String = "Tapzaika Bistro & Lounge",
    val restaurantAddress: String = "",
    val tagline: String = "Modern Hospitality Platform",
    val showTagline: Boolean = true,
    val currencySymbol: String = "₹",
    val taxPercentage: Double = 5.0,
    val serviceChargePercentage: Double = 2.5,
    val autoAcceptOrders: Boolean = false,
    val serverBaseUrl: String = com.acropin.owner.BuildConfig.ACROPIN_BASE_URL,
    val hostedOwnerPortalUrl: String = "https://owner.acropin.com",
    val allowStaffManualCash: Boolean = true,
    val themeId: String = "restaurant",
    val venueType: String = "Bistro & Bar",
    val layoutMode: String = "list",
    val brandColorHex: String = "#10B981",
    val logoUrl: String = "",
    val customHeaderImage: String = "",
    val customMenuBackgroundEnabled: Boolean = false,
    val customMenuBackgroundImageUri: String = "",
    val cashfreeLegalName: String = "",
    val cashfreePanNumber: String = "",
    val cashfreeGstin: String = "",
    val cashfreeBankAccountNumber: String = "",
    val cashfreeIfscCode: String = "",
    val cashfreeUpiId: String = "",
    val cashfreeKycStatus: String = "NOT_SUBMITTED",
    val cashfreeAccountType: String = "BUSINESS",
    val cashfreeEnvironment: String = "SANDBOX",
    val cashfreeClientIdMasked: String = "",
    val cashfreeCredentialsConfigured: Boolean = false,
    val cashfreeKycVerifiedAt: Long? = null,
    val cashfreeKycMessage: String = "",
    val easySetupCompleted: Boolean = false,
    val appLanguageTag: String = "en"
)

data class CashfreeCredentials(
    val environment: String = "SANDBOX",
    val clientId: String = "",
    val clientSecret: String = "",
    val webhookSecret: String = ""
) {
    val hasCredentials: Boolean
        get() = clientId.trim().isNotEmpty() && clientSecret.trim().isNotEmpty()
}

sealed class CashfreeVerificationState {
    data object Idle : CashfreeVerificationState()
    data object Verifying : CashfreeVerificationState()
    data class ResultStatus(
        val status: String,
        val onlineOrdersEnabled: Boolean,
        val message: String,
        val isOfflineOrError: Boolean = false
    ) : CashfreeVerificationState()
}

data class SalesSummary(
    val confirmedRevenue: Double,
    val pendingRevenue: Double,
    val totalOrdersCount: Int,
    val completedOrdersCount: Int,
    val activeTablesCount: Int,
    val averageOrderValue: Double
)

data class OwnerRestaurantSession(
    val slug: String,
    val name: String,
    val sessionToken: String,
    val expiresAtMillis: Long,
    val payLaterSecret: String = ""
) {
    fun isUsable(nowMillis: Long = System.currentTimeMillis()): Boolean =
        slug.matches(Regex("[a-z0-9][a-z0-9_-]{1,79}")) &&
            sessionToken.matches(Regex("[a-fA-F0-9]{64}")) && expiresAtMillis > nowMillis
}

data class OwnerSession(
    val ownerEmail: String = "",
    val restaurantId: String = "",
    val role: String = "",
    val authToken: String = "",
    val isLoggedIn: Boolean = false,
    val displayName: String = "",
    val photoUrl: String = "",
    val authProvider: String = "LOCAL",
    val signedInAtMillis: Long = 0L,
    val tokenExpiresAtMillis: Long = 0L,
    val explicitlySignedOut: Boolean = false,
    val availableRestaurants: List<OwnerRestaurantSession> = emptyList()
) {
    val isGoogleConnected: Boolean
        get() = isLoggedIn && authProvider == "GOOGLE" && role == "OWNER" && ownerEmail.isNotBlank() &&
            authToken.matches(Regex("[a-fA-F0-9]{64}")) && tokenExpiresAtMillis > System.currentTimeMillis() &&
            availableRestaurants.any { it.slug == restaurantId && it.sessionToken == authToken && it.isUsable() }
}

@JsonClass(generateAdapter = true)
data class StaffMember(
    val id: String,
    val name: String,
    val role: String,
    val pin: String,
    val isActive: Boolean = true
)

enum class OfferDiscountType(val label: String) {
    PERCENTAGE("Percentage (%)"),
    FLAT_AMOUNT("Flat Amount")
}

@JsonClass(generateAdapter = true)
data class RestaurantOffer(
    val id: String,
    val title: String,
    val promoCode: String,
    val discountType: OfferDiscountType = OfferDiscountType.PERCENTAGE,
    val discountValue: Double = 10.0,
    val minOrderAmount: Double = 0.0,
    val maxDiscountCap: Double = 0.0,
    val isActive: Boolean = true,
    val autoApply: Boolean = false,
    val description: String = "",
    val memberOnly: Boolean = false
)

@JsonClass(generateAdapter = true)
data class HiddenReviewOffer(
    val id: String? = null,
    val title: String? = null,
    val code: String? = null,
    val type: String? = null,
    val value: Double? = null,
    val minSubtotal: Double? = null,
    val memberOnly: Boolean? = null,
    val description: String? = null,
    val enabled: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class OffersDiscountSettings(
    // Unsupported by current backend API (hidden in UI, kept locally until backend adds support):
    val offersEnabled: Boolean = true,
    val allowPromoCodesOnMenu: Boolean = true,
    val autoApplyBestOffer: Boolean = false,
    val happyHourEnabled: Boolean = false,
    val happyHourLabel: String = "4 PM – 7 PM · Daily",
    val happyHourDiscountPercent: Double = 15.0,
    // Supported by GET/PUT api/businesses/{slug}/discounts:
    val welcomeLoyaltyPoints: Int = 0,
    val googleReviewUrl: String = "",
    val offers: List<RestaurantOffer> = emptyList(),
    // Preserved unpublished local-only offers migrated on first server load:
    val phoneOnlyOffers: List<RestaurantOffer> = emptyList(),
    // Hidden review-type server offers round-tripped unchanged on PUT:
    val hiddenReviewOffers: List<HiddenReviewOffer> = emptyList(),
    val hasServerSynced: Boolean = false
)

