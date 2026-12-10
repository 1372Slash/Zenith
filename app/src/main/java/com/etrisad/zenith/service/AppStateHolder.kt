package com.etrisad.zenith.service

import android.content.Context
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow

object AppStateHolder {
    val foregroundApp = MutableStateFlow<String?>(null)
    val isScreenOn = MutableStateFlow(true)
    val isPowerSaveMode = MutableStateFlow(false)
    val isAccessibilityServiceRunning = MutableStateFlow(false)
    @Volatile
    var isAppVisible = false

    fun refreshInteractiveState(context: Context): Boolean {
        val interactive = try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isInteractive ?: isScreenOn.value
        } catch (_: Exception) {
            isScreenOn.value
        }
        isScreenOn.value = interactive
        return interactive
    }
}
