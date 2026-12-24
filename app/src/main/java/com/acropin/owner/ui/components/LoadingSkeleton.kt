package com.acropin.owner.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Delays full-screen skeleton visibility so instant cached loads do not flash a placeholder.
 * Existing cached content always remains visible during background refreshes.
 */
@Composable
fun rememberDelayedSkeletonVisibility(
    isLoading: Boolean,
    hasContent: Boolean,
    delayMillis: Long = 160L
): Boolean {
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(isLoading, hasContent, delayMillis) {
        visible = false
        if (isLoading && !hasContent) {
            delay(delayMillis)
            visible = isLoading && !hasContent
        }
    }

    return visible
}

@Composable
internal fun rememberShimmerPhase(): Float {
    val transition = rememberInfiniteTransition(label = "owner_skeleton_shimmer")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "owner_skeleton_phase"
    )
    return phase
}

@Composable
internal fun SkeletonBlock(
    phase: Float,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    baseColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
    highlightColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.17f)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                val widthPx = size.width.coerceAtLeast(1f)
                val travel = widthPx * 1.85f
                val startX = -widthPx * 0.85f + travel * phase
                val brush = Brush.linearGradient(
                    colors = listOf(baseColor, highlightColor, baseColor),
                    start = Offset(startX, 0f),
                    end = Offset(startX + widthPx * 0.9f, size.height)
                )
                onDrawBehind { drawRect(brush) }
            }
    )
}

@Composable
internal fun OrderCountSkeletonPill(
    darkTheme: Boolean,
    width: Dp = 68.dp,
    height: Dp = 24.dp,
    baseColor: Color? = null,
    highlightColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val phase = rememberShimmerPhase()
    val resolvedBase = baseColor ?: if (darkTheme) {
        Color(0xFF47371B).copy(alpha = 0.65f)
    } else {
        Color(0xFFE8CD96).copy(alpha = 0.45f)
    }
    val resolvedHighlight = highlightColor ?: if (darkTheme) {
        Color(0xFFF5C96B).copy(alpha = 0.38f)
    } else {
        Color(0xFFFFFBF2).copy(alpha = 0.92f)
    }
    SkeletonBlock(
        phase = phase,
        modifier = modifier.size(width = width, height = height),
        shape = RoundedCornerShape(50),
        baseColor = resolvedBase,
        highlightColor = resolvedHighlight
    )
}

/**
 * Shimmer skeleton matching the inner sticker KPI tiles, frosted readout strip,
 * and smooth spline chart inside [WeeklyRevenueTrendCard].
 */
