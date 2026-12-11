package com.etrisad.zenith.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Exposes whether the user has disabled system animations ("Remove animations" /
 * `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`) in Android Accessibility settings.
 *
 * When `false` (default), all UI animations run at full quality.
 */
val LocalReduceMotion = compositionLocalOf { false }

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
