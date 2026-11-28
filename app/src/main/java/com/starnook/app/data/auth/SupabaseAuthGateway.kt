package com.starnook.app.data.auth

import com.starnook.app.core.CloudSessionTokens
import com.starnook.app.core.CostAndQuotaGuard
import com.starnook.app.core.ErrorTracker
import com.starnook.app.core.SessionTokenStorage
import com.starnook.app.core.SlidingWindowRateLimiter
import com.starnook.app.domain.model.AuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Production Supabase GoTrue Auth client over HTTPS.
 * - Sends real Email/Phone OTP challenges via `/auth/v1/otp`.
 * - Verifies 6-digit OTP tokens via `/auth/v1/verify` and persists JWT tokens in Android Keystore.
 * - Enforces rate limiting and free-tier quota tracking.
 */
class SupabaseAuthGateway(
    private val supabaseUrl: String,
    private val supabaseAnonKey: String,
    private val tokenStorage: SessionTokenStorage,
    override val googleWebClientId: String = "",
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build(),
    private val rateLimiter: SlidingWindowRateLimiter = SlidingWindowRateLimiter(),
    private val quotaGuard: CostAndQuotaGuard? = null,
    private val errorTracker: ErrorTracker? = null,
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val allowInsecureLocalhostForTesting: Boolean = false,
) : AuthGateway {

    private val json = Json { ignoreUnknownKeys = true }
    private val baseUrl = supabaseUrl.trimEnd('/')
    private val pendingChallenges = ConcurrentHashMap<String, Pair<AuthProvider, String>>()

    override val isLiveBackendConnected: Boolean = run {
        val validScheme = baseUrl.startsWith("https://") ||
            (allowInsecureLocalhostForTesting && (baseUrl.startsWith("http://localhost") || baseUrl.startsWith("http://127.0.0.1")))
        validScheme && supabaseAnonKey.isNotBlank()
    }
    override val isSandboxEnabled: Boolean = false
    override val isGoogleSignInConfigured: Boolean = isLiveBackendConnected && googleWebClientId.isNotBlank()

    override fun validateIdentifier(provider: AuthProvider, rawInput: String): Result<String> =
        IdentifierValidator.validate(provider, rawInput)

    override suspend fun requestVerificationChallenge(
        provider: AuthProvider,
        normalizedIdentifier: String,
    ): OtpChallengeResult = withContext(Dispatchers.IO) {
        if (!isLiveBackendConnected) {
            return@withContext OtpChallengeResult.BackendUnavailable("Supabase URL/Anon Key not configured")
        }
        if (provider == AuthProvider.FACEBOOK && !normalizedIdentifier.contains("@")) {
            return@withContext OtpChallengeResult.Error("Enter your Facebook email address for OTP verification")
        }

        val limitKey = "supa_otp:${provider.name}:${normalizedIdentifier.lowercase()}"
        when (val decision = rateLimiter.tryAcquire(limitKey, SlidingWindowRateLimiter.Policies.AUTH_OTP_REQUEST)) {
            is SlidingWindowRateLimiter.Decision.Denied -> {
                return@withContext OtpChallengeResult.RateLimited(((decision.retryAfterMs + 999L) / 1000L).toInt().coerceAtLeast(1))
            }
            SlidingWindowRateLimiter.Decision.Allowed -> Unit
        }
        if (quotaGuard != null && !quotaGuard.tryConsumeSupabaseCall()) {
            return@withContext OtpChallengeResult.Error("Daily API quota limit reached")
        }

        val payload = if (provider == AuthProvider.PHONE) {
            """{"phone":"${jsonEscape(normalizedIdentifier)}","create_user":true}"""
        } else {
            """{"email":"${jsonEscape(normalizedIdentifier)}","create_user":true}"""
        }

        val request = Request.Builder()
            .url("$baseUrl/auth/v1/otp")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .header("apikey", supabaseAnonKey)
            .header("Content-Type", "application/json")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.code == 429) {
                    return@withContext OtpChallengeResult.RateLimited(60)
                }
                if (!response.isSuccessful) {
                    val rawErr = extractSupabaseError(raw)
                    errorTracker?.recordMessage("supabase_otp_rejected", "HTTP ${response.code}: ${rawErr ?: "unknown"}", severity = "warning")
                    val errMsg = rawErr ?: "Auth service rejected OTP request (HTTP ${response.code})"
                    return@withContext OtpChallengeResult.Error(errMsg)
                }
                val now = timeProvider()
                val challengeId = "supa-${provider.name.lowercase()}-$now"
                pendingChallenges[challengeId] = provider to normalizedIdentifier
                OtpChallengeResult.Sent(
                    OtpChallenge(
                        challengeId = challengeId,
                        provider = provider,
                        normalizedIdentifier = normalizedIdentifier,
                        maskedTarget = IdentifierValidator.mask(provider, normalizedIdentifier),
                        issuedAtEpochMs = now,
                        expiresAtEpochMs = now + SandboxAuthVerificationManager.OTP_TTL_MS,
                        attemptsRemaining = SandboxAuthVerificationManager.MAX_ATTEMPTS,
                        sandboxTestCode = null,
                    ),
                )
            }
        }.getOrElse { err ->
            errorTracker?.recordError("supabase_otp_request", err)
            OtpChallengeResult.Error("Unable to reach verification server. Check your connection.")
        }
    }

    override suspend fun verifyCode(challengeId: String, enteredCode: String): OtpVerificationResult =
        withContext(Dispatchers.IO) {
            val target = pendingChallenges[challengeId] ?: return@withContext OtpVerificationResult.Expired
            val verifyDecision = rateLimiter.tryAcquire("supa_verify:$challengeId", SlidingWindowRateLimiter.Policies.AUTH_OTP_VERIFY)
            if (verifyDecision is SlidingWindowRateLimiter.Decision.Denied) {
                return@withContext OtpVerificationResult.RateLimited(((verifyDecision.retryAfterMs + 999L) / 1000L).toInt().coerceAtLeast(1))
            }
            if (quotaGuard != null && !quotaGuard.tryConsumeSupabaseCall()) {
                return@withContext OtpVerificationResult.Error("Daily API quota limit reached")
            }

            val (provider, identifier) = target
            val token = enteredCode.filter { it.isDigit() }
            val payload = if (provider == AuthProvider.PHONE) {
                """{"phone":"${jsonEscape(identifier)}","token":"$token","type":"sms"}"""
            } else {
                """{"email":"${jsonEscape(identifier)}","token":"$token","type":"email"}"""
            }

            val request = Request.Builder()
                .url("$baseUrl/auth/v1/verify")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .header("apikey", supabaseAnonKey)
                .header("Content-Type", "application/json")
                .build()

            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (response.code == 429) {
                        return@withContext OtpVerificationResult.RateLimited(60)
                    }
                    if (!response.isSuccessful) {
                        val msg = extractSupabaseError(raw).orEmpty().lowercase()
                        return@withContext when {
                            "expired" in msg -> {
                                pendingChallenges.remove(challengeId)
                                OtpVerificationResult.Expired
                            }
                            else -> OtpVerificationResult.InvalidCode(attemptsRemaining = 1)
                        }
                    }

                    val root = json.parseToJsonElement(raw).jsonObject
                    val accessToken = root["access_token"]?.jsonPrimitive?.content.orEmpty()
                    val refreshToken = root["refresh_token"]?.jsonPrimitive?.content.orEmpty()
                    val expiresIn = root["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
                    val userId = root["user"]?.jsonObject?.get("id")?.jsonPrimitive?.content.orEmpty()
                    val now = timeProvider()
                    if (accessToken.isNotBlank() && userId.isNotBlank()) {
                        tokenStorage.saveSession(
                            CloudSessionTokens(
                                userId = userId,
                                accessToken = accessToken,
                                refreshToken = refreshToken,
                                expiresAtEpochMs = now + (expiresIn * 1000L),
                            ),
                        )
                    }
                    pendingChallenges.remove(challengeId)
                    OtpVerificationResult.Verified(
                        provider = provider,
                        normalizedIdentifier = identifier,
                        verifiedAtEpochMs = now,
                        isBackendVerified = true,
                    )
                }
            }.getOrElse { err ->
                errorTracker?.recordError("supabase_otp_verify", err)
                OtpVerificationResult.Error("Verification failed due to a network error.")
            }
        }

    override suspend fun signInWithGoogleIdToken(
        idToken: String,
        rawNonce: String?,
        email: String?,
        displayName: String?,
        photoUrl: String?,
    ): OtpVerificationResult = withContext(Dispatchers.IO) {
        if (!isLiveBackendConnected) {
            return@withContext OtpVerificationResult.Error("Live backend is not configured")
        }
        if (quotaGuard != null && !quotaGuard.tryConsumeSupabaseCall()) {
            return@withContext OtpVerificationResult.Error("Daily API quota limit reached")
        }

        val noncePart = rawNonce?.takeIf { it.isNotBlank() }?.let { ""","nonce":"${jsonEscape(it)}"""" }.orEmpty()
        val payload = """{"provider":"google","id_token":"${jsonEscape(idToken)}"$noncePart}"""

        val request = Request.Builder()
            .url("$baseUrl/auth/v1/token?grant_type=id_token")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .header("apikey", supabaseAnonKey)
            .header("Content-Type", "application/json")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.code == 429) {
                    return@withContext OtpVerificationResult.RateLimited(60)
                }
                if (!response.isSuccessful) {
                    val errMsg = extractSupabaseError(raw) ?: "Google sign-in rejected (HTTP ${response.code})"
                    errorTracker?.recordMessage("supabase_google_id_token", "HTTP ${response.code}: $errMsg", severity = "warning")
                    return@withContext OtpVerificationResult.Error(errMsg)
                }
                val root = json.parseToJsonElement(raw).jsonObject
                val accessToken = root["access_token"]?.jsonPrimitive?.content.orEmpty()
                val refreshToken = root["refresh_token"]?.jsonPrimitive?.content.orEmpty()
                val expiresIn = root["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
                val userObj = root["user"]?.jsonObject
                val userId = userObj?.get("id")?.jsonPrimitive?.content.orEmpty()
                val resolvedEmail = userObj?.get("email")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    ?: email.orEmpty()
                val now = timeProvider()
                if (accessToken.isNotBlank() && userId.isNotBlank()) {
                    tokenStorage.saveSession(
                        CloudSessionTokens(
                            userId = userId,
                            accessToken = accessToken,
                            refreshToken = refreshToken,
                            expiresAtEpochMs = now + (expiresIn * 1000L),
                        ),
                    )
                }
                OtpVerificationResult.Verified(
                    provider = AuthProvider.GOOGLE,
                    normalizedIdentifier = resolvedEmail,
                    verifiedAtEpochMs = now,
                    isBackendVerified = true,
                    suggestedDisplayName = displayName,
                    suggestedAvatarUrl = photoUrl,
                )
            }
        }.getOrElse { err ->
            errorTracker?.recordError("supabase_google_signin", err)
            OtpVerificationResult.Error("Unable to complete Google sign-in. Check your connection.")
        }
    }

    override suspend fun signOutRemote() {
        withContext(Dispatchers.IO) {
            val session = tokenStorage.readSession()
            if (session != null && isLiveBackendConnected) {
                runCatching {
                    val req = Request.Builder()
                        .url("$baseUrl/auth/v1/logout")
                        .post("{}".toRequestBody("application/json".toMediaType()))
                        .header("apikey", supabaseAnonKey)
                        .header("Authorization", "Bearer ${session.accessToken}")
                        .build()
                    httpClient.newCall(req).execute().close()
                }
            }
            tokenStorage.clearSession()
        }
    }

    private fun extractSupabaseError(raw: String): String? = runCatching {
        val obj = json.parseToJsonElement(raw).jsonObject
        obj["msg"]?.jsonPrimitive?.content
            ?: obj["error_description"]?.jsonPrimitive?.content
            ?: obj["message"]?.jsonPrimitive?.content
    }.getOrNull()

    private fun jsonEscape(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")
}
