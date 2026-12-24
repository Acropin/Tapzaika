package com.acropin.owner.data.repository

import com.acropin.owner.BuildConfig
import com.acropin.owner.data.model.StorefrontThemeCatalog
import com.acropin.owner.data.model.ThemeApiFailure
import com.acropin.owner.data.model.ThemePreset
import com.acropin.owner.data.model.ThemeSelectionSnapshot
import com.acropin.owner.data.model.ThemeUpdateOutcome
import com.acropin.owner.data.remote.AdminThemeApiClient
import com.acropin.owner.data.remote.AdminThemeApiService
import com.acropin.owner.data.remote.BrandingUpdateRequest
import kotlinx.coroutines.CancellationException
import java.io.IOException

interface ThemeRepository {
    suspend fun loadThemes(): Result<ThemeSelectionSnapshot>
    suspend fun updateTheme(themeId: String): Result<ThemeUpdateOutcome>
}

class RealThemeRepository(
    private val serviceProvider: (String) -> AdminThemeApiService = { baseUrl ->
        AdminThemeApiClient.create(baseUrl)
    },
    private val serverBaseUrl: String,
    private val authToken: String,
    private val businessSlug: String,
    private val fallbackThemeId: String = "restaurant"
) : ThemeRepository {

    private val bearerHeader: String
        get() = if (authToken.startsWith("Bearer ", ignoreCase = true)) {
            authToken
        } else {
            "Bearer $authToken"
        }

    override suspend fun loadThemes(): Result<ThemeSelectionSnapshot> {
        return try {
            val service = serviceProvider(serverBaseUrl)
            val catalogRes = runCatching { service.getThemes(bearerHeader) }.getOrNull()
            val presets = catalogRes
                ?.takeIf { it.isSuccessful }
                ?.body()
                ?.themes
                ?.map { dto ->
                    ThemePreset(
                        id = dto.id,
                        name = dto.name ?: dto.id,
                        subtitle = dto.subtitle.orEmpty(),
                        styleTag = dto.styleTag.orEmpty(),
                        sampleBrandName = dto.sampleBrandName.orEmpty(),
                        previewUrl = dto.previewUrl,
                        isPremium = dto.isPremium == true
                    )
                }
                ?.takeIf { it.isNotEmpty() }
                ?: FakeThemeRepository.DEFAULT_PRESETS

            val currentThemeId = if (businessSlug.isNotBlank()) {
                val bizRes = service.getBusinessTheme(bearerHeader, businessSlug)
                if (!bizRes.isSuccessful) {
                    return Result.failure(mapHttpError(bizRes.code(), bizRes.headers()["Retry-After"]))
                }
                bizRes.body()?.business?.themeId?.takeIf { it.isNotBlank() } ?: fallbackThemeId
            } else {
                catalogRes?.body()?.currentThemeId?.takeIf { it.isNotBlank() } ?: fallbackThemeId
            }

            Result.success(
                ThemeSelectionSnapshot(
                    presets = presets,
                    currentThemeId = currentThemeId,
                    liveMenuUrl = StorefrontThemeCatalog.buildCustomerMenuPwaUrl(
                        serverBaseUrl = serverBaseUrl,
                        businessSlug = businessSlug
                    )
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: IOException) {
            Result.failure(ThemeApiFailure.NetworkError())
        } catch (t: Throwable) {
            Result.failure(ThemeApiFailure.ServerError(500, t.message ?: "Unexpected error"))
        }
    }

    override suspend fun updateTheme(themeId: String): Result<ThemeUpdateOutcome> {
        if (businessSlug.isBlank()) {
            return Result.failure(ThemeApiFailure.ServerError(400, "Business slug is required"))
        }
        return try {
            val service = serviceProvider(serverBaseUrl)
            val response = service.updateBusinessTheme(
                token = bearerHeader,
                slug = businessSlug,
                request = BrandingUpdateRequest(themeId = themeId)
            )
            if (response.isSuccessful) {
                val body = response.body()
                val resolvedId = body?.business?.themeId ?: body?.themeId ?: themeId
                Result.success(
                    ThemeUpdateOutcome(
                        themeId = resolvedId,
                        message = body?.message
                    )
                )
            } else {
                Result.failure(mapHttpError(response.code(), response.headers()["Retry-After"]))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: IOException) {
            Result.failure(ThemeApiFailure.NetworkError())
        } catch (t: Throwable) {
            Result.failure(ThemeApiFailure.ServerError(500, t.message ?: "Unexpected error"))
        }
    }

    private fun mapHttpError(code: Int, retryAfterHeader: String?): ThemeApiFailure {
        return when (code) {
            401 -> ThemeApiFailure.Unauthorized()
            403 -> ThemeApiFailure.Forbidden()
            400, 404, 422 -> ThemeApiFailure.UnknownPreset()
            429 -> ThemeApiFailure.RateLimited(retryAfterSeconds = retryAfterHeader?.toIntOrNull())
            else -> ThemeApiFailure.ServerError(code, "HTTP $code")
        }
    }
}

class FakeThemeRepository(
    private var activeThemeId: String = "restaurant",
    private val presets: List<ThemePreset> = DEFAULT_PRESETS,
    private val liveMenuUrl: String? = "https://acropin.com/spice-courtyard",
    private val failLoadWith: ThemeApiFailure? = null,
    private val failUpdateWith: ThemeApiFailure? = null
) : ThemeRepository {

    override suspend fun loadThemes(): Result<ThemeSelectionSnapshot> {
        failLoadWith?.let { return Result.failure(it) }
        return Result.success(
            ThemeSelectionSnapshot(
                presets = presets,
                currentThemeId = activeThemeId,
                liveMenuUrl = liveMenuUrl
            )
        )
    }

    override suspend fun updateTheme(themeId: String): Result<ThemeUpdateOutcome> {
        failUpdateWith?.let { return Result.failure(it) }
        if (presets.none { it.id == themeId }) {
            return Result.failure(ThemeApiFailure.UnknownPreset())
        }
        activeThemeId = themeId
        return Result.success(ThemeUpdateOutcome(themeId = themeId))
    }

    companion object {
        val DEFAULT_PRESETS: List<ThemePreset> = StorefrontThemeCatalog.themes.map { spec ->
            ThemePreset(
                id = spec.id,
                name = spec.name,
                subtitle = spec.subtitle,
                styleTag = spec.styleTag,
                sampleBrandName = spec.sampleBrandName,
                previewUrl = null,
                isPremium = spec.isPremium
            )
        }
    }
}

object ThemeRepositoryFactory {
    fun create(acropinRepository: AcropinRepository): ThemeRepository {
        val settings = acropinRepository.settings.value
        val session = acropinRepository.session.value
        return if (BuildConfig.USE_FAKE_THEME_API) {
            val initialId = FakeThemeRepository.DEFAULT_PRESETS
                .firstOrNull { it.id == settings.themeId }
                ?.id
                ?: "restaurant"
            FakeThemeRepository(
                activeThemeId = initialId,
                liveMenuUrl = StorefrontThemeCatalog.buildCustomerMenuPwaUrl(
                    serverBaseUrl = settings.serverBaseUrl,
                    businessSlug = settings.businessSlug
                )
            )
        } else {
            RealThemeRepository(
                serverBaseUrl = settings.serverBaseUrl,
                authToken = session.authToken,
                businessSlug = settings.businessSlug,
                fallbackThemeId = settings.themeId
            )
        }
    }
}
