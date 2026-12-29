package com.etrisad.zenith.receiver

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import com.etrisad.zenith.R
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.model.AlarmItem
import com.etrisad.zenith.service.AlarmOverlayActivity
import com.etrisad.zenith.util.AlarmChainHelper
import com.etrisad.zenith.util.AlarmSchedulePolicy
import com.etrisad.zenith.util.AlarmSchedulePolicy.AlarmRequestKind
import com.etrisad.zenith.util.AlarmSchedulePolicy.PendingSnoozeDecision
import com.etrisad.zenith.util.AlarmSchedulePolicy.PendingSnoozeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Calendar

class AlarmBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_FIRE_ALARM -> {
                val alarmTime = intent.getStringExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME) ?: "07:00"
                val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
                val wakeLock = acquireReceiverWakeLock(context)
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        handleFireAlarm(context, alarmTime, alarmId, intent)
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to validate fire alarm, failing open", e)
                        triggerAlarmNow(context, alarmTime, alarmId, intent)
                    } finally {
                        releaseWakeLock(wakeLock)
                        try { pending.finish() } catch (_: Exception) { }
                    }
                }
            }
            ACTION_SNOOZE_ALARM -> {
                val alarmTime = intent.getStringExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME) ?: "07:00"
                val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
                val wakeLock = acquireReceiverWakeLock(context)
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        handleSnoozeAlarm(context, alarmTime, alarmId, intent)
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to validate snooze alarm, failing open", e)
                        triggerSnoozedAlarmNow(context, alarmTime, alarmId, intent)
                    } finally {
                        releaseWakeLock(wakeLock)
                        try { pending.finish() } catch (_: Exception) { }
                    }
                }
            }
            ACTION_RE_TRIGGER -> {
                val alarmTime = intent.getStringExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME) ?: "07:00"
                val attempt = intent.getIntExtra(EXTRA_RETRIGGER_COUNT, 0)
                val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
                val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
                val wakeLock = acquireReceiverWakeLock(context)
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        if (isSnooze) {
                            handleSnoozeAlarm(context, alarmTime, alarmId, intent)
                        } else {
                            handleReTriggerAlarm(context, alarmTime, attempt, alarmId, intent)
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to validate re-trigger alarm (isSnooze=$isSnooze), failing open", e)
                        if (isSnooze) {
                            triggerSnoozedAlarmNow(context, alarmTime, alarmId, intent)
                        } else {
                            triggerReTriggerNow(context, alarmTime, attempt, alarmId, intent)
                        }
                    } finally {
                        releaseWakeLock(wakeLock)
                        try { pending.finish() } catch (_: Exception) { }
                    }
                }
            }
            ACTION_CHECK_USAGE -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        handleCheckUsage(context, intent)
                    } catch (_: Exception) {
                    } finally {
                        try { pending.finish() } catch (_: Exception) { }
                    }
                }
            }
            ACTION_PRE_WAKE_PRIMER -> {
                val alarmTime = intent.getStringExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME) ?: "07:00"
                val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        handlePreWakePrimer(context, alarmTime, alarmId)
                    } catch (_: Exception) {
                    } finally {
                        try { pending.finish() } catch (_: Exception) { }
                    }
                }
            }
            ACTION_RELAPSE_GUARD_CHECK -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        handleRelapseGuardCheck(context, intent)
                    } catch (_: Exception) {
                    } finally {
                        try { pending.finish() } catch (_: Exception) { }
                    }
                }
            }
            ACTION_RELAPSE_CONFIRM_AWAKE -> {
                val alarmTime = intent.getStringExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME) ?: "07:00"
                val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
                val isOnce = intent.getBooleanExtra(EXTRA_IS_ONCE, false)
                cancelRelapseGuard(context, alarmTime, alarmId)
                sendRelapseVerifiedNotification(context, alarmTime)
                if (isOnce) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try { disableAlarm(context, alarmTime, alarmId) } catch (_: Exception) { }
                        finally { try { pending.finish() } catch (_: Exception) { } }
                    }
                }
            }
            ACTION_RELAPSE_GUARD_TIMEOUT -> {
                val alarmTime = intent.getStringExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME) ?: "07:00"
                val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
                val wakeLock = acquireReceiverWakeLock(context)
                try {
                    cancelRelapseGuardNotification(context)
                    if (!AlarmOverlayActivity.isShowing) {
                        showAlarm(context, alarmTime, intent)
                    }
                } finally {
                    releaseWakeLock(wakeLock)
                }
            }
        }
    }

    private suspend fun handleFireAlarm(
        context: Context,
        alarmTime: String,
        alarmId: Long,
        intent: Intent
    ) {
        val app = context.applicationContext as ZenithApplication
        val repo = app.userPreferencesRepository
        val prefs = repo.userPreferencesFlow.first()
        val alarms = repo.parseAlarms(prefs.alarmsJson)
        val matched = AlarmChainHelper.findAlarm(alarms, alarmId, alarmTime)

        when (
            AlarmSchedulePolicy.evaluateFireAlarm(
                masterEnabled = prefs.alarmMasterEnabled,
                alarm = matched,
                intentAlarmTime = alarmTime,
                intentAlarmId = alarmId
            )
        ) {
            AlarmSchedulePolicy.FireDecision.FIRE -> {
                clearSnoozeState(context, alarmTime, alarmId)
                if (matched != null && matched.days.isNotEmpty()) {
                    val nextTrigger = AlarmSchedulePolicy.calculateNextRecurringTriggerAfterFire(matched)
                    if (nextTrigger != null) {
                        val primerMin = if (matched.neuroWakeConfig.enabled) matched.neuroWakeConfig.preWakePrimerMinutes else 0
                        scheduleAlarmAt(context, matched.timeString, matched.id, nextTrigger, primerMin)
                    }
                }
                triggerAlarmNow(context, alarmTime, alarmId, intent)
            }
            AlarmSchedulePolicy.FireDecision.SKIP_AND_CANCEL -> {
                cancelAlarm(context, alarmTime, alarmId)
            }
            AlarmSchedulePolicy.FireDecision.SKIP_OFF_DAY_AND_RESCHEDULE -> {
                cancelAlarm(context, alarmTime, alarmId)
                if (matched != null) {
                    val primerMin = if (matched.neuroWakeConfig.enabled) matched.neuroWakeConfig.preWakePrimerMinutes else 0
                    scheduleAlarm(
                        context,
                        matched.timeString,
                        matched.days,
                        matched.id,
                        matched.second,
                        primerMin
                    )
                }
            }
        }
    }

    private suspend fun handleSnoozeAlarm(
        context: Context,
        alarmTime: String,
        alarmId: Long,
        intent: Intent
    ) {
        val app = context.applicationContext as ZenithApplication
        val repo = app.userPreferencesRepository
        val prefs = repo.userPreferencesFlow.first()
        val alarms = repo.parseAlarms(prefs.alarmsJson)
        val matched = AlarmChainHelper.findAlarm(alarms, alarmId, alarmTime)

        when (
            AlarmSchedulePolicy.evaluateSnoozeFire(
                masterEnabled = prefs.alarmMasterEnabled,
                alarm = matched,
                intentAlarmTime = alarmTime,
                intentAlarmId = alarmId
            )
        ) {
            AlarmSchedulePolicy.FireDecision.FIRE -> {
                triggerSnoozedAlarmNow(context, alarmTime, alarmId, intent)
            }
            AlarmSchedulePolicy.FireDecision.SKIP_AND_CANCEL,
            AlarmSchedulePolicy.FireDecision.SKIP_OFF_DAY_AND_RESCHEDULE -> {
                clearSnoozeState(context, alarmTime, alarmId)
                cancelSnooze(context, alarmTime, alarmId, clearPersisted = true)
                cancelReTrigger(context, alarmTime, alarmId)
            }
        }
    }

    private suspend fun handleReTriggerAlarm(
        context: Context,
        alarmTime: String,
        attempt: Int,
        alarmId: Long,
        intent: Intent
    ) {
        val app = context.applicationContext as ZenithApplication
        val repo = app.userPreferencesRepository
        val prefs = repo.userPreferencesFlow.first()
        val alarms = repo.parseAlarms(prefs.alarmsJson)
        val matched = AlarmChainHelper.findAlarm(alarms, alarmId, alarmTime)

        when (
            AlarmSchedulePolicy.evaluateSnoozeFire(
                masterEnabled = prefs.alarmMasterEnabled,
                alarm = matched,
                intentAlarmTime = alarmTime,
                intentAlarmId = alarmId
            )
        ) {
            AlarmSchedulePolicy.FireDecision.FIRE -> {
                triggerReTriggerNow(context, alarmTime, attempt, alarmId, intent)
            }
            AlarmSchedulePolicy.FireDecision.SKIP_AND_CANCEL,
            AlarmSchedulePolicy.FireDecision.SKIP_OFF_DAY_AND_RESCHEDULE -> {
                cancelReTrigger(context, alarmTime, alarmId, includeSnooze = false)
            }
        }
    }

    private suspend fun handlePreWakePrimer(
        context: Context,
        alarmTime: String,
        alarmId: Long
    ) {
        val app = context.applicationContext as ZenithApplication
        val repo = app.userPreferencesRepository
        val prefs = repo.userPreferencesFlow.first()
        val alarms = repo.parseAlarms(prefs.alarmsJson)
        val matched = AlarmChainHelper.findAlarm(alarms, alarmId, alarmTime)

        when (
            AlarmSchedulePolicy.evaluatePreWakePrimer(
                masterEnabled = prefs.alarmMasterEnabled,
                alarm = matched,
                intentAlarmTime = alarmTime,
                intentAlarmId = alarmId
            )
        ) {
            AlarmSchedulePolicy.FireDecision.FIRE -> {
                if (!AlarmOverlayActivity.isShowing) {
                    try {
                        com.etrisad.zenith.service.AlarmPlaybackService.startPreWakePrimer(context, alarmTime, alarmId)
                    } catch (_: Exception) { }
                }
            }
            AlarmSchedulePolicy.FireDecision.SKIP_AND_CANCEL -> {
                cancelPreWakePrimer(context, alarmTime, alarmId)
            }
            AlarmSchedulePolicy.FireDecision.SKIP_OFF_DAY_AND_RESCHEDULE -> {
                cancelPreWakePrimer(context, alarmTime, alarmId)
                if (matched != null) {
                    val primerMin = if (matched.neuroWakeConfig.enabled) matched.neuroWakeConfig.preWakePrimerMinutes else 0
                    scheduleAlarm(
                        context,
                        matched.timeString,
                        matched.days,
                        matched.id,
                        matched.second,
                        primerMin
                    )
                }
            }
        }
    }

    private fun triggerAlarmNow(
        context: Context,
        alarmTime: String,
        alarmId: Long,
        intent: Intent
    ) {
        cancelSmartWakeReminder(context)
        cancelAutoRepeatComplete(context)
        cancelMissedAlarmNotification(context)
        recordAlarmFire(context, alarmTime, alarmId)
        scheduleReTrigger(context, alarmTime, 0, alarmId, 0)
        showAlarm(context, alarmTime, intent)
    }

    private fun triggerSnoozedAlarmNow(
        context: Context,
        alarmTime: String,
        alarmId: Long,
        intent: Intent
    ) {
        val intentSnoozeCount = intent.getIntExtra(AlarmOverlayActivity.EXTRA_SNOOZE_COUNT, 0)
        val resolvedSnoozeCount = maxOf(intentSnoozeCount, activeSnoozeCount(context, alarmTime, alarmId), 1)
        clearPendingSnoozeOnly(context, alarmTime, alarmId)
        saveActiveSnoozeCount(context, alarmTime, alarmId, resolvedSnoozeCount)
        cancelSmartWakeReminder(context)
        cancelAutoRepeatComplete(context)
        cancelMissedAlarmNotification(context)
        recordAlarmFire(context, alarmTime, alarmId)
        scheduleReTrigger(context, alarmTime, 0, alarmId, resolvedSnoozeCount)
        val showIntent = Intent(intent).apply {
            putExtra(AlarmOverlayActivity.EXTRA_SNOOZE_COUNT, resolvedSnoozeCount)
            putExtra(EXTRA_IS_RETRIGGER, false)
        }
        showAlarm(context, alarmTime, showIntent)
    }

    private fun triggerReTriggerNow(
        context: Context,
        alarmTime: String,
        attempt: Int,
        alarmId: Long,
        intent: Intent
    ) {
        val intentSnoozeCount = intent.getIntExtra(AlarmOverlayActivity.EXTRA_SNOOZE_COUNT, 0)
        val resolvedSnoozeCount = maxOf(intentSnoozeCount, activeSnoozeCount(context, alarmTime, alarmId))
        cancelSmartWakeReminder(context)
        cancelAutoRepeatComplete(context)
        cancelMissedAlarmNotification(context)
        recordAlarmFire(context, alarmTime, alarmId)
        scheduleReTrigger(context, alarmTime, attempt, alarmId, resolvedSnoozeCount)
        val showIntent = Intent(intent).apply {
            if (resolvedSnoozeCount > 0) {
                putExtra(AlarmOverlayActivity.EXTRA_SNOOZE_COUNT, resolvedSnoozeCount)
            }
            putExtra(EXTRA_IS_RETRIGGER, true)
        }
        showAlarm(context, alarmTime, showIntent)
    }

    private suspend fun handleRelapseGuardCheck(context: Context, intent: Intent) {
        val alarmTime = intent.getStringExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME) ?: "07:00"
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
        val isOnce = intent.getBooleanExtra(EXTRA_IS_ONCE, false)
        if (AlarmOverlayActivity.isShowing) return

        val snapshot = com.etrisad.zenith.service.neuro.WakeSensorMonitor.captureRelapseSnapshot(context)
        if (snapshot.indicatesUserAwake) {
            cancelRelapseGuard(context, alarmTime, alarmId)
            sendRelapseVerifiedNotification(context, alarmTime)
            if (isOnce) disableAlarm(context, alarmTime, alarmId)
        } else {
            showRelapsePingNotification(context, alarmTime, alarmId, isOnce)
            scheduleRelapseGuardTimeout(context, alarmTime, alarmId, isOnce)
        }
    }

    private fun showRelapsePingNotification(context: Context, alarmTime: String, alarmId: Long, isOnce: Boolean) {
        try {
            ensureFiringChannel(context)
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val confirmIntent = Intent(context, AlarmBroadcastReceiver::class.java).apply {
                action = ACTION_RELAPSE_CONFIRM_AWAKE
                putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
                putExtra(EXTRA_IS_ONCE, isOnce)
                if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            }
            val confirmPi = PendingIntent.getBroadcast(
                context,
                notificationRequestCode(alarmTime, alarmId, 31),
                confirmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(context, CHANNEL_ID_FIRING)
                .setContentTitle("Sentinel Relapse Guard")
                .setContentText("Dark room & flat phone detected. Tap to confirm you're awake (45s).")
                .setSmallIcon(R.drawable.ic_alarm_smart_wake)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(confirmPi)
                .addAction(R.drawable.ic_alarm_off, "I'm Awake!", confirmPi)
                .setAutoCancel(true)
                .setOngoing(true)
            manager.notify(NOTIFICATION_ID_RELAPSE_GUARD, builder.build())
        } catch (_: Exception) { }
    }

    private fun sendRelapseVerifiedNotification(context: Context, alarmTime: String) {
        try {
            cancelRelapseGuardNotification(context)
            ensureInfoChannel(context)
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val builder = NotificationCompat.Builder(context, CHANNEL_ID_INFO)
                .setContentTitle("Morning Wake Verified")
                .setContentText("Sentinel confirmed you stayed awake after $alarmTime.")
                .setSmallIcon(R.drawable.ic_alarm_smart_wake)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setSilent(true)
                .setAutoCancel(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setTimeoutAfter(90_000L)
            }
            manager.notify(NOTIFICATION_ID_COMPLETE, builder.build())
        } catch (_: Exception) { }
    }

    private suspend fun handleCheckUsage(context: Context, intent: Intent) {
        val alarmTime = intent.getStringExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME) ?: "07:00"
        val isOnce = intent.getBooleanExtra(EXTRA_IS_ONCE, false)
        val attempt = intent.getIntExtra(EXTRA_RETRIGGER_COUNT, 0)
        val waitCount = intent.getIntExtra(EXTRA_WAIT_COUNT, 0)
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
        val dismissAt = intent.getLongExtra(EXTRA_DISMISS_AT, 0L)
        val checkKey = AlarmChainHelper.alarmKey(alarmId, alarmTime)
        when (
            AlarmChainHelper.decideUsageCheck(
                AlarmOverlayActivity.isShowing,
                AlarmOverlayActivity.showingAlarmKey,
                checkKey
            ) {
                isUserAwake(context, dismissAt)
            }
        ) {
            AlarmChainHelper.UsageCheckOutcome.KEEP_WAITING_SAME_ALARM -> {
                if (waitCount < MAX_KEEP_WAITING_CHECKS) {
                    scheduleUsageCheck(context, alarmTime, isOnce, attempt, alarmId, dismissAt, waitCount + 1)
                }
                return
            }
            AlarmChainHelper.UsageCheckOutcome.RE_TRIGGER -> {
                scheduleReTrigger(
                    context,
                    alarmTime,
                    attempt,
                    alarmId,
                    activeSnoozeCount(context, alarmTime, alarmId)
                )
            }
            AlarmChainHelper.UsageCheckOutcome.COMPLETE -> {
                cancelSmartWakeReminder(context)
                sendAutoRepeatCompleteNotification(context, alarmTime, alarmId)
                if (isOnce) disableAlarm(context, alarmTime, alarmId)
            }
        }
    }

    private fun showAlarm(context: Context, alarmTime: String, intent: Intent) {
        val snoozeCount = intent.getIntExtra(AlarmOverlayActivity.EXTRA_SNOOZE_COUNT, 0).coerceAtLeast(0)
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
        val isRetrigger = intent.getBooleanExtra(EXTRA_IS_RETRIGGER, false)

        val activityIntent = Intent(context, AlarmOverlayActivity::class.java).apply {
            putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
            if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            if (snoozeCount > 0) {
                putExtra(AlarmOverlayActivity.EXTRA_SNOOZE_COUNT, snoozeCount)
            }
            if (isRetrigger) {
                putExtra(EXTRA_IS_RETRIGGER, true)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        try {
            com.etrisad.zenith.service.AlarmPlaybackService.start(context, alarmTime, alarmId, snoozeCount)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start AlarmPlaybackService for alarmId=$alarmId", e)
        }
        try {
            context.startActivity(activityIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Direct startActivity failed for alarmId=$alarmId; relying on full-screen notification", e)
        }
        fireAlarmNotification(context, alarmTime, snoozeCount, activityIntent, alarmId)
    }

    private fun fireAlarmNotification(context: Context, alarmTime: String, snoozeCount: Int, activityIntent: Intent, alarmId: Long = 0L) {
        try {
            val channelId = CHANNEL_ID_FIRING
            val manager = context.getSystemService(NotificationManager::class.java)
            ensureFiringChannel(context)
            if (Build.VERSION.SDK_INT >= 34) {
                try {
                    if (manager != null && !manager.canUseFullScreenIntent()) {
                    }
                } catch (_: Exception) { }
            }
            val contentRequestCode = notificationRequestCode(alarmTime, alarmId, 11)
            val pendingIntent = PendingIntent.getActivity(
                context, contentRequestCode, activityIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(context, channelId)
                .setContentTitle(if (snoozeCount > 0) "Snoozed Alarm" else "Alarm")
                .setContentText("It's $alarmTime!")
                .setSmallIcon(R.drawable.ic_flag)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setFullScreenIntent(pendingIntent, true)
                .setContentIntent(pendingIntent)
                .setAutoCancel(false)
                .setOngoing(true)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                builder.setTimeoutAfter(AlarmOverlayActivity.ALARM_AUTO_DISMISS_MS)
            }

            manager.notify(NOTIFICATION_ID_FIRING, builder.build())
        } catch (e: Exception) {
        }
    }

    private suspend fun sendAutoRepeatCompleteNotification(context: Context, alarmTime: String, alarmId: Long = 0L) {
        try {
            val alarmName = try {
                val app = context.applicationContext as ZenithApplication
                AlarmChainHelper.findAlarm(
                    app.userPreferencesRepository.getAlarmsSnapshot(), alarmId, alarmTime
                )?.name
            } catch (_: Exception) { null }
            val display = alarmName?.let { "$it at $alarmTime" } ?: alarmTime
            ensureInfoChannel(context)
            val manager = context.getSystemService(NotificationManager::class.java)
            val builder = NotificationCompat.Builder(context, CHANNEL_ID_INFO)
                .setContentTitle("Alarm auto-repeat stopped")
                .setContentText("$display will not fire again today.")
                .setSmallIcon(R.drawable.ic_alarm_off)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setOngoing(false)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                builder.setTimeoutAfter(120_000L)
            }
            manager.notify(NOTIFICATION_ID_COMPLETE, builder.build())
        } catch (_: Exception) { }
    }
    internal fun hasRecentUsage(context: Context, dismissAtMs: Long): Boolean {
        return isUserAwake(context, dismissAtMs)
    }

    internal fun isUserAwake(context: Context, dismissAtMs: Long): Boolean {
        try {
            if (!hasUsageStatsPermission(context)) {
                return true
            }
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            if (!powerManager.isInteractive) {
                return false
            }
            val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
            if (keyguardManager.isKeyguardLocked) {
                return false
            }
            return hasGenuineInteraction(context, dismissAtMs)
        } catch (e: SecurityException) {
            return true
        } catch (e: Exception) {
            return true
        }
    }

    internal fun hasGenuineInteraction(context: Context, dismissAtMs: Long): Boolean {
        try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val since = if (dismissAtMs > 0L) dismissAtMs.coerceAtMost(now) else now - 60_000L
            val windowStart = since + USAGE_GRACE_MS
            if (windowStart >= now) return false
            val events = usm.queryEvents(since, now)
            val ownPackage = context.packageName
            val launcherPackage = try {
                val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                context.packageManager.resolveActivity(homeIntent, 0)?.activityInfo?.packageName
            } catch (_: Exception) { null }
            val ttsEnginePackage = try {
                val ttsIntent = Intent(android.speech.tts.TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
                context.packageManager.resolveActivity(ttsIntent, 0)?.activityInfo?.packageName
            } catch (_: Exception) { null }
            val ignored = setOfNotNull(ownPackage, "com.android.systemui", "android", ttsEnginePackage)

            val activeStart = mutableMapOf<String, Long>()
            val entersAfterGrace = mutableMapOf<String, Int>()
            val foregroundInWindow = mutableMapOf<String, Long>()
            while (events.hasNextEvent()) {
                val event = UsageEvents.Event()
                events.getNextEvent(event)
                if (ignored.contains(event.packageName)) continue
                when (event.eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND,
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (!activeStart.containsKey(event.packageName)) {
                            activeStart[event.packageName] = event.timeStamp
                        }
                        if (event.timeStamp >= windowStart) {
                            entersAfterGrace[event.packageName] =
                                (entersAfterGrace[event.packageName] ?: 0) + 1
                        }
                    }
                    UsageEvents.Event.MOVE_TO_BACKGROUND,
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        val start = activeStart.remove(event.packageName) ?: continue
                        val overlapStart = maxOf(start, windowStart)
                        val dur = (event.timeStamp - overlapStart).coerceAtLeast(0L)
                        if (dur > 0L) {
                            foregroundInWindow[event.packageName] =
                                (foregroundInWindow[event.packageName] ?: 0L) + dur
                        }
                    }
                }
            }
            for ((pkg, start) in activeStart) {
                val overlapStart = maxOf(start, windowStart)
                val dur = (now - overlapStart).coerceAtLeast(0L)
                if (dur > 0L) {
                    foregroundInWindow[pkg] = (foregroundInWindow[pkg] ?: 0L) + dur
                }
            }
            for ((pkg, enters) in entersAfterGrace) {
                if (enters >= 1 && pkg != launcherPackage) {
                    return true
                }
            }
            for ((pkg, total) in foregroundInWindow) {
                if (pkg != launcherPackage && total >= MIN_SUSTAINED_FOREGROUND_MS) {
                    return true
                }
            }
            val launcherEnters = launcherPackage?.let { entersAfterGrace[it] ?: 0 } ?: 0
            if (launcherEnters >= 2) {
                return true
            }
            return false
        } catch (e: Exception) {
            return true
        }
    }

    private fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), context.packageName
                )
            }
            mode == android.app.AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            true
        }
    }

    companion object {
        private const val TAG = "AlarmBroadcastReceiver"
        const val ACTION_FIRE_ALARM = "com.etrisad.zenith.action.FIRE_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.etrisad.zenith.action.SNOOZE_ALARM"
        const val ACTION_CHECK_USAGE = "com.etrisad.zenith.action.CHECK_USAGE"
        const val ACTION_RE_TRIGGER = "com.etrisad.zenith.action.RE_TRIGGER_ALARM"
        const val ACTION_PRE_WAKE_PRIMER = "com.etrisad.zenith.action.PRE_WAKE_PRIMER"
        const val ACTION_RELAPSE_GUARD_CHECK = "com.etrisad.zenith.action.RELAPSE_GUARD_CHECK"
        const val ACTION_RELAPSE_CONFIRM_AWAKE = "com.etrisad.zenith.action.RELAPSE_CONFIRM_AWAKE"
        const val ACTION_RELAPSE_GUARD_TIMEOUT = "com.etrisad.zenith.action.RELAPSE_GUARD_TIMEOUT"
        const val EXTRA_IS_ONCE = "extra_is_once"
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_DISMISS_AT = "extra_dismiss_at"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
        const val EXTRA_IS_RETRIGGER = "extra_is_retrigger"
        const val NOTIFICATION_ID_FIRING = 2001
        const val NOTIFICATION_ID_COMPLETE = 2002
        const val NOTIFICATION_ID_MISSED = 2003
        const val NOTIFICATION_ID_SMART_WAKE_REMINDER = 2004
        const val NOTIFICATION_ID_TEST_GOAL = 2005
        const val NOTIFICATION_ID_RELAPSE_GUARD = 2006
        const val CHANNEL_ID_FIRING = "zenith_alarm_channel"
        const val CHANNEL_ID_INFO = "zenith_alarm_info_channel"
        internal const val USAGE_GRACE_MS = 5_000L
        internal const val MIN_SUSTAINED_FOREGROUND_MS = 20_000L
        private const val STATE_PREFS = "zenith_alarm_smart_state"
        private const val KEY_LAST_DISMISS_AT = "last_dismiss_at"
        private const val PENDING_SNOOZE_TRIGGER_PREFIX = "pending_snooze_trigger_"
        private const val PENDING_SNOOZE_COUNT_PREFIX = "pending_snooze_count_"
        private const val PENDING_SNOOZE_TIME_PREFIX = "pending_snooze_time_"
        private const val PENDING_SNOOZE_ID_PREFIX = "pending_snooze_id_"
        private const val ACTIVE_SNOOZE_COUNT_PREFIX = "active_snooze_count_"

        private const val REQUEST_CODE_ALARM_BASE = 1000
        private const val REQUEST_CODE_CHECK_BASE = 5000
        private const val REQUEST_CODE_RE_TRIGGER_BASE = 8000
        private const val REQUEST_CODE_SNOOZE_BASE = 3000
        private const val REQUEST_CODE_PRIMER_BASE = 11000
        private const val REQUEST_CODE_RELAPSE_BASE = 14000
        private const val REQUEST_CODE_RELAPSE_TIMEOUT_BASE = 17000
        private const val REQUEST_CODE_ALARM_CLOCK_SHOW = 19999

        private fun acquireReceiverWakeLock(context: Context): PowerManager.WakeLock? {
            return try {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zenith:alarm_receiver")?.apply {
                    setReferenceCounted(false)
                    acquire(15_000L)
                }
            } catch (_: Exception) {
                null
            }
        }

        private fun releaseWakeLock(wakeLock: PowerManager.WakeLock?) {
            try {
                if (wakeLock?.isHeld == true) wakeLock.release()
            } catch (_: Exception) { }
        }
        private fun requestCodeFor(base: Int, alarmTime: String): Int {
            val parts = alarmTime.split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull() ?: 0
            val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
            return base + hour * 100 + minute
        }
        private fun parseHourMinute(alarmTime: String): Pair<Int, Int>? {
            val parts = alarmTime.split(":")
            if (parts.size != 2) return null
            val hour = parts[0].toIntOrNull() ?: return null
            val minute = parts[1].toIntOrNull() ?: return null
            if (hour !in 0..23 || minute !in 0..59) return null
            return hour to minute
        }

        private fun requestCodeForId(base: Int, alarmTime: String, alarmId: Long): Int {
            val parts = alarmTime.split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull() ?: 0
            val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val idPart = ((alarmId % 100000L + 100000L) % 100000L).toInt() * 3000
            return base + idPart + hour * 100 + minute
        }

        private fun notificationRequestCode(alarmTime: String, alarmId: Long, salt: Int): Int {
            val base = (alarmTime.hashCode() and 0x7fffffff) % 10000
            val idPart = (((alarmId % 1000L + 1000L) % 1000L).toInt() * 100) % 100000
            return 20000 + salt * 100000 + base + idPart
        }
        private fun cancelPendingIfExists(context: Context, requestCode: Int, action: String) {
            val intent = Intent(context, AlarmBroadcastReceiver::class.java).apply {
                this.action = action
            }
            val pi = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: return
            try {
                (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi)
            } catch (_: Exception) { }
            try { pi.cancel() } catch (_: Exception) { }
        }

        fun hasExactAlarmPermission(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                return am.canScheduleExactAlarms()
            }
            return true
        }

        fun promptExactAlarmPermission(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasExactAlarmPermission(context)) {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = android.net.Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (e: Exception) {
                }
            }
        }

        fun requestBatteryOptimizationExemption(context: Context) {
            try {
                val pm = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = android.net.Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            } catch (e: Exception) {
            }
        }

        fun scheduleAlarm(
            context: Context,
            alarmTime: String,
            days: Set<Int> = emptySet(),
            alarmId: Long = 0L,
            second: Int = 0,
            preWakePrimerMinutes: Int = 0
        ) {
            if (parseHourMinute(alarmTime) == null) return
            val triggerAtMillis = calculateTriggerMillis(alarmTime, days, second) ?: return
            scheduleAlarmAt(context, alarmTime, alarmId, triggerAtMillis, preWakePrimerMinutes)
        }

        fun scheduleNextRecurringAlarm(context: Context, alarm: AlarmItem) {
            val nextTrigger = AlarmSchedulePolicy.calculateNextRecurringTriggerAfterFire(alarm) ?: return
            val primerMin = if (alarm.neuroWakeConfig.enabled) alarm.neuroWakeConfig.preWakePrimerMinutes else 0
            scheduleAlarmAt(context, alarm.timeString, alarm.id, nextTrigger, primerMin)
        }

        private fun scheduleAlarmAt(
            context: Context,
            alarmTime: String,
            alarmId: Long,
            triggerAtMillis: Long,
            preWakePrimerMinutes: Int = 0
        ) {
            val parsed = parseHourMinute(alarmTime) ?: return
            val (hour, minute) = parsed
            cancelPendingIfExists(context, REQUEST_CODE_ALARM_BASE + hour * 100 + minute, ACTION_FIRE_ALARM)
            if (alarmId > 0L) {
                cancelPendingIfExists(
                    context,
                    requestCodeForId(REQUEST_CODE_ALARM_BASE, alarmTime, alarmId),
                    ACTION_FIRE_ALARM
                )
            }

            val requestCode = AlarmSchedulePolicy.requestCode(AlarmRequestKind.FIRE, alarmTime, alarmId)
            val intent = Intent(context, AlarmBroadcastReceiver::class.java).apply {
                action = ACTION_FIRE_ALARM
                putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
                if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            recordScheduledTrigger(context, alarmTime, alarmId, triggerAtMillis)
            setAlarmClockAlarm(context, triggerAtMillis, pendingIntent)

            if (preWakePrimerMinutes > 0) {
                schedulePreWakePrimer(context, alarmTime, alarmId, triggerAtMillis, preWakePrimerMinutes)
            } else {
                cancelPreWakePrimer(context, alarmTime, alarmId)
            }
        }

        fun schedulePreWakePrimer(
            context: Context,
            alarmTime: String,
            alarmId: Long,
            mainAlarmTriggerMillis: Long,
            primerMinutes: Int
        ) {
            val safeMin = primerMinutes.coerceIn(1, 15)
            val primerTriggerAt = mainAlarmTriggerMillis - safeMin * 60_000L
            if (primerTriggerAt <= System.currentTimeMillis() + 30_000L) return

            cancelPreWakePrimer(context, alarmTime, alarmId)
            val reqCode = AlarmSchedulePolicy.requestCode(AlarmRequestKind.PRE_WAKE_PRIMER, alarmTime, alarmId)
            val intent = Intent(context, AlarmBroadcastReceiver::class.java).apply {
                action = ACTION_PRE_WAKE_PRIMER
                putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
                if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            }
            val pi = PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setExactAlarm(context, primerTriggerAt, pi)
        }

        fun cancelPreWakePrimer(context: Context, alarmTime: String, alarmId: Long = 0L) {
            cancelPendingIfExists(
                context,
                AlarmSchedulePolicy.requestCode(AlarmRequestKind.PRE_WAKE_PRIMER, alarmTime, 0L),
                ACTION_PRE_WAKE_PRIMER
            )
            cancelPendingIfExists(context, requestCodeFor(REQUEST_CODE_PRIMER_BASE, alarmTime), ACTION_PRE_WAKE_PRIMER)
            if (alarmId > 0L) {
                cancelPendingIfExists(
                    context,
                    AlarmSchedulePolicy.requestCode(AlarmRequestKind.PRE_WAKE_PRIMER, alarmTime, alarmId),
                    ACTION_PRE_WAKE_PRIMER
                )
                cancelPendingIfExists(
                    context,
                    requestCodeForId(REQUEST_CODE_PRIMER_BASE, alarmTime, alarmId),
                    ACTION_PRE_WAKE_PRIMER
                )
            }
        }

        fun scheduleRelapseGuardCheck(
            context: Context,
            alarmTime: String,
            isOnce: Boolean = false,
            alarmId: Long = 0L,
            delayMinutes: Int = 8
        ) {
            cancelRelapseGuard(context, alarmTime, alarmId)
            val reqCode = AlarmSchedulePolicy.requestCode(AlarmRequestKind.RELAPSE_CHECK, alarmTime, alarmId)
            val intent = Intent(context, AlarmBroadcastReceiver::class.java).apply {
                action = ACTION_RELAPSE_GUARD_CHECK
                putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
                putExtra(EXTRA_IS_ONCE, isOnce)
                if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            }
            val pi = PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = System.currentTimeMillis() + delayMinutes.coerceIn(1, 20) * 60_000L
            setExactAlarm(context, triggerAt, pi)
        }

        private fun scheduleRelapseGuardTimeout(
            context: Context,
            alarmTime: String,
            alarmId: Long,
            isOnce: Boolean
        ) {
            val reqCode = AlarmSchedulePolicy.requestCode(AlarmRequestKind.RELAPSE_TIMEOUT, alarmTime, alarmId)
            val intent = Intent(context, AlarmBroadcastReceiver::class.java).apply {
                action = ACTION_RELAPSE_GUARD_TIMEOUT
                putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
                putExtra(EXTRA_IS_ONCE, isOnce)
                if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            }
            val pi = PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setExactAlarm(context, System.currentTimeMillis() + 45_000L, pi)
        }

        fun cancelRelapseGuard(context: Context, alarmTime: String, alarmId: Long = 0L) {
            cancelRelapseGuardNotification(context)
            cancelPendingIfExists(
                context,
                AlarmSchedulePolicy.requestCode(AlarmRequestKind.RELAPSE_CHECK, alarmTime, 0L),
                ACTION_RELAPSE_GUARD_CHECK
            )
            cancelPendingIfExists(
                context,
                AlarmSchedulePolicy.requestCode(AlarmRequestKind.RELAPSE_TIMEOUT, alarmTime, 0L),
                ACTION_RELAPSE_GUARD_TIMEOUT
            )
            cancelPendingIfExists(
                context, requestCodeFor(REQUEST_CODE_RELAPSE_BASE, alarmTime), ACTION_RELAPSE_GUARD_CHECK
            )
            cancelPendingIfExists(
                context, requestCodeFor(REQUEST_CODE_RELAPSE_TIMEOUT_BASE, alarmTime), ACTION_RELAPSE_GUARD_TIMEOUT
            )
            if (alarmId > 0L) {
                cancelPendingIfExists(
                    context,
                    AlarmSchedulePolicy.requestCode(AlarmRequestKind.RELAPSE_CHECK, alarmTime, alarmId),
                    ACTION_RELAPSE_GUARD_CHECK
                )
                cancelPendingIfExists(
                    context,
                    AlarmSchedulePolicy.requestCode(AlarmRequestKind.RELAPSE_TIMEOUT, alarmTime, alarmId),
                    ACTION_RELAPSE_GUARD_TIMEOUT
                )
                cancelPendingIfExists(
                    context, requestCodeForId(REQUEST_CODE_RELAPSE_BASE, alarmTime, alarmId), ACTION_RELAPSE_GUARD_CHECK
                )
                cancelPendingIfExists(
                    context,
                    requestCodeForId(REQUEST_CODE_RELAPSE_TIMEOUT_BASE, alarmTime, alarmId),
                    ACTION_RELAPSE_GUARD_TIMEOUT
                )
            }
        }

        fun cancelRelapseGuardNotification(context: Context) {
            try {
                (context.getSystemService(NotificationManager::class.java))?.cancel(NOTIFICATION_ID_RELAPSE_GUARD)
            } catch (_: Exception) { }
        }

        fun cancelAlarm(context: Context) {
            cancelAlarm(context, null)
        }

        fun cancelAlarm(context: Context, alarmTime: String?, alarmId: Long = 0L) {
            if (alarmTime != null) {
                val parsed = parseHourMinute(alarmTime)
                if (parsed != null) {
                    val (hour, minute) = parsed
                    cancelPendingIfExists(
                        context, REQUEST_CODE_ALARM_BASE + hour * 100 + minute, ACTION_FIRE_ALARM
                    )
                    cancelPendingIfExists(
                        context,
                        AlarmSchedulePolicy.requestCode(AlarmRequestKind.FIRE, alarmTime, 0L),
                        ACTION_FIRE_ALARM
                    )
                }
                if (alarmId > 0L) {
                    cancelPendingIfExists(
                        context,
                        AlarmSchedulePolicy.requestCode(AlarmRequestKind.FIRE, alarmTime, alarmId),
                        ACTION_FIRE_ALARM
                    )
                    cancelPendingIfExists(
                        context, requestCodeForId(REQUEST_CODE_ALARM_BASE, alarmTime, alarmId), ACTION_FIRE_ALARM
                    )
                    try {
                        val parts = alarmTime.split(":")
                        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
                        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                        val legacyIdCode = REQUEST_CODE_ALARM_BASE + h * 100 + m +
                            ((alarmId % 200000L) * 2400L).toInt()
                        cancelPendingIfExists(context, legacyIdCode, ACTION_FIRE_ALARM)
                    } catch (_: Exception) { }
                }
                cancelReTrigger(context, alarmTime, alarmId)
                clearSnoozeState(context, alarmTime, alarmId)
                cancelUsageCheck(context, alarmTime, alarmId)
                cancelPreWakePrimer(context, alarmTime, alarmId)
                cancelRelapseGuard(context, alarmTime, alarmId)
                clearScheduledTrigger(context, alarmTime, alarmId)
                cancelSmartWakeReminder(context)
                cancelFiringNotification(context)
            } else {
                cancelAllPersistedSnoozes(context)
                for (h in 0..23) {
                    for (m in 0..59) {
                        val timeStr = String.format(java.util.Locale.US, "%02d:%02d", h, m)
                        cancelPendingIfExists(
                            context, REQUEST_CODE_ALARM_BASE + h * 100 + m, ACTION_FIRE_ALARM
                        )
                        cancelPendingIfExists(
                            context,
                            AlarmSchedulePolicy.requestCode(AlarmRequestKind.FIRE, timeStr, 0L),
                            ACTION_FIRE_ALARM
                        )
                        cancelPendingIfExists(
                            context,
                            AlarmSchedulePolicy.requestCode(AlarmRequestKind.SNOOZE, timeStr, 0L),
                            ACTION_SNOOZE_ALARM
                        )
                        cancelPendingIfExists(
                            context, REQUEST_CODE_RE_TRIGGER_BASE + h * 100 + m, ACTION_RE_TRIGGER
                        )
                        cancelPendingIfExists(
                            context,
                            AlarmSchedulePolicy.requestCode(AlarmRequestKind.RE_TRIGGER, timeStr, 0L),
                            ACTION_RE_TRIGGER
                        )
                        cancelPendingIfExists(
                            context, REQUEST_CODE_CHECK_BASE + h * 100 + m, ACTION_CHECK_USAGE
                        )
                        cancelPendingIfExists(
                            context,
                            AlarmSchedulePolicy.requestCode(AlarmRequestKind.USAGE_CHECK, timeStr, 0L),
                            ACTION_CHECK_USAGE
                        )
                    }
                }
                cancelAllAlarmNotifications(context)
            }
        }

        @JvmOverloads
        fun scheduleUsageCheck(
            context: Context,
            alarmTime: String,
            isOnce: Boolean = false,
            retriggerAttempt: Int = 0,
            alarmId: Long = 0L,
            dismissAtMs: Long = System.currentTimeMillis(),
            waitCount: Int = 0
        ) {
            val intent = Intent(context, AlarmBroadcastReceiver::class.java).apply {
                action = ACTION_CHECK_USAGE
                putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
                putExtra(EXTRA_IS_ONCE, isOnce)
                putExtra(EXTRA_RETRIGGER_COUNT, retriggerAttempt)
                putExtra(EXTRA_DISMISS_AT, dismissAtMs)
                putExtra(EXTRA_WAIT_COUNT, waitCount)
                if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            }
            cancelUsageCheck(context, alarmTime, alarmId)
            val requestCode = AlarmSchedulePolicy.requestCode(AlarmRequestKind.USAGE_CHECK, alarmTime, alarmId)
            val pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val triggerAtMillis = System.currentTimeMillis() + 60_000L
            setExactAlarm(context, triggerAtMillis, pendingIntent)
        }

        @JvmOverloads
        fun scheduleSnoozeAlarm(
            context: Context,
            alarmTime: String,
            snoozeDurationMinutes: Int,
            snoozeCount: Int,
            alarmId: Long = 0L
        ) {
            val safeDuration = snoozeDurationMinutes.coerceAtLeast(1)
            val safeSnoozeCount = snoozeCount.coerceAtLeast(1)
            val triggerAtMillis = System.currentTimeMillis() + (safeDuration * 60_000L)
            armSnoozeAlarmAt(context, alarmTime, alarmId, safeSnoozeCount, triggerAtMillis)
        }

        private fun armSnoozeAlarmAt(
            context: Context,
            alarmTime: String,
            alarmId: Long,
            snoozeCount: Int,
            triggerAtMillis: Long
        ) {
            cancelSnooze(context, alarmTime, alarmId, clearPersisted = false)
            cancelReTrigger(context, alarmTime, alarmId, includeSnooze = false)
            cancelUsageCheck(context, alarmTime, alarmId)
            cancelRelapseGuard(context, alarmTime, alarmId)
            cancelSmartWakeReminder(context)
            cancelFiringNotification(context)

            savePendingSnooze(
                context,
                PendingSnoozeState(
                    alarmTime = alarmTime,
                    alarmId = alarmId,
                    triggerAtMillis = triggerAtMillis,
                    snoozeCount = snoozeCount
                )
            )
            saveActiveSnoozeCount(context, alarmTime, alarmId, snoozeCount)
            recordAlarmSnooze(context, alarmTime, alarmId)

            val intent = Intent(context, AlarmBroadcastReceiver::class.java).apply {
                action = ACTION_SNOOZE_ALARM
                putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
                putExtra(AlarmOverlayActivity.EXTRA_SNOOZE_COUNT, snoozeCount)
                putExtra(EXTRA_IS_SNOOZE, true)
                if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            }
            val requestCode = AlarmSchedulePolicy.requestCode(AlarmRequestKind.SNOOZE, alarmTime, alarmId)
            val pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setAlarmClockAlarm(context, triggerAtMillis, pendingIntent)
        }

        @JvmOverloads
        fun cancelSnooze(
            context: Context,
            alarmTime: String,
            alarmId: Long = 0L,
            clearPersisted: Boolean = true
        ) {
            cancelPendingIfExists(
                context,
                AlarmSchedulePolicy.requestCode(AlarmRequestKind.SNOOZE, alarmTime, 0L),
                ACTION_SNOOZE_ALARM
            )
            if (alarmId > 0L) {
                cancelPendingIfExists(
                    context,
                    AlarmSchedulePolicy.requestCode(AlarmRequestKind.SNOOZE, alarmTime, alarmId),
                    ACTION_SNOOZE_ALARM
                )
            }
            for (i in 0..50) {
                cancelPendingIfExists(
                    context,
                    REQUEST_CODE_SNOOZE_BASE + (alarmTime.hashCode() and 0x7fffffff) % 1000 + i,
                    ACTION_RE_TRIGGER
                )
                if (alarmId > 0L) {
                    cancelPendingIfExists(
                        context,
                        requestCodeForId(REQUEST_CODE_SNOOZE_BASE, alarmTime, alarmId) + i,
                        ACTION_RE_TRIGGER
                    )
                }
            }
            if (clearPersisted) {
                clearPendingSnoozeOnly(context, alarmTime, alarmId)
            }
        }

        @JvmOverloads
        fun cancelUsageCheck(context: Context, alarmTime: String, alarmId: Long = 0L) {
            cancelPendingIfExists(
                context,
                AlarmSchedulePolicy.requestCode(AlarmRequestKind.USAGE_CHECK, alarmTime, 0L),
                ACTION_CHECK_USAGE
            )
            cancelPendingIfExists(
                context, requestCodeFor(REQUEST_CODE_CHECK_BASE, alarmTime), ACTION_CHECK_USAGE
            )
            if (alarmId > 0L) {
                cancelPendingIfExists(
                    context,
                    AlarmSchedulePolicy.requestCode(AlarmRequestKind.USAGE_CHECK, alarmTime, alarmId),
                    ACTION_CHECK_USAGE
                )
                cancelPendingIfExists(
                    context, requestCodeForId(REQUEST_CODE_CHECK_BASE, alarmTime, alarmId), ACTION_CHECK_USAGE
                )
            }
        }

        const val EXTRA_RETRIGGER_COUNT = "retrigger_count"
        private const val MAX_RE_TRIGGER_ATTEMPTS = 12
        const val EXTRA_WAIT_COUNT = "wait_count"
        private const val MAX_KEEP_WAITING_CHECKS = 10

        @JvmOverloads
        fun scheduleReTrigger(
            context: Context,
            alarmTime: String,
            attempt: Int = 0,
            alarmId: Long = 0L,
            snoozeCount: Int = 0
        ) {
            if (attempt >= MAX_RE_TRIGGER_ATTEMPTS) {
                cancelSmartWakeReminder(context)
                return
            }
            val intent = Intent(context, AlarmBroadcastReceiver::class.java).apply {
                action = ACTION_RE_TRIGGER
                putExtra(AlarmOverlayActivity.EXTRA_ALARM_TIME, alarmTime)
                putExtra(EXTRA_RETRIGGER_COUNT, attempt + 1)
                putExtra(EXTRA_IS_SNOOZE, false)
                if (snoozeCount > 0) putExtra(AlarmOverlayActivity.EXTRA_SNOOZE_COUNT, snoozeCount)
                if (alarmId > 0L) putExtra(EXTRA_ALARM_ID, alarmId)
            }

            cancelReTrigger(context, alarmTime, alarmId, includeSnooze = false)
            val requestCode = AlarmSchedulePolicy.requestCode(AlarmRequestKind.RE_TRIGGER, alarmTime, alarmId)
            val pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val triggerAtMillis = System.currentTimeMillis() + 300_000L
            setAlarmClockAlarm(context, triggerAtMillis, pendingIntent)
        }

        @JvmOverloads
        fun cancelReTrigger(
            context: Context,
            alarmTime: String,
            alarmId: Long = 0L,
            includeSnooze: Boolean = true
        ) {
            cancelPendingIfExists(
                context,
                AlarmSchedulePolicy.requestCode(AlarmRequestKind.RE_TRIGGER, alarmTime, 0L),
                ACTION_RE_TRIGGER
            )
            cancelPendingIfExists(
                context, requestCodeFor(REQUEST_CODE_RE_TRIGGER_BASE, alarmTime), ACTION_RE_TRIGGER
            )
            if (alarmId > 0L) {
                cancelPendingIfExists(
                    context,
                    AlarmSchedulePolicy.requestCode(AlarmRequestKind.RE_TRIGGER, alarmTime, alarmId),
                    ACTION_RE_TRIGGER
                )
                cancelPendingIfExists(
                    context, requestCodeForId(REQUEST_CODE_RE_TRIGGER_BASE, alarmTime, alarmId), ACTION_RE_TRIGGER
                )
            }
            if (includeSnooze) {
                cancelSnooze(context, alarmTime, alarmId, clearPersisted = true)
            }
        }

        private fun buildAlarmClockShowIntent(context: Context): PendingIntent {
            val showIntent = Intent(context, com.etrisad.zenith.MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_CODE_ALARM_CLOCK_SHOW,
                showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun setAlarmClockAlarm(context: Context, triggerAtMillis: Long, pendingIntent: PendingIntent) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    if (!alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                        return
                    }
                } catch (_: Exception) { }
            }
            try {
                val clockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, buildAlarmClockShowIntent(context))
                alarmManager.setAlarmClock(clockInfo, pendingIntent)
                return
            } catch (e: Exception) {
                Log.w(TAG, "setAlarmClock failed, falling back to setExactAndAllowWhileIdle", e)
            }
            setExactAlarm(context, triggerAtMillis, pendingIntent)
        }

        private fun setExactAlarm(context: Context, triggerAtMillis: Long, pendingIntent: PendingIntent) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    if (!alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                        return
                    }
                } catch (_: Exception) {}
            }
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } catch (e2: Exception) {
                Log.w(TAG, "setExactAndAllowWhileIdle failed, falling back to setAndAllowWhileIdle", e2)
                try {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } catch (e3: Exception) {
                    Log.e(TAG, "setAndAllowWhileIdle failed", e3)
                }
            }
        }

        suspend fun disableAlarm(context: Context, alarmTime: String, alarmId: Long = 0L) {
            try {
                val app = context.applicationContext as ZenithApplication
                val repo = app.userPreferencesRepository
                val alarm = AlarmChainHelper.findAlarm(repo.getAlarmsSnapshot(), alarmId, alarmTime) ?: return
                repo.updateAlarm(alarm.copy(enabled = false))
                cancelAlarm(context, alarmTime, alarm.id)
            } catch (e: Exception) {
            }
        }
        fun cancelFiringNotification(context: Context) {
            try {
                (context.getSystemService(NotificationManager::class.java))?.cancel(NOTIFICATION_ID_FIRING)
            } catch (_: Exception) { }
        }

        fun cancelSmartWakeReminder(context: Context) {
            try {
                (context.getSystemService(NotificationManager::class.java))?.cancel(NOTIFICATION_ID_SMART_WAKE_REMINDER)
            } catch (_: Exception) { }
        }

        fun cancelAutoRepeatComplete(context: Context) {
            try {
                (context.getSystemService(NotificationManager::class.java))?.cancel(NOTIFICATION_ID_COMPLETE)
            } catch (_: Exception) { }
        }

        fun cancelMissedAlarmNotification(context: Context) {
            try {
                (context.getSystemService(NotificationManager::class.java))?.cancel(NOTIFICATION_ID_MISSED)
            } catch (_: Exception) { }
        }

        fun cancelAllAlarmNotifications(context: Context) {
            cancelFiringNotification(context)
            cancelSmartWakeReminder(context)
            cancelAutoRepeatComplete(context)
            cancelMissedAlarmNotification(context)
            try {
                (context.getSystemService(NotificationManager::class.java))?.cancel(2010)
            } catch (_: Exception) { }
        }

        private fun ensureFiringChannel(context: Context) {
            try {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                val existing = manager.getNotificationChannel(CHANNEL_ID_FIRING)
                if (existing == null) {
                    manager.createNotificationChannel(
                        NotificationChannel(CHANNEL_ID_FIRING, "Alarm", NotificationManager.IMPORTANCE_HIGH).apply {
                            description = "Alarm alerts"
                            setBypassDnd(true)
                            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                        }
                    )
                } else if (!existing.canBypassDnd() ||
                    existing.lockscreenVisibility != android.app.Notification.VISIBILITY_PUBLIC
                ) {
                    existing.setBypassDnd(true)
                    existing.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                    manager.createNotificationChannel(existing)
                }
            } catch (_: Exception) { }
        }

        private fun ensureInfoChannel(context: Context) {
            try {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                if (manager.getNotificationChannel(CHANNEL_ID_INFO) == null) {
                    manager.createNotificationChannel(
                        NotificationChannel(CHANNEL_ID_INFO, "Alarm Info", NotificationManager.IMPORTANCE_LOW).apply {
                            description = "Silent alarm reminders"
                            setSound(null, null)
                            enableVibration(false)
                        }
                    )
                }
            } catch (_: Exception) { }
        }
        fun recordAlarmFire(context: Context, alarmTime: String, alarmId: Long = 0L) {
            try {
                val now = System.currentTimeMillis()
                val editor = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
                    .putLong("last_fire_$alarmTime", now)
                    .putLong("last_fire_at", now)
                if (alarmId > 0L) {
                    editor.putLong("last_fire_${AlarmChainHelper.alarmKey(alarmId, alarmTime)}", now)
                }
                editor.apply()
            } catch (_: Exception) { }
        }

        fun recordAlarmDismiss(context: Context, alarmTime: String, alarmId: Long = 0L) {
            try {
                val now = System.currentTimeMillis()
                val editor = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
                    .putLong("last_dismiss_$alarmTime", now)
                    .putLong(KEY_LAST_DISMISS_AT, now)
                if (alarmId > 0L) {
                    editor.putLong("last_dismiss_${AlarmChainHelper.alarmKey(alarmId, alarmTime)}", now)
                }
                editor.apply()
            } catch (_: Exception) { }
        }

        fun recordAlarmSnooze(context: Context, alarmTime: String, alarmId: Long = 0L) {
            try {
                val now = System.currentTimeMillis()
                val editor = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
                    .putLong("last_snooze_$alarmTime", now)
                if (alarmId > 0L) {
                    editor.putLong("last_snooze_${AlarmChainHelper.alarmKey(alarmId, alarmTime)}", now)
                }
                editor.apply()
            } catch (_: Exception) { }
        }

        fun lastHandledAt(context: Context, alarmTime: String, alarmId: Long = 0L): Long {
            return try {
                val prefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                val byTime = maxOf(
                    prefs.getLong("last_fire_$alarmTime", 0L),
                    prefs.getLong("last_dismiss_$alarmTime", 0L),
                    prefs.getLong("last_snooze_$alarmTime", 0L)
                )
                if (alarmId > 0L) {
                    val key = AlarmChainHelper.alarmKey(alarmId, alarmTime)
                    val byId = maxOf(
                        prefs.getLong("last_fire_$key", 0L),
                        prefs.getLong("last_dismiss_$key", 0L),
                        prefs.getLong("last_snooze_$key", 0L)
                    )
                    maxOf(byTime, byId)
                } else {
                    byTime
                }
            } catch (_: Exception) { 0L }
        }

        private fun commitOrApply(editor: android.content.SharedPreferences.Editor) {
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                editor.apply()
            } else {
                editor.commit()
            }
        }

        private fun savePendingSnooze(context: Context, state: PendingSnoozeState) {
            try {
                val key = AlarmChainHelper.alarmKey(state.alarmId, state.alarmTime)
                val editor = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
                    .putLong("$PENDING_SNOOZE_TRIGGER_PREFIX$key", state.triggerAtMillis)
                    .putInt("$PENDING_SNOOZE_COUNT_PREFIX$key", state.snoozeCount)
                    .putString("$PENDING_SNOOZE_TIME_PREFIX$key", state.alarmTime)
                    .putLong("$PENDING_SNOOZE_ID_PREFIX$key", state.alarmId)
                commitOrApply(editor)
            } catch (_: Exception) { }
        }

        private fun clearPendingSnoozeOnly(context: Context, alarmTime: String, alarmId: Long = 0L) {
            try {
                val editor = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
                val keys = buildSet {
                    add(AlarmChainHelper.alarmKey(alarmId, alarmTime))
                    add(AlarmChainHelper.alarmKey(0L, alarmTime))
                }
                for (key in keys) {
                    editor.remove("$PENDING_SNOOZE_TRIGGER_PREFIX$key")
                    editor.remove("$PENDING_SNOOZE_COUNT_PREFIX$key")
                    editor.remove("$PENDING_SNOOZE_TIME_PREFIX$key")
                    editor.remove("$PENDING_SNOOZE_ID_PREFIX$key")
                }
                commitOrApply(editor)
            } catch (_: Exception) { }
        }

        private fun saveActiveSnoozeCount(context: Context, alarmTime: String, alarmId: Long, count: Int) {
            try {
                val key = AlarmChainHelper.alarmKey(alarmId, alarmTime)
                val editor = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
                    .putInt("$ACTIVE_SNOOZE_COUNT_PREFIX$key", count.coerceAtLeast(0))
                commitOrApply(editor)
            } catch (_: Exception) { }
        }

        private fun clearActiveSnoozeCount(context: Context, alarmTime: String, alarmId: Long = 0L) {
            try {
                val editor = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
                    .remove("$ACTIVE_SNOOZE_COUNT_PREFIX${AlarmChainHelper.alarmKey(alarmId, alarmTime)}")
                    .remove("$ACTIVE_SNOOZE_COUNT_PREFIX${AlarmChainHelper.alarmKey(0L, alarmTime)}")
                commitOrApply(editor)
            } catch (_: Exception) { }
        }

        fun activeSnoozeCount(context: Context, alarmTime: String, alarmId: Long = 0L): Int {
            return try {
                val prefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                val byKey = prefs.getInt("$ACTIVE_SNOOZE_COUNT_PREFIX${AlarmChainHelper.alarmKey(alarmId, alarmTime)}", 0)
                if (byKey > 0 || alarmId <= 0L) byKey
                else prefs.getInt("$ACTIVE_SNOOZE_COUNT_PREFIX${AlarmChainHelper.alarmKey(0L, alarmTime)}", 0)
            } catch (_: Exception) { 0 }
        }

        fun clearSnoozeState(context: Context, alarmTime: String, alarmId: Long = 0L) {
            clearPendingSnoozeOnly(context, alarmTime, alarmId)
            clearActiveSnoozeCount(context, alarmTime, alarmId)
        }

        fun getPendingSnooze(context: Context, alarmTime: String, alarmId: Long = 0L): PendingSnoozeState? {
            return try {
                val prefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                val key = AlarmChainHelper.alarmKey(alarmId, alarmTime)
                readPendingSnoozeByKey(prefs, key)
                    ?: if (alarmId > 0L) readPendingSnoozeByKey(prefs, AlarmChainHelper.alarmKey(0L, alarmTime)) else null
            } catch (_: Exception) { null }
        }

        private fun readPendingSnoozeByKey(
            prefs: android.content.SharedPreferences,
            key: String
        ): PendingSnoozeState? {
            val triggerAt = prefs.getLong("$PENDING_SNOOZE_TRIGGER_PREFIX$key", 0L)
            if (triggerAt <= 0L) return null
            val count = prefs.getInt("$PENDING_SNOOZE_COUNT_PREFIX$key", 0)
            val time = prefs.getString("$PENDING_SNOOZE_TIME_PREFIX$key", null) ?: return null
            val id = prefs.getLong("$PENDING_SNOOZE_ID_PREFIX$key", 0L)
            return PendingSnoozeState(
                alarmTime = time,
                alarmId = id,
                triggerAtMillis = triggerAt,
                snoozeCount = count
            )
        }

        private fun getAllPendingSnoozes(context: Context): Map<String, PendingSnoozeState> {
            return try {
                val prefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                val result = mutableMapOf<String, PendingSnoozeState>()
                for (prefKey in prefs.all.keys) {
                    if (!prefKey.startsWith(PENDING_SNOOZE_TRIGGER_PREFIX)) continue
                    val alarmKey = prefKey.removePrefix(PENDING_SNOOZE_TRIGGER_PREFIX)
                    val state = readPendingSnoozeByKey(prefs, alarmKey) ?: continue
                    result[alarmKey] = state
                }
                result
            } catch (_: Exception) {
                emptyMap()
            }
        }

        private fun cancelAllPersistedSnoozes(context: Context) {
            val all = getAllPendingSnoozes(context)
            for (pending in all.values) {
                cancelSnooze(context, pending.alarmTime, pending.alarmId, clearPersisted = true)
                clearActiveSnoozeCount(context, pending.alarmTime, pending.alarmId)
            }
        }

        private fun recordScheduledTrigger(context: Context, alarmTime: String, alarmId: Long, triggerAtMillis: Long) {
            try {
                val key = AlarmChainHelper.alarmKey(alarmId, alarmTime)
                context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
                    .putLong("scheduled_trigger_$key", triggerAtMillis)
                    .apply()
            } catch (_: Exception) { }
        }

        private fun clearScheduledTrigger(context: Context, alarmTime: String, alarmId: Long) {
            try {
                val editor = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
                    .remove("scheduled_trigger_${AlarmChainHelper.alarmKey(alarmId, alarmTime)}")
                    .remove("scheduled_trigger_${AlarmChainHelper.alarmKey(0L, alarmTime)}")
                editor.apply()
            } catch (_: Exception) { }
        }

        fun scheduledTriggerAt(context: Context, alarmTime: String, alarmId: Long = 0L): Long {
            return try {
                val prefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                val byKey = prefs.getLong("scheduled_trigger_${AlarmChainHelper.alarmKey(alarmId, alarmTime)}", 0L)
                if (byKey > 0L || alarmId <= 0L) byKey
                else prefs.getLong("scheduled_trigger_${AlarmChainHelper.alarmKey(0L, alarmTime)}", 0L)
            } catch (_: Exception) { 0L }
        }

        fun lastDismissAt(context: Context): Long {
            return try {
                context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                    .getLong(KEY_LAST_DISMISS_AT, 0L)
            } catch (_: Exception) { 0L }
        }

        @JvmOverloads
        suspend fun showAutoRepeatReminderNotification(context: Context, alarmTime: String, alarmId: Long = 0L) {
            try {
                ensureInfoChannel(context)
                val manager = context.getSystemService(NotificationManager::class.java)

                val reTriggerAt = System.currentTimeMillis() + 300_000L
                val nextTime = com.etrisad.zenith.util.DateTimeUtils.formatClockTimeMillis(
                    millis = reTriggerAt,
                    is24Hour = com.etrisad.zenith.util.DateTimeUtils.is24HourFormat(context)
                )

                val alarmName = try {
                    val app = context.applicationContext as ZenithApplication
                    AlarmChainHelper.findAlarm(
                        app.userPreferencesRepository.getAlarmsSnapshot(), alarmId, alarmTime
                    )?.name
                } catch (_: Exception) { null }
                val namePart = alarmName?.let { "\"$it\" " } ?: ""

                val contentIntent = PendingIntent.getActivity(
                    context, notificationRequestCode(alarmTime, alarmId, 24),
                    context.packageManager.getLaunchIntentForPackage(context.packageName)
                        ?: Intent(context, com.etrisad.zenith.MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val builder = NotificationCompat.Builder(context, CHANNEL_ID_INFO)
                    .setContentTitle("Smart Wake Reminder")
                    .setContentText("${namePart}Next alarm ~$nextTime. Wake up and use your phone!")
                    .setStyle(NotificationCompat.BigTextStyle()
                        .bigText("${namePart}Alarm will ring again in ~5 minutes (~$nextTime).\n\n" +
                                "Wake up now and use your phone so the alarm doesn't need to ring again!"))
                    .setSmallIcon(R.drawable.ic_alarm_smart_wake)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setSilent(true)
                    .setAutoCancel(true)
                    .setOngoing(false)
                    .setContentIntent(contentIntent)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    builder.setTimeoutAfter(360_000L)
                }

                manager.notify(NOTIFICATION_ID_SMART_WAKE_REMINDER, builder.build())
            } catch (e: Exception) {
            }
        }
        @JvmOverloads
        fun cancelSmartChain(context: Context, alarmTime: String, alarmId: Long = 0L) {
            cancelReTrigger(context, alarmTime, alarmId)
            clearSnoozeState(context, alarmTime, alarmId)
            cancelUsageCheck(context, alarmTime, alarmId)
            cancelRelapseGuard(context, alarmTime, alarmId)
            cancelSmartWakeReminder(context)
            cancelFiringNotification(context)
        }

        fun rescheduleAllAlarms(context: Context, enabledAlarms: List<AlarmItem>) {
            val nowMillis = System.currentTimeMillis()
            val persistedSnoozes = getAllPendingSnoozes(context)

            for (h in 0..23) {
                for (m in 0..59) {
                    val timeStr = String.format(java.util.Locale.US, "%02d:%02d", h, m)
                    cancelPendingIfExists(
                        context, REQUEST_CODE_ALARM_BASE + h * 100 + m, ACTION_FIRE_ALARM
                    )
                    cancelPendingIfExists(
                        context,
                        AlarmSchedulePolicy.requestCode(AlarmRequestKind.FIRE, timeStr, 0L),
                        ACTION_FIRE_ALARM
                    )
                }
            }

            val enabledKeys = mutableSetOf<String>()
            for (alarm in enabledAlarms) {
                val key = AlarmChainHelper.alarmKey(alarm.id, alarm.timeString)
                enabledKeys.add(key)
                val primerMinutes = if (alarm.neuroWakeConfig.enabled) alarm.neuroWakeConfig.preWakePrimerMinutes else 0
                scheduleAlarm(context, alarm.timeString, alarm.days, alarm.id, alarm.second, primerMinutes)

                val pending = persistedSnoozes[key]
                when (
                    AlarmSchedulePolicy.evaluatePendingSnooze(
                        pending = pending,
                        alarm = alarm,
                        masterEnabled = true,
                        nowMillis = nowMillis
                    )
                ) {
                    PendingSnoozeDecision.RE_ARM -> {
                        if (pending != null) {
                            armSnoozeAlarmAt(
                                context = context,
                                alarmTime = alarm.timeString,
                                alarmId = alarm.id,
                                snoozeCount = pending.snoozeCount,
                                triggerAtMillis = pending.triggerAtMillis
                            )
                        }
                    }
                    PendingSnoozeDecision.FIRE_IMMEDIATELY -> {
                        if (pending != null) {
                            armSnoozeAlarmAt(
                                context = context,
                                alarmTime = alarm.timeString,
                                alarmId = alarm.id,
                                snoozeCount = pending.snoozeCount,
                                triggerAtMillis = nowMillis + 1_000L
                            )
                        }
                    }
                    PendingSnoozeDecision.DISCARD -> {
                        if (pending != null) {
                            cancelSnooze(context, pending.alarmTime, pending.alarmId, clearPersisted = true)
                            clearActiveSnoozeCount(context, pending.alarmTime, pending.alarmId)
                        }
                    }
                }
            }

            for ((key, pending) in persistedSnoozes) {
                if (key !in enabledKeys) {
                    cancelSnooze(context, pending.alarmTime, pending.alarmId, clearPersisted = true)
                    clearActiveSnoozeCount(context, pending.alarmTime, pending.alarmId)
                }
            }
        }

        private fun calculateTriggerMillis(
            alarmTime: String,
            days: Set<Int> = emptySet(),
            second: Int = 0
        ): Long? {
            return AlarmSchedulePolicy.calculateNextTriggerMillis(
                alarmTime = alarmTime,
                days = days,
                second = second
            )
        }
    }
}
