package com.etrisad.zenith.data.model

import com.squareup.moshi.JsonClass
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class NeuroWakeProfile(
    val displayName: String,
    val subtitle: String
) {
    GENTLE(
        displayName = "Gentle",
        subtitle = "Pre-wake primer, soft looming, 4-trial PVT"
    ),
    BALANCED(
        displayName = "Balanced",
        subtitle = "520 Hz looming, voice escalation, 480 nm light & 5-trial PVT"
    ),
    DEEP_SLEEPER(
        displayName = "Deep Sleeper",
        subtitle = "Fast escalation, upright lock, energizing breath & 6-trial PVT"
    );

    fun toDefaultConfig(
        enabled: Boolean = true,
        userDisplayName: String = "",
        vocalAwakeningEnabled: Boolean = false
    ): NeuroWakeConfig = when (this) {
        GENTLE -> NeuroWakeConfig(
            enabled = enabled,
            profile = GENTLE,
            sentinelAudioEnabled = true,
            sentinelVoiceEnabled = true,
            userDisplayName = userDisplayName,
            melanopicLightEnabled = true,
            adaptivePvtEnabled = true,
            posturalUprightLockEnabled = false,
            arousalBreathEnabled = false,
            acousticBreathVerifyEnabled = true,
            vocalAwakeningEnabled = vocalAwakeningEnabled,
            preWakePrimerMinutes = 10,
            relapseGuardEnabled = true
        )
        BALANCED -> NeuroWakeConfig(
            enabled = enabled,
            profile = BALANCED,
            sentinelAudioEnabled = true,
            sentinelVoiceEnabled = true,
            userDisplayName = userDisplayName,
            melanopicLightEnabled = true,
            adaptivePvtEnabled = true,
            posturalUprightLockEnabled = true,
            arousalBreathEnabled = false,
            acousticBreathVerifyEnabled = true,
            vocalAwakeningEnabled = vocalAwakeningEnabled,
            preWakePrimerMinutes = 0,
            relapseGuardEnabled = true
        )
        DEEP_SLEEPER -> NeuroWakeConfig(
            enabled = enabled,
            profile = DEEP_SLEEPER,
            sentinelAudioEnabled = true,
            sentinelVoiceEnabled = true,
            userDisplayName = userDisplayName,
            melanopicLightEnabled = true,
            adaptivePvtEnabled = true,
            posturalUprightLockEnabled = true,
            arousalBreathEnabled = true,
            acousticBreathVerifyEnabled = true,
            vocalAwakeningEnabled = vocalAwakeningEnabled,
            preWakePrimerMinutes = 10,
            relapseGuardEnabled = true
        )
    }
}

@JsonClass(generateAdapter = true)
data class NeuroWakeConfig(
    val enabled: Boolean = false,
    val profile: NeuroWakeProfile = NeuroWakeProfile.BALANCED,
    val sentinelAudioEnabled: Boolean = true,
    val sentinelVoiceEnabled: Boolean = true,
    val userDisplayName: String = "",
    val melanopicLightEnabled: Boolean = true,
    val adaptivePvtEnabled: Boolean = true,
    val posturalUprightLockEnabled: Boolean = true,
    val arousalBreathEnabled: Boolean = false,
    val acousticBreathVerifyEnabled: Boolean = true,
    val vocalAwakeningEnabled: Boolean = false,
    val preWakePrimerMinutes: Int = 0,
    val relapseGuardEnabled: Boolean = true
) {
    /** Seconds of unresponsiveness before Sentinel Unfamiliar Voice escalates. */
    val voiceEscalationDelaySeconds: Int
        get() = when (profile) {
            NeuroWakeProfile.GENTLE -> 35
            NeuroWakeProfile.BALANCED -> 25
            NeuroWakeProfile.DEEP_SLEEPER -> 15
        }

    /** Base number of Adaptive Micro-PVT trials before closed-loop extensions. */
    val basePvtTrials: Int
        get() = when (profile) {
            NeuroWakeProfile.GENTLE -> 4
            NeuroWakeProfile.BALANCED -> 5
            NeuroWakeProfile.DEEP_SLEEPER -> 6
        }

    /** Probability of a NO-GO prefrontal inhibition trial in the PVT gate. */
    val noGoRatio: Float
        get() = when (profile) {
            NeuroWakeProfile.GENTLE -> 0.20f
            NeuroWakeProfile.BALANCED -> 0.25f
            NeuroWakeProfile.DEEP_SLEEPER -> 0.30f
        }

    /** Number of Locus Coeruleus energizing breath cycles when arousalBreathEnabled is true. */
    val arousalBreathCycles: Int
        get() = when (profile) {
            NeuroWakeProfile.GENTLE -> 6
            NeuroWakeProfile.BALANCED -> 8
            NeuroWakeProfile.DEEP_SLEEPER -> 10
        }

    fun sanitized(): NeuroWakeConfig = copy(
        userDisplayName = userDisplayName.trim().take(32),
        preWakePrimerMinutes = preWakePrimerMinutes.coerceIn(0, 15)
    )
}

