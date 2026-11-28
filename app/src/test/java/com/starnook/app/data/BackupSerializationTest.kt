package com.starnook.app.data

import com.starnook.app.domain.model.AuthProvider
import com.starnook.app.domain.model.LinkedAccount
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PostInteraction
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.StarNookBackupPayload
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.domain.model.ViolationReport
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
            categories = listOf(PlaceCategory.CAFE, PlaceCategory.RESTAURANT),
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
            accentColorHex = 0xFF0C4137,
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
        val interaction = PostInteraction(
            placeId = "user-1",
            isFavorited = true,
            reactionEmoji = "😍",
            starRating = 5,
            isSuperstar = true,
            isReposted = true,
            updatedAtEpochMs = 1_700_000_000_000L,
        )
        val payload = StarNookBackupPayload(
            exportedAtEpochMs = 1_700_000_000_000L,
            preferences = UserPreferences(
                onboardingCompleted = true,
                authProvider = AuthProvider.GOOGLE,
                authIdentifier = "amina@gmail.com",
                isVerified = true,
                verifiedAtEpochMs = 1_700_000_000_000L,
                twoFactorEnabled = true,
                linkedAccounts = listOf(
                    LinkedAccount(
                        provider = AuthProvider.GOOGLE,
                        identifier = "amina@gmail.com",
                        displayName = "Amina",
                        handle = "@amina",
                        isVerified = true,
                        linkedAtEpochMs = 1_700_000_000_000L,
                    ),
                ),
                displayName = "Amina",
                handle = "@amina",
                bio = "Coffee & pastries",
                homeCity = "Rabat",
                preferredCategories = setOf(PlaceCategory.CAFE, PlaceCategory.BAKERY),
                themeMode = ThemeMode.DARK,
                isPrivateAccount = false,
                showTasteScoreOnProfile = true,
                reports = listOf(
                    ViolationReport(
                        id = "rep-1",
                        targetName = "Sample Spot",
                        reason = "Closed venue",
                        details = "Moved address",
                        createdAtEpochMs = 1_700_000_000_000L,
                    ),
                ),
            ),
            customPlaces = listOf(customPlace),
            savedPlaces = emptyList(),
            visits = emptyList(),
            collections = emptyList(),
            collectionMemberships = emptyList(),
            comments = listOf(comment),
            postInteractions = listOf(interaction),
        )
        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<StarNookBackupPayload>(encoded)
        assertEquals(payload, decoded)
    }
}
