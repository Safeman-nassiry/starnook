package com.starnook.app.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.starnook.app.MainActivity
import com.starnook.app.R
import com.starnook.app.StarNookApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

class StarNookNotificationManager(private val context: Context) {

    companion object {
        const val CHANNEL_NEARBY = "starnook_nearby_spots"
        const val CHANNEL_SOCIAL = "starnook_social_activity"
        const val CHANNEL_WEEKLY = "starnook_weekly_recap"

        private const val REQUEST_WEEKLY_ALARM = 9001
        private const val NOTIF_ID_NEARBY = 1001
        private const val NOTIF_ID_SOCIAL = 1002
        private const val NOTIF_ID_WEEKLY = 1003
    }

    fun ensureChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_NEARBY,
                context.getString(R.string.notif_channel_nearby_title),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_nearby_desc)
            },
            NotificationChannel(
                CHANNEL_SOCIAL,
                context.getString(R.string.notif_channel_social_title),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_social_desc)
            },
            NotificationChannel(
                CHANNEL_WEEKLY,
                context.getString(R.string.notif_channel_weekly_title),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.notif_channel_weekly_desc)
            },
        )
        manager.createNotificationChannels(channels)
    }

    fun hasNotificationPermission(): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun sendNearbySpotNotification(
        placeName: String,
        areaLabel: String,
        enabled: Boolean,
    ): Boolean {
        if (!enabled) return false
        return postNotification(
            channelId = CHANNEL_NEARBY,
            notificationId = NOTIF_ID_NEARBY,
            title = context.getString(R.string.notif_nearby_title, areaLabel),
            body = context.getString(R.string.notif_nearby_body, placeName),
        )
    }

    fun sendSocialActivityNotification(
        title: String,
        body: String,
        enabled: Boolean,
    ): Boolean {
        if (!enabled) return false
        return postNotification(
            channelId = CHANNEL_SOCIAL,
            notificationId = NOTIF_ID_SOCIAL,
            title = title,
            body = body,
        )
    }

    fun sendWeeklyRecapNotification(
        visitedCount: Int,
        savedCount: Int,
        homeCity: String,
        enabled: Boolean,
    ): Boolean {
        if (!enabled) return false
        return postNotification(
            channelId = CHANNEL_WEEKLY,
            notificationId = NOTIF_ID_WEEKLY,
            title = context.getString(R.string.notif_weekly_title, homeCity),
            body = context.resources.getQuantityString(R.plurals.notif_weekly_body, visitedCount, visitedCount, savedCount),
        )
    }

    fun syncWeeklyRecapSchedule(enabled: Boolean) {
        com.starnook.app.workers.WorkScheduler.syncWeeklyRecapWorker(context, enabled)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, WeeklyRecapReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_WEEKLY_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!enabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        // Next Sunday at 11:00 AM local time, repeating weekly (non-exact, battery-friendly)
        val nextSunday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 11)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val daysUntilSunday = (Calendar.SUNDAY - get(Calendar.DAY_OF_WEEK) + 7) % 7
            add(Calendar.DAY_OF_YEAR, if (daysUntilSunday == 0 && timeInMillis <= System.currentTimeMillis()) 7 else daysUntilSunday)
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC,
            nextSunday.timeInMillis,
            AlarmManager.INTERVAL_DAY * 7L,
            pendingIntent,
        )
    }

    @SuppressLint("MissingPermission")
    private fun postNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannels()

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setColor(0xFF06D6A0.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }
}

class WeeklyRecapReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val app = context.applicationContext as? StarNookApplication
        if (app == null) {
            pendingResult.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val repo = app.container.repository
                val prefs = repo.preferencesFlow.first()
                if (prefs.notifyWeeklyRecap) {
                    val visits = repo.visitsFlow.first().size
                    val saved = repo.savedPlacesFlow.first().size
                    app.container.notificationManager.sendWeeklyRecapNotification(
                        visitedCount = visits,
                        savedCount = saved,
                        homeCity = prefs.homeCity,
                        enabled = true,
                    )
                }
            }
            pendingResult.finish()
        }
    }
}
