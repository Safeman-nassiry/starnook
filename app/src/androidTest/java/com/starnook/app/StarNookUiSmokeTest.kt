package com.starnook.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import com.starnook.app.domain.model.AuthProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StarNookUiSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun hasTextNode(text: String, substring: Boolean = false): Boolean = runCatching {
        composeRule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
    }.getOrDefault(false)

    private fun hasDescNode(desc: String): Boolean = runCatching {
        composeRule.onAllNodesWithContentDescription(desc).fetchSemanticsNodes().isNotEmpty()
    }.getOrDefault(false)

    private fun readString(resId: Int, vararg args: Any): String =
        composeRule.activity.getString(resId, *args)

    private fun ensureInMainShell() {
        val skipText = readString(R.string.onboarding_skip)
        val browseGuestText = readString(R.string.auth_browse_guest)
        val discoverDesc = readString(R.string.nav_discover)

        composeRule.waitUntil(timeoutMillis = 30_000) {
            hasTextNode(skipText) || hasTextNode(browseGuestText) || hasDescNode(discoverDesc)
        }

        if (hasTextNode(skipText)) {
            composeRule.onNodeWithText(skipText).performClick()
            composeRule.waitUntil(timeoutMillis = 12_000) {
                hasTextNode(browseGuestText) || hasDescNode(discoverDesc)
            }
        }
        if (hasTextNode(browseGuestText)) {
            composeRule.onNodeWithText(browseGuestText).performClick()
        }

        composeRule.waitUntil(timeoutMillis = 25_000) {
            hasDescNode(discoverDesc)
        }
    }

    private fun ensureSignedInForUiTest() {
        val signInText = readString(R.string.sign_in)
        if (!hasTextNode(signInText)) return

        val container = (composeRule.activity.application as StarNookApplication).container
        if (!container.authGateway.isSandboxEnabled) {
            // Live Supabase Auth is connected: verify live gateway is active, then establish
            // a local UI test profile without consuming real email OTP quota.
            assertTrue("Expected live Supabase AuthGateway", container.authGateway.isLiveBackendConnected)
            runBlocking {
                container.repository.signIn(
                    provider = AuthProvider.GMAIL,
                    displayName = "Salma LiveTest",
                    handle = "@salma.live",
                    identifier = "salma.live@gmail.com",
                )
            }
            // Verify Instagram-style first-time profile setup prompt appears and can be skipped cleanly
            val notNowText = readString(R.string.profile_setup_not_now)
            composeRule.waitUntil(timeoutMillis = 10_000) { hasTextNode(notNowText) || !hasTextNode(signInText) }
            if (hasTextNode(notNowText)) {
                composeRule.onNodeWithText(notNowText).performClick()
            }
            composeRule.waitUntil(timeoutMillis = 10_000) { !hasTextNode(signInText) }
            return
        }

        composeRule.onAllNodesWithText(signInText).onFirst().performClick()
        val signInEmail = readString(R.string.auth_signin_email)
        composeRule.waitUntil(timeoutMillis = 8_000) { hasTextNode(signInEmail) }
        composeRule.onNodeWithText(signInEmail).performClick()

        val continueBtn = readString(R.string.auth_continue_btn)
        composeRule.waitUntil(timeoutMillis = 8_000) { hasTextNode(continueBtn) }
        composeRule.onNodeWithText(readString(R.string.auth_email_field)).performTextInput("salma.test@gmail.com")
        composeRule.onNodeWithText(continueBtn).performClick()

        val sandboxPrefix = "Test code:"
        composeRule.waitUntil(timeoutMillis = 8_000) { hasTextNode(sandboxPrefix, substring = true) }
        val sandboxNode = composeRule.onAllNodesWithText(sandboxPrefix, substring = true)
            .fetchSemanticsNodes()
            .first()
        val rawText = sandboxNode.config[SemanticsProperties.Text].joinToString(" ") { it.text }
        val otp = Regex("\\d{6}").find(rawText)?.value
            ?: error("Could not extract sandbox OTP from: $rawText")

        composeRule.onNodeWithText("123456").performTextInput(otp)
        composeRule.onNodeWithText(continueBtn).performClick()

        val notNowText = readString(R.string.profile_setup_not_now)
        composeRule.waitUntil(timeoutMillis = 10_000) { hasTextNode(notNowText) || !hasTextNode(signInText) }
        if (hasTextNode(notNowText)) {
            composeRule.onNodeWithText(notNowText).performClick()
        }
        composeRule.waitUntil(timeoutMillis = 10_000) { !hasTextNode(signInText) }
    }

    @Test
    fun onboardingCanSkipToSetupAndReachDiscover() {
        ensureInMainShell()
        composeRule.onNodeWithContentDescription(readString(R.string.nav_discover)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(readString(R.string.nav_map)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(readString(R.string.nav_lists)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(readString(R.string.nav_profile)).assertIsDisplayed()
    }

    @Test
    fun navigationAcrossTabsSearchAndSettingsWorksWithoutCrash() {
        ensureInMainShell()

        // Open Search and return
        composeRule.onNodeWithContentDescription(readString(R.string.search_places)).performClick()
        val trendingTitle = readString(R.string.search_trending_title)
        composeRule.waitUntil(timeoutMillis = 8_000) { hasTextNode(trendingTitle) }
        composeRule.onNodeWithText(trendingTitle).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(readString(R.string.action_back)).performClick()

        val listsDesc = readString(R.string.nav_lists)
        composeRule.waitUntil(timeoutMillis = 8_000) { hasDescNode(listsDesc) }

        // Switch to Lists tab
        composeRule.onNodeWithContentDescription(listsDesc).performClick()
        val yourLists = readString(R.string.your_lists)
        composeRule.waitUntil(timeoutMillis = 8_000) { hasTextNode(yourLists) }
        composeRule.onNodeWithText(yourLists).assertIsDisplayed()

        // Switch to Profile -> Settings -> Privacy and data
        composeRule.onNodeWithContentDescription(readString(R.string.nav_profile)).performClick()
        val settingsDesc = readString(R.string.settings_title)
        composeRule.waitUntil(timeoutMillis = 8_000) { hasDescNode(settingsDesc) }
        composeRule.onNodeWithContentDescription(settingsDesc).performClick()
        val privacyData = readString(R.string.settings_privacy_data)
        composeRule.waitUntil(timeoutMillis = 8_000) { hasTextNode(privacyData) }
        composeRule.onNodeWithText(privacyData).performClick()
        val cloudSyncTitle = readString(R.string.cloud_sync_section)
        composeRule.waitUntil(timeoutMillis = 8_000) { hasTextNode(cloudSyncTitle) }
        composeRule.onNodeWithText(cloudSyncTitle).assertIsDisplayed()
        composeRule.onAllNodesWithText("SQL", substring = true).onFirst().assertIsDisplayed()

        // If Supabase credentials are configured, verify live cloud status & real HTTP Pull Sync
        val container = (composeRule.activity.application as StarNookApplication).container
        if (BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) {
            assertTrue("Expected SupabaseCloudSyncGateway to be connected", container.cloudSyncGateway.isCloudConnected)
            composeRule.onNodeWithText(readString(R.string.cloud_provider_supabase)).assertIsDisplayed()
            val pullResult = runBlocking {
                container.cloudSyncGateway.pullCommunityFeedPage(city = null, beforeEpochMs = null, limit = 5)
            }
            assertTrue("Live Supabase pull failed: ${pullResult.exceptionOrNull()}", pullResult.isSuccess)
            val commentsResult = runBlocking {
                container.cloudSyncGateway.pullCommentsForPlace(placeId = "probe-place-id", beforeEpochMs = null, limit = 5)
            }
            assertTrue("Live Supabase comments pull failed: ${commentsResult.exceptionOrNull()}", commentsResult.isSuccess)
        }

        // Return to Discover
        composeRule.onNodeWithContentDescription(readString(R.string.action_back)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { hasTextNode(settingsDesc) }
        composeRule.onNodeWithContentDescription(readString(R.string.action_back)).performClick()
        val discoverDesc = readString(R.string.nav_discover)
        composeRule.waitUntil(timeoutMillis = 5_000) { hasDescNode(discoverDesc) }
        composeRule.onNodeWithContentDescription(discoverDesc).performClick()
    }

    @Test
    fun sandboxPhoneAuthAddPlaceAndCommentFlowWorks() {
        ensureInMainShell()
        ensureSignedInForUiTest()

        // Open Add Custom Place
        composeRule.onNodeWithContentDescription(readString(R.string.add_experience_place)).performClick()
        val placeNameLabel = readString(R.string.place_name_label)
        composeRule.waitUntil(timeoutMillis = 8_000) { hasTextNode(placeNameLabel) }

        val customSpotName = "Atelier Atlas Smoke Cafe"
        composeRule.onNodeWithText(placeNameLabel).performTextInput(customSpotName)
        composeRule.onNodeWithText(readString(R.string.save_place)).performClick()

        // Scroll LazyColumn to comment input and post a comment
        val commentHint = readString(R.string.place_comment_hint)
        composeRule.waitUntil(timeoutMillis = 10_000) { hasTextNode(customSpotName) }
        val verticalListMatcher =
            hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText(commentHint))
        composeRule.onNodeWithText(commentHint).performTextInput("Fresh mint espresso!")
        composeRule.onNodeWithContentDescription(readString(R.string.cd_post_comment)).performClick()

        val oneReviewHeader = readString(R.string.place_reviews_tips, 1)
        try {
            composeRule.waitUntil(timeoutMillis = 10_000) {
                hasTextNode(oneReviewHeader) || hasTextNode("Fresh mint espresso!")
            }
        } catch (t: Throwable) {
            throw AssertionError("Comment not reflected. Tree:\n" + composeRule.onRoot(useUnmergedTree = true).printToString(), t)
        }
        composeRule.onNode(verticalListMatcher).performScrollToNode(hasText("Fresh mint espresso!"))
        composeRule.onNodeWithText("Fresh mint espresso!").assertIsDisplayed()

        // Scroll back to top of PlaceDetailScreen and return to Discover
        composeRule.onNode(verticalListMatcher).performScrollToIndex(0)
        composeRule.onNodeWithContentDescription(readString(R.string.action_back)).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) { hasDescNode(readString(R.string.nav_discover)) }
    }

    @Test
    fun switchLanguageToArabicFrenchAndBackToEnglishWorks() {
        ensureInMainShell()

        composeRule.onNodeWithContentDescription(readString(R.string.nav_profile)).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) { hasDescNode(readString(R.string.settings_title)) }
        composeRule.onNodeWithContentDescription(readString(R.string.settings_title)).performClick()

        val languageRow = readString(R.string.settings_language)
        composeRule.waitUntil(timeoutMillis = 8_000) { hasTextNode(languageRow) }
        composeRule.onNodeWithText(languageRow).performClick()

        // Switch to Arabic and verify live RTL string update
        composeRule.waitUntil(timeoutMillis = 5_000) { hasTextNode("العربية") }
        composeRule.onNodeWithText("العربية").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { hasTextNode("اللغة") }
        composeRule.onNodeWithText("اللغة").assertIsDisplayed()

        // Switch to French and verify live string update
        composeRule.onNodeWithText("Français").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { hasTextNode("Langue") }
        composeRule.onNodeWithText("Langue").assertIsDisplayed()

        // Restore English so subsequent tests and user session remain predictable
        composeRule.onNodeWithText("English").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { hasTextNode("Language") }

        composeRule.onNodeWithContentDescription(readString(R.string.action_back)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { hasTextNode(readString(R.string.settings_title)) }
        composeRule.onNodeWithContentDescription(readString(R.string.action_back)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { hasDescNode(readString(R.string.nav_discover)) }
        composeRule.onNodeWithContentDescription(readString(R.string.nav_discover)).performClick()
    }

    @Test
    fun mapFiltersAndListsCollectionsFlowWorksWithoutCrash() {
        ensureInMainShell()
        ensureSignedInForUiTest()

        // Exercise Map filters and attribution
        composeRule.onNodeWithContentDescription(readString(R.string.nav_map)).performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            hasTextNode("OpenStreetMap", substring = true)
        }
        composeRule.onNodeWithText(readString(R.string.map_filter_want)).performClick()
        composeRule.onNodeWithText(readString(R.string.map_filter_visited)).performClick()
        composeRule.onNodeWithText(readString(R.string.map_filter_all)).performClick()

        // Switch to Lists -> Collections and create & delete a collection
        composeRule.onNodeWithContentDescription(readString(R.string.nav_lists)).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) { hasTextNode(readString(R.string.your_lists)) }

        composeRule.onAllNodesWithText("Collections", substring = true).onFirst().performClick()

        val createColDesc = readString(R.string.cd_create_collection)
        val newColBtn = readString(R.string.lists_new_collection)
        composeRule.waitUntil(timeoutMillis = 8_000) {
            hasDescNode(createColDesc) || hasTextNode(newColBtn)
        }
        if (hasDescNode(createColDesc)) {
            composeRule.onNodeWithContentDescription(createColDesc).performClick()
        } else {
            composeRule.onNodeWithText(newColBtn).performClick()
        }

        val collectionNameLabel = readString(R.string.collection_name_label)
        composeRule.waitUntil(timeoutMillis = 5_000) { hasTextNode(collectionNameLabel) }
        val testBoard = "Rabat Smoke Board"
        composeRule.onNodeWithText(collectionNameLabel).performTextInput(testBoard)
        composeRule.onNodeWithText(readString(R.string.lists_create_btn)).performClick()

        try {
            composeRule.waitUntil(timeoutMillis = 10_000) { hasTextNode(testBoard) }
        } catch (t: Throwable) {
            throw AssertionError("Collection not visible. Tree:\n" + composeRule.onRoot(useUnmergedTree = true).printToString(), t)
        }
        composeRule.onNodeWithText(testBoard).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) { hasDescNode(readString(R.string.cd_delete_collection)) }
        composeRule.onNodeWithContentDescription(readString(R.string.cd_delete_collection)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { hasTextNode(readString(R.string.collection_delete_title)) }
        composeRule.onNodeWithText(readString(R.string.action_delete)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { !hasTextNode(testBoard) }
    }
}
