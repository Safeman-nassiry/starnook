package com.starnook.app.core

import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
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

        val shared = PlaceShareFormatter.formatPlaceShare(
            place = place,
            categoryLabel = "Café",
            personalScore = 9.2,
            highlightCaption = "Mint tea in the Atlantic breeze.",
        )

        assertTrue(shared.contains("Café des Oudayas"))
        assertTrue(shared.contains("My Score: 9.2/10"))
        assertTrue(shared.contains("Mint tea in the Atlantic breeze."))
        assertTrue(shared.contains("https://www.google.com/maps/search/?api=1&query=34.031900,-6.835900"))
        assertTrue(shared.contains("https://github.com/Safeman-nassiry/starnook/releases/latest"))
        assertFalse("Must never link to dead starnook.app domain", shared.contains("starnook.app"))
    }

    @Test
    fun `formatCreatorProfileShare never includes broken starnook app domain`() {
        val shared = PlaceShareFormatter.formatCreatorProfileShare(
            authorName = "Rabat City Guide",
            authorHandle = "@rabat.guides",
            cityFocus = "Rabat",
            spotCount = 14,
        )
        assertTrue(shared.contains("Rabat City Guide (@rabat.guides)"))
        assertTrue(shared.contains("14 curated spots"))
        assertTrue(shared.contains("https://github.com/Safeman-nassiry/starnook/releases/latest"))
        assertFalse(shared.contains("starnook.app"))
    }
}
