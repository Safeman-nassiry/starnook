package com.starnook.app.data.remote

import com.starnook.app.core.ErrorTracker
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlin.math.floor

/**
 * Lightweight vector-tile pin metadata extracted directly from `places.pmtiles` on tap
 * so the map bottom preview card opens in < 30ms before the full shard finishes hydrating.
 */
data class GlobalCatalogPinStub(
    val id: String,
    val name: String,
    val category: PlaceCategory,
    val priceTier: PriceTier,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val michelinAward: String? = null,
    val communityRating: Double? = null,
) {
    fun toPlaceholderPlace(): Place = Place(
        id = id,
        name = name.trim().take(120).ifEmpty { "Dining Spot" },
        category = category,
        categories = listOf(category),
        cuisines = listOf(category.displayName),
        tags = listOfNotNull(michelinAward?.let { "Michelin: $it" }),
        countryCode = countryCode.uppercase().take(2).ifEmpty { "US" },
        city = countryCode.uppercase(),
        neighborhood = "",
        address = null,
        latitude = latitude,
        longitude = longitude,
        priceTier = priceTier,
        description = "$name — ${category.displayName}",
        openingHours = null,
        website = null,
        phone = null,
        signatureItems = emptyList(),
        accentColorHex = defaultAccentFor(category),
        source = if (michelinAward != null) PlaceSource.CURATED_OSM else PlaceSource.OPENSTREETMAP,
        sourceExternalId = id,
        communityRating = communityRating,
    )

    companion object {
        fun defaultAccentFor(category: PlaceCategory): Long = when (category) {
            PlaceCategory.CAFE -> 0xFF332620L
            PlaceCategory.RESTAURANT -> 0xFF0C4137L
            PlaceCategory.BAKERY -> 0xFF885425L
            PlaceCategory.DESSERT -> 0xFF7B3D4BL
            PlaceCategory.ROOFTOP -> 0xFF1B3A5CL
            PlaceCategory.STREET_FOOD -> 0xFF993F24L
            PlaceCategory.BRUNCH -> 0xFF47574DL
        }
    }
}

/**
 * Fetches geo-sharded `.json.gz` detail packs from StarNook's Cloudflare R2 CDN:
 *   `{cdnBaseUrl}/shards/{CC}/{floor(lat * 4)}_{floor(lon * 4)}.json.gz`
 *
 * Features:
 * - Deterministic O(1) shard URL computation directly from `(countryCode, lat, lon)` (zero manifest lookup)
 * - Bounded in-memory LRU cache (8 shards) so tapping nearby pins is 0ms instant
 * - Single-flight deduplication so concurrent taps on the same neighborhood share one HTTP call
 * - Graceful offline / 404 handling for regions outside the 11-country catalog
 */
