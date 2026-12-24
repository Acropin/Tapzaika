package com.acropin.owner

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import com.acropin.owner.data.local.OwnerPreferencesStore
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.OwnerSession
import com.acropin.owner.data.model.RestaurantPlanState
import com.acropin.owner.data.model.RestaurantPlanTier
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.remote.AcropinApiService
import com.acropin.owner.data.remote.ApprovalTokenRequestDto
import com.acropin.owner.data.remote.ApprovalTokenResponseDto
import com.acropin.owner.data.remote.AvailabilityRequest
import com.acropin.owner.data.remote.BrandingUpdateRequest
import com.acropin.owner.data.remote.BrandingUpdateResponse
import com.acropin.owner.data.remote.BusinessDetailEnvelope
import com.acropin.owner.data.remote.BusinessDiscountsResponseDto
import com.acropin.owner.data.remote.CashPaymentRequest
import com.acropin.owner.data.remote.CashfreeKycRequest
import com.acropin.owner.data.remote.CashfreeKycResponse
import com.acropin.owner.data.remote.CashfreeVerifyResponse
import com.acropin.owner.data.remote.OriginOrderPage
import com.acropin.owner.data.remote.OriginOrderResponse
import com.acropin.owner.data.remote.OwnerPlanApi
import com.acropin.owner.data.remote.PlanCheckoutRequestDto
import com.acropin.owner.data.remote.PlanCheckoutResponseDto
import com.acropin.owner.data.remote.RestaurantPlanOptionDto
import com.acropin.owner.data.remote.RestaurantPlanResponseDto
import com.acropin.owner.data.remote.RotateTableTokenResponse
import com.acropin.owner.data.remote.StatusUpdateRequest
import com.acropin.owner.data.remote.UpdateBusinessDiscountsRequestDto
import com.acropin.owner.data.remote.UpdateUltraPlanControlsRequestDto
import com.acropin.owner.data.remote.VerifyPlanPaymentRequestDto
import com.acropin.owner.data.repository.AcropinRepository
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.screens.HomeScreen
import com.acropin.owner.ui.screens.MenuThemeScreen
import com.acropin.owner.ui.screens.RestaurantPlansDialog
import com.acropin.owner.ui.theme.AcropinTheme
import kotlinx.coroutines.CompletableDeferred
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class RestaurantPlanDashboardTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @org.junit.Before
    fun clearPrefs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("acropin_owner_secure_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    private class FakeCoreApiService(
        private val ordersResult: Response<List<Order>> = Response.success(emptyList())
    ) : AcropinApiService by fastFallbackApiService() {
        override suspend fun getOrders(token: String, tenantId: String) = ordersResult
        override suspend fun getCustomerOriginOrders(token: String, slug: String) =
            Response.error<OriginOrderPage>(501, "".toResponseBody(null))
        override suspend fun updateCustomerOriginOrder(token: String, id: String, request: Map<String, String>) =
            Response.error<OriginOrderResponse>(501, "".toResponseBody(null))
        override suspend fun updateCustomerMenuAvailability(token: String, businessSlug: String, itemId: String, request: Map<String, Boolean>) =
            Response.error<okhttp3.ResponseBody>(501, "".toResponseBody(null))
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
        override suspend fun getSettings(token: String, tenantId: String) =
            Response.success(RestaurantSettings(businessSlug = tenantId))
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
            Response.error<BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
        override suspend fun updateBusinessDiscounts(token: String, tenantId: String, slug: String, request: UpdateBusinessDiscountsRequestDto) =
            Response.error<BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
        override suspend fun issueApprovalToken(token: String, tenantId: String, request: ApprovalTokenRequestDto) =
            Response.error<ApprovalTokenResponseDto>(501, "".toResponseBody(null))
    }

    private class FakeOwnerPlanApi(
        var getPlanHandler: suspend (slug: String) -> Response<RestaurantPlanResponseDto> = {
            Response.success(freePlanDto())
        }
    ) : OwnerPlanApi {
        var getPlanCallCount: Int = 0
        var createCheckoutCallCount: Int = 0
        var verifyPaymentCallCount: Int = 0
        var updateControlsCallCount: Int = 0
        val requestedSlugs = mutableListOf<String>()
        var lastCreatedPlanId: String? = null
        var lastControlsRequest: UpdateUltraPlanControlsRequestDto? = null

        var checkoutHandler: suspend (PlanCheckoutRequestDto) -> Response<PlanCheckoutResponseDto> = { req ->
            Response.success(
                PlanCheckoutResponseDto(
                    orderId = "cf_order_${req.planId}_001",
                    planId = req.planId,
                    amountInr = when (req.planId) {
                        "premium" -> 399
                        "custom_theme" -> 799
                        "ultra_premium" -> 1499
                        else -> 0
                    },
                    checkoutUrl = "https://payments.cashfree.com/forms/cf_order_${req.planId}_001",
                    status = "ACTIVE"
                )
            )
        }

        var verifyHandler: suspend (VerifyPlanPaymentRequestDto) -> Response<RestaurantPlanResponseDto> = {
            Response.success(
                premiumPlanDto(
                    expiryLabel = "31 Dec 2026",
                    hasCustomThemeUnlock = true
                )
            )
        }

        var controlsHandler: suspend (String, UpdateUltraPlanControlsRequestDto) -> Response<RestaurantPlanResponseDto> =
            { _, req ->
                Response.success(
                    ultraPremiumPlanDto(
                        expiryLabel = "31 Dec 2026",
                        offerStripEnabled = req.offerStripEnabled,
                        offerStripText = req.offerStripText,
                        whatsappOffersEnabled = req.whatsappOffersEnabled
                    )
                )
            }

        override suspend fun getPlan(
            token: String,
            tenantId: String,
            slug: String
        ): Response<RestaurantPlanResponseDto> {
            getPlanCallCount += 1
            requestedSlugs += slug
            return getPlanHandler(slug)
        }

        override suspend fun createPlanCheckout(
            token: String,
            tenantId: String,
            request: PlanCheckoutRequestDto
        ): Response<PlanCheckoutResponseDto> {
            createCheckoutCallCount += 1
            lastCreatedPlanId = request.planId
            return checkoutHandler(request)
        }

        override suspend fun verifyPlanPayment(
            token: String,
            tenantId: String,
            request: VerifyPlanPaymentRequestDto
        ): Response<RestaurantPlanResponseDto> {
            verifyPaymentCallCount += 1
            return verifyHandler(request)
        }

        override suspend fun updateUltraPlanControls(
            token: String,
            tenantId: String,
            slug: String,
            request: UpdateUltraPlanControlsRequestDto
        ): Response<RestaurantPlanResponseDto> {
            updateControlsCallCount += 1
            lastControlsRequest = request
            return controlsHandler(slug, request)
        }
    }

    // Plan access is owned by the ViewModel and the plan dialog. Exercise the same
    // membership restoration and tenant selection as the live Owner app.
    private fun owner(api: FakeOwnerPlanApi): AcropinOwnerViewModel {
        val store = seedOwnerTestSession(easySetupCompleted = true)
        val session = store.loadSession(com.acropin.owner.data.model.OwnerSession())
        val first = session.availableRestaurants.single()
        store.saveSession(session.copy(availableRestaurants = listOf(first,
            first.copy(slug = "emerald-bistro", name = "Emerald", sessionToken = "b".repeat(64)))))
        val repo = AcropinRepository(overrideApiService = FakeCoreApiService())
        repo.attachPersistence(store)
        assertTrue(repo.hasActiveOwnerSession())
        return AcropinOwnerViewModel(repo) { api }
    }

    private fun verified(vm: AcropinOwnerViewModel): RestaurantPlanState.Verified {
        composeTestRule.waitForIdle()
        return vm.restaurantPlanState.value as RestaurantPlanState.Verified
    }

    @Test fun signedOutOrPreviewCannotRequestPlansOrCheckout() {
        val api = FakeOwnerPlanApi()
        val vm = AcropinOwnerViewModel(AcropinRepository()) { api }
        vm.ensureRestaurantPlanLoaded()
        vm.startPlanCheckout("premium")
        assertEquals(0, api.getPlanCallCount)
        assertEquals(0, api.createCheckoutCallCount)
        assertEquals(RestaurantPlanState.Idle,vm.restaurantPlanState.value)
    }

    @Test fun dialogUsesSharedVerifiedStateWithoutDuplicateFetches() {
        val api = FakeOwnerPlanApi()
        val vm = owner(api)
        vm.ensureRestaurantPlanLoaded()
        vm.ensureRestaurantPlanLoaded()
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) { RestaurantPlansDialog(vm, onDismiss = {}) }
        }
        composeTestRule.onNodeWithTag("restaurant_plans_dialog").assertIsDisplayed()
        assertEquals(RestaurantPlanTier.FREE,verified(vm).plan.tier)
        vm.ensureRestaurantPlanLoaded()
        assertEquals(1,api.getPlanCallCount)
    }

    @Test fun freePlanIsScopedToVerifiedRestaurantAndFreshOnRecreation() {
        val api = FakeOwnerPlanApi()
        val vm = owner(api)
        vm.ensureRestaurantPlanLoaded()
        assertEquals("spice-courtyard",verified(vm).scopeKey.restaurantKey)
        val restored = AcropinOwnerViewModel(vm.repository) { api }
        assertEquals(RestaurantPlanState.Idle,restored.restaurantPlanState.value)
        restored.ensureRestaurantPlanLoaded()
        assertEquals(RestaurantPlanTier.FREE,verified(restored).plan.tier)
        assertEquals(2,api.getPlanCallCount)
    }

    @Test fun checkoutDoesNotUpgradeUntilPaymentIsVerified() {
        val api = FakeOwnerPlanApi()
        val vm = owner(api)
        vm.ensureRestaurantPlanLoaded()
        vm.startPlanCheckout("premium")
        assertEquals(RestaurantPlanTier.FREE,verified(vm).plan.tier)
        assertEquals(1,api.createCheckoutCallCount)
        assertEquals("premium",api.lastCreatedPlanId)
        vm.verifyPlanPayment("cf_order_premium_001","premium")
        val plan = verified(vm).plan
        assertEquals(1,api.verifyPaymentCallCount)
        assertEquals(RestaurantPlanTier.PREMIUM,plan.tier)
        assertTrue(plan.hasCustomThemeUnlock)
    }

    @Test fun restaurantSwitchIgnoresLateBillingResponse() {
        val late = kotlinx.coroutines.CompletableDeferred<Response<RestaurantPlanResponseDto>>()
        val api = FakeOwnerPlanApi { slug ->
            if (slug == "spice-courtyard") late.await() else Response.success(premiumPlanDto("31 Dec 2026",true))
        }
        val vm = owner(api)
        vm.ensureRestaurantPlanLoaded()
        composeTestRule.waitForIdle()
        vm.repository.selectOwnerRestaurant("emerald-bistro").getOrThrow()
        vm.ensureRestaurantPlanLoaded()
        late.complete(Response.success(freePlanDto()))
        val state = verified(vm)
        assertEquals("emerald-bistro",state.scopeKey.restaurantKey)
        assertEquals(RestaurantPlanTier.PREMIUM,state.plan.tier)
        assertEquals(listOf("spice-courtyard","emerald-bistro"),api.requestedSlugs)
    }

    @Test fun unavailableBillingNeverLabelsFreeAndRecoversOnRetry() {
        val api = FakeOwnerPlanApi { Response.error(503,"offline".toResponseBody(null)) }
        val vm = owner(api)
        vm.ensureRestaurantPlanLoaded()
        composeTestRule.waitForIdle()
        assertTrue(vm.restaurantPlanState.value is RestaurantPlanState.Error)
        api.getPlanHandler = { Response.success(premiumPlanDto("31 Dec 2026", true)) }
        vm.retryRestaurantPlanLoad()
        assertEquals(RestaurantPlanTier.PREMIUM,verified(vm).plan.tier)
        assertEquals(2,api.getPlanCallCount)
    }

    @Test fun ultraPlanControlsReflectServerResponse() {
        val api = FakeOwnerPlanApi { Response.success(ultraPremiumPlanDto("31 Dec 2026",false,"",false)) }
        val vm = owner(api)
        vm.ensureRestaurantPlanLoaded()
        assertEquals(RestaurantPlanTier.ULTRA_PREMIUM,verified(vm).plan.tier)
        vm.saveUltraPremiumControls(true,"Free dessert above ₹799",true)
        val plan = verified(vm).plan
        assertEquals(1,api.updateControlsCallCount)
        assertTrue(plan.customOfferStripEnabled && plan.whatsappOffersEnabled)
        assertEquals("Free dessert above ₹799",plan.customOfferStripText)
    }

    @Test fun checkoutFailureDoesNotGrantAPlan() {
        val api = FakeOwnerPlanApi { Response.error(503,"offline".toResponseBody(null)) }
        api.checkoutHandler = { Response.error(502,"offline".toResponseBody(null)) }
        val vm = owner(api)
        vm.ensureRestaurantPlanLoaded()
        vm.startPlanCheckout("premium")
        composeTestRule.waitForIdle()
        assertEquals(1, api.createCheckoutCallCount)
        assertTrue(vm.planCheckoutState.value is com.acropin.owner.data.model.PlanCheckoutState.Error)
        assertTrue(vm.restaurantPlanState.value is RestaurantPlanState.Error)
    }

    companion object {
        private fun freePlanDto() = RestaurantPlanResponseDto(
            tier = "free",
            planId = "free",
            planLabel = "Free",
            status = "ACTIVE",
            hasCustomThemeUnlock = false,
            adsRemoved = false,
            stockUpdateWindowMinutes = 180,
            options = serverCatalogOptions(activeTier = "free", customThemeOwned = false)
        )

        private fun premiumPlanDto(
            expiryLabel: String,
            hasCustomThemeUnlock: Boolean
        ) = RestaurantPlanResponseDto(
            tier = "premium",
            planId = "premium",
            planLabel = "Premium",
            status = "ACTIVE",
            expiryLabel = expiryLabel,
            canRenewManually = true,
            hasCustomThemeUnlock = hasCustomThemeUnlock,
            adsRemoved = true,
            stockUpdateWindowMinutes = 5,
            options = serverCatalogOptions(activeTier = "premium", customThemeOwned = hasCustomThemeUnlock)
        )

        private fun ultraPremiumPlanDto(
            expiryLabel: String,
            offerStripEnabled: Boolean,
            offerStripText: String,
            whatsappOffersEnabled: Boolean
        ) = RestaurantPlanResponseDto(
            tier = "ultra_premium",
            planId = "ultra_premium",
            planLabel = "Ultra Premium",
            status = "ACTIVE",
            expiryLabel = expiryLabel,
            canRenewManually = true,
            hasCustomThemeUnlock = true,
            adsRemoved = true,
            stockUpdateWindowMinutes = 5,
            customOfferStripEnabled = offerStripEnabled,
            customOfferStripText = offerStripText,
            whatsappOffersEnabled = whatsappOffersEnabled,
            options = serverCatalogOptions(activeTier = "ultra_premium", customThemeOwned = true)
        )

        private fun serverCatalogOptions(
            activeTier: String,
            customThemeOwned: Boolean
        ): List<RestaurantPlanOptionDto> = listOf(
            RestaurantPlanOptionDto(
                id = "free",
                title = "Free",
                priceInr = 0,
                billingPeriodLabel = "",
                summary = "QR menu with ads and public stock updates in three-hour windows.",
                available = true,
                owned = activeTier == "free",
                active = activeTier == "free",
                isOneTime = false,
                entitlements = listOf("QR menu with ads", "Public stock updates in 3-hour windows")
            ),
            RestaurantPlanOptionDto(
                id = "premium",
                title = "Premium",
                priceInr = 399,
                billingPeriodLabel = "month",
                summary = "Removes ads and publishes stock updates in five-minute windows.",
                available = true,
                owned = activeTier == "premium" || activeTier == "ultra_premium",
                active = activeTier == "premium",
                isOneTime = false,
                entitlements = listOf("Ad-free QR menu", "Public stock updates in 5-minute windows")
            ),
            RestaurantPlanOptionDto(
                id = "custom_theme",
                title = "Custom restaurant theme",
                priceInr = 799,
                billingPeriodLabel = "one time",
                summary = "Upload and apply a restaurant photo as the QR menu backdrop. Independent of the monthly plans.",
                available = true,
                owned = customThemeOwned || activeTier == "ultra_premium",
                active = customThemeOwned || activeTier == "ultra_premium",
                isOneTime = true,
                entitlements = listOf(
                    "Upload a restaurant photo backdrop",
                    "Applies live on your customer QR menu",
                    "One-time unlock, independent of monthly plans"
                )
            ),
            RestaurantPlanOptionDto(
                id = "ultra_premium",
                title = "Ultra Premium",
                priceInr = 1499,
                billingPeriodLabel = "month",
                summary = "Removes ads, includes five-minute stock updates, one custom theme unlock, a custom offer strip, and WhatsApp offers for customers who opt in.",
                available = true,
                owned = activeTier == "ultra_premium",
                active = activeTier == "ultra_premium",
                isOneTime = false,
                entitlements = listOf(
                    "Ad-free QR menu",
                    "Public stock updates in 5-minute windows",
                    "1 custom restaurant theme unlock",
                    "Custom offer strip",
                    "WhatsApp offers for customers who opt in"
                )
            )
        )
    }
}
