package com.etrisad.zenith.data.model

import com.etrisad.zenith.ui.theme.ZenithMotion
import com.etrisad.zenith.util.AlarmSuggestionHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import kotlin.random.Random

class AlarmEnhancementsAndMotionTest {

    @Test
    fun soundRotator_cyclesAllFourWithoutReplacementThenResets() {
        val sounds = listOf(
            AlarmSoundItem(id = "a", uri = null, name = "Default", source = AlarmSoundItem.SOURCE_DEFAULT),
            AlarmSoundItem(id = "b", uri = "content://media/1", name = "Morning", source = AlarmSoundItem.SOURCE_SYSTEM),
            AlarmSoundItem(id = "c", uri = "content://doc/2", name = "Birds", source = AlarmSoundItem.SOURCE_FILE),
            AlarmSoundItem(id = "d", uri = "content://doc/3", name = "Chime", source = AlarmSoundItem.SOURCE_FILE)
        )
        val rng = Random(42)

        // First full round: 4 picks must be 4 distinct sounds
        var played = emptySet<String>()
        val round1 = mutableListOf<String>()
        repeat(4) {
            val res = AlarmSoundRotator.pickNext(sounds, played, rng)
            assertNotNull(res)
            round1.add(res!!.picked.id)
            played = res.updatedPlayedIds
        }
        assertEquals(4, round1.toSet().size)
        assertEquals(setOf("a", "b", "c", "d"), played)

        // 5th pick resets the bag and starts round 2 cleanly
        val round2 = mutableListOf<String>()
        repeat(4) {
            val res = AlarmSoundRotator.pickNext(sounds, played, rng)
            assertNotNull(res)
            round2.add(res!!.picked.id)
            played = res.updatedPlayedIds
        }
        assertEquals(4, round2.toSet().size)
        assertEquals(setOf("a", "b", "c", "d"), played)
    }

    @Test
    fun soundRotator_handlesEmptySingleAndStaleIds() {
        assertNull(AlarmSoundRotator.pickNext(emptyList(), emptySet()))

        val single = listOf(AlarmSoundItem(id = "only", uri = null, name = "Default"))
        val singleRes = AlarmSoundRotator.pickNext(single, setOf("only"))
        assertEquals("only", singleRes?.picked?.id)

        val two = listOf(
            AlarmSoundItem(id = "x", uri = null, name = "X"),
            AlarmSoundItem(id = "y", uri = "content://media/2", name = "Y")
        )
        // Stale ID "deleted" is ignored, "x" already played -> must pick "y"
        val next = AlarmSoundRotator.pickNext(two, setOf("x", "deleted"), Random(1))
        assertEquals("y", next?.picked?.id)
        assertEquals(setOf("x", "y"), next?.updatedPlayedIds)
    }

    @Test
    fun clockAndDurationSuggestions_useUserBedtimeAndAlarmHistory() {
        val existing = listOf(
            AlarmItem.createNew(hour = 6, minute = 15, name = "Work 1").copy(snoozeDurationMinutes = 10),
            AlarmItem.createNew(hour = 6, minute = 15, name = "Work 2").copy(snoozeDurationMinutes = 10)
        )
        val clock = AlarmSuggestionHelper.computeClockSuggestions(
            existingAlarms = existing,
            bedtimeEnabled = true,
            bedtimeEndTime = "07:00",
            now = LocalTime.of(22, 10)
        )
        assertEquals("07:00", clock[0].label)
        assertEquals("Bedtime wake", clock[0].reason)
        assertEquals("06:15", clock[1].label)
        assertEquals("Frequent", clock[1].reason)
        assertTrue(clock.any { it.label == "06:30" && it.reason == "+15m backup" })

        val durations = AlarmSuggestionHelper.computeDurationSuggestions(
            existingAlarms = existing,
            bedtimeEnabled = true,
            bedtimeStartTime = "22:30",
            bedtimeEndTime = "06:30",
            now = LocalTime.of(22, 10)
        )
        assertEquals(8, durations[0].hours)
        assertEquals(0, durations[0].minutes)
        assertEquals("Sleep goal", durations[0].reason)
        assertTrue(durations.any { it.minutes == 10 && it.reason == "Snooze habit" })
    }

    @Test
    fun resolveCountdownTarget_rollsOverMidnightWithSeconds() {
        val (h, m, s) = AlarmSuggestionHelper.resolveCountdownTarget(
            hours = 0,
            minutes = 1,
            seconds = 30,
            now = LocalTime.of(23, 59, 45)
        )
        assertEquals(0, h)
        assertEquals(1, m)
        assertEquals(15, s)
    }

    @Test
    fun zenithMotion_matchesOfficialM3ExpressiveTokensAndInverseSquareScaling() {
        // Official M3 Expressive Spatial tokens
        val fastSpatial = ZenithMotion.fastSpatial<Float>(1.0f)
        assertEquals(0.6f, fastSpatial.dampingRatio, 0.001f)
        assertEquals(800f, fastSpatial.stiffness, 0.01f)

        val defaultSpatial = ZenithMotion.defaultSpatial<Float>(1.0f)
        assertEquals(0.8f, defaultSpatial.dampingRatio, 0.001f)
        assertEquals(380f, defaultSpatial.stiffness, 0.01f)

        val slowSpatial = ZenithMotion.slowSpatial<Float>(1.0f)
        assertEquals(0.8f, slowSpatial.dampingRatio, 0.001f)
        assertEquals(200f, slowSpatial.stiffness, 0.01f)

        // Official M3 Expressive Effects tokens (critically damped, never bounce)
        assertEquals(1.0f, ZenithMotion.fastEffects<Float>(1.0f).dampingRatio, 0.001f)
        assertEquals(3800f, ZenithMotion.fastEffects<Float>(1.0f).stiffness, 0.01f)
        assertEquals(1.0f, ZenithMotion.defaultEffects<Float>(1.0f).dampingRatio, 0.001f)
        assertEquals(1600f, ZenithMotion.defaultEffects<Float>(1.0f).stiffness, 0.01f)
        assertEquals(1.0f, ZenithMotion.slowEffects<Float>(1.0f).dampingRatio, 0.001f)
        assertEquals(800f, ZenithMotion.slowEffects<Float>(1.0f).stiffness, 0.01f)

        // Inverse-square stiffness scaling preserves damping ratio
        assertEquals(1520f, ZenithMotion.defaultSpatial<Float>(0.5f).stiffness, 0.01f)
        assertEquals(0.8f, ZenithMotion.defaultSpatial<Float>(0.5f).dampingRatio, 0.001f)
        assertEquals(95f, ZenithMotion.defaultSpatial<Float>(2.0f).stiffness, 0.01f)
        assertEquals(0.8f, ZenithMotion.defaultSpatial<Float>(2.0f).dampingRatio, 0.001f)
        assertEquals(190, ZenithMotion.scaledDurationMillis(380, 0.5f))
        assertEquals(760, ZenithMotion.scaledDurationMillis(380, 2.0f))
    }
}
