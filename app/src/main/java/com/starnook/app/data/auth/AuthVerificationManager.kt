package com.starnook.app.data.auth

import com.starnook.app.BuildConfig
import com.starnook.app.core.SlidingWindowRateLimiter
import com.starnook.app.domain.model.AuthProvider
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

data class OtpChallenge(
    val challengeId: String,
    val provider: AuthProvider,
    val normalizedIdentifier: String,
    val maskedTarget: String,
    val issuedAtEpochMs: Long,
    val expiresAtEpochMs: Long,
    val attemptsRemaining: Int,
    /**
     * Populated ONLY in debug builds when [BuildConfig.ALLOW_SANDBOX_AUTH] is true.
     * Release builds never generate or expose client-side test OTP codes.
     */
    val sandboxTestCode: String?,
)

sealed interface OtpChallengeResult {
    data class Sent(val challenge: OtpChallenge) : OtpChallengeResult
    data class RateLimited(val retryAfterSeconds: Int) : OtpChallengeResult
    data class BackendUnavailable(val message: String) : OtpChallengeResult
    data class Error(val message: String) : OtpChallengeResult
}

sealed interface OtpVerificationResult {
    data class Verified(
        val provider: AuthProvider,
        val normalizedIdentifier: String,
        val verifiedAtEpochMs: Long,
        val isBackendVerified: Boolean,
        val suggestedDisplayName: String? = null,
        val suggestedAvatarUrl: String? = null,
    ) : OtpVerificationResult

    data class InvalidCode(val attemptsRemaining: Int) : OtpVerificationResult
    data object Expired : OtpVerificationResult
    data object TooManyAttempts : OtpVerificationResult
    data class RateLimited(val retryAfterSeconds: Int) : OtpVerificationResult
    data class Error(val message: String) : OtpVerificationResult
}

interface AuthGateway {
    val isLiveBackendConnected: Boolean
    val isSandboxEnabled: Boolean
    val isGoogleSignInConfigured: Boolean
        get() = false
    val googleWebClientId: String
        get() = ""

    fun validateIdentifier(provider: AuthProvider, rawInput: String): Result<String>

    suspend fun requestVerificationChallenge(
        provider: AuthProvider,
        normalizedIdentifier: String,
    ): OtpChallengeResult

    suspend fun verifyCode(
        challengeId: String,
        enteredCode: String,
    ): OtpVerificationResult

    suspend fun signInWithGoogleIdToken(
        idToken: String,
        rawNonce: String?,
        email: String?,
        displayName: String?,
        photoUrl: String?,
    ): OtpVerificationResult = OtpVerificationResult.Error("Google Sign-In is not configured")

    suspend fun signOutRemote() {}
}

/**
 * Local-first verification gateway with strict security guards:
 * - In DEBUG builds (`allowSandbox = true`), issues time-limited, rate-limited 6-digit OTPs
 *   for offline QA testing (with `isBackendVerified = false`).
 * - In RELEASE builds (`allowSandbox = false`) when no Supabase/Firebase backend is configured,
 *   refuses to issue or accept fake client-side OTPs so unverified users can never spoof
 *   verified phone/email ownership.
 */
