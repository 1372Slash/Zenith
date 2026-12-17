package com.etrisad.zenith.worker

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.AppUsageMonitorService
import com.etrisad.zenith.service.UsageSyncManager
import com.etrisad.zenith.ui.widget.AppStreakWidget
import com.etrisad.zenith.ui.widget.GlobalStreakWidget
import com.etrisad.zenith.ui.widget.PhoneFreeTimeWidget
import com.etrisad.zenith.ui.widget.RemainingTargetWidget
import com.etrisad.zenith.ui.widget.TotalScreenTimeWidget
import com.etrisad.zenith.util.AlarmTasksSchedulingHelper
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.util.SharedPrefsHelper
import kotlinx.coroutines.flow.first
import java.util.Date

class MidnightResetWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(applicationContext)) return Result.success()
        SharedPrefsHelper.setShortsScreenTimeMs(applicationContext, 0L)
        ScreenUsageHelper.clearCache()
        UsageSyncManager.invalidateSyncCache()

        val app = applicationContext as? ZenithApplication
        val prefsRepo = app?.userPreferencesRepository ?: UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.userPreferencesFlow.first()
        if (prefs.reelsShieldEnabled || prefs.reelsShieldTodayCount > 0) {
            val dayStart = DateTimeUtils.getDayStartTime(
                System.currentTimeMillis(), prefs.dayStartHour, prefs.dayStartMinute
            )
            val todayKey = DateTimeUtils.getDateFormat().format(Date(dayStart))
            if (prefs.reelsShieldTodayDate != todayKey) {
                val history = HashMap(prefs.reelsShieldHistory)
                if (prefs.reelsShieldTodayDate.isNotEmpty()) {
                    history[prefs.reelsShieldTodayDate] = prefs.reelsShieldTodayCount
                }
                val trimmed = history.entries
                    .sortedByDescending { it.key }
                    .take(30)
                    .associate { it.key to it.value }
                val historyByApp = HashMap(prefs.reelsShieldHistoryByApp.mapValues { HashMap(it.value) })
                if (prefs.reelsShieldTodayDate.isNotEmpty() && prefs.reelsShieldTodayByApp.isNotEmpty()) {
                    historyByApp[prefs.reelsShieldTodayDate] = HashMap(prefs.reelsShieldTodayByApp)
                }
                val trimmedByApp = historyByApp.filterKeys { it in trimmed.keys }
                prefsRepo.setReelsShieldCounters(
                    todayDate = todayKey,
                    todayCount = 0,
                    todayByApp = emptyMap(),
                    totalCount = prefs.reelsShieldTotalCount,
                    history = trimmed,
                    historyByApp = trimmedByApp
                )
            }
        }

        if (app != null) {
            try {
                app.shieldRepository.resetDailyRemainingTimes()
                UsageSyncManager(applicationContext, app.shieldRepository, prefsRepo).syncUsageData(force = true)
                prefsRepo.refreshGlobalStreak(app.shieldRepository)
                prefsRepo.refreshAppStreaks(app.shieldRepository)
                prefsRepo.refreshWebStreaks(app.shieldRepository)
            } catch (_: Exception) {
            }
        }

        val hasShieldsOrSchedules = try {
            app != null && (
                app.shieldRepository.allShields.first().isNotEmpty() ||
                    app.shieldRepository.getActiveSchedules().isNotEmpty()
                )
        } catch (_: Exception) {
            false
        }

        val needsService = hasShieldsOrSchedules || prefs.alarmMasterEnabled || prefs.bedtimeEnabled ||
            prefs.eyeCareEnabled || prefs.usageGlimpseEnabled || prefs.pomodoroEnabled ||
            prefs.reelsShieldEnabled
        if (needsService) {
            AppUsageMonitorService.startMonitorService(
                applicationContext,
                ACTION_MIDNIGHT_RESET_SERVICE
            )
        }
        AlarmTasksSchedulingHelper.scheduleMidnightResetTask(
            applicationContext,
            prefs.dayStartHour,
            prefs.dayStartMinute
        )

        GlobalStreakWidget().updateAll(applicationContext)
        AppStreakWidget().updateAll(applicationContext)
        TotalScreenTimeWidget().updateAll(applicationContext)
        RemainingTargetWidget().updateAll(applicationContext)
        PhoneFreeTimeWidget().updateAll(applicationContext)

        return Result.success()
    }

    companion object {
        const val ACTION_MIDNIGHT_RESET_SERVICE = "com.etrisad.zenith.action.MIDNIGHT_RESET_SERVICE"
    }
}
