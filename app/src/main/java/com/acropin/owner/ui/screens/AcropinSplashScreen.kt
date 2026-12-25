package com.acropin.owner.ui.screens

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Icecream
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalPizza
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.RamenDining
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.acropin.owner.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

internal val AcropinSplashCreamTop = Color(0xFFFDF6E9)
internal val AcropinSplashCreamBottom = Color(0xFFF5EBCE)
private val SplashWarmGoldGlow = Color(0xFFE6BE68)
private val SplashMonoFoodTint = Color(0xFF3E352B)
private val LogoEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val SPLASH_SAFETY_TIMEOUT_MS = 3_500L

private data class FloatingFoodItem(
    val icon: ImageVector,
    val xFraction: Float,
    val yFraction: Float,
    val sizeDp: Dp,
    val rotationDeg: Float,
    val alpha: Float,
    val phaseOffset: Float
)

private val FloatingRestaurantItems = listOf(
    FloatingFoodItem(Icons.Rounded.LocalCafe, -0.34f, -0.34f, 34.dp, -14f, 0.11f, 0.0f),
    FloatingFoodItem(Icons.Rounded.Cookie, 0.35f, -0.31f, 30.dp, 18f, 0.10f, 0.7f),
    FloatingFoodItem(Icons.Rounded.Restaurant, -0.38f, -0.02f, 28.dp, -8f, 0.09f, 1.4f),
    FloatingFoodItem(Icons.Rounded.BakeryDining, 0.39f, 0.03f, 34.dp, 12f, 0.10f, 2.1f),
    FloatingFoodItem(Icons.Rounded.LunchDining, -0.30f, 0.31f, 36.dp, 10f, 0.11f, 2.8f),
    FloatingFoodItem(Icons.Rounded.LocalPizza, 0.32f, 0.33f, 32.dp, -16f, 0.10f, 3.5f),
    FloatingFoodItem(Icons.Rounded.RamenDining, -0.06f, -0.40f, 30.dp, 6f, 0.09f, 4.2f),
    FloatingFoodItem(Icons.Rounded.Icecream, 0.08f, 0.39f, 28.dp, -10f, 0.09f, 4.9f)
)

@Composable
fun rememberPrefersReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale <= 0f
        } catch (_: Throwable) {
            false
        }
    }
}

