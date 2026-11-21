package com.starnook.app.domain.recommendation

import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private fun place(id: String, name: String, category: PlaceCategory, city: String) = Place(
        id = id,
        name = name,
        category = category,
        cuisines = listOf("Specialty Coffee"),
        tags = listOf("Cozy"),
        countryCode = "MA",
        city = city,
        neighborhood = "Center",
        address = null,
        latitude = 33.57,
        longitude = -7.59,
        priceTier = PriceTier.MODERATE,
        description = "Test place",
        openingHours = null,
        website = null,
        phone = null,
        signatureItems = emptyList(),
        accentColorHex = 0xFFC85A32,
        source = PlaceSource.CURATED_OSM,
    )

    @Test
    fun prioritizesPreferredCategoryAndHomeCity() {
        val places = listOf(
            place("1", "Alpha Restaurant", PlaceCategory.RESTAURANT, "Rabat"),
            place("2", "Beta Cafe", PlaceCategory.CAFE, "Casablanca"),
            place("3", "Gamma Cafe", PlaceCategory.CAFE, "Tangier"),
        )
        val prefs = UserPreferences(
            homeCity = "Casablanca",
            preferredCategories = setOf(PlaceCategory.CAFE),
        )

        val recs = RecommendationEngine.recommendPlaces(
            allPlaces = places,
            preferences = prefs,
            visits = emptyList(),
            savedPlaceIds = emptySet(),
        )
        assertEquals("2", recs.first().place.id)
        assertTrue(recs.first().reason.contains("Cafés"))
    }
}
