package com.etrisad.zenith.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.etrisad.zenith.MainActivity
import com.etrisad.zenith.R
import com.etrisad.zenith.data.preferences.PomodoroTimerMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.receiver.PomodoroNotificationReceiver
import com.etrisad.zenith.util.PomodoroCountUp
import java.util.Locale

object PomodoroNotificationHelper {
    const val CHANNEL_ID = "zenith_pomodoro_channel"
    const val NOTIFICATION_ID = 8810

    const val ACTION_PAUSE = "com.etrisad.zenith.action.POMODORO_PAUSE"
    const val ACTION_RESUME = "com.etrisad.zenith.action.POMODORO_RESUME"
    const val ACTION_STOP = "com.etrisad.zenith.action.POMODORO_STOP"

    private const val END_GRACE_MILLIS = 2_000L

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Notifications.pomodoroChannel),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Notifications.pomodoroChannelDesc)
            setShowBadge(false)
            enableVibration(false)
            enableLights(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun updateNotification(
        context: Context,
        isSessionActive: Boolean,
        isBreakActive: Boolean,
        isPaused: Boolean,
        remainingMillis: Long,
        currentSession: Int,
        totalSessions: Int,
        pauseable: Boolean,
        isCountUp: Boolean = false,
        elapsedMillis: Long = 0L,
        startedAtMillis: Long = 0L
    ) {
        if (!isSessionActive) {
            cancelNotification(context)
            return
        }

        ensureChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val now = System.currentTimeMillis()
        val remaining = remainingMillis.coerceAtLeast(0L)
        val endsAtMillis = now + remaining
        val effectiveElapsed = elapsedMillis.coerceAtLeast(0L)
        val countUpFocusRunning = isCountUp && !isBreakActive
        val chronometerBase = if (countUpFocusRunning) now - effectiveElapsed else endsAtMillis
        val sessionLabel = "Session $currentSession of $totalSessions"
        val strings = com.etrisad.zenith.i18n.AppStringsHolder.current

        val title = when {
            isPaused -> strings.t(com.etrisad.zenith.i18n.StringKey.Notifications.pomodoroPaused)
            isCountUp && isBreakActive -> strings.t(com.etrisad.zenith.i18n.StringKey.Notifications.pomodoroTemporaryAccess)
            isBreakActive -> strings.t(com.etrisad.zenith.i18n.StringKey.Notifications.pomodoroBreak)
            else -> strings.t(com.etrisad.zenith.i18n.StringKey.Notifications.pomodoroFocus)
        }

        val text = when {
            countUpFocusRunning && isPaused -> "${PomodoroCountUp.formatClock(effectiveElapsed)} • ${strings.t(com.etrisad.zenith.i18n.StringKey.Pomodoro.pausedOpenFocus)}"
            countUpFocusRunning -> "${strings.t(com.etrisad.zenith.i18n.StringKey.Notifications.pomodoroOpenFocus)} • ${strings.t(com.etrisad.zenith.i18n.StringKey.Pomodoro.startedAt, formatEnd(context, startedAtMillis.takeIf { it > 0L } ?: chronometerBase))}"
            isCountUp && isBreakActive && isPaused -> "${formatClock(remaining)} left • ${strings.t(com.etrisad.zenith.i18n.StringKey.Notifications.pomodoroTemporaryAccess)}"
            isCountUp && isBreakActive -> "${strings.t(com.etrisad.zenith.i18n.StringKey.Notifications.pomodoroTemporaryAccess)} • ends at ${formatEnd(context, endsAtMillis)}"
            isPaused -> "${formatClock(remaining)} left • $sessionLabel"
            isBreakActive -> "$sessionLabel • break ends at ${formatEnd(context, endsAtMillis)}"
            else -> "$sessionLabel • ends at ${formatEnd(context, endsAtMillis)}"
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseResumeIntent = Intent(context, PomodoroNotificationReceiver::class.java).apply {
            action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
        }
        val pauseResumePendingIntent = PendingIntent.getBroadcast(
            context,
            1,
            pauseResumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, PomodoroNotificationReceiver::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_snooze)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openPendingIntent)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(false)
            .setShowWhen(!isPaused)
            .setWhen(chronometerBase)
            .setUsesChronometer(!isPaused)
            .setChronometerCountDown(!isPaused && !countUpFocusRunning)
            .setTimeoutAfter(if (isPaused || countUpFocusRunning) 0L else remaining + END_GRACE_MILLIS)

        builder.addAction(0, strings.t(com.etrisad.zenith.i18n.StringKey.Notifications.openApp), openPendingIntent)
        if (pauseable) {
            builder.addAction(0, if (isPaused) "Resume" else "Pause", pauseResumePendingIntent)
        }
        builder.addAction(
            0,
            if (isCountUp) strings.t(com.etrisad.zenith.i18n.StringKey.Notifications.pomodoroFinish) else "Stop",
            stopPendingIntent
        )

        manager.notify(NOTIFICATION_ID, builder.build())
    }

    fun updateFromPreferences(context: Context, preferences: UserPreferences): Boolean {
        val now = System.currentTimeMillis()
        if (!preferences.isPomodoroRunning(now)) {
            cancelNotification(context)
            return false
        }

        val breakEnd = preferences.pomodoroBreakEndTimestamp
        val isBreak = breakEnd > now
        if (preferences.pomodoroTimerMode == PomodoroTimerMode.COUNT_UP) {
            val isPaused = SharedMonitoringState.isPomodoroPaused || preferences.isPomodoroCountUpPersistedPaused()
            val elapsed = preferences.computeCountUpElapsedMillis(
                now = now,
                isPaused = isPaused,
                pauseTimestamp = SharedMonitoringState.pomodoroPauseTimestamp
            )
            val reference = if (isPaused && SharedMonitoringState.pomodoroPauseTimestamp > 0L) {
                SharedMonitoringState.pomodoroPauseTimestamp
            } else {
                now
            }
            updateNotification(
                context = context,
                isSessionActive = true,
                isBreakActive = isBreak,
                isPaused = isPaused,
                remainingMillis = if (isBreak) (breakEnd - reference).coerceAtLeast(0L) else 0L,
                currentSession = 1,
                totalSessions = 1,
                pauseable = preferences.pomodoroPauseable,
                isCountUp = true,
                elapsedMillis = elapsed,
                startedAtMillis = preferences.pomodoroSessionStartTimestamp
            )
            return true
        }

        val sessionEnd = preferences.pomodoroSessionEndTimestamp
        val isPaused = SharedMonitoringState.isPomodoroPaused
        val endsAt = if (isBreak) breakEnd else sessionEnd
        val reference = if (isPaused && SharedMonitoringState.pomodoroPauseTimestamp > 0L) {
            SharedMonitoringState.pomodoroPauseTimestamp
        } else {
            now
        }

        updateNotification(
            context = context,
            isSessionActive = true,
            isBreakActive = isBreak,
            isPaused = isPaused,
            remainingMillis = (endsAt - reference).coerceAtLeast(0L),
            currentSession = preferences.pomodoroCurrentSessionNumber,
            totalSessions = preferences.pomodoroSessionCount,
            pauseable = preferences.pomodoroPauseable,
            isCountUp = false
        )
        return true
    }

    fun cancelNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID)
    }

    private fun formatClock(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        return String.format(Locale.US, "%02d:%02d", totalSeconds / 60L, totalSeconds % 60L)
    }

    private fun formatEnd(context: Context, timestampMillis: Long): String =
        com.etrisad.zenith.util.DateTimeUtils.formatClockTimeMillis(
            millis = timestampMillis,
            is24Hour = com.etrisad.zenith.util.DateTimeUtils.is24HourFormat(context)
        )
}
