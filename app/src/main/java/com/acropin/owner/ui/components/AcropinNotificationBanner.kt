package com.acropin.owner.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.ui.theme.AcropinChampagneCream
import com.acropin.owner.ui.theme.AcropinChampagneGold
import com.acropin.owner.ui.theme.AcropinChampagneGoldLight
import com.acropin.owner.ui.theme.AcropinChampagneText
import com.acropin.owner.ui.theme.AcropinDarkCardElevated
import com.acropin.owner.ui.theme.AcropinDeepInk
import com.acropin.owner.ui.theme.AcropinIndigo
import com.acropin.owner.ui.theme.AcropinIndigoDarkTint
import com.acropin.owner.ui.theme.AcropinIndigoWash
import com.acropin.owner.ui.theme.AcropinInkMuted
import com.acropin.owner.ui.theme.AcropinLuminousIndigo
import com.acropin.owner.ui.theme.AcropinWarmCard
import com.acropin.owner.ui.theme.OnboardingShadowColor
import com.acropin.owner.ui.theme.StatusAmberBg
import com.acropin.owner.ui.theme.StatusEmerald
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash
import com.acropin.owner.ui.theme.StatusRose
import com.acropin.owner.ui.theme.StatusRoseBg
import com.acropin.owner.ui.theme.TextSecondaryDark
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AcropinToastTone(val defaultDurationMs: Long) {
    SUCCESS(3_400L),
    INFO(3_800L),
    WARNING(4_800L),
    ERROR(5_400L)
}

@Immutable
data class AcropinToastPayload(
    val message: String,
    val title: String,
    val tone: AcropinToastTone,
    val durationMs: Long = tone.defaultDurationMs
)

@Immutable
private data class ToastVisualTokens(
    val icon: ImageVector,
    val accent: Color,
    val titleColor: Color,
    val badgeBg: Color,
    val cardBg: Color,
    val messageColor: Color,
    val closeIconColor: Color,
    val progressTrackColor: Color
)

fun classifyAcropinToast(message: String, explicitTone: AcropinToastTone? = null): AcropinToastPayload {
    val trimmed = message.trim()
    val lower = trimmed.lowercase()

    val tone = explicitTone ?: when {
        listOf(
            "not configured", "isn't set up", "failed", "could not", "unable to",
            "error", "no longer available", "no google credentials", "unavailable",
            "required", "no app could open", "valid https://"
        ).any { lower.contains(it) } -> AcropinToastTone.ERROR

        listOf(
            "cancelled", "check the highlighted", "add your restaurant details",
            "enter a valid", "first", "pending", "replace all printed", "changed",
            "turn on gps", "permission", "sold out", "do not enter"
        ).any { lower.contains(it) } -> AcropinToastTone.WARNING

        lower.contains("signed out") -> AcropinToastTone.INFO

        listOf(
            "saved", "verified", "copied", "generated", "confirmed", "added",
            "synced", "updated", "in stock", "approved", "switched to",
            "language set", "opened", "filled", "sent", "removed"
        ).any { lower.contains(it) } -> AcropinToastTone.SUCCESS

        else -> AcropinToastTone.INFO
    }

    val title = when {
        lower.contains("google sign-in") || lower.contains("google credential") || lower.contains("oauth") -> {
            when (tone) {
                AcropinToastTone.SUCCESS -> "Google connected"
                AcropinToastTone.WARNING -> "Sign-in cancelled"
                else -> "Sign-in unavailable"
            }
        }
        lower.contains("copied") -> "Copied"
        lower.contains("location") || lower.contains("gps") ->
            if (tone == AcropinToastTone.SUCCESS) "Location updated" else "Location notice"
        lower.contains("qr") ->
            if (tone == AcropinToastTone.WARNING) "Replace printed QRs" else "Table QR"
        lower.contains("synced") -> "Up to date"
        lower.contains("saved") || lower.contains("confirmed") -> "Saved"
        lower.contains("verified") || lower.contains("approved") -> "Verified"
        lower.contains("signed out") -> "Signed out"
        tone == AcropinToastTone.ERROR -> "Action needed"
        tone == AcropinToastTone.WARNING -> "Heads up"
        tone == AcropinToastTone.SUCCESS -> "Done"
        else -> "Notice"
    }

    return AcropinToastPayload(message = trimmed, title = title, tone = tone)
}

