package com.starnook.app.workers

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.starnook.app.StarNookApplication
import com.starnook.app.data.local.entity.SyncOutboxEntity
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.min

class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? StarNookApplication ?: return Result.failure()
        val container = app.container
        if (!container.cloudSyncGateway.isCloudConnected) {
            return Result.success()
        }

        return runCatching {
            val outboxDao = container.database.syncOutboxDao()
            outboxDao.resetInFlightToPending()
            val now = System.currentTimeMillis()
            val batch = outboxDao.getReadyBatch(now, limit = 25)
            var shouldRetry = false

            if (batch.isNotEmpty()) {
                batch.forEach { outboxDao.markInFlight(it.id) }
                val outcomes = container.cloudSyncGateway.syncOutboxBatch(batch)

                outcomes.forEach { outcome ->
                    val item = batch.firstOrNull { it.id == outcome.outboxId } ?: return@forEach
                    if (outcome.success) {
                        outboxDao.deleteById(item.id)
                    } else {
                        val nextAttempt = item.attemptCount + 1
                        val permanent = !outcome.retryable || nextAttempt >= MAX_RETRY_ATTEMPTS
                        val backoffMs = min(3_600_000L, 15_000L * (1L shl nextAttempt.coerceAtMost(8)))
                        outboxDao.markFailed(
                            id = item.id,
                            status = if (permanent) SyncOutboxEntity.STATUS_FAILED_PERMANENT else SyncOutboxEntity.STATUS_PENDING,
                            attemptCount = nextAttempt,
                            lastError = outcome.errorMessage?.take(200),
                            nextRetryAtEpochMs = System.currentTimeMillis() + backoffMs,
                        )
                        if (!permanent) shouldRetry = true
                    }
                }
            }

            // Pull latest community spots & batched comments from Supabase into local Room cache
            val prefs = container.repository.preferencesFlow.first()
            container.cloudSyncGateway.pullCommunityFeedPage(
                city = prefs.homeCity.takeIf { it.isNotBlank() },
                limit = 30,
            ).onSuccess { page ->
                container.repository.mergeCloudFeedPage(page)
            }

            if (shouldRetry) Result.retry() else Result.success()
        }.getOrElse { err ->
            container.errorTracker.recordError("cloud_sync_worker", err)
            Result.retry()
        }
    }

    companion object {
        private const val MAX_RETRY_ATTEMPTS = 6
    }
}

class MaintenanceWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? StarNookApplication ?: return Result.failure()
        val container = app.container
        return runCatching {
            container.repository.clearImageCache()
            container.errorTracker.pruneOldEvents()
            val thirtyDaysAgo = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000L)
            container.database.syncOutboxDao().pruneOldFailures(thirtyDaysAgo)

            // Write an automatic rolling local backup snapshot in app-private backups/
            val backupJson = container.repository.exportBackupJson()
            val backupDir = File(applicationContext.filesDir, "backups").apply { if (!exists()) mkdirs() }
            val latest = File(backupDir, "auto_backup_latest.json")
            val previous = File(backupDir, "auto_backup_previous.json")
            if (latest.exists()) {
                latest.copyTo(previous, overwrite = true)
            }
            latest.writeText(backupJson)
            Result.success()
        }.getOrElse { err ->
            container.errorTracker.recordError("maintenance_worker", err)
            Result.retry()
        }
    }
}

class WeeklyRecapWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? StarNookApplication ?: return Result.failure()
        val container = app.container
        return runCatching {
            val prefs = container.repository.preferencesFlow.first()
            if (prefs.notifyWeeklyRecap) {
                val visitsCount = container.database.visitDao().getCount()
                val savedCount = container.database.savedPlaceDao().getCount()
                container.notificationManager.sendWeeklyRecapNotification(
                    visitedCount = visitsCount,
                    savedCount = savedCount,
                    homeCity = prefs.homeCity,
                    enabled = true,
                )
            }
            Result.success()
        }.getOrElse { err ->
            container.errorTracker.recordError("weekly_recap_worker", err)
            Result.success()
        }
    }
}

object WorkScheduler {
    private const val WORK_MAINTENANCE = "starnook_daily_maintenance"
    private const val WORK_OUTBOX_PERIODIC = "starnook_outbox_periodic"
    private const val WORK_OUTBOX_IMMEDIATE = "starnook_outbox_immediate"
    private const val WORK_WEEKLY_RECAP = "starnook_weekly_recap"

    fun scheduleMaintenance(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<MaintenanceWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_MAINTENANCE,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun scheduleOutboxSync(context: Context, isCloudConnected: Boolean) {
        if (!isCloudConnected) return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val periodic = PeriodicWorkRequestBuilder<CloudSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_OUTBOX_PERIODIC,
            ExistingPeriodicWorkPolicy.KEEP,
            periodic,
        )
    }

    fun triggerImmediateOutboxSync(context: Context, isCloudConnected: Boolean) {
        if (!isCloudConnected) return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val oneshot = OneTimeWorkRequestBuilder<CloudSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_OUTBOX_IMMEDIATE,
            ExistingWorkPolicy.REPLACE,
            oneshot,
        )
    }

    fun syncWeeklyRecapWorker(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_WEEKLY_RECAP)
            return
        }
        val request = PeriodicWorkRequestBuilder<WeeklyRecapWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(7, TimeUnit.DAYS)
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK_WEEKLY_RECAP,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
