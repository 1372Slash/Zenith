package com.etrisad.zenith.data.model

import com.etrisad.zenith.ui.theme.ZenithMotion
import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmEnhancementsAndMotionTest {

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
