package com.acropin.owner.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.PaymentState
import com.acropin.owner.ui.OwnerTab
import com.acropin.owner.ui.theme.*

val LocalAcropinTopClearance = staticCompositionLocalOf { 0.dp }
val LocalAcropinBottomClearance = staticCompositionLocalOf { 28.dp }

@Suppress("UNUSED_PARAMETER")
@Composable
fun AcropinTopBar(
    restaurantName: String,
    isOffline: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenOrders: () -> Unit = {},
    attentionCount: Int = 0
) {
    val darkPalette = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val topGlowPrimary = if (darkPalette) AcropinIndigoMid.copy(alpha = 0.24f) else AcropinChampagneCream.copy(alpha = 0.72f)
    val topGlowSecondary = if (darkPalette) AcropinLuminousIndigo.copy(alpha = 0.09f) else AcropinWarmSurface.copy(alpha = 0.75f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawWithCache {
                val glow1Center = Offset(size.width * 0.88f, size.height * 0.35f)
                val glow1Radius = (size.width * 0.48f).coerceAtLeast(1f)
                val glow1Brush = Brush.radialGradient(
                    colors = listOf(topGlowPrimary, Color.Transparent),
                    center = glow1Center,
                    radius = glow1Radius
                )
                val glow2Center = Offset(size.width * 0.65f, size.height * 0.1f)
                val glow2Radius = (size.width * 0.35f).coerceAtLeast(1f)
                val glow2Brush = Brush.radialGradient(
                    colors = listOf(topGlowSecondary, Color.Transparent),
                    center = glow2Center,
                    radius = glow2Radius
                )
                onDrawBehind {
                    drawCircle(brush = glow1Brush, radius = glow1Radius, center = glow1Center)
                    drawCircle(brush = glow2Brush, radius = glow2Radius, center = glow2Center)
                }
            }
            .testTag("acropin_top_bar")
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(8.dp)
        )
    }
}

