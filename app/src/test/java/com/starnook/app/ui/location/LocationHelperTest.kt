package com.starnook.app.ui.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationHelperTest {

    @Test
    fun distanceKm_samePointIsZero() {
        val d = LocationHelper.distanceKm(34.0209, -6.8416, 34.0209, -6.8416)
        assertEquals(0.0, d, 0.0001)
    }

    @Test
    fun distanceKm_rabatToCasablancaMatchesRealWorldRange() {
        val d = LocationHelper.distanceKm(34.0209, -6.8416, 33.5731, -7.5898)
        assertTrue("Expected Rabat-Casablanca ~84-90 km, was $d", d in 82.0..92.0)
    }

    @Test
    fun formatDistanceLabel_formatsMetersAndKilometersCleanly() {
        assertEquals("10 m", LocationHelper.formatDistanceLabel(0.005))
        assertEquals("450 m", LocationHelper.formatDistanceLabel(0.453))
        assertEquals("2.4 km", LocationHelper.formatDistanceLabel(2.43))
        assertEquals("14 km", LocationHelper.formatDistanceLabel(14.7))
    }
}