class GlobalCatalogShardService(
    cdnBaseUrl: String,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build(),
    private val errorTracker: ErrorTracker? = null,
) {
    private val baseUrl = cdnBaseUrl.trimEnd('/')
    private val json = Json { ignoreUnknownKeys = true }

    val isConfigured: Boolean = baseUrl.startsWith("https://", ignoreCase = true) ||
        baseUrl.startsWith("http://localhost", ignoreCase = true) ||
        baseUrl.startsWith("http://127.0.0.1", ignoreCase = true)

    val pmTilesUri: String? = if (isConfigured) "pmtiles://$baseUrl/maps/places.pmtiles" else null

    // Bounded LRU cache of parsed shards: shardKey -> Map<placeId, Place>
    private val shardCache = object : LinkedHashMap<String, Map<String, Place>>(MAX_CACHED_SHARDS + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Map<String, Place>>?): Boolean =
            size > MAX_CACHED_SHARDS
    }
    private val cacheLock = Any()
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Map<String, Place>>>()

    fun shardKeyFor(countryCode: String, latitude: Double, longitude: Double): String {
        val cc = countryCode.trim().uppercase()
        val gy = floor(latitude * GRID_SCALE).toInt()
        val gx = floor(longitude * GRID_SCALE).toInt()
        return "$cc/${gy}_$gx"
    }

    fun shardUrlFor(countryCode: String, latitude: Double, longitude: Double): String =
        "$baseUrl/shards/${shardKeyFor(countryCode, latitude, longitude)}.json.gz"

    /**
     * Loads the full [Place] record for a tapped PMTiles pin.
     * Checks the exact coordinate cell first; if a pin sat right on a 0.25° boundary
     * due to MVT pixel quantization, also checks the adjacent cell if needed.
     */
    suspend fun fetchPlaceById(
        placeId: String,
        countryCode: String,
        latitude: Double,
        longitude: Double,
    ): Place? = withContext(Dispatchers.IO) {
        if (!isConfigured || placeId.isBlank() || countryCode.length != 2) return@withContext null
        val cc = countryCode.uppercase()
        if (cc !in SUPPORTED_COUNTRIES) return@withContext null

        val primaryKey = shardKeyFor(cc, latitude, longitude)
        loadShard(primaryKey)[placeId]?.let { return@withContext it }

        // Edge case: pin quantized near a 0.25° cell border -> check nearest neighbor cell
        val latFrac = (latitude * GRID_SCALE) - floor(latitude * GRID_SCALE)
        val lonFrac = (longitude * GRID_SCALE) - floor(longitude * GRID_SCALE)
        val gy = floor(latitude * GRID_SCALE).toInt()
        val gx = floor(longitude * GRID_SCALE).toInt()
        val neighborKeys = buildList {
            if (latFrac < 0.03) add("$cc/${gy - 1}_$gx")
            if (latFrac > 0.97) add("$cc/${gy + 1}_$gx")
            if (lonFrac < 0.03) add("$cc/${gy}_${gx - 1}")
            if (lonFrac > 0.97) add("$cc/${gy}_${gx + 1}")
        }
        for (nk in neighborKeys) {
            loadShard(nk)[placeId]?.let { return@withContext it }
        }
        null
    }

    /**
     * Loads up to [limit] catalog places from the CDN shard(s) covering a map viewport
     * (used when the user taps "Search this area" or jumps to a supported city).
     */
    suspend fun fetchPlacesInBounds(
        south: Double,
        north: Double,
        west: Double,
        east: Double,
        countryHint: String? = null,
        limit: Int = 80,
    ): List<Place> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext emptyList()
        val centerLat = (south + north) / 2.0
        val centerLng = (west + east) / 2.0
        val candidateCountries = buildList {
            countryHint?.uppercase()?.takeIf { it in SUPPORTED_COUNTRIES }?.let(::add)
            inferCandidateCountries(centerLat, centerLng).forEach { if (it !in this) add(it) }
        }
        if (candidateCountries.isEmpty()) return@withContext emptyList()

        val gyMin = floor(minOf(south, north) * GRID_SCALE).toInt()
        val gyMax = floor(maxOf(south, north) * GRID_SCALE).toInt()
        val gxMin = floor(minOf(west, east) * GRID_SCALE).toInt()
        val gxMax = floor(maxOf(west, east) * GRID_SCALE).toInt()
        // Cap shard fan-out to 4 cells max so zoomed-out viewports stay lightweight
        if ((gyMax - gyMin + 1) * (gxMax - gxMin + 1) > 4) {
            val centerResults = ArrayList<Place>(limit)
            for (cc in candidateCountries) {
                val shard = loadShard(shardKeyFor(cc, centerLat, centerLng))
                for (place in shard.values) {
                    if (place.latitude in south..north && place.longitude in west..east) {
                        centerResults += place
                        if (centerResults.size >= limit) return@withContext centerResults
                    }
                }
                if (centerResults.isNotEmpty()) break
            }
            return@withContext centerResults
        }

        val collected = ArrayList<Place>(limit)
        for (cc in candidateCountries) {
            for (gy in gyMin..gyMax) {
                for (gx in gxMin..gxMax) {
                    val shard = loadShard("$cc/${gy}_$gx")
                    for (place in shard.values) {
                        if (place.latitude in south..north && place.longitude in west..east) {
                            collected += place
                            if (collected.size >= limit) return@withContext collected
                        }
                    }
                }
            }
            if (collected.isNotEmpty()) break
        }
        collected
    }

    private suspend fun loadShard(shardKey: String): Map<String, Place> {
        synchronized(cacheLock) {
            shardCache[shardKey]?.let { return it }
        }

        val fresh = CompletableDeferred<Map<String, Place>>()
        val existing = inFlight.putIfAbsent(shardKey, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val loaded = fetchAndParseShardBlocking(shardKey)
            synchronized(cacheLock) {
                shardCache[shardKey] = loaded
            }
            fresh.complete(loaded)
            loaded
        } catch (t: Throwable) {
            fresh.complete(emptyMap())
            errorTracker?.recordError("global_shard_fetch", t, severity = "info")
            emptyMap()
        } finally {
            inFlight.remove(shardKey)
        }
    }

    private fun fetchAndParseShardBlocking(shardKey: String): Map<String, Place> {
        val cc = shardKey.substringBefore("/")
        val request = Request.Builder()
            .url("$baseUrl/shards/$shardKey.json.gz")
            .header("User-Agent", "StarNook/3.8 (Android; R2-Shard-Client)")
            .get()
            .build()

        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return emptyMap()
            val rawBytes = resp.body?.bytes() ?: return emptyMap()
            if (rawBytes.isEmpty() || rawBytes.size > MAX_SHARD_BYTES) return emptyMap()

            val jsonText = if (rawBytes.size >= 2 && rawBytes[0] == 0x1F.toByte() && rawBytes[1] == 0x8B.toByte()) {
                GZIPInputStream(ByteArrayInputStream(rawBytes)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                rawBytes.toString(Charsets.UTF_8)
            }

            val root = json.parseToJsonElement(jsonText) as? JsonObject ?: return emptyMap()
            val parsed = LinkedHashMap<String, Place>(root.size)
            for ((placeId, elem) in root) {
                val obj = elem as? JsonObject ?: continue
                parseShardEntry(placeId, cc, obj)?.let { parsed[placeId] = it }
            }
            return parsed
        }
    }

    private fun parseShardEntry(id: String, countryCode: String, obj: JsonObject): Place? {
        val name = obj.str("n") ?: return null
        val lat = obj.dbl("la") ?: return null
        val lon = obj.dbl("lo") ?: return null
        val primaryCategory = obj.str("c")?.let { raw ->
            PlaceCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        } ?: PlaceCategory.RESTAURANT
        val categories = obj.strList("cs").mapNotNull { raw ->
            PlaceCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        }.ifEmpty { listOf(primaryCategory) }
        val priceTier = obj.str("pt")?.let { raw ->
            PriceTier.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        } ?: PriceTier.MODERATE
        val source = obj.str("sr")?.let { raw ->
            PlaceSource.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        } ?: PlaceSource.OPENSTREETMAP

        val michelin = obj.str("mc")
        val fsa = obj.dbl("fs")
        val tags = buildList {
            addAll(obj.strList("tg"))
            if (michelin != null && none { it.contains("Michelin", ignoreCase = true) }) {
                add("Michelin: $michelin")
            }
            if (fsa != null && fsa >= 5.0 && none { it.contains("FSA", ignoreCase = true) }) {
                add("UK FSA 5/5 Hygiene")
            }
        }.distinct().take(6)

        val photoUrl = obj.str("im")?.takeIf { it.startsWith("https://", ignoreCase = true) }
        val website = obj.str("wb") ?: obj.str("sc")
        val city = obj.str("ci") ?: countryCode

        return Place(
            id = id,
            name = name.take(120),
            category = primaryCategory,
            categories = categories,
            cuisines = obj.strList("cu").ifEmpty { listOf(primaryCategory.displayName) },
            tags = tags,
            countryCode = countryCode,
            city = city.take(48),
            neighborhood = obj.str("nb").orEmpty().take(64),
            address = obj.str("ad"),
            latitude = lat,
            longitude = lon,
            priceTier = priceTier,
            description = obj.str("ds").orEmpty().take(600),
            openingHours = obj.str("hr"),
            website = website,
            phone = obj.str("ph"),
            signatureItems = emptyList(),
            accentColorHex = obj.lng("ac") ?: GlobalCatalogPinStub.defaultAccentFor(primaryCategory),
            source = source,
            sourceExternalId = id,
            photoPaths = listOfNotNull(photoUrl),
            communityRating = obj.dbl("rt"),
            communityReviewCount = obj.intVal("rc"),
            ratingSource = if (obj.dbl("rt") != null) "SCHEMA_ORG_JSONLD" else null,
        )
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }

    private fun JsonObject.dbl(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull

    private fun JsonObject.lng(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.intVal(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.strList(key: String): List<String> =
        (this[key] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
            ?: emptyList()

    companion object {
        const val GRID_SCALE = 4.0
        private const val MAX_CACHED_SHARDS = 8
        private const val MAX_SHARD_BYTES = 12 * 1024 * 1024 // 12 MB safety ceiling

        val SUPPORTED_COUNTRIES: Set<String> = setOf(
            "US", "GB", "FR", "DE", "IT", "ES", "TR", "SA", "AE", "BR", "MA",
        )

        fun isGlobalCatalogPlaceId(placeId: String): Boolean =
            placeId.startsWith("ov:") || placeId.startsWith("osm:") || placeId.startsWith("michelin:")

        /** Coarse bounding-box hint to find which supported country shard(s) cover a lat/lng. */
        fun inferCandidateCountries(lat: Double, lon: Double): List<String> = buildList {
            if (lat in 24.3..49.6 && lon in -125.1..-66.8 || lat in 51.0..71.6 && lon in -170.1..-129.8 || lat in 18.7..22.5 && lon in -160.7..-154.5) add("US")
            if (lat in 49.7..61.0 && lon in -8.8..2.0) add("GB")
            if (lat in 41.2..51.3 && lon in -5.4..9.8) add("FR")
            if (lat in 47.1..55.2 && lon in 5.7..15.2) add("DE")
            if (lat in 35.3..47.2 && lon in 6.5..18.7) add("IT")
            if (lat in 35.8..43.9 && lon in -9.5..4.5 || lat in 27.5..29.6 && lon in -18.3..-13.3) add("ES")
            if (lat in 35.7..42.3 && lon in 25.5..45.0) add("TR")
            if (lat in 16.2..32.3 && lon in 34.4..55.8) add("SA")
            if (lat in 22.5..26.2 && lon in 51.4..56.5) add("AE")
            if (lat in -33.9..5.4 && lon in -74.1..-34.6) add("BR")
            if (lat in 20.6..36.0 && lon in -17.2..-0.9) add("MA")
        }
    }
}
