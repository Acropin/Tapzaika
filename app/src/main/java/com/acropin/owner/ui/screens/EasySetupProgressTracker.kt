package com.acropin.owner.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.ui.theme.InterFontFamily
import com.acropin.owner.ui.theme.ManropeFontFamily
import com.acropin.owner.ui.theme.OnboardingBorderDark
import com.acropin.owner.ui.theme.OnboardingBorderLight
import com.acropin.owner.ui.theme.OnboardingSelectedDark
import com.acropin.owner.ui.theme.OnboardingSelectedLight
import com.acropin.owner.ui.theme.OnboardingSlateAccentDark
import com.acropin.owner.ui.theme.OnboardingSlateAccentLight
import com.acropin.owner.ui.theme.OnboardingSurfaceDark
import com.acropin.owner.ui.theme.OnboardingSurfaceLight
import com.acropin.owner.ui.theme.StatusEmerald
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash

internal enum class EasySetupStepVisualState {
    ACTIVE,
    COMPLETED,
    PENDING
}

@Composable
internal fun EasySetupProgressTracker(
    currentStep: Int,
    step1Completed: Boolean,
    step2Completed: Boolean,
    step3Completed: Boolean,
    isReopenedFromApp: Boolean,
    darkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    saveBtnBg: Color,
    saveBtnText: Color,
    textPrimary: Color,
    textSecondary: Color,
    onStepSelected: (Int) -> Unit,
    onSkipOrClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val completedCount = listOf(step1Completed, step2Completed, step3Completed).count { it }
    val targetFraction = when {
        step3Completed -> 1f
        currentStep == 2 -> 0.90f
        currentStep == 1 -> 0.60f
        step1Completed -> 0.42f
        else -> 0.28f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "easy_setup_progress_fraction"
    )

    val stepStates = listOf(
        when {
            currentStep == 0 -> EasySetupStepVisualState.ACTIVE
            step1Completed -> EasySetupStepVisualState.COMPLETED
            else -> EasySetupStepVisualState.PENDING
        },
        when {
            currentStep == 1 -> EasySetupStepVisualState.ACTIVE
            step2Completed -> EasySetupStepVisualState.COMPLETED
            else -> EasySetupStepVisualState.PENDING
        },
        when {
            currentStep == 2 -> EasySetupStepVisualState.ACTIVE
            step3Completed -> EasySetupStepVisualState.COMPLETED
            else -> EasySetupStepVisualState.PENDING
        }
    )

    val stepTitles = listOf("Place", "Currency", "Launch")
    val eyebrowColor = if (darkTheme) OnboardingSlateAccentDark else OnboardingSlateAccentLight

    val badgeBg by animateColorAsState(
        targetValue = when {
            completedCount >= 2 -> if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash
            darkTheme -> OnboardingSelectedDark
            else -> cardBg
        },
        animationSpec = tween(durationMillis = 280),
        label = "tracker_badge_bg"
    )
    val badgeTextColor by animateColorAsState(
        targetValue = when {
            completedCount >= 2 -> if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText
            else -> textSecondary
        },
        animationSpec = tween(durationMillis = 280),
        label = "tracker_badge_text"
    )
    val trackFillColor by animateColorAsState(
        targetValue = if (completedCount == 3) StatusEmerald else saveBtnBg,
        animationSpec = tween(durationMillis = 320),
        label = "tracker_bar_color"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("easy_setup_stepper"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Minimal top status strip (replaces oversized multi-title header + heavy card wrapper)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("easy_setup_header"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUICK SETUP",
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = eyebrowColor
                )
                Text(
                    text = "·",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary
                )
                Text(
                    text = "Step ${currentStep + 1} of 3",
                    fontFamily = ManropeFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg,
                    border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = "$completedCount/3 done",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeTextColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                if (isReopenedFromApp) {
                    TextButton(
                        onClick = onSkipOrClose,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("easy_setup_close_btn")
                    ) {
                        Text(
                            text = "Close",
                            color = textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Sleek flat 3-step progressive rail
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TrackerStepPill(
                stepNumber = 1,
                label = stepTitles[0],
                state = stepStates[0],
                darkTheme = darkTheme,
                saveBtnBg = saveBtnBg,
                saveBtnText = saveBtnText,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                cardBg = cardBg,
                onClick = { onStepSelected(0) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("easy_setup_step_1_tab")
            )

            TrackerStepPill(
                stepNumber = 2,
                label = stepTitles[1],
                state = stepStates[1],
                darkTheme = darkTheme,
                saveBtnBg = saveBtnBg,
                saveBtnText = saveBtnText,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                cardBg = cardBg,
                onClick = { onStepSelected(1) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("easy_setup_step_2_tab")
            )

            TrackerStepPill(
                stepNumber = 3,
                label = stepTitles[2],
                state = stepStates[2],
                darkTheme = darkTheme,
                saveBtnBg = saveBtnBg,
                saveBtnText = saveBtnText,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                cardBg = cardBg,
                onClick = { onStepSelected(2) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("easy_setup_step_3_tab")
            )
        }

        // Smooth continuous progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(cardBorder.copy(alpha = 0.7f))
                .testTag("easy_setup_progress_bar")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress.coerceIn(0.10f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(trackFillColor)
            )
        }
    }
}

@Composable
private fun TrackerStepPill(
    stepNumber: Int,
    label: String,
    state: EasySetupStepVisualState,
    darkTheme: Boolean,
    saveBtnBg: Color,
    saveBtnText: Color,
    textPrimary: Color,
    textSecondary: Color,
    cardBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeFill = if (darkTheme) OnboardingSelectedDark else cardBg
    val completedFill = if (darkTheme) StatusEmeraldBg.copy(alpha = 0.45f) else StatusEmeraldLightWash.copy(alpha = 0.8f)
    val completedNode = if (darkTheme) Color(0xFF10B981) else StatusEmerald
    val completedBorder = if (darkTheme) StatusEmerald.copy(alpha = 0.45f) else StatusEmerald.copy(alpha = 0.35f)
    val pendingFill = Color.Transparent
    val pendingNodeFill = if (darkTheme) OnboardingSurfaceDark else OnboardingSurfaceLight
    val pendingBorder = if (darkTheme) OnboardingBorderDark else OnboardingBorderLight

    val bgColor by animateColorAsState(
        targetValue = when (state) {
            EasySetupStepVisualState.ACTIVE -> activeFill
            EasySetupStepVisualState.COMPLETED -> completedFill
            EasySetupStepVisualState.PENDING -> pendingFill
        },
        animationSpec = tween(durationMillis = 240),
        label = "pill_bg_$stepNumber"
    )
    val borderColor by animateColorAsState(
        targetValue = when (state) {
            EasySetupStepVisualState.ACTIVE -> saveBtnBg.copy(alpha = 0.65f)
            EasySetupStepVisualState.COMPLETED -> completedBorder
            EasySetupStepVisualState.PENDING -> pendingBorder.copy(alpha = 0.6f)
        },
        animationSpec = tween(durationMillis = 240),
        label = "pill_border_$stepNumber"
    )
    val nodeBg by animateColorAsState(
        targetValue = when (state) {
            EasySetupStepVisualState.ACTIVE -> saveBtnBg
            EasySetupStepVisualState.COMPLETED -> completedNode
            EasySetupStepVisualState.PENDING -> pendingNodeFill
        },
        animationSpec = tween(durationMillis = 240),
        label = "pill_node_bg_$stepNumber"
    )
    val nodeContentColor by animateColorAsState(
        targetValue = when (state) {
            EasySetupStepVisualState.ACTIVE -> saveBtnText
            EasySetupStepVisualState.COMPLETED -> Color.White
            EasySetupStepVisualState.PENDING -> textSecondary
        },
        animationSpec = tween(durationMillis = 220),
        label = "pill_node_fg_$stepNumber"
    )
    val labelColor by animateColorAsState(
        targetValue = when (state) {
            EasySetupStepVisualState.ACTIVE -> textPrimary
            EasySetupStepVisualState.COMPLETED -> if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText
            EasySetupStepVisualState.PENDING -> textSecondary
        },
        animationSpec = tween(durationMillis = 220),
        label = "pill_label_$stepNumber"
    )
    val nodeSize by animateDpAsState(
        targetValue = if (state == EasySetupStepVisualState.ACTIVE) 20.dp else 18.dp,
        animationSpec = tween(durationMillis = 220),
        label = "pill_node_size_$stepNumber"
    )
    val stateLabel = when (state) {
        EasySetupStepVisualState.ACTIVE -> "Active"
        EasySetupStepVisualState.COMPLETED -> "Completed"
        EasySetupStepVisualState.PENDING -> "Pending"
    }

    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(
                width = if (state == EasySetupStepVisualState.ACTIVE) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(50)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Tab,
                onClick = onClick
            )
            .semantics { stateDescription = stateLabel }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(nodeSize)
                .clip(CircleShape)
                .background(nodeBg)
                .border(
                    width = 1.dp,
                    color = if (state == EasySetupStepVisualState.PENDING) pendingBorder else nodeBg,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = state == EasySetupStepVisualState.COMPLETED,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f, animationSpec = tween(200))) togetherWith
                        fadeOut(tween(140))
                },
                label = "pill_icon_$stepNumber"
            ) { completed ->
                if (completed) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "$stateLabel step $stepNumber",
                        tint = nodeContentColor,
                        modifier = Modifier.size(11.dp)
                    )
                } else {
                    Text(
                        text = "$stepNumber",
                        fontSize = 10.sp,
                        fontWeight = if (state == EasySetupStepVisualState.ACTIVE) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = nodeContentColor
                    )
                }
            }
        }

        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = when (state) {
                EasySetupStepVisualState.ACTIVE -> FontWeight.Bold
                EasySetupStepVisualState.COMPLETED -> FontWeight.SemiBold
                EasySetupStepVisualState.PENDING -> FontWeight.Medium
            },
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
