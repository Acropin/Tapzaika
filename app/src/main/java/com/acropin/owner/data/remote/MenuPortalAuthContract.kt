package com.acropin.owner.data.remote

import com.squareup.moshi.JsonClass
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Security-first contracts for cross-repository integrations between:
 * - Acropin/restro_apk (this Android Owner app)
 * - Acropin/Food_image_library (https://food-img.acropin.com)
 * - Acropin/restro-pwa (https://restro-pwa-staging.acropin-qrmenu.workers.dev)
 *
 * No long-lived tokens, API secrets, or Razorpay secrets are ever stored in Android or placed in URLs.
 */
object MenuPortalLinks {
    const val FOOD_LIBRARY_ORIGIN = "https://food-img.acropin.com"
    private const val ALLOWED_HOST = "food-img.acropin.com"
    private val originUrl = FOOD_LIBRARY_ORIGIN.toHttpUrl()

    /**
     * Builds a safe URL for opening the Food Image Library portal in an external browser / Custom Tab.
     * Never places auth tokens, secrets, passwords, or session hashes in query parameters.
     */
    fun buildPortalUrl(
        restaurantSlug: String? = null,
        shortLivedHandoffCode: String? = null
    ): String {
        val safeSlug = restaurantSlug?.trim()?.lowercase()
            ?.takeIf { it.matches(Regex("[a-z0-9][a-z0-9_-]{1,79}")) }
        val safeCode = shortLivedHandoffCode?.trim()
            ?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{16,128}")) }

        val builder = originUrl.newBuilder()
        if (safeSlug != null) {
            builder.addPathSegment("restaurant").addPathSegment(safeSlug)
        }
        if (safeCode != null) {
            builder.addQueryParameter("code", safeCode)
        }
        return builder.build().toString()
    }

    /**
     * Builds a safe URL that routes directly into the Google Sign-In flow as a restaurant owner.
     * Only passes non-secret hints (role, sanitized slug, optional email login_hint, and next path).
     * Never places auth tokens, secrets, passwords, or session hashes in query parameters.
     */
    fun buildGoogleSignInUrl(
        restaurantSlug: String? = null,
        ownerEmail: String? = null,
        shortLivedHandoffCode: String? = null
    ): String {
        val safeSlug = restaurantSlug?.trim()?.lowercase()
            ?.takeIf { it.matches(Regex("[a-z0-9][a-z0-9_-]{1,79}")) }
        val safeEmail = ownerEmail?.trim()
            ?.takeIf { it.length in 5..120 && it.matches(Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) }
        val safeCode = shortLivedHandoffCode?.trim()
            ?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{16,128}")) }

        val builder = originUrl.newBuilder()
            .addPathSegment("auth")
            .addPathSegment("google")
            .addQueryParameter("role", "owner")

        if (safeSlug != null) {
            builder.addQueryParameter("restaurant", safeSlug)
            builder.addQueryParameter("next", "/restaurant/$safeSlug")
        } else {
            builder.addQueryParameter("next", "/studio")
        }
        if (safeEmail != null) {
            builder.addQueryParameter("login_hint", safeEmail)
        }
        if (safeCode != null) {
            builder.addQueryParameter("code", safeCode)
        }
        return builder.build().toString()
    }

    fun isSafePortalUrl(rawUrl: String): Boolean {
        val url = rawUrl.toHttpUrlOrNull() ?: return false
        if (url.scheme != "https") return false
        if (!url.host.equals(ALLOWED_HOST, ignoreCase = true)) return false
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return false
        val forbiddenKeys = setOf("token", "auth", "authtoken", "secret", "apikey", "password", "session", "bearer")
        return url.queryParameterNames.none { it.lowercase() in forbiddenKeys }
    }
}

// Proposed backend contract for restro-pwa: POST /api/owner/portal/handoff
@JsonClass(generateAdapter = true)
data class PortalHandoffRequest(
    val restaurantSlug: String,
    val destination: String = "food_library_upload"
)

@JsonClass(generateAdapter = true)
data class PortalHandoffResponse(
    val oneTimeCode: String,
    val expiresInSeconds: Int = 60,
    val portalUrl: String
)

// Proposed backend contract for batch image matching: POST /api/images/batch-match
@JsonClass(generateAdapter = true)
data class BatchImageMatchRequest(
    val dishes: List<BatchImageDishQuery>
)

@JsonClass(generateAdapter = true)
data class BatchImageDishQuery(
    val key: String,
    val name: String,
    val dietaryType: String = "unknown"
)

@JsonClass(generateAdapter = true)
data class BatchImageMatchResponse(
    val matches: Map<String, BatchImageMatchResult> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class BatchImageMatchResult(
    val dishName: String,
    val universalSlug: String? = null,
    val publicUrl: String? = null,
    val matchTier: String = "unmatched",
    val dietaryType: String? = null
)

// Proposed backend contract for Razorpay billing (server calculates all amounts in integer paise)
@JsonClass(generateAdapter = true)
data class MenuBillingStatusDto(
    val plan: String = "free",
    val subscriptionActive: Boolean = false,
    val monthlySubscriptionPaise: Long = 9_900L,
    val photoProcessingPaisePerSuccess: Long = 100L,
    val billingPeriodEndEpochSec: Long? = null,
    val unpaidSuccessfulPhotoCount: Int = 0,
    val unpaidProcessingPaise: Long = 0L
)

@JsonClass(generateAdapter = true)
data class RazorpayOrderSummaryDto(
    val orderId: String,
    val amountPaise: Long,
    val currency: String = "INR",
    val purpose: String, // "menu_subscription_monthly" or "photo_processing_batch"
    val status: String
)
