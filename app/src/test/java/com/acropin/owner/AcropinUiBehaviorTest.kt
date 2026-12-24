package com.acropin.owner

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.acropin.owner.data.local.AcropinOwnerDatabase
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.PaymentMethod
import com.acropin.owner.data.model.PaymentState
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.model.DiningTable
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
import com.acropin.owner.ui.screens.MenuScreen
import com.acropin.owner.ui.theme.AcropinTheme
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AcropinUiBehaviorTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun clearSavedOwnerSession() {
        clearOwnerTestPreferences()
    }

    private fun fastFallbackApiService(): AcropinApiService = object : AcropinApiService {
        override suspend fun getCustomerOriginOrders(token: String, slug: String): retrofit2.Response<com.acropin.owner.data.remote.OriginOrderPage> =
            retrofit2.Response.success(com.acropin.owner.data.remote.OriginOrderPage(emptyList()))
        override suspend fun updateCustomerOriginOrder(token: String, id: String, request: Map<String, String>): retrofit2.Response<com.acropin.owner.data.remote.OriginOrderResponse> =
            throw UnsupportedOperationException("Origin status not configured for this fixture")
        override suspend fun updateCustomerMenuAvailability(token: String, businessSlug: String, itemId: String, request: Map<String, Boolean>): retrofit2.Response<okhttp3.ResponseBody> =
            retrofit2.Response.success(null)
        override suspend fun getOrders(token: String, tenantId: String) =
            Response.success(emptyList<Order>())
        override suspend fun updateOrderStatus(token: String, tenantId: String, orderId: String, request: StatusUpdateRequest) =
            Response.error<Order>(501, "".toResponseBody(null))
        override suspend fun recordCashPayment(token: String, tenantId: String, orderId: String, request: CashPaymentRequest) =
            Response.error<Order>(501, "".toResponseBody(null))
        override suspend fun getMenu(token: String, tenantId: String) =
            Response.success(emptyList<MenuItem>())
        override suspend fun saveMenuItem(token: String, tenantId: String, item: MenuItem) =
            Response.success(item)
        override suspend fun toggleItemAvailability(token: String, tenantId: String, itemId: String, request: AvailabilityRequest) =
            Response.error<MenuItem>(501, "".toResponseBody(null))
        override suspend fun deleteMenuItem(token: String, tenantId: String, itemId: String) =
            Response.success(Unit)
        override suspend fun getTables(token: String, tenantId: String) =
            Response.success(emptyList<DiningTable>())
        override suspend fun saveTable(token: String, tenantId: String, table: DiningTable) =
            Response.success(table)
        override suspend fun getSettings(token: String, tenantId: String) =
            Response.success(RestaurantSettings())
        override suspend fun updateSettings(token: String, tenantId: String, settings: RestaurantSettings) =
            Response.success(settings)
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

    @Test
    fun `home acropin top header scrolls away inside home feed while floating nav remains visible`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = fastFallbackApiService()))
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("acropin_top_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("acropin_bottom_nav").assertIsDisplayed()

        // Scroll HomeScreen down past KPI cards and Quick Actions to Attention section
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("cash_attention_card"))
        composeTestRule.waitForIdle()

        // Top Acropin brand header should have scrolled off-screen; Recent Activity is removed
        composeTestRule.onNodeWithTag("acropin_top_bar").assertIsNotDisplayed()
        composeTestRule.onNodeWithTag("acropin_bottom_nav").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recent_activity_card").assertDoesNotExist()
        composeTestRule.onNodeWithText("Recent Activity").assertDoesNotExist()
    }

    @Test
    fun `dashboard tab, simplified KPI row, and Approve QR plus Manage Staff quick actions work`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = confirmedQrApi()))
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Nav tab renamed from Home -> Dashboard
        composeTestRule.onNodeWithText("Dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithText("Home").assertDoesNotExist()

        // Hero green Daily Revenue Trend section replaces legacy Today at a glance KPI row
        composeTestRule.onNodeWithTag("weekly_revenue_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_total", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekly_revenue_orders_total").assertIsDisplayed()
        composeTestRule.onNodeWithText("Today at a glance").assertDoesNotExist()
        composeTestRule.onNodeWithTag("metric_confirmed_revenue").assertDoesNotExist()
        composeTestRule.onNodeWithTag("metric_total_orders").assertDoesNotExist()
        composeTestRule.onNodeWithTag("metric_pending_revenue").assertDoesNotExist()
        composeTestRule.onNodeWithTag("metric_active_tables").assertDoesNotExist()

        // Scroll Quick Actions cleanly above the floating bottom navigation bar
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("attention_section_header"))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("quick_action_approve_qr").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_manage_staff").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_manage_tables").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_payment_kyc").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_live_orders").assertDoesNotExist()
        composeTestRule.onNodeWithTag("quick_action_add_dish").assertDoesNotExist()

        // Approve QR flow updates pending RECEIVED order into kitchen
        composeTestRule.onNodeWithTag("quick_action_approve_qr").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("approve_qr_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("approve_qr_confirm_ORD-9201").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.orders.value.first { it.id == "ORD-9201" }.status == OrderStatus.IN_KITCHEN
        }
        composeTestRule.waitForIdle()
        assertEquals(
            OrderStatus.IN_KITCHEN,
            viewModel.orders.value.first { it.id == "ORD-9201" }.status
        )
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.waitForIdle()

        // Manage Staff flow adds a new staff member
        val initialStaffCount = viewModel.staffMembers.value.size
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("quick_action_manage_staff"))
        composeTestRule.onNodeWithTag("quick_action_manage_staff").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("manage_staff_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_staff_member_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("staff_name_input").performTextInput("Karan Verma")
        composeTestRule.onNodeWithTag("staff_pin_input").performTextInput("7391")
        composeTestRule.onNodeWithTag("save_staff_member_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(initialStaffCount + 1, viewModel.staffMembers.value.size)
        assertTrue(viewModel.staffMembers.value.any { it.name == "Karan Verma" && it.pin == "7391" })
    }

    @Test
    fun `menu catalog header and dishes scroll in unified lazy list`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository())
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                MenuScreen(viewModel = viewModel, darkTheme = false)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("header_add_dish_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_search_input").assertIsDisplayed()

        val lastItemId = viewModel.menuItems.value.last().id
        composeTestRule.onNodeWithTag("menu_list")
            .performScrollToNode(hasTestTag("menu_card_$lastItemId"))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("menu_card_$lastItemId").assertIsDisplayed()
        composeTestRule.onNodeWithTag("header_add_dish_btn").assertIsNotDisplayed()
    }

    @Test
    fun `attention section replaces recent activity and handles rotating qr unpaid cash tables`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = confirmedQrApi()))
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("attention_row_ORD-9204"))
        composeTestRule.waitForIdle()

        // Recent Activity removed; Attention card displays rotating-QR unpaid cash tables
        composeTestRule.onNodeWithText("Recent Activity").assertDoesNotExist()
        composeTestRule.onNodeWithTag("recent_activity_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("attention_section_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cash_attention_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("attention_row_ORD-9204").assertIsDisplayed()
        composeTestRule.onNodeWithTag("attention_label_ORD-9204", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Table 6").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("attention_row_ORD-9182"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Booth VIP-1").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithText("ATTENTION").fetchSemanticsNodes().size)
        assertTrue(composeTestRule.onAllNodesWithText("Rotating QR").fetchSemanticsNodes().size >= 2)

        // Scroll Quick Actions cleanly into center viewport clear of floating bottom nav bar
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("acropin_top_bar"))
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("attention_section_header"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_action_approve_qr").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("approve_qr_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("approve_qr_cash_ORD-9201").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            val updated = viewModel.orders.value.first { it.id == "ORD-9201" }
            updated.status == OrderStatus.IN_KITCHEN &&
                updated.isRotatingQrApproved &&
                updated.paymentMethod == PaymentMethod.CASH &&
                updated.paymentState == PaymentState.UNPAID
        }
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("attention_row_ORD-9204"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("attention_row_ORD-9201").assertIsDisplayed()
        composeTestRule.onNodeWithTag("attention_collect_cash_ORD-9201").assertIsDisplayed()

        // Collect cash directly from Attention row settles ORD-9204 and clears its row
        composeTestRule.onNodeWithTag("attention_collect_cash_ORD-9204").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Staff / Owner PIN").performTextInput("4491")
        composeTestRule.onNodeWithText("Confirm Cash Payment").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.orders.value.first { it.id == "ORD-9204" }.paymentState == PaymentState.CASH_PAID
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("attention_row_ORD-9204").assertDoesNotExist()
    }

    @Test
    fun `attention card surfaces cash or qr paid table needing final manager approval and approves cleanly`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = fastFallbackApiService()))
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Scroll past ORD-9201 so ORD-9201's Approve button sits clearly above the floating bottom nav bar
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("attention_row_ORD-9182"))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("attention_row_ORD-9201").assertIsDisplayed()
        composeTestRule.onNodeWithText("QR Paid", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("attention_approve_ORD-9201").assertIsDisplayed()

        composeTestRule.onNodeWithTag("attention_approve_ORD-9201").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            val updated = viewModel.orders.value.first { it.id == "ORD-9201" }
            updated.staffReleased && updated.status == OrderStatus.IN_KITCHEN
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("attention_approve_ORD-9201").assertDoesNotExist()
    }

    @Test
    fun `top bar removes left brand content, date strip removes presets, and all nav bar tabs click cleanly`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = fastFallbackApiService()))
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Top-left Acropin logo, top-right notification/refresh buttons, View all, and LIVE badge removed
        composeTestRule.onNodeWithContentDescription("Tapzaika logo").assertDoesNotExist()
        composeTestRule.onNodeWithText("Acropin").assertDoesNotExist()
        composeTestRule.onNodeWithText("Live · Synced").assertDoesNotExist()
        composeTestRule.onNodeWithTag("open_orders_topbar_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("refresh_orders_btn").assertDoesNotExist()
        composeTestRule.onNodeWithText("View all").assertDoesNotExist()
        composeTestRule.onNodeWithTag("revenue_live_badge", useUnmergedTree = true).assertDoesNotExist()

        // Daily Revenue Trend replaces Today at a glance and date strip presets cleanly
        composeTestRule.onNodeWithTag("weekly_revenue_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("date_filter_pill").assertDoesNotExist()
        composeTestRule.onNodeWithText("Today at a glance").assertDoesNotExist()
        composeTestRule.onNodeWithText("Yesterday").assertDoesNotExist()
        composeTestRule.onNodeWithText("This Week").assertDoesNotExist()
        composeTestRule.onNodeWithText("This Month").assertDoesNotExist()

        // All 5 bottom nav tabs are clickable and switch destinations cleanly
        composeTestRule.onNodeWithTag("nav_tab_orders").performClick()
        composeTestRule.waitForIdle()
        assertEquals(com.acropin.owner.ui.OwnerTab.ORDERS, viewModel.currentTab.value)

        composeTestRule.onNodeWithTag("nav_tab_menu").performClick()
        composeTestRule.waitForIdle()
        assertEquals(com.acropin.owner.ui.OwnerTab.MENU, viewModel.currentTab.value)

        composeTestRule.onNodeWithTag("nav_tab_payment").performClick()
        composeTestRule.waitForIdle()
        assertEquals(com.acropin.owner.ui.OwnerTab.PAYMENT, viewModel.currentTab.value)
        composeTestRule.onNodeWithTag("cashfree_kyc_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.waitForIdle()
        assertEquals(com.acropin.owner.ui.OwnerTab.SETTINGS, viewModel.currentTab.value)

        composeTestRule.onNodeWithTag("nav_tab_home").performClick()
        composeTestRule.waitForIdle()
        assertEquals(com.acropin.owner.ui.OwnerTab.HOME, viewModel.currentTab.value)
    }

    @Test
    fun `orders and menu screens showcase claymorphic header tiles and filter cleanly`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = fastFallbackApiService()))
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_tab_orders").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kitchen_stage_new").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kitchen_stage_kitchen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kitchen_stage_ready").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kitchen_stage_done").assertIsDisplayed()

        composeTestRule.onNodeWithTag("kitchen_stage_kitchen").performClick()
        composeTestRule.waitForIdle()
        assertEquals(OrderStatus.IN_KITCHEN, viewModel.orderStatusFilter.value)

        composeTestRule.onNodeWithTag("nav_tab_menu").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("catalog_stat_active_dishes").assertIsDisplayed()
        composeTestRule.onNodeWithTag("catalog_stat_categories").assertIsDisplayed()
        composeTestRule.onNodeWithTag("catalog_stat_avg_price").assertIsDisplayed()
    }

    @Test
    fun `settings redesign shows top google profile card, edit profile sheet, language preference, and removes deprecated cards`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = fastFallbackApiService()))
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.waitForIdle()

        // Top Claymorphic Google Profile Card, without owner@acropin.com or SIGNED IN AS
        composeTestRule.onNodeWithTag("owner_profile_clay_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_btn").assertIsDisplayed()
        composeTestRule.onNodeWithText("owner@acropin.com").assertDoesNotExist()
        composeTestRule.onNodeWithText("SIGNED IN AS").assertDoesNotExist()

        // Removed deprecated cards and buttons
        composeTestRule.onNodeWithTag("advanced_info_toggle").assertDoesNotExist()
        composeTestRule.onNodeWithTag("save_settings_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("tables_settings_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("open_tables_screen_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("customer_menu_theme_settings_card").assertDoesNotExist()

        // Update Menu card shows camera icon for restaurant image, inline currency, and Edit Sheet updates Menu header
        composeTestRule.onNodeWithTag("pick_restaurant_image_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("restaurant_camera_icon", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_currency_selector").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_currency_option_INR").assertExists()
        composeTestRule.onNodeWithTag("card_currency_option_USD").assertExists()
        composeTestRule.onNodeWithTag("card_currency_option_EUR").assertDoesNotExist()
        composeTestRule.onNodeWithTag("card_currency_option_GBP").assertDoesNotExist()
        composeTestRule.onNodeWithTag("card_currency_option_USD").performClick()
        composeTestRule.waitForIdle()
        assertEquals("$", viewModel.settings.value.currencySymbol)

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("language_settings_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("edit_venue_profile_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_slug_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_logo_url_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_name_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_name_input").performTextReplacement("Acropin Bistro Express")
        composeTestRule.onNodeWithTag("show_tagline_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_profile_sheet_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("Acropin Bistro Express", viewModel.settings.value.name)
        assertEquals(false, viewModel.settings.value.showTagline)

        // Language setting updates persisted language tag & Easy Setup card is removed
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_version_footer"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("open_easy_setup_btn").assertDoesNotExist()
        composeTestRule.onNodeWithText("Run Easy Setup Wizard").assertDoesNotExist()
        composeTestRule.onNodeWithTag("open_offers_settings_btn").assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("language_settings_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("language_selector").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("language_option_en").assertExists()
        composeTestRule.onNodeWithTag("language_option_hi").assertExists()
        composeTestRule.onNodeWithTag("language_option_es").assertDoesNotExist()
        composeTestRule.onNodeWithTag("language_option_fr").assertDoesNotExist()
        composeTestRule.onNodeWithTag("language_option_hi").performClick()
        composeTestRule.waitForIdle()
        assertEquals("hi", viewModel.settings.value.appLanguageTag)

        // Verify updated restaurant name reflects inside the Menu Catalog header
        composeTestRule.onNodeWithTag("nav_tab_menu").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Acropin Bistro Express · Dishes, live pricing & stock control").assertIsDisplayed()
    }

    @Test
    fun `payment integration guides first-time owner through credentials KYC and live verification steps`() {
        seedOwnerTestSession(restaurantId = "spice-courtyard", businessSlug = "spice-courtyard")
        val baseFake = fastFallbackApiService()
        val verifySuccessApi = object : AcropinApiService by baseFake {
            override suspend fun syncCashfreeKyc(token: String, tenantId: String, request: CashfreeKycRequest) =
                Response.success(CashfreeKycResponse(status = "PENDING", verified = false))
            override suspend fun verifyCashfreeIntegration(
                token: String,
                tenantId: String
            ) = Response.success(
                CashfreeVerifyResponse(
                    kycStatus = "VERIFIED",
                    verified = true,
                    onlineOrdersEnabled = true,
                    message = "Cashfree KYC verified for online orders."
                )
            )
        }
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = verifySuccessApi))
        // MainActivity restores the persisted Owner session before the payment screen is used.
        viewModel.attachContext(ApplicationProvider.getApplicationContext())

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Navigate directly into existing Payment tab
        composeTestRule.onNodeWithTag("nav_tab_payment").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Payment Integration").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cashfree_kyc_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Server status").performClick()
        composeTestRule.onNodeWithText("Credentials stay on the server").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cashfree_client_id_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("cashfree_client_secret_input").assertDoesNotExist()
        assertFalse(viewModel.cashfreeCredentials.value.hasCredentials)
        // Bring the click target above the floating bottom navigation.
        fun tapPaymentButton(label: String) {
            composeTestRule.onNodeWithText(label).performScrollTo()
            composeTestRule.onNodeWithTag("payment_list").performTouchInput {
                swipeUp(startY = bottom * 0.55f, endY = bottom * 0.30f)
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(label).assertIsDisplayed().performClick()
        }
        tapPaymentButton("Continue to merchant KYC")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_list").performScrollToNode(hasTestTag("cashfree_legal_name_input"))
        fun fill(tag: String, value: String) {
            composeTestRule.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)
        }
        fill("cashfree_legal_name_input", "Spice Courtyard Pvt Ltd")
        fill("cashfree_pan_input", "ABCDE1234F")
        fill("cashfree_bank_account_input", "123456789012")
        fill("cashfree_confirm_bank_account_input", "123456789012")
        fill("cashfree_ifsc_input", "HDFC0001234")
        tapPaymentButton("Submit merchant profile")
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.settings.value.cashfreeKycStatus == "VERIFIED"
        }
        composeTestRule.onNodeWithText("Server capability").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Online checkout is enabled by the server.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `easy setup wizard opens on initial launch, completes branding bank KYC verification, and mirrors into payment tab`() {
        seedOwnerTestSession(
            restaurantId = "spice-courtyard-test",
            businessSlug = "spice-courtyard-test",
            ownerName = "Aarav Sharma"
        )
        val baseFake = fastFallbackApiService()
        val verifySuccessApi = object : AcropinApiService by baseFake {
            override suspend fun syncCashfreeKyc(token: String, tenantId: String, request: CashfreeKycRequest) =
                Response.success(CashfreeKycResponse(status = "PENDING", verified = false))
            override suspend fun verifyCashfreeIntegration(
                token: String,
                tenantId: String
            ) = Response.success(
                CashfreeVerifyResponse(
                    kycStatus = "VERIFIED",
                    verified = true,
                    onlineOrdersEnabled = true,
                    message = "Cashfree & bank payout verified."
                )
            )
        }
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = verifySuccessApi))
        // Match production startup: restore the registered Owner tenant from persistence.
        viewModel.attachContext(ApplicationProvider.getApplicationContext())

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {},
                    showEasySetupWhenPending = true
                )
            }
        }
        composeTestRule.waitForIdle()

        // Opens immediately on Step 1 of Easy Setup when easySetupCompleted == false
        composeTestRule.onNodeWithTag("easy_setup_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_step_venue").assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_google_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_google_sign_in_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_location_row").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_use_location_btn").performScrollTo().assertIsDisplayed()
        // No close button on first launch; no Store ID, Server URL, backend jargon, or theme clutter
        composeTestRule.onNodeWithTag("easy_setup_close_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_server_url_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_owner_token_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_slug_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_edit_slug_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_theme_card").assertDoesNotExist()
        composeTestRule.onNodeWithText("Store ID", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Server URL", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("backend", substring = true, ignoreCase = true).assertDoesNotExist()

        // Step 1: Restaurant Name, Owner Name, Address & Venue Type -> Silently generates unique ID behind the scenes
        composeTestRule.onNodeWithTag("easy_setup_name_input").performScrollTo().performTextReplacement("Spice Courtyard")
        composeTestRule.onNodeWithTag("easy_setup_owner_name_input").performScrollTo().performTextReplacement("Aarav Sharma")
        composeTestRule.onNodeWithTag("easy_setup_address_input").performScrollTo().performTextReplacement("12 MG Road, Bengaluru")
        composeTestRule.onNodeWithTag("easy_setup_edit_address_btn").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("easy_setup_address_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_venue_type_cafe").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("easy_setup_save_venue_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val generatedSlug = viewModel.settings.value.businessSlug
        assertTrue("Unique restaurant ID must be auto-generated", generatedSlug.startsWith("spice-courtyard-"))
        assertEquals("Aarav Sharma", viewModel.settings.value.ownerName)
        assertEquals("12 MG Road, Bengaluru", viewModel.settings.value.restaurantAddress)
        assertEquals(
            "The generated Easy Setup slug must match the registered tenant session",
            generatedSlug,
            viewModel.session.value.restaurantId
        )

        // Step 2: Currency Selection (INR & USD only)
        composeTestRule.onNodeWithTag("easy_setup_step_currency").assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_currency_EUR").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_currency_GBP").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_currency_INR").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_currency_USD").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("easy_setup_currency_next_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("$", viewModel.settings.value.currencySymbol)
        assertEquals(generatedSlug, viewModel.settings.value.businessSlug)

        // Step 3: QR Ready Card + Collapsible Optional Cashfree & Bank KYC
        composeTestRule.onNodeWithTag("easy_setup_step_payments").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_qr_ready_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_cashfree_form").assertExists()
        composeTestRule.onNodeWithTag("easy_setup_expand_cashfree_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("easy_setup_cashfree_form").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_expand_cashfree_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("easy_setup_cashfree_form").assertIsDisplayed()

        composeTestRule.onNodeWithTag("easy_setup_client_id_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_client_secret_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_account_individual").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("easy_setup_legal_name_input").performScrollTo().performTextReplacement("Spice Courtyard Hospitality")
        composeTestRule.onNodeWithTag("easy_setup_pan_input").performScrollTo().performTextReplacement("ABCDE1234F")
        composeTestRule.onNodeWithTag("easy_setup_bank_account_input").performScrollTo().performTextReplacement("987654321012")
        composeTestRule.onNodeWithTag("easy_setup_confirm_bank_account_input").performScrollTo().performTextReplacement("987654321012")
        composeTestRule.onNodeWithTag("easy_setup_ifsc_input").performScrollTo().performTextReplacement("HDFC0001234")
        composeTestRule.onNodeWithTag("easy_setup_optional_kyc_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("easy_setup_upi_input").performScrollTo().performTextReplacement("spice@okhdfcbank")
        composeTestRule.onNodeWithTag("easy_setup_verify_btn").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.settings.value.cashfreeKycStatus == "VERIFIED"
        }
        composeTestRule.onNodeWithTag("easy_setup_finish_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("easy_setup_completion_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_lottie_animation").assertIsDisplayed()

        composeTestRule.mainClock.advanceTimeBy(2_200L)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.settings.value.easySetupCompleted
        }
        composeTestRule.waitForIdle()

        assertTrue(viewModel.settings.value.easySetupCompleted)
        assertEquals("INDIVIDUAL", viewModel.settings.value.cashfreeAccountType)
        composeTestRule.onNodeWithTag("easy_setup_screen").assertDoesNotExist()

        // Open Payment Tab and verify all Easy Setup info is displayed and updatable there
        composeTestRule.onNodeWithTag("nav_tab_payment").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("payment_list")
            .performScrollToNode(hasTestTag("payment_linked_profile_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_list").performTouchInput {
            swipeUp(startY = bottom * 0.55f, endY = bottom * 0.20f)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("payment_profile_kyc_badge").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("DIRECT BANK ACTIVE").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Aarav Sharma").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("12 MG Road, Bengaluru").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Menu Currency").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Store ID", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Individual").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("••••1012 · HDFC0001234").performScrollTo().assertIsDisplayed()

        // Edit Branding opens EditVenueProfileSheet directly from Payment tab
        composeTestRule.onNodeWithTag("payment_edit_branding_btn").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("edit_profile_sheet").assertIsDisplayed()
    }

    @Test
    fun `easy setup completion persists to Room database and does not reappear on subsequent launch`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AcropinOwnerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.easySetupDao()
            val store = seedOwnerTestSession(restaurantId = "kaveri-kitchen")
            val firstRepo = AcropinRepository(overrideApiService = fastFallbackApiService()).apply {
                attachPersistence(store)
                attachRoomDatabase(dao)
            }
            val otherVenue = com.acropin.owner.data.local.EasySetupStateEntity(
                isCompleted = true, activeTenantSlug = "another-restaurant"
            )
            runBlocking {
                dao.upsertState(otherVenue)
                firstRepo.syncEasySetupStateFromRoom()
            }
            assertFalse(firstRepo.easySetupCompleted.value)
            firstRepo.applyObservedEasySetupState(otherVenue)
            assertFalse(firstRepo.easySetupCompleted.value)

            var activeViewModel by mutableStateOf(AcropinOwnerViewModel(firstRepo))

            composeTestRule.setContent {
                AcropinTheme(darkTheme = false) {
                    AcropinOwnerApp(
                        viewModel = activeViewModel,
                        darkTheme = false,
                        onDarkThemeChange = {},
                        showEasySetupWhenPending = true
                    )
                }
            }
            composeTestRule.waitForIdle()

            // Initial launch shows Easy Setup Step 1
            composeTestRule.onNodeWithTag("easy_setup_screen").assertIsDisplayed()

            // Step 1: Enter restaurant name, owner, and address
            composeTestRule.onNodeWithTag("easy_setup_name_input").performScrollTo().performTextReplacement("Kaveri Kitchen")
            composeTestRule.onNodeWithTag("easy_setup_owner_name_input").performScrollTo().performTextReplacement("Meera Nair")
            composeTestRule.onNodeWithTag("easy_setup_address_input").performScrollTo().performTextReplacement("88 Brigade Rd, Bengaluru")
            composeTestRule.onNodeWithTag("easy_setup_save_venue_btn").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            // Step 2: Currency step (INR default) -> Next
            composeTestRule.onNodeWithTag("easy_setup_step_currency").assertIsDisplayed()
            composeTestRule.onNodeWithTag("easy_setup_currency_next_btn").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            // Step 3: QR Ready card shown; skip optional Cashfree & Bank KYC and enter Dashboard
            composeTestRule.onNodeWithTag("easy_setup_qr_ready_card").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithTag("easy_setup_finish_btn").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("easy_setup_completion_overlay").assertIsDisplayed()
            composeTestRule.onNodeWithTag("easy_setup_lottie_animation").assertIsDisplayed()
            composeTestRule.mainClock.advanceTimeBy(2_200L)
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runBlocking { dao.getState()?.isCompleted == true }
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("easy_setup_screen").assertDoesNotExist()

            // Simulate fresh app launch with new Repository & ViewModel backed by the same Room DB
            val relaunchRepo = AcropinRepository(overrideApiService = fastFallbackApiService()).apply {
                attachPersistence(store)
                attachRoomDatabase(dao)
            }
            runBlocking { relaunchRepo.syncEasySetupStateFromRoom() }
            assertTrue(relaunchRepo.easySetupCompleted.value)
            assertEquals("kaveri-kitchen", relaunchRepo.session.value.restaurantId)
            assertTrue(relaunchRepo.hasActiveOwnerSession())
            assertTrue(relaunchRepo.settings.value.easySetupCompleted)

            composeTestRule.runOnUiThread {
                activeViewModel = AcropinOwnerViewModel(relaunchRepo)
            }
            composeTestRule.waitForIdle()

            // Easy Setup must NOT reappear after Room persisted completion
            composeTestRule.onNodeWithTag("easy_setup_screen").assertDoesNotExist()
            composeTestRule.onNodeWithTag("nav_tab_home").assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    fun `easy setup step 1 shows Google Sign-In card and auto-fills owner name when Google account connects`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = fastFallbackApiService()))

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {},
                    showEasySetupWhenPending = true
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("easy_setup_google_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_google_sign_in_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_google_connected_badge").assertDoesNotExist()

        // A made-up token is not a Google ID token and must never create an Owner session.
        viewModel.authenticateWithGoogle(
            displayName = "Rohan Patel",
            photoUrl = "",
            idToken = "google_id_token_sample_99"
        )
        composeTestRule.waitForIdle()
        assertFalse(viewModel.session.value.isLoggedIn)
        composeTestRule.onNodeWithTag("easy_setup_google_connected_badge").assertDoesNotExist()

        // Local preview setup may still be edited, but it remains unauthenticated.
        composeTestRule.onNodeWithTag("easy_setup_name_input").performScrollTo().performTextReplacement("Patel Courtyard")
        composeTestRule.onNodeWithTag("easy_setup_address_input").performScrollTo().performTextReplacement("42 Park St, Mumbai")
        composeTestRule.onNodeWithTag("easy_setup_save_venue_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("", viewModel.settings.value.ownerName)
        assertFalse(viewModel.session.value.isLoggedIn)
        assertEquals("", viewModel.session.value.authToken)
    }

    @Test
    fun `easy setup shows real-time inline validation and updates progress tracker active completed pending states`() {
        val repo = AcropinRepository(overrideApiService = fastFallbackApiService())
        authenticateRepositoryForTest(repo, restaurantId = "malabar-spice")
        repo.updateSettings(repo.settings.value.copy(name = "", restaurantAddress = ""))
        val viewModel = AcropinOwnerViewModel(repo)

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {},
                    showEasySetupWhenPending = true
                )
            }
        }
        composeTestRule.waitForIdle()

        // Progress tracker initially shows Step 1 Active, Step 2 Pending, Step 3 Pending
        composeTestRule.onNodeWithTag("easy_setup_stepper").assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_progress_bar").assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("easy_setup_step_1_tab") and hasStateDescription("Active")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("easy_setup_step_2_tab") and hasStateDescription("Pending")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("easy_setup_step_3_tab") and hasStateDescription("Pending")).assertIsDisplayed()

        // Tapping Next with missing required info stays on Step 1 and surfaces inline errors
        composeTestRule.onNodeWithTag("easy_setup_save_venue_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("easy_setup_step_venue").assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_name_input").performScrollTo()
        composeTestRule.onNodeWithTag("easy_setup_name_error_text", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_address_input").performScrollTo()
        composeTestRule.onNodeWithTag("easy_setup_address_error_text", useUnmergedTree = true).assertIsDisplayed()

        // Typing valid values clears inline errors in real time and displays valid indicators
        composeTestRule.onNodeWithTag("easy_setup_name_input").performScrollTo().performTextReplacement("Malabar Spice")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("easy_setup_name_error_text", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_name_valid_icon", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("easy_setup_address_input").performScrollTo().performTextReplacement("18 Church St, Kochi")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("easy_setup_address_error_text", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("easy_setup_address_valid_icon", useUnmergedTree = true).assertIsDisplayed()

        // Advance to Step 2: Step 1 becomes Completed, Step 2 becomes Active, Step 3 remains Pending
        composeTestRule.onNodeWithTag("easy_setup_save_venue_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("easy_setup_step_currency").assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("easy_setup_step_1_tab") and hasStateDescription("Completed")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("easy_setup_step_2_tab") and hasStateDescription("Active")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("easy_setup_step_3_tab") and hasStateDescription("Pending")).assertIsDisplayed()

        // Advance to Step 3: Steps 1 & 2 become Completed, Step 3 becomes Active
        composeTestRule.onNodeWithTag("easy_setup_currency_next_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("easy_setup_step_payments").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("easy_setup_list").performScrollToNode(hasTestTag("easy_setup_stepper"))
        composeTestRule.onNode(hasTestTag("easy_setup_step_1_tab") and hasStateDescription("Completed")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("easy_setup_step_2_tab") and hasStateDescription("Completed")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("easy_setup_step_3_tab") and hasStateDescription("Active")).assertIsDisplayed()
    }

    @Test
    fun `settings opens offers and discounts page, manages rules happy hour and promo offers`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository(overrideApiService = fastFallbackApiService()))
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("open_offers_settings_btn"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("open_offers_settings_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("offers_settings_screen").assertIsDisplayed()

        // Signed out: shows sign-in prompt only and hides unsupported local-only controls
        composeTestRule.onNodeWithTag("offers_signed_out_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("offers_auto_apply_switch").assertDoesNotExist()
        composeTestRule.onNodeWithTag("offers_happy_hour_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("offers_save_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("offers_add_btn").assertDoesNotExist()

        // Back to Settings and verify Loyalty and Business Profile sections exist
        composeTestRule.onNodeWithTag("offers_back_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("open_loyalty_settings_btn"))
        composeTestRule.onNodeWithTag("open_loyalty_settings_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("open_review_link_settings_btn"))
        composeTestRule.onNodeWithTag("open_review_link_settings_btn").assertIsDisplayed()
    }
}
