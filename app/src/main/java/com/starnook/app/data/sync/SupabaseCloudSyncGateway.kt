package com.starnook.app.data.sync

import com.starnook.app.core.CostAndQuotaGuard
import com.starnook.app.core.ErrorTracker
import com.starnook.app.core.SessionTokenStorage
import com.starnook.app.data.local.entity.SyncOutboxEntity
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceCollection
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PostInteraction
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.SavedPlace
import com.starnook.app.domain.model.ViolationReport
import com.starnook.app.domain.model.Visit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

/**
 * Production Supabase PostgREST + RPC + Storage synchronization client.
 * - Push: Consumes durable [SyncOutboxEntity] items with idempotency keys and active user JWT,
 *   uploading compressed local photos to the `starnook-photos` bucket before upserting records.
 * - Pull: Keyset-paginated community places + batched comments query (zero N+1 queries).
 * - Enforces Row-Level Security (never uses a service_role key in the mobile client).
 */
class SupabaseCloudSyncGateway(
    private val supabaseUrl: String,
    private val supabaseAnonKey: String,
    private val tokenStorage: SessionTokenStorage,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val quotaGuard: CostAndQuotaGuard? = null,
    private val errorTracker: ErrorTracker? = null,
    private val allowInsecureLocalhostForTesting: Boolean = false,
) : CloudSyncGateway {

    private val json = Json { ignoreUnknownKeys = true }
    private val baseUrl = supabaseUrl.trimEnd('/')

    override val isCloudConnected: Boolean = run {
        val validScheme = baseUrl.startsWith("https://") ||
            (allowInsecureLocalhostForTesting && (baseUrl.startsWith("http://localhost") || baseUrl.startsWith("http://127.0.0.1")))
        validScheme && supabaseAnonKey.isNotBlank()
    }

    override val providerLabel: String = if (isCloudConnected) {
        "Supabase PostgreSQL (RLS + Outbox Sync)"
    } else {
        "Local Device Storage (Room + DataStore)"
    }

    override suspend fun syncOutboxBatch(items: List<SyncOutboxEntity>): List<SyncItemOutcome> =
        withContext(Dispatchers.IO) {
            if (!isCloudConnected || items.isEmpty()) return@withContext emptyList()
            val session = tokenStorage.readSession() ?: return@withContext emptyList()

            items.map { item ->
                if (quotaGuard != null && !quotaGuard.tryConsumeSupabaseCall()) {
                    return@map SyncItemOutcome(
                        outboxId = item.id,
                        success = false,
                        retryable = true,
                        errorMessage = "Daily Supabase client quota cap reached",
                    )
                }
                dispatchOutboxItem(item, session.userId, session.accessToken)
            }
        }

    override suspend fun uploadMediaFile(localFile: File, subFolder: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (!isCloudConnected) {
                return@withContext Result.failure(IllegalStateException("Supabase is not configured"))
            }
            val session = tokenStorage.readSession()
                ?: return@withContext Result.failure(IllegalStateException("User session required for photo upload"))
            uploadMediaFileBlocking(localFile, subFolder, session.userId, session.accessToken)
        }

    override suspend fun pullCommunityFeedPage(
        city: String?,
        beforeEpochMs: Long?,
        limit: Int,
        includeComments: Boolean,
    ): Result<CloudFeedPage> = withContext(Dispatchers.IO) {
        if (!isCloudConnected) {
            return@withContext Result.success(CloudFeedPage(emptyList(), emptyList(), null, false))
        }
        if (quotaGuard != null && !quotaGuard.tryConsumeSupabaseCall()) {
            return@withContext Result.failure(IllegalStateException("Daily Supabase client quota cap reached"))
        }

        runCatching {
            val clampedLimit = limit.coerceIn(1, MAX_PAGE_SIZE)
            val bearer = resolveOptionalBearerToken()
            val queryParams = buildList {
                add("select=$PLACES_SELECT_COLUMNS")
                if (!city.isNullOrBlank()) {
                    add("city=eq.${encodeQueryValue(city.trim())}")
                }
                if (beforeEpochMs != null && beforeEpochMs > 0L) {
                    add("created_at_ms=lt.$beforeEpochMs")
                }
                add("order=created_at_ms.desc")
                add("limit=$clampedLimit")
            }.joinToString("&")

            val reqBuilder = Request.Builder()
                .url("$baseUrl/rest/v1/places?$queryParams")
                .header("apikey", supabaseAnonKey)
            if (bearer != null) {
                reqBuilder.header("Authorization", "Bearer $bearer")
            }
            val request = reqBuilder.get().build()

            val places = httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Pull places failed with HTTP ${resp.code}")
                }
                val raw = resp.body?.string().orEmpty()
                parsePlacesArray(raw)
            }

            // Batch-fetch comments for all places in this page using one IN(...) request (zero N+1)
            val comments = if (includeComments && places.isNotEmpty() && (quotaGuard == null || quotaGuard.tryConsumeSupabaseCall())) {
                fetchCommentsForPlaceIds(places.map { it.id }, bearer, limit = MAX_BATCH_COMMENTS)
            } else {
                emptyList()
            }

            val nextCursor = places.minOfOrNull { it.createdAtEpochMs }
            CloudFeedPage(
                places = places,
                comments = comments,
                nextCursorEpochMs = nextCursor,
                hasMore = places.size >= clampedLimit && nextCursor != null,
            )
        }.onFailure { err ->
            errorTracker?.recordError("supabase_pull_feed", err, severity = "warning")
        }
    }

    override suspend fun pullPlacesInBounds(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        limit: Int,
    ): Result<List<Place>> = withContext(Dispatchers.IO) {
        if (!isCloudConnected) return@withContext Result.success(emptyList())
        if (quotaGuard != null && !quotaGuard.tryConsumeSupabaseCall()) {
            return@withContext Result.failure(IllegalStateException("Daily Supabase client quota cap reached"))
        }

        runCatching {
            val clampedLimit = limit.coerceIn(1, MAX_PAGE_SIZE)
            val bearer = resolveOptionalBearerToken()
            val south = minOf(minLat, maxLat).coerceIn(-90.0, 90.0)
            val north = maxOf(minLat, maxLat).coerceIn(-90.0, 90.0)
            val west = minOf(minLng, maxLng).coerceIn(-180.0, 180.0)
            val east = maxOf(minLng, maxLng).coerceIn(-180.0, 180.0)

            val queryParams = listOf(
                "select=$PLACES_SELECT_COLUMNS",
                "latitude=gte.$south",
                "latitude=lte.$north",
                "longitude=gte.$west",
                "longitude=lte.$east",
                "order=community_rating.desc.nullslast,created_at_ms.desc",
                "limit=$clampedLimit",
            ).joinToString("&")

            val reqBuilder = Request.Builder()
                .url("$baseUrl/rest/v1/places?$queryParams")
                .header("apikey", supabaseAnonKey)
            if (bearer != null) {
                reqBuilder.header("Authorization", "Bearer $bearer")
            }
            httpClient.newCall(reqBuilder.get().build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Pull places in bounds failed with HTTP ${resp.code}")
                }
                parsePlacesArray(resp.body?.string().orEmpty())
            }
        }.onFailure { err ->
            errorTracker?.recordError("supabase_pull_bounds", err, severity = "warning")
        }
    }

    override suspend fun pullCommentsForPlace(
        placeId: String,
        beforeEpochMs: Long?,
        limit: Int,
    ): Result<List<PlaceComment>> = withContext(Dispatchers.IO) {
        if (!isCloudConnected) return@withContext Result.success(emptyList())
        if (quotaGuard != null && !quotaGuard.tryConsumeSupabaseCall()) {
            return@withContext Result.failure(IllegalStateException("Daily Supabase client quota cap reached"))
        }

        runCatching {
            val clampedLimit = limit.coerceIn(1, MAX_PAGE_SIZE)
            val bearer = resolveOptionalBearerToken()
            val queryParams = buildList {
                add("select=id,place_id,parent_comment_id,body,like_count,created_at_ms,profiles!place_comments_user_id_fkey(display_name,handle)")
                add("place_id=eq.${encodeQueryValue(placeId)}")
                if (beforeEpochMs != null && beforeEpochMs > 0L) {
                    add("created_at_ms=lt.$beforeEpochMs")
                }
                add("order=created_at_ms.desc")
                add("limit=$clampedLimit")
            }.joinToString("&")

            val reqBuilder = Request.Builder()
                .url("$baseUrl/rest/v1/place_comments?$queryParams")
                .header("apikey", supabaseAnonKey)
            if (bearer != null) {
                reqBuilder.header("Authorization", "Bearer $bearer")
            }
            val request = reqBuilder.get().build()

            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Pull comments failed with HTTP ${resp.code}")
                }
                parseCommentsArray(resp.body?.string().orEmpty())
            }
        }.onFailure { err ->
            errorTracker?.recordError("supabase_pull_comments", err, severity = "warning")
        }
    }

    override suspend fun deleteRemoteAccountData(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isCloudConnected) return@withContext Result.success(Unit)
        val session = tokenStorage.readSession() ?: return@withContext Result.success(Unit)

        runCatching {
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/rpc/delete_my_account_data")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("Content-Type", "application/json")
                .post("{}".toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errMsg = "Remote account deletion failed (HTTP ${resp.code})"
                    errorTracker?.recordMessage("supabase_delete_account", errMsg, severity = "warning")
                    error(errMsg)
                }
            }
        }
    }

    private fun resolveOptionalBearerToken(): String? {
        val userToken = tokenStorage.readSession()?.accessToken?.takeIf { it.isNotBlank() }
        if (userToken != null) return userToken
        // Legacy JWT anon keys (eyJ...) can be passed as Bearer; new sb_publishable_* keys use apikey header only.
        return supabaseAnonKey.takeIf { it.startsWith("eyJ") }
    }

    private fun fetchCommentsForPlaceIds(
        placeIds: List<String>,
        bearer: String?,
        limit: Int,
    ): List<PlaceComment> {
        val sanitized = placeIds
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.matches(Regex("[A-Za-z0-9_.:-]+")) }
            .distinct()
            .take(MAX_PAGE_SIZE)
        if (sanitized.isEmpty()) return emptyList()

        val inFilter = sanitized.joinToString(",")
        val url = "$baseUrl/rest/v1/place_comments?" +
            "select=id,place_id,parent_comment_id,body,like_count,created_at_ms,profiles!place_comments_user_id_fkey(display_name,handle)" +
            "&place_id=in.($inFilter)" +
            "&order=created_at_ms.desc" +
            "&limit=$limit"

        val reqBuilder = Request.Builder()
            .url(url)
            .header("apikey", supabaseAnonKey)
        if (bearer != null) {
            reqBuilder.header("Authorization", "Bearer $bearer")
        }
        val request = reqBuilder.get().build()

        return runCatching {
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) emptyList() else parseCommentsArray(resp.body?.string().orEmpty())
            }
        }.getOrDefault(emptyList())
    }

    private fun uploadMediaFileBlocking(
        localFile: File,
        subFolder: String,
        userId: String,
        accessToken: String,
    ): Result<String> {
        if (!localFile.exists() || !localFile.isFile) {
            return Result.failure(IllegalArgumentException("Local photo file not found"))
        }
        if (localFile.length() <= 0L || localFile.length() > MAX_STORAGE_UPLOAD_BYTES) {
            return Result.failure(IllegalArgumentException("Photo exceeds 3 MB storage policy limit"))
        }
        val mimeType = when (localFile.extension.lowercase()) {
            "webp" -> "image/webp"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            else -> return Result.failure(IllegalArgumentException("Unsupported image format: ${localFile.extension}"))
        }

        val safeFolder = subFolder.replace(Regex("[^A-Za-z0-9/_-]"), "_").trim('/')
        val safeName = localFile.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        // Storage RLS enforces first path segment == auth.uid()
        val objectPath = if (safeFolder.isNotEmpty()) {
            "$userId/$safeFolder/$safeName"
        } else {
            "$userId/$safeName"
        }

        if (quotaGuard != null && !quotaGuard.tryConsumeSupabaseCall()) {
            return Result.failure(IllegalStateException("Daily Supabase client quota cap reached"))
        }

        return runCatching {
            val request = Request.Builder()
                .url("$baseUrl/storage/v1/object/$STORAGE_BUCKET/$objectPath")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("x-upsert", "true")
                .post(localFile.asRequestBody(mimeType.toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Storage upload HTTP ${resp.code}")
                }
                "$baseUrl/storage/v1/object/public/$STORAGE_BUCKET/$objectPath"
            }
        }.onFailure { err ->
            errorTracker?.recordError("supabase_storage_upload", err, severity = "warning")
        }
    }

    private fun resolveRemotePhotoPaths(
        rawPaths: List<String>,
        subFolder: String,
        userId: String,
        accessToken: String,
    ): Result<List<String>> {
        if (rawPaths.isEmpty()) return Result.success(emptyList())
        val resolved = ArrayList<String>(rawPaths.size)
        for (path in rawPaths) {
            if (path.startsWith("https://", ignoreCase = true) || path.startsWith("http://", ignoreCase = true)) {
                resolved += path
                continue
            }
            val file = File(path)
            if (!file.exists()) {
                // Skip missing local files rather than blocking sync indefinitely
                continue
            }
            val uploaded = uploadMediaFileBlocking(file, subFolder, userId, accessToken)
            val url = uploaded.getOrElse { return Result.failure(it) }
            resolved += url
        }
        return Result.success(resolved)
    }

    private fun dispatchOutboxItem(
        item: SyncOutboxEntity,
        userId: String,
        accessToken: String,
    ): SyncItemOutcome {
        return runCatching {
            val (rpcOrTableUrl, method, bodyJson) = buildRequestSpec(item, userId, accessToken)
                ?: return SyncItemOutcome(item.id, success = false, retryable = false, errorMessage = "Unsupported entityType=${item.entityType}")

            val reqBuilder = Request.Builder()
                .url(rpcOrTableUrl)
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .header("X-Idempotency-Key", item.idempotencyKey)

            when (method) {
                "POST" -> reqBuilder.post(bodyJson.toRequestBody("application/json".toMediaType()))
                "DELETE" -> reqBuilder.delete()
                else -> error("Unsupported HTTP method $method")
            }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                when {
                    resp.isSuccessful -> SyncItemOutcome(item.id, success = true)
                    resp.code == 429 || resp.code >= 500 -> SyncItemOutcome(
                        outboxId = item.id,
                        success = false,
                        retryable = true,
                        errorMessage = "HTTP ${resp.code}",
                    )
                    resp.code == 401 || resp.code == 403 -> SyncItemOutcome(
                        outboxId = item.id,
                        success = false,
                        retryable = true,
                        errorMessage = "Auth/RLS rejected (${resp.code})",
                    )
                    else -> SyncItemOutcome(
                        outboxId = item.id,
                        success = false,
                        retryable = false,
                        errorMessage = "Permanent rejection HTTP ${resp.code}",
                    )
                }
            }
        }.getOrElse { err ->
            errorTracker?.recordError("supabase_sync_${item.entityType}", err, severity = "warning")
            SyncItemOutcome(
                outboxId = item.id,
                success = false,
                retryable = true,
                errorMessage = err.message,
            )
        }
    }

    private fun buildRequestSpec(
        item: SyncOutboxEntity,
        userId: String,
        accessToken: String,
    ): Triple<String, String, String>? {
        val isDelete = item.operation == SyncOutboxEntity.OP_DELETE
        return when (item.entityType) {
            "PLACE" -> if (isDelete) {
                Triple("$baseUrl/rest/v1/places?id=eq.${item.entityId}&created_by=eq.$userId", "DELETE", "")
            } else {
                val p = json.decodeFromString<Place>(item.payloadJson)
                val remotePhotos = resolveRemotePhotoPaths(
                    rawPaths = p.photoPaths,
                    subFolder = "places/${p.id}",
                    userId = userId,
                    accessToken = accessToken,
                ).getOrThrow()
                val body = buildJsonObject {
                    put("id", p.id)
                    put("name", p.name)
                    put("primary_category", p.category.name)
                    putJsonArray("categories") { p.allCategories().forEach { add(it.name) } }
                    putJsonArray("cuisines") { p.cuisines.forEach { add(it) } }
                    putJsonArray("tags") { p.tags.forEach { add(it) } }
                    put("country_code", p.countryCode)
                    put("city", p.city)
                    put("neighborhood", p.neighborhood)
                    p.address?.let { put("address", it) }
                    put("latitude", p.latitude)
                    put("longitude", p.longitude)
                    put("price_tier", p.priceTier.name)
                    put("description", p.description)
                    putJsonArray("photo_paths") { remotePhotos.forEach { add(it) } }
                    put("source", p.source.name)
                    put("created_by", userId)
                }
                Triple("$baseUrl/rest/v1/places", "POST", json.encodeToString(body))
            }

            "CATALOG_PLACE" -> {
                val p = json.decodeFromString<Place>(item.payloadJson)
                val remotePhotos = p.photoPaths.filter {
                    it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
                }
                val body = buildJsonObject {
                    put("p_id", p.id)
                    put("p_name", p.name)
                    put("p_primary_category", p.category.name)
                    putJsonArray("p_categories") { p.allCategories().forEach { add(it.name) } }
                    putJsonArray("p_cuisines") { p.cuisines.forEach { add(it) } }
                    putJsonArray("p_tags") { p.tags.forEach { add(it) } }
                    put("p_country_code", p.countryCode)
                    put("p_city", p.city)
                    put("p_neighborhood", p.neighborhood)
                    put("p_address", p.address)
                    put("p_latitude", p.latitude)
                    put("p_longitude", p.longitude)
                    put("p_price_tier", p.priceTier.name)
                    put("p_description", p.description)
                    put("p_opening_hours", p.openingHours)
                    put("p_website", p.website)
                    put("p_phone", p.phone)
                    put("p_accent_color_hex", p.accentColorHex)
                    put("p_source", if (p.source == PlaceSource.CURATED_OSM) "CURATED_OSM" else "OPENSTREETMAP")
                    put("p_source_external_id", p.sourceExternalId ?: p.id)
                    putJsonArray("p_photo_paths") { remotePhotos.forEach { add(it) } }
                    put("p_community_rating", p.communityRating)
                    put("p_community_review_count", p.communityReviewCount ?: 0)
                    put("p_rating_source", p.ratingSource)
                }
                Triple("$baseUrl/rest/v1/rpc/hydrate_catalog_place", "POST", json.encodeToString(body))
            }

            "VISIT" -> if (isDelete) {
                Triple("$baseUrl/rest/v1/visits?id=eq.${item.entityId}&user_id=eq.$userId", "DELETE", "")
            } else {
                val v = json.decodeFromString<Visit>(item.payloadJson)
                val remotePhotos = resolveRemotePhotoPaths(
                    rawPaths = v.photoPaths,
                    subFolder = "visits/${v.id}",
                    userId = userId,
                    accessToken = accessToken,
                ).getOrThrow()
                val body = buildJsonObject {
                    put("id", v.id)
                    put("user_id", userId)
                    put("place_id", v.placeId)
                    put("visited_at_ms", v.visitedAtEpochMs)
                    v.tier?.let { put("tier", it.name) }
                    v.rankPositionInTier?.let { put("rank_position_in_tier", it) }
                    v.personalScore?.let { put("personal_score", it) }
                    putJsonArray("favorite_dishes") { v.favoriteDishes.forEach { add(it) } }
                    putJsonArray("tags") { v.tags.forEach { add(it) } }
                    putJsonArray("photo_paths") { remotePhotos.forEach { add(it) } }
                    put("companions", v.companions)
                    put("updated_at_ms", v.updatedAtEpochMs)
                }
                Triple("$baseUrl/rest/v1/visits", "POST", json.encodeToString(body))
            }

            "COMMENT" -> if (isDelete) {
                Triple("$baseUrl/rest/v1/place_comments?id=eq.${item.entityId}&user_id=eq.$userId", "DELETE", "")
            } else {
                val c = json.decodeFromString<PlaceComment>(item.payloadJson)
                val body = buildJsonObject {
                    put("p_id", c.id)
                    put("p_place_id", c.placeId)
                    put("p_parent_comment_id", c.parentCommentId)
                    put("p_body", c.body)
                    put("p_idempotency_key", item.idempotencyKey)
                }
                Triple("$baseUrl/rest/v1/rpc/submit_comment", "POST", json.encodeToString(body))
            }

            "INTERACTION" -> {
                val i = json.decodeFromString<PostInteraction>(item.payloadJson)
                val body = buildJsonObject {
                    put("p_place_id", i.placeId)
                    put("p_is_favorited", i.isFavorited)
                    put("p_reaction_emoji", i.reactionEmoji)
                    put("p_star_rating", i.starRating)
                    put("p_is_superstar", i.isSuperstar)
                    put("p_is_reposted", i.isReposted)
                }
                Triple("$baseUrl/rest/v1/rpc/upsert_post_interaction", "POST", json.encodeToString(body))
            }

            "SAVED_PLACE" -> if (isDelete) {
                Triple("$baseUrl/rest/v1/saved_places?place_id=eq.${item.entityId}&user_id=eq.$userId", "DELETE", "")
            } else {
                val s = json.decodeFromString<SavedPlace>(item.payloadJson)
                val body = buildJsonObject {
                    put("user_id", userId)
                    put("place_id", s.placeId)
                    put("saved_at_ms", s.savedAtEpochMs)
                }
                Triple("$baseUrl/rest/v1/saved_places", "POST", json.encodeToString(body))
            }

            "COLLECTION" -> if (isDelete) {
                Triple("$baseUrl/rest/v1/collections?id=eq.${item.entityId}&user_id=eq.$userId", "DELETE", "")
            } else {
                val col = json.decodeFromString<PlaceCollection>(item.payloadJson)
                val body = buildJsonObject {
                    put("id", col.id)
                    put("user_id", userId)
                    put("title", col.title)
                    put("description", col.description)
                    put("accent_color_hex", col.accentColorHex)
                    put("created_at_ms", col.createdAtEpochMs)
                    put("updated_at_ms", col.updatedAtEpochMs)
                }
                Triple("$baseUrl/rest/v1/collections", "POST", json.encodeToString(body))
            }

            "REPORT" -> {
                val r = json.decodeFromString<ViolationReport>(item.payloadJson)
                val body = buildJsonObject {
                    put("p_id", r.id)
                    put("p_target_name", r.targetName)
                    put("p_reason", r.reason)
                    put("p_details", r.details)
                }
                Triple("$baseUrl/rest/v1/rpc/submit_violation_report", "POST", json.encodeToString(body))
            }

            "PROFILE" -> {
                val rawObj = json.parseToJsonElement(item.payloadJson).jsonObject
                val localAvatar = rawObj.str("avatarPath")
                val remoteAvatar = if (!localAvatar.isNullOrBlank()) {
                    resolveRemotePhotoPaths(
                        rawPaths = listOf(localAvatar),
                        subFolder = "avatars",
                        userId = userId,
                        accessToken = accessToken,
                    ).getOrNull()?.firstOrNull()
                } else {
                    null
                }
                val body = buildJsonObject {
                    put("id", userId)
                    put("handle", rawObj.str("handle") ?: "@explorer")
                    put("display_name", rawObj.str("displayName") ?: "StarNook Explorer")
                    put("bio", rawObj.str("bio").orEmpty())
                    put("home_city", rawObj.str("homeCity") ?: "Rabat")
                    remoteAvatar?.let { put("avatar_path", it) }
                    putJsonArray("preferred_categories") {
                        rawObj.strList("preferredCategories").forEach { add(it) }
                    }
                    put("is_private", rawObj["isPrivate"]?.jsonPrimitive?.booleanOrNull ?: false)
                    put("show_taste_score", rawObj["showTasteScore"]?.jsonPrimitive?.booleanOrNull ?: true)
                }
                Triple("$baseUrl/rest/v1/profiles", "POST", json.encodeToString(body))
            }

            else -> null
        }
    }

    private fun parsePlacesArray(rawJson: String): List<Place> {
        if (rawJson.isBlank()) return emptyList()
        val array = runCatching { json.parseToJsonElement(rawJson).jsonArray }.getOrNull() ?: return emptyList()
        return array.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id") ?: return@mapNotNull null
            val name = obj.str("name") ?: return@mapNotNull null
            val lat = obj.dbl("latitude") ?: return@mapNotNull null
            val lng = obj.dbl("longitude") ?: return@mapNotNull null
            val primaryCat = obj.str("primary_category")?.let { raw ->
                PlaceCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            } ?: PlaceCategory.CAFE
            val cats = obj.strList("categories").mapNotNull { raw ->
                PlaceCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            }.ifEmpty { listOf(primaryCat) }
            val priceTier = obj.str("price_tier")?.let { raw ->
                PriceTier.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            } ?: PriceTier.MODERATE
            val source = obj.str("source")?.let { raw ->
                PlaceSource.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            } ?: PlaceSource.OPENSTREETMAP

            Place(
                id = id,
                name = name,
                category = primaryCat,
                categories = cats,
                cuisines = obj.strList("cuisines"),
                tags = obj.strList("tags"),
                countryCode = obj.str("country_code") ?: "MA",
                city = obj.str("city") ?: "Rabat",
                neighborhood = obj.str("neighborhood").orEmpty(),
                address = obj.str("address"),
                latitude = lat,
                longitude = lng,
                priceTier = priceTier,
                description = obj.str("description").orEmpty(),
                openingHours = obj.str("opening_hours"),
                website = obj.str("website"),
                phone = obj.str("phone"),
                signatureItems = obj.strList("signature_items"),
                accentColorHex = obj.lng("accent_color_hex") ?: 0xFF0C4137L,
                source = source,
                sourceExternalId = obj.str("source_external_id"),
                createdAtEpochMs = obj.lng("created_at_ms") ?: System.currentTimeMillis(),
                photoPaths = obj.strList("photo_paths").filter { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) },
                communityRating = obj.dbl("community_rating"),
                communityReviewCount = obj.intVal("community_review_count"),
                ratingSource = obj.str("rating_source"),
            )
        }
    }

    private fun parseCommentsArray(rawJson: String): List<PlaceComment> {
        if (rawJson.isBlank()) return emptyList()
        val array = runCatching { json.parseToJsonElement(rawJson).jsonArray }.getOrNull() ?: return emptyList()
        return array.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id") ?: return@mapNotNull null
            val placeId = obj.str("place_id") ?: return@mapNotNull null
            val body = obj.str("body")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val profile = obj["profiles"] as? JsonObject
            val authorName = profile?.str("display_name") ?: "Explorer"
            val authorHandle = profile?.str("handle") ?: "@starnook"
            PlaceComment(
                id = id,
                placeId = placeId,
                authorName = authorName,
                authorHandle = authorHandle,
                body = body,
                createdAtEpochMs = obj.lng("created_at_ms") ?: System.currentTimeMillis(),
                parentCommentId = obj.str("parent_comment_id"),
                likeCount = obj.intVal("like_count") ?: 0,
                isLikedByMe = obj["is_liked_by_me"]?.jsonPrimitive?.booleanOrNull ?: false,
            )
        }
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

    private fun encodeQueryValue(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    companion object {
        const val STORAGE_BUCKET = "starnook-photos"
        private const val MAX_STORAGE_UPLOAD_BYTES = 3L * 1024L * 1024L
        private const val MAX_PAGE_SIZE = 250
        private const val MAX_BATCH_COMMENTS = 150
        private const val PLACES_SELECT_COLUMNS =
            "id,name,primary_category,categories,cuisines,tags,country_code,city,neighborhood,address,latitude,longitude,price_tier,description,opening_hours,website,phone,signature_items,accent_color_hex,source,source_external_id,photo_paths,community_rating,community_review_count,rating_source,created_at_ms"
    }
}
