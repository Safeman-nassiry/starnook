package com.starnook.app.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.starnook.app.core.SlidingWindowRateLimiter
import com.starnook.app.data.local.ImageStorageManager
import com.starnook.app.data.local.PreferencesStore
import com.starnook.app.data.local.StarNookDatabase
import com.starnook.app.data.repository.StarNookRepository
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PriceTier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BackupAndSecurityTest {

    private lateinit var context: Context
    private lateinit var db: StarNookDatabase
    private lateinit var prefsStore: PreferencesStore
    private lateinit var imageStorage: ImageStorageManager
    private lateinit var repo: StarNookRepository

    @Before
    fun setUp() = kotlinx.coroutines.runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, StarNookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsStore = PreferencesStore(context)
        prefsStore.resetAll()
        val limiter = SlidingWindowRateLimiter()
        imageStorage = ImageStorageManager(context, limiter)
        repo = StarNookRepository(
            context = context,
            database = db,
            preferencesStore = prefsStore,
            imageStorage = imageStorage,
            rateLimiter = limiter,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun backupExportVerifiesChecksumAndRestoresCleanly() = runTest {
        repo.ensureSeeded()
        val placeRes = repo.addCustomPlace(
            name = "Atlas Espresso",
            categories = listOf(PlaceCategory.CAFE),
            city = "Rabat",
            neighborhood = "Agdal",
            address = "10 Rue Oukaimeden",
            priceTier = PriceTier.MODERATE,
            cuisines = listOf("Specialty Coffee"),
            description = "Bright roastery",
            latitude = 34.001,
            longitude = -6.848,
        )
        assertTrue(placeRes.isSuccess)
        val created = placeRes.getOrThrow()

        val exported = repo.exportBackupJson()
        assertTrue(exported.contains("starnook-backup-v2"))
        assertTrue(exported.contains("sha256Hex"))

        // Wipe everything, then restore from backup
        repo.deleteAllUserData()
        assertEquals(0, db.placeDao().getUserAddedPlaces().size)

        val restoreResult = repo.importBackupJson(exported)
        assertTrue("Restore failed: ${restoreResult.exceptionOrNull()}", restoreResult.isSuccess)
        val restored = db.placeDao().getPlaceById(created.id)
        assertEquals("Atlas Espresso", restored?.name)
    }

    @Test
    fun tamperedBackupChecksumIsRejected() = runTest {
        val exported = repo.exportBackupJson()
        val tampered = exported.replace("Food Explorer", "Tampered Explorer")
        val result = repo.importBackupJson(tampered)
        assertTrue(result.isFailure)
    }

    @Test
    fun backupImportSanitizesPathTraversalAndUntrustedVerifiedFlag() = runTest {
        val maliciousJson = """
            {
              "schemaVersion": 3,
              "exportedAtEpochMs": 1700000000000,
              "preferences": {
                "onboardingCompleted": true,
                "isVerified": true,
                "avatarPath": "/data/data/com.starnook.app/databases/starnook.db",
                "displayName": "Hacker",
                "handle": "@hacker"
              },
              "customPlaces": [
                {
                  "id": "user-evil-1",
                  "name": "Evil Cafe",
                  "category": "CAFE",
                  "cuisines": [],
                  "tags": [],
                  "countryCode": "MA",
                  "city": "Rabat",
                  "neighborhood": "Center",
                  "address": null,
                  "latitude": 34.0,
                  "longitude": -6.8,
                  "priceTier": "BUDGET",
                  "description": "Test",
                  "openingHours": null,
                  "website": null,
                  "phone": null,
                  "signatureItems": [],
                  "accentColorHex": 4279009591,
                  "source": "USER_ADDED",
                  "photoPaths": ["../../etc/passwd", "https://commons.wikimedia.org/safe.jpg"]
                }
              ],
              "savedPlaces": [],
              "visits": [],
              "collections": [],
              "collectionMemberships": []
            }
        """.trimIndent()

        val result = repo.importBackupJson(maliciousJson)
        assertTrue(result.isSuccess)

        val prefs = repo.preferencesFlow.first()
        assertNull(prefs.avatarPath)
        assertFalse(prefs.isVerified)

        val place = db.placeDao().getPlaceById("user-evil-1")!!
        assertEquals(listOf("https://commons.wikimedia.org/safe.jpg"), place.photoPaths)
    }

    @Test
    fun clearImageCacheKeepsActivePhotosAndDeletesOnlyOrphans() = runTest {
        val activePhoto = File(imageStorage.photosDir, "active_place.webp").apply { writeText("active") }
        val orphanPhoto = File(imageStorage.photosDir, "orphan.webp").apply { writeText("orphan") }

        repo.addCustomPlace(
            name = "Photo Cafe",
            categories = listOf(PlaceCategory.CAFE),
            city = "Rabat",
            neighborhood = "Hassan",
            address = null,
            priceTier = PriceTier.MODERATE,
            cuisines = emptyList(),
            description = "With active photo",
            latitude = 34.02,
            longitude = -6.83,
            photoPaths = listOf(activePhoto.absolutePath),
        )

        repo.clearImageCache()

        assertTrue("Active photo must be preserved", activePhoto.exists())
        assertFalse("Orphan photo must be pruned", orphanPhoto.exists())
    }
}
