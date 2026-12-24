package com.acropin.owner.data.model

data class ThemePreset(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val styleTag: String = "",
    val sampleBrandName: String = "",
    val previewUrl: String? = null,
    val isPremium: Boolean = false
)

data class ThemeSelectionSnapshot(
    val presets: List<ThemePreset>,
    val currentThemeId: String,
    val liveMenuUrl: String? = null
)

data class ThemeUpdateOutcome(
    val themeId: String,
    val message: String? = null
)

sealed class ThemeApiFailure(override val message: String) : Exception(message) {
    class NetworkError(message: String = "Network unavailable") : ThemeApiFailure(message)
    class Unauthorized(message: String = "Session expired") : ThemeApiFailure(message)
    class Forbidden(message: String = "Permission denied") : ThemeApiFailure(message)
    class UnknownPreset(message: String = "Unknown theme preset") : ThemeApiFailure(message)
    class RateLimited(val retryAfterSeconds: Int? = null, message: String = "Too many requests") : ThemeApiFailure(message)
    class ServerError(val httpCode: Int, message: String) : ThemeApiFailure(message)
}
