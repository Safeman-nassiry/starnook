package com.starnook.app.core

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Monitors local database query latency, remote API call volume, and storage/bandwidth
 * budgets so StarNook stays well within free-tier quotas (Supabase, Overpass/Photon, Sentry).
 */
class CostAndQuotaGuard(
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
) {
    data class HealthSnapshot(
        val totalSqlQueries: Long,
        val slowSqlQueries: Long,
        val maxSqlLatencyMs: Long,
        val dailyOsmCalls: Int,
        val dailySupabaseCalls: Int,
        val dailyUploadedPhotoBytes: Long,
        val dailyImageBytesServed: Long,
        val isOsmBudgetNearCap: Boolean,
        val isSupabaseBudgetNearCap: Boolean,
    )

    private var currentDayEpoch = timeProvider() / DAY_MS
    private val totalQueries = AtomicLong(0L)
    private val slowQueries = AtomicLong(0L)
    private val maxQueryMs = AtomicLong(0L)
    private val osmCallsToday = AtomicInteger(0)
    private val supabaseCallsToday = AtomicInteger(0)
    private val uploadedBytesToday = AtomicLong(0L)
    private val imageBytesToday = AtomicLong(0L)

    fun recordSqlQueryDuration(durationMs: Long) {
        totalQueries.incrementAndGet()
        if (durationMs >= SLOW_QUERY_THRESHOLD_MS) {
            slowQueries.incrementAndGet()
        }
        maxQueryMs.updateAndGet { prev -> maxOf(prev, durationMs) }
    }

    fun tryConsumeOsmCall(): Boolean {
        rollDayIfNeeded()
        return osmCallsToday.incrementAndGet() <= DAILY_OSM_CALL_CAP
    }

    fun tryConsumeSupabaseCall(): Boolean {
        rollDayIfNeeded()
        return supabaseCallsToday.incrementAndGet() <= DAILY_SUPABASE_CALL_CAP
    }

    fun canUploadPhotoBytes(bytes: Long): Boolean {
        rollDayIfNeeded()
        return uploadedBytesToday.get() + bytes <= DAILY_UPLOAD_BYTES_CAP
    }

    fun recordUploadedPhotoBytes(bytes: Long) {
        rollDayIfNeeded()
        uploadedBytesToday.addAndGet(bytes.coerceAtLeast(0L))
    }

    fun recordImageCacheBytes(bytes: Long) {
        rollDayIfNeeded()
        imageBytesToday.addAndGet(bytes.coerceAtLeast(0L))
    }

    fun snapshot(): HealthSnapshot {
        rollDayIfNeeded()
        val osm = osmCallsToday.get()
        val supa = supabaseCallsToday.get()
        return HealthSnapshot(
            totalSqlQueries = totalQueries.get(),
            slowSqlQueries = slowQueries.get(),
            maxSqlLatencyMs = maxQueryMs.get(),
            dailyOsmCalls = osm,
            dailySupabaseCalls = supa,
            dailyUploadedPhotoBytes = uploadedBytesToday.get(),
            dailyImageBytesServed = imageBytesToday.get(),
            isOsmBudgetNearCap = osm >= (DAILY_OSM_CALL_CAP * 0.8).toInt(),
            isSupabaseBudgetNearCap = supa >= (DAILY_SUPABASE_CALL_CAP * 0.8).toInt(),
        )
    }

    @Synchronized
    private fun rollDayIfNeeded() {
        val today = timeProvider() / DAY_MS
        if (today != currentDayEpoch) {
            currentDayEpoch = today
            osmCallsToday.set(0)
            supabaseCallsToday.set(0)
            uploadedBytesToday.set(0L)
            imageBytesToday.set(0L)
        }
    }

    companion object {
        private const val DAY_MS = 24 * 60 * 60 * 1000L
        const val SLOW_QUERY_THRESHOLD_MS = 50L
        const val DAILY_OSM_CALL_CAP = 120
        const val DAILY_SUPABASE_CALL_CAP = 600
        const val DAILY_UPLOAD_BYTES_CAP = 15L * 1024L * 1024L // 15 MB/user/day client guard
    }
}
