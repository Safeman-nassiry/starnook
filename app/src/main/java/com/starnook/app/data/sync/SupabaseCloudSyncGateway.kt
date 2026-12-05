package com.starnook.app.data.sync

import com.starnook.app.core.CloudSessionTokens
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
    private val refreshLock = Any()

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
            val session = ensureValidSessionBlocking(forceRefresh = false) ?: return@withContext emptyList()

            items.map { item ->
                if (quotaGuard != null && !quotaGuard.tryConsumeSupabaseCall()) {
                    return@map SyncItemOutcome(
                        outboxId = item.id,
                        success = false,
                        retryable = true,
                        errorMessage = "Daily Supabase client quota cap reached",
                    )
                }
                val firstOutcome = dispatchOutboxItem(item, session.userId, session.accessToken)
                if (!firstOutcome.success && firstOutcome.errorMessage?.contains("401") == true) {
                    val refreshed = ensureValidSessionBlocking(forceRefresh = true)
                    if (refreshed != null) {
                        return@map dispatchOutboxItem(item, refreshed.userId, refreshed.accessToken)
                    }
                }
                firstOutcome
            }
        }

    override suspend fun uploadMediaFile(localFile: File, subFolder: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (!isCloudConnected) {
                return@withContext Result.failure(IllegalStateException("Supabase is not configured"))
            }
            val session = ensureValidSessionBlocking(forceRefresh = false)
                ?: return@withContext Result.failure(IllegalStateException("User session required for photo upload"))
            uploadMediaFileWithRefreshBlocking(localFile, subFolder, session.userId, session.accessToken)
        }

    override suspend fun pullUserProfile(): Result<CloudUserProfile?> = withContext(Dispatchers.IO) {
        if (!isCloudConnected) return@withContext Result.success(null)
        val session = ensureValidSessionBlocking(forceRefresh = false) ?: return@withContext Result.success(null)
        if (quotaGuard != null && !quotaGuard.tryConsumeSupabaseCall()) {
            return@withContext Result.failure(IllegalStateException("Daily Supabase client quota cap reached"))
        }

        runCatching {
            val url = "$baseUrl/rest/v1/profiles?" +
                "select=id,handle,display_name,bio,home_city,avatar_path,preferred_categories,is_private,show_taste_score" +
                "&id=eq.${encodeQueryValue(session.userId)}&limit=1"

            fun executeFetch(accessToken: String): Pair<Int, String> {
                val req = Request.Builder()
                    .url(url)
                    .header("apikey", supabaseAnonKey)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                return httpClient.newCall(req).execute().use { resp ->
                    resp.code to resp.body?.string().orEmpty()
                }
            }

            var (code, raw) = executeFetch(session.accessToken)
            if (code == 401) {
                val refreshed = ensureValidSessionBlocking(forceRefresh = true)
                if (refreshed != null) {
                    val retry = executeFetch(refreshed.accessToken)
                    code = retry.first
                    raw = retry.second
                }
            }
            if (code !in 200..299) {
                error("Pull user profile failed with HTTP $code")
            }
            parseSingleUserProfile(raw)
        }.onFailure { err ->
            errorTracker?.recordError("supabase_pull_profile", err, severity = "info")
        }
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

            val rawPlaces = executePublicGet(
                url = "$baseUrl/rest/v1/places?$queryParams",
                errorLabel = "Pull places",
            )
            val places = parsePlacesArray(rawPlaces)

            // Batch-fetch comments for all places in this page using one IN(...) request (zero N+1)
            val comments = if (includeComments && places.isNotEmpty() && (quotaGuard == null || quotaGuard.tryConsumeSupabaseCall())) {
                fetchCommentsForPlaceIds(places.map { it.id }, limit = MAX_BATCH_COMMENTS)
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
            val sev = if (isTransientReadError(err)) "info" else "warning"
            errorTracker?.recordError("supabase_pull_feed", err, severity = sev)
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

            val raw = executePublicGet(
                url = "$baseUrl/rest/v1/places?$queryParams",
                errorLabel = "Pull places in bounds",
            )
            parsePlacesArray(raw)
        }.onFailure { err ->
            val sev = if (isTransientReadError(err)) "info" else "warning"
            errorTracker?.recordError("supabase_pull_bounds", err, severity = sev)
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
            val queryParams = buildList {
                add("select=id,place_id,parent_comment_id,body,like_count,created_at_ms,profiles!place_comments_user_id_fkey(display_name,handle)")
                add("place_id=eq.${encodeQueryValue(placeId)}")
                if (beforeEpochMs != null && beforeEpochMs > 0L) {
                    add("created_at_ms=lt.$beforeEpochMs")
                }
                add("order=created_at_ms.desc")
                add("limit=$clampedLimit")
            }.joinToString("&")

            val raw = executePublicGet(
                url = "$baseUrl/rest/v1/place_comments?$queryParams",
                errorLabel = "Pull comments",
            )
            parseCommentsArray(raw)
        }.onFailure { err ->
            val sev = if (isTransientReadError(err)) "info" else "warning"
            errorTracker?.recordError("supabase_pull_comments", err, severity = sev)
        }
    }

    override suspend fun deleteRemoteAccountData(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isCloudConnected) return@withContext Result.success(Unit)
        val session = ensureValidSessionBlocking(forceRefresh = false) ?: return@withContext Result.success(Unit)

        runCatching {
            fun executeDelete(accessToken: String): Int {
                val request = Request.Builder()
                    .url("$baseUrl/rest/v1/rpc/delete_my_account_data")
                    .header("apikey", supabaseAnonKey)
                    .header("Authorization", "Bearer $accessToken")
                    .header("Content-Type", "application/json")
                    .post("{}".toRequestBody("application/json".toMediaType()))
                    .build()
                return httpClient.newCall(request).execute().use { it.code }
            }

            var code = executeDelete(session.accessToken)
            if (code == 401) {
                val refreshed = ensureValidSessionBlocking(forceRefresh = true)
                if (refreshed != null) {
                    code = executeDelete(refreshed.accessToken)
                }
            }
            if (code !in 200..299) {
                val errMsg = "Remote account deletion failed (HTTP $code)"
                errorTracker?.recordMessage("supabase_delete_account", errMsg, severity = "warning")
                error(errMsg)
            }
        }
    }

    /**
     * Executes a public PostgREST GET request:
     * 1. Proactively refreshes an expired user JWT before sending.
     * 2. If Supabase still responds 401 (revoked/rotated token), tries one forced refresh.
     * 3. If still unauthorized or no valid refresh exists, retries anonymously (`apikey` only
     *    or legacy JWT anon key) so public catalog/comment reads NEVER fail with HTTP 401.
     */
    private fun executePublicGet(url: String, errorLabel: String): String {
        val activeSession = ensureValidSessionBlocking(forceRefresh = false)
        val initialBearer = activeSession?.accessToken ?: legacyAnonBearerOrNull()

        fun perform(bearer: String?): Pair<Int, String> {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("apikey", supabaseAnonKey)
            if (!bearer.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $bearer")
            }
            return httpClient.newCall(reqBuilder.get().build()).execute().use { resp ->
                resp.code to resp.body?.string().orEmpty()
            }
        }

        var (code, raw) = perform(initialBearer)
        if (code == 401 && activeSession != null) {
            val refreshed = ensureValidSessionBlocking(forceRefresh = true)
            if (refreshed != null) {
                val retryAuth = perform(refreshed.accessToken)
                code = retryAuth.first
                raw = retryAuth.second
            }
            if (code == 401) {
                // Fall back to anonymous public read so expired sessions never break catalog loading
                val retryAnon = perform(legacyAnonBearerOrNull())
                code = retryAnon.first
                raw = retryAnon.second
            }
        }
        if (code !in 200..299) {
            error("$errorLabel failed with HTTP $code")
        }
        return raw
    }

    private fun legacyAnonBearerOrNull(): String? =
        supabaseAnonKey.takeIf { it.startsWith("eyJ") }

    /**
     * Returns a non-expired user session, refreshing via Supabase GoTrue
     * `POST /auth/v1/token?grant_type=refresh_token` when expired or when [forceRefresh] is true.
     * Synchronized so concurrent calls never race on Supabase's single-use refresh tokens.
     */
    private fun ensureValidSessionBlocking(forceRefresh: Boolean): CloudSessionTokens? {
        val current = tokenStorage.readSession() ?: return null
        val now = System.currentTimeMillis()
        if (!forceRefresh && current.expiresAtEpochMs > now + TOKEN_REFRESH_LEAD_MS) {
            return current
        }
        return synchronized(refreshLock) {
            val latest = tokenStorage.readSession() ?: return@synchronized null
            val checkNow = System.currentTimeMillis()
            if (!forceRefresh && latest.expiresAtEpochMs > checkNow + TOKEN_REFRESH_LEAD_MS) {
                return@synchronized latest
            }
            if (latest.refreshToken.isBlank()) {
                if (latest.expiresAtEpochMs <= checkNow) {
                    tokenStorage.clearSession()
                    return@synchronized null
                }
                return@synchronized latest
            }
            val payload = """{"refresh_token":"${latest.refreshToken.replace("\\", "\\\\").replace("\"", "\\\"")}"}"""
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
                .header("apikey", supabaseAnonKey)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            runCatching {
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        // Refresh token revoked/expired permanently — clear stale session so we stop sending dead JWTs
                        if (resp.code == 400 || resp.code == 401) {
                            tokenStorage.clearSession()
                        }
                        return@use null
                    }
                    val root = json.parseToJsonElement(raw).jsonObject
                    val newAccess = root["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val newRefresh = root["refresh_token"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: latest.refreshToken
                    val expiresIn = root["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
                    val userId = root["user"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: latest.userId
                    if (newAccess.isBlank()) return@use null
                    val updated = CloudSessionTokens(
                        userId = userId,
                        accessToken = newAccess,
                        refreshToken = newRefresh,
                        expiresAtEpochMs = System.currentTimeMillis() + (expiresIn * 1000L),
                    )
                    tokenStorage.saveSession(updated)
                    updated
                }
            }.getOrNull()
        }
    }

    private fun isTransientReadError(err: Throwable): Boolean =
        err is java.net.SocketTimeoutException ||
            err is java.net.UnknownHostException ||
            err is java.net.ConnectException ||
            err is java.io.InterruptedIOException

    private fun fetchCommentsForPlaceIds(
        placeIds: List<String>,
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

        return runCatching {
            val raw = executePublicGet(url, "Batch pull comments")
            parseCommentsArray(raw)
        }.getOrDefault(emptyList())
    }

    private fun uploadMediaFileWithRefreshBlocking(
        localFile: File,
        subFolder: String,
        userId: String,
        accessToken: String,
    ): Result<String> {
        val first = uploadMediaFileBlocking(localFile, subFolder, userId, accessToken, reportToTracker = false)
        if (first.isSuccess) return first
        val errMsg = first.exceptionOrNull()?.message.orEmpty()
        val looksLikeAuthReject = errMsg.contains("HTTP 400") || errMsg.contains("HTTP 401") || errMsg.contains("HTTP 403")
        if (looksLikeAuthReject) {
            val refreshed = ensureValidSessionBlocking(forceRefresh = true)
            if (refreshed != null) {
                return uploadMediaFileBlocking(localFile, subFolder, refreshed.userId, refreshed.accessToken, reportToTracker = true)
            }
            // Session expired/signed-out — don't spam Sentry with expected auth-required upload errors
            return first
        }
        first.exceptionOrNull()?.let { err ->
            errorTracker?.recordError("supabase_storage_upload", err, severity = "warning")
        }
        return first
    }

    private fun uploadMediaFileBlocking(
        localFile: File,
        subFolder: String,
        userId: String,
        accessToken: String,
        reportToTracker: Boolean = true,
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
                .post(localFile.asRequestBody(mimeType.toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                val alreadyExists = resp.code == 409 ||
                    (resp.code == 400 && rawBody.contains("already exists", ignoreCase = true))
                if (!resp.isSuccessful && !alreadyExists) {
                    error("Storage upload HTTP ${resp.code}")
                }
                "$baseUrl/storage/v1/object/public/$STORAGE_BUCKET/$objectPath"
            }
        }.onFailure { err ->
            if (reportToTracker) {
                errorTracker?.recordError("supabase_storage_upload", err, severity = "warning")
            }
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
            val uploaded = uploadMediaFileWithRefreshBlocking(file, subFolder, userId, accessToken)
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

    private fun parseSingleUserProfile(rawJson: String): CloudUserProfile? {
        if (rawJson.isBlank()) return null
        val array = runCatching { json.parseToJsonElement(rawJson).jsonArray }.getOrNull() ?: return null
        val obj = array.firstOrNull() as? JsonObject ?: return null
        val userId = obj.str("id") ?: return null
        val handle = obj.str("handle") ?: return null
        val displayName = obj.str("display_name") ?: return null
        val cats = obj.strList("preferred_categories").mapNotNull { raw ->
            PlaceCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        }.toSet()
        return CloudUserProfile(
            userId = userId,
            handle = handle,
            displayName = displayName,
            bio = obj.str("bio").orEmpty(),
            homeCity = obj.str("home_city") ?: "Rabat",
            avatarPath = obj.str("avatar_path"),
            preferredCategories = cats,
            isPrivate = obj["is_private"]?.jsonPrimitive?.booleanOrNull ?: false,
            showTasteScore = obj["show_taste_score"]?.jsonPrimitive?.booleanOrNull ?: true,
        )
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
        private const val TOKEN_REFRESH_LEAD_MS = 60_000L
        private const val PLACES_SELECT_COLUMNS =
            "id,name,primary_category,categories,cuisines,tags,country_code,city,neighborhood,address,latitude,longitude,price_tier,description,opening_hours,website,phone,signature_items,accent_color_hex,source,source_external_id,photo_paths,community_rating,community_review_count,rating_source,created_at_ms"
    }
}