data class NeuroWakeSessionResult(
    val medianReactionMs: Int,
    val lapseCount: Int,
    val noGoErrors: Int,
    val falseStarts: Int,
    val readinessScore: Int,
    val ambientLux: Float,
    val roomLightBonusApplied: Boolean,
    val relapseGuardScheduled: Boolean,
    val vocalVerified: Boolean = false,
    val breathVerifiedByMic: Boolean = false
)

@JsonClass(generateAdapter = true)
data class NeuroWakeHistoryEntry(
    val timestampMs: Long,
    val alarmTime: String,
    val readinessScore: Int = 0,
    val medianReactionMs: Int = 0,
    val lapseCount: Int = 0,
    val noGoErrors: Int = 0,
    val roomLightBonusApplied: Boolean = false,
    val vocalVerified: Boolean = false,
    val breathVerifiedByMic: Boolean = false,
    val profileName: String = NeuroWakeProfile.BALANCED.name,
    val alarmName: String = "Alarm",
    val alarmFiredAtMs: Long = 0L,
    val dismissedAtMs: Long = timestampMs,
    val snoozeCount: Int = 0,
    val usedSentinel: Boolean = true
) {
    /** Seconds elapsed from alarm ring start until user actually dismissed the alarm. */
    val wakeDurationSeconds: Int
        get() = if (alarmFiredAtMs > 0L && dismissedAtMs >= alarmFiredAtMs) {
            ((dismissedAtMs - alarmFiredAtMs) / 1000L).toInt().coerceAtMost(3600)
        } else 0
}

data class NeuroWakeInsightsSummary(
    val sessionCount: Int,
    val avgReadinessScore: Int,
    val avgMedianReactionMs: Int,
    val totalLapses: Int,
    val vocalVerifiedCount: Int,
    val latestReadinessScore: Int,
    val recentScores: List<Int>,
    val readinessDeltaVsPrevious: Int
)

/**
 * Unified wake-up statistics across ALL alarms (both regular alarms and Sentinel Neuro-Wake alarms).
 */
data class AlarmWakeOverviewStats(
    val totalWakes: Int,
    val avgAlarmStartMinutes: Int,
    val avgWakeUpMinutes: Int,
    val avgTimeToDismissSeconds: Int,
    val avgSnoozes: Float,
    val sentinelWakesCount: Int,
    val avgReadinessScore: Int,
    val avgMedianReactionMs: Int,
    val totalLapses: Int
) {
    val avgAlarmStartFormatted: String get() = AlarmWakeStatsCalculator.formatMinutesOfDay(avgAlarmStartMinutes)
    val avgWakeUpFormatted: String get() = AlarmWakeStatsCalculator.formatMinutesOfDay(avgWakeUpMinutes)
    val avgTimeToDismissFormatted: String get() = AlarmWakeStatsCalculator.formatWakeLatency(avgTimeToDismissSeconds)
}

object NeuroWakeInsightsCalculator {
    const val MAX_STORED_ENTRIES = 90

    fun appendAndTrim(
        existing: List<NeuroWakeHistoryEntry>,
        entry: NeuroWakeHistoryEntry
    ): List<NeuroWakeHistoryEntry> = (existing + entry)
        .sortedBy { it.timestampMs }
        .takeLast(MAX_STORED_ENTRIES)

