package com.acropin.owner.ui.screens

import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.PaymentMethod
import com.acropin.owner.data.model.PaymentState
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.OwnerTab
import com.acropin.owner.ui.components.AcropinTopBar
import com.acropin.owner.ui.components.DashboardLoadingSkeleton
import com.acropin.owner.ui.components.LocalAcropinBottomClearance
import com.acropin.owner.ui.components.OrderCountSkeletonPill
import com.acropin.owner.ui.components.WeeklyRevenueTrendCard
import com.acropin.owner.ui.components.rememberDelayedSkeletonVisibility
import com.acropin.owner.ui.theme.*

// Keep the request in composition while the skeleton replaces the dashboard.
// Otherwise a slow first request is cancelled and restarted on each visibility change.
@Composable
internal fun rememberHomeSkeleton(
    authToken: String,
    slug: String,
    baseUrl: String,
    connected: Boolean,
    isLoading: Boolean,
    hasContent: Boolean,
    load: suspend () -> Unit
): Boolean {
    LaunchedEffect(authToken, slug, baseUrl, connected) {
        if (connected) load()
    }
    return rememberDelayedSkeletonVisibility(isLoading, hasContent)
}

@Composable
fun HomeScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tables by viewModel.tables.collectAsStateWithLifecycle()
    val staffMembers by viewModel.staffMembers.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val localTrend by viewModel.revenueTrend.collectAsStateWithLifecycle()
    val report by viewModel.homeRevenue.collectAsStateWithLifecycle()
    val revenueTimeRange by viewModel.revenueTimeRange.collectAsStateWithLifecycle()
    val slug = settings.businessSlug.trim().ifEmpty { settings.restaurantId }
    val preview = viewModel.isPreviewMode()
    val connected = session.isGoogleConnected && slug == session.restaurantId
    val showInitialSkeleton = rememberHomeSkeleton(
        authToken = session.authToken,
        slug = slug,
        baseUrl = settings.serverBaseUrl,
        connected = connected,
        isLoading = isLoading,
        hasContent = orders.isNotEmpty() || report?.businessSlug == slug,
        load = viewModel::loadHomeIfNeeded
    )

    if (showInitialSkeleton) {
        DashboardLoadingSkeleton(modifier = modifier)
        return
    }

    val darkPalette = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isDark = darkTheme || darkPalette

    var showRestaurantSwitcher by rememberSaveable { mutableStateOf(false) }

    val revenueTrend = remember(connected, report, slug, revenueTimeRange, localTrend) {
        if (connected) report?.takeIf { it.businessSlug == slug }?.chart(revenueTimeRange) else localTrend
    }
    var showApproveQrDialog by remember(slug, session.authToken, settings.serverBaseUrl) { mutableStateOf(false) }
    var showManageStaffDialog by remember { mutableStateOf(false) }
    var showStaffInvites by remember(slug, session.authToken, settings.serverBaseUrl) { mutableStateOf(false) }
    var cashSettlementTarget by remember(slug, session.authToken, settings.serverBaseUrl) { mutableStateOf<Order?>(null) }

    val pendingQrOrders = remember(orders) {
        orders.filter {
            it.status == OrderStatus.RECEIVED ||
                it.paymentState == PaymentState.PENDING_VERIFICATION
        }
    }
    val attentionCount by viewModel.attentionCount.collectAsStateWithLifecycle()
    val attentionCardOrders = remember(orders) {
        orders.filter { order ->
            if (order.status == OrderStatus.CANCELLED) return@filter false
            val needsCashCollection = !order.paymentState.isAuthoritativeConfirmed &&
                (order.isRotatingQrApproved || order.staffReleased) &&
                order.paymentMethod == PaymentMethod.CASH
            val needsManagerApproval = !order.staffReleased &&
                (order.paymentMethod == PaymentMethod.CASH || order.paymentMethod == PaymentMethod.UPI_DIRECT) &&
                (order.paymentState.isAuthoritativeConfirmed || order.paymentState == PaymentState.PENDING_VERIFICATION)
            needsCashCollection || needsManagerApproval
        }.sortedByDescending { it.createdAt }
    }
    val renderTimestamp = remember(attentionCardOrders) { System.currentTimeMillis() }

    val cardBg = if (isDark) AcropinDarkCard else AcropinWarmCard
    val cardBorder = if (isDark) AcropinDarkBorder else AcropinWarmBorder
    val dividerColor = if (isDark) AcropinDarkBorder else Color(0xFFEEE8DC)
    val bottomClearance = LocalAcropinBottomClearance.current
    val contentModifier = Modifier.padding(horizontal = 16.dp)
    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_screen"),
        contentPadding = PaddingValues(top = 0.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Collapsible / Scrollable Acropin Header (hides smoothly on scroll)
        item(key = "acropin_top_bar", contentType = "top_bar") {
            AcropinTopBar(
                restaurantName = settings.name,
                isOffline = isOffline,
                onRefresh = { viewModel.refreshOrders() },
                onOpenOrders = { viewModel.switchTab(OwnerTab.ORDERS) },
                attentionCount = attentionCount
            )
        }

        if (session.availableRestaurants.count { it.isUsable() } > 1) {
            item(key = "owner_restaurant_switcher", contentType = "restaurant_switcher") {
                Box(modifier = contentModifier.fillMaxWidth()) {
                    TextButton(
                        onClick = { showRestaurantSwitcher = true },
                        modifier = Modifier.testTag("owner_restaurant_switcher")
                    ) {
                        Text("Switch restaurant ▾")
                    }
                    DropdownMenu(
                        expanded = showRestaurantSwitcher,
                        onDismissRequest = { showRestaurantSwitcher = false }
                    ) {
                        session.availableRestaurants.filter { it.isUsable() }.forEach { restaurant ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(restaurant.name, fontWeight = FontWeight.SemiBold)
                                        Text(restaurant.slug, style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                                leadingIcon = {
                                    if (restaurant.slug == session.restaurantId) Text("✓")
                                },
                                enabled = restaurant.slug != session.restaurantId,
                                onClick = {
                                    showRestaurantSwitcher = false
                                    viewModel.switchOwnerRestaurant(restaurant.slug)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Offline Warning Banner if connection dropped
        if (isOffline) {
            item(key = "offline_banner", contentType = "offline_banner") {
                Surface(
                    modifier = contentModifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, StatusAmber.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                    color = if (isDark) StatusAmberBg else AcropinChampagneCream
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = if (isDark) StatusAmber else Color(0xFFB45309),
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Operating in Offline Cache Mode",
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) StatusAmber else Color(0xFF92400E),
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Viewing cached records. Status updates & payouts require live connection.",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }
        }

        // Hero Section: Bold Black "Revenue & Orders" Heading + Neutral Daily Revenue Card
        item(key = "weekly_revenue_section", contentType = "weekly_revenue_chart") {
            Column(
                modifier = contentModifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Revenue & Orders",
                    fontFamily = DisplayFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    color = if (isDark) MaterialTheme.colorScheme.onBackground else AcropinDeepInk,
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .testTag("revenue_orders_heading")
                )
                if (revenueTrend == null) {
                    Text(if (isLoading) "Loading revenue…" else "Revenue unavailable. Refresh to try again.")
                } else {
                    if (connected) report?.let {
                        val time = java.text.DateFormat.getDateTimeInstance(
                            java.text.DateFormat.SHORT, java.text.DateFormat.SHORT
                        ).format(java.util.Date(it.asOf))
                        Text("As of $time · Refresh for current totals", style = MaterialTheme.typography.bodySmall)
                    }
                    WeeklyRevenueTrendCard(
                        trend = revenueTrend,
                        currencySymbol = settings.currencySymbol,
                        darkTheme = isDark,
                        onOpenOrders = { viewModel.switchTab(OwnerTab.ORDERS) },
                        selectedRange = revenueTimeRange,
                        onSelectRange = { viewModel.setRevenueTimeRange(it) },
                        isLoading = isLoading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Quick Actions 4-Tile Bento Row
        item(key = "quick_actions", contentType = "quick_actions") {

            Column(
                modifier = contentModifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Quick Actions",
                    fontFamily = DisplayFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickActionSquareTile(
                        label = "Approve\nQR",
                        icon = Icons.Outlined.QrCodeScanner,
                        style = QuickTileStyle.HERO_INDIGO,
                        darkTheme = isDark,
                        onClick = { showApproveQrDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_approve_qr")
                    )

                    QuickActionSquareTile(
                        label = "Manage\nStaff",
                        icon = Icons.Outlined.Groups,
                        style = QuickTileStyle.HERO_INDIGO,
                        darkTheme = isDark,
                        onClick = { showManageStaffDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_manage_staff")
                    )

                    QuickActionSquareTile(
                        label = "Manage\nTables",
                        icon = Icons.Outlined.TableRestaurant,
                        style = QuickTileStyle.TABLE_CHAMPAGNE,
                        darkTheme = isDark,
                        onClick = { viewModel.openTablesFromSettings() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_manage_tables")
                    )

                    QuickActionSquareTile(
                        label = "Cashfree\nKYC",
                        icon = Icons.Outlined.AccountBalance,
                        style = QuickTileStyle.KYC_VIOLET,
                        darkTheme = isDark,
                        onClick = { viewModel.switchTab(OwnerTab.PAYMENT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_payment_kyc")
                    )
                }
            }
        }


        // Attention Tables (Cash/QR Manager Approval & Unpaid Rotating-QR Cash)
        item(key = "attention_section_header", contentType = "section_header") {
            Row(
                modifier = contentModifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
                    .testTag("attention_section_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Attention",
                    fontFamily = DisplayFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (isLoading) {
                    OrderCountSkeletonPill(
                        darkTheme = isDark,
                        width = 24.dp,
                        height = 20.dp,
                        modifier = Modifier.testTag("attention_count_skeleton")
                    )
                } else if (attentionCardOrders.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = StatusRose
                    ) {
                        Text(
                            text = attentionCardOrders.size.toString(),
                            fontFamily = DisplayFontFamily,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        item(key = "cash_attention_card", contentType = "cash_attention_card") {
            if (attentionCardOrders.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    shadowElevation = 0.dp,
                    modifier = contentModifier
                        .fillMaxWidth()
                        .testTag("cash_attention_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (isDark) AcropinIndigoDarkTint else AcropinChampagneCream),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircleOutline,
                                contentDescription = null,
                                tint = if (isDark) AcropinLuminousIndigo else Color(0xFF855812),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = "No Tables Awaiting Approval",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "All cash and QR table payments have received manager approval.",
                            fontFamily = BodyFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    shadowElevation = 0.dp,
                    modifier = contentModifier
                        .fillMaxWidth()
                        .testTag("cash_attention_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val bills = attentionCardOrders.groupBy { it.sessionId ?: it.id }
                        bills.values.forEach { bill ->
                            if (bill.first().sessionId != null) {
                                val due = bill.sumOf { it.totalAmount }
                                Text(
                                    "${bill.first().tableNumber} · ${bill.size} unpaid · ${settings.currencySymbol}${"%.2f".format(due)} due",
                                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp)
                                )
                            }
                            bill.forEach { order ->
                                CashAttentionRow(
                                    order = order,
                                    currency = settings.currencySymbol,
                                    allowManualCash = settings.allowStaffManualCash,
                                    darkTheme = isDark,
                                    referenceTimestamp = renderTimestamp,
                                    onTap = {
                                        viewModel.selectOrder(order)
                                        viewModel.switchTab(OwnerTab.ORDERS)
                                    },
                                    onCollectCash = { cashSettlementTarget = order },
                                    onApproveManager = { viewModel.approveManagerOrder(order.id) }
                                )
                                if (order != attentionCardOrders.last()) {
                                    HorizontalDivider(
                                        color = dividerColor,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    if (showApproveQrDialog) {
        LaunchedEffect(slug, session.authToken) {
            if (connected && viewModel.hasVerifiedOwnerAccess() && tables.isEmpty()) viewModel.refreshTables()
        }
        val qrApprovals by viewModel.qrApprovals.collectAsStateWithLifecycle()
        ApproveQrDialog(
            approvalSlug = slug.takeIf { connected && viewModel.hasVerifiedOwnerAccess() },
            payLaterSecret = session.availableRestaurants.firstOrNull {
                it.slug == slug && it.sessionToken == session.authToken && it.isUsable()
            }?.payLaterSecret,
            sessionExpiry = session.tokenExpiresAtMillis,
            approvals = qrApprovals,
            pendingOrders = pendingQrOrders,
            tables = tables,
            currencySymbol = settings.currencySymbol,
            darkTheme = isDark,
            onApproveOrder = { order ->
                viewModel.approveRotatingQrOrder(order.id)
            },
            onApproveCashOrder = { order ->
                viewModel.approveRotatingQrOrder(order.id, markCashPayment = true)
            },
            onInspectOrder = { order ->
                showApproveQrDialog = false
                viewModel.selectOrder(order)
                viewModel.switchTab(OwnerTab.ORDERS)
            },
            onDismiss = { showApproveQrDialog = false }
        )
    }

    if (showManageStaffDialog && !preview) {
        key(slug, settings.serverBaseUrl, session.authToken) {
            LiveStaffDialog(
                baseUrl = settings.serverBaseUrl, slug = slug, ownerToken = session.authToken.takeIf { connected },
                cashAllowed = settings.allowStaffManualCash,
                onCashAllowed = viewModel::allowCashOnThisDevice,
                onInvite = { showManageStaffDialog = false; showStaffInvites = true },
                onDismiss = { showManageStaffDialog = false }
            )
        }
    } else if (showManageStaffDialog) {
        ManageStaffDialog(
            staffMembers = staffMembers,
            allowStaffManualCash = settings.allowStaffManualCash,
            darkTheme = isDark,
            onToggleManualCash = { enabled ->
                viewModel.updateSettings(
                    settings.copy(allowStaffManualCash = enabled),
                    confirmationMessage = if (enabled) {
                        "Staff cash settlement enabled"
                    } else {
                        "Staff cash settlement disabled"
                    }
                )
            },
            onAddStaff = { name, role, pin ->
                viewModel.addStaffMember(name, role, pin)
            },
            onToggleStaffActive = { staffId ->
                viewModel.toggleStaffActive(staffId)
            },
            onRemoveStaff = { staffId ->
                viewModel.removeStaffMember(staffId)
            },
            onDismiss = { showManageStaffDialog = false }
        )
    }

    if (showStaffInvites && connected) {
        key(slug, settings.serverBaseUrl, session.authToken) {
            StaffInvitesDialog(settings.serverBaseUrl, slug, "Bearer ${session.authToken}") {
                showStaffInvites = false
            }
        }
    }

    cashSettlementTarget?.let { targetOrder ->
        CashSettlementDialog(
            order = targetOrder,
            currency = settings.currencySymbol,
            allowLocalNotes = preview,
            onConfirm = { pin, notes ->
                viewModel.recordCashPayment(targetOrder.id, pin, notes)
            },
            onDismiss = { cashSettlementTarget = null }
        )
    }
}


private enum class QuickTileStyle {
    HERO_INDIGO,
    TABLE_CHAMPAGNE,
    KYC_VIOLET
}

@Composable
private fun QuickActionSquareTile(
    label: String,
    icon: ImageVector,
    style: QuickTileStyle,
    darkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0
) {
    val bgBrush = remember(style, darkTheme) {
        when (style) {
            QuickTileStyle.HERO_INDIGO -> if (darkTheme) {
                Brush.verticalGradient(listOf(AcropinHazyGreyTopDark, AcropinHazyGreyBottomDark))
            } else {
                Brush.verticalGradient(listOf(Color(0xFFF6F7F9), AcropinHazyGreyFillLight))
            }
            QuickTileStyle.TABLE_CHAMPAGNE -> if (darkTheme) {
                Brush.verticalGradient(listOf(Color(0xFF282015), Color(0xFF211A10)))
            } else {
                Brush.verticalGradient(listOf(Color(0xFFFEF7E9), Color(0xFFFCECD1)))
            }
            QuickTileStyle.KYC_VIOLET -> if (darkTheme) {
                Brush.verticalGradient(listOf(Color(0xFF23193B), Color(0xFF181129)))
            } else {
                Brush.verticalGradient(listOf(Color(0xFFF5F3FF), Color(0xFFE7E0FF)))
            }
        }
    }

    val contentColor = when (style) {
        QuickTileStyle.HERO_INDIGO -> if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight
        QuickTileStyle.TABLE_CHAMPAGNE -> if (darkTheme) AcropinChampagneGoldLight else Color(0xFF6B4812)
        QuickTileStyle.KYC_VIOLET -> if (darkTheme) Color(0xFFDDD6FE) else Color(0xFF4C1D95)
    }

    val iconTint = when (style) {
        QuickTileStyle.HERO_INDIGO -> if (darkTheme) AcropinChampagneGoldLight else AcropinHazyGreySlatePrimary
        QuickTileStyle.TABLE_CHAMPAGNE -> if (darkTheme) AcropinChampagneGoldLight else Color(0xFF8C5A16)
        QuickTileStyle.KYC_VIOLET -> if (darkTheme) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
    }

    val borderStroke = when (style) {
        QuickTileStyle.HERO_INDIGO -> BorderStroke(1.dp, if (darkTheme) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight)
        QuickTileStyle.TABLE_CHAMPAGNE -> BorderStroke(1.dp, if (darkTheme) Color(0xFF473720) else AcropinChampagneBorder)
        QuickTileStyle.KYC_VIOLET -> BorderStroke(1.dp, if (darkTheme) Color(0xFF3E2E68) else Color(0xFFC7B8FA))
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = borderStroke,
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
        ) {
            if (badgeCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = if (darkTheme) Color(0xFF3E3019) else Color(0xFFF59E0B),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                ) {
                    Text(
                        text = "$badgeCount",
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (darkTheme) AcropinChampagneGoldLight else Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 3.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label.replace('\n', ' '),
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = label,
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.5.sp,
                    lineHeight = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = contentColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun CashAttentionRow(
    order: Order,
    currency: String,
    allowManualCash: Boolean,
    darkTheme: Boolean,
    referenceTimestamp: Long,
    onTap: () -> Unit,
    onCollectCash: () -> Unit,
    onApproveManager: () -> Unit
) {
    val isCashCollectionNeeded = !order.paymentState.isAuthoritativeConfirmed &&
        (order.isRotatingQrApproved || order.staffReleased) &&
        order.paymentMethod == PaymentMethod.CASH

    val cashBadgeBg = if (darkTheme) StatusAmberBg else AcropinChampagneCream
    val cashBadgeTint = if (darkTheme) AcropinChampagneGoldLight else Color(0xFFB45309)
    val qrChipBg = if (isCashCollectionNeeded) {
        if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight
    } else {
        if (darkTheme) StatusAmberBg else AcropinChampagneCream
    }
    val qrChipText = if (isCashCollectionNeeded) {
        if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight
    } else {
        if (darkTheme) AcropinChampagneGoldLight else Color(0xFF92400E)
    }

    // Action-semantic colors matched to button names without harsh Light-theme blue:
    // "Collect" -> Emerald Cash Green; "Approve" -> Warm Burnished Amber (Light) / Sky (Dark)
    val collectBg = if (darkTheme) Color(0xFF34D399) else Color(0xFF047857)
    val collectContent = if (darkTheme) Color(0xFF052E22) else Color.White
    val approveBg = if (darkTheme) Color(0xFF60A5FA) else Color(0xFFB45309)
    val approveContent = if (darkTheme) Color(0xFF0A1D3D) else Color.White

    val timeLabel = remember(order.createdAt, referenceTimestamp) {
        val ageMinutes = ((referenceTimestamp - order.createdAt) / 60_000L).coerceAtLeast(1L)
        when {
            ageMinutes < 60L -> "${ageMinutes}m ago"
            ageMinutes < 1_440L -> "${ageMinutes / 60L}h ago"
            else -> "${ageMinutes / 1_440L}d ago"
        }
    }

    val methodChipLabel = when {
        isCashCollectionNeeded -> if (order.isRotatingQrApproved) "Rotating QR" else "Cash"
        order.paymentMethod == PaymentMethod.CASH -> "Cash Paid"
        else -> "QR Paid"
    }
    val statusSubLabel = when {
        isCashCollectionNeeded -> "Cash Unpaid · $timeLabel"
        else -> "Needs Manager Approval · $timeLabel"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 76.dp)
            .clickable(onClick = onTap)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("attention_row_${order.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isCashCollectionNeeded) cashBadgeBg else qrChipBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isCashCollectionNeeded) Icons.Outlined.Payments else Icons.Outlined.QrCodeScanner,
                contentDescription = if (isCashCollectionNeeded) "Cash payment unpaid" else "Requires manager approval",
                tint = if (isCashCollectionNeeded) cashBadgeTint else qrChipText,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = order.tableNumber,
                fontFamily = DisplayFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = qrChipBg,
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Text(
                        text = methodChipLabel,
                        fontFamily = BodyFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = qrChipText,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = statusSubLabel,
                    fontFamily = BodyFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF92400E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }

            Text(
                text = "${order.customerName} · $currency%.0f · ${order.items.size} ${if (order.items.size == 1) "item" else "items"}".format(order.totalAmount),
                fontFamily = BodyFontFamily,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isCashCollectionNeeded && allowManualCash) {
            Button(
                onClick = onCollectCash,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = collectBg,
                    contentColor = collectContent
                ),
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("attention_collect_cash_${order.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Payments,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Collect",
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (!isCashCollectionNeeded) {
            Button(
                onClick = onApproveManager,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = approveBg,
                    contentColor = approveContent
                ),
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("attention_approve_${order.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Approve",
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
