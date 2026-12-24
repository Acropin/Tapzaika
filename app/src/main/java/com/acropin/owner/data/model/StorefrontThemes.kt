package com.acropin.owner.data.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class StorefrontLayoutMode(val id: String, val label: String) {
    LIST("list", "List"),
    GRID("grid", "Grid");

    companion object {
        fun fromId(id: String): StorefrontLayoutMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: LIST
    }
}

enum class StorefrontButtonStyle {
    PILL,
    ROUNDED,
    SHARP
}

data class StorefrontThemeSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val previewDrawableName: String,
    val defaultVenueType: String,
    val defaultLayoutMode: StorefrontLayoutMode,
    val defaultAccentHex: String,
    val backgroundColor: Color,
    val surfaceColor: Color,
    val secondarySurfaceColor: Color,
    val borderColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val cardRadiusDp: Int,
    val imageHeightDp: Int,
    val buttonStyle: StorefrontButtonStyle,
    val fontFamily: FontFamily,
    val isDarkTheme: Boolean = false,
    val isPremium: Boolean = false,
    val premiumPriceInr: Int = 799,
    val sampleBrandName: String = "",
    val styleTag: String = ""
)

object StorefrontThemeCatalog {

    val venueTypes: List<String> = listOf(
        "Healthy Food",
        "Restaurant",
        "Café",
        "Bakery",
        "Juice Bar",
        "Quick Service (QSR)",
        "Pizzeria",
        "Custom Background"
    )

