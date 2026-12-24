package com.acropin.owner.data.remote

import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.PaymentMethod
import com.acropin.owner.data.model.RestaurantSettings
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.*
import java.util.concurrent.TimeUnit

internal interface ApprovalDeviceApi {
    @POST("api/owner/approval-key")
    suspend fun register(@Header("Authorization") token: String, @Body key: Map<String, String>): Response<Unit>
}

interface AcropinApiService {

    @GET("api/owner/orders")
    suspend fun getOrders(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String
    ): Response<List<Order>>

    @GET("api/businesses/{slug}/orders")
    suspend fun getCustomerOriginOrders(
        @Header("Authorization") token: String,
        @Path("slug") slug: String
    ): Response<OriginOrderPage>

    @PATCH("api/orders/{id}/status")
    suspend fun updateCustomerOriginOrder(
        @Header("Authorization") token: String,
        @Path("id") id: String,
        @Body request: Map<String, String>
    ): Response<OriginOrderResponse>

    @POST("api/owner/orders/{id}/status")
    suspend fun updateOrderStatus(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Path("id") orderId: String,
        @Body request: StatusUpdateRequest
    ): Response<Order>

    @POST("api/owner/orders/{id}/record-cash-payment")
    suspend fun recordCashPayment(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Path("id") orderId: String,
        @Body request: CashPaymentRequest
    ): Response<Order>

    @GET("api/owner/menu")
    suspend fun getMenu(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String
    ): Response<List<MenuItem>>

    @POST("api/owner/menu")
    suspend fun saveMenuItem(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Body item: MenuItem
    ): Response<MenuItem>

    @POST("api/owner/menu/{id}/toggle-availability")
    suspend fun toggleItemAvailability(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Path("id") itemId: String,
        @Body request: AvailabilityRequest
    ): Response<MenuItem>

    @PATCH("api/businesses/{slug}/menu/{id}/availability")
    suspend fun updateCustomerMenuAvailability(
        @Header("Authorization") token: String,
        @Path("slug") businessSlug: String,
        @Path("id") itemId: String,
        @Body request: Map<String, Boolean>
    ): Response<okhttp3.ResponseBody>

    @DELETE("api/owner/menu/{id}")
    suspend fun deleteMenuItem(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Path("id") itemId: String
    ): Response<Unit>

    @GET("api/owner/tables")
    suspend fun getTables(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String
    ): Response<List<DiningTable>>

    @POST("api/owner/tables")
    suspend fun saveTable(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Body table: DiningTable
    ): Response<DiningTable>

    @GET("api/owner/settings")
    suspend fun getSettings(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String
    ): Response<RestaurantSettings>

    @POST("api/owner/settings")
    suspend fun updateSettings(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Body settings: RestaurantSettings
    ): Response<RestaurantSettings>

    @GET("api/businesses/{slug}")
    suspend fun getBusinessProfile(
        @Path("slug") slug: String
    ): Response<BusinessDetailEnvelope>

    @PUT("api/businesses/{slug}/branding")
    suspend fun updateBusinessBranding(
        @Header("Authorization") token: String,
        @Path("slug") slug: String,
        @Body request: BrandingUpdateRequest
    ): Response<BrandingUpdateResponse>

    @PATCH("api/orders/{id}/status")
    suspend fun patchCustomerOrderStatus(
        @Header("Authorization") token: String,
        @Path("id") orderId: String,
        @Body request: StatusUpdateRequest
    ): Response<Order>

    @POST("api/tables/{tableNumber}/rotate-token")
    suspend fun rotateTableToken(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Path("tableNumber") tableNumber: String
    ): Response<RotateTableTokenResponse>

    @POST("api/businesses/{slug}/payments/cashfree/kyc")
    suspend fun syncCashfreeKyc(
        @Header("Authorization") token: String,
        @Path("slug") tenantId: String,
        @Body request: CashfreeKycRequest
    ): Response<CashfreeKycResponse>

    @GET("api/businesses/{slug}/payments/cashfree/status")
    suspend fun verifyCashfreeIntegration(
        @Header("Authorization") token: String,
        @Path("slug") tenantId: String
    ): Response<CashfreeVerifyResponse>

    @GET("api/businesses/{slug}/discounts")
    suspend fun getBusinessDiscounts(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Path("slug") slug: String
    ): Response<BusinessDiscountsResponseDto>

    @PUT("api/businesses/{slug}/discounts")
    suspend fun updateBusinessDiscounts(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Path("slug") slug: String,
        @Body request: UpdateBusinessDiscountsRequestDto
    ): Response<BusinessDiscountsResponseDto>