@Composable
private fun rememberToastVisualTokens(
    tone: AcropinToastTone,
    darkTheme: Boolean
): ToastVisualTokens {
    val errorColor = MaterialTheme.colorScheme.error
    return remember(tone, darkTheme, errorColor) {
        val cardBg = if (darkTheme) AcropinDarkCardElevated else AcropinWarmCard
        val messageColor = if (darkTheme) TextSecondaryDark else AcropinInkMuted
        val closeIconColor = messageColor.copy(alpha = if (darkTheme) 0.78f else 0.72f)
        val progressTrack = if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

        val (icon, accent, titleColor, badgeBg) = when (tone) {
            AcropinToastTone.SUCCESS -> Quadruple(
                Icons.Rounded.CheckCircle,
                StatusEmerald,
                if (darkTheme) lerp(StatusEmerald, Color.White, 0.42f) else StatusEmeraldLightText,
                if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash
            )
            AcropinToastTone.WARNING -> Quadruple(
                Icons.Rounded.WarningAmber,
                if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneGold,
                if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneText,
                if (darkTheme) StatusAmberBg else AcropinChampagneCream
            )
            AcropinToastTone.ERROR -> {
                val ac = if (darkTheme) errorColor else StatusRose
                Quadruple(
                    Icons.Rounded.ErrorOutline,
                    ac,
                    if (darkTheme) lerp(ac, Color.White, 0.34f) else lerp(ac, AcropinDeepInk, 0.28f),
                    if (darkTheme) StatusRoseBg else lerp(ac, Color.White, 0.90f)
                )
            }
            AcropinToastTone.INFO -> {
                val ac = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo
                Quadruple(
                    Icons.Rounded.Info,
                    ac,
                    if (darkTheme) lerp(ac, Color.White, 0.42f) else AcropinDeepInk,
                    if (darkTheme) AcropinIndigoDarkTint else AcropinIndigoWash
                )
            }
        }

        ToastVisualTokens(
            icon = icon,
            accent = accent,
            titleColor = titleColor,
            badgeBg = badgeBg,
            cardBg = cardBg,
            messageColor = messageColor,
            closeIconColor = closeIconColor,
            progressTrackColor = progressTrack
        )
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

@Composable
fun AcropinNotificationHost(
    message: String?,
    explicitTone: AcropinToastTone? = null,
    onDismiss: () -> Unit,
    bottomBaseClearance: Dp,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val imeBottomDp = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val targetBottomPadding by animateDpAsState(
        targetValue = maxOf(navBottomDp + bottomBaseClearance, imeBottomDp + 14.dp),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "acropin_notification_bottom_offset"
    )

    var visible by remember { mutableStateOf(false) }
    var displayedPayload by remember { mutableStateOf<AcropinToastPayload?>(null) }
    var payloadSequence by remember { mutableLongStateOf(0L) }

    LaunchedEffect(message, explicitTone) {
        if (!message.isNullOrBlank()) {
            displayedPayload = classifyAcropinToast(message, explicitTone)
            payloadSequence += 1L
            visible = true
        } else {
            visible = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = targetBottomPadding),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = visible && displayedPayload != null,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it + 48 }
            ) + fadeIn(tween(180)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
            ),
            exit = slideOutVertically(
                animationSpec = tween(190),
                targetOffsetY = { it + 36 }
            ) + fadeOut(tween(160)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160))
        ) {
            displayedPayload?.let { payload ->
                key(payloadSequence) {
                    AcropinNotificationBanner(
                        payload = payload,
                        onDismiss = {
                            visible = false
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AcropinNotificationBanner(
    payload: AcropinToastPayload,
    onDismiss: () -> Unit
) {
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val tokens = rememberToastVisualTokens(payload.tone, darkTheme)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var isPaused by remember { mutableStateOf(false) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    val progress = remember { Animatable(1f) }
    val dismissDistancePx = with(density) { 88.dp.toPx() }
    val dismissVerticalPx = with(density) { 48.dp.toPx() }

    LaunchedEffect(payload.tone) {
        if (payload.tone == AcropinToastTone.ERROR) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LaunchedEffect(isPaused, isDismissing) {
        if (!isPaused && !isDismissing && progress.value > 0f) {
            val remainingMs = (payload.durationMs * progress.value).roundToInt().coerceAtLeast(100)
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
            )
            if (!isDismissing && progress.value <= 0.001f) {
                isDismissing = true
                onDismiss()
            }
        }
    }

    fun snapBack() {
        scope.launch {
            val startX = offsetX
            val startY = offsetY
            Animatable(0f).animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) {
                offsetX = startX * (1f - value)
                offsetY = startY * (1f - value)
            }
            isPaused = false
        }
    }

    val dragProgress = maxOf(
        abs(offsetX) / (dismissDistancePx * 1.4f),
        offsetY.coerceAtLeast(0f) / (dismissVerticalPx * 1.5f)
    ).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(18.dp)
    val shadowColor = if (darkTheme) Color.Black.copy(alpha = 0.55f) else OnboardingShadowColor.copy(alpha = 0.14f)

    Surface(
        modifier = Modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .graphicsLayer { alpha = (1f - dragProgress * 0.55f).coerceIn(0.45f, 1f) }
            .shadow(
                elevation = if (darkTheme) 14.dp else 12.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPaused = true
                        tryAwaitRelease()
                        isPaused = false
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { isPaused = true },
                    onDragCancel = { snapBack() },
                    onDragEnd = {
                        if (abs(offsetX) > dismissDistancePx || offsetY > dismissVerticalPx) {
                            if (!isDismissing) {
                                isDismissing = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    val startX = offsetX
                                    val startY = offsetY
                                    val targetX = if (abs(offsetX) > dismissDistancePx) {
                                        startX + (if (offsetX >= 0f) 1f else -1f) * dismissDistancePx * 2.5f
                                    } else {
                                        startX
                                    }
                                    val targetY = if (offsetY > dismissVerticalPx) {
                                        startY + dismissVerticalPx * 2.2f
                                    } else {
                                        startY
                                    }
                                    Animatable(0f).animateTo(1f, tween(150)) {
                                        offsetX = startX + (targetX - startX) * value
                                        offsetY = startY + (targetY - startY) * value
                                    }
                                    onDismiss()
                                }
                            }
                        } else {
                            snapBack()
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        offsetX += dragAmount.x
                        val nextY = offsetY + dragAmount.y
                        offsetY = if (nextY < 0f) nextY * 0.22f else nextY
                    }
                )
            }
            .semantics {
                liveRegion = if (payload.tone == AcropinToastTone.ERROR) {
                    LiveRegionMode.Assertive
                } else {
                    LiveRegionMode.Polite
                }
            }
            .testTag("acropin_notification_banner"),
        shape = shape,
        color = tokens.cardBg,
        border = BorderStroke(1.dp, tokens.accent.copy(alpha = if (darkTheme) 0.36f else 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            tokens.accent.copy(alpha = if (darkTheme) 0.16f else 0.08f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(tokens.badgeBg)
                        .border(1.dp, tokens.accent.copy(alpha = if (darkTheme) 0.42f else 0.30f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tokens.icon,
                        contentDescription = payload.title,
                        tint = tokens.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = payload.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            letterSpacing = 0.1.sp
                        ),
                        color = tokens.titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("acropin_notification_title")
                    )
                    Text(
                        text = payload.message,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 18.5.sp
                        ),
                        color = tokens.messageColor,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("acropin_notification_message")
                    )
                }

                IconButton(
                    onClick = {
                        if (!isDismissing) {
                            isDismissing = true
                            onDismiss()
                        }
                    },
                    modifier = Modifier.testTag("acropin_notification_dismiss_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss notification",
                        tint = tokens.closeIconColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(tokens.progressTrackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(tokens.accent.copy(alpha = if (darkTheme) 0.85f else 0.72f))
                )
            }
        }
    }
}
