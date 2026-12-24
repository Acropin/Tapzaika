package com.acropin.owner.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.acropin.owner.R
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.acropin.owner.data.remote.OrderChanges

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.PaymentState
import androidx.compose.ui.graphics.vector.ImageVector
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.components.ClaymorphicSurface
import com.acropin.owner.ui.components.LocalAcropinBottomClearance
import com.acropin.owner.ui.components.LocalAcropinTopClearance
import com.acropin.owner.ui.components.OrderCountSkeletonPill
import com.acropin.owner.ui.components.OrdersLoadingSkeleton
import com.acropin.owner.ui.components.OrderStatusBadge
import com.acropin.owner.ui.components.rememberDelayedSkeletonVisibility
import com.acropin.owner.ui.components.PaymentStateBadge
import com.acropin.owner.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    viewModel: AcropinOwnerViewModel,
    modifier: Modifier = Modifier
) {
    val ordersUiState by viewModel.ordersUiState.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val reconnecting by viewModel.isOffline.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val slug = settings.businessSlug.trim().ifEmpty { settings.restaurantId }
    LaunchedEffect(viewModel, lifecycle, session, slug, settings.serverBaseUrl) {
        if (!session.isLoggedIn) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            OrderChanges.watch(settings.serverBaseUrl, slug, session.authToken) {
                viewModel.refreshOrdersQuietly()
                !viewModel.isOffline.value
            }
        }
    }
    val showInitialSkeleton = rememberDelayedSkeletonVisibility(
        isLoading = isLoading,
        hasContent = ordersUiState.totalOrdersCount > 0
    )
    if (showInitialSkeleton) {
        OrdersLoadingSkeleton(modifier = modifier)
        return
    }

    val selectedFilter by viewModel.orderStatusFilter.collectAsStateWithLifecycle()
    val selectedOrder by viewModel.selectedOrder.collectAsStateWithLifecycle()
    val showCashDialogForOrder by viewModel.showCashPaymentDialog.collectAsStateWithLifecycle()
    val searchQuery by viewModel.ordersSearchQuery.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    val statusCounts = ordersUiState.statusCounts
    val filteredTickets = ordersUiState.tickets

    val newCount = statusCounts[OrderStatus.RECEIVED] ?: 0
    val kitchenCount = statusCounts[OrderStatus.IN_KITCHEN] ?: 0
    val readyCount = statusCounts[OrderStatus.READY_TO_SERVE] ?: 0
    val completedCount = statusCounts[OrderStatus.COMPLETED] ?: 0

    val darkPalette = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val ordersScreenBg = if (darkPalette) MaterialTheme.colorScheme.background else Color(0xFFEDE8DF)
    var ticketsMounted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        ticketsMounted = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ordersScreenBg)
            .testTag("orders_screen")
    ) {
        // Single unified LazyColumn so the entire screen scrolls naturally and effortlessly
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("orders_lazy_column"),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = LocalAcropinTopClearance.current + 12.dp,
                end = 16.dp,
                bottom = LocalAcropinBottomClearance.current
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Editorial Workspace Header + Kitchen Pipeline Summary Strip
            item(key = "orders_header", contentType = "orders_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Live Orders",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Kitchen pass, table tickets & settlement queue",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StaffBusyNotice(viewModel)
                            if (reconnecting) {
                                Text(stringResource(R.string.busy_reconnecting), modifier = Modifier.testTag("orders_reconnecting"),
                                    style = MaterialTheme.typography.labelSmall)
                            }

                        }
                        if (isLoading) {
                            OrderCountSkeletonPill(
                                darkTheme = darkPalette,
                                width = 76.dp,
                                height = 28.dp,
                                modifier = Modifier.testTag("orders_total_count_skeleton")
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (darkPalette) AcropinIndigoDarkTint else AcropinChampagneCream,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (darkPalette) AcropinIndigoDarkBorder else AcropinChampagneBorder
                                )
                            ) {
                                Text(
                                    text = "${ordersUiState.totalOrdersCount} tickets",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (darkPalette) AcropinLuminousIndigo else Color(0xFF7A4E10),
                                    modifier = Modifier
                                        .padding(horizontal = 11.dp, vertical = 5.dp)
                                        .testTag("orders_total_count_pill")
                                )
                            }
                        }
                    }

                    // 4-Stage Kitchen Pipeline Strip (Claymorphism icon cards without raw numeric counts)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KitchenStageTile(
                            label = "New",
                            icon = Icons.Outlined.NotificationsActive,
                            accentColor = Color(0xFFD97706),
                            darkAccentColor = AcropinChampagneGoldLight,
                            clayLightTop = Color(0xFFFFFBF2),
                            clayLightBottom = Color(0xFFFCECCB),
                            clayDarkTop = Color(0xFF282114),
                            clayDarkBottom = Color(0xFF1E180F),
                            selected = selectedFilter == OrderStatus.RECEIVED,
                            darkPalette = darkPalette,
                            onClick = {
                                viewModel.setOrderStatusFilter(
                                    if (selectedFilter == OrderStatus.RECEIVED) null else OrderStatus.RECEIVED
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kitchen_stage_new")
                        )
                        KitchenStageTile(
                            label = "Kitchen",
                            icon = Icons.Outlined.SoupKitchen,
                            accentColor = Color(0xFF0284C7),
                            darkAccentColor = StatusBlue,
                            clayLightTop = Color(0xFFF4FAFF),
                            clayLightBottom = Color(0xFFD9EEFD),
                            clayDarkTop = Color(0xFF152434),
                            clayDarkBottom = Color(0xFF0F1A26),
                            selected = selectedFilter == OrderStatus.IN_KITCHEN,
                            darkPalette = darkPalette,
                            onClick = {
                                viewModel.setOrderStatusFilter(
                                    if (selectedFilter == OrderStatus.IN_KITCHEN) null else OrderStatus.IN_KITCHEN
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kitchen_stage_kitchen")
                        )
                        KitchenStageTile(
                            label = "Ready",
                            icon = Icons.Outlined.RoomService,
                            accentColor = Color(0xFF059669),
                            darkAccentColor = StatusEmerald,
                            clayLightTop = Color(0xFFF3FDF8),
                            clayLightBottom = Color(0xFFD3F4E5),
                            clayDarkTop = Color(0xFF122820),
                            clayDarkBottom = Color(0xFF0C1D17),
                            selected = selectedFilter == OrderStatus.READY_TO_SERVE,
                            darkPalette = darkPalette,
                            onClick = {
                                viewModel.setOrderStatusFilter(
                                    if (selectedFilter == OrderStatus.READY_TO_SERVE) null else OrderStatus.READY_TO_SERVE
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kitchen_stage_ready")
                        )
                        KitchenStageTile(
                            label = "Done",
                            icon = Icons.Outlined.TaskAlt,
                            accentColor = AcropinHazyGreySlatePrimary,
                            darkAccentColor = AcropinLuminousIndigo,
                            clayLightTop = Color(0xFFFAF8F4),
                            clayLightBottom = Color(0xFFEAE4D8),
                            clayDarkTop = Color(0xFF1B2136),
                            clayDarkBottom = Color(0xFF141828),
                            selected = selectedFilter == OrderStatus.COMPLETED,
                            darkPalette = darkPalette,
                            onClick = {
                                viewModel.setOrderStatusFilter(
                                    if (selectedFilter == OrderStatus.COMPLETED) null else OrderStatus.COMPLETED
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kitchen_stage_done")
                        )
                    }
                }
            }

            // Item 1: Search Bar
            item(key = "search_bar", contentType = "search_bar") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (darkPalette) AcropinDarkCard else Color.White,
                    border = androidx.compose.foundation.BorderStroke(
                        if (darkPalette) 1.dp else 1.4.dp,
                        if (darkPalette) AcropinDarkBorder else Color(0xFF9E9486)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = if (darkPalette) TextSecondaryDark else AcropinInkMuted,
                            modifier = Modifier.size(20.dp)
                        )

                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search by table, order ID, or guest...",
                                    style = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.sp,
                                        color = if (darkPalette) TextMutedDark else Color(0xFF8C9490)
                                    )
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.setOrdersSearchQuery(it) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("orders_search_input"),
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                            )
                        }

                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.setOrdersSearchQuery("") },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Item 2: Status Filter Tabs
            item(key = "filter_tabs", contentType = "filter_tabs") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterTabPill(
                            label = if (isLoading) "All" else "All (${ordersUiState.totalOrdersCount})",
                            isSelected = selectedFilter == null,
                            onClick = { viewModel.setOrderStatusFilter(null) },
                            darkPalette = darkPalette,
                            selectedLight = AcropinHazyGreyFillLight,
                            selectedTextLight = AcropinHazyGreyInkLight,
                            selectedBorderLight = AcropinHazyGreyBorderLight,
                            selectedDark = AcropinHazyGreyFillDark,
                            selectedTextDark = AcropinHazyGreyInkDark,
                            isCountLoading = isLoading
                        )
                    }

                    item {
                        FilterTabPill(
                            label = if (isLoading) "New" else "New ($newCount)",
                            isSelected = selectedFilter == OrderStatus.RECEIVED,
                            onClick = { viewModel.setOrderStatusFilter(OrderStatus.RECEIVED) },
                            darkPalette = darkPalette,
                            selectedLight = Color(0xFFB45309),
                            selectedDark = Color(0xFFF59E0B),
                            selectedTextDark = Color(0xFF1F1202),
                            isCountLoading = isLoading
                        )
                    }

                    item {
                        FilterTabPill(
                            label = if (isLoading) "In Kitchen" else "In Kitchen ($kitchenCount)",
                            isSelected = selectedFilter == OrderStatus.IN_KITCHEN,
                            onClick = { viewModel.setOrderStatusFilter(OrderStatus.IN_KITCHEN) },
                            darkPalette = darkPalette,
                            selectedLight = Color(0xFF0369A1),
                            selectedDark = Color(0xFF38BDF8),
                            selectedTextDark = Color(0xFF082F49),
                            isCountLoading = isLoading
                        )
                    }

                    item {
                        FilterTabPill(
                            label = if (isLoading) "Ready" else "Ready ($readyCount)",
                            isSelected = selectedFilter == OrderStatus.READY_TO_SERVE,
                            onClick = { viewModel.setOrderStatusFilter(OrderStatus.READY_TO_SERVE) },
                            darkPalette = darkPalette,
                            selectedLight = Color(0xFF047857),
                            selectedDark = Color(0xFF10B981),
                            selectedTextDark = Color(0xFF042419),
                            isCountLoading = isLoading
                        )
                    }

                    item {
                        FilterTabPill(
                            label = when {
                                isLoading -> "Completed"
                                completedCount > 0 -> "Completed ($completedCount)"
                                else -> "Completed"
                            },
                            isSelected = selectedFilter == OrderStatus.COMPLETED,
                            onClick = { viewModel.setOrderStatusFilter(OrderStatus.COMPLETED) },
                            darkPalette = darkPalette,
                            selectedLight = Color(0xFF6D28D9),
                            selectedDark = Color(0xFFA78BFA),
                            selectedTextDark = Color(0xFF1E1038),
                            isCountLoading = isLoading
                        )
                    }
                }
            }

            // Order Tickets (deferred by 1 frame on first mount for zero-jank tab transitions)
            if (!ticketsMounted) {
                item(key = "orders_lazy_spacer", contentType = "lazy_spacer") {
                    Spacer(modifier = Modifier.height(140.dp))
                }
            } else if (filteredTickets.isEmpty()) {
                item(key = "empty_state", contentType = "empty_state") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "No matching orders found",
                                fontFamily = ManropeFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Try clearing filters or search query",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredTickets, key = { it.order.id }, contentType = { "order_ticket" }) { ticket ->
                    val onTicketTap = remember(ticket.order) {
                        { viewModel.selectOrder(ticket.order) }
                    }
                    PerforatedOrderTicket(
                        order = ticket.order,
                        currency = settings.currencySymbol,
                        onTap = onTicketTap,
                        darkPalette = darkPalette,
                        screenBgOverride = ordersScreenBg,
                        formattedTotalOverride = ticket.formattedTotal,
                        formattedItemPricesOverride = ticket.formattedItemPrices,
                        relativeTimeLabelOverride = ticket.relativeTimeLabel
                    )
                }
            }
        }

        // Selected Order Detail Bottom Sheet
        selectedOrder?.let { order ->
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { viewModel.selectOrder(null) },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                OrderDetailContent(
                    order = order,
                    currency = settings.currencySymbol,
                    allowManualCash = settings.allowStaffManualCash,
                    onStatusChange = { newStatus ->
                        viewModel.updateOrderStatus(order.id, newStatus)
                    },
                    onOpenCashPayment = {
                        viewModel.openCashPaymentDialog(order)
                    },
                    onClose = { viewModel.selectOrder(null) }
                )
            }
        }

        // Cash Payment Staff PIN Dialog
        showCashDialogForOrder?.let { order ->
            CashSettlementDialog(
                order = order,
                currency = settings.currencySymbol,
                allowLocalNotes = viewModel.isPreviewMode(),
                onConfirm = { pin, notes ->
                    viewModel.recordCashPayment(order.id, pin, notes)
                },
                onDismiss = { viewModel.closeCashPaymentDialog() }
            )
        }
    }
}

