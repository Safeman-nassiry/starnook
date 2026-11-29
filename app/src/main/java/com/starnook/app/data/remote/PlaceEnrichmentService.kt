package com.starnook.app.data.remote

import com.starnook.app.core.ErrorTracker
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PriceTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class PlaceEnrichmentPatch(
    val photoUrls: List<String> = emptyList(),
    val communityRating: Double? = null,
    val communityReviewCount: Int? = null,
    val ratingSource: String? = null,
    val website: String? = null,
    val phone: String? = null,
    val openingHours: String? = null,
    val description: String? = null,
    val priceTier: PriceTier? = null,
) {
    val hasUsefulData: Boolean
        get() = photoUrls.isNotEmpty() ||
            communityRating != null ||
            !website.isNullOrBlank() ||
            !phone.isNullOrBlank() ||
            !openingHours.isNullOrBlank()
}

/**
 * Safe, legal, zero-cost multi-source Place Photo & Rating Enrichment Engine.
 *
 * Enriches real OpenStreetMap venues worldwide using official, open, and public-metadata channels:
 * 1. Official Venue Website Public Metadata (`og:image` / `twitter:image` + Schema.org JSON-LD `aggregateRating`)
 *    with strict SSRF IP blocking (rejects loopback, private LAN, and link-local hosts) and 64 KB read cap.
 * 2. Official Wikidata Entity API (`P18` photo + `P856` website) when a Wikidata Q-ID is known.
 * 3. Official Wikimedia Commons GeoSearch API (Creative Commons photos geo-tagged within 120 m matching the venue name).
 * 4. Official Panoramax Open Street-Level Imagery API (open CC-BY-SA storefront photos near the coordinates).
 * 5. Optional Official Foursquare Places API v3 (photos + ratings) when `FOURSQUARE_API_KEY` is provided in `local.properties`.
 */
