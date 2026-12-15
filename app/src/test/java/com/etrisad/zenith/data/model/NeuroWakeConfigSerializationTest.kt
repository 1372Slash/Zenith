package com.etrisad.zenith.data.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeuroWakeConfigSerializationTest {

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    private val listAdapter = moshi.adapter<List<AlarmItem>>(
        Types.newParameterizedType(List::class.java, AlarmItem::class.java)
    )

    @Test
    fun legacyAlarmJson_withoutNeuroWakeConfig_deserializesSafely() {
        val legacyJson = """
            [
              {
                "id": 1001,
                "hour": 6,
                "minute": 30,
                "name": "Legacy Morning",
                "enabled": true,
                "days": [2, 3, 4, 5, 6]
              }
            ]
        """.trimIndent()

        val parsed = listAdapter.fromJson(legacyJson)
        assertEquals(1, parsed?.size)
        val alarm = parsed!!.first()
        assertEquals("Legacy Morning", alarm.name)
        assertFalse(alarm.neuroWakeConfig.enabled)
        assertEquals(NeuroWakeProfile.BALANCED, alarm.neuroWakeConfig.profile)
    }

    @Test
    fun neuroWakeConfig_roundTripPreservesAllPresetsAndSanitizesInputs() {
        val raw = NeuroWakeProfile.DEEP_SLEEPER.toDefaultConfig(
            enabled = true,
            userDisplayName = "   Alexandria   ",
            vocalAwakeningEnabled = true
        ).copy(preWakePrimerMinutes = 99)

        val sanitized = raw.sanitized()
        assertEquals("Alexandria", sanitized.userDisplayName)
        assertEquals(15, sanitized.preWakePrimerMinutes)

        val alarm = AlarmItem.createNew(hour = 5, minute = 45, name = "Sentinel Test")
            .copy(neuroWakeConfig = sanitized)
        val json = listAdapter.toJson(listOf(alarm))
        val restored = listAdapter.fromJson(json)!!.first()

        assertTrue(restored.neuroWakeConfig.enabled)
        assertEquals(NeuroWakeProfile.DEEP_SLEEPER, restored.neuroWakeConfig.profile)
        assertEquals("Alexandria", restored.neuroWakeConfig.userDisplayName)
        assertTrue(restored.neuroWakeConfig.arousalBreathEnabled)
        assertTrue(restored.neuroWakeConfig.vocalAwakeningEnabled)
        assertTrue(restored.neuroWakeConfig.relapseGuardEnabled)
        assertEquals(15, restored.neuroWakeConfig.preWakePrimerMinutes)
    }

    @Test
    fun neuroWakeHistory_serializesTrimsAndSummarizesTrendsAccurately() {
        val historyAdapter = moshi.adapter<List<NeuroWakeHistoryEntry>>(
            Types.newParameterizedType(List::class.java, NeuroWakeHistoryEntry::class.java)
        )
        var entries = emptyList<NeuroWakeHistoryEntry>()
        for (i in 1..95) {
            entries = NeuroWakeInsightsCalculator.appendAndTrim(
                entries,
                NeuroWakeHistoryEntry(
                    timestampMs = i * 86_400_000L,
                    alarmTime = "06:30",
                    readinessScore = (60 + i % 35).coerceAtMost(98),
                    medianReactionMs = (540 - (i % 35) * 4).coerceAtLeast(310),
                    lapseCount = if (i % 5 == 0) 1 else 0,
                    noGoErrors = 0,
                    vocalVerified = i % 2 == 0,
                    usedSentinel = true
                )
            )
        }
        assertEquals(NeuroWakeInsightsCalculator.MAX_STORED_ENTRIES, entries.size)

        val json = historyAdapter.toJson(entries)
        val restored = historyAdapter.fromJson(json)!!
        assertEquals(NeuroWakeInsightsCalculator.MAX_STORED_ENTRIES, restored.size)

        val summary = NeuroWakeInsightsCalculator.summarizeRecent(restored, windowSize = 7)!!
        assertEquals(7, summary.sessionCount)
        assertEquals(7, summary.recentScores.size)
        assertTrue(summary.vocalVerifiedCount in 3..4)
    }

    @Test
    fun alarmWakeStatsCalculator_aggregatesStandardAndSentinelAlarmsAndMidnightCircularMean() {
        // Circular mean of 23:50 and 00:10 should be 00:00
        val midnightMean = AlarmWakeStatsCalculator.circularMeanMinutesOfDay(listOf(23 * 60 + 50, 10))
        assertEquals("00:00", AlarmWakeStatsCalculator.formatMinutesOfDay(midnightMean))

        val baseFired = 1_700_000_000_000L
        val mixedEntries = listOf(
            // Standard non-Sentinel alarm (took 90s to turn off, 1 snooze)
            NeuroWakeHistoryEntry(
                timestampMs = baseFired + 90_000L,
                alarmTime = "06:30",
                alarmName = "Work",
                alarmFiredAtMs = baseFired,
                dismissedAtMs = baseFired + 90_000L,
                snoozeCount = 1,
                usedSentinel = false
            ),
            // Sentinel Neuro-Wake alarm (took 150s to turn off, 0 snoozes, 92% readiness)
            NeuroWakeHistoryEntry(
                timestampMs = baseFired + 86_400_000L + 150_000L,
                alarmTime = "06:50",
                alarmName = "Morning Sentinel",
                alarmFiredAtMs = baseFired + 86_400_000L,
                dismissedAtMs = baseFired + 86_400_000L + 150_000L,
                snoozeCount = 0,
                usedSentinel = true,
                readinessScore = 92,
                medianReactionMs = 380,
                lapseCount = 0
            )
        )

        val overview = AlarmWakeStatsCalculator.summarizeAllAlarms(mixedEntries)!!
        assertEquals(2, overview.totalWakes)
        assertEquals("06:40", overview.avgAlarmStartFormatted)
        assertEquals(120, overview.avgTimeToDismissSeconds)
        assertEquals("2m", overview.avgTimeToDismissFormatted)
        assertEquals(0.5f, overview.avgSnoozes, 0.01f)
        assertEquals(1, overview.sentinelWakesCount)
        assertEquals(92, overview.avgReadinessScore)
        assertEquals(380, overview.avgMedianReactionMs)
    }
}
