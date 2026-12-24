package com.acropin.owner.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface OwnerPlanApi {

    @GET("api/owner/plan")
    suspend fun getPlan(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Query("slug") slug: String
    ): Response<RestaurantPlanResponseDto>

    @POST("api/owner/plan/checkout")
    suspend fun createPlanCheckout(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Body request: PlanCheckoutRequestDto
    ): Response<PlanCheckoutResponseDto>

    @POST("api/owner/plan/verify-payment")
    suspend fun verifyPlanPayment(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Body request: VerifyPlanPaymentRequestDto
    ): Response<RestaurantPlanResponseDto>

    @PUT("api/businesses/{slug}/plan/controls")
    suspend fun updateUltraPlanControls(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Path("slug") slug: String,
        @Body request: UpdateUltraPlanControlsRequestDto
    ): Response<RestaurantPlanResponseDto>
}

@JsonClass(generateAdapter = true)
data class RestaurantPlanOptionDto(
    val id: String? = null,
    val tier: String? = null,
    val name: String? = null,
    val title: String? = null,
    val priceInr: Int? = null,
    val price: Int? = null,
    val billingCycle: String? = null,
    val billingPeriodLabel: String? = null,
    val description: String? = null,
    val summary: String? = null,
    val available: Boolean? = null,
    val isAvailable: Boolean? = null,
    val owned: Boolean? = null,
    val active: Boolean? = null,
    val isOneTime: Boolean? = null,
    val entitlements: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class RestaurantPlanDataDto(
    val plan: String? = null,
    val tier: String? = null,
    val planId: String? = null,
    val planLabel: String? = null,
    val status: String? = null,
    val expiresAt: String? = null,
    val expiresAtIso: String? = null,
    val expiresAtMillis: Long? = null,
    val expiryLabel: String? = null,
    val canRenewManually: Boolean? = null,
    val manualRenewalAvailable: Boolean? = null,
    val hasCustomThemeUnlock: Boolean? = null,
    val customThemeOwned: Boolean? = null,
    val customThemeUnlocked: Boolean? = null,
    val adsRemoved: Boolean? = null,
    val stockUpdateWindowMinutes: Int? = null,
    val customOfferStripEnabled: Boolean? = null,
    val customOfferStripText: String? = null,
    val offerStripEnabled: Boolean? = null,
    val offerStripText: String? = null,
    val whatsappOffersEnabled: Boolean? = null,
    val whatsappOptInOffersEnabled: Boolean? = null,
    val entitlements: List<String>? = null,
    val options: List<RestaurantPlanOptionDto>? = null,
    val plans: List<RestaurantPlanOptionDto>? = null
)

@JsonClass(generateAdapter = true)
data class RestaurantPlanResponseDto(
    val plan: String? = null,
    val tier: String? = null,
    val planId: String? = null,
    val planLabel: String? = null,
    val status: String? = null,
    val expiresAt: String? = null,
    val expiresAtIso: String? = null,
    val expiresAtMillis: Long? = null,
    val expiryLabel: String? = null,
    val canRenewManually: Boolean? = null,
    val manualRenewalAvailable: Boolean? = null,
    val hasCustomThemeUnlock: Boolean? = null,
    val customThemeOwned: Boolean? = null,
    val customThemeUnlocked: Boolean? = null,
    val adsRemoved: Boolean? = null,
    val stockUpdateWindowMinutes: Int? = null,
    val customOfferStripEnabled: Boolean? = null,
    val customOfferStripText: String? = null,
    val offerStripEnabled: Boolean? = null,
    val offerStripText: String? = null,
    val whatsappOffersEnabled: Boolean? = null,
    val whatsappOptInOffersEnabled: Boolean? = null,
    val entitlements: List<String>? = null,
    val options: List<RestaurantPlanOptionDto>? = null,
    val plans: List<RestaurantPlanOptionDto>? = null,
    val data: RestaurantPlanDataDto? = null,
    val subscription: RestaurantPlanDataDto? = null,
    val verified: Boolean? = null,
    val message: String? = null,
    val error: String? = null
)

@JsonClass(generateAdapter = true)
data class PlanCheckoutRequestDto(
    val slug: String,
    val planId: String,
    val renew: Boolean = false
)

@JsonClass(generateAdapter = true)
data class PlanCheckoutResponseDto(
    val orderId: String? = null,
    val cfOrderId: String? = null,
    val planId: String? = null,
    val amountInr: Int? = null,
    val currency: String? = null,
    val paymentSessionId: String? = null,
    val checkoutUrl: String? = null,
    val paymentLink: String? = null,
    val status: String? = null,
    val message: String? = null,
    val error: String? = null
)

@JsonClass(generateAdapter = true)
data class VerifyPlanPaymentRequestDto(
    val slug: String,
    val planId: String,
    val orderId: String
)

@JsonClass(generateAdapter = true)
data class UpdateUltraPlanControlsRequestDto(
    val offerStripEnabled: Boolean,
    val offerStripText: String,
    val whatsappOffersEnabled: Boolean
)

object OwnerPlanApiClient {
    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
    }

    private val logging: HttpLoggingInterceptor by lazy {
        HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
            redactHeader("Authorization")
            redactHeader("Cookie")
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun createService(baseUrl: String): OwnerPlanApi {
        val trimmed = baseUrl.trim()
        require(trimmed.startsWith("https://", ignoreCase = true)) {
            "API base URL must use HTTPS"
        }
        val normalizedUrl = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        return Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OwnerPlanApi::class.java)
    }
}