    @POST("api/owner/approval-token")
    suspend fun issueApprovalToken(
        @Header("Authorization") token: String,
        @Header("X-Tenant-ID") tenantId: String,
        @Body request: ApprovalTokenRequestDto
    ): Response<ApprovalTokenResponseDto>
}

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class BusinessDetailEnvelope(
    val business: BusinessThemeDto? = null
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class BusinessThemeDto(
    val themeId: String? = null,
    val slug: String? = null,
    val name: String? = null,
    val businessName: String? = null,
    val tagline: String? = null,
    val showTagline: Boolean? = null,
    val logoUrl: String? = null,
    val customHeaderImage: String? = null,
    val customBackgroundImage: String? = null
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class BrandingUpdateRequest(
    val themeId: String? = null,
    val businessName: String? = null,
    val tagline: String? = null,
    val showTagline: Boolean? = null,
    val logoUrl: String? = null,
    val customHeaderImage: String? = null,
    val customBackgroundImage: String? = null
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class BrandingUpdateResponse(
    val business: BusinessThemeDto? = null,
    val themeId: String? = null,
    val message: String? = null
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class RotateTableTokenResponse(
    val tableNumber: String? = null,
    val tableToken: String? = null,
    val qrPayload: String? = null
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class CashfreeKycRequest(
    val accountType: String = "BUSINESS",
    @param:com.squareup.moshi.Json(name = "businessLegalName") val legalName: String,
    val panNumber: String,
    val gstin: String = "",
    val bankAccountNumber: String,
    val ifscCode: String,
    @param:com.squareup.moshi.Json(name = "upiVpa") val upiId: String = ""
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class CashfreeKycResponse(
    val status: String? = null,
    val verified: Boolean? = null,
    val onlineOrdersEnabled: Boolean? = null,
    val message: String? = null
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class CashfreeVerifyResponse(
    val kycStatus: String? = null,
    val status: String? = null,
    val verified: Boolean? = null,
    val onlineOrdersEnabled: Boolean? = null,
    val message: String? = null
)

data class StatusUpdateRequest(
    val status: String,
    val reason: String? = null,
    val isRotatingQrApproved: Boolean? = null,
    val paymentMethod: PaymentMethod? = null
)
data class CashPaymentRequest(val staffPin: String, val notes: String? = null)
data class AvailabilityRequest(val isAvailable: Boolean)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class DiscountOfferDto(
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

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class UpdateBusinessDiscountsRequestDto(
    val offers: List<DiscountOfferDto>,
    val welcomeLoyaltyPoints: Int = 0,
    val googleReviewUrl: String = ""
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class DiscountConfigDto(
    val offers: List<DiscountOfferDto>? = null,
    val welcomeLoyaltyPoints: Int? = null,
    val googleReviewUrl: String? = null,
    val reviewUrl: String? = null
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class BusinessDiscountsMetaDto(
    val slug: String? = null,
    val googleReviewUrl: String? = null,
    val reviewUrl: String? = null
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class BusinessDiscountsResponseDto(
    val offers: List<DiscountOfferDto>? = null,
    val welcomeLoyaltyPoints: Int? = null,
    val googleReviewUrl: String? = null,
    val reviewUrl: String? = null,
    val discountConfig: DiscountConfigDto? = null,
    val discounts: DiscountConfigDto? = null,
    val business: BusinessDiscountsMetaDto? = null,
    val message: String? = null,
    val error: String? = null
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class ApprovalTokenRequestDto(
    val slug: String,
    val orderId: String? = null,
    val table: String? = null,
    val ttlSeconds: Int = 20,
    val staffId: String? = null,
    val staffName: String? = null,
    val staffRole: String? = null
)

@com.squareup.moshi.JsonClass(generateAdapter = true)
data class ApprovalTokenResponseDto(
    val token: String? = null,
    val jws: String? = null,
    val shortCode: String? = null,
    val kid: String? = null,
    val jti: String? = null,
    val iat: Long? = null,
    val exp: Long? = null,
    val issuedAtMillis: Long? = null,
    val expiresAtMillis: Long? = null,
    val rotationIntervalSeconds: Int? = null,
    val qrPayload: String? = null,
    val message: String? = null,
    val error: String? = null
)

object ApiClient {
    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
    }

    private val logging: HttpLoggingInterceptor by lazy {
        HttpLoggingInterceptor().apply {
            level = if (com.acropin.owner.BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")
            redactHeader("Cookie")
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    internal fun approvalDevice(baseUrl: String): ApprovalDeviceApi =
        retrofit(baseUrl).create(ApprovalDeviceApi::class.java)

    fun createService(baseUrl: String): AcropinApiService = retrofit(baseUrl).create(AcropinApiService::class.java)
    fun createOwnerIdentityService(baseUrl: String): OwnerIdentityApiService = retrofit(baseUrl).create(OwnerIdentityApiService::class.java)

    fun createPlanService(baseUrl: String): OwnerPlanApi = retrofit(baseUrl).create(OwnerPlanApi::class.java)

    internal fun createCatalogService(baseUrl: String): OwnerCatalogApi = retrofit(baseUrl).create(OwnerCatalogApi::class.java)

    fun createStaffInviteService(baseUrl: String): StaffInviteApi = retrofit(baseUrl).create(StaffInviteApi::class.java)

    // Retrofit caches parsed method annotations. Share that work across the dashboard.
    // Authentication is supplied per call, never stored on this client.
    private var currentClient: Pair<String, Retrofit>? = null

    @Synchronized
    private fun retrofit(baseUrl: String): Retrofit {
        val trimmed = baseUrl.trim()
        require(trimmed.startsWith("https://", ignoreCase = true)) {
            "API base URL must use HTTPS"
        }
        val normalizedUrl = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        currentClient?.let { if (it.first == normalizedUrl) return it.second }
        return Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build().also { currentClient = normalizedUrl to it }
    }
}