@Composable
fun AcropinSplashOverlay(
    isAppInitialized: Boolean,
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = rememberPrefersReducedMotion(),
    onEntranceFinished: () -> Unit = {}
) {
    val latestOnFinished by rememberUpdatedState(onSplashFinished)
    val latestOnEntranceFinished by rememberUpdatedState(onEntranceFinished)

    val containerAlpha = remember { Animatable(1f) }
    val bgAlpha = remember(reduceMotion) { Animatable(if (reduceMotion) 1f else 0.92f) }
    val logoAlpha = remember(reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
    val logoScale = remember(reduceMotion) { Animatable(if (reduceMotion) 1f else 0.90f) }
    val logoLiftDp = remember(reduceMotion) { Animatable(if (reduceMotion) 0f else 12f) }
    val glowAlpha = remember(reduceMotion) { Animatable(if (reduceMotion) 0.85f else 0f) }
    val glowScale = remember(reduceMotion) { Animatable(if (reduceMotion) 1f else 0.88f) }

    var holdCompleted by remember(reduceMotion) { mutableStateOf(reduceMotion) }
    var timedOut by remember { mutableStateOf(false) }

    val driftProgress = if (reduceMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "splash_food_drift")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "splash_food_drift_phase"
        )
        animated
    }

    LaunchedEffect(Unit) {
        delay(SPLASH_SAFETY_TIMEOUT_MS)
        timedOut = true
    }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            bgAlpha.snapTo(1f)
            logoAlpha.snapTo(1f)
            logoScale.snapTo(1f)
            logoLiftDp.snapTo(0f)
            glowAlpha.snapTo(0.85f)
            glowScale.snapTo(1f)
            latestOnEntranceFinished()
            holdCompleted = true
        } else {
            // Fast, calm entrance (~480ms) on warm cream canvas.
            coroutineScope {
                launch {
                    bgAlpha.animateTo(1f, tween(durationMillis = 360, easing = LogoEaseOut))
                }
                launch {
                    logoAlpha.animateTo(1f, tween(durationMillis = 420, easing = LogoEaseOut))
                }
                launch {
                    logoScale.animateTo(1f, tween(durationMillis = 480, easing = LogoEaseOut))
                }
                launch {
                    logoLiftDp.animateTo(0f, tween(durationMillis = 480, easing = LogoEaseOut))
                }
                launch {
                    glowAlpha.animateTo(0.90f, tween(durationMillis = 460, delayMillis = 50, easing = FastOutSlowInEasing))
                }
                launch {
                    glowScale.animateTo(1f, tween(durationMillis = 480, easing = LogoEaseOut))
                }
            }
            latestOnEntranceFinished()
            // Brief settle hold (~320ms) instead of a long forced 1.8s wait.
            delay(320L)
            holdCompleted = true
        }
    }

    LaunchedEffect(holdCompleted, isAppInitialized, timedOut, reduceMotion) {
        if ((holdCompleted && isAppInitialized) || timedOut) {
            if (!reduceMotion) {
                coroutineScope {
                    launch {
                        containerAlpha.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
                    }
                    launch {
                        logoScale.animateTo(1.04f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
                    }
                }
            }
            latestOnFinished()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = containerAlpha.value }
            .background(AcropinSplashCreamTop)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
            .testTag("acropin_splash_screen")
    ) {
        // Warm creamy yellowish vertical gradient backdrop (replaces dark raster background image).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = bgAlpha.value }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(AcropinSplashCreamTop, AcropinSplashCreamBottom)
                    )
                )
                .testTag("acropin_splash_background")
        )

        // Subtle monochrome floating restaurant items (meals, cookies, coffee, pizza, etc.)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            val minSafeDimension = if (maxWidth < maxHeight) maxWidth else maxHeight
            val logoSize = (minSafeDimension * 0.40f).coerceIn(132.dp, 260.dp)
            val glowSize = logoSize * 1.55f
            val iconScale = (minSafeDimension.value / 390f).coerceIn(0.85f, 1.45f)
            val spreadWidth = maxWidth.coerceAtMost(720.dp)
            val spreadHeight = maxHeight.coerceAtMost(900.dp)

            FloatingRestaurantItems.forEach { item ->
                val wave = sin(driftProgress + item.phaseOffset)
                val offsetX = spreadWidth * item.xFraction
                val offsetY = spreadHeight * item.yFraction + (wave * 7f * iconScale).dp
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = SplashMonoFoodTint.copy(alpha = item.alpha),
                    modifier = Modifier
                        .offset(x = offsetX, y = offsetY)
                        .size(item.sizeDp * iconScale)
                        .graphicsLayer {
                            rotationZ = item.rotationDeg + wave * 4f
                            alpha = bgAlpha.value
                        }
                )
            }

            Box(
                modifier = Modifier.offset(y = (-4).dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(glowSize)
                        .graphicsLayer {
                            alpha = glowAlpha.value
                            scaleX = glowScale.value
                            scaleY = glowScale.value
                        }
                        .drawWithCache {
                            val glowCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                            val radius = (size.minDimension * 0.5f).coerceAtLeast(1f)
                            val glowBrush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0.0f to SplashWarmGoldGlow.copy(alpha = 0.28f),
                                    0.5f to SplashWarmGoldGlow.copy(alpha = 0.10f),
                                    1.0f to Color.Transparent
                                ),
                                center = glowCenter,
                                radius = radius
                            )
                            onDrawBehind {
                                drawCircle(
                                    brush = glowBrush,
                                    radius = radius,
                                    center = glowCenter
                                )
                            }
                        }
                        .testTag("acropin_splash_glow")
                )

                // Real app logo icon cleanly framed inside a soft white emblem badge so it pops on cream.
                Box(
                    modifier = Modifier
                        .size(logoSize * 0.78f)
                        .graphicsLayer {
                            alpha = logoAlpha.value
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            translationY = logoLiftDp.value.dp.toPx()
                        }
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.96f)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.acropin_splash_chef_logo),
                        contentDescription = "Tapzaika logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(logoSize * 0.62f)
                            .testTag("acropin_splash_logo")
                    )
                }
            }
        }
    }
}
