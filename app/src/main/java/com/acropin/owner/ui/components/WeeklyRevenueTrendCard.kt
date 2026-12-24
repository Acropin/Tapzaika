package com.acropin.owner.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.ui.DailyRevenuePoint
import com.acropin.owner.ui.RevenueTimeRange
import com.acropin.owner.ui.WeeklyRevenueTrendUi
import com.acropin.owner.ui.theme.*
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_CHART_SLOTS = 7

@Composable
fun WeeklyRevenueTrendCard(
    trend: WeeklyRevenueTrendUi,
    currencySymbol: String,
    darkTheme: Boolean,
    onOpenOrders: () -> Unit = {},
    selectedRange: RevenueTimeRange = trend.timeRange,
    onSelectRange: ((RevenueTimeRange) -> Unit)? = null,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier
) {
    // Outer Die-Cut Sticker Shell (Warm Alabaster Porcelain / Obsidian Slate)
    val outerStickerRim = if (darkTheme) Color(0xFF333E54) else Color.White
    val stickerInnerBorder = if (darkTheme) Color(0xFF2B3448) else Color(0xFFE0DDD4)
    val clayTopColor = if (darkTheme) Color(0xFF202737) else Color(0xFFFFFFFF)
    val clayBottomColor = if (darkTheme) Color(0xFF141925) else Color(0xFFF3F1EC)
    val cardBg = if (darkTheme) Color(0xFF181E2C) else Color(0xFFFFFFFF)

    // Tile 1: Settled Revenue Sticker (Cobalt-Sapphire / Platinum Palette)
    val revRimColor = if (darkTheme) Color(0xFF334778) else Color.White
    val revClayTop = if (darkTheme) Color(0xFF1A2542) else Color(0xFFF8FAFF)
    val revClayBottom = if (darkTheme) Color(0xFF121A30) else Color(0xFFE9EFFD)
    val revBorderColor = if (darkTheme) Color(0xFF364B7D) else Color(0xFFC7D6FB)
    val revIconBubbleBg = if (darkTheme) Color(0xFF233258) else Color(0xFFFFFFFF)
    val revIconBubbleBorder = if (darkTheme) Color(0xFF829EFF).copy(alpha = 0.45f) else Color(0xFFC7D6FB)
    val revAccentColor = if (darkTheme) Color(0xFF8CA8FF) else Color(0xFF2F4ECF)
    val revLabelColor = if (darkTheme) Color(0xFFC7D5FA) else Color(0xFF3B4968)
    val revHeadlineColor = if (darkTheme) Color(0xFFF8FAFC) else Color(0xFF121622)

    // Tile 2: Orders Sticker (Warm Burnished Champagne Gold Palette)
    val ordRimColor = if (darkTheme) Color(0xFF594422) else Color.White
    val ordClayTop = if (darkTheme) Color(0xFF2B2214) else Color(0xFFFFFDF7)
    val ordClayBottom = if (darkTheme) Color(0xFF1E170D) else Color(0xFFFAEDCF)
    val ordBorderColor = if (darkTheme) Color(0xFF5C4726) else Color(0xFFE8CD96)
    val ordIconBubbleBg = if (darkTheme) Color(0xFF3A2D19) else Color(0xFFFFFFFF)
    val ordIconBubbleBorder = if (darkTheme) Color(0xFFE6BE68).copy(alpha = 0.45f) else Color(0xFFE8CD96)
    val ordAccentColor = if (darkTheme) Color(0xFFF5C96B) else Color(0xFFA86414)
    val ordLabelColor = if (darkTheme) Color(0xFFF3DDA9) else Color(0xFF6E4B18)
    val ordHeadlineColor = if (darkTheme) Color(0xFFF8FAFC) else Color(0xFF121622)

    // Header tilted vinyl icon sticker
    val headerStickerBg = if (darkTheme) Color(0xFF1E2945) else Color(0xFFEEF2FF)
    val headerStickerRim = if (darkTheme) Color(0xFF3B4E7A) else Color.White

    // Selected-day frosted sticker strip
    val readoutBrush = remember(darkTheme) {
        if (darkTheme) {
            Brush.verticalGradient(listOf(Color(0xFF22293A), Color(0xFF1A202E)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF3F5FA)))
        }
    }
    val readoutRim = if (darkTheme) Color(0xFF323D54) else Color.White
    val readoutInnerBorder = if (darkTheme) Color(0xFF2B354A) else Color(0xFFDFE3EE)
    val orderPillBg = if (darkTheme) Color(0xFF2E2414) else Color(0xFFFEF5E2)
    val orderPillBorder = if (darkTheme) Color(0xFF5C4726) else Color(0xFFEDD4A0)
    val orderPillText = if (darkTheme) Color(0xFFF5C96B) else Color(0xFF8C510D)

    // Premium Recessed Financial Chart Window
    val plotSurfaceBg = if (darkTheme) Color(0xFF0F1420) else Color(0xFFFFFFFF)
    val plotSurfaceBorder = if (darkTheme) Color(0xFF242D40) else Color(0xFFE4E7F0)
    val gridColor = if (darkTheme) Color(0xFF1E2638) else Color(0xFFEDF0F6)
    val baselineColor = if (darkTheme) Color(0xFF2E3A54) else Color(0xFFD5DCE8)
    val axisTextColor = if (darkTheme) Color(0xFF919DB5) else Color(0xFF646E82)

    // Fintech Sapphire-Indigo Curve & Tooltip Callout
    val curvePrimaryColor = if (darkTheme) Color(0xFF7B9BFF) else Color(0xFF3554D1)
    val curveSecondaryColor = if (darkTheme) Color(0xFF38BDF8) else Color(0xFF5B7CFA)
    val tooltipBgColor = if (darkTheme) Color(0xFFEBF0FF) else Color(0xFF1F273B)
    val tooltipTextColor = if (darkTheme) Color(0xFF121829) else Color.White
    val activeDayPillBg = if (darkTheme) Color(0xFF223054) else Color(0xFFEEF2FF)
    val activeDayPillText = if (darkTheme) Color(0xFFAEC2FF) else Color(0xFF2B46B8)

    var selectedDayIndex by remember(trend.timeRange, trend.days.size) {
        mutableIntStateOf((trend.days.size - 1).coerceAtLeast(0))
    }
    val clampedIndex = selectedDayIndex.coerceIn(0, (trend.days.size - 1).coerceAtLeast(0))
    val selectedPoint: DailyRevenuePoint? = trend.days.getOrNull(clampedIndex)
    val lastPoint: DailyRevenuePoint? = trend.days.lastOrNull()

    val chartScaleMax = remember(trend) {
        val rawPeak = trend.days.maxOfOrNull { it.settledRevenue } ?: 0.0
        if (rawPeak <= 0.0) 1000.0 else niceScaleUpperBound(rawPeak)
    }

    val hasAnyRevenue = remember(trend) {
        trend.days.any { it.settledRevenue > 0.0 || it.pendingRevenue > 0.0 }
    }

    // Fluid animated KPI metrics across time-range & data changes
    val animatedTotalSettled by animateFloatAsState(
        targetValue = trend.totalSettledRevenue.toFloat(),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "kpi_total_settled"
    )
    val animatedDailyAvg by animateFloatAsState(
        targetValue = trend.dailyAverageRevenue.toFloat(),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "kpi_daily_avg"
    )
    val animatedTotalOrders by animateIntAsState(
        targetValue = trend.totalOrdersCount,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "kpi_total_orders"
    )
    val animatedLatestOrders by animateIntAsState(
        targetValue = lastPoint?.orderCount ?: 0,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "kpi_latest_orders"
    )
    val animatedSelectedRevenue by animateFloatAsState(
        targetValue = (selectedPoint?.settledRevenue ?: 0.0).toFloat(),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "selected_point_revenue"
    )
    val animatedPeakRevenue by animateFloatAsState(
        targetValue = trend.peakDayRevenue.toFloat(),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "peak_revenue"
    )
    val animatedScaleMax by animateFloatAsState(
        targetValue = chartScaleMax.toFloat(),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "chart_scale_max"
    )

    // Smooth per-slot morphing curve heights (supports Today=6, 7D=7, 30D=6 buckets)
    val animatedSlotRatios = (0 until MAX_CHART_SLOTS).map { slotIdx ->
        val targetRatio = if (hasAnyRevenue && slotIdx < trend.days.size) {
            (trend.days[slotIdx].settledRevenue / chartScaleMax).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        animateFloatAsState(
            targetValue = targetRatio,
            animationSpec = spring(
                dampingRatio = 0.80f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "chart_slot_ratio_$slotIdx"
        ).value
    }

    val slotCount = trend.days.size.coerceAtLeast(1)
    val targetActiveXRatio = (clampedIndex + 0.5f) / slotCount.toFloat()
    val targetActiveYRatio = animatedSlotRatios.getOrElse(clampedIndex) { 0f }

    val animatedActiveXRatio by animateFloatAsState(
        targetValue = targetActiveXRatio,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "active_x_ratio"
    )
    val animatedActiveYRatio by animateFloatAsState(
        targetValue = targetActiveYRatio,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "active_y_ratio"
    )

    val textMeasurer = rememberTextMeasurer()

    // Outer Die-Cut Sticker Shell
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = outerStickerRim,
        border = BorderStroke(1.dp, stickerInnerBorder),
        shadowElevation = if (darkTheme) 10.dp else 7.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_revenue_section")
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
                val peelColor = if (darkTheme) Color(0xFF2D374E) else Color(0xFFE7E4DC)
                val peelHighlight = if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.92f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = 0.82f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        .drawWithCache {
                            val peelSize = 26.dp.toPx()
                            val foldPath = Path().apply {
                                moveTo(size.width - peelSize, 0f)
                                lineTo(size.width, peelSize)
                                lineTo(size.width - peelSize * 0.85f, peelSize * 0.85f)
                                close()
                            }
                            val creaseShadow = Path().apply {
                                moveTo(size.width - peelSize, 0f)
                                lineTo(size.width - peelSize * 0.85f, peelSize * 0.85f)
                                lineTo(size.width, peelSize)
                            }
                            onDrawBehind {
                                drawPath(path = foldPath, color = peelColor.copy(alpha = 0.55f))
                                drawPath(
                                    path = creaseShadow,
                                    color = peelHighlight,
                                    style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                        .padding(horizontal = 15.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    // Header row: Daily Revenue title + fluid animated time-range pill switcher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = headerStickerBg,
                                border = BorderStroke(1.5.dp, headerStickerRim),
                                shadowElevation = if (darkTheme) 3.dp else 2.dp,
                                modifier = Modifier
                                    .size(26.dp)
                                    .graphicsLayer { rotationZ = -8f }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .border(1.dp, revBorderColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ShowChart,
                                        contentDescription = null,
                                        tint = revAccentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Daily Revenue",
                                fontFamily = DisplayFontFamily,
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.3).sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("daily_revenue_title")
                            )
                        }

                        if (onSelectRange != null) {
                            RevenueTimeRangeSegmentedPill(
                                selectedRange = selectedRange,
                                darkTheme = darkTheme,
                                onSelectRange = onSelectRange,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .widthIn(min = 144.dp, max = 166.dp)
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = isLoading,
                        transitionSpec = {
                            fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(180, easing = FastOutSlowInEasing))
                        },
                        label = "weekly_revenue_loading_state"
                    ) { loading ->
                        if (loading) {
                            DailyRevenueCardContentSkeleton(
                                darkTheme = darkTheme,
                                slotCount = if (selectedRange == RevenueTimeRange.SEVEN_DAYS) 7 else 6,
                                modifier = Modifier.testTag("weekly_revenue_loading_skeleton")
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(11.dp)
                            ) {
                    // Dual Contrasted Sticker KPI Tiles: Sapphire Settled Revenue + Champagne Orders
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Settled Revenue Sticker Card (Sapphire-Platinum)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = revRimColor,
                            shadowElevation = if (darkTheme) 4.dp else 3.dp,
                            modifier = Modifier
                                .weight(1.15f)
                                .semantics(mergeDescendants = true) {}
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
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(revIconBubbleBg)
                                                    .border(1.dp, revIconBubbleBorder, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Outlined.TrendingUp,
                                                    contentDescription = null,
                                                    tint = revAccentColor,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                            Text(
                                                text = "Settled Revenue",
                                                fontFamily = BodyFontFamily,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = revLabelColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "$currencySymbol%.0f".format(animatedTotalSettled.toDouble()),
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-0.5).sp,
                                            color = revHeadlineColor,
                                            maxLines = 1,
                                            modifier = Modifier.testTag("weekly_revenue_total")
                                        )
                                        val avgUnit = if (selectedRange == RevenueTimeRange.TODAY) "slot" else "day"
                                        Text(
                                            text = "Avg $currencySymbol%.0f / $avgUnit".format(animatedDailyAvg.toDouble()),
                                            fontFamily = BodyFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = revAccentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Orders Sticker Card (Warm Champagne Gold, tappable to jump to Orders)
                        Surface(
                            onClick = onOpenOrders,
                            shape = RoundedCornerShape(18.dp),
                            color = ordRimColor,
                            shadowElevation = if (darkTheme) 4.dp else 3.dp,
                            modifier = Modifier
                                .weight(0.95f)
                                .heightIn(min = 48.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("weekly_revenue_orders_total")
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
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(ordIconBubbleBg)
                                                    .border(1.dp, ordIconBubbleBorder, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.ShoppingBag,
                                                    contentDescription = "Total orders",
                                                    tint = ordAccentColor,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                            Text(
                                                text = "Orders",
                                                fontFamily = BodyFontFamily,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ordLabelColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val totalOrdersWord = if (trend.totalOrdersCount == 1) "order" else "orders"
                                        Text(
                                            text = "$animatedTotalOrders $totalOrdersWord",
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-0.4).sp,
                                            color = ordHeadlineColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val latestCount = lastPoint?.orderCount ?: 0
                                        val latestWord = if (latestCount == 1) "order" else "orders"
                                        val latestPrefix = when (selectedRange) {
                                            RevenueTimeRange.TODAY -> "Latest"
                                            RevenueTimeRange.SEVEN_DAYS -> "Today"
                                            RevenueTimeRange.THIRTY_DAYS -> "Recent"
                                        }
                                        Text(
                                            text = "$latestPrefix: $animatedLatestOrders $latestWord",
                                            fontFamily = BodyFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ordAccentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selected Day Frosted Sticker Strip
                    if (selectedPoint != null) {
                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = readoutRim,
                            shadowElevation = if (darkTheme) 3.dp else 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(
                                    animationSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                                .semantics(mergeDescendants = true) {}
                                .testTag("weekly_revenue_selected_detail")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(1.5.dp)
                                    .clip(RoundedCornerShape(13.5.dp))
                                    .background(readoutBrush)
                                    .border(1.dp, readoutInnerBorder, RoundedCornerShape(13.5.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(curvePrimaryColor)
                                            .border(1.5.dp, cardBg, CircleShape)
                                    )
                                    Text(
                                        text = selectedPoint.fullDateLabel,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "$currencySymbol%.0f".format(animatedSelectedRevenue.toDouble()),
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = revAccentColor
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = orderPillBg,
                                        border = BorderStroke(1.dp, orderPillBorder)
                                    ) {
                                        val orderWord = if (selectedPoint.orderCount == 1) "order" else "orders"
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                                contentDescription = null,
                                                tint = orderPillText,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "${selectedPoint.orderCount} $orderWord",
                                                fontFamily = BodyFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = orderPillText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!hasAnyRevenue || trend.days.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(plotSurfaceBg)
                                .border(1.dp, plotSurfaceBorder, RoundedCornerShape(18.dp))
                                .testTag("weekly_revenue_empty_state"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ShowChart,
                                    contentDescription = null,
                                    tint = revAccentColor,
                                    modifier = Modifier.size(28.dp)
                                )
                                val emptyLabel = when (selectedRange) {
                                    RevenueTimeRange.TODAY -> "No settled sales recorded today yet"
                                    RevenueTimeRange.SEVEN_DAYS -> "No settled sales over the past 7 days yet"
                                    RevenueTimeRange.THIRTY_DAYS -> "No settled sales over the past 30 days yet"
                                }
                                Text(
                                    text = emptyLabel,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        // Ultra-Clean Fintech Smooth Area Spline Chart Stage with Fluid Range/Selection Morphing
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = plotSurfaceBg,
                            border = BorderStroke(1.dp, plotSurfaceBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(
                                    animationSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AnimatedContent(
                                        targetState = trend.timeRange,
                                        transitionSpec = {
                                            val forward = targetState.ordinal >= initialState.ordinal
                                            val enterOffset = { fullWidth: Int -> if (forward) fullWidth / 6 else -fullWidth / 6 }
                                            val exitOffset = { fullWidth: Int -> if (forward) -fullWidth / 6 else fullWidth / 6 }
                                            (slideInHorizontally(
                                                animationSpec = tween(240, easing = FastOutSlowInEasing),
                                                initialOffsetX = enterOffset
                                            ) + fadeIn(tween(220))) togetherWith
                                                (slideOutHorizontally(
                                                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                                                    targetOffsetX = exitOffset
                                                ) + fadeOut(tween(180)))
                                        },
                                        label = "chart_trajectory_caption"
                                    ) { activeRange ->
                                        Text(
                                            text = activeRange.chartCaption,
                                            fontFamily = InterFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = axisTextColor
                                        )
                                    }
                                    Text(
                                        text = "Peak ${formatCompactCurrency(currencySymbol, animatedPeakRevenue.toDouble())}",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = revAccentColor
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    // Animated Y-axis scale labels
                                    Column(
                                        modifier = Modifier
                                            .height(162.dp)
                                            .padding(end = 8.dp, top = 26.dp, bottom = 6.dp),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = formatCompactCurrency(currencySymbol, animatedScaleMax.toDouble()),
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = axisTextColor
                                        )
                                        Text(
                                            text = formatCompactCurrency(currencySymbol, animatedScaleMax.toDouble() * 0.5),
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = axisTextColor.copy(alpha = 0.8f)
                                        )
                                        Text(
                                            text = "${currencySymbol}0",
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = axisTextColor.copy(alpha = 0.8f)
                                        )
                                    }

                                    // Smooth Area Spline + Gliding Callout Tooltip + Animated X-Axis Strip
                                    Box(modifier = Modifier.weight(1f)) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Canvas(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(162.dp)
                                                    .testTag("weekly_revenue_chart_canvas")
                                            ) {
                                                // Top headroom reserved for crisp floating tooltip pill
                                                val topPad = 30.dp.toPx()
                                                val bottomPad = 8.dp.toPx()
                                                val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                                                val baselineY = topPad + plotHeight
                                                val count = trend.days.size
                                                val slotWidth = size.width / count.toFloat()

                                                // Subtle horizontal hairline guides
                                                val gridRatios = listOf(0f, 0.5f, 1f)
                                                gridRatios.forEachIndexed { idx, r ->
                                                    val yPos = topPad + plotHeight * r
                                                    val isBase = idx == gridRatios.lastIndex
                                                    drawLine(
                                                        color = if (isBase) baselineColor else gridColor,
                                                        start = Offset(0f, yPos),
                                                        end = Offset(size.width, yPos),
                                                        strokeWidth = if (isBase) 1.2.dp.toPx() else 0.85.dp.toPx()
                                                    )
                                                }

                                                // Compute smoothly morphed vertex coordinates
                                                val coords = trend.days.indices.map { index ->
                                                    val ratio = animatedSlotRatios.getOrElse(index) { 0f }
                                                    val cx = slotWidth * (index + 0.5f)
                                                    val cy = topPad + plotHeight * (1f - ratio)
                                                    Offset(cx, cy)
                                                }

                                                // Monotone cubic spline (silky smooth, never dips below baseline)
                                                if (coords.size >= 2) {
                                                    val linePath = buildMonotoneSplinePath(coords, topPad, baselineY)
                                                    val areaPath = Path().apply {
                                                        addPath(linePath)
                                                        lineTo(coords.last().x, baselineY)
                                                        lineTo(coords.first().x, baselineY)
                                                        close()
                                                    }

                                                    // Multi-stop vertical gradient fade beneath spline
                                                    drawPath(
                                                        path = areaPath,
                                                        brush = Brush.verticalGradient(
                                                            colors = listOf(
                                                                curvePrimaryColor.copy(alpha = if (darkTheme) 0.28f else 0.20f),
                                                                curveSecondaryColor.copy(alpha = if (darkTheme) 0.10f else 0.06f),
                                                                Color.Transparent
                                                            ),
                                                            startY = topPad,
                                                            endY = baselineY
                                                        )
                                                    )

                                                    // Soft luminous glow stroke underneath main spline
                                                    drawPath(
                                                        path = linePath,
                                                        brush = Brush.horizontalGradient(
                                                            colors = listOf(curveSecondaryColor.copy(alpha = 0.22f), curvePrimaryColor.copy(alpha = 0.28f))
                                                        ),
                                                        style = Stroke(
                                                            width = 7.dp.toPx(),
                                                            cap = StrokeCap.Round,
                                                            join = StrokeJoin.Round
                                                        )
                                                    )

                                                    // Crisp horizontal-gradient primary curve stroke
                                                    drawPath(
                                                        path = linePath,
                                                        brush = Brush.horizontalGradient(
                                                            colors = listOf(curveSecondaryColor, curvePrimaryColor)
                                                        ),
                                                        style = Stroke(
                                                            width = 2.8.dp.toPx(),
                                                            cap = StrokeCap.Round,
                                                            join = StrokeJoin.Round
                                                        )
                                                    )
                                                }

                                                // Non-selected vertex markers
                                                coords.forEachIndexed { index, pt ->
                                                    if (index != clampedIndex) {
                                                        drawCircle(
                                                            color = plotSurfaceBg,
                                                            radius = 3.3.dp.toPx(),
                                                            center = pt
                                                        )
                                                        drawCircle(
                                                            color = curvePrimaryColor.copy(alpha = 0.55f),
                                                            radius = 2.dp.toPx(),
                                                            center = pt
                                                        )
                                                    }
                                                }

                                                // Gliding Active Focus Marker, Stem & Floating Tooltip Pill
                                                val activePt = Offset(
                                                    x = size.width * animatedActiveXRatio.coerceIn(0f, 1f),
                                                    y = topPad + plotHeight * (1f - animatedActiveYRatio.coerceIn(0f, 1f))
                                                )
                                                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
                                                // Horizontal reference hairline
                                                drawLine(
                                                    color = curvePrimaryColor.copy(alpha = 0.24f),
                                                    start = Offset(0f, activePt.y),
                                                    end = Offset(size.width, activePt.y),
                                                    strokeWidth = 0.9.dp.toPx(),
                                                    pathEffect = dashEffect
                                                )
                                                // Vertical stem fading cleanly to baseline
                                                drawLine(
                                                    brush = Brush.verticalGradient(
                                                        colors = listOf(
                                                            curvePrimaryColor.copy(alpha = 0.65f),
                                                            curvePrimaryColor.copy(alpha = 0.08f)
                                                        ),
                                                        startY = activePt.y,
                                                        endY = baselineY
                                                    ),
                                                    start = Offset(activePt.x, activePt.y),
                                                    end = Offset(activePt.x, baselineY),
                                                    strokeWidth = 1.5.dp.toPx()
                                                )
                                                // Luminous halo + crisp center pin
                                                drawCircle(
                                                    color = curvePrimaryColor.copy(alpha = 0.22f),
                                                    radius = 10.dp.toPx(),
                                                    center = activePt
                                                )
                                                drawCircle(
                                                    color = plotSurfaceBg,
                                                    radius = 5.5.dp.toPx(),
                                                    center = activePt
                                                )
                                                drawCircle(
                                                    color = curvePrimaryColor,
                                                    radius = 3.8.dp.toPx(),
                                                    center = activePt
                                                )

                                                // Floating Pill Value Callout gliding smoothly above active pin
                                                if (selectedPoint != null) {
                                                    val labelText = "$currencySymbol%.0f".format(animatedSelectedRevenue.toDouble())
                                                    val layoutResult = textMeasurer.measure(
                                                        text = labelText,
                                                        style = TextStyle(
                                                            fontFamily = DisplayFontFamily,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = tooltipTextColor
                                                        )
                                                    )
                                                    val hPad = 8.dp.toPx()
                                                    val vPad = 3.5.dp.toPx()
                                                    val pillW = layoutResult.size.width + hPad * 2f
                                                    val pillH = layoutResult.size.height + vPad * 2f
                                                    val pillX = (activePt.x - pillW * 0.5f)
                                                        .coerceIn(2.dp.toPx(), (size.width - pillW - 2.dp.toPx()).coerceAtLeast(2.dp.toPx()))
                                                    val desiredY = activePt.y - pillH - 12.dp.toPx()
                                                    val maxPillY = (baselineY - pillH - 14.dp.toPx()).coerceAtLeast(1.dp.toPx())
                                                    val pillY = desiredY.coerceIn(1.dp.toPx(), maxPillY)

                                                    drawRoundRect(
                                                        color = tooltipBgColor,
                                                        topLeft = Offset(pillX, pillY),
                                                        size = Size(pillW, pillH),
                                                        cornerRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f)
                                                    )
                                                    drawText(
                                                        textLayoutResult = layoutResult,
                                                        topLeft = Offset(pillX + hPad, pillY + vPad)
                                                    )
                                                }
                                            }

                                            // Directional Animated X-Axis Strip
                                            AnimatedContent(
                                                targetState = trend.timeRange,
                                                transitionSpec = {
                                                    val forward = targetState.ordinal >= initialState.ordinal
                                                    val enterOffset = { fullWidth: Int -> if (forward) fullWidth / 5 else -fullWidth / 5 }
                                                    val exitOffset = { fullWidth: Int -> if (forward) -fullWidth / 5 else fullWidth / 5 }
                                                    (slideInHorizontally(
                                                        animationSpec = tween(260, easing = FastOutSlowInEasing),
                                                        initialOffsetX = enterOffset
                                                    ) + fadeIn(tween(240))) togetherWith
                                                        (slideOutHorizontally(
                                                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                                                            targetOffsetX = exitOffset
                                                        ) + fadeOut(tween(180)))
                                                },
                                                label = "x_axis_labels_transition"
                                            ) { _ ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    trend.days.forEachIndexed { index, point ->
                                                        val isSelected = index == clampedIndex
                                                        val pillBg by animateColorAsState(
                                                            targetValue = if (isSelected) activeDayPillBg else Color.Transparent,
                                                            animationSpec = tween(220),
                                                            label = "day_pill_bg_$index"
                                                        )
                                                        val labelColor by animateColorAsState(
                                                            targetValue = if (isSelected) activeDayPillText else axisTextColor,
                                                            animationSpec = tween(220),
                                                            label = "day_label_color_$index"
                                                        )
                                                        Column(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(pillBg)
                                                                .padding(vertical = 4.dp, horizontal = 2.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally
                                                        ) {
                                                            Text(
                                                                text = point.shortDayLabel,
                                                                fontFamily = if (isSelected) DisplayFontFamily else BodyFontFamily,
                                                                fontSize = 11.sp,
                                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                                color = labelColor,
                                                                textAlign = TextAlign.Center,
                                                                maxLines = 1
                                                            )
                                                            Text(
                                                                text = "${point.orderCount} ord",
                                                                fontFamily = InterFontFamily,
                                                                fontSize = 9.5.sp,
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                                color = if (isSelected) revAccentColor else axisTextColor.copy(alpha = 0.72f),
                                                                textAlign = TextAlign.Center,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Unified Full-Height Column Tap Overlay
                                        Row(modifier = Modifier.matchParentSize()) {
                                            trend.days.forEachIndexed { index, point ->
                                                val interactionSource = remember { MutableInteractionSource() }
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .minimumInteractiveComponentSize()
                                                        .semantics {
                                                            contentDescription =
                                                                "${point.fullDateLabel}, $currencySymbol${point.settledRevenue.roundToInt()}, ${point.orderCount} orders"
                                                        }
                                                        .clickable(
                                                            interactionSource = interactionSource,
                                                            indication = null,
                                                            role = Role.Tab,
                                                            onClick = { selectedDayIndex = index }
                                                        )
                                                        .testTag("weekly_revenue_day_$index")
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
                    }
                }
            }
        }
    }
}

@Composable
private fun RevenueTimeRangeSegmentedPill(
    selectedRange: RevenueTimeRange,
    darkTheme: Boolean,
    onSelectRange: (RevenueTimeRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val entries = RevenueTimeRange.entries
    val trackBg = if (darkTheme) Color(0xFF101624) else Color(0xFFF0F2F7)
    val trackBorder = if (darkTheme) Color(0xFF283248) else Color(0xFFDFE3EC)
    val indicatorBg = if (darkTheme) Color(0xFF223054) else Color.White
    val indicatorBorder = if (darkTheme) Color(0xFF42598F) else Color(0xFFD0D9EE)
    val activeText = if (darkTheme) Color(0xFFAEC2FF) else Color(0xFF2742B2)
    val inactiveText = if (darkTheme) Color(0xFF8C98B0) else Color(0xFF5D677B)

    // Outer 48.dp touch container enclosing a crisp 32.dp visual segmented track
    BoxWithConstraints(
        modifier = modifier.height(48.dp),
        contentAlignment = Alignment.Center
    ) {
        val innerPadding = 3.dp
        val visualTrackWidth = maxWidth
        val tabWidth = ((visualTrackWidth - innerPadding * 2) / entries.size.toFloat()).coerceAtLeast(36.dp)
        val indicatorOffset by animateDpAsState(
            targetValue = tabWidth * selectedRange.ordinal,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "range_pill_indicator_offset"
        )

        // Visual capsule backdrop
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(RoundedCornerShape(50))
                .background(trackBg)
                .border(1.dp, trackBorder, RoundedCornerShape(50))
                .padding(innerPadding)
        ) {
            // Sliding elevated indicator pill
            Surface(
                shape = RoundedCornerShape(50),
                color = indicatorBg,
                border = BorderStroke(1.dp, indicatorBorder),
                shadowElevation = if (darkTheme) 2.dp else 2.dp,
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
            ) {}
        }

        // Full 48.dp height interactive targets aligned over visual capsule
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = innerPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            entries.forEach { range ->
                val isSelected = range == selectedRange
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) activeText else inactiveText,
                    animationSpec = tween(200),
                    label = "range_label_color_${range.name}"
                )
                val tag = when (range) {
                    RevenueTimeRange.TODAY -> "revenue_range_today"
                    RevenueTimeRange.SEVEN_DAYS -> "revenue_range_7d"
                    RevenueTimeRange.THIRTY_DAYS -> "revenue_range_30d"
                }
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            selected = isSelected
                            contentDescription = "Show ${range.chartCaption}"
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelectRange(range) }
                        )
                        .testTag(tag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = range.shortLabel,
                        fontFamily = if (isSelected) DisplayFontFamily else BodyFontFamily,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Computes a smooth, overshoot-free cubic spline path across daily revenue vertices.
 */
private fun buildMonotoneSplinePath(
    points: List<Offset>,
    minY: Float,
    maxY: Float
): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    if (points.size == 1) return path

    val n = points.size
    val tangents = FloatArray(n)
    for (i in 0 until n) {
        val prev = points[(i - 1).coerceAtLeast(0)]
        val next = points[(i + 1).coerceAtMost(n - 1)]
        val dx = (next.x - prev.x).coerceAtLeast(1f)
        val rawSlope = (next.y - prev.y) / dx
        // Dampen slope at local extrema to keep curve clean and non-overshooting
        tangents[i] = if (i in 1 until n - 1) {
            val leftDy = points[i].y - points[i - 1].y
            val rightDy = points[i + 1].y - points[i].y
            if ((leftDy >= 0f && rightDy <= 0f) || (leftDy <= 0f && rightDy >= 0f)) 0f else rawSlope
        } else {
            rawSlope * 0.5f
        }
    }

    for (i in 0 until n - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val segDx = (p1.x - p0.x) / 3f
        val c1y = (p0.y + tangents[i] * segDx).coerceIn(minY, maxY)
        val c2y = (p1.y - tangents[i + 1] * segDx).coerceIn(minY, maxY)
        path.cubicTo(
            p0.x + segDx, c1y,
            p1.x - segDx, c2y,
            p1.x, p1.y
        )
    }
    return path
}

private fun niceScaleUpperBound(maxVal: Double): Double {
    if (maxVal <= 0.0) return 1000.0
    val raw = maxVal * 1.15
    val magnitude = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(raw)))
    val normalized = raw / magnitude
    val niceNormalized = when {
        normalized <= 1.2 -> 1.2
        normalized <= 1.5 -> 1.5
        normalized <= 2.0 -> 2.0
        normalized <= 2.5 -> 2.5
        normalized <= 3.0 -> 3.0
        normalized <= 4.0 -> 4.0
        normalized <= 5.0 -> 5.0
        normalized <= 6.0 -> 6.0
        normalized <= 8.0 -> 8.0
        else -> 10.0
    }
    return max(niceNormalized * magnitude, 100.0)
}

private fun formatCompactCurrency(symbol: String, value: Double): String {
    return if (value >= 1000.0) {
        val k = value / 1000.0
        if (k % 1.0 == 0.0) "$symbol${k.toInt()}k" else "$symbol%.1fk".format(k)
    } else {
        "$symbol${value.roundToInt()}"
    }
}