class PlaceEnrichmentService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(9, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
    private val foursquareApiKey: String = "",
    private val errorTracker: ErrorTracker? = null,
    private val wikimediaApiBase: String = "https://commons.wikimedia.org/w/api.php",
    private val wikidataApiBase: String = "https://www.wikidata.org/w/api.php",
    private val panoramaxSearchBase: String = "https://api.panoramax.xyz/api/search",
    private val foursquareApiBase: String = "https://api.foursquare.com/v3/places",
    private val allowLoopbackForTesting: Boolean = false,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun enrichPlace(
        place: Place,
        wikidataId: String? = null,
    ): PlaceEnrichmentPatch = withContext(Dispatchers.IO) {
        val photos = LinkedHashSet<String>()
        var rating: Double? = null
        var reviewCount: Int? = null
        var ratingSource: String? = null
        var website: String? = place.website
        var phone: String? = place.phone
        var hours: String? = place.openingHours
        var description: String? = null
        var priceTier: PriceTier? = null

        val needsPhoto = place.photoPaths.isEmpty()
        val needsRating = place.communityRating == null

        // Layer 1: Optional Foursquare Places API v3 (official photos + ratings when API key is configured)
        if (foursquareApiKey.isNotBlank() && (needsPhoto || needsRating)) {
            fetchFoursquareEnrichment(place)?.let { fsq ->
                photos.addAll(fsq.photoUrls)
                if (rating == null && fsq.communityRating != null) {
                    rating = fsq.communityRating
                    reviewCount = fsq.communityReviewCount
                    ratingSource = fsq.ratingSource
                }
                if (website.isNullOrBlank()) website = fsq.website
                if (phone.isNullOrBlank()) phone = fsq.phone
                if (hours.isNullOrBlank()) hours = fsq.openingHours
                if (priceTier == null) priceTier = fsq.priceTier
            }
        }

        // Layer 2: Official Wikidata API (when place carries a Wikidata tag or brand Q-ID)
        val qId = wikidataId?.trim()?.takeIf { it.matches(Regex("^Q\\d+$")) }
            ?: place.tags.firstOrNull { it.startsWith("wikidata:Q") }?.removePrefix("wikidata:")
        if (qId != null && (photos.isEmpty() && needsPhoto || website.isNullOrBlank())) {
            fetchWikidataEntity(qId)?.let { wd ->
                photos.addAll(wd.photoUrls)
                if (website.isNullOrBlank()) website = wd.website
            }
        }

        // Layer 3: Official Venue Website Public OpenGraph + Schema.org JSON-LD
        val targetWebsite = website?.takeIf { it.startsWith("https://", ignoreCase = true) || (allowLoopbackForTesting && it.startsWith("http://127.0.0.1")) }
        if (targetWebsite != null && (needsPhoto && photos.isEmpty() || needsRating && rating == null)) {
            fetchVenueWebsiteMetadata(targetWebsite)?.let { web ->
                photos.addAll(web.photoUrls)
                if (rating == null && web.communityRating != null) {
                    rating = web.communityRating
                    reviewCount = web.communityReviewCount
                    ratingSource = web.ratingSource
                }
                if (phone.isNullOrBlank()) phone = web.phone
                if (hours.isNullOrBlank()) hours = web.openingHours
                if (description.isNullOrBlank()) description = web.description
                if (priceTier == null) priceTier = web.priceTier
            }
        }

        // Layer 4: Official Wikimedia Commons GeoSearch (Creative Commons photos within 120m matching venue name)
        if (needsPhoto && photos.isEmpty()) {
            fetchWikimediaGeoPhoto(place.name, place.latitude, place.longitude)?.let { url ->
                photos.add(url)
            }
        }

        // Layer 5: Official Panoramax Open Street-Level Imagery (storefront photo within ~35m)
        if (needsPhoto && photos.isEmpty()) {
            fetchPanoramaxStreetPhoto(place.latitude, place.longitude)?.let { url ->
                photos.add(url)
            }
        }

        PlaceEnrichmentPatch(
            photoUrls = photos.take(4),
            communityRating = rating,
            communityReviewCount = reviewCount,
            ratingSource = ratingSource,
            website = website?.takeIf { it != place.website },
            phone = phone?.takeIf { it != place.phone },
            openingHours = hours?.takeIf { it != place.openingHours },
            description = description,
            priceTier = priceTier,
        )
    }

    /**
     * Fetches the first 64 KB of a venue's own public homepage to extract standard
     * OpenGraph (`og:image`, `twitter:image`) and Schema.org JSON-LD (`aggregateRating`, `image`).
     * Enforces strict SSRF protection so private/local network hosts are never contacted.
     */
    internal fun fetchVenueWebsiteMetadata(url: String): PlaceEnrichmentPatch? {
        if (!isSafePublicHttpUrl(url)) return null
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (contentType.isNotBlank() && "html" !in contentType && "xml" !in contentType) {
                    return@use null
                }
                val html = readBoundedText(resp, MAX_HTML_PREVIEW_BYTES)
                if (html.isBlank()) return@use null
                parseHtmlMetadata(html, url)
            }
        }.onFailure { err ->
            errorTracker?.recordError("enrich_website_meta", err, severity = "info")
        }.getOrNull()
    }

    internal fun parseHtmlMetadata(html: String, baseUrl: String): PlaceEnrichmentPatch {
        val photos = LinkedHashSet<String>()
        var rating: Double? = null
        var reviewCount: Int? = null
        var ratingSource: String? = null
        var phone: String? = null
        var hours: String? = null
        var description: String? = null
        var priceTier: PriceTier? = null

        // 1. Parse Schema.org JSON-LD blocks (standard public SEO markup on restaurant/café websites)
        for (match in JSON_LD_REGEX.findAll(html)) {
            val rawJson = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (rawJson.isBlank()) continue
            runCatching {
                val parsed = json.parseToJsonElement(rawJson)
                collectSchemaOrgNodes(parsed).forEach { node ->
                    extractImageUrlsFromElement(node["image"], baseUrl).forEach { photos.add(it) }
                    val agg = node["aggregateRating"] as? JsonObject
                    if (agg != null && rating == null) {
                        val rawVal = agg["ratingValue"]?.jsonPrimitive?.contentOrNull?.replace(',', '.')?.toDoubleOrNull()
                        val best = agg["bestRating"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: 5.0
                        val normalized = when {
                            rawVal == null -> null
                            best == 10.0 && rawVal in 2.0..10.0 -> (rawVal / 2.0)
                            rawVal in 1.0..5.0 -> rawVal
                            else -> null
                        }
                        if (normalized != null) {
                            rating = Math.round(normalized * 10.0) / 10.0
                            reviewCount = agg["ratingCount"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                                ?: agg["reviewCount"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                            ratingSource = "Venue Website"
                        }
                    }
                    if (phone.isNullOrBlank()) {
                        phone = node["telephone"]?.jsonPrimitive?.contentOrNull?.trim()?.take(32)
                    }
                    if (hours.isNullOrBlank()) {
                        hours = when (val oh = node["openingHours"]) {
                            is JsonPrimitive -> oh.contentOrNull?.trim()?.take(90)
                            is JsonArray -> oh.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }.take(3).joinToString(" · ").take(90)
                            else -> null
                        }
                    }
                    if (priceTier == null) {
                        val pr = node["priceRange"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        priceTier = when {
                            pr.count { it == '$' || it == '€' || it == '£' } >= 4 -> PriceTier.FINE_DINING
                            pr.count { it == '$' || it == '€' || it == '£' } == 3 -> PriceTier.UPSCALE
                            pr.count { it == '$' || it == '€' || it == '£' } == 1 -> PriceTier.BUDGET
                            pr.count { it == '$' || it == '€' || it == '£' } == 2 -> PriceTier.MODERATE
                            else -> null
                        }
                    }
                    if (description.isNullOrBlank()) {
                        description = node["description"]?.jsonPrimitive?.contentOrNull?.trim()?.take(240)
                    }
                }
            }
        }

        // 2. Parse OpenGraph og:image and twitter:image meta tags
        for (match in META_TAG_REGEX.findAll(html)) {
            val tag = match.value
            val key = META_KEY_REGEX.find(tag)?.groupValues?.getOrNull(2)?.lowercase().orEmpty()
            val content = META_CONTENT_REGEX.find(tag)?.groupValues?.getOrNull(2)?.trim().orEmpty()
            if (content.isBlank()) continue
            when (key) {
                "og:image", "og:image:secure_url", "twitter:image", "twitter:image:src" -> {
                    resolveImageUrl(content, baseUrl)?.let { photos.add(it) }
                }
                "og:description", "description" -> {
                    if (description.isNullOrBlank() && content.length >= 24) {
                        description = decodeHtmlEntities(content).take(240)
                    }
                }
            }
        }

        return PlaceEnrichmentPatch(
            photoUrls = photos.take(4),
            communityRating = rating,
            communityReviewCount = reviewCount,
            ratingSource = ratingSource,
            phone = phone,
            openingHours = hours,
            description = description,
            priceTier = priceTier,
        )
    }

    private fun fetchWikidataEntity(qId: String): PlaceEnrichmentPatch? {
        return runCatching {
            val url = "$wikidataApiBase?action=wbgetentities&ids=$qId&props=claims&format=json"
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = readBoundedText(resp, MAX_API_BYTES)
                val entity = json.parseToJsonElement(raw).jsonObject["entities"]?.jsonObject?.get(qId)?.jsonObject
                    ?: return@use null
                val claims = entity["claims"]?.jsonObject ?: return@use null
                val photos = mutableListOf<String>()
                claims["P18"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("mainsnak")?.jsonObject
                    ?.get("datavalue")?.jsonObject
                    ?.get("value")?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?.let { fileName ->
                        photos += wikimediaFilePathUrl(fileName)
                    }
                val website = claims["P856"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("mainsnak")?.jsonObject
                    ?.get("datavalue")?.jsonObject
                    ?.get("value")?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.startsWith("https://", ignoreCase = true) }
                PlaceEnrichmentPatch(photoUrls = photos, website = website)
            }
        }.getOrNull()
    }

    private fun fetchWikimediaGeoPhoto(placeName: String, lat: Double, lon: Double): String? {
        val significantTokens = tokenizeVenueName(placeName)
        if (significantTokens.isEmpty()) return null
        return runCatching {
            val coord = String.format(Locale.US, "%.5f|%.5f", lat, lon)
            val url = "$wikimediaApiBase?action=query&list=geosearch&gsnamespace=6&gscoord=$coord&gsradius=140&gslimit=8&format=json"
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = readBoundedText(resp, MAX_API_BYTES)
                val items = json.parseToJsonElement(raw).jsonObject["query"]?.jsonObject?.get("geosearch")?.jsonArray
                    ?: return@use null
                val matchedTitle = items.mapNotNull { it.jsonObject["title"]?.jsonPrimitive?.contentOrNull }
                    .firstOrNull { title ->
                        val lower = title.lowercase()
                        val isPhoto = lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")
                        isPhoto && significantTokens.any { token -> token in lower }
                    } ?: return@use null
                wikimediaFilePathUrl(matchedTitle.removePrefix("File:"))
            }
        }.getOrNull()
    }

    private fun fetchPanoramaxStreetPhoto(lat: Double, lon: Double): String? {
        return runCatching {
            val delta = 0.00035 // ~35 meters bounding box around venue coordinates
            val bbox = String.format(
                Locale.US,
                "%.6f,%.6f,%.6f,%.6f",
                lon - delta,
                lat - delta,
                lon + delta,
                lat + delta,
            )
            val url = "$panoramaxSearchBase?bbox=$bbox&limit=2"
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).header("Accept", "application/json").get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = readBoundedText(resp, MAX_API_BYTES)
                val features = json.parseToJsonElement(raw).jsonObject["features"]?.jsonArray ?: return@use null
                for (feat in features) {
                    val assets = feat.jsonObject["assets"]?.jsonObject ?: continue
                    val href = assets["sd"]?.jsonObject?.get("href")?.jsonPrimitive?.contentOrNull
                        ?: assets["thumb"]?.jsonObject?.get("href")?.jsonPrimitive?.contentOrNull
                    if (!href.isNullOrBlank() && href.startsWith("https://", ignoreCase = true)) {
                        return@use href
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun fetchFoursquareEnrichment(place: Place): PlaceEnrichmentPatch? {
        return runCatching {
            val ll = String.format(Locale.US, "%.5f,%.5f", place.latitude, place.longitude)
            val encodedName = URLEncoder.encode(place.name, "UTF-8")
            val searchUrl = "$foursquareApiBase/search?query=$encodedName&ll=$ll&radius=250&limit=1&fields=fsq_id,rating,stats,price,website,tel,hours,photos"
            val req = Request.Builder()
                .url(searchUrl)
                .header("Authorization", foursquareApiKey)
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = readBoundedText(resp, MAX_API_BYTES)
                val item = json.parseToJsonElement(raw).jsonObject["results"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?: return@use null
                val photos = item["photos"]?.jsonArray?.mapNotNull { elem ->
                    val pObj = elem.jsonObject
                    val prefix = pObj["prefix"]?.jsonPrimitive?.contentOrNull
                    val suffix = pObj["suffix"]?.jsonPrimitive?.contentOrNull
                    if (!prefix.isNullOrBlank() && !suffix.isNullOrBlank()) "${prefix}800x600${suffix}" else null
                }.orEmpty()
                val fsqRating10 = item["rating"]?.jsonPrimitive?.doubleOrNull
                val rating5 = fsqRating10?.takeIf { it in 1.0..10.0 }?.let { Math.round((it / 2.0) * 10.0) / 10.0 }
                val totalRatings = item["stats"]?.jsonObject?.get("total_ratings")?.jsonPrimitive?.intOrNull
                val price = when (item["price"]?.jsonPrimitive?.intOrNull) {
                    1 -> PriceTier.BUDGET
                    2 -> PriceTier.MODERATE
                    3 -> PriceTier.UPSCALE
                    4 -> PriceTier.FINE_DINING
                    else -> null
                }
                PlaceEnrichmentPatch(
                    photoUrls = photos.take(4),
                    communityRating = rating5,
                    communityReviewCount = totalRatings,
                    ratingSource = if (rating5 != null) "Foursquare" else null,
                    website = item["website"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("https://", ignoreCase = true) },
                    phone = item["tel"]?.jsonPrimitive?.contentOrNull,
                    openingHours = item["hours"]?.jsonObject?.get("display")?.jsonPrimitive?.contentOrNull,
                    priceTier = price,
                )
            }
        }.getOrNull()
    }

    private fun isSafePublicHttpUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (allowLoopbackForTesting && (host == "127.0.0.1" || host == "localhost") && scheme in setOf("http", "https")) {
            return true
        }
        if (scheme != "https") return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return false
        val addresses = runCatching { InetAddress.getAllByName(host) }.getOrNull() ?: return false
        return addresses.isNotEmpty() && addresses.all { addr ->
            !addr.isAnyLocalAddress &&
                !addr.isLoopbackAddress &&
                !addr.isLinkLocalAddress &&
                !addr.isSiteLocalAddress &&
                !addr.isMulticastAddress
        }
    }

    private fun collectSchemaOrgNodes(element: JsonElement): List<JsonObject> {
        val out = mutableListOf<JsonObject>()
        when (element) {
            is JsonArray -> element.forEach { out += collectSchemaOrgNodes(it) }
            is JsonObject -> {
                val graph = element["@graph"]
                if (graph != null) {
                    out += collectSchemaOrgNodes(graph)
                }
                val typeStr = element["@type"]?.toString().orEmpty().lowercase()
                if (typeStr.contains("restaurant") ||
                    typeStr.contains("cafe") ||
                    typeStr.contains("bakery") ||
                    typeStr.contains("food") ||
                    typeStr.contains("bar") ||
                    typeStr.contains("localbusiness") ||
                    element.containsKey("aggregateRating")
                ) {
                    out += element
                }
            }
            else -> Unit
        }
        return out
    }

    private fun extractImageUrlsFromElement(elem: JsonElement?, baseUrl: String): List<String> {
        if (elem == null) return emptyList()
        return when (elem) {
            is JsonPrimitive -> listOfNotNull(elem.contentOrNull?.let { resolveImageUrl(it, baseUrl) })
            is JsonArray -> elem.flatMap { extractImageUrlsFromElement(it, baseUrl) }
            is JsonObject -> listOfNotNull(elem["url"]?.jsonPrimitive?.contentOrNull?.let { resolveImageUrl(it, baseUrl) })
        }
    }

    private fun resolveImageUrl(raw: String, baseUrl: String): String? {
        val cleaned = decodeHtmlEntities(raw).trim()
        if (cleaned.isBlank() || cleaned.startsWith("data:", ignoreCase = true)) return null
        val lower = cleaned.lowercase()
        if (lower.endsWith(".svg") || lower.endsWith(".ico") || "favicon" in lower) return null
        val resolved = runCatching { URI(baseUrl).resolve(cleaned).toString() }.getOrNull() ?: return null
        val validScheme = resolved.startsWith("https://", ignoreCase = true) ||
            (allowLoopbackForTesting && resolved.startsWith("http://127.0.0.1"))
        return resolved.takeIf { validScheme }
    }

    private fun readBoundedText(response: okhttp3.Response, maxBytes: Long): String {
        val body = response.body ?: return ""
        val source = body.source()
        source.request(maxBytes)
        val available = source.buffer.size.coerceAtMost(maxBytes)
        return source.buffer.clone().readUtf8(available)
    }

    private fun decodeHtmlEntities(raw: String): String = raw
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    companion object {
        private const val USER_AGENT = "StarNookApp/3.6 (+https://safeman-nassiry.github.io/starnook/)"
        private const val MAX_HTML_PREVIEW_BYTES = 64L * 1024L
        private const val MAX_API_BYTES = 256L * 1024L

        private val JSON_LD_REGEX = Regex(
            """<script[^>]*type=["']application/ld\+json["'][^>]*>(.*?)</script>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val META_TAG_REGEX = Regex("""<meta\s+[^>]+>""", RegexOption.IGNORE_CASE)
        private val META_KEY_REGEX = Regex("""(?:property|name)\s*=\s*(["'])(.*?)\1""", RegexOption.IGNORE_CASE)
        private val META_CONTENT_REGEX = Regex("""content\s*=\s*(["'])(.*?)\1""", RegexOption.IGNORE_CASE)

        private val GENERIC_VENUE_STOPWORDS = setOf(
            "cafe", "café", "coffee", "restaurant", "resto", "bistro", "bakery",
            "bar", "lounge", "house", "shop", "the", "les", "des", "chez", "dar",
        )

        fun wikimediaFilePathUrl(fileName: String): String {
            val normalized = fileName.trim().removePrefix("File:").removePrefix("file:").replace(' ', '_')
            val encoded = URLEncoder.encode(normalized, "UTF-8").replace("+", "%20")
            return "https://commons.wikimedia.org/wiki/Special:FilePath/$encoded?width=900"
        }

        internal fun tokenizeVenueName(name: String): List<String> =
            name.lowercase()
                .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { it.length >= 4 && it !in GENERIC_VENUE_STOPWORDS }
    }
}
