package com.starnook.app.core

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class GrowthAndStoryShareTest {

    @Test
    fun inAppReviewMilestoneRespectsThresholdsCooldownAndCompletedSet() {
        val now = 1_770_000_000_000L
        val fourteenDaysMs = 14L * 24L * 60L * 60L * 1000L

        assertNull(
            InAppReviewCoordinator.resolveEligibleMilestone(
                rankedVisitsCount = 2,
                completedMilestones = emptySet(),
                lastPromptEpochMs = 0L,
                nowEpochMs = now,
            ),
        )
        assertEquals(
            3,
            InAppReviewCoordinator.resolveEligibleMilestone(
                rankedVisitsCount = 3,
                completedMilestones = emptySet(),
                lastPromptEpochMs = 0L,
                nowEpochMs = now,
            ),
        )
        // Blocked inside 14-day cooldown
        assertNull(
            InAppReviewCoordinator.resolveEligibleMilestone(
                rankedVisitsCount = 8,
                completedMilestones = setOf(3),
                lastPromptEpochMs = now - (fourteenDaysMs - 60_000L),
                nowEpochMs = now,
            ),
        )
        // Allowed once 14-day cooldown expires
        assertEquals(
            8,
            InAppReviewCoordinator.resolveEligibleMilestone(
                rankedVisitsCount = 8,
                completedMilestones = setOf(3),
                lastPromptEpochMs = now - fourteenDaysMs,
                nowEpochMs = now,
            ),
        )
        // Never re-triggers completed milestones
        assertNull(
            InAppReviewCoordinator.resolveEligibleMilestone(
                rankedVisitsCount = 25,
                completedMilestones = setOf(3, 8, 20),
                lastPromptEpochMs = 0L,
                nowEpochMs = now,
            ),
        )
    }

    @Test
    fun growthTrackerCapturesUtmPreservesFirstTouchAndClearsOnErase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tracker = GrowthAnalyticsTracker(context)
        tracker.clearAll()

        tracker.recordDeepLinkAttribution(
            Uri.parse("https://safeman-nassiry.github.io/starnook/?place=osm-1&utm_source=instagram&utm_medium=paid_social&utm_campaign=rabat_launch"),
        )
        tracker.recordDeepLinkAttribution(
            Uri.parse("starnook://place/osm-2?utm_source=tiktok&utm_campaign=marrakech_video"),
        )
        tracker.recordMilestone(GrowthAnalyticsTracker.APP_OPEN, nowEpochMs = 1000L)
        tracker.recordMilestone(GrowthAnalyticsTracker.APP_OPEN, nowEpochMs = 2000L)
        tracker.recordMilestone(GrowthAnalyticsTracker.VISIT_RANKED, nowEpochMs = 3000L)

        val snap = tracker.readSnapshot()
        assertEquals("instagram", snap.firstUtmSource)
        assertEquals("paid_social", snap.firstUtmMedium)
        assertEquals("rabat_launch", snap.firstUtmCampaign)
        assertEquals("tiktok", snap.lastUtmSource)
        assertEquals("marrakech_video", snap.lastUtmCampaign)
        assertEquals(2, snap.milestoneCounts[GrowthAnalyticsTracker.APP_OPEN])
        assertEquals(1000L, snap.firstMilestoneTimestamps[GrowthAnalyticsTracker.APP_OPEN])
        assertEquals(1, snap.milestoneCounts[GrowthAnalyticsTracker.VISIT_RANKED])

        tracker.clearAll()
        val wiped = tracker.readSnapshot()
        assertNull(wiped.firstUtmSource)
        assertNull(wiped.lastUtmSource)
        assertTrue(wiped.milestoneCounts.isEmpty())
    }

    @Test
    fun storyShareCardRendererCreates1080x1920PlaceAndTastePngs() {
        val tempDir = Files.createTempDirectory("starnook-story-test").toFile()
        try {
            val place = Place(
                id = "osm-node-1",
                name = "مقهى الأوداية · Café des Oudayas",
                category = PlaceCategory.CAFE,
                cuisines = listOf("Moroccan", "Tea"),
                tags = listOf("Mint Tea", "Ocean View", "Terrace"),
                countryCode = "MA",
                city = "Rabat",
                neighborhood = "Kasbah des Oudayas",
                address = null,
                priceTier = PriceTier.BUDGET,
                description = "Panoramic terrace overlooking the Atlantic and Bouregreg river.",
                latitude = 34.0319,
                longitude = -6.8359,
                openingHours = null,
                website = null,
                phone = null,
                signatureItems = listOf("Atay"),
                accentColorHex = 0xFF0C4137L,
                communityRating = 4.7,
                source = PlaceSource.CURATED_OSM,
            )

            for (theme in StoryCardTheme.entries) {
                val placeCard = StoryShareCardRenderer.renderPlaceStoryCard(
                    exportsDir = tempDir,
                    place = place,
                    categoryLabel = "Café",
                    personalScore = 9.4,
                    highlightDishes = listOf("Mint Tea", "Almond Pastries"),
                    theme = theme,
                    authorHandle = "@anass",
                )
                assertTrue("Card missing for $theme", placeCard.exists())
                assertTrue("Card empty for $theme", placeCard.length() > 1_000L)
                val placeBmp = BitmapFactory.decodeFile(placeCard.absolutePath)
                assertNotNull(placeBmp)
                assertEquals(1080, placeBmp.width)
                assertEquals(1920, placeBmp.height)
                placeBmp.recycle()
            }

            for (theme in StoryCardTheme.entries) {
                val tasteCard = StoryShareCardRenderer.renderTasteProfileStoryCard(
                    exportsDir = tempDir,
                    displayName = "Anass",
                    handle = "@anass",
                    visitedCount = 12,
                    favoritesCount = 5,
                    topCity = "Rabat",
                    topRankedSpots = listOf(
                        Triple("Ty Potes", "Rabat", 9.6),
                        Triple("Bacha Coffee", "Marrakech", 9.3),
                    ),
                    theme = theme,
                )
                assertTrue("Taste card missing for $theme", tasteCard.exists())
                assertTrue("Taste card empty for $theme", tasteCard.length() > 1_000L)
                val tasteBmp = BitmapFactory.decodeFile(tasteCard.absolutePath)
                assertNotNull(tasteBmp)
                assertEquals(1080, tasteBmp.width)
                assertEquals(1920, tasteBmp.height)
                tasteBmp.recycle()
            }
        } finally {
            File(tempDir.absolutePath).deleteRecursively()
        }
    }

    @Test
    fun errorTrackerIgnoresCoroutineCancellationExceptions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tracker = ErrorTracker(context, sentryDsn = "")
        tracker.clearAll()

        tracker.recordErrorSync("test_cancel", kotlinx.coroutines.CancellationException("Job was cancelled"))
        assertTrue("CancellationException must never be recorded", tracker.readRecentEvents().isEmpty())

        tracker.recordErrorSync("test_real", IllegalStateException("Real failure"))
        assertEquals(1, tracker.readRecentEvents().size)
        tracker.clearAll()
    }
}