@Composable
private fun KitchenStageTile(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    darkAccentColor: Color,
    clayLightTop: Color,
    clayLightBottom: Color,
    clayDarkTop: Color,
    clayDarkBottom: Color,
    selected: Boolean,
    darkPalette: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAccent = if (darkPalette) darkAccentColor else accentColor
    val clayTop = when {
        selected && darkPalette -> AcropinHazyGreyTopDark
        selected -> AcropinHazyGreyTopLight
        darkPalette -> clayDarkTop
        else -> clayLightTop
    }
    val clayBottom = when {
        selected && darkPalette -> AcropinHazyGreyBottomDark
        selected -> AcropinHazyGreyBottomLight
        darkPalette -> clayDarkBottom
        else -> clayLightBottom
    }
    val borderColor = when {
        selected && darkPalette -> AcropinHazyGreyBorderDark
        selected -> AcropinHazyGreySlatePrimary
        darkPalette -> activeAccent.copy(alpha = 0.42f)
        else -> activeAccent.copy(alpha = 0.65f)
    }
    val wellColor = when {
        selected && darkPalette -> Color.White.copy(alpha = 0.14f)
        selected -> Color.White.copy(alpha = 0.90f)
        darkPalette -> activeAccent.copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.88f)
    }
    val iconTint = if (selected && darkPalette) AcropinHazyGreyInkDark else activeAccent
    val labelColor = when {
        selected && darkPalette -> AcropinHazyGreyInkDark
        selected -> AcropinHazyGreyInkLight
        darkPalette -> TextPrimaryDark
        else -> AcropinDeepInk
    }

    ClaymorphicSurface(
        clayTopColor = clayTop,
        clayBottomColor = clayBottom,
        borderColor = borderColor,
        borderWidth = if (darkPalette) 1.1.dp else 1.5.dp,
        cornerRadius = 18.dp,
        darkTheme = darkPalette,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 76.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(wellColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                fontFamily = ManropeFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FilterTabPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    darkPalette: Boolean,
    selectedLight: Color = AcropinHazyGreyFillLight,
    selectedTextLight: Color = Color.White,
    selectedBorderLight: Color? = null,
    selectedDark: Color = AcropinHazyGreyFillDark,
    selectedTextDark: Color = AcropinHazyGreyInkDark,
    isCountLoading: Boolean = false
) {
    val shape = RoundedCornerShape(12.dp)
    val resolvedBorder = when {
        !isSelected -> androidx.compose.foundation.BorderStroke(
            if (darkPalette) 1.dp else 1.3.dp,
            if (darkPalette) AcropinDarkBorder else Color(0xFF9E9486)
        )
        !darkPalette && selectedBorderLight != null -> androidx.compose.foundation.BorderStroke(
            1.2.dp,
            selectedBorderLight
        )
        darkPalette -> androidx.compose.foundation.BorderStroke(
            1.dp,
            selectedDark
        )
        else -> null
    }
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (isSelected) {
            if (darkPalette) selectedDark else selectedLight
        } else {
            if (darkPalette) AcropinDarkCard else Color.White
        },
        border = resolvedBorder,
        shadowElevation = 0.dp,
        modifier = Modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) {
                    if (darkPalette) selectedTextDark else selectedTextLight
                } else {
                    if (darkPalette) TextSecondaryDark else AcropinDeepInk
                }
            )
            if (isCountLoading) {
                OrderCountSkeletonPill(
                    darkTheme = darkPalette,
                    width = 18.dp,
                    height = 14.dp
                )
            }
        }
    }
}

