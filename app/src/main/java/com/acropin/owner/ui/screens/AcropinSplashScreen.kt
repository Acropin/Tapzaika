package com.acropin.owner.ui.screens

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.acropin.owner.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

internal val AcropinSplashDarkBase = Color(0xFF060D09)
private val SplashWarmOrangeGlow = Color(0xFFFF8A1F)
private val SplashWarmAmberGlow = Color(0xFFE06900)
private val LogoEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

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
    val bgAlpha = remember(reduceMotion) { Animatable(if (reduceMotion) 1f else 0.85f) }
    val bgScale = remember(reduceMotion) { Animatable(if (reduceMotion) 1f else 1.045f) }
    val logoAlpha = remember(reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
    val logoScale = remember(reduceMotion) { Animatable(if (reduceMotion) 1f else 0.90f) }
    val logoLiftDp = remember(reduceMotion) { Animatable(if (reduceMotion) 0f else 14f) }
    val glowAlpha = remember(reduceMotion) { Animatable(if (reduceMotion) 0.9f else 0f) }
    val glowScale = remember(reduceMotion) { Animatable(if (reduceMotion) 1f else 0.84f) }

    var holdCompleted by remember(reduceMotion) { mutableStateOf(reduceMotion) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            bgAlpha.snapTo(1f)
            bgScale.snapTo(1f)
            logoAlpha.snapTo(1f)
            logoScale.snapTo(1f)
            logoLiftDp.snapTo(0f)
            glowAlpha.snapTo(0.9f)
            glowScale.snapTo(1f)
            latestOnEntranceFinished()
            holdCompleted = true
        } else {
            // Phase 1 (0-650ms): calm, silky entrance with zero competing main-content layout churn.
            coroutineScope {
                launch {
                    bgAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 520, easing = LogoEaseOut)
                    )
                }
                launch {
                    bgScale.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 650, easing = LogoEaseOut)
                    )
                }
                launch {
                    logoAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 560, easing = LogoEaseOut)
                    )
                }
                launch {
                    logoScale.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 650, easing = LogoEaseOut)
                    )
                }
                launch {
                    logoLiftDp.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 650, easing = LogoEaseOut)
                    )
                }
                launch {
                    glowAlpha.animateTo(
                        targetValue = 0.88f,
                        animationSpec = tween(
                            durationMillis = 580,
                            delayMillis = 70,
                            easing = FastOutSlowInEasing
                        )
                    )
                }
                launch {
                    glowScale.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 650, easing = LogoEaseOut)
                    )
                }
            }

            // Signal the host to mount the first destination screen while the logo rests calmly.
            latestOnEntranceFinished()

            // Phase 2 (650-1480ms): quiet ambient breathing hold (~1.5s total before exit).
            coroutineScope {
                launch {
                    glowScale.animateTo(
                        targetValue = 1.11f,
                        animationSpec = tween(durationMillis = 415, easing = FastOutSlowInEasing)
                    )
                    glowScale.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 415, easing = FastOutSlowInEasing)
                    )
                }
                launch {
                    glowAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 415, easing = FastOutSlowInEasing)
                    )
                    glowAlpha.animateTo(
                        targetValue = 0.9f,
                        animationSpec = tween(durationMillis = 415, easing = FastOutSlowInEasing)
                    )
                }
            }
            holdCompleted = true
        }
    }

    LaunchedEffect(holdCompleted, isAppInitialized, reduceMotion) {
        if (holdCompleted && isAppInitialized) {
            if (!reduceMotion) {
                // Phase 3 (300ms): gentle dissolve with subtle lift into the ready screen.
                coroutineScope {
                    launch {
                        containerAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                        )
                    }
                    launch {
                        logoScale.animateTo(
                            targetValue = 1.04f,
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                        )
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
            .background(AcropinSplashDarkBase)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
            .testTag("acropin_splash_screen")
    ) {
        Image(
            painter = painterResource(id = R.drawable.acropin_splash_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = bgAlpha.value
                    scaleX = bgScale.value
                    scaleY = bgScale.value
                }
                .testTag("acropin_splash_background")
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            val minSafeDimension = if (maxWidth < maxHeight) maxWidth else maxHeight
            val logoSize = (minSafeDimension * 0.44f).coerceIn(138.dp, 232.dp)
            val glowSize = logoSize * 1.55f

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
                                    0.0f to SplashWarmOrangeGlow.copy(alpha = 0.24f),
                                    0.45f to SplashWarmAmberGlow.copy(alpha = 0.10f),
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

                Image(
                    painter = painterResource(id = R.drawable.acropin_splash_chef_logo),
                    contentDescription = "Tapzaika logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(logoSize)
                        .graphicsLayer {
                            alpha = logoAlpha.value
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            translationY = logoLiftDp.value.dp.toPx()
                        }
                        .testTag("acropin_splash_logo")
                )
            }
        }
    }
}
