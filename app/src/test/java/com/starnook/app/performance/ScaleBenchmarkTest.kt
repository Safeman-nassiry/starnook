package com.starnook.app.performance

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.starnook.app.data.local.StarNookDatabase
import com.starnook.app.data.local.entity.PlaceCommentEntity
import com.starnook.app.data.local.entity.PlaceEntity
import com.starnook.app.data.local.entity.VisitEntity
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.domain.recommendation.RecommendationEngine
import com.starnook.app.ui.StarNookUiState
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.system.measureTimeMillis
import kotlin.time.Duration.Companion.seconds

/**
 * Local scale & performance benchmarks evaluating StarNook's Room storage,
 * O(1) indexed UI state lookups, and recommendation computation across
 * 100 / 1,000 / 10,000 entity tiers.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ScaleBenchmarkTest {

    private lateinit var db: StarNookDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, StarNookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun benchmark100And1000And10000CatalogAndIndexedLookups() = runTest(timeout = 120.seconds) {
        val tiers = listOf(100, 1_000, 10_000)
        for (count in tiers) {
            val places = (1..count).map { idx ->
                Place(
                    id = "bench-place-$idx",
                    name = "Spot #$idx",
                    category = PlaceCategory.entries[idx % PlaceCategory.entries.size],
                    cuisines = listOf("Moroccan", "Coffee"),
                    tags = listOf("Terrace"),
                    countryCode = "MA",
                    city = if (idx % 2 == 0) "Rabat" else "Casablanca",
                    neighborhood = "Center",
                    address = null,
                    latitude = 34.0 + (idx % 100) * 0.001,
                    longitude = -6.8 - (idx % 100) * 0.001,
                    priceTier = PriceTier.MODERATE,
                    description = "Benchmark venue",
                    openingHours = null,
                    website = null,
                    phone = null,
                    signatureItems = emptyList(),
                    accentColorHex = 0xFF0C4137,
                    source = PlaceSource.OPENSTREETMAP,
                    communityRating = 4.0 + ((idx % 10) * 0.1),
                )
            }

            val insertMs = measureTimeMillis {
                places.chunked(500).forEach { chunk ->
                    db.placeDao().insertMissingPlaces(chunk.map { PlaceEntity.fromDomain(it) })
                }
            }

            val visits = (1..(count / 5).coerceAtLeast(10)).map { idx ->
                VisitEntity(
                    id = "bench-visit-$idx",
                    placeId = "bench-place-$idx",
                    visitedAtEpochMs = 1_700_000_000_000L + idx,
                    tier = RankingTier.LOVED,
                    rankPositionInTier = idx - 1,
                    personalScore = 9.0,
                    favoriteDishes = listOf("Espresso"),
                    tags = emptyList(),
                    privateNote = "",
                    photoPaths = emptyList(),
                    companions = "",
                    updatedAtEpochMs = 1_700_000_000_000L + idx,
                )
            }
            db.visitDao().upsertAll(visits)

            val comments = (1..(count / 2).coerceAtLeast(20)).map { idx ->
                PlaceCommentEntity(
                    id = "bench-cmt-$idx",
                    placeId = "bench-place-${(idx % count) + 1}",
                    authorName = "User $idx",
                    authorHandle = "@user$idx",
                    body = "Great espresso!",
                    createdAtEpochMs = 1_700_000_000_000L + idx,
                )
            }
            db.placeCommentDao().upsertAll(comments)

            val domainVisits = visits.map { it.toDomain() }
            val visitsByPlace = domainVisits.groupBy { it.placeId }
            val uiState = StarNookUiState(
                isReady = true,
                places = places,
                placesById = places.associateBy { it.id },
                visits = domainVisits,
                visitsByPlaceId = visitsByPlace,
                preferences = UserPreferences(
                    homeCity = "Rabat",
                    preferredCategories = setOf(PlaceCategory.CAFE),
                ),
            )

            val lookupMs = measureTimeMillis {
                places.forEach { uiState.stateFor(it) }
            }
            val recMs = measureTimeMillis {
                val recs = RecommendationEngine.recommendPlaces(
                    allPlaces = places,
                    preferences = uiState.preferences,
                    visits = domainVisits,
                    savedPlaceIds = emptySet(),
                )
                assertEquals(12, recs.size)
            }

            println("SCALE_BENCHMARK count=$count insertMs=$insertMs stateForAllMs=$lookupMs recMs=$recMs")
            assertTrue("Indexed stateFor over $count places should finish under 2000ms (was ${lookupMs}ms)", lookupMs < 2000)
            assertTrue("RecommendationEngine over $count places should finish under 2000ms (was ${recMs}ms)", recMs < 2000)

            db.clearAllTables()
        }
    }
}