    val themes: List<StorefrontThemeSpec> = listOf(
        StorefrontThemeSpec(
            id = "healthy-food",
            name = "Healthy Food",
            subtitle = "Botanical green palette & crisp nutrition bowl cards",
            previewDrawableName = "theme_preview_healthy_food",
            defaultVenueType = "Healthy Food",
            defaultLayoutMode = StorefrontLayoutMode.LIST,
            defaultAccentHex = "#16A34A",
            backgroundColor = Color(0xFFF3FAF4),
            surfaceColor = Color(0xFFFFFFFF),
            secondarySurfaceColor = Color(0xFFE5F4E8),
            borderColor = Color(0xFFC8E6CE),
            textPrimary = Color(0xFF14291B),
            textSecondary = Color(0xFF47634F),
            cardRadiusDp = 16,
            imageHeightDp = 76,
            buttonStyle = StorefrontButtonStyle.PILL,
            fontFamily = FontFamily.SansSerif,
            sampleBrandName = "Green Bowl",
            styleTag = "Fresh & Organic"
        ),
        StorefrontThemeSpec(
            id = "restaurant",
            name = "Restaurant",
            subtitle = "Warm saffron ochre header & editorial dining cards",
            previewDrawableName = "theme_preview_restaurant",
            defaultVenueType = "Restaurant",
            defaultLayoutMode = StorefrontLayoutMode.LIST,
            defaultAccentHex = "#B45309",
            backgroundColor = Color(0xFFFBF7F0),
            surfaceColor = Color(0xFFFFFFFF),
            secondarySurfaceColor = Color(0xFFF6EFE2),
            borderColor = Color(0xFFE6D9C3),
            textPrimary = Color(0xFF1C1917),
            textSecondary = Color(0xFF57534E),
            cardRadiusDp = 16,
            imageHeightDp = 78,
            buttonStyle = StorefrontButtonStyle.PILL,
            fontFamily = FontFamily.SansSerif,
            sampleBrandName = "Saffron & Timber",
            styleTag = "Bistro Dining"
        ),
        StorefrontThemeSpec(
            id = "cafe",
            name = "Café",
            subtitle = "Roasted espresso tones with hot & iced drink pills",
            previewDrawableName = "theme_preview_cafe",
            defaultVenueType = "Café",
            defaultLayoutMode = StorefrontLayoutMode.LIST,
            defaultAccentHex = "#78350F",
            backgroundColor = Color(0xFFF8F2EA),
            surfaceColor = Color(0xFFFCFBF8),
            secondarySurfaceColor = Color(0xFFEFE4D6),
            borderColor = Color(0xFFE2D3C0),
            textPrimary = Color(0xFF231F20),
            textSecondary = Color(0xFF645C56),
            cardRadiusDp = 14,
            imageHeightDp = 68,
            buttonStyle = StorefrontButtonStyle.PILL,
            fontFamily = FontFamily.SansSerif,
            sampleBrandName = "Roast & Bloom",
            styleTag = "Coffee & Matcha"
        ),
        StorefrontThemeSpec(
            id = "bakery",
            name = "Bakery",
            subtitle = "Rose-berry frosting accents & artisanal pastry cards",
            previewDrawableName = "theme_preview_bakery",
            defaultVenueType = "Bakery",
            defaultLayoutMode = StorefrontLayoutMode.LIST,
            defaultAccentHex = "#DB2777",
            backgroundColor = Color(0xFFFFF5F8),
            surfaceColor = Color(0xFFFFFFFF),
            secondarySurfaceColor = Color(0xFFFCE7F0),
            borderColor = Color(0xFFF5D0E0),
            textPrimary = Color(0xFF3B1325),
            textSecondary = Color(0xFF7D4861),
            cardRadiusDp = 20,
            imageHeightDp = 92,
            buttonStyle = StorefrontButtonStyle.ROUNDED,
            fontFamily = FontFamily.Serif,
            isPremium = false,
            sampleBrandName = "Sweet Bites",
            styleTag = "Pastry Showcase"
        ),
        StorefrontThemeSpec(
            id = "juice-bar",
            name = "Juice Bar",
            subtitle = "Vibrant kale & citrus accents with blend badges",
            previewDrawableName = "theme_preview_juice_bar",
            defaultVenueType = "Juice Bar",
            defaultLayoutMode = StorefrontLayoutMode.LIST,
            defaultAccentHex = "#15803D",
            backgroundColor = Color(0xFFF4FBF4),
            surfaceColor = Color(0xFFFFFFFF),
            secondarySurfaceColor = Color(0xFFE5F6E6),
            borderColor = Color(0xFFC8E9CB),
            textPrimary = Color(0xFF132A18),
            textSecondary = Color(0xFF3F6547),
            cardRadiusDp = 18,
            imageHeightDp = 90,
            buttonStyle = StorefrontButtonStyle.PILL,
            fontFamily = FontFamily.SansSerif,
            isPremium = false,
            sampleBrandName = "Press & Pulp",
            styleTag = "Cold-Pressed"
        ),
        StorefrontThemeSpec(
            id = "qsr",
            name = "QSR",
            subtitle = "Flame-red & golden gradient header for fast ordering",
            previewDrawableName = "theme_preview_qsr",
            defaultVenueType = "Quick Service (QSR)",
            defaultLayoutMode = StorefrontLayoutMode.LIST,
            defaultAccentHex = "#DC2626",
            backgroundColor = Color(0xFFFFFBF0),
            surfaceColor = Color(0xFFFFFFFF),
            secondarySurfaceColor = Color(0xFFFEF0C7),
            borderColor = Color(0xFFFDE08D),
            textPrimary = Color(0xFF1F130E),
            textSecondary = Color(0xFF6B4C35),
            cardRadiusDp = 14,
            imageHeightDp = 88,
            buttonStyle = StorefrontButtonStyle.ROUNDED,
            fontFamily = FontFamily.SansSerif,
            isPremium = false,
            sampleBrandName = "Burger Hub",
            styleTag = "Express Combos"
        ),
        StorefrontThemeSpec(
            id = "pizzeria",
            name = "Pizzeria",
            subtitle = "Brick-oven crimson banner & artisan wood-fired pie cards",
            previewDrawableName = "theme_preview_pizzeria",
            defaultVenueType = "Pizzeria",
            defaultLayoutMode = StorefrontLayoutMode.LIST,
            defaultAccentHex = "#B91C1C",
            backgroundColor = Color(0xFFFDF5F3),
            surfaceColor = Color(0xFFFFFFFF),
            secondarySurfaceColor = Color(0xFFFCE8E4),
            borderColor = Color(0xFFF2CBC3),
            textPrimary = Color(0xFF2B120E),
            textSecondary = Color(0xFF6B3F37),
            cardRadiusDp = 16,
            imageHeightDp = 84,
            buttonStyle = StorefrontButtonStyle.ROUNDED,
            fontFamily = FontFamily.Serif,
            isPremium = false,
            sampleBrandName = "Crust & Flame",
            styleTag = "Wood-Fired"
        ),
        StorefrontThemeSpec(
            id = "custom-background",
            name = "Custom Background",
            subtitle = "Upload your own venue photo backdrop behind crisp floating menu cards",
            previewDrawableName = "theme_preview_custom_background",
            defaultVenueType = "Custom Background",
            defaultLayoutMode = StorefrontLayoutMode.LIST,
            defaultAccentHex = "#1F2937",
            backgroundColor = Color(0xFF181512),
            surfaceColor = Color(0xFFFFFFFF),
            secondarySurfaceColor = Color(0xFF2A241F),
            borderColor = Color(0xFF423930),
            textPrimary = Color(0xFF18181B),
            textSecondary = Color(0xFF52525B),
            cardRadiusDp = 18,
            imageHeightDp = 84,
            buttonStyle = StorefrontButtonStyle.PILL,
            fontFamily = FontFamily.SansSerif,
            isDarkTheme = true,
            isPremium = true,
            premiumPriceInr = 799,
            sampleBrandName = "Your Restaurant",
            styleTag = "Custom Theme"
        )
    )

    val allowedThemeIds: Set<String> = themes.map { it.id }.toSet()

    fun isAllowedThemeId(themeId: String): Boolean =
        themes.any { it.id.equals(themeId.trim(), ignoreCase = true) }

    fun findById(themeId: String): StorefrontThemeSpec =
        themes.firstOrNull { it.id.equals(themeId.trim(), ignoreCase = true) }
            ?: themes.first { it.id == "restaurant" }

