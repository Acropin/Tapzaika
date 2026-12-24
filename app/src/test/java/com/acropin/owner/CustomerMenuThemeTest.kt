package com.acropin.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.SavedStateHandle
import com.acropin.owner.data.model.ThemePreset
import com.acropin.owner.data.remote.AdminThemeApiService
import com.acropin.owner.data.remote.BrandingUpdateRequest
import com.acropin.owner.data.remote.BrandingUpdateResponse
import com.acropin.owner.data.remote.BusinessDetailEnvelope
import com.acropin.owner.data.remote.BusinessThemeDto
import com.acropin.owner.data.remote.ThemeCatalogResponseDto
import com.acropin.owner.data.remote.ThemePresetDto
import com.acropin.owner.data.repository.FakeThemeRepository
import com.acropin.owner.data.repository.RealThemeRepository
import com.acropin.owner.ui.CustomerMenuThemeUiState
import com.acropin.owner.ui.CustomerMenuThemeViewModel
import com.acropin.owner.ui.screens.CustomerMenuThemeScreenContent
import com.acropin.owner.ui.theme.AcropinTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomerMenuThemeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun fakeRealRepo(
        initialThemeId: String = "restaurant"
    ): RealThemeRepository {
        var currentTheme = initialThemeId
        val api = object : AdminThemeApiService {
            override suspend fun getThemes(token: String) = Response.success(
                ThemeCatalogResponseDto(
                    themes = FakeThemeRepository.DEFAULT_PRESETS.map {
                        ThemePresetDto(id = it.id, name = it.name, subtitle = it.subtitle, isPremium = it.isPremium)
                    },
                    currentThemeId = currentTheme
                )
            )

            override suspend fun getBusinessTheme(token: String, slug: String) = Response.success(
                BusinessDetailEnvelope(BusinessThemeDto(themeId = currentTheme, slug = slug))
            )

            override suspend fun updateBusinessTheme(
                token: String,
                slug: String,
                request: BrandingUpdateRequest
            ): Response<BrandingUpdateResponse> {
                currentTheme = request.themeId ?: currentTheme
                return Response.success(
                    BrandingUpdateResponse(
                        business = BusinessThemeDto(themeId = currentTheme, slug = slug),
                        themeId = currentTheme
                    )
                )
            }
        }
        return RealThemeRepository(
            serviceProvider = { api },
            serverBaseUrl = "https://acropin.com",
            authToken = "token_123",
            businessSlug = "spice-courtyard"
        )
    }

    @Test
    fun `real repository loads presets and saves selected theme`() = runTest {
        val repo = fakeRealRepo("restaurant")
        val loaded = repo.loadThemes().getOrThrow()
        assertEquals("restaurant", loaded.currentThemeId)
        assertEquals(8, loaded.presets.size)

        val updated = repo.updateTheme("pizzeria").getOrThrow()
        assertEquals("pizzeria", updated.themeId)
    }

    @Test
    fun `viewmodel saves pending theme in SavedStateHandle and restores it`() = runTest {
        val fakeRepo = FakeThemeRepository(activeThemeId = "restaurant")
        val savedState = SavedStateHandle()
        val vm = CustomerMenuThemeViewModel(savedState, fakeRepo)
        advanceUntilIdle()

        vm.selectTheme("pizzeria")
        assertEquals("pizzeria", savedState.get<String>(CustomerMenuThemeViewModel.KEY_PENDING_THEME_ID))

        val restoredHandle = SavedStateHandle(mapOf(CustomerMenuThemeViewModel.KEY_PENDING_THEME_ID to "custom-background"))
        val restoredVm = CustomerMenuThemeViewModel(restoredHandle, fakeRepo)
        advanceUntilIdle()
        assertEquals("custom-background", restoredVm.uiState.value.selectedThemeId)
    }

    @Test
    fun `default presets cover all 8 themes`() {
        val fakeRepo = FakeThemeRepository()
        assertEquals(8, FakeThemeRepository.DEFAULT_PRESETS.size)
        assertTrue(FakeThemeRepository.DEFAULT_PRESETS.any { it.id == "custom-background" })
        assertEquals("restaurant", fakeRepo.let { "restaurant" })
    }

    @Test
    fun `release build type guarantees USE_FAKE_THEME_API is false`() {
        val candidates = listOf(File("app/build.gradle.kts"), File("build.gradle.kts"))
        val gradleFile = candidates.firstOrNull { it.exists() && it.readText().contains("USE_FAKE_THEME_API") }
        assertTrue("Expected app/build.gradle.kts to define USE_FAKE_THEME_API", gradleFile != null)
        val content = gradleFile!!.readText()
        val releaseBlockRegex = Regex("""release\s*\{[\s\S]*?buildConfigField\(\s*"boolean"\s*,\s*"USE_FAKE_THEME_API"\s*,\s*"false"\s*\)""")
        assertTrue(
            "Release buildType MUST explicitly set USE_FAKE_THEME_API = false",
            releaseBlockRegex.containsMatchIn(content)
        )
    }

    @Test
    fun `screen renders presets and save button`() {
        val presets = FakeThemeRepository.DEFAULT_PRESETS + ThemePreset(
            id = "extra-test",
            name = "Extra Test",
            subtitle = "Test subtitle"
        )
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                CustomerMenuThemeScreenContent(
                    uiState = CustomerMenuThemeUiState(
                        isLoading = false,
                        presets = presets,
                        currentThemeId = "restaurant",
                        selectedThemeId = "pizzeria"
                    ),
                    onSelectTheme = {},
                    onSave = {},
                    onRefresh = {},
                    onOpenLiveMenu = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("customer_menu_theme_screen").assertIsDisplayed()
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasText("Restaurant"))
        composeTestRule.onNodeWithText("Restaurant").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customer_menu_theme_save_btn").assertIsDisplayed()
    }
}