@Composable
fun AcropinBottomNavBar(
    currentTab: OwnerTab,
    onTabSelected: (OwnerTab) -> Unit,
    pendingAttentionCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val darkPalette = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val capsuleBrush = remember(darkPalette) {
        if (darkPalette) {
            Brush.verticalGradient(
                listOf(Color(0xF51A202D), Color(0xF811151E))
            )
        } else {
            Brush.verticalGradient(
                listOf(Color(0xFFF7F6F3), Color(0xFFEBE8E1))
            )
        }
    }
    val capsuleBorderColor = if (darkPalette) Color(0xFF2D374D) else Color(0xFFD6D1C6)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("acropin_bottom_nav"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .height(66.dp),
            shape = RoundedCornerShape(32.dp),
            color = Color.Transparent,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, capsuleBorderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(capsuleBrush)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Dashboard Tab
                BottomNavItem(
                    label = "Dashboard",
                    icon = if (currentTab == OwnerTab.HOME) Icons.Filled.SpaceDashboard else Icons.Outlined.SpaceDashboard,
                    selected = currentTab == OwnerTab.HOME,
                    onClick = { onTabSelected(OwnerTab.HOME) },
                    darkPalette = darkPalette,
                    modifier = Modifier.weight(1f).testTag("nav_tab_home")
                )

                // 2. Orders Tab
                BottomNavItem(
                    label = "Orders",
                    icon = if (currentTab == OwnerTab.ORDERS) Icons.AutoMirrored.Filled.ReceiptLong else Icons.AutoMirrored.Outlined.ReceiptLong,
                    selected = currentTab == OwnerTab.ORDERS,
                    onClick = { onTabSelected(OwnerTab.ORDERS) },
                    badgeCount = pendingAttentionCount,
                    darkPalette = darkPalette,
                    modifier = Modifier.weight(1f).testTag("nav_tab_orders")
                )

                // 3. Menu Tab
                BottomNavItem(
                    label = "Menu",
                    icon = if (currentTab == OwnerTab.MENU) Icons.Filled.RestaurantMenu else Icons.Outlined.RestaurantMenu,
                    selected = currentTab == OwnerTab.MENU,
                    onClick = { onTabSelected(OwnerTab.MENU) },
                    darkPalette = darkPalette,
                    modifier = Modifier.weight(1f).testTag("nav_tab_menu")
                )

                // 4. Payment Tab
                BottomNavItem(
                    label = "Payment",
                    icon = if (currentTab == OwnerTab.PAYMENT) Icons.Filled.Payments else Icons.Outlined.Payments,
                    selected = currentTab == OwnerTab.PAYMENT,
                    onClick = { onTabSelected(OwnerTab.PAYMENT) },
                    darkPalette = darkPalette,
                    modifier = Modifier.weight(1f).testTag("nav_tab_payment")
                )

                // 5. Settings Tab
                BottomNavItem(
                    label = "Settings",
                    icon = if (currentTab == OwnerTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                    selected = currentTab == OwnerTab.SETTINGS,
                    onClick = { onTabSelected(OwnerTab.SETTINGS) },
                    darkPalette = darkPalette,
                    modifier = Modifier.weight(1f).testTag("nav_tab_settings")
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    badgeCount: Int = 0,
    darkPalette: Boolean,
    modifier: Modifier = Modifier
) {
    val activeContentColor = if (darkPalette) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight
    val inactiveColor = if (darkPalette) Color(0xFF9AA6BD) else Color(0xFF5D6370)
    val contentTint by animateColorAsState(
        targetValue = if (selected) activeContentColor else inactiveColor,
        animationSpec = tween(durationMillis = 75),
        label = "nav_item_tint"
    )
    val pillBrush = remember(darkPalette) {
        if (darkPalette) {
            Brush.linearGradient(listOf(AcropinHazyGreyTopDark, AcropinHazyGreyBottomDark))
        } else {
            Brush.linearGradient(listOf(AcropinHazyGreyTopLight, AcropinHazyGreyBottomLight))
        }
    }
    val pillBorderColor = if (darkPalette) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight

    // Outer Box fills full capsule height and column width so the entire slot is tappable immediately.
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .then(
                    if (selected) {
                        Modifier
                            .background(pillBrush)
                            .border(1.dp, pillBorderColor, RoundedCornerShape(24.dp))
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 4.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (badgeCount > 0) {
                    BadgedBox(
                        badge = {
                            Badge(
                                containerColor = StatusRose,
                                contentColor = Color.White
                            ) {
                                Text(
                                    text = badgeCount.coerceAtMost(99).toString(),
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = contentTint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = contentTint,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = label,
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = contentTint
                )
            }
        }
    }
}

@Composable
fun AcropinNavigationRail(
    currentTab: OwnerTab,
    onTabSelected: (OwnerTab) -> Unit,
    pendingAttentionCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val darkPalette = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val railBg = if (darkPalette) {
        Color(0xFF131824)
    } else {
        Color(0xFFF1EFEA)
    }
    NavigationRail(
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("acropin_navigation_rail"),
        containerColor = railBg,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        OwnerTab.entries.forEach { tab ->
            val isSelected = currentTab == tab
            val icon = when (tab) {
                OwnerTab.HOME -> if (isSelected) Icons.Filled.SpaceDashboard else Icons.Outlined.SpaceDashboard
                OwnerTab.ORDERS -> if (isSelected) Icons.AutoMirrored.Filled.ReceiptLong else Icons.AutoMirrored.Outlined.ReceiptLong
                OwnerTab.MENU -> if (isSelected) Icons.Filled.RestaurantMenu else Icons.Outlined.RestaurantMenu
                OwnerTab.PAYMENT -> if (isSelected) Icons.Filled.Payments else Icons.Outlined.Payments
                OwnerTab.SETTINGS -> if (isSelected) Icons.Filled.Settings else Icons.Outlined.Settings
            }

            NavigationRailItem(
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    if (tab == OwnerTab.ORDERS && pendingAttentionCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = StatusRose, contentColor = Color.White) {
                                    Text(
                                        pendingAttentionCount.toString(),
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        ) {
                            Icon(imageVector = icon, contentDescription = tab.title)
                        }
                    } else {
                        Icon(imageVector = icon, contentDescription = tab.title)
                    }
                },
                label = {
                    Text(
                        tab.title,
                        maxLines = 1,
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = if (darkPalette) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight,
                    selectedTextColor = if (darkPalette) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight,
                    indicatorColor = if (darkPalette) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight,
                    unselectedIconColor = if (darkPalette) Color(0xFF9AA6BD) else Color(0xFF5D6370),
                    unselectedTextColor = if (darkPalette) Color(0xFF9AA6BD) else Color(0xFF5D6370)
                )
            )
        }
    }
}

@Composable
fun OrderStatusBadge(
    status: OrderStatus,
    modifier: Modifier = Modifier
) {
    val darkPalette = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val icon = when (status) {
        OrderStatus.RECEIVED -> Icons.Default.NewReleases
        OrderStatus.IN_KITCHEN -> Icons.Default.OutdoorGrill
        OrderStatus.READY_TO_SERVE -> Icons.Default.DoneAll
        OrderStatus.DELIVERED -> Icons.Default.TakeoutDining
        OrderStatus.COMPLETED -> Icons.Default.CheckCircle
        OrderStatus.CANCELLED -> Icons.Default.Cancel
    }
    val (bgColor, fgColor, borderColor) = when (status) {
        OrderStatus.RECEIVED -> if (darkPalette)
            Triple(Color(0xFF3E2A0B), Color(0xFFFDE68A), Color(0xFFD97706))
        else
            Triple(AcropinChampagneCream, AcropinChampagneText, AcropinChampagneGold)
        OrderStatus.IN_KITCHEN -> if (darkPalette)
            Triple(Color(0xFF0E324D), Color(0xFFBAE6FD), Color(0xFF38BDF8))
        else
            Triple(Color(0xFFE0F2FE), Color(0xFF075985), Color(0xFF0284C7))
        OrderStatus.READY_TO_SERVE -> if (darkPalette)
            Triple(StatusEmeraldBg, Color(0xFFA7F3D0), StatusEmerald)
        else
            Triple(StatusEmeraldLightWash, StatusEmeraldLightText, StatusEmerald)
        OrderStatus.DELIVERED -> if (darkPalette)
            Triple(Color(0xFF3A1C59), Color(0xFFF3E8FF), Color(0xFFA855F7))
        else
            Triple(Color(0xFFEDE9FE), Color(0xFF4C1D95), Color(0xFF7C3AED))
        OrderStatus.COMPLETED -> if (darkPalette)
            Triple(Color(0xFF28303D), Color(0xFFE5E7EB), Color(0xFF6B7280))
        else
            Triple(Color(0xFFF1F0EC), Color(0xFF374151), Color(0xFFD1CFC7))
        OrderStatus.CANCELLED -> if (darkPalette)
            Triple(Color(0xFF4D1519), Color(0xFFFEE2E2), Color(0xFFEF4444))
        else
            Triple(Color(0xFFFEE2E2), Color(0xFF991B1B), Color(0xFFDC2626))
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = status.label,
                color = fgColor,
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
            )
        }
    }
}

@Composable
fun PaymentStateBadge(
    paymentState: PaymentState,
    modifier: Modifier = Modifier
) {
    val darkPalette = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val icon = when (paymentState) {
        PaymentState.UPI_VERIFIED -> Icons.Default.Verified
        PaymentState.CASH_PAID -> Icons.Default.Payments
        PaymentState.PENDING_VERIFICATION -> Icons.Default.HourglassBottom
        PaymentState.UNPAID -> Icons.Default.ErrorOutline
        PaymentState.FAILED -> Icons.Default.HighlightOff
    }
    val (bgColor, fgColor, borderColor) = when (paymentState) {
        PaymentState.UPI_VERIFIED, PaymentState.CASH_PAID -> if (darkPalette)
            Triple(StatusEmeraldBg, Color(0xFFA7F3D0), StatusEmerald)
        else
            Triple(StatusEmeraldLightWash, StatusEmeraldLightText, StatusEmerald)
        PaymentState.PENDING_VERIFICATION -> if (darkPalette)
            Triple(Color(0xFF3E2A0B), Color(0xFFFDE68A), Color(0xFFD97706))
        else
            Triple(AcropinChampagneCream, AcropinChampagneText, AcropinChampagneGold)
        PaymentState.UNPAID, PaymentState.FAILED -> if (darkPalette)
            Triple(Color(0xFF4D1519), Color(0xFFFEE2E2), Color(0xFFEF4444))
        else
            Triple(Color(0xFFFEE2E2), Color(0xFF991B1B), Color(0xFFDC2626))
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = paymentState.label,
                color = fgColor,
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
            )
        }
    }
}

@Composable
fun VegIndicator(isVeg: Boolean, modifier: Modifier = Modifier) {
    val color = if (isVeg) StatusEmerald else StatusRose
    Box(
        modifier = modifier
            .size(14.dp)
            .border(1.5.dp, color, RoundedCornerShape(3.dp))
            .padding(2.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Tactile Claymorphism container with soft convex gradient fill, inner top-left highlight rim,
 * subtle bottom-right shade rim, and ambient elevation.
 */
@Composable
fun ClaymorphicSurface(
    modifier: Modifier = Modifier,
    clayTopColor: Color,
    clayBottomColor: Color,
    borderColor: Color,
    borderWidth: Dp = 1.dp,
    cornerRadius: Dp = 22.dp,
    darkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val clayBrush = remember(clayTopColor, clayBottomColor) {
        Brush.linearGradient(
            colors = listOf(clayTopColor, clayBottomColor)
        )
    }
    val innerHighlight = if (darkTheme) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.94f)
    val innerShade = if (darkTheme) Color.Black.copy(alpha = 0.40f) else borderColor.copy(alpha = 0.48f)

    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(clayBrush)
                .then(clickModifier)
                .drawWithCache {
                    val radiusPx = cornerRadius.toPx()
                    val strokePx = 1.8.dp.toPx()
                    val highlightBrush = Brush.linearGradient(
                        colors = listOf(innerHighlight, Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.72f, size.height * 0.72f)
                    )
                    val shadeBrush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, innerShade),
                        start = Offset(size.width * 0.28f, size.height * 0.28f),
                        end = Offset(size.width, size.height)
                    )
                    onDrawBehind {
                        drawRoundRect(
                            brush = highlightBrush,
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = strokePx)
                        )
                        drawRoundRect(
                            brush = shadeBrush,
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = strokePx)
                        )
                    }
                },
            content = content
        )
    }
}

/**
 * Fast, responsive 85ms pill toggle with a 48dp accessible hit target and warm non-bluish Light colors.
 */
@Composable
fun AcropinFastSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    darkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    checkedTrackColor: Color = if (darkTheme) Color(0xFF10B981) else Color(0xFF047857),
    uncheckedTrackColor: Color = if (darkTheme) Color(0xFF242B3D) else Color(0xFFE5DFD3)
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) checkedTrackColor else uncheckedTrackColor,
        animationSpec = tween(durationMillis = 85),
        label = "fast_switch_track"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = tween(durationMillis = 85),
        label = "fast_switch_thumb"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) checkedTrackColor else if (darkTheme) AcropinDarkBorder else Color(0xFFB5ACA0),
        animationSpec = tween(durationMillis = 85),
        label = "fast_switch_border"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(50))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(27.dp)
                .clip(RoundedCornerShape(50))
                .background(trackColor)
                .border(1.dp, borderColor, RoundedCornerShape(50)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(21.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}