    fun parseHexColor(hex: String, fallback: Color = Color(0xFF10B981)): Color {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6 && clean.length != 8) return fallback
        return runCatching {
            val value = clean.toLong(16)
            if (clean.length == 6) {
                Color(0xFF000000L or value)
            } else {
                Color(value)
            }
        }.getOrElse { fallback }
    }

    fun isValidHexColor(hex: String): Boolean {
        val clean = hex.trim()
        return Regex("^#[0-9A-Fa-f]{6}$").matches(clean)
    }

    fun contrastTextOn(background: Color): Color {
        val luminance = (0.299f * background.red + 0.587f * background.green + 0.114f * background.blue)
        return if (luminance > 0.6f) Color(0xFF111827) else Color.White
    }

    fun buildCustomerMenuPwaUrl(serverBaseUrl: String, businessSlug: String): String? {
        val cleanSlug = businessSlug.trim()
        if (cleanSlug.isEmpty()) return null
        val parsed = runCatching { URI(serverBaseUrl.trim()) }.getOrNull() ?: return null
        if (!parsed.scheme.equals("https", ignoreCase = true)) return null
        val rawHost = parsed.host?.takeIf { it.isNotBlank() } ?: return null
        val customerHost = if (rawHost.startsWith("api.", ignoreCase = true)) {
            rawHost.substring(4)
        } else {
            rawHost
        }
        val encodedSlug = URLEncoder.encode(cleanSlug, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        return "https://$customerHost/$encodedSlug"
    }

    /**
     * Generates a tamper-resistant multi-tenant table QR ordering link matching the
     * Acropin Customer Menu web app's ?business=<id>&t=<opaque_token> contract.
     */
    fun buildTableQrUrl(
        serverBaseUrl: String,
        businessKey: String,
        tableToken: String
    ): String {
        val parsed = runCatching { URI(serverBaseUrl.trim()) }.getOrNull()
        val rawHost = parsed?.host?.takeIf { it.isNotBlank() } ?: "acropin.com"
        val customerHost = if (rawHost.startsWith("api.", ignoreCase = true)) {
            rawHost.substring(4)
        } else {
            rawHost
        }
        val scheme = if (parsed?.scheme.equals("https", ignoreCase = true)) "https" else "https"
        val encodedKey = URLEncoder.encode(businessKey.trim().ifEmpty { "rest_acropin_01" }, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        val encodedToken = URLEncoder.encode(tableToken.trim(), StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        return "$scheme://$customerHost/?business=$encodedKey&t=$encodedToken"
    }

    /**
     * Generates a time-bound rotating approval QR URL scanned by the customer's phone
     * to verify and approve an order with the restaurant counter/owner.
     */
    fun buildOrderApprovalQrUrl(
        serverBaseUrl: String,
        businessKey: String,
        approvalToken: String,
        shortCode: String,
        orderId: String? = null,
        tableNumber: String? = null,
        staffId: String? = null,
        staffRole: String? = null
    ): String {
        val parsed = runCatching { URI(serverBaseUrl.trim()) }.getOrNull()
        val rawHost = parsed?.host?.takeIf { it.isNotBlank() } ?: "acropin.com"
        val customerHost = if (rawHost.startsWith("api.", ignoreCase = true)) {
            rawHost.substring(4)
        } else {
            rawHost
        }
        val enc: (String) -> String = { raw ->
            URLEncoder.encode(raw.trim(), StandardCharsets.UTF_8.name()).replace("+", "%20")
        }
        val params = buildList {
            add("business=${enc(businessKey.ifBlank { "rest_acropin_01" })}")
            add("token=${enc(approvalToken)}")
            add("code=${enc(shortCode)}")
            if (!orderId.isNullOrBlank()) {
                add("orderId=${enc(orderId)}")
            }
            if (!tableNumber.isNullOrBlank()) {
                add("table=${enc(tableNumber)}")
            }
            if (!staffId.isNullOrBlank()) {
                add("staffId=${enc(staffId)}")
            }
            if (!staffRole.isNullOrBlank()) {
                add("staffRole=${enc(staffRole)}")
            }
        }.joinToString("&")
        return "https://$customerHost/approve-order?$params"
    }

    data class SeededVenuePreset(
        val slug: String,
        val displayName: String,
        val venueType: String,
        val defaultThemeId: String
    )

    val seededVenues: List<SeededVenuePreset> = listOf(
        SeededVenuePreset("saffron-timber", "Saffron & Timber", "Restaurant", "restaurant"),
        SeededVenuePreset("green-bowl", "Green Bowl", "Healthy Food", "healthy-food"),
        SeededVenuePreset("roast-bloom", "Roast & Bloom", "Café", "cafe"),
        SeededVenuePreset("crumb-velvet", "Sweet Bites", "Bakery", "bakery"),
        SeededVenuePreset("press-pulp", "Press & Pulp", "Juice Bar", "juice-bar"),
        SeededVenuePreset("smash-crisp", "Burger Hub", "Quick Service (QSR)", "qsr"),
        SeededVenuePreset("crust-flame", "Crust & Flame", "Pizzeria", "pizzeria")
    )
}
