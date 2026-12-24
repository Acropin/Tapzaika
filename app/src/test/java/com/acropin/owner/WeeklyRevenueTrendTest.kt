package com.acropin.owner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.OrderItem
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.PaymentMethod
import com.acropin.owner.data.model.PaymentState
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.remote.AcropinApiService
import com.acropin.owner.data.remote.AvailabilityRequest
import com.acropin.owner.data.remote.BrandingUpdateRequest
import com.acropin.owner.data.remote.BrandingUpdateResponse
import com.acropin.owner.data.remote.BusinessDetailEnvelope
import com.acropin.owner.data.remote.CashPaymentRequest
import com.acropin.owner.data.remote.CashfreeKycRequest
import com.acropin.owner.data.remote.CashfreeKycResponse
import com.acropin.owner.data.remote.CashfreeVerifyResponse
import com.acropin.owner.data.remote.RotateTableTokenResponse
import com.acropin.owner.data.remote.StatusUpdateRequest
import com.acropin.owner.data.repository.AcropinRepository
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.DailyRevenuePoint
import com.acropin.owner.ui.WeeklyRevenueTrendUi
import com.acropin.owner.ui.components.WeeklyRevenueTrendCard
import com.acropin.owner.ui.screens.HomeScreen
import com.acropin.owner.ui.screens.OrdersScreen
import com.acropin.owner.ui.theme.AcropinTheme
import kotlinx.coroutines.CompletableDeferred
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import retrofit2.Response
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeeklyRevenueTrendTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `buildWeeklyRevenueTrend buckets past 7 days settled and pending orders while skipping cancelled`() {
        val now = 1_763_640_000_000L // fixed reference timestamp
        val dayMs = 86_400_000L
        val sampleOrders = listOf(
            Order(
                id = "T-0",
                tableNumber = "Table 1",
                customerName = "A",
                items = listOf(OrderItem("m1", "Dish", 500.0, 1)),
                subtotal = 500.0,
                taxAmount = 0.0,
                totalAmount = 500.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 60_000L
            ),
            Order(
                id = "T-1",
                tableNumber = "Table 2",
                customerName = "B",
                items = listOf(OrderItem("m1", "Dish", 300.0, 1)),
                subtotal = 300.0,
                taxAmount = 0.0,
                totalAmount = 300.0,
                status = OrderStatus.IN_KITCHEN,
                paymentState = PaymentState.UNPAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = now - 60_000L
            ),
            Order(
                id = "D-3",
                tableNumber = "Table 3",
                customerName = "C",
                items = listOf(OrderItem("m1", "Dish", 1200.0, 1)),
                subtotal = 1200.0,
                taxAmount = 0.0,
                totalAmount = 1200.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.CASH_PAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = now - 3 * dayMs - 60_000L
            ),
            Order(
                id = "CANCELLED-TODAY",
                tableNumber = "Table 4",
                customerName = "D",
                items = listOf(OrderItem("m1", "Dish", 999.0, 1)),
                subtotal = 999.0,
                taxAmount = 0.0,
                totalAmount = 999.0,
                status = OrderStatus.CANCELLED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 60_000L
            ),
            Order(
                id = "OLD-10D",
                tableNumber = "Table 5",
                customerName = "E",
                items = listOf(OrderItem("m1", "Dish", 800.0, 1)),
                subtotal = 800.0,
                taxAmount = 0.0,
                totalAmount = 800.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 10 * dayMs
            )
        )

        val trend = AcropinOwnerViewModel.buildWeeklyRevenueTrend(sampleOrders, nowMillis = now)

        assertEquals(7, trend.days.size)
        assertEquals("Today", trend.days.last().shortDayLabel)
        assertTrue(trend.days.last().isToday)
        assertEquals(500.0, trend.days.last().settledRevenue, 0.01)
        assertEquals(300.0, trend.days.last().pendingRevenue, 0.01)
        assertEquals(2, trend.days.last().orderCount)
        assertEquals(1200.0, trend.days[3].settledRevenue, 0.01)
        assertEquals(1700.0, trend.totalSettledRevenue, 0.01)
        assertEquals(300.0, trend.totalPendingRevenue, 0.01)
        assertEquals(1200.0, trend.peakDayRevenue, 0.01)
        assertEquals(1700.0 / 7.0, trend.dailyAverageRevenue, 0.01)
        assertEquals(3, trend.totalOrdersCount)
    }

    @Test
    fun `HomeScreen renders green weekly revenue trend in hero position with orders and allows selecting any day`() {
        val repository = AcropinRepository()
        val viewModel = AcropinOwnerViewModel(repository)

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                HomeScreen(viewModel = viewModel, darkTheme = false)
            }
        }
        composeTestRule.waitForIdle()

        // Placed directly in the top hero area without needing to scroll past Today at a glance
        composeTestRule.onNodeWithTag("revenue_orders_heading")
            .assertIsDisplayed()
            .assertTextContains("Revenue & Orders")
        composeTestRule.onNodeWithTag("weekly_revenue_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("daily_revenue_title")
            .assertIsDisplayed()
            .assertTextContains("Daily Revenue")
        composeTestRule.onNodeWithTag("weekly_revenue_total", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_orders_total")
            .assertIsDisplayed()
            .assertTextContains("orders", substring = true)
        composeTestRule.onNodeWithTag("weekly_revenue_chart_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_selected_detail")
            .assertTextContains("Today", substring = true)
            .assertTextContains("order", substring = true)

        // Removed header strings and 7D Live chip must not appear
        composeTestRule.onNodeWithText("REVENUE & ORDERS · PAST 7 DAYS").assertDoesNotExist()
        composeTestRule.onNodeWithText("Daily Revenue Trend").assertDoesNotExist()
        composeTestRule.onNodeWithText("7D Live").assertDoesNotExist()

        // Tap day 0 (6 days ago) and verify selected readout switches to that day's revenue & order count
        composeTestRule.onNodeWithTag("weekly_revenue_day_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("weekly_revenue_selected_detail")
            .assertTextContains("1722", substring = true)
            .assertTextContains("order", substring = true)
    }

    @Test
    fun `WeeklyRevenueTrendCard renders empty state when all 7 days have zero revenue`() {
        val emptyTrend = WeeklyRevenueTrendUi(
            days = (0..6).map { idx ->
                DailyRevenuePoint(
                    dayStartMillis = idx * 86_400_000L,
                    shortDayLabel = if (idx == 6) "Today" else "Day$idx",
                    fullDateLabel = "Day $idx",
                    settledRevenue = 0.0,
                    pendingRevenue = 0.0,
                    orderCount = 0,
                    isToday = idx == 6
                )
            },
            totalSettledRevenue = 0.0,
            totalPendingRevenue = 0.0,
            dailyAverageRevenue = 0.0,
            peakDayRevenue = 0.0,
            totalOrdersCount = 0
        )

        composeTestRule.setContent {
            AcropinTheme(darkTheme = true) {
                WeeklyRevenueTrendCard(
                    trend = emptyTrend,
                    currencySymbol = "₹",
                    darkTheme = true
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("weekly_revenue_empty_state").assertIsDisplayed()
    }

    @Test
    fun `buildTodayRevenueTrend and buildThirtyDayRevenueTrend bucket orders across 6 slots`() {
        val now = 1_763_640_000_000L
        val dayMs = 86_400_000L
        val orders = listOf(
            Order(
                id = "NOW-1",
                tableNumber = "Table 1",
                customerName = "A",
                items = listOf(OrderItem("m1", "Dish", 640.0, 1)),
                subtotal = 640.0,
                taxAmount = 0.0,
                totalAmount = 640.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.UPI_VERIFIED,
                paymentMethod = PaymentMethod.UPI_DIRECT,
                createdAt = now - 5 * 60_000L
            ),
            Order(
                id = "DAYS-15",
                tableNumber = "Table 2",
                customerName = "B",
                items = listOf(OrderItem("m1", "Dish", 2100.0, 1)),
                subtotal = 2100.0,
                taxAmount = 0.0,
                totalAmount = 2100.0,
                status = OrderStatus.COMPLETED,
                paymentState = PaymentState.CASH_PAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = now - 15 * dayMs
            ),
            Order(
                id = "CANCELLED-15",
                tableNumber = "Table 3",
                customerName = "C",
                items = listOf(OrderItem("m1", "Dish", 999.0, 1)),
                subtotal = 999.0,
                taxAmount = 0.0,
                totalAmount = 999.0,
                status = OrderStatus.CANCELLED,
                paymentState = PaymentState.CASH_PAID,
                paymentMethod = PaymentMethod.CASH,
                createdAt = now - 15 * dayMs
            )
        )

        val todayTrend = AcropinOwnerViewModel.buildTodayRevenueTrend(orders, nowMillis = now)
        assertEquals(6, todayTrend.days.size)
        assertEquals("Now", todayTrend.days.last().shortDayLabel)
        assertEquals(640.0, todayTrend.totalSettledRevenue, 0.01)
        assertEquals(1, todayTrend.totalOrdersCount)

        val thirtyDayTrend = AcropinOwnerViewModel.buildThirtyDayRevenueTrend(orders, nowMillis = now)
        assertEquals(6, thirtyDayTrend.days.size)
        assertEquals("Recent", thirtyDayTrend.days.last().shortDayLabel)
        assertEquals(2740.0, thirtyDayTrend.totalSettledRevenue, 0.01)
        assertEquals(2, thirtyDayTrend.totalOrdersCount)
    }

    @Test
    fun `HomeScreen switches smoothly between Today 7D and 30D revenue ranges`() {
        val repository = AcropinRepository()
        val viewModel = AcropinOwnerViewModel(repository)

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                HomeScreen(viewModel = viewModel, darkTheme = false)
            }
        }
        composeTestRule.waitForIdle()

        // Default 7D state
        composeTestRule.onNodeWithText("7-Day Revenue Trajectory").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_day_6").assertIsDisplayed()

        // Switch to 30D
        composeTestRule.onNodeWithTag("revenue_range_30d").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("30-Day Revenue Trajectory").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_day_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_selected_detail")
            .assertTextContains("order", substring = true)

        // Switch to Today
        composeTestRule.onNodeWithTag("revenue_range_today").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Today's Revenue Trajectory").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_selected_detail")
            .assertTextContains("Today", substring = true)

        // Switch back to 7D
        composeTestRule.onNodeWithTag("revenue_range_7d").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("7-Day Revenue Trajectory").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_day_6").assertIsDisplayed()
    }

    @Test
    fun `WeeklyRevenueTrendCard shows shimmer skeleton while loading and reveals revenue and order counts after load`() {
        val sampleTrend = AcropinOwnerViewModel.buildWeeklyRevenueTrend(AcropinRepository().orders.value)
        var loading by mutableStateOf(true)

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                WeeklyRevenueTrendCard(
                    trend = sampleTrend,
                    currencySymbol = "₹",
                    darkTheme = false,
                    isLoading = loading
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(60)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("daily_revenue_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_loading_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("daily_revenue_settled_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("daily_revenue_orders_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("daily_revenue_detail_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("daily_revenue_chart_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_total", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("weekly_revenue_orders_total").assertDoesNotExist()

        loading = false
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("weekly_revenue_loading_skeleton").assertDoesNotExist()
        composeTestRule.onNodeWithTag("weekly_revenue_total", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_orders_total").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_chart_canvas").assertIsDisplayed()
    }

    @Test
    fun `HomeScreen and OrdersScreen display daily revenue and order count shimmers while orders fetch is pending`() {
        val gate = CompletableDeferred<Unit>()
        val gatedApi = object : AcropinApiService {
            override suspend fun getCustomerOriginOrders(token: String, slug: String): retrofit2.Response<com.acropin.owner.data.remote.OriginOrderPage> =
                retrofit2.Response.success(com.acropin.owner.data.remote.OriginOrderPage(emptyList()))
            override suspend fun updateCustomerOriginOrder(token: String, id: String, request: Map<String, String>): retrofit2.Response<com.acropin.owner.data.remote.OriginOrderResponse> =
                throw UnsupportedOperationException("Origin status not configured for this fixture")
            override suspend fun updateCustomerMenuAvailability(token: String, businessSlug: String, itemId: String, request: Map<String, Boolean>): retrofit2.Response<okhttp3.ResponseBody> =
                retrofit2.Response.success(null)
            override suspend fun getOrders(token: String, tenantId: String): Response<List<Order>> {
                gate.await()
                return Response.error(501, "".toResponseBody(null))
            }
            override suspend fun updateOrderStatus(token: String, tenantId: String, orderId: String, request: StatusUpdateRequest) =
                Response.error<Order>(501, "".toResponseBody(null))
            override suspend fun recordCashPayment(token: String, tenantId: String, orderId: String, request: CashPaymentRequest) =
                Response.error<Order>(501, "".toResponseBody(null))
            override suspend fun getMenu(token: String, tenantId: String) = Response.success(emptyList<MenuItem>())
            override suspend fun saveMenuItem(token: String, tenantId: String, item: MenuItem) = Response.success(item)
            override suspend fun toggleItemAvailability(token: String, tenantId: String, itemId: String, request: AvailabilityRequest) =
                Response.error<MenuItem>(501, "".toResponseBody(null))
            override suspend fun deleteMenuItem(token: String, tenantId: String, itemId: String) = Response.success(Unit)
            override suspend fun getTables(token: String, tenantId: String) = Response.success(emptyList<DiningTable>())
            override suspend fun saveTable(token: String, tenantId: String, table: DiningTable) = Response.success(table)
            override suspend fun getSettings(token: String, tenantId: String) = Response.success(RestaurantSettings())
            override suspend fun updateSettings(token: String, tenantId: String, settings: RestaurantSettings) = Response.success(settings)
            override suspend fun getBusinessProfile(slug: String) =
                Response.error<BusinessDetailEnvelope>(501, "".toResponseBody(null))
            override suspend fun updateBusinessBranding(token: String, slug: String, request: BrandingUpdateRequest) =
                Response.error<BrandingUpdateResponse>(501, "".toResponseBody(null))
            override suspend fun patchCustomerOrderStatus(token: String, orderId: String, request: StatusUpdateRequest) =
                Response.error<Order>(501, "".toResponseBody(null))
            override suspend fun rotateTableToken(token: String, tenantId: String, tableNumber: String) =
                Response.error<RotateTableTokenResponse>(501, "".toResponseBody(null))
            override suspend fun syncCashfreeKyc(token: String, tenantId: String, request: CashfreeKycRequest) =
                Response.error<CashfreeKycResponse>(501, "".toResponseBody(null))
            override suspend fun verifyCashfreeIntegration(token: String, tenantId: String) =
                Response.error<CashfreeVerifyResponse>(501, "".toResponseBody(null))
            override suspend fun getBusinessDiscounts(token: String, tenantId: String, slug: String) =
                Response.error<com.acropin.owner.data.remote.BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
            override suspend fun updateBusinessDiscounts(
                token: String,
                tenantId: String,
                slug: String,
                request: com.acropin.owner.data.remote.UpdateBusinessDiscountsRequestDto
            ) = Response.error<com.acropin.owner.data.remote.BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
            override suspend fun issueApprovalToken(
                token: String,
                tenantId: String,
                request: com.acropin.owner.data.remote.ApprovalTokenRequestDto
            ) = Response.error<com.acropin.owner.data.remote.ApprovalTokenResponseDto>(501, "".toResponseBody(null))
        }
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = gatedApi))
        var showOrders by mutableStateOf(false)

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                if (showOrders) {
                    OrdersScreen(viewModel = viewModel)
                } else {
                    HomeScreen(viewModel = viewModel, darkTheme = false)
                }
            }
        }
        composeTestRule.waitForIdle()

        // Trigger a live fetch that stays pending behind gate
        viewModel.refreshOrders()
        composeTestRule.waitUntil(timeoutMillis = 3_000) { viewModel.isLoading.value }
        composeTestRule.mainClock.advanceTimeBy(80)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("weekly_revenue_loading_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("daily_revenue_orders_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("attention_section_header"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("attention_count_skeleton", useUnmergedTree = true).assertIsDisplayed()

        // Switch to OrdersScreen while still fetching -> order count shimmers instead of showing stale count
        showOrders = true
        composeTestRule.mainClock.advanceTimeBy(80)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("orders_total_count_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("orders_total_count_pill").assertDoesNotExist()

        // Complete the fetch -> live order count pill restores
        gate.complete(Unit)
        composeTestRule.waitUntil(timeoutMillis = 3_000) { !viewModel.isLoading.value }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("orders_total_count_skeleton").assertDoesNotExist()
        composeTestRule.onNodeWithTag("orders_total_count_pill", useUnmergedTree = true).assertIsDisplayed()
    }
}
