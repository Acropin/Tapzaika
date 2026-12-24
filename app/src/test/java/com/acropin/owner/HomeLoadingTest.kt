package com.acropin.owner

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.acropin.owner.ui.screens.rememberHomeSkeleton
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeLoadingTest {
    @get:Rule val compose = createComposeRule()

    @Test fun slowEmptyLoadSurvivesSkeletonAndDoesNotLoop() = checkLoad(false)
    @Test fun failedLoadStopsUntilManualRefreshOrTenantChange() = checkLoad(true)

    private fun checkLoad(failure: Boolean) {
        val loading = mutableStateOf(false)
        val tenant = mutableStateOf("first")
        val response = CompletableDeferred<Unit>()
        val status = mutableStateOf("Starting")
        var requests = 0
        var completed = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val skeleton = rememberHomeSkeleton("session", tenant.value, "https://example.test",
                connected = true, isLoading = loading.value, hasContent = false) {
                requests++
                loading.value = true
                try {
                    response.await()
                    status.value = if (failure) "Unavailable" else "Empty"
                    completed++
                } finally {
                    loading.value = false
                }
            }
            Text(if (skeleton) "Loading" else status.value)
        }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Loading").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, requests)
            assertEquals(0, completed)
            response.complete(Unit)
        }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText(if (failure) "Unavailable" else "Empty").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, requests)
            assertEquals(1, completed)
            compose.mainClock.autoAdvance = true
            tenant.value = "second"
        }
        compose.mainClock.advanceTimeBy(600)
        compose.runOnIdle { assertEquals(2, requests) }
    }
}
