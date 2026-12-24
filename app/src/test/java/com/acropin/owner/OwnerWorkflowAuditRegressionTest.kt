package com.acropin.owner

import androidx.compose.runtime.collectAsState
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.acropin.owner.data.local.OwnerPreferencesStore
import com.acropin.owner.data.model.ApprovalJwsCodec
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.model.OfferDiscountType
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.OrderItem
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.PaymentMethod
import com.acropin.owner.data.model.PaymentState
import com.acropin.owner.data.model.RestaurantOffer
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.remote.AcropinApiService
import com.acropin.owner.data.remote.ApprovalTokenRequestDto
import com.acropin.owner.data.remote.ApprovalTokenResponseDto
import com.acropin.owner.data.remote.AvailabilityRequest
import com.acropin.owner.data.remote.BrandingUpdateRequest
import com.acropin.owner.data.remote.BrandingUpdateResponse
import com.acropin.owner.data.remote.BusinessDetailEnvelope
import com.acropin.owner.data.remote.BusinessDiscountsResponseDto
import com.acropin.owner.data.remote.BusinessThemeDto
import com.acropin.owner.data.remote.CashPaymentRequest
import com.acropin.owner.data.remote.CashfreeKycRequest
import com.acropin.owner.data.remote.CashfreeKycResponse
import com.acropin.owner.data.remote.CashfreeVerifyResponse
import com.acropin.owner.data.remote.*
import com.acropin.owner.data.remote.OriginOrderResponse
import com.acropin.owner.data.remote.RotateTableTokenResponse
import com.acropin.owner.data.remote.StatusUpdateRequest
import com.acropin.owner.data.remote.UpdateBusinessDiscountsRequestDto
import com.acropin.owner.data.repository.AcropinRepository
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.RevenueTimeRange
import com.acropin.owner.ui.screens.ApproveQrDialog
import com.acropin.owner.ui.theme.AcropinTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerWorkflowAuditRegressionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun clearPrefs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("acropin_owner_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("acropin_owner_secure_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun sampleOrder(
        id: String,
        table: String = "Table 1",
        status: OrderStatus = OrderStatus.RECEIVED,
        paymentState: PaymentState = PaymentState.PENDING_VERIFICATION,
        paymentMethod: PaymentMethod = PaymentMethod.UPI_DIRECT,
        amount: Double = 450.0,
        createdAt: Long = System.currentTimeMillis() - 600_000L,
        isRotatingQrApproved: Boolean = false,
        staffReleased: Boolean = false
    ) = Order(
        id = id,
        tableNumber = table,
        customerName = "Guest $id",
        items = listOf(OrderItem("m1", "Paneer Tikka", amount, 1)),
        subtotal = amount,
        taxAmount = 0.0,
        totalAmount = amount,
        status = status,
        paymentState = paymentState,
        paymentMethod = paymentMethod,
        createdAt = createdAt,
        isAttentionRequired = status == OrderStatus.RECEIVED || !paymentState.isAuthoritativeConfirmed,
        staffReleased = staffReleased,
        isRotatingQrApproved = isRotatingQrApproved
    )

    private fun Order.origin() = OriginOrder(id, tableNumber, items = emptyList(), subtotal = subtotal,
        taxAmount = taxAmount, totalAmount = totalAmount, status = if (status == OrderStatus.IN_KITCHEN) "Preparing" else "Received",
        paymentState = paymentState.name, paymentMethod = if (paymentMethod == PaymentMethod.CASH) "cash" else "upi",
        createdAt = "2026-01-01T00:00:00.000Z", staffReleased = staffReleased)

    private fun verifiedRepo(fake: ConfigurableFakeApi, venue: String = "live-bistro", other: String? = null): AcropinRepository {
        val store = seedOwnerTestSession(restaurantId = venue)
        val owner = store.loadSession(com.acropin.owner.data.model.OwnerSession())
        val first = owner.availableRestaurants.single()
        if (other != null) store.saveSession(owner.copy(availableRestaurants = listOf(first,
            first.copy(slug = other, name = "Second", sessionToken = "b".repeat(64)))))
        val fallback = java.lang.reflect.Proxy.newProxyInstance(OwnerCatalogApi::class.java.classLoader,
            arrayOf(OwnerCatalogApi::class.java)) { _, method, _ ->
            Response.error<Unit>(500, method.name.toResponseBody(null))
        } as OwnerCatalogApi
        return AcropinRepository(overrideApiService = fake).apply {
            catalogOverride = object : OwnerCatalogApi by fallback {
                override suspend fun collectCash(token: String, id: String, pin: Map<String, String>): Response<OriginOrderResponse> {
                    val result = fake.recordCashPaymentHandler(id, CashPaymentRequest(pin.getValue("pin")))
                    return if (result.isSuccessful) Response.success(OriginOrderResponse(result.body()!!.origin()))
                    else Response.error(result.code(), result.errorBody()!!)
                }
                override suspend fun getMenu(token: String, slug: String) = Response.success(OwnerCatalog(slug,
                    listOf(OwnerCatalogCategory("cat", "Starters")), listOf(OwnerCatalogDish("dish", "Dish", "cat", 99.0))))
                override suspend fun tables(token: String, slug: String) = Response.success(OwnerTables(slug,
                    listOf(OwnerTable("t1", "1", "existing", "/browse/$slug#t=existing"))))
                override suspend fun addTable(token: String, slug: String, table: TableCreation): Response<OwnerTableResponse> {
                    val failed = fake.saveTableHandler(com.acropin.owner.data.model.DiningTable(table.number, table.zone, table.capacity, "", lastScannedAt = null))
                    return Response.error(failed.code(), failed.errorBody()!!)
                }
            }
            attachPersistence(store)
        }
    }

    private open inner class ConfigurableFakeApi : AcropinApiService by fastFallbackApiService() {
        var getOrdersHandler: suspend (String) -> Response<List<Order>> = { Response.success(emptyList()) }
        var updateOrderStatusHandler: suspend (String, StatusUpdateRequest) -> Response<Order> =
            { _, _ -> Response.error(500, """{"error":"Server failure"}""".toResponseBody(null)) }
        var patchOrderStatusHandler: suspend (String, StatusUpdateRequest) -> Response<Order> =
            { _, _ -> Response.error(500, """{"error":"Server failure"}""".toResponseBody(null)) }
        var recordCashPaymentHandler: suspend (String, CashPaymentRequest) -> Response<Order> =
            { _, _ -> Response.error(500, """{"error":"Cash register failure"}""".toResponseBody(null)) }
        var toggleAvailabilityHandler: suspend (String, AvailabilityRequest) -> Response<MenuItem> =
            { _, _ -> Response.error(500, """{"error":"Menu update failed"}""".toResponseBody(null)) }
        var saveMenuItemHandler: suspend (MenuItem) -> Response<MenuItem> =
            { _ -> Response.error(500, """{"error":"Save dish failed"}""".toResponseBody(null)) }
        var deleteMenuItemHandler: suspend (String) -> Response<Unit> =
            { _ -> Response.error(500, """{"error":"Delete dish failed"}""".toResponseBody(null)) }
        var saveTableHandler: suspend (DiningTable) -> Response<DiningTable> =
            { Response.success(it) }
        var rotateTableTokenHandler: suspend (String) -> Response<RotateTableTokenResponse> =
            { Response.error(500, """{"error":"Rotate failed"}""".toResponseBody(null)) }
        var getBusinessProfileHandler: suspend (String) -> Response<BusinessDetailEnvelope> =
            { Response.error(501, "".toResponseBody(null)) }

        override suspend fun getOrders(token: String, tenantId: String) = getOrdersHandler(tenantId)
        override suspend fun getCustomerOriginOrders(token: String, slug: String): Response<OriginOrderPage> {
            val result = getOrdersHandler(slug)
            return if (result.isSuccessful) Response.success(OriginOrderPage(result.body()!!.map { it.origin() }))
            else Response.error(result.code(), result.errorBody()!!)
        }
        override suspend fun updateCustomerOriginOrder(token: String, id: String, request: Map<String, String>) =
            Response.error<OriginOrderResponse>(501, "".toResponseBody(null))
        override suspend fun updateCustomerMenuAvailability(token: String, businessSlug: String, itemId: String, request: Map<String, Boolean>) =
            Response.error<okhttp3.ResponseBody>(501, "".toResponseBody(null))
        override suspend fun updateOrderStatus(token: String, tenantId: String, orderId: String, request: StatusUpdateRequest) =
            updateOrderStatusHandler(orderId, request)
        override suspend fun recordCashPayment(token: String, tenantId: String, orderId: String, request: CashPaymentRequest) =
            recordCashPaymentHandler(orderId, request)
        override suspend fun getMenu(token: String, tenantId: String) = Response.success(emptyList<MenuItem>())
        override suspend fun saveMenuItem(token: String, tenantId: String, item: MenuItem) = saveMenuItemHandler(item)
        override suspend fun toggleItemAvailability(token: String, tenantId: String, itemId: String, request: AvailabilityRequest) =
            toggleAvailabilityHandler(itemId, request)
        override suspend fun deleteMenuItem(token: String, tenantId: String, itemId: String) =
            deleteMenuItemHandler(itemId)
        override suspend fun getTables(token: String, tenantId: String) = Response.success(emptyList<DiningTable>())
        override suspend fun saveTable(token: String, tenantId: String, table: DiningTable) = saveTableHandler(table)
        override suspend fun getSettings(token: String, tenantId: String) = Response.success(RestaurantSettings())
        override suspend fun updateSettings(token: String, tenantId: String, settings: RestaurantSettings) = Response.success(settings)
        override suspend fun getBusinessProfile(slug: String) = getBusinessProfileHandler(slug)
        override suspend fun updateBusinessBranding(token: String, slug: String, request: BrandingUpdateRequest) =
            Response.error<BrandingUpdateResponse>(501, "".toResponseBody(null))
        override suspend fun patchCustomerOrderStatus(token: String, orderId: String, request: StatusUpdateRequest) =
            patchOrderStatusHandler(orderId, request)
        override suspend fun rotateTableToken(token: String, tenantId: String, tableNumber: String) =
            rotateTableTokenHandler(tableNumber)
        override suspend fun syncCashfreeKyc(token: String, tenantId: String, request: CashfreeKycRequest) =
            Response.error<CashfreeKycResponse>(501, "".toResponseBody(null))
        override suspend fun verifyCashfreeIntegration(token: String, tenantId: String) =
            Response.error<CashfreeVerifyResponse>(501, "".toResponseBody(null))
        override suspend fun getBusinessDiscounts(token: String, tenantId: String, slug: String) =
            Response.error<BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
        override suspend fun updateBusinessDiscounts(token: String, tenantId: String, slug: String, request: UpdateBusinessDiscountsRequestDto) =
            Response.error<BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
        override suspend fun issueApprovalToken(token: String, tenantId: String, request: ApprovalTokenRequestDto): Response<ApprovalTokenResponseDto> {
            val kp = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
            val iat = System.currentTimeMillis() / 1000L
            val h = ApprovalJwsCodec.encodeBase64Url("""{"alg":"ES256","typ":"acropin-approval+jwt","kid":"k1"}""".toByteArray(StandardCharsets.UTF_8))
            val p = ApprovalJwsCodec.encodeBase64Url("""{"v":1,"aud":"customer-order-approval","iss":"${request.slug}","iat":$iat,"exp":${iat + 20},"jti":"${UUID.randomUUID()}"}""".toByteArray(StandardCharsets.UTF_8))
            val der = Signature.getInstance("SHA256withECDSA").apply {
                initSign(kp.private)
                update("$h.$p".toByteArray(StandardCharsets.US_ASCII))
            }.sign()
            val raw64 = ByteArray(64)
            val rLen = der[3].toInt() and 0xFF
            val rSrc = der.copyOfRange(4, 4 + rLen)
            val sOffset = 4 + rLen + 2
            val sLen = der[sOffset - 1].toInt() and 0xFF
            val sSrc = der.copyOfRange(sOffset, sOffset + sLen)
            System.arraycopy(rSrc.takeLast(32).toByteArray(), 0, raw64, 32 - minOf(32, rSrc.size), minOf(32, rSrc.size))
            System.arraycopy(sSrc.takeLast(32).toByteArray(), 0, raw64, 64 - minOf(32, sSrc.size), minOf(32, sSrc.size))
            val jws = "$h.$p.${ApprovalJwsCodec.encodeBase64Url(raw64)}"
            return Response.success(ApprovalTokenResponseDto(token = jws, jws = jws, shortCode = "ABC-123"))
        }
    }

    @Test
    fun `bug1 switching restaurant and logout clear tenant orders offers cashfree creds and QR state`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fakeApi = ConfigurableFakeApi().apply {
            getOrdersHandler = { tenant ->
                when (tenant) {
                    "spice-bistro" -> Response.success(listOf(sampleOrder("ORD-A1", table = "Table A1", amount = 999.0)))
                    else -> Response.success(emptyList())
                }
            }
        }
        val repo = verifiedRepo(fakeApi, "spice-bistro", "urban-chai")
        val vm = AcropinOwnerViewModel(repo)

        assertTrue(repo.refreshOrders().isSuccess)
        assertEquals(listOf("ORD-A1"), repo.orders.value.map { it.id })

        repo.saveCashfreeCredentials("PRODUCTION", "CF_CLIENT_A", "CF_SECRET_A_12345")
        repo.saveOffer(RestaurantOffer(id = "off_a", title = "Bistro 20", promoCode = "BISTRO20", discountType = OfferDiscountType.PERCENTAGE, discountValue = 20.0))
        assertTrue(vm.qrApprovals.value.isEmpty())
        vm.selectOrder(repo.orders.value.first())
        vm.switchOwnerRestaurant("urban-chai")

        // Switch to a second restaurant

        assertTrue("Switching restaurant must clear previous tenant's orders", repo.orders.value.none { it.id == "ORD-A1" })
        assertFalse("Switching restaurant must clear Cashfree credentials of previous tenant", repo.cashfreeCredentials.value.hasCredentials)
        assertFalse("Switching restaurant must clear settings cashfreeCredentialsConfigured", repo.settings.value.cashfreeCredentialsConfigured)
        assertTrue("Switching restaurant must clear previous tenant's offers", repo.offersSettings.value.offers.none { it.promoCode == "BISTRO20" })
        assertNull("Switching restaurant must clear previous rotating approval QR", vm.qrApprovals.value["ORD-A1"])
        assertNull("Switching restaurant must clear selectedOrder modal", vm.selectedOrder.value)

        // Populate orders in Urban Chai, then logout
        fakeApi.getOrdersHandler = { Response.success(listOf(sampleOrder("ORD-B1", table = "Table B1", amount = 500.0))) }
        repo.refreshOrders()
        assertEquals(listOf("ORD-B1"), repo.orders.value.map { it.id })

        vm.logout()
        assertFalse(repo.session.value.isLoggedIn)
        assertTrue("Logout must clear tenant orders from memory", repo.orders.value.isEmpty())
        assertFalse("Logout must clear Cashfree secrets from memory", repo.cashfreeCredentials.value.hasCredentials)
        assertNull("Logout must clear rotating QR", vm.qrApprovals.value["ORD-A1"])
    }

    @Test
    fun `bug1b late getOrders and fetchMenuTheme from previous restaurant never overwrite new restaurant`() = runTest {
        val venueAGate = CompletableDeferred<Unit>()
        val fakeApi = ConfigurableFakeApi().apply {
            getOrdersHandler = { tenant ->
                if (tenant == "venue-a") {
                    venueAGate.await()
                    Response.success(listOf(sampleOrder("ORD-STALE-A", amount = 777.0)))
                } else {
                    Response.success(listOf(sampleOrder("ORD-FRESH-B", amount = 320.0)))
                }
            }
            getBusinessProfileHandler = { slug ->
                if (slug == "venue-a") {
                    venueAGate.await()
                    Response.success(BusinessDetailEnvelope(BusinessThemeDto(themeId = "pizzeria", slug = "venue-a", name = "Venue A")))
                } else {
                    Response.success(BusinessDetailEnvelope(BusinessThemeDto(themeId = "cafe", slug = "venue-b", name = "Venue B")))
                }
            }
        }
        val repo = verifiedRepo(fakeApi, "venue-a", "venue-b")

        val staleOrdersCall = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { repo.refreshOrders() }
        val staleThemeCall = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { repo.fetchMenuTheme("venue-a") }

        repo.selectOwnerRestaurant("venue-b").getOrThrow()
        // Switch to venue-b before venue-a completes
        assertTrue(repo.refreshOrders().isSuccess)
        assertTrue(repo.fetchMenuTheme("venue-b").isSuccess)
        assertEquals(listOf("ORD-FRESH-B"), repo.orders.value.map { it.id })
        assertEquals("cafe", repo.settings.value.themeId)

        // Release slow venue-a responses
        venueAGate.complete(Unit)
        staleOrdersCall.await()
        staleThemeCall.await()

        // Venue B state must remain untouched!
        assertEquals(listOf("ORD-FRESH-B"), repo.orders.value.map { it.id })
        assertEquals("cafe", repo.settings.value.themeId)
        assertEquals("venue-b", repo.settings.value.businessSlug)
    }

    @Test
    fun `bug2 failed or timed out recordCashPayment keeps Cash Due UNPAID and lost-response retry reconciles`() = runTest {
        val cashOrder = sampleOrder(
            id = "ORD-CASH-1",
            status = OrderStatus.IN_KITCHEN,
            paymentState = PaymentState.UNPAID,
            paymentMethod = PaymentMethod.CASH,
            amount = 640.0
        )
        var serverOrders = listOf(cashOrder)
        var mode = "TIMEOUT"

        val fakeApi = ConfigurableFakeApi().apply {
            getOrdersHandler = { Response.success(serverOrders) }
            recordCashPaymentHandler = { orderId, _ ->
                when (mode) {
                    "TIMEOUT" -> throw SocketTimeoutException("Read timed out")
                    "HTTP_500" -> Response.error(500, """{"error":"Cash register error"}""".toResponseBody(null))
                    "LOST_RESPONSE_SAVED" -> {
                        // Server saved the payment, then connection dropped before client saw response
                        serverOrders = listOf(cashOrder.copy(paymentState = PaymentState.CASH_PAID, staffReleased = true, isAttentionRequired = false))
                        throw IOException("Connection reset by peer after server commit")
                    }
                    "RETRY_CONFLICT_ALREADY_PAID" -> {
                        Response.error(409, """{"error":"Order already settled in cash"}""".toResponseBody(null))
                    }
                    else -> Response.success(cashOrder.copy(paymentState = PaymentState.CASH_PAID, staffReleased = true, isAttentionRequired = false))
                }
            }
        }
        val repo = verifiedRepo(fakeApi)
        repo.refreshOrders()

        // Timeout must fail and leave Cash Due UNPAID
        val timeoutResult = repo.recordCashPayment("ORD-CASH-1", "4491")
        assertTrue("Timed out cash request must fail", timeoutResult.isFailure)
        assertEquals(PaymentState.UNPAID, repo.orders.value.first { it.id == "ORD-CASH-1" }.paymentState)
        assertEquals(0.0, repo.getSalesSummary().confirmedRevenue, 0.01)

        // HTTP 500 must fail and leave Cash Due UNPAID
        mode = "HTTP_500"
        val http500Result = repo.recordCashPayment("ORD-CASH-1", "4491")
        assertTrue("HTTP 500 cash request must fail", http500Result.isFailure)
        assertEquals(PaymentState.UNPAID, repo.orders.value.first { it.id == "ORD-CASH-1" }.paymentState)
        assertEquals(0.0, repo.getSalesSummary().confirmedRevenue, 0.01)

        // Server saved first attempt but response was lost -> client must STILL keep UNPAID until verified
        mode = "LOST_RESPONSE_SAVED"
        val lostRespResult = repo.recordCashPayment("ORD-CASH-1", "4491")
        assertTrue("Lost response must not assume success locally", lostRespResult.isFailure)
        assertEquals(PaymentState.UNPAID, repo.orders.value.first { it.id == "ORD-CASH-1" }.paymentState)

        // Retry gets HTTP 409 ("already settled") -> client reconciles against server getOrders and learns truth cleanly
        mode = "RETRY_CONFLICT_ALREADY_PAID"
        val retryResult = repo.recordCashPayment("ORD-CASH-1", "4491")
        assertTrue("Retry after server-committed lost response should reconcile with server state", retryResult.isSuccess)
        assertEquals(PaymentState.CASH_PAID, repo.orders.value.first { it.id == "ORD-CASH-1" }.paymentState)
        assertEquals(640.0, repo.getSalesSummary().confirmedRevenue, 0.01)
    }

    @Test
    fun `bug2b failed updateOrderStatus approveRotatingQrOrder and approveManagerOrder keep original order state`() = runTest {
        val pendingOrder = sampleOrder(
            id = "ORD-QR-1",
            status = OrderStatus.RECEIVED,
            paymentState = PaymentState.PENDING_VERIFICATION,
            paymentMethod = PaymentMethod.UPI_DIRECT,
            amount = 520.0,
            isRotatingQrApproved = false,
            staffReleased = false
        )
        val fakeApi = ConfigurableFakeApi().apply {
            getOrdersHandler = { Response.success(listOf(pendingOrder)) }
            updateOrderStatusHandler = { _, _ -> Response.error(500, """{"error":"DB write error"}""".toResponseBody(null)) }
            patchOrderStatusHandler = { _, _ -> Response.error(500, """{"error":"DB write error"}""".toResponseBody(null)) }
        }
        val repo = verifiedRepo(fakeApi)
        repo.refreshOrders()

        assertTrue(repo.updateOrderStatus("ORD-QR-1", OrderStatus.IN_KITCHEN).isFailure)
        assertTrue(repo.approveRotatingQrOrder("ORD-QR-1", markCashPayment = true).isFailure)
        assertTrue(repo.approveManagerOrder("ORD-QR-1").isFailure)

        val current = repo.orders.value.first { it.id == "ORD-QR-1" }
        assertEquals(OrderStatus.RECEIVED, current.status)
        assertFalse("Failed QR approval must not mark isRotatingQrApproved", current.isRotatingQrApproved)
        assertFalse("Failed manager approval must not mark staffReleased", current.staffReleased)
        assertEquals(PaymentMethod.UPI_DIRECT, current.paymentMethod)
    }

    @Test
    fun `bug3 failed approval in ApproveQrDialog never shows green success Lottie overlay`() {
        val pendingOrder = sampleOrder("ORD-QR-FAIL", status = OrderStatus.RECEIVED)
        val fakeApi = ConfigurableFakeApi().apply {
            getOrdersHandler = { Response.success(listOf(pendingOrder)) }
            updateOrderStatusHandler = { _, _ -> Response.error(500, """{"error":"Kitchen offline"}""".toResponseBody(null)) }
            patchOrderStatusHandler = { _, _ -> Response.error(500, """{"error":"Kitchen offline"}""".toResponseBody(null)) }
        }
        val repo = AcropinRepository(overrideApiService = fakeApi)
        val viewModel = AcropinOwnerViewModel(repo)
        kotlinx.coroutines.runBlocking { repo.refreshOrders() }

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                ApproveQrDialog(
                    pendingOrders = listOf(pendingOrder),
                    tables = emptyList(),
                    currencySymbol = "₹",
                    darkTheme = false,
                    approvals = viewModel.qrApprovals.collectAsState().value,
                    onApproveOrder = { order -> viewModel.approveRotatingQrOrder(order.id) },
                    onApproveCashOrder = { order -> viewModel.approveRotatingQrOrder(order.id, true) },
                    onInspectOrder = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("approve_qr_confirm_ORD-QR-FAIL").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("qr_success_lottie_overlay").assertDoesNotExist()
        assertEquals(OrderStatus.RECEIVED, viewModel.orders.value.firstOrNull { it.id == "ORD-QR-FAIL" }?.status ?: pendingOrder.status)
    }

    @Test
    fun `bug3b successful approval clears submitting state only after server confirmation`() {
        val pendingOrder = sampleOrder("ORD-QR-OK", status = OrderStatus.RECEIVED)
        val fakeApi = ConfigurableFakeApi().apply {
            getOrdersHandler = { Response.success(listOf(pendingOrder)) }
            updateOrderStatusHandler = { _, req ->
                Response.success(pendingOrder.copy(status = OrderStatus.valueOf(req.status), isRotatingQrApproved = true))
            }
        }
        val repo = AcropinRepository(overrideApiService = fakeApi)
        val viewModel = AcropinOwnerViewModel(repo)
        kotlinx.coroutines.runBlocking { repo.refreshOrders() }

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                ApproveQrDialog(
                    pendingOrders = listOf(pendingOrder),
                    tables = emptyList(),
                    currencySymbol = "₹",
                    darkTheme = false,
                    approvals = viewModel.qrApprovals.collectAsState().value,
                    onApproveOrder = { order -> viewModel.approveRotatingQrOrder(order.id) },
                    onApproveCashOrder = { order -> viewModel.approveRotatingQrOrder(order.id, true) },
                    onInspectOrder = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("approve_qr_confirm_ORD-QR-OK").performClick()
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            viewModel.orders.value.firstOrNull { it.id == "ORD-QR-OK" }?.status == OrderStatus.IN_KITCHEN
        }
        composeTestRule.waitForIdle()
        assertTrue(viewModel.orders.value.single { it.id == pendingOrder.id }.isRotatingQrApproved)
        assertNull(viewModel.qrApprovals.value[pendingOrder.id])
    }

    @Test
    fun `bug4 refreshOrders preserves cached orders reports honest failure deduplicates orders and separates revenue`() = runTest {
        val now = System.currentTimeMillis()
        var returnFailure = false
        val serverPayload = listOf(
            sampleOrder("ORD-1", status = OrderStatus.IN_KITCHEN, paymentState = PaymentState.CASH_PAID, paymentMethod = PaymentMethod.CASH, amount = 500.0, createdAt = now - 60_000L),
            // Duplicate ORD-1 with same ID (e.g. partial webhook sync): must NOT double-count ₹500
            sampleOrder("ORD-1", status = OrderStatus.IN_KITCHEN, paymentState = PaymentState.CASH_PAID, paymentMethod = PaymentMethod.CASH, amount = 500.0, createdAt = now - 60_000L),
            // Pending / Cash Due unpaid order: must stay out of confirmed revenue
            sampleOrder("ORD-2", status = OrderStatus.IN_KITCHEN, paymentState = PaymentState.UNPAID, paymentMethod = PaymentMethod.CASH, amount = 300.0, createdAt = now - 30_000L),
            // Pending UPI order: must stay out of confirmed revenue
            sampleOrder("ORD-3", status = OrderStatus.RECEIVED, paymentState = PaymentState.PENDING_VERIFICATION, paymentMethod = PaymentMethod.UPI_DIRECT, amount = 400.0, createdAt = now - 20_000L)
        )
        val fakeApi = ConfigurableFakeApi().apply {
            getOrdersHandler = {
                if (returnFailure) Response.error(503, """{"error":"Service temporarily unavailable"}""".toResponseBody(null))
                else Response.success(serverPayload)
            }
        }
        val repo = AcropinRepository(overrideApiService = fakeApi)
        val vm = AcropinOwnerViewModel(repo)

        val ok = repo.refreshOrders()
        assertTrue(ok.isSuccess)
        assertEquals("Duplicate IDs from server must be deduplicated", 3, repo.orders.value.size)

        val summary = repo.getSalesSummary()
        assertEquals(500.0, summary.confirmedRevenue, 0.01)
        assertEquals(700.0, summary.pendingRevenue, 0.01)

        val trend = AcropinOwnerViewModel.buildRevenueTrend(repo.orders.value, RevenueTimeRange.TODAY, now)
        assertEquals(500.0, trend.totalSettledRevenue, 0.01)
        assertEquals(700.0, trend.totalPendingRevenue, 0.01)
        assertEquals(3, trend.totalOrdersCount)

        // Now server fails on refresh
        returnFailure = true
        val failedRefresh = repo.refreshOrders()
        assertTrue("Failed refreshOrders must return Result.failure", failedRefresh.isFailure)
        assertEquals("Last good cached orders must remain preserved on failed refresh", 3, repo.orders.value.size)

        vm.refreshOrders()
        kotlinx.coroutines.delay(100)
        assertNotEquals("Failed refresh must NEVER claim Synced with Acropin server", "Synced with Tapzaika server", vm.toastMessage.value)
    }

    @Test
    fun `bug5 menu and table operations fail honestly when server rejects and saveTable syncs remotely`() = runTest {
        val fakeApi = ConfigurableFakeApi()
        val repo = verifiedRepo(fakeApi)
        repo.refreshLiveMenu().getOrThrow()
        repo.refreshTables().getOrThrow()
        val initialMenuItem = repo.menuItems.value.first()
        val initialMenuCount = repo.menuItems.value.size
        val initialTable = repo.tables.value.first()

        // Menu toggle HTTP 500 -> must fail and preserve original availability
        val toggleRes = repo.toggleMenuItemAvailability(initialMenuItem.id, !initialMenuItem.isAvailable)
        assertTrue("Menu toggle failure must return Result.failure", toggleRes.isFailure)
        assertEquals(initialMenuItem.isAvailable, repo.menuItems.value.first { it.id == initialMenuItem.id }.isAvailable)

        // Save new menu item HTTP 500 -> must fail and not pollute menu list
        val newDish = MenuItem("m_fail", "Rejected Dish", "Desc", 250.0, "Starters")
        val saveMenuRes = repo.saveMenuItem(newDish)
        assertTrue("Menu save failure must return Result.failure", saveMenuRes.isFailure)
        assertNull(repo.menuItems.value.find { it.id == "m_fail" })

        // Delete menu item HTTP 500 -> must fail and keep item
        val deleteRes = repo.deleteMenuItem(initialMenuItem.id)
        assertTrue("Menu delete failure must return Result.failure", deleteRes.isFailure)
        assertEquals(initialMenuCount, repo.menuItems.value.size)

        // Rotate table QR HTTP 500 -> must fail and preserve original token & payload
        val rotateRes = repo.rotateTableQrToken(initialTable.tableNumber)
        assertTrue("Table QR rotation failure must return Result.failure", rotateRes.isFailure)
        assertEquals(initialTable.tableToken, repo.tables.value.first { it.tableNumber == initialTable.tableNumber }.tableToken)

        // Save table with server rejection -> must sync remotely and reject on HTTP 500
        var saveTableCalled = false
        fakeApi.saveTableHandler = {
            saveTableCalled = true
            Response.error(500, """{"error":"Table save rejected"}""".toResponseBody(null))
        }
        val vm = AcropinOwnerViewModel(repo)
        vm.saveTable("Table 99", "Terrace", 4)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("saveTable must call AcropinApiService.saveTable", saveTableCalled)
        assertNull("Rejected table must not persist locally", repo.tables.value.find { it.tableNumber == "Table 99" })
    }

    @Test
    fun `bug6 relative time label uses actual order createdAt rather than hardcoded ORD-9201 string`() {
        val fiveHoursAgo = System.currentTimeMillis() - (5 * 3_600_000L)
        val realOrderWithSameId = sampleOrder("ORD-9201", createdAt = fiveHoursAgo)
        val uiState = AcropinOwnerViewModel.buildOrdersUiState(
            orders = listOf(realOrderWithSameId),
            currencySymbol = "₹",
            selectedFilter = null,
            searchQuery = ""
        )
        assertEquals("5 hr ago", uiState.tickets.first().relativeTimeLabel)
    }

    @Test
    fun `bug7 repeat taps on recordCashPayment fire only one request while in flight`() = runTest {
        val cashOrder = sampleOrder("ORD-LOCK-1", status = OrderStatus.IN_KITCHEN, paymentState = PaymentState.UNPAID, paymentMethod = PaymentMethod.CASH)
        val gate = CompletableDeferred<Unit>()
        var apiCalls = 0
        val fakeApi = ConfigurableFakeApi().apply {
            getOrdersHandler = { Response.success(listOf(cashOrder)) }
            recordCashPaymentHandler = { _, _ ->
                apiCalls++
                gate.await()
                Response.success(cashOrder.copy(paymentState = PaymentState.CASH_PAID, staffReleased = true, isAttentionRequired = false))
            }
        }
        val repo = verifiedRepo(fakeApi)
        val vm = AcropinOwnerViewModel(repo)
        repo.refreshOrders()

        vm.recordCashPayment("ORD-LOCK-1", "4491")
        vm.recordCashPayment("ORD-LOCK-1", "4491")
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("Second repeat tap while request is in flight must be ignored", 1, apiCalls)

        gate.complete(Unit)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(PaymentState.CASH_PAID, repo.orders.value.first { it.id == "ORD-LOCK-1" }.paymentState)
    }

    @Test
    fun `bug8 earlier slow refreshOrders cannot roll back newer confirmed cash settlement`() = runTest {
        val initialOrder = sampleOrder("ORD-RACE-1", status = OrderStatus.IN_KITCHEN, paymentState = PaymentState.UNPAID, paymentMethod = PaymentMethod.CASH)
        val slowGetGate = CompletableDeferred<Unit>()
        var refreshCount = 0
        val fakeApi = ConfigurableFakeApi().apply {
            getOrdersHandler = {
                refreshCount++
                if (refreshCount == 2) {
                    slowGetGate.await()
                }
                Response.success(listOf(initialOrder))
            }
            recordCashPaymentHandler = { _, _ ->
                Response.success(initialOrder.copy(paymentState = PaymentState.CASH_PAID, staffReleased = true, isAttentionRequired = false))
            }
        }
        val repo = verifiedRepo(fakeApi)
        repo.refreshOrders()

        // Start a slow refreshOrders returning UNPAID snapshot
        val staleRefresh = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { repo.refreshOrders() }
        kotlinx.coroutines.delay(40)

        // Meanwhile confirm cash payment -> order becomes CASH_PAID
        val settled = repo.recordCashPayment("ORD-RACE-1", "4491")
        assertTrue(settled.isSuccess)
        assertEquals(PaymentState.CASH_PAID, repo.orders.value.first { it.id == "ORD-RACE-1" }.paymentState)

        // Release slow earlier refreshOrders -> must NOT roll back CASH_PAID to UNPAID!
        slowGetGate.complete(Unit)
        staleRefresh.await()
        assertEquals("Stale earlier refreshOrders must not roll back newer CASH_PAID state", PaymentState.CASH_PAID, repo.orders.value.first { it.id == "ORD-RACE-1" }.paymentState)
    }
}
