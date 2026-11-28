package com.starnook.app.core

import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe sliding-window rate limiter keyed by operation + subject.
 * Protects auth, comments, place creation, reports, uploads, and remote API lookups
 * against rapid double-taps, brute-force attempts, and automated abuse.
 */
class SlidingWindowRateLimiter(
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
) {
    data class Policy(
        val maxRequests: Int,
        val windowMs: Long,
        val minIntervalMs: Long = 0L,
    )

    sealed interface Decision {
        data object Allowed : Decision
        data class Denied(val retryAfterMs: Long) : Decision
    }

    private class Bucket {
        val timestamps = ArrayDeque<Long>()
    }

    private val buckets = ConcurrentHashMap<String, Bucket>()

    fun tryAcquire(key: String, policy: Policy): Decision {
        val now = timeProvider()
        val bucket = buckets.computeIfAbsent(key) { Bucket() }
        synchronized(bucket) {
            val cutoff = now - policy.windowMs
            while (bucket.timestamps.isNotEmpty() && bucket.timestamps.first() <= cutoff) {
                bucket.timestamps.removeFirst()
            }
            val lastTs = bucket.timestamps.lastOrNull()
            if (lastTs != null && policy.minIntervalMs > 0L) {
                val sinceLast = now - lastTs
                if (sinceLast < policy.minIntervalMs) {
                    return Decision.Denied(retryAfterMs = policy.minIntervalMs - sinceLast)
                }
            }
            if (bucket.timestamps.size >= policy.maxRequests) {
                val oldest = bucket.timestamps.first()
                val retryAfter = (oldest + policy.windowMs - now).coerceAtLeast(1L)
                return Decision.Denied(retryAfterMs = retryAfter)
            }
            bucket.timestamps.addLast(now)
            if (buckets.size > 512) {
                pruneStaleBuckets(now)
            }
            return Decision.Allowed
        }
    }

    fun reset(key: String) {
        buckets.remove(key)
    }

    private fun pruneStaleBuckets(now: Long) {
        val iterator = buckets.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            synchronized(entry.value) {
                if (entry.value.timestamps.isEmpty() || now - entry.value.timestamps.last() > 3_600_000L) {
                    iterator.remove()
                }
            }
        }
    }

    object Policies {
        val AUTH_OTP_REQUEST = Policy(maxRequests = 4, windowMs = 15 * 60_000L, minIntervalMs = 30_000L)
        val AUTH_OTP_VERIFY = Policy(maxRequests = 6, windowMs = 5 * 60_000L, minIntervalMs = 400L)
        val COMMENT_POST = Policy(maxRequests = 5, windowMs = 60_000L, minIntervalMs = 2_000L)
        val PLACE_CREATE = Policy(maxRequests = 3, windowMs = 5 * 60_000L, minIntervalMs = 3_000L)
        val REPORT_SUBMIT = Policy(maxRequests = 3, windowMs = 10 * 60_000L, minIntervalMs = 5_000L)
        val PHOTO_IMPORT = Policy(maxRequests = 10, windowMs = 60_000L, minIntervalMs = 300L)
        val INTERACTION_TOGGLE = Policy(maxRequests = 30, windowMs = 10_000L, minIntervalMs = 200L)
        val LIVE_DISCOVERY = Policy(maxRequests = 12, windowMs = 60_000L, minIntervalMs = 1_200L)
    }
}