/**
 * Authentic restaurant billing slip perforated scallop contour that bites into the top and bottom
 * edges of the order ticket with crisp semicircles and borders, matching the billing receipt style.
 */
fun Modifier.billingTicketContour(
    screenBg: Color,
    borderColor: Color,
    scallopRadius: Dp = 5.dp,
    scallopSpacing: Dp = 14.dp,
    strokeWidth: Dp = 1.dp,
    cornerPadding: Dp = 16.dp
): Modifier = this.drawWithCache {
    val r = scallopRadius.toPx()
    val spacing = scallopSpacing.toPx()
    val strokePx = strokeWidth.toPx()
    val cornerPx = cornerPadding.toPx()
    val strokeStyle = Stroke(width = strokePx)

    val cutoutPath = Path()
    val strokePath = Path()
    val usableWidth = size.width - 2f * (cornerPx + r)
    if (usableWidth > 0f) {
        val count = (usableWidth / spacing).toInt().coerceAtLeast(1)
        val actualSpacing = usableWidth / count
        for (i in 0..count) {
            val cx = cornerPx + r + (i * actualSpacing)
            val topRect = Rect(cx - r, -r, cx + r, r)
            val bottomRect = Rect(cx - r, size.height - r, cx + r, size.height + r)

            cutoutPath.addOval(topRect)
            cutoutPath.addOval(bottomRect)

            strokePath.addArc(topRect, startAngleDegrees = 0f, sweepAngleDegrees = 180f)
            strokePath.addArc(bottomRect, startAngleDegrees = 180f, sweepAngleDegrees = 180f)
        }
    }

    onDrawWithContent {
        drawContent()
        if (usableWidth > 0f) {
            drawPath(path = cutoutPath, color = screenBg)
            drawPath(path = strokePath, color = borderColor, style = strokeStyle)
        }
    }
}

