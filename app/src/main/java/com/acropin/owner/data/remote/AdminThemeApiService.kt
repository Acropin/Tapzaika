package com.acropin.owner.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PUT
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface AdminThemeApiService {

    @GET("api/themes")
    suspend fun getThemes(
        @Header("Authorization") token: String
    ): Response<ThemeCatalogResponseDto>

    @GET("api/businesses/{slug}")
    suspend fun getBusinessTheme(
        @Header("Authorization") token: String,
        @Path("slug") slug: String
    ): Response<BusinessDetailEnvelope>

    @PUT("api/businesses/{slug}/branding")
    suspend fun updateBusinessTheme(
        @Header("Authorization") token: String,
        @Path("slug") slug: String,
        @Body request: BrandingUpdateRequest
    ): Response<BrandingUpdateResponse>
}

@JsonClass(generateAdapter = true)
data class ThemePresetDto(
    val id: String,
    val name: String? = null,
    val subtitle: String? = null,
    val styleTag: String? = null,
    val sampleBrandName: String? = null,
    val previewUrl: String? = null,
    val isPremium: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class ThemeCatalogResponseDto(
    val themes: List<ThemePresetDto>? = null,
    val currentThemeId: String? = null
)

object AdminThemeApiClient {
    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun create(baseUrl: String): AdminThemeApiService {
        val trimmed = baseUrl.trim().ifEmpty { com.acropin.owner.BuildConfig.ACROPIN_BASE_URL }
        val normalized = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(AdminThemeApiService::class.java)
    }
}
