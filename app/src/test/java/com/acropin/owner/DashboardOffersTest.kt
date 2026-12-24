package com.acropin.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.acropin.owner.data.local.OwnerPreferencesStore
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.model.OfferDiscountType
import com.acropin.owner.data.model.OfferDraft
import com.acropin.owner.data.model.OfferValidationHelper
import com.acropin.owner.data.model.OffersDiscountSettings
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.RestaurantOffer
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.remote.AcropinApiService
import com.acropin.owner.data.remote.AvailabilityRequest
import com.acropin.owner.data.remote.BrandingUpdateRequest
import com.acropin.owner.data.remote.BrandingUpdateResponse
import com.acropin.owner.data.remote.BusinessDetailEnvelope
import com.acropin.owner.data.remote.BusinessDiscountsResponseDto
import com.acropin.owner.data.remote.CashPaymentRequest
import com.acropin.owner.data.remote.CashfreeKycRequest
import com.acropin.owner.data.remote.CashfreeKycResponse
import com.acropin.owner.data.remote.CashfreeVerifyResponse
import com.acropin.owner.data.remote.DiscountOfferDto
import com.acropin.owner.data.remote.RotateTableTokenResponse
import com.acropin.owner.data.remote.StatusUpdateRequest
import com.acropin.owner.data.remote.UpdateBusinessDiscountsRequestDto
import com.acropin.owner.data.repository.AcropinRepository
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.screens.HomeScreen
import com.acropin.owner.ui.screens.SettingsScreen
import com.acropin.owner.ui.theme.AcropinTheme
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DashboardOffersTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun clearSavedOwnerSession() {
        clearOwnerTestPreferences()
    }

    private class FakeDiscountsApiService(
        initialOffers: List<DiscountOfferDto> = emptyList(),
        initialPoints: Int = 0,
        initialReviewUrl: String = ""
    ) : AcropinApiService {
        var remoteOffers: List<DiscountOfferDto> = initialOffers
        var remotePoints: Int = initialPoints
        var remoteReviewUrl: String = initialReviewUrl
        var beforeReadReturns: () -> Unit = {}
        var throwIoOnGet: Boolean = false
        var lastGetSlug: String? = null
        var lastPutSlug: String? = null
        var lastPutAuthHeader: String? = null
        var lastPutRequest: UpdateBusinessDiscountsRequestDto? = null
        var putCallCount: Int = 0
        var nextPutErrorCode: Int? = null
        var nextPutErrorJson: String = ""

        override suspend fun getCustomerOriginOrders(token: String, slug: String) =
            Response.success(com.acropin.owner.data.remote.OriginOrderPage(emptyList()))
        override suspend fun updateCustomerOriginOrder(token: String, id: String, request: Map<String, String>) =
            throw UnsupportedOperationException("Origin status not configured for this fixture")
        override suspend fun updateCustomerMenuAvailability(token: String, businessSlug: String, itemId: String, request: Map<String, Boolean>) =
            Response.success<okhttp3.ResponseBody>(null)
        override suspend fun getOrders(token: String, tenantId: String) = Response.success(emptyList<Order>())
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
            Response.success(RestaurantSettings(businessSlug = "spice-courtyard"))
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

        override suspend fun getBusinessDiscounts(
            token: String,
            tenantId: String,
            slug: String
        ): Response<BusinessDiscountsResponseDto> {
            lastGetSlug = slug
            beforeReadReturns()
            if (throwIoOnGet) throw IOException("No network")
            return Response.success(
                BusinessDiscountsResponseDto(
                    offers = remoteOffers,
                    welcomeLoyaltyPoints = remotePoints,
                    googleReviewUrl = remoteReviewUrl
                )
            )
        }

        override suspend fun updateBusinessDiscounts(
            token: String,
            tenantId: String,
            slug: String,
            request: UpdateBusinessDiscountsRequestDto
        ): Response<BusinessDiscountsResponseDto> {
            putCallCount += 1
            lastPutSlug = slug
            lastPutAuthHeader = token
            lastPutRequest = request
            val errCode = nextPutErrorCode
            if (errCode != null) {
                return Response.error(errCode, nextPutErrorJson.toResponseBody(null))
            }
            remoteOffers = request.offers
            remotePoints = request.welcomeLoyaltyPoints
            remoteReviewUrl = request.googleReviewUrl
            return Response.success(
                BusinessDiscountsResponseDto(
                    offers = remoteOffers,
                    welcomeLoyaltyPoints = remotePoints,
                    googleReviewUrl = remoteReviewUrl
                )
            )
        }

        override suspend fun issueApprovalToken(
            token: String,
            tenantId: String,
            request: com.acropin.owner.data.remote.ApprovalTokenRequestDto
        ) = Response.error<com.acropin.owner.data.remote.ApprovalTokenResponseDto>(501, "".toResponseBody(null))
    }

    @Test
    fun `unified validator checks code rules without stripping, bounds, duplicates, currency, and https review link`() {
        val validDraft = OfferDraft(
            id = "o1",
            title = "", // Title optional
            code = "welcome10",
            discountType = OfferDiscountType.PERCENTAGE,
            discountValueText = "10",
            minSubtotalText = "500",
            memberOnly = false,
            description = "10% off above 500",
            enabled = true
        )
        assertEquals(
            "WELCOME10, 10% off",
            OfferValidationHelper.formatAtAGlanceSummary("welcome10", OfferDiscountType.PERCENTAGE, "10", "$")
        )
        assertEquals(
            "Guests will see: WELCOME10, 10% off on bills above $500",
            OfferValidationHelper.formatGuestPreview(validDraft, "$")
        )
        assertEquals(
            "Guests will see: SAVE50, €50 off on every order · Google sign-in only",
            OfferValidationHelper.formatGuestPreview(
                validDraft.copy(
                    code = "SAVE50",
                    discountType = OfferDiscountType.FLAT_AMOUNT,
                    discountValueText = "50",
                    minSubtotalText = "",
                    memberOnly = true
                ),
                "€"
            )
        )

        // Do NOT silently strip spaces or invalid characters
        assertEquals("WELCOME 10", OfferValidationHelper.normalizeCode(" welcome 10 "))
        val spaced = OfferValidationHelper.validateDrafts(listOf(validDraft.copy(code = "welcome 10")), "0", "")
        assertFalse(spaced.isValid)
        assertNotNull(spaced.offerErrors["o1"]?.codeError)

        val badChar = OfferValidationHelper.validateDrafts(listOf(validDraft.copy(code = "BAD!CODE")), "0", "")
        assertFalse(badChar.isValid)
        assertNotNull(badChar.offerErrors["o1"]?.codeError)

        // Bounds: percent 1-90, flat >= 1 with dynamic currency symbol
        assertFalse(OfferValidationHelper.validateDrafts(listOf(validDraft.copy(discountValueText = "91")), "0", "").isValid)
        assertFalse(OfferValidationHelper.validateDrafts(listOf(validDraft.copy(discountValueText = "0")), "0", "").isValid)
        val lowFlat = OfferValidationHelper.validateDrafts(
            listOf(validDraft.copy(discountType = OfferDiscountType.FLAT_AMOUNT, discountValueText = "0.5")),
            "0",
            "",
            currencySymbol = "$"
        )
        assertFalse(lowFlat.isValid)
        assertTrue(lowFlat.offerErrors["o1"]?.valueError?.contains("$1") == true)

        // Duplicates blocked among enabled offers only
        val dupEnabled = OfferValidationHelper.validateDrafts(
            listOf(validDraft, validDraft.copy(id = "o2", enabled = true)),
            "0",
            ""
        )
        assertFalse(dupEnabled.isValid)
        val dupPaused = OfferValidationHelper.validateDrafts(
            listOf(validDraft, validDraft.copy(id = "o2", enabled = false)),
            "0",
            ""
        )
        assertTrue(dupPaused.isValid)

        // Disabled offer may be incomplete draft
        val pausedBlank = OfferValidationHelper.validateOffers(
            offers = listOf(RestaurantOffer(id = "p1", title = "", promoCode = "", discountValue = 0.0, isActive = false)),
            welcomeLoyaltyPoints = 0,
            googleReviewUrl = ""
        )
        assertTrue(pausedBlank.isValid)

        // Welcome points 0-5000 & https-only review URL
        assertTrue(OfferValidationHelper.validateDrafts(emptyList(), "5000", "https://g.page/r/demo/review").isValid)
        assertFalse(OfferValidationHelper.validateDrafts(emptyList(), "5001", "").isValid)
        assertFalse(OfferValidationHelper.validateDrafts(emptyList(), "100", "http://g.page/r/demo/review").isValid)
        assertFalse(OfferValidationHelper.validateDrafts(emptyList(), "100", "not-a-url").isValid)
    }

    @Test
    fun `round-trip preserves hidden review offers, local autoApply and maxDiscountCap, and blocks PUT before GET`() = runTest {
        val fakeApi = FakeDiscountsApiService(
            initialOffers = listOf(
                DiscountOfferDto(
                    id = "off_1",
                    title = "Welcome",
                    code = "welcome10",
                    type = "percent",
                    value = 10.0,
                    minSubtotal = 500.0,
                    memberOnly = true,
                    description = "Save on first order",
                    enabled = true
                ),
                DiscountOfferDto(
                    id = "rev_1",
                    title = "Review Reward",
                    code = "REV50",
                    type = "review_reward",
                    value = 50.0,
                    enabled = true
                )
            ),
            initialPoints = 200,
            initialReviewUrl = "https://g.page/r/spice/review"
        )
        val repo = AcropinRepository(overrideApiService = fakeApi)
        authenticateRepositoryForTest(repo, restaurantId = "spice-courtyard", businessSlug = "spice-courtyard")

        // Pre-seed local-only autoApply & maxDiscountCap for off_1 (already synced once)
        repo.updateOffersSettings(
            OffersDiscountSettings(
                hasServerSynced = true,
                offers = listOf(
                    RestaurantOffer(
                        id = "off_1",
                        title = "Welcome",
                        promoCode = "WELCOME10",
                        discountValue = 10.0,
                        autoApply = true,
                        maxDiscountCap = 150.0
                    )
                )
            )
        )

        // Saving before GET fails and never sends PUT
        val putBeforeGet = repo.saveBusinessDiscounts(
            offers = repo.offersSettings.value.offers,
            welcomeLoyaltyPoints = 200,
            googleReviewUrl = "https://g.page/r/spice/review"
        )
        assertTrue(putBeforeGet.isFailure)
        assertEquals(0, fakeApi.putCallCount)

        // GET loads editable offer, preserves local autoApply/maxDiscountCap by ID, hides review_reward
        val loaded = repo.fetchBusinessDiscounts().getOrThrow()
        assertEquals(1, loaded.offers.size)
        assertEquals("WELCOME10", loaded.offers.first().promoCode)
        assertTrue(loaded.offers.first().autoApply)
        assertEquals(150.0, loaded.offers.first().maxDiscountCap, 0.01)
        assertTrue(loaded.offers.first().memberOnly)
        assertEquals("Save on first order", loaded.offers.first().description)
        assertEquals(1, loaded.hiddenReviewOffers.size)

        // Saving updated offers sends hidden review_reward back unchanged
        val saved = repo.saveBusinessDiscounts(
            offers = loaded.offers.map { it.copy(discountValue = 15.0) },
            welcomeLoyaltyPoints = 300,
            googleReviewUrl = "https://g.page/r/updated/review"
        ).getOrThrow()
        assertEquals(2, fakeApi.lastPutRequest?.offers?.size)
        assertTrue(fakeApi.lastPutRequest?.offers?.any { it.id == "rev_1" && it.type == "review_reward" } == true)
        assertTrue(saved.offers.first().autoApply)
        assertEquals(150.0, saved.offers.first().maxDiscountCap, 0.01)
    }

    @Test
    fun `first server load migrates pre-existing phone-only offers without overwriting or auto-uploading`() = runTest {
        val fakeApi = FakeDiscountsApiService(
            initialOffers = listOf(
                DiscountOfferDto(id = "srv_1", title = "Server", code = "SERVER10", type = "percent", value = 10.0, enabled = true)
            )
        )
        val repo = AcropinRepository(overrideApiService = fakeApi)
        authenticateRepositoryForTest(repo, restaurantId = "spice-courtyard", businessSlug = "spice-courtyard")

        // Legacy local-only offer created before server sync
        repo.updateOffersSettings(
            OffersDiscountSettings(
                hasServerSynced = false,
                offers = listOf(
                    RestaurantOffer(id = "local_1", title = "Phone Deal", promoCode = "LOCAL20", discountValue = 20.0),
                    RestaurantOffer(id = "dup_1", title = "Already On Server", promoCode = "SERVER10", discountValue = 10.0)
                )
            )
        )

        val loaded = repo.fetchBusinessDiscounts().getOrThrow()
        assertTrue(loaded.hasServerSynced)
        assertEquals(listOf("SERVER10"), loaded.offers.map { it.promoCode })
        assertEquals(listOf("LOCAL20"), loaded.phoneOnlyOffers.map { it.promoCode })
        assertEquals(0, fakeApi.putCallCount)

        repo.discardPhoneOnlyOffer("local_1")
        assertTrue(repo.offersSettings.value.phoneOnlyOffers.isEmpty())
    }

    private fun attachTwoMemberships(repo: AcropinRepository) {
        val store = seedOwnerTestSession(restaurantId = "first")
        val owner = store.loadSession(com.acropin.owner.data.model.OwnerSession())
        val first = owner.availableRestaurants.single()
        store.saveSession(
            owner.copy(
                availableRestaurants = listOf(
                    first,
                    first.copy(slug = "second", name = "Second", sessionToken = "b".repeat(64))
                )
            )
        )
        repo.attachPersistence(store)
        assertTrue(repo.hasActiveOwnerSession())
    }

    @Test
    fun `switching restaurants does not reuse bank details or credentials`() {
        val repo = AcropinRepository(overrideApiService = FakeDiscountsApiService())
        attachTwoMemberships(repo)
        assertTrue(repo.saveCashfreeCredentials("SANDBOX", "client123", "test-placeholder", "").isFailure)
        repo.updateSettings(
            repo.settings.value.copy(
                cashfreePanNumber = "ABCDE1234F",
                cashfreeBankAccountNumber = "123456789",
                cashfreeKycStatus = "VERIFIED"
            )
        )
        assertEquals("123456789", repo.settings.value.cashfreeBankAccountNumber)
        repo.updateSettings(repo.settings.value.copy(businessSlug = "second"))
        assertEquals("first", repo.settings.value.businessSlug)
        assertTrue(repo.selectOwnerRestaurant("unknown").isFailure)
        repo.selectOwnerRestaurant("second").getOrThrow()
        assertEquals("second", repo.session.value.restaurantId)
        assertEquals("b".repeat(64), repo.session.value.authToken)
        assertTrue(repo.settings.value.cashfreePanNumber.isBlank())
        assertTrue(repo.settings.value.cashfreeBankAccountNumber.isBlank())
        assertFalse(repo.cashfreeCredentials.value.hasCredentials)
        assertFalse(repo.settings.value.cashfreeCredentialsConfigured)
        assertFalse(repo.settings.value.cashfreeKycStatus == "VERIFIED")
        repo.updateSettings(repo.settings.value.copy(cashfreeBankAccountNumber = "111222333"))
        repo.logout()
        assertTrue(repo.settings.value.cashfreeBankAccountNumber.isBlank())
        val restored = AcropinRepository()
        restored.attachPersistence(OwnerPreferencesStore(ApplicationProvider.getApplicationContext()))
        assertFalse(restored.isPreviewMode())
        assertFalse(restored.hasActiveOwnerSession())
        assertTrue(restored.settings.value.cashfreeBankAccountNumber.isBlank())
    }

    @Test
    fun `restaurant change discards a late discount response and logout clears offers`() = runTest {
        val api = FakeDiscountsApiService(initialPoints = 120)
        val repo = AcropinRepository(overrideApiService = api)
        attachTwoMemberships(repo)
        repo.fetchBusinessDiscounts().getOrThrow()
        assertEquals(120, repo.offersSettings.value.welcomeLoyaltyPoints)
        api.beforeReadReturns = { repo.selectOwnerRestaurant("second").getOrThrow() }
        assertTrue(repo.fetchBusinessDiscounts().isFailure)
        assertEquals(0, repo.offersSettings.value.welcomeLoyaltyPoints)
        api.beforeReadReturns = {}
        repo.fetchBusinessDiscounts().getOrThrow()
        repo.logout()
        assertEquals(0, repo.offersSettings.value.welcomeLoyaltyPoints)
    }

    @Test
    fun `home screen removes offers quick action tile`() {
        val fakeApi = FakeDiscountsApiService()
        val repo = AcropinRepository(overrideApiService = fakeApi)
        authenticateRepositoryForTest(repo, restaurantId = "spice-courtyard", businessSlug = "spice-courtyard")
        val viewModel = AcropinOwnerViewModel(repo)

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                HomeScreen(viewModel = viewModel, darkTheme = false)
            }
        }
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithTag("quick_action_offers").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `settings hosts synced offers, loyalty, and review link while preserving hidden review offers`() {
        val fakeApi = FakeDiscountsApiService(
            initialOffers = listOf(
                DiscountOfferDto(
                    id = "rev_1",
                    title = "Review Reward",
                    code = "REV50",
                    type = "review_reward",
                    value = 50.0,
                    enabled = true
                )
            ),
            initialPoints = 100,
            initialReviewUrl = "https://g.page/r/initial/review"
        )
        val repo = AcropinRepository(overrideApiService = fakeApi)
        authenticateRepositoryForTest(repo, restaurantId = "spice-courtyard", businessSlug = "spice-courtyard")
        val viewModel = AcropinOwnerViewModel(repo)

        // Render SettingsScreen to test Offers, Loyalty, and Business Profile review link
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                SettingsScreen(viewModel = viewModel, darkTheme = false)
            }
        }
        composeTestRule.waitForIdle()

        // 1. Open Offers & Discounts
        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("open_offers_settings_btn"))
        composeTestRule.onNodeWithTag("open_offers_settings_btn").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("offers_empty_card").fetchSemanticsNodes().isNotEmpty()
        }
        // Unsupported controls are hidden
        assertTrue(composeTestRule.onAllNodesWithTag("offers_master_switch").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("offers_happy_hour_card").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("offers_save_btn").assertIsNotEnabled()

        // Create draft offer via OfferEditorPage
        composeTestRule.onNodeWithTag("offers_empty_create_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("offer_editor_page").assertIsDisplayed()
        composeTestRule.onNodeWithTag("offer_editor_code_input").performTextInput("WELCOME 10")
        composeTestRule.onNodeWithTag("offer_editor_code_error").assertIsDisplayed()
        composeTestRule.onNodeWithTag("offer_editor_done_btn").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("offer_editor_code_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("offer_editor_code_input").performScrollTo().performTextInput("welcome10")
        composeTestRule.onNodeWithTag("offer_editor_member_only_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("offer_editor_description_input").performScrollTo().performTextInput("Dine-in special")
        composeTestRule.onNodeWithTag("offer_editor_done_btn").performScrollTo().assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        // Unsaved warning triggers on Back
        composeTestRule.onNodeWithTag("offers_back_btn").performClick()
        composeTestRule.onNodeWithTag("offers_unsaved_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("offers_keep_editing_btn").performClick()
        composeTestRule.waitForIdle()

        // Save sends draft + preserves hidden review offer, points, and review URL
        composeTestRule.onNodeWithTag("offers_save_btn").assertIsEnabled().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            fakeApi.remoteOffers.any { it.code == "WELCOME10" }
        }
        assertTrue(fakeApi.remoteOffers.any { it.id == "rev_1" && it.type == "review_reward" })
        assertEquals(100, fakeApi.remotePoints)
        assertEquals("https://g.page/r/initial/review", fakeApi.remoteReviewUrl)

        composeTestRule.onNodeWithTag("offers_back_btn").performClick()
        composeTestRule.waitForIdle()

        // 2. Loyalty section saves points without erasing offers or review link
        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("open_loyalty_settings_btn"))
        composeTestRule.onNodeWithTag("open_loyalty_settings_btn").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("loyalty_points_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("loyalty_points_input").performTextClearance()
        composeTestRule.onNodeWithTag("loyalty_points_input").performTextInput("350")
        composeTestRule.onNodeWithTag("loyalty_save_btn").assertIsEnabled().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) { fakeApi.remotePoints == 350 }
        assertTrue(fakeApi.remoteOffers.any { it.code == "WELCOME10" })
        assertTrue(fakeApi.remoteOffers.any { it.id == "rev_1" })
        assertEquals("https://g.page/r/initial/review", fakeApi.remoteReviewUrl)
    }

    @Test
    fun `signed out offers screen shows only sign-in prompt and hides editor and save`() {
        val fakeApi = FakeDiscountsApiService()
        val repo = AcropinRepository(overrideApiService = fakeApi)
        val viewModel = AcropinOwnerViewModel(repo)

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                SettingsScreen(viewModel = viewModel, darkTheme = false)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("open_offers_settings_btn"))
        composeTestRule.onNodeWithTag("open_offers_settings_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("offers_signed_out_card").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("offers_empty_card").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("offers_save_btn").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("offers_create_btn").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `load error shows cached offers read-only with retry and phone-only offers allow add or discard`() {
        val fakeApi = FakeDiscountsApiService(
            initialOffers = listOf(
                DiscountOfferDto(id = "srv_1", title = "Server Deal", code = "SERVER10", type = "percent", value = 10.0, enabled = true)
            ),
            initialPoints = 50
        ).apply { throwIoOnGet = true }
        val repo = AcropinRepository(overrideApiService = fakeApi)
        authenticateRepositoryForTest(repo, restaurantId = "spice-courtyard", businessSlug = "spice-courtyard")
        repo.updateOffersSettings(
            OffersDiscountSettings(
                hasServerSynced = false,
                offers = listOf(
                    RestaurantOffer(id = "phone_1", title = "Phone Offer", promoCode = "PHONE15", discountValue = 15.0)
                )
            )
        )
        val viewModel = AcropinOwnerViewModel(repo)

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                SettingsScreen(viewModel = viewModel, darkTheme = false)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("open_offers_settings_btn"))
        composeTestRule.onNodeWithTag("open_offers_settings_btn").performClick()

        // Error state: cached read-only, Retry visible, NO Save button
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("offers_load_error_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("offers_readonly_card_phone_1").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("offers_save_btn").fetchSemanticsNodes().isEmpty())

        // Retry after network returns: phone-only offer migrates with Add to draft & Discard
        fakeApi.throwIoOnGet = false
        composeTestRule.onNodeWithTag("offers_load_retry_btn").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("offers_phone_only_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("offers_phone_only_add_phone_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("offers_save_btn").assertIsEnabled().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            fakeApi.remoteOffers.any { it.code == "PHONE15" }
        }
        assertTrue(repo.offersSettings.value.phoneOnlyOffers.isEmpty())
    }
}
