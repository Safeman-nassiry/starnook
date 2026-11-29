package com.starnook.app.ui.screens

import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.ui.MapViewportState
import com.starnook.app.ui.components.optimizeImageUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MapAndImageOptimizationTest {

    @Test
    fun optimizeImageUrlDownscalesWikimediaThumbnailsOnlyInThumbnailMode() {
        val wiki960 = "https://upload.wikimedia.org/wikipedia/commons/thumb/2/25/Kasbah.JPG/960px-Kasbah.JPG"
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/thumb/2/25/Kasbah.JPG/400px-Kasbah.JPG",
            optimizeImageUrl(wiki960, thumbnailMode = true),
        )
        assertEquals(wiki960, optimizeImageUrl(wiki960, thumbnailMode = false))

        val external = "https://www.foundouk.com/images/rooftop.jpg"
        assertEquals(external, optimizeImageUrl(external, thumbnailMode = true))
    }

    @Test
    fun mapMarkerIconIdsDistinguishEveryCategoryAndSavedState() {
        val stdIds = PlaceCategory.entries.map {
            MapMarkerIconFactory.iconIdFor(it, isSaved = false, isVisited = false, isSelected = false)
        }.toSet()
        assertEquals(PlaceCategory.entries.size, stdIds.size)

        val cafeStd = MapMarkerIconFactory.iconIdFor(PlaceCategory.CAFE, isSaved = false, isVisited = false, isSelected = false)
        val cafeSaved = MapMarkerIconFactory.iconIdFor(PlaceCategory.CAFE, isSaved = true, isVisited = false, isSelected = false)
        val cafeSelected = MapMarkerIconFactory.iconIdFor(PlaceCategory.CAFE, isSaved = true, isVisited = false, isSelected = true)
        assertNotEquals(cafeStd, cafeSaved)
        assertNotEquals(cafeSaved, cafeSelected)
    }

    @Test
    fun mapViewportStateRetainsExactCameraCoordinatesZoomAndSelection() {
        val saved = MapViewportState(
            latitude = 31.6295,
            longitude = -7.9811,
            zoom = 16.4,
            selectedCity = "Marrakech",
            filterName = "WANT_TO_TRY",
            selectedPlaceId = "osm-node-123",
        )
        assertEquals(31.6295, saved.latitude, 0.0001)
        assertEquals(-7.9811, saved.longitude, 0.0001)
        assertEquals(16.4, saved.zoom, 0.0001)
        assertEquals("osm-node-123", saved.selectedPlaceId)
    }
}
