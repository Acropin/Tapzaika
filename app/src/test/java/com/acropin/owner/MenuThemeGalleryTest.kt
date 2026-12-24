package com.acropin.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.model.StorefrontThemeCatalog
import com.acropin.owner.data.remote.AcropinApiService
import com.acropin.owner.data.remote.AvailabilityRequest
import com.acropin.owner.data.remote.BrandingUpdateRequest
import com.acropin.owner.data.remote.BrandingUpdateResponse
import com.acropin.owner.data.remote.BusinessDetailEnvelope
import com.acropin.owner.data.remote.BusinessThemeDto
import com.acropin.owner.data.remote.CashPaymentRequest
import com.acropin.owner.data.remote.CashfreeKycRequest
import com.acropin.owner.data.remote.CashfreeKycResponse
import com.acropin.owner.data.remote.CashfreeVerifyResponse
import com.acropin.owner.data.remote.RotateTableTokenResponse
import com.acropin.owner.data.remote.StatusUpdateRequest
import com.acropin.owner.data.repository.AcropinRepository
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.components.StorefrontThemeSection
import com.acropin.owner.ui.screens.MenuThemeScreen
import com.acropin.owner.ui.theme.AcropinTheme
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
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
class MenuThemeGalleryTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun clearSavedOwnerSession() {
        clearOwnerTestPreferences()
    }

    private fun fakeThemeApi(initialThemeId: String = "restaurant"): AcropinApiService {
        var serverTheme = initialThemeId
        return object : AcropinApiService by fastFallbackApiService() {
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
                Response.success(RestaurantSettings(businessSlug = "spice-courtyard", themeId = serverTheme))
            override suspend fun updateSettings(token: String, tenantId: String, settings: RestaurantSettings) =
                Response.success(settings)

            override suspend fun getBusinessProfile(slug: String) = Response.success(
                BusinessDetailEnvelope(
                    business = BusinessThemeDto(themeId = serverTheme, slug = slug, name = "Spice Courtyard")
                )
            )

            override suspend fun updateBusinessBranding(
                token: String,
                slug: String,
                request: BrandingUpdateRequest
            ): Response<BrandingUpdateResponse> {
                serverTheme = request.themeId ?: serverTheme
                return Response.success(
                    BrandingUpdateResponse(
                        business = BusinessThemeDto(themeId = serverTheme, slug = slug)
                    )
                )
            }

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
        }
    }

    @Test
    fun `all 8 real webp theme drawables resolve cleanly without dummy wireframe fallback`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        StorefrontThemeCatalog.themes.forEach { spec ->
            val resId = context.resources.getIdentifier(spec.previewDrawableName, "drawable", context.packageName)
            assertTrue(
                "Missing drawable ${spec.previewDrawableName} for theme ${spec.id}",
                resId != 0
            )
            val assetStream = context.assets.open("theme-previews/${spec.id}.webp")
            assertTrue("Bundled webp asset should be non-empty for ${spec.id}", assetStream.available() > 1000)
            assetStream.close()
        }
    }

    @Test
    fun `theme gallery shows all 8 real previews, filters cleanly, zooms full screen, and applies theme`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val activeNetwork = cm.activeNetwork
        if (activeNetwork != null) {
            val caps = org.robolectric.shadows.ShadowNetworkCapabilities.newInstance()
            org.robolectric.Shadows.shadowOf(caps).addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
            org.robolectric.Shadows.shadowOf(cm).setNetworkCapabilities(activeNetwork, caps)
        }

        val repo = AcropinRepository(overrideApiService = fakeThemeApi("restaurant")).apply {
            authenticateRepositoryForTest(
                this,
                restaurantId = "spice-courtyard",
                businessSlug = "spice-courtyard"
            )
            updateSettings(settings.value.copy(businessSlug = "spice-courtyard", themeId = "restaurant"))
        }
        val viewModel = AcropinOwnerViewModel(repo)

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                MenuThemeScreen(
                    viewModel = viewModel,
                    darkTheme = false,
                    onBack = {},
                    planServiceFactory = { null }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("menu_theme_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_theme_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pick_custom_backdrop_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("business_slug_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("load_business_slug_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("restaurant_plans_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_theme_gallery_list")
            .performScrollToNode(hasText("All Storefront Themes (8)"))
        composeTestRule.onNodeWithText("All Storefront Themes (8)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Awaiting real screenshot", substring = true).assertDoesNotExist()

        // Filter to Premium (1 -> custom-background only)
        composeTestRule.onNodeWithTag("menu_theme_gallery_list")
            .performScrollToNode(hasTestTag("theme_filter_premium"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("theme_filter_premium").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_theme_gallery_list")
            .performScrollToNode(hasTestTag("menu_theme_option_custom-background"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_theme_option_custom-background").assertIsDisplayed()
        composeTestRule.onNodeWithText("Unlock · ₹799").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_theme_option_bakery").assertDoesNotExist()
        composeTestRule.onNodeWithTag("menu_theme_option_healthy-food").assertDoesNotExist()

        // Tap Hero Live Preview button to open clean larger realistic device frame modal
        composeTestRule.onNodeWithTag("menu_theme_gallery_list")
            .performScrollToNode(hasTestTag("active_theme_hero_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hero_live_preview_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fullscreen_theme_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("realistic_device_frame_preview").assertIsDisplayed()
        composeTestRule.onNodeWithText("LIVE DEVICE PREVIEW").assertDoesNotExist()
        composeTestRule.onNodeWithText("Current Theme").assertDoesNotExist()
        composeTestRule.onNodeWithText("2 / 8").assertDoesNotExist()
        composeTestRule.onNodeWithTag("close_fullscreen_preview_btn").performClick()
        composeTestRule.waitForIdle()

        // Filter to Included (7) — bakery has no Unlock · ₹799 paywall
        composeTestRule.onNodeWithTag("menu_theme_gallery_list")
            .performScrollToNode(hasTestTag("theme_filter_included"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("theme_filter_included").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_theme_gallery_list")
            .performScrollToNode(hasTestTag("menu_theme_option_bakery"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_theme_option_bakery").assertIsDisplayed()
        composeTestRule.onNodeWithText("Unlock · ₹799").assertDoesNotExist()
        composeTestRule.onNodeWithTag("menu_theme_option_custom-background").assertDoesNotExist()

        // Open realistic device frame modal via card 'Live Preview' button on Cafe
        composeTestRule.onNodeWithTag("menu_theme_gallery_list")
            .performScrollToNode(hasTestTag("menu_theme_option_cafe"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("live_preview_theme_btn_cafe", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fullscreen_theme_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("realistic_device_frame_preview").assertIsDisplayed()
        composeTestRule.onNodeWithText("LIVE DEVICE PREVIEW").assertDoesNotExist()
        composeTestRule.onNodeWithText("3 / 8").assertDoesNotExist()
        composeTestRule.onNodeWithTag("close_fullscreen_preview_btn").performClick()
        composeTestRule.waitForIdle()

        // Select and apply Healthy Food theme
        composeTestRule.onNodeWithTag("menu_theme_gallery_list")
            .performScrollToNode(hasTestTag("menu_theme_option_healthy-food"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_theme_option_healthy-food").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_change_theme_btn").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            repo.settings.value.themeId == "healthy-food"
        }
        assertEquals("healthy-food", repo.settings.value.themeId)
    }

    @Test
    fun `storefront theme settings card renders active theme thumbnail label and 8 themes`() {
        var opened = false
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                StorefrontThemeSection(
                    businessSlug = "spice-courtyard",
                    selectedThemeId = "bakery",
                    onOpenMenuThemeScreen = { opened = true },
                    darkTheme = false,
                    cardBg = androidx.compose.ui.graphics.Color.White,
                    cardBorder = androidx.compose.ui.graphics.Color.LightGray,
                    inputBg = androidx.compose.ui.graphics.Color.White,
                    inputBorder = androidx.compose.ui.graphics.Color.LightGray,
                    textPrimary = androidx.compose.ui.graphics.Color.Black,
                    textSecondary = androidx.compose.ui.graphics.Color.Gray,
                    iconBg = androidx.compose.ui.graphics.Color.LightGray,
                    iconTint = androidx.compose.ui.graphics.Color.Black
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription("Bakery active theme preview").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bakery · Sweet Bites · 8 Themes").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_menu_theme_screen_btn").performClick()
        assertTrue(opened)
    }
}
