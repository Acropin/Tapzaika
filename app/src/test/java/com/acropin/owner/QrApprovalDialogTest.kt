package com.acropin.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.repository.AcropinRepository
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.theme.AcropinTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QrApprovalDialogTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `QR rejection leaves the order available for retry in the dialog`() {
        val viewModel = AcropinOwnerViewModel(AcropinRepository(fastFallbackApiService()))
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                AcropinOwnerApp(viewModel = viewModel, darkTheme = false, onDarkThemeChange = {})
            }
        }
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("attention_section_header"))
        composeTestRule.onNodeWithTag("quick_action_approve_qr").performClick()
        composeTestRule.onNodeWithTag("approve_qr_confirm_ORD-9201").performClick()
        composeTestRule.onNodeWithText("QR approval was not confirmed", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("approve_qr_confirm_ORD-9201").assertIsEnabled()
        assertEquals(OrderStatus.RECEIVED, viewModel.orders.value.first { it.id == "ORD-9201" }.status)
    }
}