    /**
     * Summarizes up to the last 7 Sentinel wake sessions for readiness trends.
     */
    fun summarizeRecent(entries: List<NeuroWakeHistoryEntry>, windowSize: Int = 7): NeuroWakeInsightsSummary? {
        val sentinelEntries = entries.filter { it.usedSentinel && it.readinessScore > 0 }
        if (sentinelEntries.isEmpty()) return null
        val sorted = sentinelEntries.sortedBy { it.timestampMs }
        val recent = sorted.takeLast(windowSize.coerceAtLeast(1))
        val validRts = recent.map { it.medianReactionMs }.filter { it > 0 }
        val avgReadiness = recent.map { it.readinessScore }.average().toInt().coerceIn(0, 100)
        val avgRt = if (validRts.isNotEmpty()) validRts.average().toInt() else 0
        val totalLapses = recent.sumOf { it.lapseCount }
        val vocalCount = recent.count { it.vocalVerified }
        val latest = recent.last().readinessScore

        val prevWindow = sorted.dropLast(recent.size).takeLast(windowSize)
        val delta = if (prevWindow.isNotEmpty()) {
            avgReadiness - prevWindow.map { it.readinessScore }.average().toInt()
        } else if (recent.size >= 2) {
            latest - recent.first().readinessScore
        } else 0

        return NeuroWakeInsightsSummary(
            sessionCount = recent.size,
            avgReadinessScore = avgReadiness,
            avgMedianReactionMs = avgRt,
            totalLapses = totalLapses,
            vocalVerifiedCount = vocalCount,
            latestReadinessScore = latest,
            recentScores = recent.map { it.readinessScore.coerceIn(0, 100) },
            readinessDeltaVsPrevious = delta
        )
    }
}

object AlarmWakeStatsCalculator {
    private const val MINUTES_PER_DAY = 24 * 60

    fun parseAlarmMinutesOfDay(alarmTime: String): Int? {
        val parts = alarmTime.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun millisToMinutesOfDay(epochMillis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /**
     * Circular mean over a 24-hour clock so alarms spanning midnight (e.g. 23:50 and 00:10) average to 00:00.
     */
    fun circularMeanMinutesOfDay(minutesList: List<Int>): Int {
        if (minutesList.isEmpty()) return 0
        var sinSum = 0.0
        var cosSum = 0.0
        for (m in minutesList) {
            val angle = 2.0 * PI * (m.mod(MINUTES_PER_DAY).toDouble() / MINUTES_PER_DAY.toDouble())
            sinSum += sin(angle)
            cosSum += cos(angle)
        }
        var meanAngle = atan2(sinSum / minutesList.size, cosSum / minutesList.size)
        if (meanAngle < 0) meanAngle += 2.0 * PI
        return ((meanAngle / (2.0 * PI)) * MINUTES_PER_DAY).roundToInt().mod(MINUTES_PER_DAY)
    }

    fun formatMinutesOfDay(minutesOfDay: Int): String {
        val normalized = minutesOfDay.mod(MINUTES_PER_DAY)
        return String.format(Locale.US, "%02d:%02d", normalized / 60, normalized % 60)
    }

    fun formatWakeLatency(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        return when {
            safe < 60 -> "${safe}s"
            safe < 3600 -> {
                val mins = safe / 60
                val remSec = safe % 60
                if (remSec == 0) "${mins}m" else "${mins}m ${remSec}s"
            }
            else -> "${safe / 3600}h ${(safe % 3600) / 60}m"
        }
    }

    fun summarizeAllAlarms(entries: List<NeuroWakeHistoryEntry>): AlarmWakeOverviewStats? {
        if (entries.isEmpty()) return null
        val alarmStartMins = entries.mapNotNull { entry ->
            parseAlarmMinutesOfDay(entry.alarmTime)
                ?: entry.alarmFiredAtMs.takeIf { it > 0L }?.let(::millisToMinutesOfDay)
        }
        val wakeUpMins = entries.map { entry ->
            val ts = if (entry.dismissedAtMs > 0L) entry.dismissedAtMs else entry.timestampMs
            millisToMinutesOfDay(ts)
        }
        val validDurations = entries.map { it.wakeDurationSeconds }.filter { it > 0 }
        val avgDurationSec = if (validDurations.isNotEmpty()) validDurations.average().roundToInt() else 0
        val avgSnoozes = entries.map { it.snoozeCount }.average().toFloat()

        val sentinel = entries.filter { it.usedSentinel && it.readinessScore > 0 }
        val validRts = sentinel.map { it.medianReactionMs }.filter { it > 0 }

        return AlarmWakeOverviewStats(
            totalWakes = entries.size,
            avgAlarmStartMinutes = if (alarmStartMins.isNotEmpty()) circularMeanMinutesOfDay(alarmStartMins) else 0,
            avgWakeUpMinutes = circularMeanMinutesOfDay(wakeUpMins),
            avgTimeToDismissSeconds = avgDurationSec,
            avgSnoozes = avgSnoozes,
            sentinelWakesCount = sentinel.size,
            avgReadinessScore = if (sentinel.isNotEmpty()) sentinel.map { it.readinessScore }.average().roundToInt() else 0,
            avgMedianReactionMs = if (validRts.isNotEmpty()) validRts.average().roundToInt() else 0,
            totalLapses = sentinel.sumOf { it.lapseCount }
        )
    }

    fun dayStartMillis(epochMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
