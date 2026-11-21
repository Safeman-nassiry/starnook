package com.starnook.app.data

import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.StarNookBackupPayload
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.domain.model.UserPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupSerializationTest {

    @Test
    fun backupPayloadRoundTripsCleanly() {
        val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
        val payload = StarNookBackupPayload(
            exportedAtEpochMs = 1_700_000_000_000L,
            preferences = UserPreferences(
                onboardingCompleted = true,
                displayName = "Amina",
                handle = "@amina",
                bio = "Coffee & pastries",
                homeCity = "Rabat",
                preferredCategories = setOf(PlaceCategory.CAFE, PlaceCategory.BAKERY),
                themeMode = ThemeMode.DARK,
            ),
            customPlaces = emptyList(),
            savedPlaces = emptyList(),
            visits = emptyList(),
            collections = emptyList(),
            collectionMemberships = emptyList(),
        )
        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<StarNookBackupPayload>(encoded)
        assertEquals(payload, decoded)
    }
}
