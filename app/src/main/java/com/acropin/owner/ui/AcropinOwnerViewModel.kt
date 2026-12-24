package com.acropin.owner.ui

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acropin.owner.data.local.AcropinOwnerDatabase
import com.acropin.owner.data.local.OwnerPreferencesStore
import com.acropin.owner.data.model.*
import com.acropin.owner.data.remote.ApiClient
import com.acropin.owner.data.remote.OwnerPlanApi
import com.acropin.owner.data.remote.PlanCheckoutRequestDto
import com.acropin.owner.data.remote.UpdateUltraPlanControlsRequestDto
import com.acropin.owner.data.remote.VerifyPlanPaymentRequestDto
import com.acropin.owner.data.repository.AcropinRepository
import com.acropin.owner.data.repository.MenuThemeApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed class MenuThemeLoadState {
    data object Idle : MenuThemeLoadState()
    data object Loading : MenuThemeLoadState()
    data class Loaded(val activeThemeId: String) : MenuThemeLoadState()
    data class Error(val message: String, val isOffline: Boolean = false) : MenuThemeLoadState()
}

sealed class MenuThemeSaveState {
    data object Idle : MenuThemeSaveState()
    data class Saving(val targetThemeId: String) : MenuThemeSaveState()
    data class Success(val appliedThemeId: String, val message: String) : MenuThemeSaveState()
    data class Error(
        val message: String,
        val requiresTokenReentry: Boolean = false,
        val isOffline: Boolean = false,
        val failedThemeId: String? = null
    ) : MenuThemeSaveState()
}

sealed class BusinessDiscountsLoadState {
    data object Idle : BusinessDiscountsLoadState()
    data object SignedOut : BusinessDiscountsLoadState()
    data object Loading : BusinessDiscountsLoadState()
    data class Loaded(val settings: OffersDiscountSettings) : BusinessDiscountsLoadState()
    data class Error(val message: String, val isOffline: Boolean = false) : BusinessDiscountsLoadState()
}

sealed class BusinessDiscountsSaveState {
    data object Idle : BusinessDiscountsSaveState()
    data object Saving : BusinessDiscountsSaveState()
    data class Success(val settings: OffersDiscountSettings, val message: String) : BusinessDiscountsSaveState()
    data class Error(val message: String, val isOffline: Boolean = false) : BusinessDiscountsSaveState()
}

sealed interface QrApprovalState {
    data object Submitting : QrApprovalState
    data class Failed(val message: String) : QrApprovalState
}

enum class OwnerTab(val title: String) {
    HOME("Dashboard"),
    ORDERS("Live Orders"),
    MENU("Menu"),
    PAYMENT("Payment"),
    SETTINGS("Settings")
}

@Immutable
data class MenuCatalogRowUi(
    val item: MenuItem,
    val formattedPrice: String
)

@Immutable
data class MenuCatalogStatsUi(
    val totalCount: Int,
    val inStockCount: Int,
    val outOfStockCount: Int,
    val averagePriceFormatted: String,
    val activeCategoryCount: Int,
    val categoryCounts: Map<String, Int>
)

@Immutable
data class MenuCatalogUiState(
    val rows: List<MenuCatalogRowUi>,
    val stats: MenuCatalogStatsUi
)

@Immutable
data class OrderTicketUi(
    val order: Order,
    val formattedTotal: String,
    val formattedItemPrices: List<String>,
    val relativeTimeLabel: String
)

@Immutable
data class OrdersUiState(
    val tickets: List<OrderTicketUi>,
    val totalOrdersCount: Int,
    val statusCounts: Map<OrderStatus, Int>
)

enum class RevenueTimeRange(
    val shortLabel: String,
    val chartCaption: String,
    val avgCaptionPrefix: String
) {
    TODAY("Today", "Today's Revenue Trajectory", "Avg / slot"),
    SEVEN_DAYS("7D", "7-Day Revenue Trajectory", "Avg / day"),
    THIRTY_DAYS("30D", "30-Day Revenue Trajectory", "Avg / day")
}

@Immutable
data class DailyRevenuePoint(
    val dayStartMillis: Long,
    val shortDayLabel: String,
    val fullDateLabel: String,
    val settledRevenue: Double,
    val pendingRevenue: Double,
    val orderCount: Int,
    val isToday: Boolean
)

@Immutable
data class WeeklyRevenueTrendUi(
    val days: List<DailyRevenuePoint>,
    val totalSettledRevenue: Double,
    val totalPendingRevenue: Double,
    val dailyAverageRevenue: Double,
    val peakDayRevenue: Double,
    val totalOrdersCount: Int,
    val timeRange: RevenueTimeRange = RevenueTimeRange.SEVEN_DAYS
)

private val CATALOG_CATEGORIES = listOf(
    "All",
    "Starters",
    "Mains",
    "Breads & Rice",
    "Beverages",
    "Desserts",
    "Chef Specials"
)

sealed interface OwnerAuthenticationState {
    data object Idle : OwnerAuthenticationState
    data object SigningIn : OwnerAuthenticationState
    data object RegistrationRequired : OwnerAuthenticationState
    data class Authenticated(val activeRestaurantSlug: String, val restaurantCount: Int) : OwnerAuthenticationState
    data class Error(val message: String) : OwnerAuthenticationState
}

