package com.etrisad.zenith.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.etrisad.zenith.R
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

class DailyUsageWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(applicationContext)) return Result.success()

        val app = applicationContext as? ZenithApplication
        val prefsRepo = app?.userPreferencesRepository ?: UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.userPreferencesFlow.first()
        val dayStartHour = prefs.dayStartHour
        val dayStartMinute = prefs.dayStartMinute

        val isBackup = inputData.getBoolean("is_backup", false)
        val nowCal = Calendar.getInstance()
        val currentHour = nowCal.get(Calendar.HOUR_OF_DAY)
        val currentMinute = nowCal.get(Calendar.MINUTE)

        if (isBackup) {
            val isLateNight = currentHour == 23
            val isEarlyMorning = currentHour == 0 && currentMinute <= 30
            if (!isLateNight && !isEarlyMorning) return Result.success()
        }

        val database = ZenithDatabase.getDatabase(applicationContext)
        val dayStartMinutes = dayStartHour * 60 + dayStartMinute
        val nowMinutes = currentHour * 60 + currentMinute
        val minutesSinceDayStart = if (nowMinutes >= dayStartMinutes) {
            nowMinutes - dayStartMinutes
        } else {
            nowMinutes + (1440 - dayStartMinutes)
        }

        if (minutesSinceDayStart in 0..14) {
            try {
                database.shieldDao().resetDailyRemainingTimes()
                if (nowCal.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY) {
                    database.shieldDao().resetWeeklyRemainingTimes()
                }
                prefsRepo.setIncentiveLockGoalsMetToday(false)
                prefsRepo.resetIncentiveBonusUsesIfNeeded()
                ScreenUsageHelper.clearCache()
            } catch (_: Exception) {
            }
        }

        val now = System.currentTimeMillis()
        val dateString = DateTimeUtils.getDayStartDateString(now, dayStartHour, dayStartMinute)
        DbLogBuffer.d("ZenithDB", "DAILY_WORKER_START: isBackup=$isBackup date=$dateString")

        val repository = app?.shieldRepository ?: return Result.success()
        try {
            val syncManager = UsageSyncManager(applicationContext, repository, prefsRepo)
            syncManager.syncUsageData(force = true)
            DbLogBuffer.d("ZenithDB", "DAILY_WORKER_SAVE: completed idempotent usage sync for date=$dateString")
        } catch (e: Exception) {
            DbLogBuffer.e("ZenithDB", "DAILY_WORKER_FAILED: ${e::class.simpleName}: ${e.message}")
            return Result.retry()
        }

        if (!isBackup) {
            sendDataSavedNotification()
        }

        return Result.success()
    }

    private fun sendDataSavedNotification() {
        val channelId = "zenith_usage_sync"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(channelId, "Usage Sync", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
        manager.notify(
            999,
            NotificationCompat.Builder(applicationContext, channelId)
                .setContentTitle("Daily Report Prepared")
                .setContentText("Your usage has been safely saved.")
                .setSmallIcon(R.drawable.ic_calendar)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setAutoCancel(true)
                .setGroup("zenith_system")
                .build()
        )
    }

    companion object {
        fun schedule(context: Context) {
            val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
            val calendar = Calendar.getInstance()
            val now = calendar.timeInMillis
            calendar.set(Calendar.HOUR_OF_DAY, 23)
            calendar.set(Calendar.MINUTE, 58)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            if (calendar.timeInMillis <= now) calendar.add(Calendar.DAY_OF_YEAR, 1)

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "DailyUsageSyncWorker",
                ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<DailyUsageWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(calendar.timeInMillis - now, TimeUnit.MILLISECONDS)
                    .setConstraints(constraints)
                    .setInputData(workDataOf("is_backup" to false))
                    .build()
            )
        }
    }
}
