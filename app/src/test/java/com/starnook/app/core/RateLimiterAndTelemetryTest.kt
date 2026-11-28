package com.starnook.app.core

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class RateLimiterAndTelemetryTest {

    @Test
    fun slidingWindowRateLimiterEnforcesWindowAndCooldown() {
        var now = 1_000_000L
        val limiter = SlidingWindowRateLimiter { now }
        val policy = SlidingWindowRateLimiter.Policy(maxRequests = 3, windowMs = 60_000L, minIntervalMs = 1_000L)

        assertTrue(limiter.tryAcquire("k1", policy) is SlidingWindowRateLimiter.Decision.Allowed)
        now += 200L
        assertTrue(limiter.tryAcquire("k1", policy) is SlidingWindowRateLimiter.Decision.Denied)

        now += 1_000L
        assertTrue(limiter.tryAcquire("k1", policy) is SlidingWindowRateLimiter.Decision.Allowed)
        now += 1_500L
        assertTrue(limiter.tryAcquire("k1", policy) is SlidingWindowRateLimiter.Decision.Allowed)
        now += 1_500L
        // 4th request inside 60s window is denied
        assertTrue(limiter.tryAcquire("k1", policy) is SlidingWindowRateLimiter.Decision.Denied)

        // After window expires, allowed again
        now += 61_000L
        assertTrue(limiter.tryAcquire("k1", policy) is SlidingWindowRateLimiter.Decision.Allowed)
    }

    @Test
    fun errorTrackerRedactsPiiAndCapsRingBuffer() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tracker = ErrorTracker(context, sentryDsn = "")
        tracker.clearAll()

        val raw = "Failed auth for user salma.benali@gmail.com phone +212 612-345-678 " +
            "Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.sig path /data/user/0/com.starnook.app/files/secret"
        val clean = ErrorTracker.sanitize(raw)
        assertFalse(clean.contains("salma.benali@gmail.com"))
        assertFalse(clean.contains("612-345-678"))
        assertFalse(clean.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(clean.contains("/data/user/0"))
        assertTrue(clean.contains("[REDACTED_EMAIL]"))
        assertTrue(clean.contains("[REDACTED_PHONE]"))
        assertTrue(clean.contains("[REDACTED_TOKEN]"))
        assertTrue(clean.contains("[REDACTED_PATH]"))

        repeat(115) { idx ->
            tracker.recordErrorSync("test_src", IllegalStateException("Error #$idx"))
        }
        val stored = tracker.readRecentEvents()
        assertEquals(100, stored.size)
        assertTrue(stored.last().sanitizedMessage.contains("114"))
    }

    @Test
    fun parseSentryDsnExtractsEndpointAndPublicKeySafely() {
        val parsed = ErrorTracker.parseSentryDsn("https://abc123def456@o12345.ingest.sentry.io/67890")
        assertNotNull(parsed)
        assertEquals("https://o12345.ingest.sentry.io/api/67890/store/", parsed!!.storeEndpoint)
        assertEquals("abc123def456", parsed.publicKey)
        assertNull(ErrorTracker.parseSentryDsn("not-a-valid-dsn"))
    }

    @Test
    fun costAndQuotaGuardTracksSlowQueriesAndDailyCaps() {
        var now = 1_700_000_000_000L
        val guard = CostAndQuotaGuard { now }
        guard.recordSqlQueryDuration(10L)
        guard.recordSqlQueryDuration(85L)

        repeat(CostAndQuotaGuard.DAILY_OSM_CALL_CAP) {
            assertTrue(guard.tryConsumeOsmCall())
        }
        assertFalse(guard.tryConsumeOsmCall())

        val snap = guard.snapshot()
        assertEquals(2L, snap.totalSqlQueries)
        assertEquals(1L, snap.slowSqlQueries)
        assertEquals(85L, snap.maxSqlLatencyMs)

        // Next day resets counters
        now += 24L * 60 * 60 * 1000L
        assertTrue(guard.tryConsumeOsmCall())
    }
}
