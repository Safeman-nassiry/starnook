package com.starnook.app.core

import com.starnook.app.BuildConfig
import com.starnook.app.data.update.AppUpdateManager
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceShareFormatterTest {

    @Test
    fun `formatPlaceShare outputs readable text and valid HTTPS links without broken starnook app domain`() {
        val place = Place(
            id = "osm-node-2872956210",
            name = "Café des Oudayas",
            category = PlaceCategory.CAFE,
            cuisines = listOf("Moroccan", "Tea"),
            tags = listOf("tea", "views"),
            countryCode = "MA",
            city = "Rabat",
            neighborhood = "Kasbah des Oudayas",
            address = "Kasbah des Oudayas, Rabat",
            priceTier = PriceTier.BUDGET,
            description = "Cliffside blue-and-white tables overlooking the Bouregreg river.",
            latitude = 34.0319,
            longitude = -6.8359,
            openingHours = "09:00-21:00",
            website = "",
            phone = "",
            signatureItems = listOf("Mint Tea"),
            accentColorHex = 0xFF1B4332L,
            communityRating = 4.5,
            communityReviewCount = 120,
            source = PlaceSource.CURATED_OSM,
        )

        val sharedGithub = PlaceShareFormatter.formatPlaceShare(
            place = place,
            categoryLabel = "Café",
            personalScore = 9.2,
            highlightCaption = "Mint tea in the Atlantic breeze.",
            appDownloadUrl = AppUpdateManager.DEFAULT_RELEASES_PAGE_URL,
        )
        assertTrue(sharedGithub.contains("Café des Oudayas"))
        assertTrue(sharedGithub.contains("My Score: 9.2/10"))
        assertTrue(sharedGithub.contains("Mint tea in the Atlantic breeze."))
        assertTrue(sharedGithub.contains("https://www.google.com/maps/search/?api=1&query=34.031900,-6.835900"))
        assertTrue(sharedGithub.contains(AppUpdateManager.DEFAULT_RELEASES_PAGE_URL))
        assertFalse("Must never link to dead starnook.app domain", sharedGithub.contains("://starnook.app"))

        val sharedPlay = PlaceShareFormatter.formatPlaceShare(
            place = place,
            categoryLabel = "Café",
            personalScore = 9.2,
            highlightCaption = "Mint tea in the Atlantic breeze.",
            appDownloadUrl = AppUpdateManager.DEFAULT_PLAY_STORE_URL,
        )
        assertTrue(sharedPlay.contains(AppUpdateManager.DEFAULT_PLAY_STORE_URL))
        assertFalse("Must never link to dead starnook.app domain", sharedPlay.contains("://starnook.app"))
    }

    @Test
    fun `formatCreatorProfileShare and defaultDownloadUrl respect flavor and never use dead domain`() {
        val expectedDefault = if (BuildConfig.ALLOW_DIRECT_APK_INSTALL) {
            AppUpdateManager.DEFAULT_RELEASES_PAGE_URL
        } else {
            AppUpdateManager.DEFAULT_PLAY_STORE_URL
        }
        assertEquals(expectedDefault, PlaceShareFormatter.defaultDownloadUrl())

        val shared = PlaceShareFormatter.formatCreatorProfileShare(
            authorName = "Rabat City Guide",
            authorHandle = "@rabat.guides",
            cityFocus = "Rabat",
            spotCount = 14,
            appDownloadUrl = AppUpdateManager.DEFAULT_PLAY_STORE_URL,
        )
        assertTrue(shared.contains("Rabat City Guide (@rabat.guides)"))
        assertTrue(shared.contains("14 curated spots"))
        assertTrue(shared.contains(AppUpdateManager.DEFAULT_PLAY_STORE_URL))
        assertFalse(shared.contains("://starnook.app"))
    }
}
