package com.starnook.app.data.auth

import com.starnook.app.core.SlidingWindowRateLimiter
import com.starnook.app.domain.model.AuthProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthVerificationManagerTest {

    @Test
    fun phoneAndGmailValidationEnforceValidFormats() {
        val manager = SandboxAuthVerificationManager(allowSandbox = true)

        assertTrue(manager.validateIdentifier(AuthProvider.PHONE, "+212 612-345-678").isSuccess)
        assertTrue(manager.validateIdentifier(AuthProvider.PHONE, "1234").isFailure)

        assertTrue(manager.validateIdentifier(AuthProvider.GMAIL, "salma.rabat@gmail.com").isSuccess)
        assertTrue(manager.validateIdentifier(AuthProvider.GMAIL, "salma@yahoo.com").isFailure)

        assertTrue(manager.validateIdentifier(AuthProvider.GOOGLE, "user@company.ma").isSuccess)
        assertTrue(manager.validateIdentifier(AuthProvider.GOOGLE, "invalid-email").isFailure)
    }

    @Test
    fun otpChallengeRequiresExactCodeAndTracksAttemptsAndExpiry() = runTest {
        var currentTime = 1_700_000_000_000L
        val manager = SandboxAuthVerificationManager(
            allowSandbox = true,
            timeProvider = { currentTime },
            rateLimiter = SlidingWindowRateLimiter(timeProvider = { currentTime }),
        )

        val sent = manager.requestVerificationChallenge(AuthProvider.PHONE, "+212612345678")
        assertTrue(sent is OtpChallengeResult.Sent)
        val challenge = (sent as OtpChallengeResult.Sent).challenge
        val expectedCode = challenge.sandboxTestCode!!

        currentTime += 500L
        val wrong = manager.verifyCode(challenge.challengeId, "000000")
        assertTrue(wrong is OtpVerificationResult.InvalidCode)
        assertEquals(4, (wrong as OtpVerificationResult.InvalidCode).attemptsRemaining)

        currentTime += 500L
        val ok = manager.verifyCode(challenge.challengeId, expectedCode)
        assertTrue(ok is OtpVerificationResult.Verified)
        val verified = ok as OtpVerificationResult.Verified
        assertEquals("+212612345678", verified.normalizedIdentifier)
        assertEquals(false, verified.isBackendVerified)

        // Expired challenge cannot be verified
        val expiredSent = manager.requestVerificationChallenge(AuthProvider.GMAIL, "test@gmail.com")
        val expiredChallenge = (expiredSent as OtpChallengeResult.Sent).challenge
        currentTime += SandboxAuthVerificationManager.OTP_TTL_MS + 1_000L
        val expiredResult = manager.verifyCode(expiredChallenge.challengeId, expiredChallenge.sandboxTestCode!!)
        assertEquals(OtpVerificationResult.Expired, expiredResult)
    }

    @Test
    fun otpLocksOutAfterMaxFailedAttempts() = runTest {
        var currentTime = 1_700_000_000_000L
        val manager = SandboxAuthVerificationManager(
            allowSandbox = true,
            timeProvider = { currentTime },
            rateLimiter = SlidingWindowRateLimiter(timeProvider = { currentTime }),
        )
        val sent = manager.requestVerificationChallenge(AuthProvider.PHONE, "+212612345678")
        val challenge = (sent as OtpChallengeResult.Sent).challenge
        val wrongCode = if (challenge.sandboxTestCode == "111111") "222222" else "111111"

        repeat(SandboxAuthVerificationManager.MAX_ATTEMPTS - 1) {
            currentTime += 1_000L
            val res = manager.verifyCode(challenge.challengeId, wrongCode)
            assertTrue(res is OtpVerificationResult.InvalidCode)
        }
        currentTime += 1_000L
        val finalRes = manager.verifyCode(challenge.challengeId, wrongCode)
        assertEquals(OtpVerificationResult.TooManyAttempts, finalRes)
    }

    @Test
    fun releaseModeBlocksSandboxOtpGenerationAndVerification() = runTest {
        val releaseManager = SandboxAuthVerificationManager(allowSandbox = false)
        val result = releaseManager.requestVerificationChallenge(AuthProvider.GMAIL, "attacker@gmail.com")
        assertTrue(result is OtpChallengeResult.BackendUnavailable)

        val verify = releaseManager.verifyCode("any-id", "123456")
        assertTrue(verify is OtpVerificationResult.Error)
        assertNull((result as? OtpChallengeResult.Sent)?.challenge?.sandboxTestCode)
    }

    @Test
    fun rateLimitsRepeatedOtpRequestsForSameIdentifier() = runTest {
        var currentTime = 1_700_000_000_000L
        val manager = SandboxAuthVerificationManager(
            allowSandbox = true,
            timeProvider = { currentTime },
            rateLimiter = SlidingWindowRateLimiter(timeProvider = { currentTime }),
        )
        val first = manager.requestVerificationChallenge(AuthProvider.PHONE, "+212612345678")
        assertTrue(first is OtpChallengeResult.Sent)

        // Immediate retry within 30s cooldown is blocked
        val second = manager.requestVerificationChallenge(AuthProvider.PHONE, "+212612345678")
        assertTrue(second is OtpChallengeResult.RateLimited)
    }
}
