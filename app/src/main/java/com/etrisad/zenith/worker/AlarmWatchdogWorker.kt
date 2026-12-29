package com.etrisad.zenith.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.etrisad.zenith.R
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.receiver.AlarmBroadcastReceiver
import com.etrisad.zenith.service.AlarmOverlayActivity
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class AlarmWatchdogWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(applicationContext)) return Result.success()
        return try {
            val app = applicationContext as ZenithApplication
            val prefs = app.userPreferencesRepository.userPreferencesFlow.first()
            if (!prefs.alarmMasterEnabled) return Result.success()

            val alarms = app.userPreferencesRepository.parseAlarms(prefs.alarmsJson)
            val enabledAlarms = alarms.filter { it.enabled }
            if (enabledAlarms.isEmpty()) return Result.success()

            val now = System.currentTimeMillis()
            val windowMs = 15 * 60 * 1000L
            val lastDismiss = AlarmBroadcastReceiver.lastDismissAt(applicationContext)
            val recentlyDismissed = lastDismiss > 0L && now - lastDismiss < windowMs
            for (alarm in enabledAlarms) {
                if (AlarmOverlayActivity.isShowing) break
                val lastHandled = AlarmBroadcastReceiver.lastHandledAt(
                    applicationContext,
                    alarm.timeString,
                    alarm.id
                )
                val pendingSnooze = AlarmBroadcastReceiver.getPendingSnooze(
                    applicationContext,
                    alarm.timeString,
                    alarm.id
                )
                val shouldTriggerSnooze = com.etrisad.zenith.util.AlarmSchedulePolicy.shouldWatchdogTriggerMissedSnooze(
                    alarm = alarm,
                    pendingSnooze = pendingSnooze,
                    nowMillis = now,
                    lastHandledAtMs = lastHandled,
                    windowMs = windowMs
                )
                if (shouldTriggerSnooze) {
                    fireMissedAlarmNotification(
                        alarmTime = alarm.timeString,
                        alarmId = alarm.id,
                        snoozeCount = pendingSnooze?.snoozeCount ?: 0
                    )
                    continue
                }
                if (recentlyDismissed) continue

                val scheduledTriggerAt = AlarmBroadcastReceiver.scheduledTriggerAt(
                    applicationContext,
                    alarm.timeString,
                    alarm.id
                )
                val shouldTrigger = com.etrisad.zenith.util.AlarmSchedulePolicy.shouldWatchdogTriggerMissedAlarm(
                    alarm = alarm,
                    nowMillis = now,
                    lastHandledAtMs = lastHandled,
                    scheduledTriggerAtMs = scheduledTriggerAt,
                    windowMs = windowMs,
                    pendingSnoozeTriggerAtMs = pendingSnooze?.triggerAtMillis ?: 0L
                )
                if (shouldTrigger) {
                    fireMissedAlarmNotification(alarm.timeString, alarm.id)
                }
            }
            Result.success()
        } catch (e: Exception) {
            Result.success()
        }
    }

    private fun fireMissedAlarmNotification(
        alarmTime: String,
        alarmId: Long = 0L,
        snoozeCount: Int = 0
    ) {
        try {
            val channelId = "zenith_alarm_channel"
            val manager = applicationContext.getSystemService(NotificationManager::class.java)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val existing = manager.getNotificationChannel(channelId)
                if (existing == null) {
                    val channel = NotificationChannel(
                        channelId, "Alarm", NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Alarm alerts"
                        setBypassDnd(true)
                        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                    }
                    manager.createNotificationChannel(channel)
                } else if (!existing.canBypassDnd() ||
                    existing.lockscreenVisibility != android.app.Notification.VISIBILITY_PUBLIC
                ) {
                    existing.setBypassDnd(true)
                    existing.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                    manager.createNotificationChannel(existing)
                }
            }

            val activityIntent = Intent(applicationContext, AlarmOverlayActivity::class.java).apply {
                putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
                if (alarmId > 0L) putExtra(AlarmBroadcastReceiver.EXTRA_ALARM_ID, alarmId)
                if (snoozeCount > 0) putExtra(AlarmOverlayActivity.EXTRA_SNOOZE_COUNT, snoozeCount)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
            val requestCode = 30000 + ((alarmTime.hashCode() and 0x7fffffff) % 10000) +
                (((alarmId % 1000L + 1000L) % 1000L).toInt())
            val pendingIntent = PendingIntent.getActivity(
                applicationContext, requestCode, activityIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(applicationContext, channelId)
                .setContentTitle(if (snoozeCount > 0) "Missed Snoozed Alarm" else "Missed Alarm")
                .setContentText("It's $alarmTime!")
                .setSmallIcon(R.drawable.ic_flag)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setFullScreenIntent(pendingIntent, true)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                builder.setTimeoutAfter(60_000L)
            }

            manager.notify(2003, builder.build())
        } catch (e: Exception) {
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "AlarmWatchdogWorker"

        fun enqueue(context: Context) {
            val request = PeriodicWorkRequestBuilder<AlarmWatchdogWorker>(
                15, TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
