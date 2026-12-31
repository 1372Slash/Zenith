package com.etrisad.zenith.service

import android.content.Context
import com.etrisad.zenith.data.preferences.PomodoroTimerMode
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.PomodoroCountUp
import com.etrisad.zenith.util.PomodoroXp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CountUpFinishResult(
    val saved: Boolean,
    val elapsedMillis: Long,
    val awardedXp: Int,
    val wasCapped: Boolean
)

object PomodoroSessionCoordinator {
    private val finishMutex = Mutex()

    suspend fun finishAndResetSession(
        context: Context,
        prefsRepo: UserPreferencesRepository,
        shieldRepository: ShieldRepository?,
        recordCountUp: Boolean = true
    ): CountUpFinishResult? = finishMutex.withLock {
        val now = System.currentTimeMillis()
        val prefs = prefsRepo.userPreferencesFlow.first()
        val wasRunning = prefs.isPomodoroRunning(now)
        val isCountUp = prefs.pomodoroTimerMode == PomodoroTimerMode.COUNT_UP
        val isPaused = SharedMonitoringState.isPomodoroPaused || prefs.isPomodoroCountUpPersistedPaused()
        val rawElapsed = if (isCountUp && wasRunning) {
            val computed = when {
                isPaused && SharedMonitoringState.pomodoroPausedElapsedMillis >= 0L ->
                    SharedMonitoringState.pomodoroPausedElapsedMillis
                isPaused && prefs.pomodoroPausedElapsedMillis >= 0L ->
                    prefs.pomodoroPausedElapsedMillis
                isPaused && SharedMonitoringState.pomodoroPauseTimestamp > 0L ->
                    (SharedMonitoringState.pomodoroPauseTimestamp - prefs.pomodoroSessionStartTimestamp).coerceAtLeast(0L)
                prefs.pomodoroBreakEndTimestamp > now && prefs.pomodoroPausedElapsedMillis >= 0L ->
                    prefs.pomodoroPausedElapsedMillis
                else -> (now - prefs.pomodoroSessionStartTimestamp).coerceAtLeast(0L)
            }
            computed.coerceAtLeast(0L)
        } else {
            0L
        }

        prefsRepo.setPomodoroEnabled(false)
        prefsRepo.setPomodoroSessionEndTimestamp(0L)
        prefsRepo.setPomodoroSessionStartTimestamp(0L)
        prefsRepo.setPomodoroPausedElapsedMillis(PomodoroCountUp.PAUSED_ELAPSED_NONE)
        prefsRepo.setPomodoroBreakEndTimestamp(0L)
        prefsRepo.setPomodoroCurrentSessionNumber(1)

        SharedMonitoringState.isPomodoroActive = false
        SharedMonitoringState.isPomodoroBlockingActive = false
        SharedMonitoringState.isPomodoroRelaxedMode = false
        SharedMonitoringState.isPomodoroStrictLockMode = false
        SharedMonitoringState.isPomodoroCountUp = false
        SharedMonitoringState.pomodoroSessionEndTimestamp = 0L
        SharedMonitoringState.pomodoroSessionStartTimestamp = 0L
        SharedMonitoringState.pomodoroPausedElapsedMillis = PomodoroCountUp.PAUSED_ELAPSED_NONE
        SharedMonitoringState.isPomodoroBreakActive = false
        SharedMonitoringState.isPomodoroPaused = false
        SharedMonitoringState.isPomodoroPausedByFaceDown = false
        SharedMonitoringState.pomodoroPauseTimestamp = 0L

        PomodoroNotificationHelper.cancelNotification(context)
        ZenithNotificationListener.restorePomodoroNotifications(context)

        if (!isCountUp || !wasRunning || !recordCountUp) return@withLock null

        val wasCapped = PomodoroCountUp.isAtOrOverCap(rawElapsed)
        val finalElapsed = PomodoroCountUp.cappedDurationMillis(rawElapsed)
        if (!PomodoroCountUp.shouldSave(finalElapsed)) {
            return@withLock CountUpFinishResult(
                saved = false,
                elapsedMillis = finalElapsed,
                awardedXp = 0,
                wasCapped = false
            )
        }

        var awardedXp = 0
        try {
            val dateStr = DateTimeUtils.getDayStartDateString(
                now, prefs.dayStartHour, prefs.dayStartMinute
            )
            val focusMinutes = (finalElapsed / 60_000L).toInt().coerceAtLeast(1)
            shieldRepository?.recordPomodoroSession(
                date = dateStr,
                focusMillis = finalElapsed,
                sessionNumber = 1
            )
            val streakDays = prefsRepo.recordPomodoroStreak(dateStr)
            awardedXp = PomodoroXp.xpForSession(
                focusMinutes = focusMinutes,
                relaxedMode = prefs.pomodoroRelaxedMode,
                streakDays = streakDays
            )
            prefsRepo.awardPomodoroXp(
                todayDate = dateStr,
                xp = awardedXp
            )
        } catch (_: Exception) {
        }

        CountUpFinishResult(
            saved = true,
            elapsedMillis = finalElapsed,
            awardedXp = awardedXp,
            wasCapped = wasCapped
        )
    }
}
