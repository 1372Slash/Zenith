package com.etrisad.zenith.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.preferences.PomodoroTimerMode
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.PomodoroNotificationHelper
import com.etrisad.zenith.service.PomodoroSessionCoordinator
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.util.PomodoroCountUp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PomodoroNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = appContext as? ZenithApplication
                val prefsRepo = app?.userPreferencesRepository ?: UserPreferencesRepository(appContext)
                when (action) {
                    PomodoroNotificationHelper.ACTION_PAUSE -> {
                        val prefs = prefsRepo.userPreferencesFlow.first()
                        val now = System.currentTimeMillis()
                        val alreadyPaused = SharedMonitoringState.isPomodoroPaused || prefs.isPomodoroCountUpPersistedPaused()
                        if (prefs.isPomodoroRunning(now) &&
                            prefs.pomodoroPauseable &&
                            !alreadyPaused
                        ) {
                            SharedMonitoringState.isPomodoroPaused = true
                            SharedMonitoringState.pomodoroPauseTimestamp = now
                            SharedMonitoringState.isPomodoroBlockingActive = false
                            if (prefs.pomodoroTimerMode == PomodoroTimerMode.COUNT_UP) {
                                val elapsed = prefs.computeCountUpElapsedMillis(now, isPaused = false)
                                SharedMonitoringState.pomodoroPausedElapsedMillis = elapsed
                                prefsRepo.setPomodoroPausedElapsedMillis(elapsed)
                            }
                        }
                    }
                    PomodoroNotificationHelper.ACTION_RESUME -> {
                        val prefs = prefsRepo.userPreferencesFlow.first()
                        val isPaused = SharedMonitoringState.isPomodoroPaused || prefs.isPomodoroCountUpPersistedPaused()
                        if (isPaused) {
                            val now = System.currentTimeMillis()
                            val pausedAt = SharedMonitoringState.pomodoroPauseTimestamp
                            val pauseDuration = if (pausedAt > 0L) (now - pausedAt).coerceAtLeast(0L) else 0L
                            if (prefs.pomodoroTimerMode == PomodoroTimerMode.COUNT_UP) {
                                val frozenElapsed = SharedMonitoringState.pomodoroPausedElapsedMillis.takeIf { it >= 0L }
                                    ?: prefs.pomodoroPausedElapsedMillis.takeIf { it >= 0L }
                                    ?: if (pausedAt > 0L) (pausedAt - prefs.pomodoroSessionStartTimestamp).coerceAtLeast(0L) else 0L
                                if (prefs.pomodoroBreakEndTimestamp > 0L && pausedAt > 0L && prefs.pomodoroBreakEndTimestamp > pausedAt) {
                                    val newBreakEnd = prefs.pomodoroBreakEndTimestamp + pauseDuration
                                    val newStartTs = (newBreakEnd - frozenElapsed).coerceAtLeast(1L)
                                    prefsRepo.setPomodoroBreakEndTimestamp(newBreakEnd)
                                    prefsRepo.setPomodoroSessionStartTimestamp(newStartTs)
                                    SharedMonitoringState.pomodoroSessionStartTimestamp = newStartTs
                                } else {
                                    val newStartTs = (now - frozenElapsed).coerceAtLeast(1L)
                                    prefsRepo.setPomodoroBreakEndTimestamp(0L)
                                    prefsRepo.setPomodoroSessionStartTimestamp(newStartTs)
                                    prefsRepo.setPomodoroPausedElapsedMillis(PomodoroCountUp.PAUSED_ELAPSED_NONE)
                                    SharedMonitoringState.pomodoroSessionStartTimestamp = newStartTs
                                    SharedMonitoringState.pomodoroPausedElapsedMillis = PomodoroCountUp.PAUSED_ELAPSED_NONE
                                }
                            } else if (pauseDuration > 0L) {
                                if (prefs.pomodoroSessionEndTimestamp > 0L) {
                                    prefsRepo.setPomodoroSessionEndTimestamp(
                                        prefs.pomodoroSessionEndTimestamp + pauseDuration
                                    )
                                }
                                if (prefs.pomodoroBreakEndTimestamp > 0L) {
                                    prefsRepo.setPomodoroBreakEndTimestamp(
                                        prefs.pomodoroBreakEndTimestamp + pauseDuration
                                    )
                                }
                            }
                            SharedMonitoringState.isPomodoroPaused = false
                            SharedMonitoringState.pomodoroPauseTimestamp = 0L
                            SharedMonitoringState.isPomodoroBlockingActive = !prefs.pomodoroRelaxedMode
                        }
                    }
                    PomodoroNotificationHelper.ACTION_STOP -> {
                        PomodoroSessionCoordinator.finishAndResetSession(
                            context = appContext,
                            prefsRepo = prefsRepo,
                            shieldRepository = app?.shieldRepository,
                            recordCountUp = true
                        )
                        return@launch
                    }
                }

                val prefs = prefsRepo.userPreferencesFlow.first()
                PomodoroNotificationHelper.updateFromPreferences(appContext, prefs)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
