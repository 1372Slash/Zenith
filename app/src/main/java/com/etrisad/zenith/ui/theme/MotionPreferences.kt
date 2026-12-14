package com.etrisad.zenith.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

/**
 * Exposes whether the user has disabled system animations ("Remove animations" /
 * `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`) in Android Accessibility settings.
 *
 * When `false` (default), all UI animations run at full quality.
 */
val LocalReduceMotion = compositionLocalOf { false }

/**
 * User-configurable animation duration scale (`0.5f` = 2x faster, `1.0f` = default,
 * `2.0f` = 2x slower). Spring animations preserve their damping ratio and scale stiffness
 * inversely with the square of the duration scale (`k' = k / scale^2`), matching
 * damped harmonic oscillator settling time `T ∝ 1 / sqrt(k)`.
 */
val LocalAnimationDurationScale = compositionLocalOf { 1.0f }

object ZenithMotion {
    const val MIN_DURATION_SCALE = 0.5f
    const val MAX_DURATION_SCALE = 2.0f
    const val DEFAULT_DURATION_SCALE = 1.0f

    // Official Material Design 3 Expressive Motion.Spring tokens
    // https://m3.material.io/styles/motion/overview/how-it-works
    // Spatial springs (position, size, bounds, shape — expressive overshoot)
    const val FAST_SPATIAL_DAMPING = 0.6f
    const val FAST_SPATIAL_STIFFNESS = 800f

    const val DEFAULT_SPATIAL_DAMPING = 0.8f
    const val DEFAULT_SPATIAL_STIFFNESS = 380f

    const val SLOW_SPATIAL_DAMPING = 0.8f
    const val SLOW_SPATIAL_STIFFNESS = 200f

    // Effects springs (opacity, fade, color — critically damped, never bounce)
    const val EFFECTS_DAMPING = 1.0f
    const val FAST_EFFECTS_STIFFNESS = 3800f
    const val DEFAULT_EFFECTS_STIFFNESS = 1600f
    const val SLOW_EFFECTS_STIFFNESS = 800f

    fun clampScale(scale: Float): Float =
        scale.coerceIn(MIN_DURATION_SCALE, MAX_DURATION_SCALE)

    fun scaledStiffness(baseStiffness: Float, durationScale: Float): Float {
        val s = clampScale(durationScale)
        return (baseStiffness / (s * s)).coerceIn(25f, 15_200f)
    }

    fun <T> scaledSpring(
        dampingRatio: Float = DEFAULT_SPATIAL_DAMPING,
        baseStiffness: Float = DEFAULT_SPATIAL_STIFFNESS,
        durationScale: Float = DEFAULT_DURATION_SCALE,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = spring(
        dampingRatio = dampingRatio,
        stiffness = scaledStiffness(baseStiffness, durationScale),
        visibilityThreshold = visibilityThreshold
    )

    fun <T> fastSpatial(
        durationScale: Float = DEFAULT_DURATION_SCALE,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = scaledSpring(
        dampingRatio = FAST_SPATIAL_DAMPING,
        baseStiffness = FAST_SPATIAL_STIFFNESS,
        durationScale = durationScale,
        visibilityThreshold = visibilityThreshold
    )

    fun <T> defaultSpatial(
        durationScale: Float = DEFAULT_DURATION_SCALE,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = scaledSpring(
        dampingRatio = DEFAULT_SPATIAL_DAMPING,
        baseStiffness = DEFAULT_SPATIAL_STIFFNESS,
        durationScale = durationScale,
        visibilityThreshold = visibilityThreshold
    )

    fun <T> slowSpatial(
        durationScale: Float = DEFAULT_DURATION_SCALE,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = scaledSpring(
        dampingRatio = SLOW_SPATIAL_DAMPING,
        baseStiffness = SLOW_SPATIAL_STIFFNESS,
        durationScale = durationScale,
        visibilityThreshold = visibilityThreshold
    )

    fun <T> fastEffects(
        durationScale: Float = DEFAULT_DURATION_SCALE,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = scaledSpring(
        dampingRatio = EFFECTS_DAMPING,
        baseStiffness = FAST_EFFECTS_STIFFNESS,
        durationScale = durationScale,
        visibilityThreshold = visibilityThreshold
    )

    fun <T> defaultEffects(
        durationScale: Float = DEFAULT_DURATION_SCALE,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = scaledSpring(
        dampingRatio = EFFECTS_DAMPING,
        baseStiffness = DEFAULT_EFFECTS_STIFFNESS,
        durationScale = durationScale,
        visibilityThreshold = visibilityThreshold
    )

    fun <T> slowEffects(
        durationScale: Float = DEFAULT_DURATION_SCALE,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = scaledSpring(
        dampingRatio = EFFECTS_DAMPING,
        baseStiffness = SLOW_EFFECTS_STIFFNESS,
        durationScale = durationScale,
        visibilityThreshold = visibilityThreshold
    )

    fun scaledDurationMillis(baseMillis: Int, durationScale: Float): Int {
        val s = clampScale(durationScale)
        return (baseMillis * s).roundToInt().coerceAtLeast(16)
    }

    fun scaledDurationMillis(baseMillis: Long, durationScale: Float): Long {
        val s = clampScale(durationScale)
        return (baseMillis * s).toLong().coerceAtLeast(16L)
    }
}

fun isSystemReduceMotionEnabled(context: Context): Boolean {
    return try {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale == 0f
    } catch (_: Exception) {
        false
    }
}

@Composable
fun rememberSystemReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { isSystemReduceMotionEnabled(context) }
}
