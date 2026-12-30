package com.forpet.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.forpet.app.ui.bookings.BookingChatSheet
import com.forpet.app.ui.theme.ForpetTheme
import org.junit.Rule
import org.junit.Test

/**
 * Starter Compose UI smoke tests (runs under connectedDebugAndroidTest).
 */
class ForpetUiSmokeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bookingChatSheet_rendersTitleAndInput() {
        composeRule.setContent {
            ForpetTheme {
                BookingChatSheet(
                    title = "Deccan Paws",
                    messages = emptyList(),
                    myUid = "user-1",
                    onSend = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText("Deccan Paws").assertIsDisplayed()
        composeRule.onNodeWithText("Write a message...").assertIsDisplayed()
    }
}
