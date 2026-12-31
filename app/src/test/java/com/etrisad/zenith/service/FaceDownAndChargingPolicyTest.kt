package com.etrisad.zenith.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceDownAndChargingPolicyTest {

    @Test
    fun `bedtime activates during schedule when onlyWhenCharging is false`() {
        assertTrue(
            BedtimeChargingPolicy.shouldActivateBedtime(
                inScheduleWindow = true,
                onlyWhenCharging = false,
                isCharging = false
            )
        )
    }

    @Test
    fun `bedtime requires charging during schedule when onlyWhenCharging is true`() {
        assertFalse(
            BedtimeChargingPolicy.shouldActivateBedtime(
                inScheduleWindow = true,
                onlyWhenCharging = true,
                isCharging = false
            )
        )
        assertTrue(
            BedtimeChargingPolicy.shouldActivateBedtime(
                inScheduleWindow = true,
                onlyWhenCharging = true,
                isCharging = true
            )
        )
    }

    @Test
    fun `bedtime does not activate outside schedule even when charging`() {
        assertFalse(
            BedtimeChargingPolicy.shouldActivateBedtime(
                inScheduleWindow = false,
                onlyWhenCharging = true,
                isCharging = true
            )
        )
    }

    @Test
    fun `face down math detects face down vs face up and upright`() {
        assertTrue(FaceDownMath.isFaceDown(0f, 0f, -9.81f))
        assertTrue(FaceDownMath.isFaceDown(2.0f, 1.5f, -9.0f))
        assertFalse(FaceDownMath.isFaceDown(0f, 0f, 9.81f))
        assertFalse(FaceDownMath.isFaceDown(0f, 9.81f, 0f))
        assertFalse(FaceDownMath.isFaceDown(0f, 0f, 0f))
    }

    @Test
    fun `grace tracker waits when started face up then allows 5s grace when lifted`() {
        val tracker = FaceDownGraceTracker(graceMillis = 5_000L)
        tracker.reset(initiallyFaceDown = false)

        // Started face-up: paused immediately
        assertFalse(tracker.update(isFaceDown = false, nowMillis = 1_000L))
        assertFalse(tracker.isInGracePeriod(isFaceDown = false, nowMillis = 1_000L))

        // Placed face-down: counts immediately
        assertTrue(tracker.update(isFaceDown = true, nowMillis = 2_000L))

        // Lifted face-up: continues counting during 5s grace period
        assertTrue(tracker.update(isFaceDown = false, nowMillis = 3_000L))
        assertTrue(tracker.isInGracePeriod(isFaceDown = false, nowMillis = 3_000L))
        assertTrue(tracker.update(isFaceDown = false, nowMillis = 7_999L))

        // At 5_000ms after lift: pauses
        assertFalse(tracker.update(isFaceDown = false, nowMillis = 8_000L))
        assertFalse(tracker.isInGracePeriod(isFaceDown = false, nowMillis = 8_000L))

        // Placed face-down again: resumes immediately
        assertTrue(tracker.update(isFaceDown = true, nowMillis = 9_000L))
    }
}
