package com.starnook.app.data

import android.app.Application
import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.starnook.app.core.SlidingWindowRateLimiter
import com.starnook.app.data.local.ImageStorageManager
import com.starnook.app.data.local.PreferencesStore
import com.starnook.app.data.local.StarNookDatabase
import com.starnook.app.data.local.entity.PlaceEntity
import com.starnook.app.data.repository.StarNookRepository
import com.starnook.app.data.sync.CloudFeedPage
import com.starnook.app.domain.model.AuthProvider
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.RankingTier
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class RoomDatabaseAndConcurrencyTest {

    private lateinit var context: Context
    private lateinit var db: StarNookDatabase
    private lateinit var prefsStore: PreferencesStore
    private lateinit var repo: StarNookRepository

    @Before
    fun setUp() = kotlinx.coroutines.runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, StarNookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsStore = PreferencesStore(context)
        prefsStore.resetAll()
        val rateLimiter = SlidingWindowRateLimiter()
        repo = StarNookRepository(
            context = context,
            database = db,
            preferencesStore = prefsStore,
            imageStorage = ImageStorageManager(context, rateLimiter),
            rateLimiter = rateLimiter,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun ensureSeededAndCollectionRenamePreserveAllChildRows() = runTest {
        repo.ensureSeeded()
        val firstPlace = db.placeDao().observeAllPlaces().first().first()

        // Create user tracking data tied via FK to bundled place
        repo.toggleWantToTry(firstPlace.id)
        repo.toggleFavorite(firstPlace.id)
        repo.setStarRating(firstPlace.id, 5, isSuperstar = true)
        repo.saveVisitWithRanking(
            existingVisitId = null,
            placeId = firstPlace.id,
            visitedAtEpochMs = 1_700_000_000_000L,
            tier = RankingTier.LOVED,
            insertionIndexInTier = 0,
            favoriteDishes = listOf("Mint Tea"),
            tags = listOf("Terrace"),
            privateNote = "Secret note",
            photoPaths = emptyList(),
            companions = "Friends",
        )
        val col = repo.createCollection("Rabat Spots", "Favorites", 0xFF0C4137)
        repo.toggleCollectionMembership(col.id, firstPlace.id)

        // Re-running ensureSeeded (like app restart) and renaming collection MUST NOT cascade-delete child rows
        repo.ensureSeeded()
        repo.renameCollection(col, "Updated Rabat Spots", "Still here")

        assertEquals(1, db.visitDao().getAll().size)
        assertEquals(1, db.postInteractionDao().getAll().size)
        assertEquals(1, db.collectionDao().getMemberships().size)
        assertTrue(db.postInteractionDao().getByPlaceId(firstPlace.id)!!.isSuperstar)
    }

    @Test
    fun concurrentRankingAndInteractionsMaintainConsistentState() = runTest {
        repo.ensureSeeded()
        val places = db.placeDao().observeAllPlaces().first().take(8)
        assertEquals(8, places.size)

        // Launch 8 concurrent visit saves into LOVED tier
        val jobs = places.mapIndexed { idx, place ->
            async {
                repo.saveVisitWithRanking(
                    existingVisitId = null,
                    placeId = place.id,
                    visitedAtEpochMs = 1_700_000_000_000L + idx,
                    tier = RankingTier.LOVED,
                    insertionIndexInTier = 0,
                    favoriteDishes = emptyList(),
                    tags = emptyList(),
                    privateNote = "",
                    photoPaths = emptyList(),
                    companions = "",
                )
            }
        }
        jobs.awaitAll()

        val visits = db.visitDao().getAll().sortedBy { it.rankPositionInTier }
        assertEquals(8, visits.size)
        assertEquals((0..7).toList(), visits.map { it.rankPositionInTier })
        assertTrue(visits.all { it.personalScore != null && it.personalScore in 7.6..9.9 })

        // Concurrent distinct interaction mutations on the same place
        val targetId = places.first().id
        listOf(
            async { repo.toggleFavorite(targetId) },
            async { repo.setStarRating(targetId, 4, isSuperstar = false) },
            async { repo.toggleRepost(targetId) },
        ).awaitAll()

        val interaction = db.postInteractionDao().getByPlaceId(targetId)
        assertNotNull(interaction)
        assertTrue(interaction!!.isFavorited)
        assertEquals(4, interaction.starRating)
        assertTrue(interaction.isReposted)
    }

    @Test
    fun commentAuthorizationAndAtomicLikesAndThreadDeleteWork() = runTest {
        repo.ensureSeeded()
        repo.signIn(
            provider = AuthProvider.GOOGLE,
            displayName = "Salma",
            handle = "@salma",
            identifier = "salma@gmail.com",
        )
        val firstPlace = db.placeDao().observeAllPlaces().first().first()

        // Try deleting a seeded community comment authored by another user -> MUST be denied
        val seedComment = db.placeCommentDao().getAll().firstOrNull()
        assertNotNull(seedComment)
        assertFalse(repo.deleteComment(seedComment!!.id))
        assertNotNull(db.placeCommentDao().getById(seedComment.id))

        // Atomic comment like toggle: 11 toggles -> odd number => liked=true, count=1
        repeat(11) {
            db.placeCommentDao().toggleLikeAtomic(seedComment.id)
        }
        val afterLikes = db.placeCommentDao().getById(seedComment.id)!!
        assertTrue(afterLikes.isLikedByMe)
        assertEquals(1, afterLikes.likeCount)

        // Add own comment + reply and delete parent -> deletes whole thread cleanly
        assertTrue(repo.addComment(firstPlace.id, "Amazing coffee here!"))
        val ownParent = db.placeCommentDao().getAll().first { it.authorHandle == "@salma" }
        // Advance beyond comment minIntervalMs by using DAO directly for reply fixture or testing deletion
        val reply = ownParent.copy(id = "cmt-reply-1", parentCommentId = ownParent.id, body = "Totally agree")
        db.placeCommentDao().upsert(reply)

        assertTrue(repo.deleteComment(ownParent.id))
        assertEquals(null, db.placeCommentDao().getById(ownParent.id))
        assertEquals(null, db.placeCommentDao().getById(reply.id))
    }

    @Test
    fun batchInsertMissingPlacesDoesNotDuplicateOrOverwriteExisting() = runTest {
        val p1 = Place(
            id = "osm-node-1",
            name = "Test Cafe",
            category = PlaceCategory.CAFE,
            cuisines = listOf("Coffee"),
            tags = emptyList(),
            countryCode = "MA",
            city = "Rabat",
            neighborhood = "Agdal",
            address = null,
            latitude = 34.0,
            longitude = -6.8,
            priceTier = PriceTier.MODERATE,
            description = "Nice",
            openingHours = null,
            website = null,
            phone = null,
            signatureItems = emptyList(),
            accentColorHex = 0xFF0C4137,
            source = PlaceSource.OPENSTREETMAP,
        )
        val insertedFirst = db.placeDao().insertMissingPlaces(listOf(PlaceEntity.fromDomain(p1)))
        assertEquals(1, insertedFirst.count { it != -1L })

        val insertedSecond = db.placeDao().insertMissingPlaces(listOf(PlaceEntity.fromDomain(p1.copy(name = "Changed"))))
        assertEquals(0, insertedSecond.count { it != -1L })
        assertEquals("Test Cafe", db.placeDao().getPlaceById("osm-node-1")?.name)
    }

    @Test
    fun allMigrationsFromV1ToV6ExecuteCleanlyAndPreserveRows() = runTest {
        val dbName = "migration_test_v1_to_v6.db"
        context.deleteDatabase(dbName)

        // Create a v1 schema manually and insert a v1 place + visit
        val v1Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `places` (
                                    `id` TEXT NOT NULL PRIMARY KEY,
                                    `name` TEXT NOT NULL,
                                    `category` TEXT NOT NULL,
                                    `cuisines` TEXT NOT NULL,
                                    `tags` TEXT NOT NULL,
                                    `countryCode` TEXT NOT NULL,
                                    `city` TEXT NOT NULL,
                                    `neighborhood` TEXT NOT NULL,
                                    `address` TEXT,
                                    `latitude` REAL NOT NULL,
                                    `longitude` REAL NOT NULL,
                                    `priceTier` TEXT NOT NULL,
                                    `description` TEXT NOT NULL,
                                    `openingHours` TEXT,
                                    `website` TEXT,
                                    `phone` TEXT,
                                    `signatureItems` TEXT NOT NULL,
                                    `accentColorHex` INTEGER NOT NULL,
                                    `source` TEXT NOT NULL,
                                    `sourceExternalId` TEXT,
                                    `createdAtEpochMs` INTEGER NOT NULL
                                )
                                """.trimIndent(),
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_places_city` ON `places` (`city`)")
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_places_category` ON `places` (`category`)")
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_places_name` ON `places` (`name`)")
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `saved_places` (
                                    `placeId` TEXT NOT NULL PRIMARY KEY,
                                    `savedAtEpochMs` INTEGER NOT NULL,
                                    FOREIGN KEY(`placeId`) REFERENCES `places`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `visits` (
                                    `id` TEXT NOT NULL PRIMARY KEY,
                                    `placeId` TEXT NOT NULL,
                                    `visitedAtEpochMs` INTEGER NOT NULL,
                                    `tier` TEXT,
                                    `rankPositionInTier` INTEGER,
                                    `personalScore` REAL,
                                    `favoriteDishes` TEXT NOT NULL,
                                    `tags` TEXT NOT NULL,
                                    `privateNote` TEXT NOT NULL,
                                    `photoPaths` TEXT NOT NULL,
                                    `companions` TEXT NOT NULL,
                                    `updatedAtEpochMs` INTEGER NOT NULL,
                                    FOREIGN KEY(`placeId`) REFERENCES `places`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                                )
                                """.trimIndent(),
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visits_placeId` ON `visits` (`placeId`)")
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visits_tier_rankPositionInTier` ON `visits` (`tier`, `rankPositionInTier`)")
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `collections` (
                                    `id` TEXT NOT NULL PRIMARY KEY,
                                    `title` TEXT NOT NULL,
                                    `description` TEXT NOT NULL,
                                    `accentColorHex` INTEGER NOT NULL,
                                    `createdAtEpochMs` INTEGER NOT NULL,
                                    `updatedAtEpochMs` INTEGER NOT NULL
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `collection_memberships` (
                                    `collectionId` TEXT NOT NULL,
                                    `placeId` TEXT NOT NULL,
                                    `addedAtEpochMs` INTEGER NOT NULL,
                                    PRIMARY KEY(`collectionId`, `placeId`),
                                    FOREIGN KEY(`collectionId`) REFERENCES `collections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                                    FOREIGN KEY(`placeId`) REFERENCES `places`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                                )
                                """.trimIndent(),
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_collection_memberships_placeId` ON `collection_memberships` (`placeId`)")
                            db.execSQL(
                                """
                                INSERT INTO places VALUES (
                                    'p-v1', 'Cafe V1', 'CAFE', '[]', '[]', 'MA', 'Rabat', 'Agdal',
                                    NULL, 34.0, -6.8, 'MODERATE', 'Old place', NULL, NULL, NULL,
                                    '[]', 4279009591, 'USER_ADDED', NULL, 1700000000000
                                )
                                """.trimIndent(),
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                    },
                )
                .build(),
        )
        v1Helper.writableDatabase.close()
        v1Helper.close()

        val migrated = Room.databaseBuilder(context, StarNookDatabase::class.java, dbName)
            .addMigrations(*StarNookDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            val loaded = migrated.placeDao().getPlaceById("p-v1")
            assertNotNull(loaded)
            assertEquals("Cafe V1", loaded!!.name)
            assertEquals(0, migrated.syncOutboxDao().getPendingCount())
        } finally {
            migrated.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun mergeCloudFeedPageInsertsMissingRowsIdempotentlyAndSkipsOrphanComments() = runTest {
        val cloudPlace = Place(
            id = "cloud-rabat-1",
            name = "Cafe Cloud",
            category = PlaceCategory.CAFE,
            cuisines = listOf("Coffee"),
            tags = listOf("Quiet"),
            countryCode = "MA",
            city = "Rabat",
            neighborhood = "Agdal",
            address = null,
            latitude = 34.01,
            longitude = -6.85,
            priceTier = PriceTier.MODERATE,
            description = "Synced from community",
            openingHours = null,
            website = null,
            phone = null,
            signatureItems = emptyList(),
            accentColorHex = 0xFF0C4137,
            source = PlaceSource.USER_ADDED,
        )
        val validComment = PlaceComment(
            id = "cloud-cmt-1",
            placeId = "cloud-rabat-1",
            authorName = "Amina",
            authorHandle = "@amina",
            body = "Love the patio",
            createdAtEpochMs = 1_700_000_005_000L,
        )
        val orphanComment = PlaceComment(
            id = "cloud-cmt-orphan",
            placeId = "non-existent-place",
            authorName = "Ghost",
            authorHandle = "@ghost",
            body = "Should be skipped safely",
            createdAtEpochMs = 1_700_000_006_000L,
        )

        val (insertedPlaces1, insertedComments1) = repo.mergeCloudFeedPage(
            CloudFeedPage(
                places = listOf(cloudPlace),
                comments = listOf(validComment, orphanComment),
                nextCursorEpochMs = cloudPlace.createdAtEpochMs,
                hasMore = false,
            ),
        )
        assertEquals(1, insertedPlaces1)
        assertEquals(1, insertedComments1)
        assertEquals("Cafe Cloud", db.placeDao().getPlaceById("cloud-rabat-1")?.name)
        assertNotNull(db.placeCommentDao().getById("cloud-cmt-1"))
        assertEquals(null, db.placeCommentDao().getById("cloud-cmt-orphan"))

        // Re-merging with an altered place name must NOT overwrite existing local record or duplicate comment
        val (insertedPlaces2, insertedComments2) = repo.mergeCloudFeedPage(
            CloudFeedPage(
                places = listOf(cloudPlace.copy(name = "Overwritten Name")),
                comments = listOf(validComment),
                nextCursorEpochMs = cloudPlace.createdAtEpochMs,
                hasMore = false,
            ),
        )
        assertEquals(0, insertedPlaces2)
        assertEquals(0, insertedComments2)
        assertEquals("Cafe Cloud", db.placeDao().getPlaceById("cloud-rabat-1")?.name)
    }
}