class SandboxAuthVerificationManager(
    private val allowSandbox: Boolean = BuildConfig.ALLOW_SANDBOX_AUTH,
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val rateLimiter: SlidingWindowRateLimiter = SlidingWindowRateLimiter(timeProvider),
) : AuthGateway {

    override val isLiveBackendConnected: Boolean = false
    override val isSandboxEnabled: Boolean = allowSandbox

    private val random = SecureRandom()
    private val activeChallenges = ConcurrentHashMap<String, StoredChallenge>()

    override fun validateIdentifier(provider: AuthProvider, rawInput: String): Result<String> =
        IdentifierValidator.validate(provider, rawInput)

    override suspend fun requestVerificationChallenge(
        provider: AuthProvider,
        normalizedIdentifier: String,
    ): OtpChallengeResult {
        if (!allowSandbox) {
            return OtpChallengeResult.BackendUnavailable(
                "Live account verification requires connecting a backend (Supabase URL & Anon Key). You can still save a local-only profile.",
            )
        }

        val limitKey = "otp_req:${provider.name}:${normalizedIdentifier.lowercase()}"
        val decision = rateLimiter.tryAcquire(limitKey, SlidingWindowRateLimiter.Policies.AUTH_OTP_REQUEST)
        if (decision is SlidingWindowRateLimiter.Decision.Denied) {
            return OtpChallengeResult.RateLimited(((decision.retryAfterMs + 999L) / 1000L).toInt().coerceAtLeast(1))
        }

        pruneExpiredChallenges()
        val now = timeProvider()
        val code = (100_000 + random.nextInt(900_000)).toString()
        val idBytes = ByteArray(16).also { random.nextBytes(it) }
        val id = "otp-" + Base64.getUrlEncoder().withoutPadding().encodeToString(idBytes)
        val expires = now + OTP_TTL_MS
        val stored = StoredChallenge(
            challengeId = id,
            provider = provider,
            normalizedIdentifier = normalizedIdentifier,
            expectedCode = code,
            issuedAtEpochMs = now,
            expiresAtEpochMs = expires,
            attemptsRemaining = MAX_ATTEMPTS,
        )
        activeChallenges[id] = stored
        return OtpChallengeResult.Sent(
            OtpChallenge(
                challengeId = id,
                provider = provider,
                normalizedIdentifier = normalizedIdentifier,
                maskedTarget = IdentifierValidator.mask(provider, normalizedIdentifier),
                issuedAtEpochMs = now,
                expiresAtEpochMs = expires,
                attemptsRemaining = MAX_ATTEMPTS,
                sandboxTestCode = code,
            ),
        )
    }

    override suspend fun verifyCode(challengeId: String, enteredCode: String): OtpVerificationResult {
        if (!allowSandbox) {
            return OtpVerificationResult.Error("Live verification backend is not configured")
        }
        val verifyDecision = rateLimiter.tryAcquire("otp_verify:$challengeId", SlidingWindowRateLimiter.Policies.AUTH_OTP_VERIFY)
        if (verifyDecision is SlidingWindowRateLimiter.Decision.Denied) {
            return OtpVerificationResult.RateLimited(((verifyDecision.retryAfterMs + 999L) / 1000L).toInt().coerceAtLeast(1))
        }

        val challenge = activeChallenges[challengeId] ?: return OtpVerificationResult.Expired
        synchronized(challenge) {
            val current = activeChallenges[challengeId] ?: return OtpVerificationResult.Expired
            val now = timeProvider()
            if (now > current.expiresAtEpochMs) {
                activeChallenges.remove(challengeId)
                return OtpVerificationResult.Expired
            }
            if (current.attemptsRemaining <= 0) {
                activeChallenges.remove(challengeId)
                return OtpVerificationResult.TooManyAttempts
            }

            val clean = enteredCode.filter { it.isDigit() }
            val matches = clean.length == OTP_LENGTH &&
                MessageDigest.isEqual(clean.toByteArray(Charsets.UTF_8), current.expectedCode.toByteArray(Charsets.UTF_8))

            return if (matches) {
                activeChallenges.remove(challengeId)
                OtpVerificationResult.Verified(
                    provider = current.provider,
                    normalizedIdentifier = current.normalizedIdentifier,
                    verifiedAtEpochMs = now,
                    isBackendVerified = false,
                )
            } else {
                val remaining = (current.attemptsRemaining - 1).coerceAtLeast(0)
                if (remaining == 0) {
                    activeChallenges.remove(challengeId)
                    OtpVerificationResult.TooManyAttempts
                } else {
                    activeChallenges[challengeId] = current.copy(attemptsRemaining = remaining)
                    OtpVerificationResult.InvalidCode(attemptsRemaining = remaining)
                }
            }
        }
    }

    private fun pruneExpiredChallenges() {
        val now = timeProvider()
        activeChallenges.entries.removeIf { now > it.value.expiresAtEpochMs }
        if (activeChallenges.size > 128) {
            activeChallenges.clear()
        }
    }

    private data class StoredChallenge(
        val challengeId: String,
        val provider: AuthProvider,
        val normalizedIdentifier: String,
        val expectedCode: String,
        val issuedAtEpochMs: Long,
        val expiresAtEpochMs: Long,
        val attemptsRemaining: Int,
    )

    companion object {
        const val OTP_LENGTH = 6
        const val OTP_TTL_MS = 5 * 60 * 1000L
        const val MAX_ATTEMPTS = 5
        const val RESEND_COOLDOWN_SECONDS = 45
    }
}

object IdentifierValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validate(provider: AuthProvider, rawInput: String): Result<String> {
        val trimmed = rawInput.trim()
        return when (provider) {
            AuthProvider.PHONE -> {
                val digits = trimmed.filter { it.isDigit() }
                if (digits.length !in 9..15) {
                    Result.failure(IllegalArgumentException("Enter a valid phone number with country code (e.g. +212 6XX XXX XXX)"))
                } else {
                    Result.success("+$digits")
                }
            }

            AuthProvider.GMAIL -> {
                val lower = trimmed.lowercase()
                val emailOk = EMAIL_REGEX.matches(lower) &&
                    (lower.endsWith("@gmail.com") || lower.endsWith("@googlemail.com"))
                if (!emailOk) {
                    Result.failure(IllegalArgumentException("Enter a valid Gmail address ending in @gmail.com"))
                } else {
                    Result.success(lower)
                }
            }

            AuthProvider.GOOGLE -> {
                val lower = trimmed.lowercase()
                if (!EMAIL_REGEX.matches(lower)) {
                    Result.failure(IllegalArgumentException("Enter a valid Google account email"))
                } else {
                    Result.success(lower)
                }
            }

            AuthProvider.FACEBOOK -> {
                val cleaned = trimmed.removePrefix("@")
                if (cleaned.length < 3 || (!EMAIL_REGEX.matches(trimmed.lowercase()) && cleaned.contains(" "))) {
                    Result.failure(IllegalArgumentException("Enter a valid Facebook email or username"))
                } else {
                    Result.success(if (EMAIL_REGEX.matches(trimmed.lowercase())) trimmed.lowercase() else "@$cleaned")
                }
            }

            AuthProvider.GUEST -> Result.failure(IllegalArgumentException("Choose a sign-in provider"))
        }
    }

    fun mask(provider: AuthProvider, id: String): String = when (provider) {
        AuthProvider.PHONE -> {
            if (id.length > 6) "${id.take(4)} •••• ${id.takeLast(3)}" else id
        }
        AuthProvider.GMAIL, AuthProvider.GOOGLE -> {
            val parts = id.split("@")
            if (parts.size == 2 && parts[0].length > 2) {
                "${parts[0].take(2)}•••@${parts[1]}"
            } else {
                id
            }
        }
        else -> id
    }
}
