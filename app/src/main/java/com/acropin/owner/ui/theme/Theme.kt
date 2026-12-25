package com.acropin.owner.ui.theme

import android.app.Activity
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = AcropinLuminousIndigo,
    onPrimary = AcropinIndigoDeep,
    primaryContainer = AcropinIndigoDarkTint,
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = AcropinChampagneGoldLight,
    onSecondary = Color(0xFF231B07),
    secondaryContainer = Color(0xFF332914),
    onSecondaryContainer = Color(0xFFFBE9BE),
    background = AcropinDarkBgMid,
    onBackground = TextPrimaryDark,
    surface = AcropinDarkCard,
    onSurface = TextPrimaryDark,
    surfaceVariant = AcropinDarkCardElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = AcropinDarkBgBottom,
    surfaceContainerLow = AcropinDarkBgMid,
    surfaceContainer = AcropinDarkCard,
    surfaceContainerHigh = AcropinDarkCardElevated,
    surfaceContainerHighest = AcropinDarkCardElevated,
    outline = Color(0xFF3B4559),
    outlineVariant = AcropinDarkBorder,
    error = Color(0xFFFB7185),
    onError = Color(0xFF1E0B0E)
)

private val LightColorScheme = lightColorScheme(
    primary = AcropinHazyGreySlatePrimary,
    onPrimary = Color.White,
    primaryContainer = AcropinHazyGreyFillLight,
    onPrimaryContainer = AcropinHazyGreyInkLight,
    secondary = AcropinChampagneGold,
    onSecondary = Color.White,
    secondaryContainer = AcropinChampagneCream,
    onSecondaryContainer = AcropinChampagneText,
    background = AcropinWarmIvory,
    onBackground = AcropinDeepInk,
    surface = AcropinWarmCard,
    onSurface = AcropinDeepInk,
    surfaceVariant = AcropinWarmSurface,
    onSurfaceVariant = AcropinInkMuted,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = AcropinWarmIvory,
    surfaceContainer = AcropinWarmCard,
    surfaceContainerHigh = AcropinWarmCard,
    surfaceContainerHighest = AcropinWarmSurface,
    outline = Color(0xFFCCC6BA),
    outlineVariant = AcropinWarmBorder,
    error = Color(0xFFDC2626),
    onError = Color.White
)

@OptIn(ExperimentalMaterial3Api::class)
private val LightWarmRippleConfiguration = RippleConfiguration(
    color = AcropinHazyGreySlatePrimary,
    rippleAlpha = RippleAlpha(
        draggedAlpha = 0.08f,
        focusedAlpha = 0.08f,
        hoveredAlpha = 0.05f,
        pressedAlpha = 0.10f
    )
)

@OptIn(ExperimentalMaterial3Api::class)
private val DarkWarmRippleConfiguration = RippleConfiguration(
    color = Color(0xFFE6BE68),
    rippleAlpha = RippleAlpha(
        draggedAlpha = 0.10f,
        focusedAlpha = 0.10f,
        hoveredAlpha = 0.06f,
        pressedAlpha = 0.12f
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcropinTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val rippleConfig = if (darkTheme) DarkWarmRippleConfiguration else LightWarmRippleConfiguration
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalRippleConfiguration provides rippleConfig) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
