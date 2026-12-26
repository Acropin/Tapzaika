package com.acropin.owner

import com.acropin.owner.data.model.*
import com.acropin.owner.data.remote.AcropinApiService
import com.acropin.owner.data.repository.AcropinRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AcropinOwnerTest {

    private lateinit var repository: AcropinRepository

    @Before
    fun setUp() {
        clearOwnerTestPreferences()
        repository = AcropinRepository()
    }

    @Test
    fun `busy and failed refreshes keep the last orders visible`() = runTest {
        var requests = 0
        val api = Proxy.newProxyInstance(
            AcropinApiService::class.java.classLoader,
            arrayOf(AcropinApiService::class.java)
        ) { _, method, _ ->
            check(method.name == "getOrders")
            when (++requests) {
                1 -> Response.error<List<Order>>(503, "".toResponseBody())
                2 -> {
                    assertTrue(repository.isRetrying.value)
                    assertEquals(false, repository.busyRateLimited.value)
                    assertTrue(repository.orders.value.isNotEmpty())
                    Response.error<List<Order>>(500, "".toResponseBody())
                }
                else -> Response.success(repository.orders.value)
            }
        } as AcropinApiService
        repository = AcropinRepository(overrideApiService = api)
        val orders = repository.orders.value

        repository.refreshOrders()
        assertEquals(2, requests)
        assertEquals(orders, repository.orders.value)
        assertTrue(repository.isOffline.value)
        repository.refreshOrders()
        assertEquals(orders, repository.orders.value)
        assertFalse(repository.isOffline.value)
        assertFalse(repository.isRetrying.value)
    }

    @Test
    fun `owner authentication starts signed out and rejects local token login`() = runTest {
        val session = repository.session.value
        assertFalse("Owner must not be logged in without a server-issued session", session.isLoggedIn)
        assertEquals("", session.ownerEmail)
        assertEquals("", session.role)
        assertEquals("", session.restaurantId)
        assertEquals("", session.authToken)

        repository.logout()
        assertFalse("Logout must leave the Owner session signed out", repository.session.value.isLoggedIn)

        val localLogin = repository.authenticateWithGoogle(
            idToken = "not-a-google-id-token",
            displayName = "Director",
            photoUrl = ""
        )
        assertTrue("An invalid Google ID token must be rejected", localLogin.isFailure)
        assertFalse("Rejected local login must not create a session", repository.session.value.isLoggedIn)
    }

    @Test
    fun `order lifecycle enforces valid state transitions`() = runTest {
        // ORD-9201 starts at RECEIVED
        val orderId = "ORD-9201"
        val order = repository.orders.value.first { it.id == orderId }
        assertEquals(OrderStatus.RECEIVED, order.status)

        // Valid transition: RECEIVED -> IN_KITCHEN
        val kitchenResult = repository.updateOrderStatus(orderId, OrderStatus.IN_KITCHEN)
        assertTrue("Should transition to IN_KITCHEN", kitchenResult.isSuccess)
        assertEquals(OrderStatus.IN_KITCHEN, repository.orders.value.first { it.id == orderId }.status)

        // Invalid transition: IN_KITCHEN directly to COMPLETED should fail
        val invalidJump = repository.updateOrderStatus(orderId, OrderStatus.COMPLETED)
        assertTrue("Direct jump from IN_KITCHEN to COMPLETED should fail", invalidJump.isFailure)

        // Valid transition: IN_KITCHEN -> READY_TO_SERVE
        val readyResult = repository.updateOrderStatus(orderId, OrderStatus.READY_TO_SERVE)
        assertTrue("Should transition to READY_TO_SERVE", readyResult.isSuccess)
    }

    @Test
    fun `payment safety rule - cannot complete order before authoritative payment confirmation`() = runTest {
        // ORD-9182 is DELIVERED but UNPAID
        val orderId = "ORD-9182"
        val order = repository.orders.value.first { it.id == orderId }
        assertEquals(OrderStatus.DELIVERED, order.status)
        assertEquals(PaymentState.UNPAID, order.paymentState)
        assertFalse("Unpaid order must not be authoritative confirmed", order.paymentState.isAuthoritativeConfirmed)

        // Attempting to complete unpaid order must fail
        val completeAttempt = repository.updateOrderStatus(orderId, OrderStatus.COMPLETED)
        assertTrue("Must fail to complete unpaid order", completeAttempt.isFailure)

        // Recording cash payment with invalid short PIN must fail
        val invalidPinResult = repository.recordCashPayment(orderId, "12")
        assertTrue("Short PIN must be rejected", invalidPinResult.isFailure)

        // Recording cash payment with authorized 4-digit PIN succeeds
        val validCashResult = repository.recordCashPayment(orderId, "4491", "Register 1 Cash")
        assertTrue("Valid PIN cash payment should succeed", validCashResult.isSuccess)
        assertEquals(PaymentState.CASH_PAID, repository.orders.value.first { it.id == orderId }.paymentState)
        assertTrue(repository.orders.value.first { it.id == orderId }.paymentState.isAuthoritativeConfirmed)

        // Now completion succeeds
        val completeAfterPaid = repository.updateOrderStatus(orderId, OrderStatus.COMPLETED)
        assertTrue("Order should complete after payment settlement", completeAfterPaid.isSuccess)
    }

    @Test
    fun `payment state pending verification is not treated as confirmed`() {
        // ORD-9201 is PENDING_VERIFICATION (UPI direct)
        val order = repository.orders.value.first { it.id == "ORD-9201" }
        assertEquals(PaymentState.PENDING_VERIFICATION, order.paymentState)
        assertFalse("Pending verification cannot be treated as authoritative", order.paymentState.isAuthoritativeConfirmed)
        assertNotNull("Must have safety warning notice", order.paymentState.warningNotice())
    }

    @Test
    fun `sales summary strictly separates confirmed revenue from pending balances`() {
        val summary = repository.getSalesSummary()
        assertTrue("Confirmed revenue should be greater than zero", summary.confirmedRevenue > 0)
        assertTrue("Pending revenue should be greater than zero", summary.pendingRevenue > 0)
        assertTrue("Total orders should match", summary.totalOrdersCount >= 5)
        assertTrue("Active tables should be tracked", summary.activeTablesCount >= 1)
        // Confirmed revenue only includes CASH_PAID and UPI_VERIFIED
        val calculatedConfirmed = repository.orders.value
            .filter { it.paymentState.isAuthoritativeConfirmed && it.status != OrderStatus.CANCELLED }
            .sumOf { it.totalAmount }
        assertEquals(calculatedConfirmed, summary.confirmedRevenue, 0.01)
    }

    @Test
    fun `menu management - validation, availability toggle, and item creation`() = runTest {
        // 1. Validation: Empty name must fail
        val emptyItem = MenuItem(id = "", name = "", description = "desc", price = 100.0, category = "Starters")
        val failEmptyName = repository.saveMenuItem(emptyItem)
        assertTrue("Empty name should fail", failEmptyName.isFailure)

        // 2. Validation: Zero or negative price must fail
        val invalidPrice = MenuItem(id = "", name = "Tea", description = "desc", price = 0.0, category = "Beverages")
        val failPrice = repository.saveMenuItem(invalidPrice)
        assertTrue("Zero price should fail", failPrice.isFailure)

        // 3. Valid creation
        val validDish = MenuItem(
            id = "m_test_99",
            name = "Saffron Shahi Tukda",
            description = "Crispy brioche soaked in saffron rabri",
            price = 280.0,
            category = "Desserts",
            isAvailable = true,
            isVeg = true
        )
        assertTrue(repository.isPreviewMode())
        assertFalse(repository.hasActiveOwnerSession())
        repository.saveMenuItem(validDish).getOrThrow()
        assertFalse(repository.toggleMenuItemAvailability(validDish.id, false).getOrThrow().isAvailable)
        repository.deleteMenuItem(validDish.id).getOrThrow()
        repository.logout()
        assertFalse(repository.isPreviewMode())
        // A syntactically valid dish still cannot be written without an authenticated tenant session.
        val saveSuccess = repository.saveMenuItem(validDish)
        assertTrue("Unauthenticated menu writes must be rejected", saveSuccess.isFailure)
        assertFalse("Rejected dishes must not enter the local catalogue", repository.menuItems.value.any { it.id == "m_test_99" })

        // Availability and deletion are also unavailable until the server confirms Owner access.
        val toggleResult = repository.toggleMenuItemAvailability("m_test_99", false)
        assertTrue("Unauthenticated availability changes must be rejected", toggleResult.isFailure)
        val deleteResult = repository.deleteMenuItem("m_test_99")
        assertTrue("Unauthenticated dish deletion must be rejected", deleteResult.isFailure)
    }

    @Test
    fun `table QR ordering link programming generates opaque token payload and rotates cleanly`() = runTest {
        val newTable = repository.saveTable("Table 25", "Outdoor Patio", 6)
        assertEquals("Table 25", newTable.tableNumber)
        assertEquals("Outdoor Patio", newTable.zone)
        assertEquals(6, newTable.capacity)
        assertTrue("QR payload should target multi-tenant venue", newTable.qrPayload.contains("/browse/rest_acropin_01#t="))
        assertTrue("QR payload should embed opaque tbl_ token", newTable.qrPayload.contains("t=tbl_"))
        assertTrue("Table record should store opaque token", newTable.tableToken.startsWith("tbl_"))

        val rotated = repository.rotateTableQrToken("Table 25").getOrThrow()
        assertNotEquals("Rotation must issue a fresh token", newTable.tableToken, rotated.tableToken)
        assertNotEquals("Rotation must change the QR URL", newTable.qrPayload, rotated.qrPayload)
        assertTrue("Rotated URL must preserve /browse/ and #t=tbl_ contract", rotated.qrPayload.contains("t=tbl_"))
    }

    @Test
    fun `settings enforce manual cash settlement rule and validate login credentials`() = runTest {
        repository.updateSettings(
            repository.settings.value.copy(
                name = "Spice Courtyard",
                currencySymbol = "$",
                taxPercentage = 8.5,
                serviceChargePercentage = 3.0,
                allowStaffManualCash = false
            )
        )
        assertEquals("Spice Courtyard", repository.settings.value.name)
        assertEquals("$", repository.settings.value.currencySymbol)
        assertEquals(8.5, repository.settings.value.taxPercentage, 0.01)

        // Manual cash payment must be rejected when disabled in settings
        val blockedCash = repository.recordCashPayment("ORD-9182", "4491")
        assertTrue("Cash settlement should be rejected when disabled in settings", blockedCash.isFailure)

        // Re-enabling allows cash payment
        repository.updateSettings(repository.settings.value.copy(allowStaffManualCash = true))
        val allowedCash = repository.recordCashPayment("ORD-9182", "4491")
        assertTrue("Cash settlement should succeed once re-enabled", allowedCash.isSuccess)

        // Authentication rejects missing or oversized Google ID tokens before network access.
        assertTrue(repository.authenticateWithGoogle("", "Owner", "").isFailure)
        assertTrue(repository.authenticateWithGoogle("x".repeat(8193), "Owner", "").isFailure)
        assertFalse(repository.session.value.isLoggedIn)
    }

    @Test
    fun `storefront theme catalog resolves all 8 allowed themes and builds HTTPS PWA URL`() {
        assertEquals(8, StorefrontThemeCatalog.themes.size)
        assertEquals(
            setOf(
                "healthy-food",
                "restaurant",
                "cafe",
                "bakery",
                "juice-bar",
                "qsr",
                "pizzeria",
                "custom-background"
            ),
            StorefrontThemeCatalog.allowedThemeIds
        )
        assertEquals(7, StorefrontThemeCatalog.themes.count { !it.isPremium })
        assertEquals(1, StorefrontThemeCatalog.themes.count { it.isPremium })
        val juiceBar = StorefrontThemeCatalog.findById("juice-bar")
        assertEquals("Juice Bar", juiceBar.name)
        assertEquals("Press & Pulp", juiceBar.sampleBrandName)
        assertFalse(juiceBar.isPremium)
        val bakery = StorefrontThemeCatalog.findById("bakery")
        assertFalse(bakery.isPremium)
        val customBg = StorefrontThemeCatalog.findById("custom-background")
        assertEquals("Custom Background", customBg.name)
        assertEquals("theme_preview_custom_background", customBg.previewDrawableName)
        assertTrue(customBg.isPremium)
        assertEquals(799, customBg.premiumPriceInr)
        assertFalse(StorefrontThemeCatalog.findById("restaurant").isPremium)
        assertTrue(StorefrontThemeCatalog.isAllowedThemeId("pizzeria"))
        assertTrue(StorefrontThemeCatalog.isAllowedThemeId("custom-background"))
        assertFalse(StorefrontThemeCatalog.isAllowedThemeId("unknown-theme"))

        assertEquals(
            "https://acropin.com/spice-courtyard",
            StorefrontThemeCatalog.buildCustomerMenuPwaUrl("https://api.acropin.com", "spice-courtyard")
        )
    }

    @Test
    fun `menu theme GET and PUT enforce contract, bearer auth, and zero optimistic updates`() = runTest {
        var getSlugCalled: String? = null
        var putAuthHeader: String? = null
        var putBodyThemeId: String? = null
        var putBrandingRequest: com.acropin.owner.data.remote.BrandingUpdateRequest? = null
        var nextPutCode = 200
        var throwNetworkOnPut = false

        val fakeApi = object : com.acropin.owner.data.remote.AcropinApiService by fastFallbackApiService() {
            override suspend fun getCustomerOriginOrders(token: String, slug: String): retrofit2.Response<com.acropin.owner.data.remote.OriginOrderPage> =
                retrofit2.Response.success(com.acropin.owner.data.remote.OriginOrderPage(emptyList()))
            override suspend fun updateCustomerOriginOrder(token: String, id: String, request: Map<String, String>): retrofit2.Response<com.acropin.owner.data.remote.OriginOrderResponse> =
                throw UnsupportedOperationException("Origin status not configured for this fixture")
            override suspend fun updateCustomerMenuAvailability(token: String, businessSlug: String, itemId: String, request: Map<String, Boolean>): retrofit2.Response<okhttp3.ResponseBody> =
                retrofit2.Response.success(null)
            override suspend fun getOrders(token: String, tenantId: String) =
                retrofit2.Response.success(emptyList<Order>())
            override suspend fun updateOrderStatus(token: String, tenantId: String, orderId: String, request: com.acropin.owner.data.remote.StatusUpdateRequest) =
                retrofit2.Response.error<Order>(501, "".toResponseBody(null))
            override suspend fun recordCashPayment(token: String, tenantId: String, orderId: String, request: com.acropin.owner.data.remote.CashPaymentRequest) =
                retrofit2.Response.error<Order>(501, "".toResponseBody(null))
            override suspend fun getMenu(token: String, tenantId: String) =
                retrofit2.Response.success(emptyList<MenuItem>())
            override suspend fun saveMenuItem(token: String, tenantId: String, item: MenuItem) =
                retrofit2.Response.success(item)
            override suspend fun toggleItemAvailability(token: String, tenantId: String, itemId: String, request: com.acropin.owner.data.remote.AvailabilityRequest) =
                retrofit2.Response.error<MenuItem>(501, "".toResponseBody(null))
            override suspend fun deleteMenuItem(token: String, tenantId: String, itemId: String) =
                retrofit2.Response.success(Unit)
            override suspend fun getTables(token: String, tenantId: String) =
                retrofit2.Response.success(emptyList<DiningTable>())
            override suspend fun saveTable(token: String, tenantId: String, table: DiningTable) =
                retrofit2.Response.success(table)
            override suspend fun getSettings(token: String, tenantId: String) =
                retrofit2.Response.success(RestaurantSettings())
            override suspend fun updateSettings(token: String, tenantId: String, settings: RestaurantSettings) =
                retrofit2.Response.success(settings)

            override suspend fun getBusinessProfile(slug: String): retrofit2.Response<com.acropin.owner.data.remote.BusinessDetailEnvelope> {
                getSlugCalled = slug
                return retrofit2.Response.success(
                    com.acropin.owner.data.remote.BusinessDetailEnvelope(
                        business = com.acropin.owner.data.remote.BusinessThemeDto(
                            themeId = "cafe",
                            slug = slug,
                            name = "Demo Cafe"
                        )
                    )
                )
            }

            override suspend fun updateBusinessBranding(
                token: String,
                slug: String,
                request: com.acropin.owner.data.remote.BrandingUpdateRequest
            ): retrofit2.Response<com.acropin.owner.data.remote.BrandingUpdateResponse> {
                putAuthHeader = token
                putBodyThemeId = request.themeId
                putBrandingRequest = request
                if (throwNetworkOnPut) throw java.io.IOException("Simulated offline")
                return if (nextPutCode in 200..299) {
                    retrofit2.Response.success(
                        com.acropin.owner.data.remote.BrandingUpdateResponse(
                            business = com.acropin.owner.data.remote.BusinessThemeDto(
                                themeId = request.themeId,
                                slug = slug
                            )
                        )
                    )
                } else {
                    retrofit2.Response.error(
                        nextPutCode,
                        "{}".toResponseBody(null)
                    )
                }
            }

            override suspend fun patchCustomerOrderStatus(
                token: String,
                orderId: String,
                request: com.acropin.owner.data.remote.StatusUpdateRequest
            ) = retrofit2.Response.error<Order>(501, "".toResponseBody(null))

            override suspend fun rotateTableToken(
                token: String,
                tenantId: String,
                tableNumber: String
            ) = retrofit2.Response.error<com.acropin.owner.data.remote.RotateTableTokenResponse>(501, "".toResponseBody(null))

            override suspend fun syncCashfreeKyc(
                token: String,
                tenantId: String,
                request: com.acropin.owner.data.remote.CashfreeKycRequest
            ) = retrofit2.Response.error<com.acropin.owner.data.remote.CashfreeKycResponse>(501, "".toResponseBody(null))

            override suspend fun verifyCashfreeIntegration(
                token: String,
                tenantId: String
            ) = retrofit2.Response.error<com.acropin.owner.data.remote.CashfreeVerifyResponse>(501, "".toResponseBody(null))

            override suspend fun getBusinessDiscounts(
                token: String,
                tenantId: String,
                slug: String
            ) = retrofit2.Response.error<com.acropin.owner.data.remote.BusinessDiscountsResponseDto>(501, "".toResponseBody(null))

            override suspend fun updateBusinessDiscounts(
                token: String,
                tenantId: String,
                slug: String,
                request: com.acropin.owner.data.remote.UpdateBusinessDiscountsRequestDto
            ) = retrofit2.Response.error<com.acropin.owner.data.remote.BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
        }

        val repoWithApi = AcropinRepository(overrideApiService = fakeApi)
        authenticateRepositoryForTest(
            repoWithApi,
            restaurantId = "demo-cafe",
            businessSlug = "demo-cafe"
        )

        // 1. GET loads current themeId and stores businessSlug
        val loaded = repoWithApi.fetchMenuTheme("demo-cafe")
        assertTrue(loaded.isSuccess)
        assertEquals("demo-cafe", getSlugCalled)
        assertEquals("cafe", repoWithApi.settings.value.themeId)
        assertEquals("demo-cafe", repoWithApi.settings.value.businessSlug)

        // 2. 401 does NOT mutate current themeId
        nextPutCode = 401
        val err401 = repoWithApi.updateMenuTheme("demo-cafe", "pizzeria")
        assertTrue(err401.isFailure)
        assertEquals(401, (err401.exceptionOrNull() as? com.acropin.owner.data.repository.MenuThemeApiException)?.httpCode)
        assertEquals("cafe", repoWithApi.settings.value.themeId)

        // 3. 403 does NOT mutate current themeId
        nextPutCode = 403
        val err403 = repoWithApi.updateMenuTheme("demo-cafe", "pizzeria")
        assertTrue(err403.isFailure)
        assertEquals(403, (err403.exceptionOrNull() as? com.acropin.owner.data.repository.MenuThemeApiException)?.httpCode)
        assertEquals("cafe", repoWithApi.settings.value.themeId)

        // 4. 400 does NOT mutate current themeId
        nextPutCode = 400
        val err400 = repoWithApi.updateMenuTheme("demo-cafe", "pizzeria")
        assertTrue(err400.isFailure)
        assertEquals(400, (err400.exceptionOrNull() as? com.acropin.owner.data.repository.MenuThemeApiException)?.httpCode)
        assertEquals("cafe", repoWithApi.settings.value.themeId)

        // 5. Network error does NOT mutate current themeId
        throwNetworkOnPut = true
        val errNet = repoWithApi.updateMenuTheme("demo-cafe", "pizzeria")
        assertTrue(errNet.isFailure)
        assertTrue((errNet.exceptionOrNull() as? com.acropin.owner.data.repository.MenuThemeApiException)?.isOffline == true)
        assertEquals("cafe", repoWithApi.settings.value.themeId)

        // 6. 200 updates current themeId with Bearer token
        throwNetworkOnPut = false
        nextPutCode = 200
        val ok200 = repoWithApi.updateMenuTheme("demo-cafe", "pizzeria")
        assertTrue(ok200.isSuccess)
        assertEquals("Bearer ${"a".repeat(64)}", putAuthHeader)
        assertEquals("pizzeria", putBodyThemeId)
        assertEquals("Demo Cafe", putBrandingRequest?.businessName)
        assertTrue(putBrandingRequest?.showTagline == true)
        assertEquals("pizzeria", repoWithApi.settings.value.themeId)
    }

    @Test
    fun `offloaded menu catalog state filters rows, computes stats, and formats currency`() {
        val items = repository.menuItems.value
        val fullState = com.acropin.owner.ui.AcropinOwnerViewModel.buildMenuCatalogUiState(
            items = items,
            currencySymbol = "₹",
            selectedCategory = "All",
            searchQuery = "",
            inStockOnly = false
        )
        assertEquals(items.size, fullState.rows.size)
        assertEquals(items.size, fullState.stats.totalCount)
        assertEquals(items.count { it.isAvailable }, fullState.stats.inStockCount)
        assertEquals(items.count { !it.isAvailable }, fullState.stats.outOfStockCount)
        assertTrue(fullState.rows.first().formattedPrice.startsWith("₹"))
        assertTrue(fullState.stats.averagePriceFormatted.startsWith("₹"))
        assertEquals(items.size, fullState.stats.categoryCounts["All"])

        val filtered = com.acropin.owner.ui.AcropinOwnerViewModel.buildMenuCatalogUiState(
            items = items,
            currencySymbol = "$",
            selectedCategory = "Mains",
            searchQuery = "",
            inStockOnly = true
        )
        assertTrue(filtered.rows.all { it.item.category.equals("Mains", ignoreCase = true) && it.item.isAvailable })
        assertTrue(filtered.rows.all { it.formattedPrice.startsWith("$") })
        assertEquals(items.size, filtered.stats.totalCount)
    }

    @Test
    fun `offloaded orders ui state filters tickets, counts statuses, and preformats totals`() {
        val allOrders = repository.orders.value
        val fullOrdersState = com.acropin.owner.ui.AcropinOwnerViewModel.buildOrdersUiState(
            orders = allOrders,
            currencySymbol = "₹",
            selectedFilter = null,
            searchQuery = ""
        )
        assertEquals(allOrders.size, fullOrdersState.tickets.size)
        assertEquals(allOrders.size, fullOrdersState.totalOrdersCount)
        assertEquals("12 min ago", fullOrdersState.tickets.first { it.order.id == "ORD-9201" }.relativeTimeLabel)
        assertTrue(fullOrdersState.tickets.all { ticket ->
            ticket.formattedTotal.startsWith("₹") &&
                ticket.formattedItemPrices.size == ticket.order.items.size
        })

        val filteredOrders = com.acropin.owner.ui.AcropinOwnerViewModel.buildOrdersUiState(
            orders = allOrders,
            currencySymbol = "₹",
            selectedFilter = OrderStatus.RECEIVED,
            searchQuery = "ORD-9201"
        )
        assertEquals(1, filteredOrders.tickets.size)
        assertEquals("ORD-9201", filteredOrders.tickets.first().order.id)
        assertEquals(allOrders.count { it.status == OrderStatus.RECEIVED }, filteredOrders.statusCounts[OrderStatus.RECEIVED])
    }

    @Test
    fun `rotating QR cash approval flags unpaid cash order and clears after settlement`() = runTest {
        repository = AcropinRepository(overrideApiService = confirmedQrApi())
        val approved = repository.approveRotatingQrOrder("ORD-9201", markCashPayment = true)
        assertTrue("approveRotatingQrOrder should succeed", approved.isSuccess)
        val orderAfterQr = approved.getOrThrow()
        assertEquals(OrderStatus.IN_KITCHEN, orderAfterQr.status)
        assertTrue(orderAfterQr.isRotatingQrApproved)
        assertEquals(PaymentMethod.CASH, orderAfterQr.paymentMethod)
        assertEquals(PaymentState.UNPAID, orderAfterQr.paymentState)
        assertTrue(orderAfterQr.isAttentionRequired)

        val settled = repository.recordCashPayment("ORD-9201", "4491", "Collected at table")
        assertTrue("Cash settlement should succeed", settled.isSuccess)
        val orderAfterCash = settled.getOrThrow()
        assertEquals(PaymentState.CASH_PAID, orderAfterCash.paymentState)
        assertTrue(orderAfterCash.paymentState.isAuthoritativeConfirmed)
        assertFalse(orderAfterCash.isAttentionRequired)
    }

    @Test
    fun `manager approval releases paid cash or qr order and clears manager gate`() = runTest {
        val initial = repository.orders.value.first { it.id == "ORD-9201" }
        assertFalse(initial.staffReleased)
        assertEquals(OrderStatus.RECEIVED, initial.status)

        val approved = repository.approveManagerOrder("ORD-9201")
        assertTrue("approveManagerOrder should succeed", approved.isSuccess)
        val finalized = approved.getOrThrow()
        assertTrue(finalized.staffReleased)
        assertTrue(finalized.isRotatingQrApproved)
        assertEquals(OrderStatus.IN_KITCHEN, finalized.status)
        assertFalse(finalized.isAttentionRequired)
    }

    @Test
    fun `cashfree credentials validation masks identifier and verifies KYC against backend`() = runTest {
        var verifyCalls = 0
        var shouldFailVerify = false

        val fakeVerifyApi = object : com.acropin.owner.data.remote.AcropinApiService by fastFallbackApiService() {
            override suspend fun getCustomerOriginOrders(token: String, slug: String): retrofit2.Response<com.acropin.owner.data.remote.OriginOrderPage> =
                retrofit2.Response.success(com.acropin.owner.data.remote.OriginOrderPage(emptyList()))
            override suspend fun updateCustomerOriginOrder(token: String, id: String, request: Map<String, String>): retrofit2.Response<com.acropin.owner.data.remote.OriginOrderResponse> =
                throw UnsupportedOperationException("Origin status not configured for this fixture")
            override suspend fun updateCustomerMenuAvailability(token: String, businessSlug: String, itemId: String, request: Map<String, Boolean>): retrofit2.Response<okhttp3.ResponseBody> =
                retrofit2.Response.success(null)
            override suspend fun getOrders(token: String, tenantId: String) =
                retrofit2.Response.success(emptyList<Order>())
            override suspend fun updateOrderStatus(token: String, tenantId: String, orderId: String, request: com.acropin.owner.data.remote.StatusUpdateRequest) =
                retrofit2.Response.error<Order>(501, "".toResponseBody(null))
            override suspend fun recordCashPayment(token: String, tenantId: String, orderId: String, request: com.acropin.owner.data.remote.CashPaymentRequest) =
                retrofit2.Response.error<Order>(501, "".toResponseBody(null))
            override suspend fun getMenu(token: String, tenantId: String) =
                retrofit2.Response.success(emptyList<MenuItem>())
            override suspend fun saveMenuItem(token: String, tenantId: String, item: MenuItem) =
                retrofit2.Response.success(item)
            override suspend fun toggleItemAvailability(token: String, tenantId: String, itemId: String, request: com.acropin.owner.data.remote.AvailabilityRequest) =
                retrofit2.Response.error<MenuItem>(501, "".toResponseBody(null))
            override suspend fun deleteMenuItem(token: String, tenantId: String, itemId: String) =
                retrofit2.Response.success(Unit)
            override suspend fun getTables(token: String, tenantId: String) =
                retrofit2.Response.success(emptyList<DiningTable>())
            override suspend fun saveTable(token: String, tenantId: String, table: DiningTable) =
                retrofit2.Response.success(table)
            override suspend fun getSettings(token: String, tenantId: String) =
                retrofit2.Response.success(RestaurantSettings())
            override suspend fun updateSettings(token: String, tenantId: String, settings: RestaurantSettings) =
                retrofit2.Response.success(settings)
            override suspend fun getBusinessProfile(slug: String) =
                retrofit2.Response.error<com.acropin.owner.data.remote.BusinessDetailEnvelope>(501, "".toResponseBody(null))
            override suspend fun updateBusinessBranding(token: String, slug: String, request: com.acropin.owner.data.remote.BrandingUpdateRequest) =
                retrofit2.Response.error<com.acropin.owner.data.remote.BrandingUpdateResponse>(501, "".toResponseBody(null))
            override suspend fun patchCustomerOrderStatus(token: String, orderId: String, request: com.acropin.owner.data.remote.StatusUpdateRequest) =
                retrofit2.Response.error<Order>(501, "".toResponseBody(null))
            override suspend fun rotateTableToken(token: String, tenantId: String, tableNumber: String) =
                retrofit2.Response.error<com.acropin.owner.data.remote.RotateTableTokenResponse>(501, "".toResponseBody(null))
            override suspend fun syncCashfreeKyc(token: String, tenantId: String, request: com.acropin.owner.data.remote.CashfreeKycRequest) =
                retrofit2.Response.success(com.acropin.owner.data.remote.CashfreeKycResponse(status = "SUBMITTED", verified = false))
            override suspend fun verifyCashfreeIntegration(token: String, tenantId: String): retrofit2.Response<com.acropin.owner.data.remote.CashfreeVerifyResponse> {
                verifyCalls++
                return if (shouldFailVerify) {
                    retrofit2.Response.error(401, "".toResponseBody(null))
                } else {
                    retrofit2.Response.success(
                        com.acropin.owner.data.remote.CashfreeVerifyResponse(
                            kycStatus = "VERIFIED",
                            verified = true,
                            onlineOrdersEnabled = true,
                            message = "Merchant KYC active for online ordering."
                        )
                    )
                }
            }
            override suspend fun getBusinessDiscounts(token: String, tenantId: String, slug: String) =
                retrofit2.Response.error<com.acropin.owner.data.remote.BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
            override suspend fun updateBusinessDiscounts(
                token: String,
                tenantId: String,
                slug: String,
                request: com.acropin.owner.data.remote.UpdateBusinessDiscountsRequestDto
            ) = retrofit2.Response.error<com.acropin.owner.data.remote.BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
        }
        val verifyApiWithCapture = object : com.acropin.owner.data.remote.AcropinApiService by fakeVerifyApi {
            override suspend fun verifyCashfreeIntegration(
                token: String,
                tenantId: String
            ): retrofit2.Response<com.acropin.owner.data.remote.CashfreeVerifyResponse> =
                fakeVerifyApi.verifyCashfreeIntegration(token, tenantId)
        }

        val repo = AcropinRepository(overrideApiService = verifyApiWithCapture)
        authenticateRepositoryForTest(repo)
        val invalidCreds = repo.saveCashfreeCredentials("SANDBOX", "123", "short", "")
        assertTrue("Short Client ID / Secret must fail", invalidCreds.isFailure)

        // Even well-formed gateway credentials must never be stored on a device.
        assertTrue(repo.saveCashfreeCredentials("PRODUCTION", "example-merchant",
            "test-placeholder", "test-placeholder", "INDIVIDUAL").isFailure)
        assertFalse(repo.cashfreeCredentials.value.hasCredentials)
        assertFalse(repo.settings.value.cashfreeCredentialsConfigured)
        assertEquals("", repo.settings.value.cashfreeClientIdMasked)
        assertEquals(0, verifyCalls)

        // Save KYC details
        val submission = repo.syncCashfreeKyc(
            repo.settings.value.copy(
                cashfreeLegalName = "Saffron & Timber Hospitality",
                cashfreePanNumber = "ABCDE1234F",
                cashfreeBankAccountNumber = "123456789012",
                cashfreeIfscCode = "HDFC0001234",
                cashfreeKycStatus = "SUBMITTED"
            )
        )

        assertEquals("SUBMITTED", submission.getOrThrow())
        assertEquals("SUBMITTED", repo.settings.value.cashfreeKycStatus)
        assertNull(repo.settings.value.cashfreeKycVerifiedAt)
        // Server rejects the status request. Submission alone cannot activate payments.
        shouldFailVerify = true
        val rejected = repo.verifyCashfreeStatus()
        assertTrue(rejected.isFailure)
        assertNotEquals("VERIFIED", repo.settings.value.cashfreeKycStatus)

        assertFalse(repo.hasActiveOwnerSession())
        assertTrue(repo.settings.value.cashfreeBankAccountNumber.isBlank())
        assertTrue(repo.verifyCashfreeStatus().isFailure)
        assertEquals(1, verifyCalls)

        // A 401 expires the session. Restore a newly authenticated Owner before retrying.
        val signedIn = AcropinRepository(overrideApiService = verifyApiWithCapture)
        authenticateRepositoryForTest(signedIn)
        assertTrue(signedIn.hasActiveOwnerSession())
        shouldFailVerify = false
        val verified = signedIn.verifyCashfreeStatus()
        assertTrue(verified.isSuccess)
        assertEquals(2, verifyCalls)
        assertEquals("VERIFIED", signedIn.settings.value.cashfreeKycStatus)
        assertNotNull(signedIn.settings.value.cashfreeKycVerifiedAt)
    }

    @Test
    fun `easy setup configures multi-tenant branding, rejects non-https URL, and resets KYC across tenants`() {
        val badUrlResult = repository.saveEasySetupVenue(
            businessSlug = "spice-courtyard",
            restaurantName = "Spice Courtyard",
            tagline = "Wood-fired dining",
            showTagline = true,
            themeId = "pizzeria",
            logoUrl = "https://cdn.acropin.com/logo.png",
            venueType = "Pizzeria",
            currencySymbol = "$",
            serverBaseUrl = "http://insecure.example.com",
            ownerToken = ""
        )
        assertTrue("Non-HTTPS server URL must be rejected", badUrlResult.isFailure)

        val badLogoResult = repository.saveEasySetupVenue(
            businessSlug = "spice-courtyard",
            restaurantName = "Spice Courtyard",
            tagline = "Wood-fired dining",
            showTagline = true,
            themeId = "pizzeria",
            logoUrl = "http://insecure.example.com/logo.png",
            venueType = "Pizzeria",
            currencySymbol = "$",
            serverBaseUrl = "https://acropin.com",
            ownerToken = ""
        )
        assertTrue("Non-HTTPS logo URL must be rejected", badLogoResult.isFailure)

        val firstTenant = repository.saveEasySetupVenue(
            businessSlug = "Spice Courtyard",
            restaurantName = "Spice Courtyard",
            tagline = "Wood-fired dining",
            showTagline = false,
            themeId = "cafe",
            logoUrl = "https://cdn.acropin.com/spice-logo.png",
            venueType = "Café",
            currencySymbol = "$",
            serverBaseUrl = "https://acropin.com/",
            ownerToken = ""
        )
        assertTrue(firstTenant.isSuccess)
        val saved = firstTenant.getOrThrow()
        assertEquals("spice-courtyard", saved.businessSlug)
        assertEquals("spice-courtyard", saved.restaurantId)
        assertFalse("Local Easy Setup must not create an authenticated Owner session", repository.session.value.isLoggedIn)
        assertEquals("", repository.session.value.authToken)
        assertEquals("Wood-fired dining", saved.tagline)
        assertFalse(saved.showTagline)
        assertEquals("cafe", saved.themeId)
        assertEquals("https://cdn.acropin.com/spice-logo.png", saved.logoUrl)
        assertEquals("https://acropin.com", saved.serverBaseUrl)

        // Mark KYC verified on first tenant
        repository.updateSettings(saved.copy(cashfreeKycStatus = "VERIFIED", cashfreeKycVerifiedAt = 123456L))
        assertEquals("VERIFIED", repository.settings.value.cashfreeKycStatus)

        // Switching to a second tenant automatically resets stale VERIFIED KYC status
        val switchedTenant = repository.saveEasySetupVenue(
            businessSlug = "roast-bloom",
            restaurantName = "Roast & Bloom",
            tagline = "Single-origin roasters",
            showTagline = true,
            themeId = "restaurant",
            venueType = "Restaurant",
            currencySymbol = "₹",
            serverBaseUrl = "https://acropin.com",
            ownerToken = ""
        ).getOrThrow()
        assertEquals("roast-bloom", switchedTenant.businessSlug)
        assertEquals("roast-bloom", switchedTenant.restaurantId)
        assertFalse("Changing a local preview tenant must not create an Owner session", repository.session.value.isLoggedIn)
        assertEquals("PENDING_VERIFICATION", switchedTenant.cashfreeKycStatus)
        assertNull(switchedTenant.cashfreeKycVerifiedAt)

        val autoTenant = repository.saveEasySetupVenue(
            businessSlug = "",
            ownerName = "Aarav Sharma",
            restaurantName = "Saffron Table",
            restaurantAddress = "42 Indiranagar, Bengaluru",
            venueType = "Restaurant",
            currencySymbol = "₹",
            serverBaseUrl = "https://acropin.com"
        ).getOrThrow()
        assertTrue(
            "Auto-generated ID should start with normalized restaurant name",
            autoTenant.businessSlug.startsWith("saffron-table-")
        )
        assertEquals("Aarav Sharma", autoTenant.ownerName)
        assertEquals("42 Indiranagar, Bengaluru", autoTenant.restaurantAddress)
        assertEquals("Aarav Sharma", autoTenant.cashfreeLegalName)
        assertTrue(
            "Table QR URLs should immediately embed the generated Restaurant ID",
            repository.tables.value.all { it.qrPayload.contains("/browse/${autoTenant.businessSlug}#t=") }
        )

        repository.markEasySetupCompleted(true)
        assertTrue(repository.settings.value.easySetupCompleted)
        assertTrue(repository.easySetupCompleted.value)
    }

    @Test
    fun `Google identity requires a real ID token and never creates a local session`() = runTest {
        val displayName = com.acropin.owner.data.local.GoogleSignInHelper
            .formatDisplayNameFromEmail("aarav.sharma_99@gmail.com")
        assertEquals("Aarav Sharma 99", displayName)

        val rejected = repository.authenticateWithGoogle(
            displayName = displayName,
            photoUrl = "",
            idToken = "device_google_local_fallback_is_not_a_google_id_token"
        )
        assertTrue("A locally fabricated device token must be rejected", rejected.isFailure)
        assertFalse("Unverified Google identity must not create an Owner session", repository.session.value.isLoggedIn)
        assertEquals("", repository.session.value.authToken)
    }

    @Test
    fun `offers and discounts repository validates, toggles, and deletes promo codes`() {
        val optionalTitle = repository.saveOffer(
            RestaurantOffer(id = "", title = "", promoCode = "SAVE10", discountValue = 10.0)
        )
        assertTrue("Offer title is optional under unified validator", optionalTitle.isSuccess)
        repository.deleteOffer(optionalTitle.getOrThrow().id)

        val invalidCodeWithSpace = repository.saveOffer(
            RestaurantOffer(
                id = "",
                title = "Has Space",
                promoCode = "welcome 10",
                discountType = OfferDiscountType.PERCENTAGE,
                discountValue = 10.0
            )
        )
        assertTrue("Spaces in promo code must be rejected, not silently stripped", invalidCodeWithSpace.isFailure)

        val invalidPct = repository.saveOffer(
            RestaurantOffer(
                id = "",
                title = "Too Big",
                promoCode = "BIG99",
                discountType = OfferDiscountType.PERCENTAGE,
                discountValue = 95.0
            )
        )
        assertTrue(invalidPct.isFailure)

        val created = repository.saveOffer(
            RestaurantOffer(
                id = "",
                title = "Welcome Treat",
                promoCode = "welcome10",
                discountType = OfferDiscountType.PERCENTAGE,
                discountValue = 10.0,
                minOrderAmount = 200.0
            )
        ).getOrThrow()
        assertEquals("WELCOME10", created.promoCode)
        assertEquals(1, repository.offersSettings.value.offers.size)

        val duplicate = repository.saveOffer(
            RestaurantOffer(
                id = "",
                title = "Duplicate",
                promoCode = "WELCOME10",
                discountType = OfferDiscountType.FLAT_AMOUNT,
                discountValue = 50.0
            )
        )
        assertTrue("Duplicate promo code must be rejected", duplicate.isFailure)

        repository.toggleOfferActive(created.id)
        assertFalse(repository.offersSettings.value.offers.first().isActive)

        repository.deleteOffer(created.id)
        assertTrue(repository.offersSettings.value.offers.isEmpty())
    }
}
