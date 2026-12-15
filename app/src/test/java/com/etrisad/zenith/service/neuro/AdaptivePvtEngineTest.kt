package com.etrisad.zenith.service.neuro

import com.etrisad.zenith.data.model.NeuroWakeConfig
import com.etrisad.zenith.data.model.NeuroWakeProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AdaptivePvtEngineTest {

    @Test
    fun alertUser_passesQuicklyWithHighReadinessAndAccurateMedianRt() {
        val config = NeuroWakeProfile.BALANCED.toDefaultConfig(enabled = true)
        val engine = AdaptivePvtEngine(config, Random(42))

        val rts = listOf(310, 340, 390, 420)
        rts.forEach { rt ->
            val res = engine.recordGoResponse(rt)
            assertFalse(res.inertiaSpike)
            assertEquals(PvtFeedbackKind.SHARP, res.feedbackKind)
        }
        val finalNoGo = engine.recordNoGoPassed()
        assertFalse(finalNoGo.inertiaSpike)
        assertTrue("Alert user must complete in base 5 trials", finalNoGo.state.isCompleted)
        assertTrue(finalNoGo.state.readinessScore >= AdaptivePvtEngine.READINESS_PASS_THRESHOLD)
        // Median of [310, 340, 390, 420] = (340 + 390) / 2 = 365
        assertEquals(365, finalNoGo.state.medianReactionMs)
        assertEquals(0, finalNoGo.state.lapseCount)
        assertEquals(0, finalNoGo.state.noGoErrors)
    }

    @Test
    fun sleepInertiaAndZombieTaps_triggerInertiaSpikeAndExtendTrials() {
        val config = NeuroWakeProfile.BALANCED.toDefaultConfig(enabled = true)
        val engine = AdaptivePvtEngine(config, Random(7))

        val falseStart = engine.recordFalseStart()
        assertTrue(falseStart.inertiaSpike)
        assertEquals(1, falseStart.state.falseStarts)

        val lapse = engine.recordGoResponse(820)
        assertTrue(lapse.inertiaSpike)
        assertEquals(PvtFeedbackKind.LAPSE, lapse.feedbackKind)
        assertEquals(1, lapse.state.lapseCount)
        assertEquals("Target trials must adaptively increase by 1", 6, lapse.state.targetTrials)

        val noGoErr = engine.recordNoGoError()
        assertTrue(noGoErr.inertiaSpike)
        assertEquals(PvtFeedbackKind.NO_GO_ERROR, noGoErr.feedbackKind)
        assertEquals(1, noGoErr.state.noGoErrors)
        assertEquals(7, noGoErr.state.targetTrials)
        assertFalse(noGoErr.state.isCompleted)
    }

    @Test
    fun ambientLightBoost_appliesOnceWhenRoomLightsTurnOn() {
        val engine = AdaptivePvtEngine(NeuroWakeProfile.BALANCED.toDefaultConfig(enabled = true), Random(1))
        val dark = engine.updateAmbientLight(currentLux = 2f, baselineLux = 1f)
        assertFalse(dark.roomLightBonusApplied)
        assertEquals(0, dark.readinessScore)

        val lit = engine.updateAmbientLight(currentLux = 45f, baselineLux = 1f)
        assertTrue(lit.roomLightBonusApplied)
        assertEquals(AdaptivePvtEngine.ROOM_LIGHT_BONUS_POINTS, lit.readinessScore)

        // Repeated light updates should not stack infinite bonus
        val litAgain = engine.updateAmbientLight(currentLux = 120f, baselineLux = 1f)
        assertEquals(AdaptivePvtEngine.ROOM_LIGHT_BONUS_POINTS, litAgain.readinessScore)
    }

    @Test
    fun postureMathAndRelapseSnapshot_accuratelyClassifyUprightVsFlat() {
        // Lying completely flat on table (z = 9.81, x = 0, y = 0)
        val flatDeg = WakePostureMath.tiltFromHorizontalDegrees(0f, 0f, 9.81f)
        assertTrue("Flat tilt should be ~0 deg, got $flatDeg", flatDeg < 2.0)
        assertTrue(WakePostureMath.isLyingFlat(flatDeg))
        assertFalse(WakePostureMath.isUprightTilt(flatDeg))

        // Held upright at ~60 degrees
        val uprightDeg = WakePostureMath.tiltFromHorizontalDegrees(0f, 8.5f, 4.9f)
        assertTrue("Upright tilt should be ~60 deg, got $uprightDeg", uprightDeg in 55.0..65.0)
        assertTrue(WakePostureMath.isUprightTilt(uprightDeg))
        assertFalse(WakePostureMath.isLyingFlat(uprightDeg))

        // Relapse Guard snapshot: dark + flat + stationary + screen off => asleep
        val asleepSnapshot = RelapseSensorSnapshot(
            isInteractive = false,
            hasLightSensor = true,
            ambientLux = 2f,
            hasPostureSensor = true,
            tiltDegrees = 4f,
            motionDelta = 0.05f
        )
        assertFalse(asleepSnapshot.indicatesUserAwake)

        // Relapse Guard snapshot: user opened curtains / turned on room light (no phone scrolling!) => awake
        val litRoomSnapshot = asleepSnapshot.copy(ambientLux = 35f)
        assertTrue(litRoomSnapshot.indicatesUserAwake)
    }
}
