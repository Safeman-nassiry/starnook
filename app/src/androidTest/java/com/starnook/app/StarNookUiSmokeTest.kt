package com.starnook.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class StarNookUiSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun hasTextNode(text: String): Boolean = runCatching {
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }.getOrDefault(false)

    @Test
    fun onboardingCanSkipToSetupAndReachDiscover() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            hasTextNode("Skip") || hasTextNode("Discover")
        }

        if (hasTextNode("Skip")) {
            composeRule.onNodeWithText("Skip").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                hasTextNode("Start Exploring")
            }
            composeRule.onNodeWithText("Start Exploring").performClick()
        }

        composeRule.waitUntil(timeoutMillis = 10_000) {
            hasTextNode("Discover")
        }
        composeRule.onNodeWithText("Discover").assertIsDisplayed()
        composeRule.onNodeWithText("Lists").assertIsDisplayed()
        composeRule.onNodeWithText("Profile").assertIsDisplayed()
    }
}
