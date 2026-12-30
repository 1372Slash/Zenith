package com.etrisad.zenith.util

import java.util.Locale

object PomodoroCountUp {
    const val MIN_SAVE_DURATION_MILLIS = 60_000L
    const val MAX_SESSION_DURATION_MILLIS = 8L * 60L * 60L * 1000L
    const val RING_CYCLE_MILLIS = 60L * 60L * 1000L
    const val PUZZLE_UNLOCK_MINUTES = 5
    const val PUZZLE_UNLOCK_MILLIS = PUZZLE_UNLOCK_MINUTES * 60_000L
    const val PAUSED_ELAPSED_NONE = -1L

    fun shouldSave(elapsedMillis: Long): Boolean =
        elapsedMillis >= MIN_SAVE_DURATION_MILLIS

    fun cappedDurationMillis(elapsedMillis: Long): Long =
        elapsedMillis.coerceIn(0L, MAX_SESSION_DURATION_MILLIS)

    fun isAtOrOverCap(elapsedMillis: Long): Boolean =
        elapsedMillis >= MAX_SESSION_DURATION_MILLIS

    fun ringProgress(elapsedMillis: Long): Float {
        if (elapsedMillis <= 0L) return 0f
        val cyclePos = elapsedMillis % RING_CYCLE_MILLIS
        return if (cyclePos == 0L) 1f else (cyclePos.toFloat() / RING_CYCLE_MILLIS).coerceIn(0f, 1f)
    }

    fun computeElapsedMillis(
        sessionStartTimestamp: Long,
        pausedElapsedMillis: Long,
        breakEndTimestamp: Long,
        now: Long,
        isPaused: Boolean,
        pauseTimestamp: Long = 0L
    ): Long {
        if (sessionStartTimestamp <= 0L) return 0L
        val raw = when {
            isPaused && pausedElapsedMillis >= 0L -> pausedElapsedMillis
            isPaused && pauseTimestamp > 0L -> (pauseTimestamp - sessionStartTimestamp).coerceAtLeast(0L)
            breakEndTimestamp > now && pausedElapsedMillis >= 0L -> pausedElapsedMillis
            else -> (now - sessionStartTimestamp).coerceAtLeast(0L)
        }
        return cappedDurationMillis(raw)
    }

    fun formatDuration(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            "${hours}h ${minutes}m ${seconds}s"
        } else {
            "${minutes}m ${seconds}s"
        }
    }

    fun formatClock(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
