package com.starnook.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class StarNookUiSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun onboardingCanSkipToSetupAndReachDiscover() {
        // First launch shows Onboarding or Discover if already completed
        val hasSkip = runCatching {
            composeRule.onNodeWithText("Skip").assertIsDisplayed()
            true
        }.getOrDefault(false)

        if (hasSkip) {
            composeRule.onNodeWithText("Skip").performClick()
            composeRule.onNodeWithText("Personalize your nook").assertIsDisplayed()
            composeRule.onNodeWithText("Start Exploring").performClick()
        }

        composeRule.onNodeWithText("Discover").assertIsDisplayed()
        composeRule.onNodeWithText("Lists").assertIsDisplayed()
        composeRule.onNodeWithText("Profile").assertIsDisplayed()
    }
}