class AcropinOwnerViewModel(
    val repository: AcropinRepository = AcropinRepository(),
    private val planApiFactory: (String) -> OwnerPlanApi = { ApiClient.createPlanService(it) }
) : ViewModel() {

    private val _ownerAuthenticationState = MutableStateFlow<OwnerAuthenticationState>(OwnerAuthenticationState.Idle)
    val ownerAuthenticationState: StateFlow<OwnerAuthenticationState> = _ownerAuthenticationState.asStateFlow()
    // The Google ID token lives only in ViewModel memory until first restaurant registration.
    // It is never written to preferences or used as an API bearer token.
    private var pendingOwnerRegistrationIdToken: String? = null

    private val _isAppInitialized = MutableStateFlow(true)
    val isAppInitialized: StateFlow<Boolean> = _isAppInitialized.asStateFlow()
    private var contextAttached = false

    fun attachContext(context: Context) {
        if (contextAttached) return
        contextAttached = true
        _isAppInitialized.value = false
        try {
            repository.attachPersistence(OwnerPreferencesStore(context))
            val db = AcropinOwnerDatabase.getInstance(context)
            repository.attachRoomDatabase(db.easySetupDao())
            viewModelScope.launch {
                try {
                    repository.syncEasySetupStateFromRoom()
                } catch (_: Throwable) {
                    // Preserve preferences fallback if Room query fails unexpectedly
                } finally {
                    _isAppInitialized.value = true
                }
                repository.observeRoomEasySetupState()?.collect { entity ->
                    repository.applyObservedEasySetupState(entity)
                }
            }
        } catch (_: Throwable) {
            _isAppInitialized.value = true
        }
    }

    fun warmUpNonCriticalServices() {
        repository.warmUpNonCriticalClients()
    }

    val session = repository.session
    fun hasVerifiedOwnerAccess(): Boolean = repository.hasActiveOwnerSession()
    fun isPreviewMode(): Boolean = repository.isPreviewMode()
    val settings = repository.settings
    val easySetupCompleted = repository.easySetupCompleted
    val orders = repository.orders
    val menuItems = repository.menuItems
    val liveMenuCategories = repository.liveMenuCategories
    val tables = repository.tables
    val staffMembers = repository.staffMembers
    val offersSettings = repository.offersSettings
    val cashfreeCredentials = repository.cashfreeCredentials
    val isOffline = repository.isOffline
    val isLoading = repository.isLoading
    val isRetrying = repository.isRetrying
    val busyRateLimited = repository.busyRateLimited
    val busyExhausted = repository.busyExhausted
    suspend fun refreshOrdersQuietly() = repository.refreshOrders()
    val homeRevenue = repository.homeRevenue

    suspend fun loadHomeIfNeeded() {
        if (homeRevenue.value?.fromToday() != true) repository.refreshOrders(includeRevenue = true)
    }

    private val _cashfreeVerificationState =
        MutableStateFlow<CashfreeVerificationState>(CashfreeVerificationState.Idle)
    val cashfreeVerificationState: StateFlow<CashfreeVerificationState> =
        _cashfreeVerificationState.asStateFlow()

    private val _forceShowEasySetup = MutableStateFlow(false)
    val forceShowEasySetup: StateFlow<Boolean> = _forceShowEasySetup.asStateFlow()

    val attentionCount: StateFlow<Int> = orders
        .map { currentOrders ->
            currentOrders.count { it.status == OrderStatus.RECEIVED || it.isAttentionRequired }
        }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            repository.orders.value.count { it.status == OrderStatus.RECEIVED || it.isAttentionRequired }
        )

    private val _currentTab = MutableStateFlow(OwnerTab.HOME)
    val currentTab: StateFlow<OwnerTab> = _currentTab.asStateFlow()

    private val _openTablesInSettings = MutableStateFlow(false)
    val openTablesInSettings: StateFlow<Boolean> = _openTablesInSettings.asStateFlow()

    private val _qrApprovals = MutableStateFlow<Map<String, QrApprovalState>>(emptyMap())
    val qrApprovals = _qrApprovals.asStateFlow()

    private val _selectedOrder = MutableStateFlow<Order?>(null)
    val selectedOrder: StateFlow<Order?> = _selectedOrder.asStateFlow()

    private val _isEditingMenu = MutableStateFlow<MenuItem?>(null)
    val isEditingMenu: StateFlow<MenuItem?> = _isEditingMenu.asStateFlow()
    private val _showMenuDialog = MutableStateFlow(false)
    val showMenuDialog: StateFlow<Boolean> = _showMenuDialog.asStateFlow()

    private val _orderStatusFilter = MutableStateFlow<OrderStatus?>(null)
    val orderStatusFilter: StateFlow<OrderStatus?> = _orderStatusFilter.asStateFlow()

    private val _menuCategoryFilter = MutableStateFlow("All")
    val menuCategoryFilter: StateFlow<String> = _menuCategoryFilter.asStateFlow()

    private val _menuInStockOnly = MutableStateFlow(false)
    val menuInStockOnly: StateFlow<Boolean> = _menuInStockOnly.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _ordersSearchQuery = MutableStateFlow("")
    val ordersSearchQuery: StateFlow<String> = _ordersSearchQuery.asStateFlow()

    val menuCatalogCategories: List<String> = CATALOG_CATEGORIES

    val menuCatalogUiState: StateFlow<MenuCatalogUiState> = combine(
        menuItems,
        settings,
        menuCategoryFilter,
        searchQuery,
        menuInStockOnly
    ) { items, currentSettings, category, query, stockOnly ->
        buildMenuCatalogUiState(
            items = items,
            currencySymbol = currentSettings.currencySymbol,
            selectedCategory = category,
            searchQuery = query,
            inStockOnly = stockOnly
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = buildMenuCatalogUiState(
                items = repository.menuItems.value,
                currencySymbol = repository.settings.value.currencySymbol,
                selectedCategory = "All",
                searchQuery = "",
                inStockOnly = false
            )
        )

    val ordersUiState: StateFlow<OrdersUiState> = combine(
        orders,
        settings,
        orderStatusFilter,
        ordersSearchQuery
    ) { currentOrders, currentSettings, filter, query ->
        buildOrdersUiState(
            orders = currentOrders,
            currencySymbol = currentSettings.currencySymbol,
            selectedFilter = filter,
            searchQuery = query
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = buildOrdersUiState(
                orders = repository.orders.value,
                currencySymbol = repository.settings.value.currencySymbol,
                selectedFilter = null,
                searchQuery = ""
            )
        )

    private val _sharedMenuJson = MutableStateFlow<String?>(null)
    val sharedMenuJson: StateFlow<String?> = _sharedMenuJson.asStateFlow()
    private val _sharedMenuJsonUri = MutableStateFlow<Uri?>(null)
    val sharedMenuJsonUri: StateFlow<Uri?> = _sharedMenuJsonUri.asStateFlow()

    fun receiveSharedMenuJson(json: String) {
        _sharedMenuJson.value = json
    }

    fun clearSharedMenuJson() {
        _sharedMenuJson.value = null
    }

    fun receiveSharedMenuJsonUri(uri: Uri) {
        _sharedMenuJsonUri.value = uri
    }

    fun clearSharedMenuJsonUri() {
        _sharedMenuJsonUri.value = null
    }

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _showCashPaymentDialog = MutableStateFlow<Order?>(null)
    val showCashPaymentDialog: StateFlow<Order?> = _showCashPaymentDialog.asStateFlow()

    private val _showAddTableDialog = MutableStateFlow(false)
    val showAddTableDialog: StateFlow<Boolean> = _showAddTableDialog.asStateFlow()

    val salesSummary: StateFlow<SalesSummary> = orders.map {
        repository.getSalesSummary()
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        repository.getSalesSummary()
    )

    private val _revenueTimeRange = MutableStateFlow(RevenueTimeRange.SEVEN_DAYS)
    val revenueTimeRange: StateFlow<RevenueTimeRange> = _revenueTimeRange.asStateFlow()

    val revenueTrend: StateFlow<WeeklyRevenueTrendUi> = combine(
        orders,
        revenueTimeRange
    ) { currentOrders, range ->
        buildRevenueTrend(currentOrders, range)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = buildRevenueTrend(repository.orders.value, RevenueTimeRange.SEVEN_DAYS)
        )

    val weeklyRevenueTrend: StateFlow<WeeklyRevenueTrendUi> = orders
        .map { currentOrders ->
            buildWeeklyRevenueTrend(currentOrders)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = buildWeeklyRevenueTrend(repository.orders.value)
        )

    fun setRevenueTimeRange(range: RevenueTimeRange) {
        _revenueTimeRange.value = range
    }

    fun switchTab(tab: OwnerTab) {
        if (tab != OwnerTab.ORDERS && _currentTab.value == OwnerTab.ORDERS) {
            _selectedOrder.value = null
            _showCashPaymentDialog.value = null
        } else if (tab != OwnerTab.PAYMENT && _currentTab.value == OwnerTab.PAYMENT) {
            _showCashPaymentDialog.value = null
        }
        _currentTab.value = tab
    }

    fun openTablesFromSettings() {
        _openTablesInSettings.value = true
        switchTab(OwnerTab.SETTINGS)
    }

    fun consumeOpenTablesInSettings() {
        _openTablesInSettings.value = false
    }

    fun selectOrder(order: Order?) {
        _selectedOrder.value = order
    }

    fun openCashPaymentDialog(order: Order) {
        _showCashPaymentDialog.value = order
    }

    fun closeCashPaymentDialog() {
        _showCashPaymentDialog.value = null
    }

    fun openMenuEditor(item: MenuItem?) {
        _isEditingMenu.value = item
        _showMenuDialog.value = true
    }

    fun closeMenuEditor() {
        _showMenuDialog.value = false
        _isEditingMenu.value = null
    }

    fun openAddTableDialog() {
        _showAddTableDialog.value = true
    }

    fun closeAddTableDialog() {
        _showAddTableDialog.value = false
    }

    fun setOrderStatusFilter(status: OrderStatus?) {
        _orderStatusFilter.value = status
    }

    fun setMenuCategoryFilter(category: String) {
        _menuCategoryFilter.value = category
    }

    fun setMenuInStockOnly(inStockOnly: Boolean) {
        _menuInStockOnly.value = inStockOnly
    }

    fun toggleMenuInStockOnly() {
        _menuInStockOnly.value = !_menuInStockOnly.value
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setOrdersSearchQuery(query: String) {
        _ordersSearchQuery.value = query
    }

    fun refreshOrders() {
        viewModelScope.launch {
            repository.refreshOrders(includeRevenue = true)
            if (!repository.isOffline.value) _toastMessage.value = "Synced with Tapzaika server"
        }
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus, reason: String? = null) {
        viewModelScope.launch {
            val result = repository.updateOrderStatus(orderId, newStatus, reason)
            result.onSuccess { updated ->
                _selectedOrder.value = updated
                _toastMessage.value = "Order updated to ${newStatus.label}"
            }.onFailure { err ->
                if (err !is com.acropin.owner.data.repository.StaffBusyException) _toastMessage.value = err.message ?: "Failed to update order status"
            }
        }
    }

    fun approveRotatingQrOrder(orderId: String, markCashPayment: Boolean = false) {
        viewModelScope.launch {
            if (_qrApprovals.value[orderId] == QrApprovalState.Submitting) return@launch
            _qrApprovals.update { it + (orderId to QrApprovalState.Submitting) }
            try {
                repository.approveRotatingQrOrder(orderId, markCashPayment)
                    .onSuccess { confirmed ->
                        _selectedOrder.value = confirmed
                        _toastMessage.value = if (markCashPayment && !confirmed.paymentState.isAuthoritativeConfirmed) {
                            "${confirmed.tableNumber} QR approval confirmed · Cash due"
                        } else {
                            "${confirmed.tableNumber} QR approval confirmed"
                        }
                    }
                    .onFailure { error ->
                        val failure = QrApprovalState.Failed(error.message ?: "QR approval could not be confirmed.")
                        _qrApprovals.update { it + (orderId to failure) }
                    }
            } finally {
                _qrApprovals.update {
                    if (it[orderId] == QrApprovalState.Submitting) it - orderId else it
                }
            }
        }
    }

    fun approveManagerOrder(orderId: String) {
        viewModelScope.launch {
            val result = repository.approveManagerOrder(orderId)
            result.onSuccess { updated ->
                _selectedOrder.value = updated
                _toastMessage.value = "${updated.tableNumber} approved by manager"
            }.onFailure { err ->
                if (err !is com.acropin.owner.data.repository.StaffBusyException) _toastMessage.value = err.message ?: "Failed to approve order"
            }
        }
    }

    private val cashInFlight = mutableSetOf<Pair<String, String>>()

    fun recordCashPayment(orderId: String, staffPin: String, notes: String? = null) {
        viewModelScope.launch {
            val owner = session.value
            val key = owner.restaurantId to orderId
            if (!cashInFlight.add(key)) return@launch
            val result = try {
                repository.recordCashPayment(orderId, staffPin, notes)
            } finally {
                cashInFlight.remove(key)
            }
            if (owner != session.value) return@launch
            result.onSuccess { updated ->
                _selectedOrder.value = updated
                closeCashPaymentDialog()
                _toastMessage.value = "Cash payment verified & order recorded as settled"
            }.onFailure { err ->
                _toastMessage.value = err.message ?: "Cash recording failed"
            }
        }
    }

    fun toggleMenuItemAvailability(dishId: String, isAvailable: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleMenuItemAvailability(dishId, isAvailable)
            result.onSuccess {
                _toastMessage.value = if (isAvailable) "Item set to In Stock" else "Item marked Sold Out"
            }.onFailure { if (it !is com.acropin.owner.data.repository.StaffBusyException) {
                _toastMessage.value = "Availability could not be saved."
            } }
        }
    }

    fun saveMenuItem(item: MenuItem) {
        viewModelScope.launch {
            val result = repository.saveMenuItem(item)
            result.onSuccess {
                closeMenuEditor()
                _toastMessage.value = "Dish '${it.name}' saved successfully"
            }.onFailure { err ->
                _toastMessage.value = err.message ?: "Failed to save dish"
            }
        }
    }

    suspend fun refreshLiveMenu(): Result<Unit> = repository.refreshLiveMenu()

    fun importMenuItems(items: List<MenuItem>) {
        if (items.isEmpty()) return
        val targetSession = session.value
        val targetSettings = settings.value
        viewModelScope.launch {
            var savedCount = 0
            var failureMessage: String? = null
            for (item in items) {
                val current = settings.value
                if (session.value != targetSession || current.restaurantId != targetSettings.restaurantId ||
                    current.businessSlug != targetSettings.businessSlug || current.serverBaseUrl != targetSettings.serverBaseUrl
                ) {
                    failureMessage = "The active restaurant changed."
                    break
                }
                repository.saveMenuItem(item)
                    .onSuccess { savedCount++ }
                    .onFailure { if (failureMessage == null) failureMessage = "${item.name}: ${it.message ?: "Could not save dish."}" }
            }
            if (savedCount > 0) {
                repository.refreshLiveMenu()
            }
            _toastMessage.value = listOfNotNull("Added $savedCount of ${items.size} dishes.", failureMessage).joinToString(" ")
        }
    }

    fun showMessage(message: String) {
        _toastMessage.value = message
    }

    private val _requestedImageDishNames = MutableStateFlow<Set<String>>(emptySet())
    val requestedImageDishNames: StateFlow<Set<String>> = _requestedImageDishNames.asStateFlow()

    fun quickUpdateDishPrice(item: MenuItem, newPrice: Double) {
        if (!newPrice.isFinite() || newPrice <= 0.0) {
            _toastMessage.value = "Price must be greater than zero."
            return
        }
        viewModelScope.launch {
            val updated = item.copy(price = newPrice) // Explicitly preserves imageUrl, category, dietary, availability
            val result = repository.saveMenuItem(updated)
            result.onSuccess {
                _toastMessage.value = "Price updated for ${it.name}"
            }.onFailure { err ->
                _toastMessage.value = err.message ?: "Could not update price. Previous price restored."
            }
        }
    }

    fun quickRenameDish(item: MenuItem, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) {
            _toastMessage.value = "Dish name cannot be empty."
            return
        }
        viewModelScope.launch {
            val updated = item.copy(name = clean) // Explicitly preserves existing/manual imageUrl
            val result = repository.saveMenuItem(updated)
            result.onSuccess {
                _toastMessage.value = "Dish renamed to '${it.name}'"
            }.onFailure { err ->
                _toastMessage.value = err.message ?: "Could not rename dish."
            }
        }
    }

    fun bulkUpdatePrices(updates: List<Pair<MenuItem, Double>>) {
        if (updates.isEmpty()) return
        val targetSession = session.value
        val targetSettings = settings.value
        viewModelScope.launch {
            var updatedCount = 0
            var failureMessage: String? = null
            for ((item, newPrice) in updates) {
                val current = settings.value
                if (session.value != targetSession || current.restaurantId != targetSettings.restaurantId ||
                    current.businessSlug != targetSettings.businessSlug || current.serverBaseUrl != targetSettings.serverBaseUrl
                ) {
                    failureMessage = "Active restaurant changed. Stopped remaining updates."
                    break
                }
                repository.saveMenuItem(item.copy(price = newPrice))
                    .onSuccess { updatedCount++ }
                    .onFailure { if (failureMessage == null) failureMessage = "${item.name}: ${it.message ?: "Update failed."}" }
            }
            _toastMessage.value = listOfNotNull(
                "Updated prices for $updatedCount of ${updates.size} dishes.",
                failureMessage
            ).joinToString(" ")
        }
    }

    /**
     * Publishes imported dishes without silently overwriting existing menu items
     * sharing the same normalized category + name, and queues only unmatched dish names.
     */
    fun publishImportedMenuItems(items: List<MenuItem>, missingImageDishNames: List<String>) {
        if (items.isEmpty()) return
        val targetSession = session.value
        val targetSettings = settings.value
        val existingKeys = menuItems.value.map { "${it.category.trim().lowercase()}|${it.name.trim().lowercase()}" }.toSet()
        val toCreate = items.filterNot {
            val key = "${it.category.trim().lowercase()}|${it.name.trim().lowercase()}"
            key in existingKeys
        }
        val skippedExisting = items.size - toCreate.size

        viewModelScope.launch {
            var savedCount = 0
            var failureMessage: String? = null
            for (item in toCreate) {
                val current = settings.value
                if (session.value != targetSession || current.restaurantId != targetSettings.restaurantId ||
                    current.businessSlug != targetSettings.businessSlug || current.serverBaseUrl != targetSettings.serverBaseUrl
                ) {
                    failureMessage = "The active restaurant changed."
                    break
                }
                repository.saveMenuItem(item)
                    .onSuccess { savedCount++ }
                    .onFailure { if (failureMessage == null) failureMessage = "${item.name}: ${it.message ?: "Could not save dish."}" }
            }

            if (savedCount > 0) {
                repository.refreshLiveMenu()
            }

            if (missingImageDishNames.isNotEmpty()) {
                submitMissingImageRequestsInternal(missingImageDishNames)
            }

            val summary = buildList {
                add("Published $savedCount new dish(es).")
                if (skippedExisting > 0) add("Skipped $skippedExisting existing dish(es) to avoid overwriting.")
                if (missingImageDishNames.isNotEmpty()) add("Queued ${missingImageDishNames.size} missing image name(s).")
                if (failureMessage != null) add(failureMessage)
            }.joinToString(" ")
            _toastMessage.value = summary
        }
    }

    fun submitMissingImageRequests(dishNames: List<String>) {
        viewModelScope.launch {
            val queued = submitMissingImageRequestsInternal(dishNames)
            if (queued > 0) {
                _toastMessage.value = "Queued $queued dish name(s) for library photos."
            }
        }
    }

    private suspend fun submitMissingImageRequestsInternal(dishNames: List<String>): Int {
        // Deduplicate & only submit dish names (never prices or private menu data)
        val cleanNames = dishNames.map { it.trim().take(100) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .filterNot { it.lowercase() in _requestedImageDishNames.value }
        if (cleanNames.isEmpty()) return 0

        val normalizedSet = cleanNames.map { it.lowercase() }.toSet()
        _requestedImageDishNames.update { it + normalizedSet }

        if (!repository.hasActiveOwnerSession()) return cleanNames.size
        val slug = session.value.restaurantId
        var submitted = 0
        for (dishName in cleanNames.take(40)) {
            runCatching {
                repository.withPhotoApi(slug) { api, token ->
                    api.requestDish(token, slug, mapOf("name" to dishName))
                }
            }.onSuccess { submitted++ }
        }
        return if (submitted > 0) submitted else cleanNames.size
    }

    fun deleteMenuItem(dishId: String) {
        viewModelScope.launch {
            repository.deleteMenuItem(dishId)
                .onSuccess { _toastMessage.value = "Dish removed from active menu" }
                .onFailure { _toastMessage.value = it.message ?: "Could not remove dish." }
        }
    }

    suspend fun refreshTables() {
        repository.refreshTables().onFailure { _toastMessage.value = it.message ?: "Could not load tables." }
    }

    fun saveTable(tableNumber: String, zone: String, capacity: Int) {
        viewModelScope.launch {
            repository.createTable(tableNumber, zone, capacity).onSuccess { newTable ->
                closeAddTableDialog()
                _toastMessage.value = "Table & QR link generated for ${newTable.tableNumber}"
            }.onFailure { _toastMessage.value = it.message ?: "Could not create table." }
        }
    }

    private val _replacingQr = MutableStateFlow<String?>(null)
    val replacingQr = _replacingQr.asStateFlow()

    fun rotateTableQrToken(tableNumber: String) {
        viewModelScope.launch {
            if (!_replacingQr.compareAndSet(null, tableNumber)) return@launch
            try {
                repository.rotateTableQrToken(tableNumber).onSuccess { rotated ->
                    _toastMessage.value = "New QR for ${rotated.tableNumber}. Replace all printed copies."
                }.onFailure { err ->
                    _toastMessage.value = err.message ?: "Could not replace QR code"
                }
            } finally {
                _replacingQr.value = null
            }
        }
    }

    fun addStaffMember(name: String, role: String, pin: String): Result<StaffMember> {
        val result = repository.addStaffMember(name, role, pin)
        result.onSuccess { member ->
            _toastMessage.value = "${member.name} added to floor staff"
        }.onFailure { err ->
            _toastMessage.value = err.message ?: "Could not add staff member"
        }
        return result
    }

    fun toggleStaffActive(staffId: String) {
        repository.toggleStaffActive(staffId).onSuccess { member ->
            _toastMessage.value = if (member.isActive) {
                "${member.name} marked On Duty"
            } else {
                "${member.name} marked Off Duty"
            }
        }
    }

    fun removeStaffMember(staffId: String) {
        repository.removeStaffMember(staffId).onSuccess {
            _toastMessage.value = "Staff member removed"
        }
    }

    fun allowCashOnThisDevice(allowed: Boolean) {
        repository.updateSettings(repository.settings.value.copy(allowStaffManualCash = allowed))
    }

    fun updateSettings(newSettings: RestaurantSettings, confirmationMessage: String = "Restaurant settings saved") {
        repository.updateSettings(newSettings)
        _toastMessage.value = confirmationMessage
    }

    fun syncVenueBranding(
        newSettings: RestaurantSettings,
        confirmationMessage: String = "Restaurant & menu settings updated"
    ) {
        repository.updateSettings(newSettings)
        publishBranding(settings.value, confirmationMessage)
    }

    private fun publishBranding(target: RestaurantSettings, confirmation: String) {
        val owner = session.value
        _toastMessage.value = "Saved on this device"
        if (target.businessSlug.isBlank()) return
        viewModelScope.launch {
            if (owner != session.value || target != settings.value) return@launch
            val result = repository.syncBranding(target)
            if (owner == session.value && target == settings.value) {
                _toastMessage.value = result.fold({ confirmation }, { "Saved locally. ${it.message}" })
            }
        }
    }

    fun selectSeededVenue(preset: StorefrontThemeCatalog.SeededVenuePreset) {
        val updated = settings.value.copy(
            businessSlug = preset.slug,
            name = preset.displayName,
            venueType = preset.venueType
        )
        repository.updateSettings(updated)
        loadCurrentMenuTheme(preset.slug)
    }

    fun openEasySetup() {
        _forceShowEasySetup.value = true
    }

    fun closeEasySetup() {
        _forceShowEasySetup.value = false
    }

    private fun requireVerifiedOwnerForSetup(): Boolean {
        if (repository.hasActiveOwnerSession()) return true
        _toastMessage.value = "Verify your Google Owner account before completing restaurant setup."
        return false
    }

    fun completeEasySetup() {
        if (!requireVerifiedOwnerForSetup()) return
        repository.markEasySetupCompleted(true)
        _forceShowEasySetup.value = false
        viewModelScope.launch { repository.persistEasySetupCompleted(true) }
        _toastMessage.value = "Restaurant setup saved for ${settings.value.name}"
    }

    fun completeEasySetupAndOpenTables() {
        if (!requireVerifiedOwnerForSetup()) return
        repository.markEasySetupCompleted(true)
        _forceShowEasySetup.value = false
        viewModelScope.launch { repository.persistEasySetupCompleted(true) }
        openTablesFromSettings()
        _toastMessage.value = "Table QR setup opened for ${settings.value.name}"
    }

    fun skipEasySetup() {
        if (!requireVerifiedOwnerForSetup()) return
        repository.markEasySetupCompleted(true)
        _forceShowEasySetup.value = false
        viewModelScope.launch { repository.persistEasySetupCompleted(true) }
    }

    fun saveEasySetupVenue(
        businessSlug: String = "",
        ownerName: String = settings.value.ownerName,
        restaurantName: String = settings.value.name,
        restaurantAddress: String = settings.value.restaurantAddress,
        tagline: String = settings.value.tagline,
        showTagline: Boolean = settings.value.showTagline,
        themeId: String = settings.value.themeId,
        logoUrl: String = settings.value.logoUrl,
        venueType: String,
        currencySymbol: String,
        serverBaseUrl: String = settings.value.serverBaseUrl,
        ownerToken: String = ""
    ): Boolean {
        if (!repository.hasActiveOwnerSession()) {
            _toastMessage.value = "Connect a verified Owner restaurant before saving setup."
            return false
        }
        val result = repository.saveEasySetupVenue(
            businessSlug = businessSlug,
            ownerName = ownerName,
            restaurantName = restaurantName,
            restaurantAddress = restaurantAddress,
            tagline = tagline,
            showTagline = showTagline,
            themeId = themeId,
            logoUrl = logoUrl,
            venueType = venueType,
            currencySymbol = currencySymbol,
            serverBaseUrl = serverBaseUrl,
            ownerToken = ownerToken
        )
        return result.fold(
            onSuccess = { saved ->
                publishBranding(saved, "Restaurant details saved")
                true
            },
            onFailure = { err ->
                _toastMessage.value = err.message ?: "Check restaurant details"
                false
            }
        )
    }

    @Suppress("UNUSED_PARAMETER")
    fun saveCashfreeCredentials(
        environment: String,
        clientId: String,
        clientSecret: String,
        webhookSecret: String = "",
        accountType: String = settings.value.cashfreeAccountType
    ): Boolean {
        _cashfreeVerificationState.value = CashfreeVerificationState.Idle
        _toastMessage.value = "Cashfree API and webhook secrets are configured on the server only. Do not enter them in the Owner app."
        return false
    }

    fun saveAndSyncCashfreeKyc(updatedSettings: RestaurantSettings, verifyAfterSave: Boolean = false) {
        if (_cashfreeVerificationState.value is CashfreeVerificationState.Verifying) return
        val venue = currentVenue()
        // Easy Setup may have saved credentials during this same click. Merge only form fields.
        val target = settings.value.copy(
            cashfreeAccountType = updatedSettings.cashfreeAccountType,
            cashfreeLegalName = updatedSettings.cashfreeLegalName,
            cashfreePanNumber = updatedSettings.cashfreePanNumber,
            cashfreeGstin = updatedSettings.cashfreeGstin,
            cashfreeBankAccountNumber = updatedSettings.cashfreeBankAccountNumber,
            cashfreeIfscCode = updatedSettings.cashfreeIfscCode,
            cashfreeUpiId = updatedSettings.cashfreeUpiId
        )
        if (target.restaurantId != updatedSettings.restaurantId || target.serverBaseUrl != updatedSettings.serverBaseUrl) return
        _cashfreeVerificationState.value = CashfreeVerificationState.Verifying
        viewModelScope.launch {
            val result = repository.syncCashfreeKyc(target)
            if (venue != currentVenue()) {
                _cashfreeVerificationState.value = CashfreeVerificationState.Idle
                return@launch
            }
            _cashfreeVerificationState.value = CashfreeVerificationState.Idle
            result.fold(
                { if (verifyAfterSave) verifyCashfreeKycStatus() else _toastMessage.value = "Merchant profile saved. Verification pending." },
                { _toastMessage.value = it.message ?: "KYC sync failed." }
            )
        }
    }

    fun verifyCashfreeKycStatus() {
        if (_cashfreeVerificationState.value is CashfreeVerificationState.Verifying) return
        _cashfreeVerificationState.value = CashfreeVerificationState.Verifying
        viewModelScope.launch {
            val venue = currentVenue()
            val result = repository.verifyCashfreeStatus()
            if (venue != currentVenue()) {
                _cashfreeVerificationState.value = CashfreeVerificationState.Idle
                return@launch
            }
            result.fold(
                onSuccess = { resp ->
                    val status = resp.kycStatus ?: resp.status ?: settings.value.cashfreeKycStatus
                    val onlineEnabled = resp.verified == true && resp.onlineOrdersEnabled == true && status in setOf("VERIFIED", "ACTIVE", "APPROVED")
                    val msg = resp.message ?: if (onlineEnabled) {
                        "KYC verified for online orders."
                    } else {
                        "Verification status: $status"
                    }
                    _cashfreeVerificationState.value = CashfreeVerificationState.ResultStatus(
                        status = status,
                        onlineOrdersEnabled = onlineEnabled,
                        message = msg,
                        isOfflineOrError = false
                    )
                    _toastMessage.value = msg
                },
                onFailure = { err ->
                    val msg = err.message ?: "Could not verify Cashfree KYC status"
                    _cashfreeVerificationState.value = CashfreeVerificationState.ResultStatus(
                        status = settings.value.cashfreeKycStatus,
                        onlineOrdersEnabled = false,
                        message = msg,
                        isOfflineOrError = true
                    )
                    _toastMessage.value = msg
                }
            )
        }
    }

    fun launchHostedOwnerPortal(context: Context, overrideUrl: String? = null) {
        val rawUrl = (overrideUrl ?: settings.value.hostedOwnerPortalUrl).trim()
        val parsed = runCatching { Uri.parse(rawUrl) }.getOrNull()
        if (parsed == null || parsed.scheme?.lowercase() != "https" || parsed.host.isNullOrBlank()) {
            _toastMessage.value = "Enter a valid https:// owner portal URL first."
            return
        }
        try {
            val customTabsIntent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            customTabsIntent.launchUrl(context, parsed)
        } catch (_: Exception) {
            _toastMessage.value = "Could not open browser. Verify a browser app is installed."
        }
    }

    fun dismissToast() {
        _toastMessage.value = null
    }

    fun authenticateWithGoogle(
        displayName: String,
        photoUrl: String,
        idToken: String,
        showConfirmationToast: Boolean = true
    ) {
        val credential = idToken.trim()
        if (credential.isEmpty()) {
            _ownerAuthenticationState.value = OwnerAuthenticationState.Error("Google did not return an ID token.")
            _toastMessage.value = "Google Sign-In failed. Please retry."
            return
        }
        _ownerAuthenticationState.value = OwnerAuthenticationState.SigningIn
        viewModelScope.launch {
            val result = repository.authenticateWithGoogle(
                idToken = credential,
                displayName = displayName,
                photoUrl = photoUrl
            )
            result.fold(
                onSuccess = { auth ->
                    when (auth) {
                        is com.acropin.owner.data.repository.OwnerAuthenticationResult.Authenticated -> {
                            pendingOwnerRegistrationIdToken = null
                            _ownerAuthenticationState.value = OwnerAuthenticationState.Authenticated(
                                auth.activeRestaurantSlug, auth.restaurantCount
                            )
                            if (showConfirmationToast) {
                                _toastMessage.value = "Owner access verified for ${settings.value.name}"
                            }
                        }
                        com.acropin.owner.data.repository.OwnerAuthenticationResult.RegistrationRequired -> {
                            pendingOwnerRegistrationIdToken = credential
                            _ownerAuthenticationState.value = OwnerAuthenticationState.RegistrationRequired
                            _toastMessage.value = "Google identity verified. Register your restaurant to activate Owner access."
                        }
                    }
                },
                onFailure = { error ->
                    pendingOwnerRegistrationIdToken = null
                    val message = error.message ?: "Owner sign-in could not be verified."
                    _ownerAuthenticationState.value = OwnerAuthenticationState.Error(message)
                    _toastMessage.value = message
                }
            )
        }
    }

    fun registerOwnerRestaurant(restaurantName: String, onComplete: (Boolean) -> Unit = {}) {
        val token = pendingOwnerRegistrationIdToken
        if (token.isNullOrBlank()) {
            val message = "Your verified Google sign-in is no longer available. Sign in again before registering."
            _ownerAuthenticationState.value = OwnerAuthenticationState.Error(message)
            _toastMessage.value = message
            onComplete(false)
            return
        }
        _ownerAuthenticationState.value = OwnerAuthenticationState.SigningIn
        viewModelScope.launch {
            repository.registerOwnerRestaurant(token, restaurantName).fold(
                onSuccess = { auth ->
                    if (auth is com.acropin.owner.data.repository.OwnerAuthenticationResult.Authenticated) {
                        pendingOwnerRegistrationIdToken = null
                        _ownerAuthenticationState.value = OwnerAuthenticationState.Authenticated(
                            auth.activeRestaurantSlug, auth.restaurantCount
                        )
                        _toastMessage.value = "Restaurant registration confirmed by the server."
                        onComplete(true)
                    } else {
                        val message = "The server did not confirm an active Owner membership."
                        _ownerAuthenticationState.value = OwnerAuthenticationState.Error(message)
                        _toastMessage.value = message
                        onComplete(false)
                    }
                },
                onFailure = { error ->
                    val message = error.message ?: "Restaurant registration failed."
                    _ownerAuthenticationState.value = OwnerAuthenticationState.Error(message)
                    _toastMessage.value = message
                    onComplete(false)
                }
            )
        }
    }

    fun switchOwnerRestaurant(slug: String) {
        repository.selectOwnerRestaurant(slug).fold(
            onSuccess = {
                _selectedOrder.value = null
                _qrApprovals.value = emptyMap()
                offersRequest++
                offersVenue = null
                _discountsLoadState.value = BusinessDiscountsLoadState.Idle
                _discountsSaveState.value = BusinessDiscountsSaveState.Idle
                _toastMessage.value = "Switched to ${settings.value.name}"
                viewModelScope.launch {
                    repository.refreshOrders(includeRevenue = true)
                    repository.refreshLiveMenu()
                    repository.refreshTables()
                }
            },
            onFailure = { error -> _toastMessage.value = error.message ?: "Could not switch restaurant." }
        )
    }

    fun refreshOwnerMemberships() {
        viewModelScope.launch {
            repository.refreshOwnerMemberships().fold(
                onSuccess = { entries -> _toastMessage.value = "Verified ${entries.size} active restaurant memberships." },
                onFailure = { error -> _toastMessage.value = error.message ?: "Could not refresh Owner access." }
            )
        }
    }

    fun updateLanguage(languageTag: String, languageLabel: String) {
        val cleanTag = languageTag.trim().ifEmpty { "en" }
        val updated = settings.value.copy(appLanguageTag = cleanTag)
        repository.updateSettings(updated)
        _toastMessage.value = "Language set to $languageLabel"
    }

    fun logout() {
        _selectedOrder.value = null
        _qrApprovals.value = emptyMap()
        offersRequest++
        offersVenue = null
        pendingOwnerRegistrationIdToken = null
        _ownerAuthenticationState.value = OwnerAuthenticationState.Idle
        _discountsLoadState.value = BusinessDiscountsLoadState.Idle
        _discountsSaveState.value = BusinessDiscountsSaveState.Idle
        _cashfreeVerificationState.value = CashfreeVerificationState.Idle
        val tokensToRevoke = repository.logout()
        viewModelScope.launch { repository.revokeOwnerSessions(tokensToRevoke) }
        _toastMessage.value = "Signed out of Tapzaika"
    }

    fun updateOffersPreferences(
        updated: OffersDiscountSettings,
        confirmationMessage: String? = null
    ) {
        repository.updateOffersSettings(updated)
        if (!confirmationMessage.isNullOrBlank()) {
            _toastMessage.value = confirmationMessage
        }
    }

    fun saveOffer(offer: RestaurantOffer): Boolean {
        val result = repository.saveOffer(offer)
        return result.fold(
            onSuccess = { saved ->
                _toastMessage.value = "Offer ${saved.promoCode} saved"
                true
            },
            onFailure = { err ->
                _toastMessage.value = err.message ?: "Check offer details"
                false
            }
        )
    }

    fun toggleOfferActive(offerId: String) {
        val updated = repository.toggleOfferActive(offerId)
        val toggled = updated.offers.firstOrNull { it.id == offerId }
        if (toggled != null) {
            _toastMessage.value = if (toggled.isActive) {
                "${toggled.promoCode} enabled"
            } else {
                "${toggled.promoCode} paused"
            }
        }
    }

    fun deleteOffer(offerId: String) {
        repository.deleteOffer(offerId)
        _toastMessage.value = "Offer removed"
    }

    private val _discountsLoadState = MutableStateFlow<BusinessDiscountsLoadState>(BusinessDiscountsLoadState.Idle)
    val discountsLoadState: StateFlow<BusinessDiscountsLoadState> = _discountsLoadState.asStateFlow()

    private val _discountsSaveState = MutableStateFlow<BusinessDiscountsSaveState>(BusinessDiscountsSaveState.Idle)
    val discountsSaveState: StateFlow<BusinessDiscountsSaveState> = _discountsSaveState.asStateFlow()

    private var offersRequest = 0L
    private var offersVenue: Triple<String, String, com.acropin.owner.data.model.OwnerSession>? = null

    private fun currentVenue() = Triple(settings.value.serverBaseUrl, settings.value.restaurantId, session.value)

    fun loadBusinessDiscounts(forceRefresh: Boolean = false) {
        val venue = currentVenue()
        if (venue != offersVenue) {
            offersVenue = venue
            _discountsSaveState.value = BusinessDiscountsSaveState.Idle
            _discountsLoadState.value = BusinessDiscountsLoadState.Idle
        }
        if (!repository.hasActiveOwnerSession()) {
            _discountsSaveState.value = BusinessDiscountsSaveState.Idle
            _discountsLoadState.value = BusinessDiscountsLoadState.SignedOut
            return
        }
        if (_discountsSaveState.value is BusinessDiscountsSaveState.Saving) return
        if (_discountsLoadState.value is BusinessDiscountsLoadState.Loading && !forceRefresh) return
        val request = ++offersRequest
        _discountsLoadState.value = BusinessDiscountsLoadState.Loading
        viewModelScope.launch {
            val result = repository.fetchBusinessDiscounts()
            if (request != offersRequest || venue != currentVenue()) return@launch
            result.onSuccess { loaded ->
                _discountsLoadState.value = BusinessDiscountsLoadState.Loaded(loaded)
            }.onFailure { err ->
                val apiErr = err as? MenuThemeApiException
                if (apiErr?.httpCode == 401 && !repository.hasActiveOwnerSession()) {
                    _discountsLoadState.value = BusinessDiscountsLoadState.SignedOut
                } else {
                    _discountsLoadState.value = BusinessDiscountsLoadState.Error(
                        message = err.message ?: "Could not load your offers.",
                        isOffline = apiErr?.isOffline == true
                    )
                }
            }
        }
    }

    fun discardPhoneOnlyOffer(offerId: String) {
        repository.discardPhoneOnlyOffer(offerId)
        val current = _discountsLoadState.value
        if (current is BusinessDiscountsLoadState.Loaded) {
            _discountsLoadState.value = BusinessDiscountsLoadState.Loaded(repository.offersSettings.value)
        }
        _toastMessage.value = "Removed unpublished phone offer"
    }

    fun saveOffersDraft(
        offers: List<RestaurantOffer>,
        phoneOnlyOffers: List<RestaurantOffer> = repository.offersSettings.value.phoneOnlyOffers
    ) {
        val current = repository.offersSettings.value
        saveBusinessDiscounts(
            offers = offers,
            welcomeLoyaltyPoints = current.welcomeLoyaltyPoints,
            googleReviewUrl = current.googleReviewUrl,
            phoneOnlyOffersOverride = phoneOnlyOffers,
            successMessage = "Offers saved! Guests see your changes live on the menu."
        )
    }

    fun saveWelcomeLoyaltyPoints(welcomeLoyaltyPoints: Int) {
        val current = repository.offersSettings.value
        saveBusinessDiscounts(
            offers = current.offers,
            welcomeLoyaltyPoints = welcomeLoyaltyPoints,
            googleReviewUrl = current.googleReviewUrl,
            phoneOnlyOffersOverride = current.phoneOnlyOffers,
            successMessage = "Welcome loyalty points saved!"
        )
    }

    fun saveGoogleReviewUrl(googleReviewUrl: String) {
        val current = repository.offersSettings.value
        saveBusinessDiscounts(
            offers = current.offers,
            welcomeLoyaltyPoints = current.welcomeLoyaltyPoints,
            googleReviewUrl = googleReviewUrl,
            phoneOnlyOffersOverride = current.phoneOnlyOffers,
            successMessage = "Google review link saved!"
        )
    }

    fun saveBusinessDiscounts(
        offers: List<RestaurantOffer>,
        welcomeLoyaltyPoints: Int,
        googleReviewUrl: String,
        phoneOnlyOffersOverride: List<RestaurantOffer>? = null,
        successMessage: String = "Offers saved! Guests see your changes live on the menu."
    ) {
        if (!repository.hasActiveOwnerSession()) {
            _discountsSaveState.value = BusinessDiscountsSaveState.Error(
                message = "Sign in as the owner before saving changes."
            )
            return
        }
        if (_discountsSaveState.value is BusinessDiscountsSaveState.Saving) return
        val venue = currentVenue()
        val request = ++offersRequest
        _discountsSaveState.value = BusinessDiscountsSaveState.Saving
        viewModelScope.launch {
            val result = repository.saveBusinessDiscounts(
                offers = offers,
                welcomeLoyaltyPoints = welcomeLoyaltyPoints,
                googleReviewUrl = googleReviewUrl,
                phoneOnlyOffersOverride = phoneOnlyOffersOverride
            )
            if (request != offersRequest || venue != currentVenue()) return@launch
            result.onSuccess { saved ->
                _discountsLoadState.value = BusinessDiscountsLoadState.Loaded(saved)
                _discountsSaveState.value = BusinessDiscountsSaveState.Success(
                    settings = saved,
                    message = successMessage
                )
            }.onFailure { err ->
                val apiErr = err as? MenuThemeApiException
                _discountsSaveState.value = BusinessDiscountsSaveState.Error(
                    message = err.message ?: "Could not save your offers right now.",
                    isOffline = apiErr?.isOffline == true
                )
            }
        }
    }

    fun clearDiscountsSaveState() {
        _discountsSaveState.value = BusinessDiscountsSaveState.Idle
    }

    private val _menuThemeLoadState = MutableStateFlow<MenuThemeLoadState>(MenuThemeLoadState.Idle)
    val menuThemeLoadState: StateFlow<MenuThemeLoadState> = _menuThemeLoadState.asStateFlow()

    private val _menuThemeSaveState = MutableStateFlow<MenuThemeSaveState>(MenuThemeSaveState.Idle)
    val menuThemeSaveState: StateFlow<MenuThemeSaveState> = _menuThemeSaveState.asStateFlow()

    fun saveBusinessSlugAndLoadTheme(slug: String) {
        val cleanSlug = slug.trim()
        if (cleanSlug.isEmpty()) {
            _menuThemeLoadState.value = MenuThemeLoadState.Error("Enter your business slug to load the current theme.")
            return
        }
        if (cleanSlug != settings.value.businessSlug) {
            repository.updateSettings(settings.value.copy(businessSlug = cleanSlug))
        }
        loadCurrentMenuTheme(cleanSlug)
    }

    fun loadCurrentMenuTheme(slugOverride: String? = null) {
        val targetSlug = (slugOverride ?: settings.value.businessSlug).trim()
        if (targetSlug.isEmpty()) {
            _menuThemeLoadState.value = MenuThemeLoadState.Idle
            return
        }
        if (_menuThemeLoadState.value is MenuThemeLoadState.Loading) return
        _menuThemeLoadState.value = MenuThemeLoadState.Loading
        viewModelScope.launch {
            val result = repository.fetchMenuTheme(targetSlug)
            result.onSuccess { themeId ->
                _menuThemeLoadState.value = MenuThemeLoadState.Loaded(themeId)
            }.onFailure { err ->
                val apiErr = err as? MenuThemeApiException
                _menuThemeLoadState.value = MenuThemeLoadState.Error(
                    message = err.message ?: "Failed to load current menu theme.",
                    isOffline = apiErr?.isOffline == true
                )
            }
        }
    }

    fun applyMenuTheme(slug: String, themeId: String) {
        if (_menuThemeSaveState.value is MenuThemeSaveState.Saving) return
        val cleanSlug = slug.trim()
        if (cleanSlug.isEmpty()) {
            _menuThemeSaveState.value = MenuThemeSaveState.Error("Enter your business slug before saving.")
            return
        }
        _menuThemeSaveState.value = MenuThemeSaveState.Saving(themeId)
        viewModelScope.launch {
            val result = repository.updateMenuTheme(cleanSlug, themeId)
            result.onSuccess { confirmedId ->
                val themeName = StorefrontThemeCatalog.findById(confirmedId).name
                _menuThemeLoadState.value = MenuThemeLoadState.Loaded(confirmedId)
                _menuThemeSaveState.value = MenuThemeSaveState.Success(
                    appliedThemeId = confirmedId,
                    message = "Menu theme updated to $themeName. Customers will see it right away."
                )
            }.onFailure { err ->
                val apiErr = err as? MenuThemeApiException
                _menuThemeSaveState.value = MenuThemeSaveState.Error(
                    message = err.message ?: "Could not save menu theme.",
                    requiresTokenReentry = apiErr?.httpCode == 401,
                    isOffline = apiErr?.isOffline == true,
                    failedThemeId = themeId
                )
            }
        }
    }



    fun clearMenuThemeSaveFeedback() {
        if (_menuThemeSaveState.value !is MenuThemeSaveState.Saving) {
            _menuThemeSaveState.value = MenuThemeSaveState.Idle
        }
    }

    private val _restaurantPlanState = MutableStateFlow<RestaurantPlanState>(RestaurantPlanState.Idle)
    val restaurantPlanState: StateFlow<RestaurantPlanState> = _restaurantPlanState.asStateFlow()

    private val _planCheckoutState = MutableStateFlow<PlanCheckoutState>(PlanCheckoutState.Idle)
    val planCheckoutState: StateFlow<PlanCheckoutState> = _planCheckoutState.asStateFlow()

    private val _ultraPlanControlsSaveState =
        MutableStateFlow<UltraPlanControlsSaveState>(UltraPlanControlsSaveState.Idle)
    val ultraPlanControlsSaveState: StateFlow<UltraPlanControlsSaveState> =
        _ultraPlanControlsSaveState.asStateFlow()

    fun currentPlanScopeKey(): RestaurantPlanScopeKey {
        val currentSettings = settings.value
        val currentSession = session.value
        val restaurantKey = currentSettings.businessSlug.trim().ifEmpty { currentSettings.restaurantId.trim() }
        return RestaurantPlanScopeKey(
            serverBaseUrl = currentSettings.serverBaseUrl.trim(),
            restaurantKey = restaurantKey,
            ownerEmail = currentSession.ownerEmail.trim(),
            authTokenHash = currentSession.authToken.hashCode()
        )
    }

    private fun createPlanApiOrNull(baseUrl: String): OwnerPlanApi? =
        runCatching { planApiFactory(baseUrl) }.getOrNull()

    private fun parsePlanErrorMessage(rawError: String?, fallback: String): String {
        if (rawError.isNullOrBlank()) return fallback
        return runCatching {
            org.json.JSONObject(rawError).optString("error").takeIf { it.isNotBlank() }
                ?: org.json.JSONObject(rawError).optString("message").takeIf { it.isNotBlank() }
        }.getOrNull() ?: fallback
    }

    fun clearPlanCheckoutFeedback() {
        if (_planCheckoutState.value !is PlanCheckoutState.CreatingCheckout &&
            _planCheckoutState.value !is PlanCheckoutState.VerifyingPayment
        ) {
            _planCheckoutState.value = PlanCheckoutState.Idle
        }
    }

    fun clearUltraPlanControlsFeedback() {
        if (_ultraPlanControlsSaveState.value !is UltraPlanControlsSaveState.Saving) {
            _ultraPlanControlsSaveState.value = UltraPlanControlsSaveState.Idle
        }
    }

    fun ensureRestaurantPlanLoaded(forceRefresh: Boolean = false) {
        val scopeKey = currentPlanScopeKey()
        val currentSession = session.value
        if (!repository.hasActiveOwnerSession() || currentSession.restaurantId != scopeKey.restaurantKey) return
        val existing = _restaurantPlanState.value
        if (!forceRefresh && existing is RestaurantPlanState.Verified && existing.scopeKey == scopeKey) return
        if (existing is RestaurantPlanState.Loading && existing.scopeKey == scopeKey) return

        val api = createPlanApiOrNull(scopeKey.serverBaseUrl)
        if (api == null) {
            _restaurantPlanState.value = RestaurantPlanState.Error(scopeKey, "Billing endpoint is not configured.")
            return
        }
        val bearer = "Bearer ${currentSession.authToken}"
        _restaurantPlanState.value = RestaurantPlanState.Loading(scopeKey)
        viewModelScope.launch {
            try {
                val response = api.getPlan(bearer, scopeKey.restaurantKey, scopeKey.restaurantKey)
                if (currentPlanScopeKey() != scopeKey) return@launch
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    _restaurantPlanState.value = RestaurantPlanState.Verified(
                        scopeKey = scopeKey,
                        plan = RestaurantPlanInfo.fromDto(scopeKey.restaurantKey, body)
                    )
                } else {
                    val msg = parsePlanErrorMessage(
                        response.errorBody()?.string(),
                        "Could not load restaurant plan (${response.code()})."
                    )
                    _restaurantPlanState.value = RestaurantPlanState.Error(scopeKey, msg)
                }
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (err: Throwable) {
                if (currentPlanScopeKey() != scopeKey) return@launch
                _restaurantPlanState.value = RestaurantPlanState.Error(
                    scopeKey,
                    err.message?.takeIf { it.isNotBlank() } ?: "Could not reach billing service."
                )
            }
        }
    }

    fun retryRestaurantPlanLoad() = ensureRestaurantPlanLoaded(forceRefresh = true)

    fun startPlanCheckout(planId: String, renew: Boolean = false) {
        val scopeKey = currentPlanScopeKey()
        val currentSession = session.value
        if (!repository.hasActiveOwnerSession() || currentSession.restaurantId != scopeKey.restaurantKey) {
            _planCheckoutState.value = PlanCheckoutState.Error("Sign in with your verified owner Google account to manage plans.")
            return
        }
        val api = createPlanApiOrNull(scopeKey.serverBaseUrl)
        if (api == null) {
            _planCheckoutState.value = PlanCheckoutState.Error("Billing endpoint is not configured.")
            return
        }
        val bearer = "Bearer ${currentSession.authToken}"
        _planCheckoutState.value = PlanCheckoutState.CreatingCheckout(planId)
        viewModelScope.launch {
            try {
                val response = api.createPlanCheckout(
                    token = bearer,
                    tenantId = scopeKey.restaurantKey,
                    request = PlanCheckoutRequestDto(
                        slug = scopeKey.restaurantKey,
                        planId = planId,
                        renew = renew
                    )
                )
                if (currentPlanScopeKey() != scopeKey) return@launch
                val body = response.body()
                val orderId = body?.orderId ?: body?.cfOrderId
                val checkoutUrl = body?.checkoutUrl ?: body?.paymentLink
                if (response.isSuccessful && !orderId.isNullOrBlank()) {
                    val planTitle = when (planId) {
                        PlanIds.PREMIUM -> "Premium"
                        PlanIds.CUSTOM_THEME -> "Custom restaurant theme"
                        PlanIds.ULTRA_PREMIUM -> "Ultra Premium"
                        else -> "Restaurant plan"
                    }
                    _planCheckoutState.value = PlanCheckoutState.ReadyForPayment(
                        PlanCheckoutSession(
                            orderId = orderId,
                            planId = body?.planId ?: planId,
                            planTitle = planTitle,
                            amountInr = body?.amountInr ?: when (planId) {
                                PlanIds.PREMIUM -> 399
                                PlanIds.CUSTOM_THEME -> 799
                                PlanIds.ULTRA_PREMIUM -> 1499
                                else -> 0
                            },
                            checkoutUrl = checkoutUrl.orEmpty()
                        )
                    )
                } else {
                    val msg = parsePlanErrorMessage(
                        response.errorBody()?.string() ?: body?.error,
                        "Could not start checkout (${response.code()})."
                    )
                    _planCheckoutState.value = PlanCheckoutState.Error(msg)
                }
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (err: Throwable) {
                if (currentPlanScopeKey() != scopeKey) return@launch
                _planCheckoutState.value = PlanCheckoutState.Error(
                    err.message?.takeIf { it.isNotBlank() } ?: "Could not reach billing service."
                )
            }
        }
    }

    fun verifyPlanPayment(orderId: String, planId: String) {
        val trimmedOrderId = orderId.trim()
        val scopeKey = currentPlanScopeKey()
        val currentSession = session.value
        val previousSession = (_planCheckoutState.value as? PlanCheckoutState.ReadyForPayment)?.session
            ?: (_planCheckoutState.value as? PlanCheckoutState.Error)?.session
        if (trimmedOrderId.isBlank()) {
            _planCheckoutState.value = PlanCheckoutState.Error("Enter the Cashfree order ID to verify.", previousSession)
            return
        }
        if (!repository.hasActiveOwnerSession() || currentSession.restaurantId != scopeKey.restaurantKey) {
            _planCheckoutState.value = PlanCheckoutState.Error("Sign in with your verified owner Google account first.", previousSession)
            return
        }
        val api = createPlanApiOrNull(scopeKey.serverBaseUrl)
        if (api == null) {
            _planCheckoutState.value = PlanCheckoutState.Error("Billing endpoint is not configured.", previousSession)
            return
        }
        val bearer = "Bearer ${currentSession.authToken}"
        _planCheckoutState.value = PlanCheckoutState.VerifyingPayment(trimmedOrderId, planId)
        viewModelScope.launch {
            try {
                val response = api.verifyPlanPayment(
                    token = bearer,
                    tenantId = scopeKey.restaurantKey,
                    request = VerifyPlanPaymentRequestDto(
                        slug = scopeKey.restaurantKey,
                        planId = planId,
                        orderId = trimmedOrderId
                    )
                )
                if (currentPlanScopeKey() != scopeKey) return@launch
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    val info = RestaurantPlanInfo.fromDto(scopeKey.restaurantKey, body)
                    _restaurantPlanState.value = RestaurantPlanState.Verified(scopeKey, info)
                    _planCheckoutState.value = PlanCheckoutState.VerifiedSuccess(
                        body.message?.takeIf { it.isNotBlank() } ?: "Payment verified. ${info.planLabel} is active."
                    )
                } else {
                    val msg = parsePlanErrorMessage(
                        response.errorBody()?.string(),
                        "Payment could not be verified (${response.code()})."
                    )
                    _planCheckoutState.value = PlanCheckoutState.Error(msg, previousSession)
                }
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (err: Throwable) {
                if (currentPlanScopeKey() != scopeKey) return@launch
                _planCheckoutState.value = PlanCheckoutState.Error(
                    err.message?.takeIf { it.isNotBlank() } ?: "Could not verify payment.",
                    previousSession
                )
            }
        }
    }

    fun saveUltraPremiumControls(
        offerStripEnabled: Boolean,
        offerStripText: String,
        whatsappOffersEnabled: Boolean
    ) {
        val scopeKey = currentPlanScopeKey()
        val currentSession = session.value
        if (!repository.hasActiveOwnerSession() || currentSession.restaurantId != scopeKey.restaurantKey) {
            _ultraPlanControlsSaveState.value = UltraPlanControlsSaveState.Error("Sign in as the restaurant owner first.")
            return
        }
        val api = createPlanApiOrNull(scopeKey.serverBaseUrl)
        if (api == null) {
            _ultraPlanControlsSaveState.value = UltraPlanControlsSaveState.Error("Billing endpoint is not configured.")
            return
        }
        val bearer = "Bearer ${currentSession.authToken}"
        _ultraPlanControlsSaveState.value = UltraPlanControlsSaveState.Saving
        viewModelScope.launch {
            try {
                val response = api.updateUltraPlanControls(
                    token = bearer,
                    tenantId = scopeKey.restaurantKey,
                    slug = scopeKey.restaurantKey,
                    request = UpdateUltraPlanControlsRequestDto(
                        offerStripEnabled = offerStripEnabled,
                        offerStripText = offerStripText.trim(),
                        whatsappOffersEnabled = whatsappOffersEnabled
                    )
                )
                if (currentPlanScopeKey() != scopeKey) return@launch
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    val info = RestaurantPlanInfo.fromDto(scopeKey.restaurantKey, body)
                    _restaurantPlanState.value = RestaurantPlanState.Verified(scopeKey, info)
                    _ultraPlanControlsSaveState.value = UltraPlanControlsSaveState.Success("Ultra Premium controls saved.")
                } else {
                    val msg = parsePlanErrorMessage(
                        response.errorBody()?.string(),
                        "Could not save Ultra controls (${response.code()})."
                    )
                    _ultraPlanControlsSaveState.value = UltraPlanControlsSaveState.Error(msg)
                }
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (err: Throwable) {
                if (currentPlanScopeKey() != scopeKey) return@launch
                _ultraPlanControlsSaveState.value = UltraPlanControlsSaveState.Error(
                    err.message?.takeIf { it.isNotBlank() } ?: "Could not reach server."
                )
            }
        }
    }

    companion object {
        internal fun buildMenuCatalogUiState(
            items: List<MenuItem>,
            currencySymbol: String,
            selectedCategory: String,
            searchQuery: String,
            inStockOnly: Boolean
        ): MenuCatalogUiState {
            val countsByCat = HashMap<String, Int>(8)
            val distinctCategories = HashSet<String>(8)
            var outOfStock = 0
            var priceSum = 0.0

            val trimmedQuery = searchQuery.trim()
            val hasQuery = trimmedQuery.isNotEmpty()
            val filterByCategory = selectedCategory != "All"
            val rows = ArrayList<MenuCatalogRowUi>(items.size)

            for (item in items) {
                val catTrimmed = item.category.trim()
                val catKey = catTrimmed.lowercase()
                countsByCat[catKey] = (countsByCat[catKey] ?: 0) + 1
                if (catTrimmed.isNotEmpty()) {
                    distinctCategories.add(catTrimmed)
                }
                if (!item.isAvailable) {
                    outOfStock++
                }
                priceSum += item.price

                val matchesCategory = !filterByCategory || item.category.equals(selectedCategory, ignoreCase = true)
                val matchesStock = !inStockOnly || item.isAvailable
                val matchesSearch = !hasQuery ||
                    item.name.contains(trimmedQuery, ignoreCase = true) ||
                    item.description.contains(trimmedQuery, ignoreCase = true)
                if (matchesCategory && matchesStock && matchesSearch) {
                    rows.add(
                        MenuCatalogRowUi(
                            item = item,
                            formattedPrice = "$currencySymbol%.0f".format(item.price)
                        )
                    )
                }
            }

            val inStock = (items.size - outOfStock).coerceAtLeast(0)
            val avgPrice = if (items.isEmpty()) 0.0 else priceSum / items.size
            val categoryCounts = LinkedHashMap<String, Int>(CATALOG_CATEGORIES.size)
            for (cat in CATALOG_CATEGORIES) {
                categoryCounts[cat] = if (cat == "All") items.size else (countsByCat[cat.lowercase()] ?: 0)
            }

            return MenuCatalogUiState(
                rows = rows,
                stats = MenuCatalogStatsUi(
                    totalCount = items.size,
                    inStockCount = inStock,
                    outOfStockCount = outOfStock,
                    averagePriceFormatted = "$currencySymbol%.0f".format(avgPrice),
                    activeCategoryCount = distinctCategories.size,
                    categoryCounts = categoryCounts
                )
            )
        }

        internal fun buildOrdersUiState(
            orders: List<Order>,
            currencySymbol: String,
            selectedFilter: OrderStatus?,
            searchQuery: String
        ): OrdersUiState {
            val statusCounts = HashMap<OrderStatus, Int>(OrderStatus.entries.size)
            val trimmedQuery = searchQuery.trim()
            val hasQuery = trimmedQuery.isNotEmpty()
            val tickets = ArrayList<OrderTicketUi>(orders.size)
            val nowMs = System.currentTimeMillis()

            for (order in orders) {
                statusCounts[order.status] = (statusCounts[order.status] ?: 0) + 1

                val matchesFilter = selectedFilter == null || order.status == selectedFilter
                val matchesSearch = !hasQuery ||
                    order.tableNumber.contains(trimmedQuery, ignoreCase = true) ||
                    order.id.contains(trimmedQuery, ignoreCase = true) ||
                    order.customerName.contains(trimmedQuery, ignoreCase = true) ||
                    order.items.any { it.name.contains(trimmedQuery, ignoreCase = true) }

                if (matchesFilter && matchesSearch) {
                    val minutes = ((nowMs - order.createdAt) / 60000).coerceAtLeast(1)
                    val timeAgo = if (minutes < 60) "$minutes min ago" else "${minutes / 60} hr ago"
                    tickets.add(
                        OrderTicketUi(
                            order = order,
                            formattedTotal = "$currencySymbol%.2f".format(order.totalAmount),
                            formattedItemPrices = order.items.map { item ->
                                "$currencySymbol%.2f".format(item.price * item.quantity)
                            },
                            relativeTimeLabel = timeAgo
                        )
                    )
                }
            }

            return OrdersUiState(
                tickets = tickets,
                totalOrdersCount = orders.size,
                statusCounts = statusCounts
            )
        }

        internal fun buildRevenueTrend(
            orders: List<Order>,
            timeRange: RevenueTimeRange,
            nowMillis: Long = System.currentTimeMillis()
        ): WeeklyRevenueTrendUi {
            return when (timeRange) {
                RevenueTimeRange.SEVEN_DAYS -> buildWeeklyRevenueTrend(orders, nowMillis)
                RevenueTimeRange.TODAY -> buildTodayRevenueTrend(orders, nowMillis)
                RevenueTimeRange.THIRTY_DAYS -> buildThirtyDayRevenueTrend(orders, nowMillis)
            }
        }

        internal fun buildTodayRevenueTrend(
            orders: List<Order>,
            nowMillis: Long = System.currentTimeMillis()
        ): WeeklyRevenueTrendUi {
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val todayStart = cal.timeInMillis
            val bucketCount = 6
            val spanMs = (nowMillis - todayStart).coerceAtLeast(bucketCount * 1_800_000L)
            val slotMs = (spanMs / bucketCount).coerceAtLeast(1L)

            val settledByBucket = DoubleArray(bucketCount)
            val pendingByBucket = DoubleArray(bucketCount)
            val countByBucket = IntArray(bucketCount)

            for (order in orders) {
                if (order.status == OrderStatus.CANCELLED) continue
                if (order.createdAt < todayStart) continue
                val offset = (order.createdAt - todayStart).coerceAtLeast(0L)
                val bucket = (offset / slotMs).toInt().coerceIn(0, bucketCount - 1)
                countByBucket[bucket]++
                if (order.paymentState.isAuthoritativeConfirmed) {
                    settledByBucket[bucket] += order.totalAmount
                } else {
                    pendingByBucket[bucket] += order.totalAmount
                }
            }

            val timeFmt = java.text.SimpleDateFormat("h:mm a", java.util.Locale.US)
            val shortFmt = java.text.SimpleDateFormat("ha", java.util.Locale.US)
            val points = ArrayList<DailyRevenuePoint>(bucketCount)
            var totalSettled = 0.0
            var totalPending = 0.0
            var peak = 0.0
            var totalCount = 0

            for (i in 0 until bucketCount) {
                val start = todayStart + i * slotMs
                val end = if (i == bucketCount - 1) todayStart + spanMs else start + slotMs
                val isLast = i == bucketCount - 1
                val settled = settledByBucket[i]
                val pending = pendingByBucket[i]
                val count = countByBucket[i]
                totalSettled += settled
                totalPending += pending
                totalCount += count
                if (settled > peak) peak = settled

                val shortLabel = if (isLast) {
                    "Now"
                } else {
                    shortFmt.format(java.util.Date(end)).lowercase(java.util.Locale.US)
                }
                val fullLabel = if (isLast) {
                    "Today · ${timeFmt.format(java.util.Date(start))} – Now"
                } else {
                    "Today · ${timeFmt.format(java.util.Date(start))} – ${timeFmt.format(java.util.Date(end))}"
                }

                points.add(
                    DailyRevenuePoint(
                        dayStartMillis = start,
                        shortDayLabel = shortLabel,
                        fullDateLabel = fullLabel,
                        settledRevenue = settled,
                        pendingRevenue = pending,
                        orderCount = count,
                        isToday = isLast
                    )
                )
            }

            return WeeklyRevenueTrendUi(
                days = points,
                totalSettledRevenue = totalSettled,
                totalPendingRevenue = totalPending,
                dailyAverageRevenue = totalSettled / bucketCount.toDouble(),
                peakDayRevenue = peak,
                totalOrdersCount = totalCount,
                timeRange = RevenueTimeRange.TODAY
            )
        }

        internal fun buildThirtyDayRevenueTrend(
            orders: List<Order>,
            nowMillis: Long = System.currentTimeMillis()
        ): WeeklyRevenueTrendUi {
            val dayMs = 86_400_000L
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val todayStart = cal.timeInMillis
            val bucketCount = 6
            val daysPerBucket = 5
            val firstDayStart = todayStart - (bucketCount * daysPerBucket - 1) * dayMs
            val bucketSpanMs = daysPerBucket * dayMs

            val settledByBucket = DoubleArray(bucketCount)
            val pendingByBucket = DoubleArray(bucketCount)
            val countByBucket = IntArray(bucketCount)

            for (order in orders) {
                if (order.status == OrderStatus.CANCELLED) continue
                val offsetMs = order.createdAt - firstDayStart
                if (offsetMs < 0L) continue
                val bucket = (offsetMs / bucketSpanMs).toInt()
                if (bucket in 0 until bucketCount) {
                    countByBucket[bucket]++
                    if (order.paymentState.isAuthoritativeConfirmed) {
                        settledByBucket[bucket] += order.totalAmount
                    } else {
                        pendingByBucket[bucket] += order.totalAmount
                    }
                }
            }

            val shortDateFmt = java.text.SimpleDateFormat("d MMM", java.util.Locale.US)
            val points = ArrayList<DailyRevenuePoint>(bucketCount)
            var totalSettled = 0.0
            var totalPending = 0.0
            var peak = 0.0
            var totalCount = 0

            for (i in 0 until bucketCount) {
                val start = firstDayStart + i * bucketSpanMs
                val endDay = start + (daysPerBucket - 1) * dayMs
                val isLast = i == bucketCount - 1
                val settled = settledByBucket[i]
                val pending = pendingByBucket[i]
                val count = countByBucket[i]
                totalSettled += settled
                totalPending += pending
                totalCount += count
                if (settled > peak) peak = settled

                val shortLabel = if (isLast) "Recent" else shortDateFmt.format(java.util.Date(start))
                val fullLabel = "${shortDateFmt.format(java.util.Date(start))} – ${shortDateFmt.format(java.util.Date(endDay))}"

                points.add(
                    DailyRevenuePoint(
                        dayStartMillis = start,
                        shortDayLabel = shortLabel,
                        fullDateLabel = fullLabel,
                        settledRevenue = settled,
                        pendingRevenue = pending,
                        orderCount = count,
                        isToday = isLast
                    )
                )
            }

            return WeeklyRevenueTrendUi(
                days = points,
                totalSettledRevenue = totalSettled,
                totalPendingRevenue = totalPending,
                dailyAverageRevenue = totalSettled / (bucketCount * daysPerBucket).toDouble(),
                peakDayRevenue = peak,
                totalOrdersCount = totalCount,
                timeRange = RevenueTimeRange.THIRTY_DAYS
            )
        }

        internal fun buildWeeklyRevenueTrend(
            orders: List<Order>,
            nowMillis: Long = System.currentTimeMillis()
        ): WeeklyRevenueTrendUi {
            val dayMs = 86_400_000L
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val todayStart = cal.timeInMillis
            val firstDayStart = todayStart - 6 * dayMs

            val settledByBucket = DoubleArray(7)
            val pendingByBucket = DoubleArray(7)
            val countByBucket = IntArray(7)

            for (order in orders) {
                if (order.status == OrderStatus.CANCELLED) continue
                val offsetMs = order.createdAt - firstDayStart
                if (offsetMs < 0L) continue
                val bucket = (offsetMs / dayMs).toInt()
                if (bucket in 0..6) {
                    countByBucket[bucket]++
                    if (order.paymentState.isAuthoritativeConfirmed) {
                        settledByBucket[bucket] += order.totalAmount
                    } else {
                        pendingByBucket[bucket] += order.totalAmount
                    }
                }
            }

            val shortDayFmt = java.text.SimpleDateFormat("EEE", java.util.Locale.US)
            val fullDateFmt = java.text.SimpleDateFormat("EEE, d MMM", java.util.Locale.US)
            val points = ArrayList<DailyRevenuePoint>(7)
            var totalSettled = 0.0
            var totalPending = 0.0
            var peak = 0.0
            var totalCount = 0

            for (i in 0..6) {
                val bucketStart = firstDayStart + i * dayMs
                val date = java.util.Date(bucketStart)
                val isToday = i == 6
                val settled = settledByBucket[i]
                val pending = pendingByBucket[i]
                val count = countByBucket[i]
                totalSettled += settled
                totalPending += pending
                totalCount += count
                if (settled > peak) peak = settled

                points.add(
                    DailyRevenuePoint(
                        dayStartMillis = bucketStart,
                        shortDayLabel = if (isToday) "Today" else shortDayFmt.format(date),
                        fullDateLabel = if (isToday) "Today · ${fullDateFmt.format(date)}" else fullDateFmt.format(date),
                        settledRevenue = settled,
                        pendingRevenue = pending,
                        orderCount = count,
                        isToday = isToday
                    )
                )
            }

            return WeeklyRevenueTrendUi(
                days = points,
                totalSettledRevenue = totalSettled,
                totalPendingRevenue = totalPending,
                dailyAverageRevenue = totalSettled / 7.0,
                peakDayRevenue = peak,
                totalOrdersCount = totalCount,
                timeRange = RevenueTimeRange.SEVEN_DAYS
            )
        }
    }
}
