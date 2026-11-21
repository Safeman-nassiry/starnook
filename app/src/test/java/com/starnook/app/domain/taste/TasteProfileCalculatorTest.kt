package com.starnook.app.domain.taste

import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.Visit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TasteProfileCalculatorTest {

    private fun place(id: String, category: PlaceCategory, city: String) = Place(
        id = id,
        name = "Place $id",
        category = category,
        cuisines = listOf("Moroccan"),
        tags = emptyList(),
        countryCode = "MA",
        city = city,
        neighborhood = "Center",
        address = null,
        latitude = 33.57,
        longitude = -7.59,
        priceTier = PriceTier.MODERATE,
        description = "Desc",
        openingHours = null,
        website = null,
        phone = null,
        signatureItems = emptyList(),
        accentColorHex = 0xFFC85A32,
        source = PlaceSource.OPENSTREETMAP,
    )

    @Test
    fun emptyVisitsReturnsEmptySummaryWithNullAverage() {
        val summary = TasteProfileCalculator.compute(
            placesById = emptyMap(),
            visits = emptyList(),
            wantToTryCount = 3,
            collectionsCount = 1,
        )
        assertEquals(0, summary.visitedCount)
        assertEquals(3, summary.wantToTryCount)
        assertEquals(1, summary.collectionsCount)
        assertNull(summary.averagePersonalScore)
    }

    @Test
    fun aggregatesCategoriesCitiesAndDishesCorrectly() {
        val p1 = place("p1", PlaceCategory.CAFE, "Casablanca")
        val p2 = place("p2", PlaceCategory.CAFE, "Rabat")
        val p3 = place("p3", PlaceCategory.BAKERY, "Casablanca")

        val visits = listOf(
            Visit("v1", "p1", 100L, RankingTier.LOVED, 0, 9.2, listOf("Cortado", "Croissant"), emptyList(), "", emptyList()),
            Visit("v2", "p2", 200L, RankingTier.GOOD, 0, 6.8, listOf("Cortado"), emptyList(), "", emptyList()),
            Visit("v3", "p3", 300L, RankingTier.LOVED, 1, 8.0, listOf("Almond Tart"), emptyList(), "", emptyList()),
        )

        val summary = TasteProfileCalculator.compute(
            placesById = mapOf("p1" to p1, "p2" to p2, "p3" to p3),
            visits = visits,
            wantToTryCount = 2,
            collectionsCount = 1,
        )
        assertEquals(3, summary.visitedCount)
        assertEquals(8.0, summary.averagePersonalScore!!, 0.001)
        assertEquals(PlaceCategory.CAFE, summary.topCategories.first().category)
        assertEquals(2, summary.topCategories.first().count)
        assertEquals("Casablanca", summary.topCities.first().city)
        assertEquals("Cortado" to 2, summary.topDishes.first())
    }
}
