package com.starnook.app.data

import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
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
        val customPlace = Place(
            id = "user-1",
            name = "Cafe Atlas",
            category = PlaceCategory.CAFE,
            cuisines = listOf("Coffee"),
            tags = listOf("Cozy"),
            countryCode = "MA",
            city = "Casablanca",
            neighborhood = "Maarif",
            address = null,
            latitude = 33.57,
            longitude = -7.62,
            priceTier = PriceTier.MODERATE,
            description = "Nice patio",
            openingHours = null,
            website = null,
            phone = null,
            signatureItems = emptyList(),
            accentColorHex = 0xFFC85A32,
            source = PlaceSource.USER_ADDED,
            photoPaths = listOf("/data/user/0/com.starnook.app/files/photos/sample.jpg"),
        )
        val comment = PlaceComment(
            id = "cmt-1",
            placeId = "user-1",
            authorName = "Amina",
            authorHandle = "@amina",
            body = "Try the iced matcha!",
            createdAtEpochMs = 1_700_000_000_000L,
        )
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
            customPlaces = listOf(customPlace),
            savedPlaces = emptyList(),
            visits = emptyList(),
            collections = emptyList(),
            collectionMemberships = emptyList(),
            comments = listOf(comment),
        )
        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<StarNookBackupPayload>(encoded)
        assertEquals(payload, decoded)
    }
}
