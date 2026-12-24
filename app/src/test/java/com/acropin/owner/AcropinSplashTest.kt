package com.acropin.owner

import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.acropin.owner.data.repository.AcropinRepository
import com.acropin.owner.startup.NonCriticalServicesInitializer
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.screens.AcropinSplashOverlay
import com.acropin.owner.ui.theme.AcropinTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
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
class AcropinSplashTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `splash displays background, glow, and logo with no text, spinners, or buttons`() {
        var initialized by mutableStateOf(false)
        var finished = false

        composeTestRule.setContent {
            AcropinSplashOverlay(
                isAppInitialized = initialized,
                onSplashFinished = { finished = true },
                reduceMotion = false
            )
        }

        composeTestRule.mainClock.advanceTimeBy(700)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("acropin_splash_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("acropin_splash_background").assertIsDisplayed()
        composeTestRule.onNodeWithTag("acropin_splash_glow").assertIsDisplayed()
        composeTestRule.onNodeWithTag("acropin_splash_logo").assertIsDisplayed()

        // Must contain zero text nodes, zero progress indicators, and zero interactive buttons
        composeTestRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).assertCountEquals(0)
        composeTestRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(0)
        composeTestRule.onAllNodes(hasClickAction()).assertCountEquals(0)
        assertEquals(false, finished)

        // Advance past the 1480ms minimum hold while still uninitialized -> stays displayed
        composeTestRule.mainClock.advanceTimeBy(900)
        composeTestRule.waitForIdle()
        assertEquals(false, finished)

        // Flip initialization complete -> dissolves smoothly over 300ms and calls onSplashFinished
        initialized = true
        composeTestRule.mainClock.advanceTimeBy(450)
        composeTestRule.waitForIdle()
        assertTrue(finished)
    }

    @Test
    fun `reduced motion skips entrance animation and finishes immediately once initialized`() {
        var finished = false

        composeTestRule.setContent {
            AcropinSplashOverlay(
                isAppInitialized = true,
                onSplashFinished = { finished = true },
                reduceMotion = true
            )
        }

        composeTestRule.waitForIdle()
        assertTrue(finished)
    }

    @Test
    fun `app startup shows splash overlay then unmounts it cleanly and fires post-splash callback`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository())
        var postSplashInitTriggered = false
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(
                    viewModel = viewModel,
                    darkTheme = false,
                    onDarkThemeChange = {},
                    showSplashScreen = true,
                    onSplashCompleted = { postSplashInitTriggered = true }
                )
            }
        }

        // Frame 1 (t=0): splash screen is rendered immediately while heavy HomeScreen waits until entrance completes
        composeTestRule.onNodeWithTag("acropin_splash_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_screen").assertDoesNotExist()
        assertFalse(postSplashInitTriggered)

        composeTestRule.mainClock.advanceTimeBy(120)
        composeTestRule.onNodeWithTag("acropin_splash_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("acropin_splash_logo").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_screen").assertDoesNotExist()
        assertFalse(postSplashInitTriggered)

        // Mid-hold (t=900ms): still calmly displaying logo while main content mounts behind it
        composeTestRule.mainClock.advanceTimeBy(780)
        composeTestRule.onNodeWithTag("acropin_splash_screen").assertIsDisplayed()
        assertFalse(postSplashInitTriggered)

        // Complete 1480ms entrance+hold + 300ms fade out
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.mainClock.advanceTimeBy(1200)
        composeTestRule.waitForIdle()

        assertTrue(postSplashInitTriggered)
        composeTestRule.onNodeWithTag("acropin_splash_screen").assertDoesNotExist()
        composeTestRule.onNodeWithTag("acropin_bottom_nav").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()
    }

    @Test
    fun `onCreate deferral check defers non-critical services on cold start and detects restored post-splash state`() {
        assertTrue(MainActivity.shouldDeferNonCriticalServices(savedInstanceState = null, showSplashScreen = true))

        val freshState = Bundle().apply { putBoolean(MainActivity.KEY_SPLASH_DISMISSED, false) }
        assertTrue(MainActivity.shouldDeferNonCriticalServices(savedInstanceState = freshState, showSplashScreen = true))

        val restoredAfterSplash = Bundle().apply { putBoolean(MainActivity.KEY_SPLASH_DISMISSED, true) }
        assertFalse(MainActivity.shouldDeferNonCriticalServices(savedInstanceState = restoredAfterSplash, showSplashScreen = true))
        assertFalse(MainActivity.shouldDeferNonCriticalServices(savedInstanceState = null, showSplashScreen = false))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `non-critical services initializer runs lazily off main sequence and stays idempotent`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val initializer = NonCriticalServicesInitializer(ioDispatcher = dispatcher)
        var warmUpCount = 0

        assertFalse(initializer.isInitialized.value)

        initializer.scheduleAfterSplash(
            context = context,
            scope = this,
            versionName = "1.3",
            versionCode = 4,
            buildTime = "2026-11-17 09:00:00 UTC",
            isDebug = false,
            onWarmUpServices = { warmUpCount++ }
        )
        // Duplicate invocation should be ignored
        initializer.scheduleAfterSplash(
            context = context,
            scope = this,
            versionName = "1.3",
            versionCode = 4,
            buildTime = "2026-11-17 09:00:00 UTC",
            isDebug = false,
            onWarmUpServices = { warmUpCount++ }
        )

        advanceUntilIdle()

        assertTrue(initializer.isInitialized.value)
        assertEquals(1, warmUpCount)
    }
}
