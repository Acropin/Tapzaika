package com.acropin.owner.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * Authentication contract for the Cloudflare Owner identity API.
 *
 * Google ID tokens are exchanged for opaque, restaurant-scoped API sessions.
 * The Google ID token must never be used as the application's bearer token.
 */
interface OwnerIdentityApiService {
    @POST("api/owner/session")
    suspend fun exchangeGoogleIdentity(
        @Body request: OwnerIdentityRequest
    ): Response<OwnerIdentityResponse>

    @POST("api/owner/register")
    suspend fun registerRestaurant(
        @Body request: OwnerRegistrationRequest
    ): Response<OwnerIdentityResponse>

    @GET("api/owner/memberships")
    suspend fun getMemberships(
        @Header("Authorization") authorization: String
    ): Response<OwnerIdentityResponse>

    @DELETE("api/owner/session")
    suspend fun revokeSession(
        @Header("Authorization") authorization: String
    ): Response<Unit>
}

@JsonClass(generateAdapter = true)
data class OwnerIdentityRequest(
    val idToken: String
)

@JsonClass(generateAdapter = true)
data class OwnerRegistrationRequest(
    val idToken: String,
    val restaurantName: String,
    val slug: String? = null
)

@JsonClass(generateAdapter = true)
data class OwnerIdentityStaff(
    val id: String,
    val email: String,
    val name: String
)

@JsonClass(generateAdapter = true)
data class OwnerIdentityRestaurant(
    val id: String,
    val slug: String,
    val name: String,
    val sessionToken: String,
    val expiresAt: Long,
    val payLaterSecret: String = ""
)

@JsonClass(generateAdapter = true)
data class OwnerIdentityMembership(
    val restaurant: String,
    val role: String,
    val active: Boolean,
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class OwnerIdentityResponse(
    val token: String? = null,
    val expiresAt: Long? = null,
    val staff: OwnerIdentityStaff? = null,
    val activeRestaurantId: String? = null,
    val restaurants: List<OwnerIdentityRestaurant> = emptyList(),
    val memberships: List<OwnerIdentityMembership> = emptyList(),
    val error: String? = null,
    val message: String? = null
)
