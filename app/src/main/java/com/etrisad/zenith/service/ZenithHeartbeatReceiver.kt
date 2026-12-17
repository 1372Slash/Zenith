package com.etrisad.zenith.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class ZenithHeartbeatReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(context)) return

        val action = intent.action ?: return
        
        val validActions = buildSet {
            add("com.etrisad.zenith.action.HEARTBEAT")
            add("com.etrisad.zenith.action.REFRESH_SERVICES")
            add("com.etrisad.zenith.action.SCREEN_OFF_GOAL_CHECK")
            add(Intent.ACTION_BOOT_COMPLETED)
            add(Intent.ACTION_MY_PACKAGE_REPLACED)
            if (com.etrisad.zenith.BuildConfig.DEBUG) {
                add("com.etrisad.zenith.action.TEST_GOAL_CALLER")
                add("com.etrisad.zenith.action.TEST_GOAL_CALLER_FIRE")
            }
        }

        if (action in validActions) {
            val needsGate = action == Intent.ACTION_BOOT_COMPLETED ||
                Intent.ACTION_MY_PACKAGE_REPLACED == action ||
                action == "com.etrisad.zenith.action.HEARTBEAT"
            if (needsGate) {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val appContext = context.applicationContext
                        val prefsRepo = (appContext as? com.etrisad.zenith.ZenithApplication)?.userPreferencesRepository
                            ?: com.etrisad.zenith.data.preferences.UserPreferencesRepository(appContext)
                        val prefs = withTimeoutOrNull(3000) {
                            prefsRepo.userPreferencesFlow.first()
                        }
                        val needsService = prefs == null || prefs.alarmMasterEnabled ||
                            prefs.bedtimeEnabled || prefs.eyeCareEnabled ||
                            prefs.usageGlimpseEnabled || prefs.pomodoroEnabled ||
                            prefs.reelsShieldEnabled
                        if (needsService) startMonitorLocked(context, action)
                    } catch (e: Exception) {
                        try { startMonitorLocked(context, action) } catch (_: Exception) {}
                    } finally {
                        try { pending.finish() } catch (_: Exception) {}
                    }
                }
                return
            }
            try {
                startMonitorLocked(context, action)
            } catch (e: Exception) {
            }
        }
    }

    private fun startMonitorLocked(context: Context, action: String) {
        val mappedAction = when (action) {
            "com.etrisad.zenith.action.REFRESH_SERVICES" -> "com.etrisad.zenith.action.REFRESH_DATA"
            "com.etrisad.zenith.action.SCREEN_OFF_GOAL_CHECK" -> "com.etrisad.zenith.action.SCREEN_OFF_GOAL_CHECK"
            "com.etrisad.zenith.action.TEST_GOAL_CALLER" -> "com.etrisad.zenith.action.TEST_GOAL_CALLER"
            "com.etrisad.zenith.action.TEST_GOAL_CALLER_FIRE" -> "com.etrisad.zenith.action.TEST_GOAL_CALLER_FIRE"
            else -> "com.etrisad.zenith.action.HEARTBEAT"
        }
        AppUsageMonitorService.startMonitorService(context.applicationContext, mappedAction)
        if (ZenithService.isServiceRunning) {
            val accessIntent = Intent(context, ZenithService::class.java).apply {
                this.action = "com.etrisad.zenith.action.REFRESH_DATA"
            }
            try {
                context.startService(accessIntent)
            } catch (_: Exception) {}
        }
    }
}
