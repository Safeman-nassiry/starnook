package com.starnook.app.data.remote

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.starnook.app.core.CloudSessionTokens
import com.starnook.app.core.SessionTokenStorage
import com.starnook.app.data.local.ImageStorageManager
import com.starnook.app.data.local.PreferencesStore
import com.starnook.app.data.local.StarNookDatabase
import com.starnook.app.data.local.entity.SyncOutboxEntity
import com.starnook.app.data.repository.StarNookRepository
import com.starnook.app.data.sync.SupabaseCloudSyncGateway
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.util.zip.GZIPOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class GlobalCatalogAndInsertOnTouchTest {

    private lateinit var server: MockWebServer
    private lateinit var db: StarNookDatabase

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start(InetAddress.getByName("127.0.0.1"), 0)
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            StarNookDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
        server.shutdown()
    }

    private fun mockBaseUrl(): String = "http://127.0.0.1:${server.port}"

    private fun gzipBytes(text: String): Buffer {
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        return Buffer().write(baos.toByteArray())
    }

    private class InMemoryTokenStorage : SessionTokenStorage {
        var current: CloudSessionTokens? = null
        override fun saveSession(tokens: CloudSessionTokens) { current = tokens }
        override fun readSession(): CloudSessionTokens? = current
        override fun clearSession() { current = null }
    }

    @Test
    fun shardKeyComputationMatchesQuarterDegreeFloorGrid() {
        val service = GlobalCatalogShardService(cdnBaseUrl = "https://cdn.example.com")
        // Paris (48.8566, 2.3522) -> floor(195.4264)=195, floor(9.4088)=9
        assertEquals("FR/195_9", service.shardKeyFor("fr", 48.8566, 2.3522))
        // New York SoHo (40.7233, -74.0030) -> floor(162.8932)=162, floor(-296.012)=-297
        assertEquals("US/162_-297", service.shardKeyFor("US", 40.7233, -74.0030))
        assertEquals("pmtiles://https://cdn.example.com/maps/places.pmtiles", service.pmTilesUri)
    }

    @Test
    fun shardServiceDecodesGzipJsonAndServesSecondLookupFromLruCache() = runTest {
        val shardPayload = """
            {
              "ov:paris-1": {
                "n": "Septime",
                "c": "RESTAURANT",
                "cu": ["French", "Contemporary"],
                "tg": ["Outdoor Seating"],
                "ci": "Paris",
                "nb": "11e",
                "ad": "80 Rue de Charonne",
                "la": 48.8536,
                "lo": 2.3806,
                "pt": "FINE_DINING",
                "ds": "Inventive seasonal neo-bistro in the 11th.",
                "hr": "Tu-Fr 12:15-14:00, 19:30-22:00",
                "wb": "https://septime-charonne.fr",
                "ph": "+33 1 43 67 38 29",
                "im": "https://septime-charonne.fr/hero.jpg",
                "rt": 4.8,
                "rc": 340,
                "mc": "1 Star",
                "ac": 4279009591,
                "sr": "CURATED_OSM"
              }
            }
        """.trimIndent()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/gzip")
                .setBody(gzipBytes(shardPayload)),
        )

        val service = GlobalCatalogShardService(cdnBaseUrl = mockBaseUrl())
        val first = service.fetchPlaceById("ov:paris-1", "FR", 48.8536, 2.3806)
        assertNotNull(first)
        assertEquals("Septime", first!!.name)
        assertEquals("Paris", first.city)
        assertEquals(PriceTier.FINE_DINING, first.priceTier)
        assertEquals("https://septime-charonne.fr/hero.jpg", first.photoPaths.firstOrNull())
        assertEquals(4.8, first.communityRating!!, 0.01)
        assertTrue(first.tags.any { it.contains("Michelin: 1 Star") })

        // Second lookup in same shard must hit in-memory LRU cache (0 additional HTTP requests)
        val second = service.fetchPlaceById("ov:paris-1", "FR", 48.8536, 2.3806)
        assertEquals(first, second)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun browseGlobalPinStaysLocal_interactionEnqueuesInsertOnTouchBeforeChildRow() = runTest {
        val shardPayload = """
            {
              "ov:nyc-cafe-1": {
                "n": "La Cabra SoHo",
                "c": "CAFE",
                "cu": ["Specialty Coffee", "Bakery"],
                "tg": ["Wi-Fi"],
                "ci": "New York",
                "nb": "East Village",
                "ad": "152 2nd Ave",
                "la": 40.7294,
                "lo": -73.9873,
                "pt": "MODERATE",
                "ds": "Nordic coffee roaster and cardamom bun bakery.",
                "hr": "Mo-Su 07:30-19:00",
                "im": "https://lacabra.dk/soho.jpg",
                "ac": 4281541664,
                "sr": "CURATED_OSM"
              }
            }
        """.trimIndent()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/gzip")
                .setBody(gzipBytes(shardPayload)),
        )

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val shardService = GlobalCatalogShardService(cdnBaseUrl = mockBaseUrl())
        val repo = StarNookRepository(
            context = context,
            database = db,
            preferencesStore = PreferencesStore(context),
            imageStorage = ImageStorageManager(context),
            globalCatalogShardService = shardService,
        )

        val stub = GlobalCatalogPinStub(
            id = "ov:nyc-cafe-1",
            name = "La Cabra SoHo",
            category = PlaceCategory.CAFE,
            priceTier = PriceTier.MODERATE,
            countryCode = "US",
            latitude = 40.7294,
            longitude = -73.9873,
        )

        // 1. Tapping/browsing hydrates full details into Room with ZERO Supabase outbox writes
        val hydrated = repo.hydrateGlobalCatalogPin(stub)
        assertEquals("New York", hydrated.city)
        assertEquals("152 2nd Ave", hydrated.address)
        assertEquals(0, db.syncOutboxDao().getPendingCount())

        // 2. Saving triggers Insert-on-Touch: CATALOG_PLACE is enqueued STRICTLY BEFORE SAVED_PLACE
        repo.toggleWantToTry("ov:nyc-cafe-1")
        val batch = db.syncOutboxDao().getReadyBatch(Long.MAX_VALUE, limit = 10)
        assertEquals(2, batch.size)
        assertEquals("CATALOG_PLACE", batch[0].entityType)
        assertEquals("ov:nyc-cafe-1", batch[0].entityId)
        assertEquals("SAVED_PLACE", batch[1].entityType)
        assertTrue(batch[0].createdAtEpochMs < batch[1].createdAtEpochMs)

        // 3. Subsequent interaction (favorite) does NOT duplicate CATALOG_PLACE
        repo.toggleFavorite("ov:nyc-cafe-1")
        val batchAfterFav = db.syncOutboxDao().getReadyBatch(Long.MAX_VALUE, limit = 10)
        assertEquals(1, batchAfterFav.count { it.entityType == "CATALOG_PLACE" })
    }

    @Test
    fun supabaseCloudSyncDispatchesCatalogPlaceToHydrateRpc() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("true"))

        val tokenStorage = InMemoryTokenStorage().apply {
            saveSession(CloudSessionTokens("user-uuid-1", "jwt-access-123", "jwt-refresh-456", Long.MAX_VALUE))
        }
        val gateway = SupabaseCloudSyncGateway(
            supabaseUrl = mockBaseUrl(),
            supabaseAnonKey = "anon-key",
            tokenStorage = tokenStorage,
            allowInsecureLocalhostForTesting = true,
        )
        val place = Place(
            id = "ov:dubai-1",
            name = "Orfali Bros",
            category = PlaceCategory.RESTAURANT,
            categories = listOf(PlaceCategory.RESTAURANT),
            cuisines = listOf("Modern Middle Eastern"),
            tags = listOf("Michelin: 1 Star"),
            countryCode = "AE",
            city = "Dubai",
            neighborhood = "Jumeirah",
            address = null,
            latitude = 25.2141,
            longitude = 55.2528,
            priceTier = PriceTier.FINE_DINING,
            description = "Contemporary bistro in Wasl 51.",
            openingHours = null,
            website = null,
            phone = null,
            signatureItems = emptyList(),
            accentColorHex = 0xFF0C4137L,
            source = PlaceSource.CURATED_OSM,
            photoPaths = listOf("https://orfalibros.com/hero.jpg"),
        )
        val outboxItem = SyncOutboxEntity(
            id = "sync-cat-1",
            entityType = "CATALOG_PLACE",
            entityId = place.id,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = Json.encodeToString(place),
            idempotencyKey = "CATALOG_PLACE:${place.id}",
            createdAtEpochMs = 1000L,
        )

        val outcomes = gateway.syncOutboxBatch(listOf(outboxItem))
        assertEquals(1, outcomes.size)
        assertTrue(outcomes.first().success)

        val recorded = server.takeRequest()
        assertEquals("/rest/v1/rpc/hydrate_catalog_place", recorded.path)
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("\"p_id\":\"ov:dubai-1\""))
        assertTrue(body.contains("\"p_country_code\":\"AE\""))
        assertTrue(body.contains("\"p_price_tier\":\"FINE_DINING\""))
        assertTrue(body.contains("\"p_source\":\"CURATED_OSM\""))
    }
}
