package com.acropin.owner

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.acropin.owner.data.local.OwnerPreferencesStore
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.repository.AcropinRepository
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.screens.SettingsScreen
import com.acropin.owner.ui.theme.AcropinTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StaleBuildSafeguardTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `debug build stamp reset clears stale SharedPreferences only when build stamp changes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = OwnerPreferencesStore(context)
        store.saveSettings(RestaurantSettings(name = "Stale Old Bistro", themeId = "cafe"))
        context.getSharedPreferences("acropin_owner_appearance", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("dark_theme", true)
            .commit()
        val staleDbFile = context.getDatabasePath("acropin_owner.db")
        staleDbFile.parentFile?.mkdirs()
        staleDbFile.writeText("stale-db")
        assertTrue(staleDbFile.exists())

        // First launch of a new build stamp wipes old prefs and stale Room DB
        val resetFirst = MainActivity.resetDebugPrefsIfBuildChanged(
            context = context,
            currentStamp = "4|2026-11-16 07:15:00 UTC",
            isDebugBuild = true
        )
        assertTrue(resetFirst)
        assertFalse(staleDbFile.exists())
        val freshSettings = OwnerPreferencesStore(context).loadSettings(RestaurantSettings())
        assertEquals("Tapzaika Bistro & Lounge", freshSettings.name)
        assertEquals("restaurant", freshSettings.themeId)
        assertFalse(
            context.getSharedPreferences("acropin_owner_appearance", Context.MODE_PRIVATE)
                .getBoolean("dark_theme", false)
        )

        // Subsequent launch of the SAME build stamp preserves user changes
        OwnerPreferencesStore(context).saveSettings(RestaurantSettings(name = "Updated Cafe"))
        val resetSameBuild = MainActivity.resetDebugPrefsIfBuildChanged(
            context = context,
            currentStamp = "4|2026-11-16 07:15:00 UTC",
            isDebugBuild = true
        )
        assertFalse(resetSameBuild)
        assertEquals(
            "Updated Cafe",
            OwnerPreferencesStore(context).loadSettings(RestaurantSettings()).name
        )

        // Newer build stamp clears again
        val resetNewBuild = MainActivity.resetDebugPrefsIfBuildChanged(
            context = context,
            currentStamp = "4|2026-11-16 07:16:00 UTC",
            isDebugBuild = true
        )
        assertTrue(resetNewBuild)
        assertEquals(
            "Tapzaika Bistro & Lounge",
            OwnerPreferencesStore(context).loadSettings(RestaurantSettings()).name
        )
    }

    @Test
    fun `settings bottom footer displays BuildConfig VERSION_NAME and BUILD_TIME`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository())
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                SettingsScreen(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_version_footer"))

        composeTestRule.onNodeWithTag("settings_version_footer")
            .assertIsDisplayed()
            .assertTextContains(BuildConfig.VERSION_NAME, substring = true)
            .assertTextContains(BuildConfig.BUILD_TIME, substring = true)
    }
}