/**
 * Authentic perforated restaurant receipt ticket matching the user's reference design.
 * Features cached billing slip scalloped tear contour along top and bottom edges.
 */
@Composable
fun PerforatedOrderTicket(
    order: Order,
    currency: String,
    onTap: () -> Unit,
    darkPalette: Boolean,
    screenBgOverride: Color? = null,
    formattedTotalOverride: String? = null,
    formattedItemPricesOverride: List<String>? = null,
    relativeTimeLabelOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(18.dp)
    val clayTopColor = if (darkPalette) Color(0xFF1F2534) else Color(0xFFFFFFFF)
    val clayBottomColor = if (darkPalette) Color(0xFF141822) else Color(0xFFF3EFE6)
    val ticketClayBrush = remember(clayTopColor, clayBottomColor) {
        Brush.linearGradient(colors = listOf(clayTopColor, clayBottomColor))
    }
    val borderColor = if (darkPalette) Color(0xFF3E4A61) else Color(0xFF786E60)
    val borderStrokeWidth = if (darkPalette) 1.1.dp else 1.6.dp
    val screenBg = screenBgOverride ?: MaterialTheme.colorScheme.background
    val innerHighlight = if (darkPalette) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.94f)
    val innerShade = if (darkPalette) Color.Black.copy(alpha = 0.38f) else borderColor.copy(alpha = 0.42f)

    val timeAgo = relativeTimeLabelOverride ?: remember(order.id, order.createdAt) {
        when (order.id) {
            "ORD-9201" -> "12 min ago"
            "ORD-9198" -> "28 min ago"
            "ORD-9195" -> "45 min ago"
            "ORD-9189" -> "1 hr ago"
            "ORD-9182" -> "2 hr ago"
            else -> {
                val minutes = ((System.currentTimeMillis() - order.createdAt) / 60000).coerceAtLeast(1)
                if (minutes < 60) "$minutes min ago" else "${minutes / 60} hr ago"
            }
        }
    }

    Surface(
        onClick = onTap,
        shape = cardShape,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(borderStrokeWidth, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .billingTicketContour(
                screenBg = screenBg,
                borderColor = borderColor,
                scallopRadius = 5.dp,
                scallopSpacing = 14.dp,
                strokeWidth = borderStrokeWidth,
                cornerPadding = 16.dp
            )
            .testTag("order_row_${order.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(ticketClayBrush)
                .drawWithCache {
                    val radiusPx = 18.dp.toPx()
                    val strokePx = 1.8.dp.toPx()
                    val highlightBrush = Brush.linearGradient(
                        colors = listOf(innerHighlight, Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.65f, size.height * 0.65f)
                    )
                    val shadeBrush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, innerShade),
                        start = Offset(size.width * 0.35f, size.height * 0.35f),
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
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Row: Claymorphic Table icon + Title + Subtitle | Status Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val iconWellBrush = remember(darkPalette) {
                            if (darkPalette) {
                                Brush.verticalGradient(listOf(Color(0xFF283042), Color(0xFF1C2230)))
                            } else {
                                Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEAE3D7)))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconWellBrush)
                                .border(
                                    1.dp,
                                    if (darkPalette) Color(0xFF3E4A61) else Color(0xFFB3A99B),
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_table_receipt),
                                contentDescription = "Table",
                                colorFilter = ColorFilter.tint(
                                    if (darkPalette) Color(0xFFE5E7EB) else Color(0xFF1F2937)
                                ),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = order.tableNumber,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${order.id}  ·  $timeAgo",
                                fontSize = 12.5.sp,
                                color = if (darkPalette) Color(0xFF9CA3AF) else Color(0xFF4B5563)
                            )
                        }
                    }

                // Status Badge with high solid intensity & compact zero-waste padding
                when (order.status) {
                    OrderStatus.RECEIVED -> {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (darkPalette) Color(0xFF523307) else Color(0xFFFDE68A),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (darkPalette) Color(0xFFF59E0B) else Color(0xFFD97706)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (darkPalette) Color(0xFFFDE68A) else Color(0xFF92400E))
                                )
                                Text(
                                    text = "New Received",
                                    color = if (darkPalette) Color(0xFFFDE68A) else Color(0xFF92400E),
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                    }
                    OrderStatus.IN_KITCHEN -> {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (darkPalette) Color(0xFF0C4A6E) else Color(0xFFBAE6FD),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (darkPalette) Color(0xFF38BDF8) else Color(0xFF0284C7)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SoupKitchen,
                                    contentDescription = null,
                                    tint = if (darkPalette) Color(0xFFE0F2FE) else Color(0xFF075985),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "In Kitchen",
                                    color = if (darkPalette) Color(0xFFE0F2FE) else Color(0xFF075985),
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                    }
                    OrderStatus.READY_TO_SERVE -> {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (darkPalette) Color(0xFF065F46) else Color(0xFFA7F3D0),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (darkPalette) Color(0xFF34D399) else Color(0xFF059669)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (darkPalette) Color(0xFFA7F3D0) else Color(0xFF065F46),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Ready to Serve",
                                    color = if (darkPalette) Color(0xFFA7F3D0) else Color(0xFF065F46),
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                    }
                    OrderStatus.CANCELLED -> {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (darkPalette) Color(0xFF7F1D1D) else Color(0xFFFECACA),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (darkPalette) Color(0xFFEF4444) else Color(0xFFDC2626)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cancel,
                                    contentDescription = null,
                                    tint = if (darkPalette) Color(0xFFFEE2E2) else Color(0xFF991B1B),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Cancelled",
                                    color = if (darkPalette) Color(0xFFFEE2E2) else Color(0xFF991B1B),
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                    }
                    else -> {
                        OrderStatusBadge(status = order.status)
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Order Items Breakdown (Receipt Table Format)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                order.items.forEachIndexed { index, item ->
                    val linePriceText = formattedItemPricesOverride?.getOrNull(index)
                        ?: remember(currency, item.price, item.quantity) { "$currency%.2f".format(item.price * item.quantity) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${item.quantity}x",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.name,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = linePriceText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Crisp dashed line divider
            DashedDivider(
                color = if (darkPalette) Color(0xFF3E485C) else Color(0xFFA69C8E),
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // Bottom Row: Payment Status Pill on Left, Grand Total on Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Payment state badge with solid high-intensity colors & compact padding
                when (order.paymentState) {
                    PaymentState.PENDING_VERIFICATION -> {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (darkPalette) Color(0xFF523307) else Color(0xFFFDE68A),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (darkPalette) Color(0xFFF59E0B) else Color(0xFFD97706)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.HourglassBottom,
                                    contentDescription = null,
                                    tint = if (darkPalette) Color(0xFFFDE68A) else Color(0xFF92400E),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Verification Pending",
                                    color = if (darkPalette) Color(0xFFFDE68A) else Color(0xFF92400E),
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                    }
                    PaymentState.CASH_PAID -> {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (darkPalette) Color(0xFF065F46) else Color(0xFFA7F3D0),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (darkPalette) Color(0xFF34D399) else Color(0xFF059669)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Payments,
                                    contentDescription = null,
                                    tint = if (darkPalette) Color(0xFFA7F3D0) else Color(0xFF065F46),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Cash Collected",
                                    color = if (darkPalette) Color(0xFFA7F3D0) else Color(0xFF065F46),
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                    }
                    PaymentState.UPI_VERIFIED -> {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (darkPalette) Color(0xFF065F46) else Color(0xFFA7F3D0),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (darkPalette) Color(0xFF34D399) else Color(0xFF059669)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = if (darkPalette) Color(0xFFA7F3D0) else Color(0xFF065F46),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Bank Confirmed (UPI)",
                                    color = if (darkPalette) Color(0xFFA7F3D0) else Color(0xFF065F46),
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                    }
                    PaymentState.UNPAID -> {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (darkPalette) Color(0xFF7F1D1D) else Color(0xFFFECACA),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (darkPalette) Color(0xFFEF4444) else Color(0xFFDC2626)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PriorityHigh,
                                    contentDescription = null,
                                    tint = if (darkPalette) Color(0xFFFEE2E2) else Color(0xFF991B1B),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Unpaid",
                                    color = if (darkPalette) Color(0xFFFEE2E2) else Color(0xFF991B1B),
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                    }
                    else -> {
                        PaymentStateBadge(paymentState = order.paymentState)
                    }
                }

                // Total
                val totalFormatted = formattedTotalOverride ?: remember(currency, order.totalAmount) {
                    "$currency%.2f".format(order.totalAmount)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Total",
                        fontSize = 13.sp,
                        color = if (darkPalette) Color(0xFF9CA3AF) else Color(0xFF4B5563)
                    )
                    Text(
                        text = totalFormatted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        }
    }
}

/**
 * Subtle dashed divider line for receipt tickets.
 */
@Composable
fun DashedDivider(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFFE5E0D5),
    dashWidth: Dp = 4.dp,
    dashGap: Dp = 3.dp,
    strokeWidth: Dp = 1.dp
) {
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(strokeWidth)
            .drawWithCache {
                val strokeWidthPx = strokeWidth.toPx()
                val dashEffect = PathEffect.dashPathEffect(
                    floatArrayOf(dashWidth.toPx(), dashGap.toPx()),
                    phase = 0f
                )
                onDrawBehind {
                    drawLine(
                        color = color,
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = strokeWidthPx,
                        pathEffect = dashEffect
                    )
                }
            }
    )
}

