package com.starnook.app.data.remote

import com.starnook.app.core.CostAndQuotaGuard
import com.starnook.app.core.ErrorTracker
import com.starnook.app.core.SlidingWindowRateLimiter
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.ui.location.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Discovers real cafés, restaurants, bakeries, dessert shops, and rooftop lounges
 * across Morocco using Komoot Photon OSM GeoJSON search with automatic fallback to
 * OpenStreetMap Overpass API.
 *
 * Production hardening:
 * - Uses pooled OkHttpClient with bounded timeouts and max 2 MB payload guard.
 * - Parallelizes Photon topic fetches instead of sequential blocking calls.
 * - Escapes Overpass regex metacharacters to prevent regex injection / ReDoS.
 * - Enforces rate limiting, daily quota caps, and short-TTL response caching.
 */
class LivePlaceDiscoveryService(
    private val endpointUrl: String = "https://overpass-api.de/api/interpreter",
    private val photonBaseUrl: String = "https://photon.komoot.io/api/",
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(14, TimeUnit.SECONDS)
        .build(),
    private val rateLimiter: SlidingWindowRateLimiter = SlidingWindowRateLimiter(),
    private val quotaGuard: CostAndQuotaGuard? = null,
    private val errorTracker: ErrorTracker? = null,
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json { ignoreUnknownKeys = true }

    private data class CacheEntry(val places: List<Place>, val expiresAtEpochMs: Long)
    private val responseCache = ConcurrentHashMap<String, CacheEntry>()

    suspend fun fetchPlacesAround(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int = 3500,
        cityHint: String,
        limit: Int = 32,
    ): Result<List<Place>> = withContext(Dispatchers.IO) {
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            return@withContext Result.failure(IllegalArgumentException("Invalid coordinates"))
        }
        val clampedRadius = radiusMeters.coerceIn(800, 12_000)
        val clampedLimit = limit.coerceIn(1, 50)
        val cacheKey = "around:${String.format(Locale.US, "%.3f,%.3f", latitude, longitude)}:$clampedRadius:$cityHint"
        responseCache[cacheKey]?.takeIf { it.expiresAtEpochMs > timeProvider() }?.let {
            return@withContext Result.success(it.places)
        }

        when (val decision = rateLimiter.tryAcquire("live_discovery_around", SlidingWindowRateLimiter.Policies.LIVE_DISCOVERY)) {
            is SlidingWindowRateLimiter.Decision.Denied -> {
                return@withContext Result.failure(RateLimitedException("Discovery throttled, retry in ${(decision.retryAfterMs / 1000).coerceAtLeast(1)}s"))
            }
            SlidingWindowRateLimiter.Decision.Allowed -> Unit
        }

        if (quotaGuard != null && !quotaGuard.tryConsumeOsmCall()) {
            return@withContext Result.failure(RateLimitedException("Daily live discovery quota reached"))
        }

        val photonResult = fetchPhotonAround(
            latitude = latitude,
            longitude = longitude,
            cityHint = cityHint,
            maxRadiusKm = (clampedRadius / 1000.0).coerceAtLeast(8.0),
        )
        if (photonResult.isSuccess && !photonResult.getOrNull().isNullOrEmpty()) {
            val places = photonResult.getOrThrow().take(clampedLimit)
            cacheResult(cacheKey, places)
            return@withContext Result.success(places)
        }

        val lat = String.format(Locale.US, "%.5f", latitude)
        val lon = String.format(Locale.US, "%.5f", longitude)
        val query = """
            [out:json][timeout:10];
            (
              node["amenity"~"^(cafe|restaurant|bakery|fast_food|ice_cream|bar|tea)$"]["name"](around:$clampedRadius,$lat,$lon);
              way["amenity"~"^(cafe|restaurant|bakery|fast_food|ice_cream|bar|tea)$"]["name"](around:$clampedRadius,$lat,$lon);
              node["shop"~"^(bakery|pastry|coffee|confectionery)$"]["name"](around:$clampedRadius,$lat,$lon);
            );
            out center tags $clampedLimit;
        """.trimIndent()
        executeOverpassQuery(query, cityHint).onSuccess { places ->
            if (places.isNotEmpty()) cacheResult(cacheKey, places)
        }
    }

    suspend fun searchPlacesOnline(
        queryText: String,
        centerLatitude: Double,
        centerLongitude: Double,
        cityHint: String,
        limit: Int = 24,
    ): Result<List<Place>> = withContext(Dispatchers.IO) {
        val sanitized = sanitizeSearchInput(queryText)
        if (sanitized.isBlank()) return@withContext Result.success(emptyList())
        if (centerLatitude !in -90.0..90.0 || centerLongitude !in -180.0..180.0) {
            return@withContext Result.failure(IllegalArgumentException("Invalid coordinates"))
        }
        val clampedLimit = limit.coerceIn(1, 40)
        val cacheKey = "search:${sanitized.lowercase()}:$cityHint"
        responseCache[cacheKey]?.takeIf { it.expiresAtEpochMs > timeProvider() }?.let {
            return@withContext Result.success(it.places)
        }

        when (val decision = rateLimiter.tryAcquire("live_discovery_search", SlidingWindowRateLimiter.Policies.LIVE_DISCOVERY)) {
            is SlidingWindowRateLimiter.Decision.Denied -> {
                return@withContext Result.failure(RateLimitedException("Search throttled, retry in ${(decision.retryAfterMs / 1000).coerceAtLeast(1)}s"))
            }
            SlidingWindowRateLimiter.Decision.Allowed -> Unit
        }

        if (quotaGuard != null && !quotaGuard.tryConsumeOsmCall()) {
            return@withContext Result.failure(RateLimitedException("Daily live discovery quota reached"))
        }

        val photonResult = searchPhotonOnline(
            queryText = sanitized,
            centerLatitude = centerLatitude,
            centerLongitude = centerLongitude,
            cityHint = cityHint,
            limit = clampedLimit,
        )
        if (photonResult.isSuccess && !photonResult.getOrNull().isNullOrEmpty()) {
            val places = photonResult.getOrThrow()
            cacheResult(cacheKey, places)
            return@withContext Result.success(places)
        }

        val lat = String.format(Locale.US, "%.5f", centerLatitude)
        val lon = String.format(Locale.US, "%.5f", centerLongitude)
        val regexSafe = escapeOverpassRegexLiteral(sanitized)
        val query = """
            [out:json][timeout:10];
            (
              node["amenity"~"^(cafe|restaurant|bakery|fast_food|ice_cream|bar|tea)$"]["name"~"$regexSafe",i](around:45000,$lat,$lon);
              way["amenity"~"^(cafe|restaurant|bakery|fast_food|ice_cream|bar|tea)$"]["name"~"$regexSafe",i](around:45000,$lat,$lon);
              node["shop"~"^(bakery|pastry|coffee|confectionery)$"]["name"~"$regexSafe",i](around:45000,$lat,$lon);
            );
            out center tags $clampedLimit;
        """.trimIndent()
        executeOverpassQuery(query, cityHint).onSuccess { places ->
            if (places.isNotEmpty()) cacheResult(cacheKey, places)
        }
    }

    private fun cacheResult(key: String, places: List<Place>) {
        if (responseCache.size > 64) {
            val now = timeProvider()
            responseCache.entries.removeIf { it.value.expiresAtEpochMs <= now }
        }
        responseCache[key] = CacheEntry(places = places, expiresAtEpochMs = timeProvider() + CACHE_TTL_MS)
    }

    private fun executeOverpassQuery(overpassQl: String, defaultCity: String): Result<List<Place>> {
        return runCatching {
            val body = FormBody.Builder()
                .add("data", overpassQl)
                .build()
            val req = Request.Builder()
                .url(endpointUrl)
                .post(body)
                .header("Accept", "application/json")
                .header("User-Agent", "StarNookApp/2.0 (https://starnook.app)")
                .build()
            httpClient.newCall(req).execute().use { response ->
                if (response.code == 429) {
                    throw RateLimitedException("Overpass rate limited (429)")
                }
                if (!response.isSuccessful) {
                    error("Overpass HTTP ${response.code}")
                }
                val raw = readBoundedBody(response)
                parseOverpassJson(raw, defaultCity)
            }
        }.onFailure { err ->
            errorTracker?.recordError("overpass_query", err, severity = "warning")
        }
    }

    private suspend fun fetchPhotonAround(
        latitude: Double,
        longitude: Double,
        cityHint: String,
        maxRadiusKm: Double,
    ): Result<List<Place>> = coroutineScope {
        runCatching {
            val topics = listOf("cafe", "restaurant", "bakery")
            val results = topics.map { topic ->
                async(Dispatchers.IO) {
                    val encodedQ = URLEncoder.encode("$topic $cityHint", "UTF-8")
                    val url = "${photonBaseUrl}?q=$encodedQ&lat=$latitude&lon=$longitude&limit=14" +
                        "&osm_tag=amenity:cafe&osm_tag=amenity:restaurant&osm_tag=amenity:bakery&osm_tag=amenity:fast_food&osm_tag=amenity:ice_cream"
                    executePhotonGet(url, cityHint)
                }
            }.awaitAll()

            val collected = LinkedHashMap<String, Place>()
            var lastError: Throwable? = null
            for (res in results) {
                res.onSuccess { list ->
                    list.filter { place ->
                        LocationHelper.distanceKm(latitude, longitude, place.latitude, place.longitude) <= maxRadiusKm
                    }.forEach { place ->
                        collected[place.id] = place
                    }
                }.onFailure { err ->
                    lastError = err
                }
            }
            if (collected.isEmpty() && lastError != null) throw lastError!!
            collected.values.toList()
        }
    }

    private fun searchPhotonOnline(
        queryText: String,
        centerLatitude: Double,
        centerLongitude: Double,
        cityHint: String,
        limit: Int,
    ): Result<List<Place>> {
        val encodedQ = URLEncoder.encode(queryText, "UTF-8")
        val url = "${photonBaseUrl}?q=$encodedQ&lat=$centerLatitude&lon=$centerLongitude&limit=$limit" +
            "&osm_tag=amenity:cafe&osm_tag=amenity:restaurant&osm_tag=amenity:bakery&osm_tag=amenity:fast_food&osm_tag=amenity:ice_cream"
        return executePhotonGet(url, cityHint)
    }

    private fun executePhotonGet(fullUrl: String, defaultCity: String): Result<List<Place>> {
        return runCatching {
            val req = Request.Builder()
                .url(fullUrl)
                .get()
                .header("Accept", "application/json")
                .header("User-Agent", "StarNookApp/2.0 (https://starnook.app)")
                .build()
            httpClient.newCall(req).execute().use { response ->
                if (response.code == 429) {
                    throw RateLimitedException("Photon rate limited (429)")
                }
                if (!response.isSuccessful) {
                    error("Photon HTTP ${response.code}")
                }
                val raw = readBoundedBody(response)
                parsePhotonGeoJson(raw, defaultCity)
            }
        }.onFailure { err ->
            errorTracker?.recordError("photon_get", err, severity = "warning")
        }
    }

    private fun readBoundedBody(response: okhttp3.Response): String {
        val body = response.body ?: return ""
        val contentLength = body.contentLength()
        if (contentLength > MAX_RESPONSE_BYTES) {
            error("Response exceeded max allowed payload ($contentLength bytes)")
        }
        val source = body.source()
        source.request(MAX_RESPONSE_BYTES + 1)
        if (source.buffer.size > MAX_RESPONSE_BYTES) {
            error("Response exceeded max allowed payload (> $MAX_RESPONSE_BYTES bytes)")
        }
        return source.readUtf8()
    }

    fun parsePhotonGeoJson(rawJson: String, defaultCity: String): List<Place> {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val features = root["features"]?.jsonArray ?: return emptyList()
        val accents = listOf(0xFF0C4137L, 0xFF06D6A0L, 0xFF135E4FL, 0xFF287363L, 0xFF1B4D43L)
        val results = mutableListOf<Place>()

        for (feature in features) {
            val obj = feature.jsonObject
            val props = obj["properties"]?.jsonObject ?: continue
            val geom = obj["geometry"]?.jsonObject ?: continue
            val coords = geom["coordinates"]?.jsonArray ?: continue
            if (coords.size < 2) continue

            val lon = coords[0].jsonPrimitive.doubleOrNull ?: continue
            val lat = coords[1].jsonPrimitive.doubleOrNull ?: continue
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
            val name = props["name"]?.jsonPrimitive?.content?.trim() ?: continue
            if (name.isBlank()) continue

            val countryCode = props["countrycode"]?.jsonPrimitive?.content?.uppercase() ?: "MA"
            if (countryCode != "MA") continue

            val osmType = when (props["osm_type"]?.jsonPrimitive?.content?.uppercase()) {
                "W" -> "way"
                "R" -> "relation"
                else -> "node"
            }
            val osmId = props["osm_id"]?.jsonPrimitive?.longOrNull ?: continue
            val osmKey = props["osm_key"]?.jsonPrimitive?.content.orEmpty().lowercase()
            val osmValue = props["osm_value"]?.jsonPrimitive?.content.orEmpty().lowercase()
            val isFoodVenue = (osmKey == "amenity" && osmValue in setOf("cafe", "restaurant", "bakery", "fast_food", "ice_cream", "bar", "tea")) ||
                (osmKey == "shop" && osmValue in setOf("bakery", "pastry", "coffee", "confectionery"))
            if (!isFoodVenue) continue

            val amenity = if (osmKey == "amenity") osmValue else ""
            val shop = if (osmKey == "shop") osmValue else ""
            val categories = resolveCategories(amenity, shop, emptyList(), null)

            val rawCity = props["city"]?.jsonPrimitive?.content?.trim().orEmpty()
            val cleanCity = rawCity.substringBefore(" \u2D4E").substringBefore(" م").trim()
                .ifEmpty { defaultCity }
            val neighborhood = props["locality"]?.jsonPrimitive?.content?.trim()
                ?.substringBefore(" \u2D33")?.substringBefore(" ك")?.substringBefore(" گ")?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: props["district"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
                ?: cleanCity

            val street = props["street"]?.jsonPrimitive?.content?.trim().orEmpty()
            val house = props["housenumber"]?.jsonPrimitive?.content?.trim().orEmpty()
            val address = listOf(house, street).filter { it.isNotEmpty() }.joinToString(" ").ifBlank { null }

            results += Place(
                id = "osm-$osmType-$osmId",
                name = name,
                category = categories.first(),
                categories = categories,
                cuisines = categories.map { it.displayName },
                tags = listOf("Live OSM", cleanCity).distinct(),
                countryCode = "MA",
                city = cleanCity,
                neighborhood = neighborhood,
                address = address,
                latitude = lat,
                longitude = lon,
                priceTier = if (amenity == "fast_food") PriceTier.BUDGET else PriceTier.MODERATE,
                description = "${categories.joinToString(" & ") { it.displayName }} in $neighborhood, $cleanCity.",
                openingHours = null,
                website = null,
                phone = null,
                signatureItems = emptyList(),
                accentColorHex = accents[(osmId % accents.size).toInt().coerceAtLeast(0)],
                source = PlaceSource.OPENSTREETMAP,
                sourceExternalId = "$osmType/$osmId",
                createdAtEpochMs = timeProvider(),
                photoPaths = emptyList(),
                ratingSource = "OpenStreetMap",
            )
        }
        return results
    }

    fun parseOverpassJson(rawJson: String, defaultCity: String): List<Place> {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val elements = root["elements"]?.jsonArray ?: return emptyList()
        val accents = listOf(0xFF0C4137L, 0xFF06D6A0L, 0xFF135E4FL, 0xFF287363L, 0xFF1B4D43L)
        val results = mutableListOf<Place>()

        for (element in elements) {
            val obj = element.jsonObject
            val type = obj["type"]?.jsonPrimitive?.content ?: "node"
            val osmId = obj["id"]?.jsonPrimitive?.longOrNull ?: continue
            val tags = obj["tags"]?.jsonObject ?: continue

            val name = tags["name"]?.jsonPrimitive?.content?.trim()
                ?: tags["name:fr"]?.jsonPrimitive?.content?.trim()
                ?: tags["name:en"]?.jsonPrimitive?.content?.trim()
                ?: continue
            if (name.isBlank()) continue

            val centerObj = obj["center"]?.jsonObject
            val lat = obj["lat"]?.jsonPrimitive?.doubleOrNull
                ?: centerObj?.get("lat")?.jsonPrimitive?.doubleOrNull
                ?: continue
            val lon = obj["lon"]?.jsonPrimitive?.doubleOrNull
                ?: centerObj?.get("lon")?.jsonPrimitive?.doubleOrNull
                ?: continue
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) continue

            val amenity = tags["amenity"]?.jsonPrimitive?.content.orEmpty().lowercase()
            val shop = tags["shop"]?.jsonPrimitive?.content.orEmpty().lowercase()
            val cuisineRaw = tags["cuisine"]?.jsonPrimitive?.content.orEmpty()
            val cuisines = cuisineRaw.split(';', ',')
                .map { token ->
                    token.trim().replace('_', ' ').replaceFirstChar { ch -> ch.titlecase(Locale.US) }
                }
                .filter { it.isNotEmpty() }
                .distinct()

            val categories = resolveCategories(amenity, shop, cuisines, tags["outdoor_seating"]?.jsonPrimitive?.content)
            val city = tags["addr:city"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
                ?: defaultCity
            val neighborhood = tags["addr:suburb"]?.jsonPrimitive?.content?.trim()
                ?: tags["addr:quarter"]?.jsonPrimitive?.content?.trim()
                ?: tags["addr:neighbourhood"]?.jsonPrimitive?.content?.trim()
                ?: city

            val street = tags["addr:street"]?.jsonPrimitive?.content?.trim().orEmpty()
            val houseNumber = tags["addr:housenumber"]?.jsonPrimitive?.content?.trim().orEmpty()
            val address = listOf(houseNumber, street).filter { it.isNotEmpty() }.joinToString(" ")
                .ifBlank { null }

            val phone = tags["phone"]?.jsonPrimitive?.content?.trim()
                ?: tags["contact:phone"]?.jsonPrimitive?.content?.trim()
            val website = (tags["website"]?.jsonPrimitive?.content?.trim()
                ?: tags["contact:website"]?.jsonPrimitive?.content?.trim())
                ?.takeIf { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
            val openingHours = tags["opening_hours"]?.jsonPrimitive?.content?.trim()

            val photoUrls = buildList {
                tags["image"]?.jsonPrimitive?.content?.trim()
                    ?.takeIf { it.startsWith("https://") }
                    ?.let(::add)
                tags["wikimedia_commons"]?.jsonPrimitive?.content?.trim()
                    ?.takeIf { it.startsWith("File:", ignoreCase = true) }
                    ?.let { fileTag ->
                        val fileName = fileTag.substringAfter(':').trim().replace(' ', '_')
                        val encoded = URLEncoder.encode(fileName, "UTF-8").replace("+", "%20")
                        add("https://commons.wikimedia.org/wiki/Special:FilePath/$encoded?width=900")
                    }
            }.distinct()

            val priceTier = when {
                amenity == "fast_food" || shop in setOf("bakery", "pastry") -> PriceTier.BUDGET
                amenity == "bar" -> PriceTier.UPSCALE
                else -> PriceTier.MODERATE
            }

            val description = tags["description"]?.jsonPrimitive?.content?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: buildString {
                    append("${categories.joinToString(" & ") { it.displayName }} in $neighborhood, $city.")
                    if (cuisines.isNotEmpty()) {
                        append(" Known for ${cuisines.take(3).joinToString(", ")}.")
                    }
                }

            val id = "osm-$type-$osmId"
            results += Place(
                id = id,
                name = name,
                category = categories.first(),
                categories = categories,
                cuisines = cuisines.ifEmpty { categories.map { it.displayName } },
                tags = listOf("Live OSM", city).distinct(),
                countryCode = "MA",
                city = city,
                neighborhood = neighborhood,
                address = address,
                latitude = lat,
                longitude = lon,
                priceTier = priceTier,
                description = description,
                openingHours = openingHours,
                website = website,
                phone = phone,
                signatureItems = emptyList(),
                accentColorHex = accents[(osmId % accents.size).toInt().coerceAtLeast(0)],
                source = PlaceSource.OPENSTREETMAP,
                sourceExternalId = "$type/$osmId",
                createdAtEpochMs = timeProvider(),
                photoPaths = photoUrls,
                ratingSource = "OpenStreetMap",
            )
        }
        return results
    }

    private fun resolveCategories(
        amenity: String,
        shop: String,
        cuisines: List<String>,
        outdoorSeating: String?,
    ): List<PlaceCategory> {
        val cats = mutableSetOf<PlaceCategory>()
        when (amenity) {
            "cafe", "tea" -> cats += PlaceCategory.CAFE
            "restaurant" -> cats += PlaceCategory.RESTAURANT
            "bakery" -> cats += PlaceCategory.BAKERY
            "fast_food" -> cats += PlaceCategory.STREET_FOOD
            "ice_cream" -> cats += PlaceCategory.DESSERT
            "bar" -> cats += PlaceCategory.ROOFTOP
        }
        when (shop) {
            "bakery", "pastry" -> cats += PlaceCategory.BAKERY
            "coffee" -> cats += PlaceCategory.CAFE
            "confectionery" -> cats += PlaceCategory.DESSERT
        }
        val lowerCuisines = cuisines.joinToString(" ").lowercase()
        if ("coffee" in lowerCuisines || "tea" in lowerCuisines) cats += PlaceCategory.CAFE
        if ("breakfast" in lowerCuisines || "brunch" in lowerCuisines) cats += PlaceCategory.BRUNCH
        if ("pastry" in lowerCuisines || "bakery" in lowerCuisines || "cake" in lowerCuisines) cats += PlaceCategory.BAKERY
        if ("ice cream" in lowerCuisines || "dessert" in lowerCuisines || "gelato" in lowerCuisines) cats += PlaceCategory.DESSERT
        if ("moroccan" in lowerCuisines || "pizza" in lowerCuisines || "seafood" in lowerCuisines) cats += PlaceCategory.RESTAURANT
        if (outdoorSeating == "yes" && PlaceCategory.RESTAURANT in cats && amenity == "bar") cats += PlaceCategory.ROOFTOP
        return cats.toList().ifEmpty { listOf(PlaceCategory.CAFE) }
    }

    class RateLimitedException(message: String) : IllegalStateException(message)

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private const val MAX_RESPONSE_BYTES = 2L * 1024L * 1024L
        private val REGEX_META_CHARS = Regex("""([\\.*+?()\[\]{}|^$"])""")

        fun sanitizeSearchInput(raw: String): String =
            raw.trim()
                .replace(Regex("[\\r\\n\\t]+"), " ")
                .take(80)

        fun escapeOverpassRegexLiteral(raw: String): String =
            REGEX_META_CHARS.replace(raw) { match -> "\\${match.value}" }
    }
}