@Composable
internal fun DailyRevenueCardContentSkeleton(
    darkTheme: Boolean,
    slotCount: Int = 7,
    modifier: Modifier = Modifier
) {
    val phase = rememberShimmerPhase()

    // Sapphire-Platinum Settled Revenue Tile tokens
    val revRimColor = if (darkTheme) Color(0xFF334778) else Color.White
    val revClayTop = if (darkTheme) Color(0xFF1A2542) else Color(0xFFF8FAFF)
    val revClayBottom = if (darkTheme) Color(0xFF121A30) else Color(0xFFE9EFFD)
    val revBorderColor = if (darkTheme) Color(0xFF364B7D) else Color(0xFFC7D6FB)
    val revBase = if (darkTheme) Color(0xFF3B4F82).copy(alpha = 0.45f) else Color(0xFFBACDF8).copy(alpha = 0.55f)
    val revHighlight = if (darkTheme) Color(0xFF7E9CFF).copy(alpha = 0.38f) else Color(0xFFFFFFFF).copy(alpha = 0.90f)

    // Warm Champagne Gold Orders Tile tokens
    val ordRimColor = if (darkTheme) Color(0xFF594422) else Color.White
    val ordClayTop = if (darkTheme) Color(0xFF2B2214) else Color(0xFFFFFDF7)
    val ordClayBottom = if (darkTheme) Color(0xFF1E170D) else Color(0xFFFAEDCF)
    val ordBorderColor = if (darkTheme) Color(0xFF5C4726) else Color(0xFFE8CD96)
    val ordBase = if (darkTheme) Color(0xFF5E4722).copy(alpha = 0.48f) else Color(0xFFE4C585).copy(alpha = 0.48f)
    val ordHighlight = if (darkTheme) Color(0xFFF5C96B).copy(alpha = 0.34f) else Color(0xFFFFFDF8).copy(alpha = 0.92f)

    // Frosted readout strip & chart window tokens
    val readoutRim = if (darkTheme) Color(0xFF323D54) else Color.White
    val readoutInnerBorder = if (darkTheme) Color(0xFF2B354A) else Color(0xFFDFE3EE)
    val readoutBg = if (darkTheme) Color(0xFF1D2434) else Color(0xFFF7F8FC)
    val plotSurfaceBg = if (darkTheme) Color(0xFF0F1420) else Color(0xFFFFFFFF)
    val plotSurfaceBorder = if (darkTheme) Color(0xFF242D40) else Color(0xFFE4E7F0)
    val gridColor = if (darkTheme) Color(0xFF1E2638) else Color(0xFFEDF0F6)
    val baselineColor = if (darkTheme) Color(0xFF2E3A54) else Color(0xFFD5DCE8)
    val neutralBase = if (darkTheme) Color(0xFF2B344A).copy(alpha = 0.72f) else Color(0xFFE2E6F0).copy(alpha = 0.75f)
    val neutralHighlight = if (darkTheme) Color(0xFF425072).copy(alpha = 0.72f) else Color(0xFFF6F8FC).copy(alpha = 0.95f)
    val waveAccent = if (darkTheme) Color(0xFF7B9BFF) else Color(0xFF4C6BE0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading daily revenue and order counts" },
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        // Dual Contrasted Sticker KPI Tile Skeletons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Tile 1: Settled Revenue Sticker Skeleton
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = revRimColor,
                shadowElevation = if (darkTheme) 4.dp else 3.dp,
                modifier = Modifier
                    .weight(1.15f)
                    .testTag("daily_revenue_settled_skeleton")
            ) {
                Box(modifier = Modifier.padding(2.dp)) {
                    ClaymorphicSurface(
                        clayTopColor = revClayTop,
                        clayBottomColor = revClayBottom,
                        borderColor = revBorderColor,
                        borderWidth = 1.dp,
                        cornerRadius = 16.dp,
                        darkTheme = darkTheme,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SkeletonBlock(
                                    phase = phase,
                                    modifier = Modifier.size(22.dp),
                                    shape = CircleShape,
                                    baseColor = revBase,
                                    highlightColor = revHighlight
                                )
                                SkeletonBlock(
                                    phase = phase,
                                    modifier = Modifier.width(84.dp).height(12.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    baseColor = revBase,
                                    highlightColor = revHighlight
                                )
                            }
                            SkeletonBlock(
                                phase = phase,
                                modifier = Modifier.width(104.dp).height(24.dp),
                                shape = RoundedCornerShape(8.dp),
                                baseColor = revBase,
                                highlightColor = revHighlight
                            )
                            SkeletonBlock(
                                phase = phase,
                                modifier = Modifier.width(76.dp).height(11.dp),
                                shape = RoundedCornerShape(6.dp),
                                baseColor = revBase,
                                highlightColor = revHighlight
                            )
                        }
                    }
                }
            }

            // Tile 2: Orders Count Sticker Skeleton
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ordRimColor,
                shadowElevation = if (darkTheme) 4.dp else 3.dp,
                modifier = Modifier
                    .weight(0.95f)
                    .testTag("daily_revenue_orders_skeleton")
            ) {
                Box(modifier = Modifier.padding(2.dp)) {
                    ClaymorphicSurface(
                        clayTopColor = ordClayTop,
                        clayBottomColor = ordClayBottom,
                        borderColor = ordBorderColor,
                        borderWidth = 1.dp,
                        cornerRadius = 16.dp,
                        darkTheme = darkTheme,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SkeletonBlock(
                                    phase = phase,
                                    modifier = Modifier.size(22.dp),
                                    shape = CircleShape,
                                    baseColor = ordBase,
                                    highlightColor = ordHighlight
                                )
                                SkeletonBlock(
                                    phase = phase,
                                    modifier = Modifier.width(48.dp).height(12.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    baseColor = ordBase,
                                    highlightColor = ordHighlight
                                )
                            }
                            SkeletonBlock(
                                phase = phase,
                                modifier = Modifier.width(86.dp).height(22.dp),
                                shape = RoundedCornerShape(8.dp),
                                baseColor = ordBase,
                                highlightColor = ordHighlight
                            )
                            SkeletonBlock(
                                phase = phase,
                                modifier = Modifier.width(72.dp).height(11.dp),
                                shape = RoundedCornerShape(6.dp),
                                baseColor = ordBase,
                                highlightColor = ordHighlight
                            )
                        }
                    }
                }
            }
        }

        // Selected-Slot Frosted Readout Strip Skeleton
        Surface(
            shape = RoundedCornerShape(15.dp),
            color = readoutRim,
            shadowElevation = if (darkTheme) 3.dp else 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("daily_revenue_detail_skeleton")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(1.5.dp)
                    .clip(RoundedCornerShape(13.5.dp))
                    .background(readoutBg)
                    .border(1.dp, readoutInnerBorder, RoundedCornerShape(13.5.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkeletonBlock(
                        phase = phase,
                        modifier = Modifier.size(9.dp),
                        shape = CircleShape,
                        baseColor = revBase,
                        highlightColor = revHighlight
                    )
                    SkeletonBlock(
                        phase = phase,
                        modifier = Modifier.width(108.dp).height(13.dp),
                        shape = RoundedCornerShape(6.dp),
                        baseColor = neutralBase,
                        highlightColor = neutralHighlight
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkeletonBlock(
                        phase = phase,
                        modifier = Modifier.width(50.dp).height(15.dp),
                        shape = RoundedCornerShape(6.dp),
                        baseColor = revBase,
                        highlightColor = revHighlight
                    )
                    SkeletonBlock(
                        phase = phase,
                        modifier = Modifier.width(58.dp).height(22.dp),
                        shape = RoundedCornerShape(50),
                        baseColor = ordBase,
                        highlightColor = ordHighlight
                    )
                }
            }
        }

        // Fintech Spline Chart Stage Skeleton
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = plotSurfaceBg,
            border = BorderStroke(1.dp, plotSurfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("daily_revenue_chart_skeleton")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkeletonBlock(
                        phase = phase,
                        modifier = Modifier.width(132.dp).height(11.dp),
                        shape = RoundedCornerShape(6.dp),
                        baseColor = neutralBase,
                        highlightColor = neutralHighlight
                    )
                    SkeletonBlock(
                        phase = phase,
                        modifier = Modifier.width(62.dp).height(11.dp),
                        shape = RoundedCornerShape(6.dp),
                        baseColor = revBase,
                        highlightColor = revHighlight
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    // Y-axis scale label skeletons
                    Column(
                        modifier = Modifier
                            .height(162.dp)
                            .padding(end = 8.dp, top = 26.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        SkeletonBlock(
                            phase = phase,
                            modifier = Modifier.width(32.dp).height(10.dp),
                            shape = RoundedCornerShape(4.dp),
                            baseColor = neutralBase,
                            highlightColor = neutralHighlight
                        )
                        SkeletonBlock(
                            phase = phase,
                            modifier = Modifier.width(28.dp).height(10.dp),
                            shape = RoundedCornerShape(4.dp),
                            baseColor = neutralBase,
                            highlightColor = neutralHighlight
                        )
                        SkeletonBlock(
                            phase = phase,
                            modifier = Modifier.width(18.dp).height(10.dp),
                            shape = RoundedCornerShape(4.dp),
                            baseColor = neutralBase,
                            highlightColor = neutralHighlight
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        // Shimmering Spline Wave Silhouette
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(162.dp)
                        ) {
                            val topPad = 30.dp.toPx()
                            val bottomPad = 8.dp.toPx()
                            val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                            val baselineY = topPad + plotHeight

                            listOf(0f, 0.5f, 1f).forEachIndexed { idx, r ->
                                val yPos = topPad + plotHeight * r
                                val isBase = idx == 2
                                drawLine(
                                    color = if (isBase) baselineColor else gridColor,
                                    start = Offset(0f, yPos),
                                    end = Offset(size.width, yPos),
                                    strokeWidth = if (isBase) 1.2.dp.toPx() else 0.85.dp.toPx()
                                )
                            }

                            val waveAnchors = listOf(
                                Offset(size.width * 0.06f, topPad + plotHeight * 0.64f),
                                Offset(size.width * 0.24f, topPad + plotHeight * 0.42f),
                                Offset(size.width * 0.43f, topPad + plotHeight * 0.54f),
                                Offset(size.width * 0.62f, topPad + plotHeight * 0.26f),
                                Offset(size.width * 0.80f, topPad + plotHeight * 0.36f),
                                Offset(size.width * 0.95f, topPad + plotHeight * 0.22f)
                            )

                            val splinePath = Path().apply {
                                moveTo(waveAnchors.first().x, waveAnchors.first().y)
                                for (i in 0 until waveAnchors.lastIndex) {
                                    val p0 = waveAnchors[i]
                                    val p1 = waveAnchors[i + 1]
                                    val midX = (p0.x + p1.x) * 0.5f
                                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                }
                            }
                            val areaPath = Path().apply {
                                addPath(splinePath)
                                lineTo(waveAnchors.last().x, baselineY)
                                lineTo(waveAnchors.first().x, baselineY)
                                close()
                            }

                            val travel = size.width * 1.85f
                            val startX = -size.width * 0.85f + travel * phase
                            val shimmerWaveBrush = Brush.horizontalGradient(
                                colors = listOf(
                                    waveAccent.copy(alpha = 0.16f),
                                    waveAccent.copy(alpha = 0.48f),
                                    waveAccent.copy(alpha = 0.16f)
                                ),
                                startX = startX,
                                endX = startX + size.width * 0.85f
                            )

                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        waveAccent.copy(alpha = if (darkTheme) 0.16f else 0.12f),
                                        Color.Transparent
                                    ),
                                    startY = topPad,
                                    endY = baselineY
                                )
                            )
                            drawPath(
                                path = splinePath,
                                brush = shimmerWaveBrush,
                                style = Stroke(
                                    width = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        // X-Axis Slot + Order Count Shimmers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(slotCount.coerceIn(4, 7)) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    SkeletonBlock(
                                        phase = phase,
                                        modifier = Modifier.width(26.dp).height(10.dp),
                                        shape = RoundedCornerShape(4.dp),
                                        baseColor = neutralBase,
                                        highlightColor = neutralHighlight
                                    )
                                    SkeletonBlock(
                                        phase = phase,
                                        modifier = Modifier.width(22.dp).height(8.dp),
                                        shape = RoundedCornerShape(4.dp),
                                        baseColor = ordBase,
                                        highlightColor = ordHighlight
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full Die-Cut Sticker Daily Revenue Card Skeleton for cold-start loading states.
 */
@Composable
fun DailyRevenueCardSkeleton(
    darkTheme: Boolean,
    slotCount: Int = 7,
    modifier: Modifier = Modifier
) {
    val phase = rememberShimmerPhase()
    val outerStickerRim = if (darkTheme) Color(0xFF333E54) else Color.White
    val stickerInnerBorder = if (darkTheme) Color(0xFF2B3448) else Color(0xFFE0DDD4)
    val clayTopColor = if (darkTheme) Color(0xFF202737) else Color(0xFFFFFFFF)
    val clayBottomColor = if (darkTheme) Color(0xFF141925) else Color(0xFFF3F1EC)
    val revBase = if (darkTheme) Color(0xFF3B4F82).copy(alpha = 0.45f) else Color(0xFFBACDF8).copy(alpha = 0.55f)
    val revHighlight = if (darkTheme) Color(0xFF7E9CFF).copy(alpha = 0.38f) else Color(0xFFFFFFFF).copy(alpha = 0.90f)
    val neutralBase = if (darkTheme) Color(0xFF2B344A).copy(alpha = 0.72f) else Color(0xFFE2E6F0).copy(alpha = 0.75f)
    val neutralHighlight = if (darkTheme) Color(0xFF425072).copy(alpha = 0.72f) else Color(0xFFF6F8FC).copy(alpha = 0.95f)

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = outerStickerRim,
        border = BorderStroke(1.dp, stickerInnerBorder),
        shadowElevation = if (darkTheme) 10.dp else 7.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_revenue_loading_skeleton")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp)
        ) {
            ClaymorphicSurface(
                clayTopColor = clayTopColor,
                clayBottomColor = clayBottomColor,
                borderColor = stickerInnerBorder,
                borderWidth = 1.dp,
                cornerRadius = 23.dp,
                darkTheme = darkTheme,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SkeletonBlock(
                                phase = phase,
                                modifier = Modifier.size(26.dp),
                                shape = CircleShape,
                                baseColor = revBase,
                                highlightColor = revHighlight
                            )
                            SkeletonBlock(
                                phase = phase,
                                modifier = Modifier.width(108.dp).height(18.dp),
                                shape = RoundedCornerShape(7.dp),
                                baseColor = neutralBase,
                                highlightColor = neutralHighlight
                            )
                        }
                        SkeletonBlock(
                            phase = phase,
                            modifier = Modifier.width(152.dp).height(32.dp),
                            shape = RoundedCornerShape(50),
                            baseColor = neutralBase,
                            highlightColor = neutralHighlight
                        )
                    }

                    DailyRevenueCardContentSkeleton(
                        darkTheme = darkTheme,
                        slotCount = slotCount
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardLoadingSkeleton(modifier: Modifier = Modifier) {
    val phase = rememberShimmerPhase()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .semantics { contentDescription = "Loading dashboard" }
            .testTag("dashboard_loading_skeleton"),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = LocalAcropinTopClearance.current + 16.dp,
            end = 16.dp,
            bottom = LocalAcropinBottomClearance.current
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SkeletonBlock(phase, Modifier.width(178.dp).height(24.dp), RoundedCornerShape(8.dp))
                DailyRevenueCardSkeleton(darkTheme = isDark)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SkeletonBlock(phase, Modifier.width(126.dp).height(19.dp), RoundedCornerShape(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(4) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(92.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                SkeletonBlock(phase, Modifier.size(26.dp), CircleShape)
                                Spacer(modifier = Modifier.height(8.dp))
                                SkeletonBlock(phase, Modifier.fillMaxWidth(0.75f).height(11.dp), RoundedCornerShape(5.dp))
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkeletonBlock(phase, Modifier.width(96.dp).height(19.dp), RoundedCornerShape(7.dp))
                    SkeletonBlock(phase, Modifier.size(22.dp), CircleShape)
                }
                repeat(2) { OrderCardSkeleton(phase) }
            }
        }
    }
}

@Composable
fun OrdersLoadingSkeleton(modifier: Modifier = Modifier) {
    val phase = rememberShimmerPhase()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                top = LocalAcropinTopClearance.current + 12.dp,
                end = 16.dp,
                bottom = LocalAcropinBottomClearance.current
            )
            .semantics { contentDescription = "Loading orders" }
            .testTag("orders_loading_skeleton"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonBlock(phase, Modifier.width(136.dp).height(26.dp), RoundedCornerShape(8.dp))
                SkeletonBlock(phase, Modifier.width(210.dp).height(13.dp), RoundedCornerShape(6.dp))
            }
            SkeletonBlock(phase, Modifier.width(78.dp).height(28.dp), RoundedCornerShape(50))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(4) {
                Surface(
                    modifier = Modifier.weight(1f).height(84.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        SkeletonBlock(phase, Modifier.size(28.dp), CircleShape)
                        Spacer(modifier = Modifier.height(8.dp))
                        SkeletonBlock(phase, Modifier.width(44.dp).height(11.dp), RoundedCornerShape(5.dp))
                    }
                }
            }
        }
        SkeletonBlock(phase, Modifier.fillMaxWidth().height(48.dp), RoundedCornerShape(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(64.dp, 76.dp, 92.dp, 72.dp).forEach { width ->
                SkeletonBlock(phase, Modifier.width(width).height(38.dp), RoundedCornerShape(12.dp))
            }
        }
        repeat(4) { OrderCardSkeleton(phase) }
    }
}

@Composable
private fun OrderCardSkeleton(phase: Float) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SkeletonBlock(phase, Modifier.size(52.dp), RoundedCornerShape(15.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                SkeletonBlock(phase, Modifier.fillMaxWidth(0.62f).height(15.dp))
                SkeletonBlock(phase, Modifier.fillMaxWidth(0.88f).height(12.dp))
                SkeletonBlock(phase, Modifier.fillMaxWidth(0.4f).height(12.dp))
            }
            SkeletonBlock(phase, Modifier.width(62.dp).height(24.dp), RoundedCornerShape(14.dp))
        }
    }
}