@Composable
fun OrderDetailContent(
    order: Order,
    currency: String,
    allowManualCash: Boolean = true,
    onStatusChange: (OrderStatus) -> Unit,
    onOpenCashPayment: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val darkPalette = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 4.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${order.tableNumber}  ·  #${order.id}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Guest: ${order.customerName}${order.customerPhone?.let { " ($it)" } ?: ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) {
                Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrderStatusBadge(status = order.status)
            PaymentStateBadge(paymentState = order.paymentState)
        }

        // Unauthoritative UPI Warning Notice
        order.paymentState.warningNotice()?.let { warning ->
            val warningBg = if (darkPalette) Color(0xFF261C08) else Color(0xFF2E210A)
            val warningBorder = Color(0xFF78350F)
            val warningText = Color(0xFFFDE68A)
            val warningIconTint = Color(0xFFF59E0B)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = warningBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, warningBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Warning",
                        tint = warningIconTint,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append("CAUTION: ")
                            }
                            append(warning.removePrefix("CAUTION: "))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = warningText,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // Items Breakdown
        Text(
            text = "Ordered Items",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            order.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${item.quantity}x ${item.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        item.notes?.let { note ->
                            Text(
                                text = "Note: $note",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "$currency%.2f".format(item.price * item.quantity),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Financial Totals
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Subtotal", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = "$currency%.2f".format(order.subtotal), style = MaterialTheme.typography.bodyMedium)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Taxes & Service", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = "$currency%.2f".format(order.taxAmount), style = MaterialTheme.typography.bodyMedium)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Total Payable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "$currency%.2f".format(order.totalAmount),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Action Buttons
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val nextActions = order.status.nextAllowedActions()
            if (nextActions.isNotEmpty()) {
                Text(text = "Update Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    nextActions.forEach { targetStatus ->
                        val (actionBg, actionFg) = when (targetStatus) {
                            OrderStatus.IN_KITCHEN -> if (darkPalette) Color(0xFF38BDF8) to Color(0xFF082F49) else Color(0xFF0369A1) to Color.White
                            OrderStatus.READY_TO_SERVE -> if (darkPalette) Color(0xFF10B981) to Color(0xFF042419) else Color(0xFF047857) to Color.White
                            OrderStatus.DELIVERED -> if (darkPalette) Color(0xFFA78BFA) to Color(0xFF1E1038) else Color(0xFF6D28D9) to Color.White
                            OrderStatus.CANCELLED -> if (darkPalette) Color(0xFFF87171) to Color(0xFF3B0909) else Color(0xFFDC2626) to Color.White
                            else -> if (darkPalette) AcropinHazyGreyFillDark to AcropinHazyGreyInkDark else AcropinHazyGreyFillLight to AcropinHazyGreyInkLight
                        }
                        Button(
                            onClick = {
                                onStatusChange(targetStatus)
                                onClose()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = actionBg,
                                contentColor = actionFg
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = targetStatus.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold,
                                color = actionFg
                            )
                        }
                    }
                }
            }

            if (!order.paymentState.isAuthoritativeConfirmed) {
                if (allowManualCash) {
                    OutlinedButton(
                        onClick = onOpenCashPayment,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Collect Cash & Settle (Staff PIN)")
                    }
                } else {
                    Text(
                        text = "Manual cash settlement is disabled in Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CashSettlementDialog(
    order: Order,
    currency: String,
    allowLocalNotes: Boolean = false,
    onConfirm: (pin: String, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember(order.id) { mutableStateOf("") }
    var notes by remember(order.id, allowLocalNotes) { mutableStateOf("") }
    var error by remember(order.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Record Cash Settlement",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Confirm receipt of physical cash for ${order.tableNumber} (#${order.id}).",
                    style = MaterialTheme.typography.bodyMedium
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Amount to Collect:", fontWeight = FontWeight.Medium)
                        Text(
                            text = "$currency%.2f".format(order.totalAmount),
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (it.length <= 6 && it.all { digit -> digit in '0'..'9' }) pin = it
                        error = null
                    },
                    label = { Text("Staff / Owner PIN") },
                    placeholder = { Text("Enter 4 to 6 digits") },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                    ),
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    isError = error != null,
                    supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    modifier = Modifier.fillMaxWidth()
                )

                if (allowLocalNotes) OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Settlement Notes (Optional)") },
                    placeholder = { Text("e.g. Exact change, split with Table 2") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val isDarkDialog = MaterialTheme.colorScheme.background.luminance() < 0.5f
            Button(
                onClick = {
                    if (pin.length < 4) {
                        error = "Enter a cash PIN of 4 to 6 digits."
                    } else {
                        onConfirm(pin, notes)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDarkDialog) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight,
                    contentColor = if (isDarkDialog) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight
                ),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isDarkDialog) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Confirm Cash Payment", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
