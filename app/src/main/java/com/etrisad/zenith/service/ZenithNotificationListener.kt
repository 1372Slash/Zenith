package com.etrisad.zenith.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.toBitmap
import com.etrisad.zenith.R
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.InterceptedNotificationEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class ZenithNotificationListener : NotificationListenerService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        com.etrisad.zenith.data.local.database.DbLogBuffer.e("ZenithNotif", "Uncaught error: ${throwable.message}")
    }
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob() + exceptionHandler)
    private lateinit var database: ZenithDatabase
    private var cachedActiveSchedules: List<com.etrisad.zenith.data.local.entity.ScheduleEntity>? = null
    private var lastScheduleCacheTime = 0L
    private var preferencesJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        database = ZenithDatabase.getDatabase(this)
        val prefsRepo = (applicationContext as? com.etrisad.zenith.ZenithApplication)?.userPreferencesRepository
            ?: UserPreferencesRepository(applicationContext)
        preferencesJob = serviceScope.launch {
            prefsRepo.userPreferencesFlow.collectLatest { prefs ->
                SharedMonitoringState.privatePackages = prefs.privatePackages
                SharedMonitoringState.notificationInterceptionEnabled = prefs.notificationInterceptionEnabled
                SharedMonitoringState.notificationExcludedPackages = prefs.notificationExcludedPackages
                SharedMonitoringState.storeInterceptedNotificationContent = prefs.storeInterceptedNotificationContent
            }
        }
    }

    private suspend fun getActiveSchedulesCached(): List<com.etrisad.zenith.data.local.entity.ScheduleEntity> {
        val now = System.currentTimeMillis()
        val cached = cachedActiveSchedules
        if (cached != null && now - lastScheduleCacheTime < 60000) {
            return cached
        }
        val schedules = database.scheduleDao().getActiveSchedules()
        cachedActiveSchedules = schedules
        lastScheduleCacheTime = now
        return schedules
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return
        if (!SharedMonitoringState.notificationInterceptionEnabled) return
        if (SharedMonitoringState.isNotificationExcluded(sbn.packageName)) return
        if (!AppStateHolder.isScreenOn.value) {
            return
        }

        serviceScope.launch {
            if (SharedMonitoringState.isPomodoroActive &&
                !SharedMonitoringState.isPomodoroPaused &&
                !SharedMonitoringState.isPomodoroRelaxedMode
            ) {
                val pkg = sbn.packageName
                val isAllowed = pkg in SharedMonitoringState.pomodoroAllowedPackages ||
                    pkg in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES ||
                    SharedMonitoringState.isBlockingExempt(pkg)
                if (!isAllowed) {
                    cancelNotification(sbn.key)
                    val storeContent = SharedMonitoringState.storeInterceptedNotificationContent
                    val extras = if (storeContent) sbn.notification.extras else null
                    val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                    val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                    database.interceptedNotificationDao().insert(
                        InterceptedNotificationEntity(
                            packageName = pkg,
                            title = title,
                            text = text,
                            timestamp = System.currentTimeMillis(),
                            scheduleId = -1L
                        )
                    )
                    return@launch
                }
            }

            val activeSchedules = getActiveSchedulesCached()
            val currentTime = LocalTime.now()
            val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

            for (schedule in activeSchedules) {
                if (!schedule.interceptNotifications || schedule.mode != ScheduleMode.BLOCK) continue
                val todayCalDay = try {
                    java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
                } catch (_: Exception) { -1 }
                if (todayCalDay != -1 && todayCalDay !in schedule.activeDays) continue

                val startTime = try { LocalTime.parse(schedule.startTime, timeFormatter) } catch (e: Exception) { null } ?: continue
                val endTime = try { LocalTime.parse(schedule.endTime, timeFormatter) } catch (e: Exception) { null } ?: continue

                val isCurrentlyActive = if (startTime.isBefore(endTime)) {
                    !currentTime.isBefore(startTime) && currentTime.isBefore(endTime)
                } else {
                    !currentTime.isBefore(startTime) || currentTime.isBefore(endTime)
                }

                if (isCurrentlyActive && schedule.packageNames.contains(sbn.packageName)) {
                    cancelNotification(sbn.key)
                    return@launch
                }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
    }

    override fun onDestroy() {
        super.onDestroy()
        cachedActiveSchedules = null
        preferencesJob?.cancel()
        serviceScope.cancel()
    }

    companion object {
        private const val MAX_NOTIF_ICON_PX = 192

        private fun loadBoundedIconBitmap(context: Context, packageName: String): Pair<Bitmap?, Boolean> {
            return try {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                if (drawable is BitmapDrawable && drawable.bitmap != null &&
                    drawable.bitmap.width <= MAX_NOTIF_ICON_PX && drawable.bitmap.height <= MAX_NOTIF_ICON_PX
                ) {
                    drawable.bitmap to false
                } else {
                    val w = drawable.intrinsicWidth.coerceIn(1, MAX_NOTIF_ICON_PX)
                    val h = drawable.intrinsicHeight.coerceIn(1, MAX_NOTIF_ICON_PX)
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    bitmap to true
                }
            } catch (_: Exception) {
                null to false
            }
        }

        fun restorePomodoroNotifications(context: Context) {
            val appContext = context.applicationContext
            val database = ZenithDatabase.getDatabase(appContext)
            val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val prefsRepo = (appContext as? com.etrisad.zenith.ZenithApplication)?.userPreferencesRepository
                ?: UserPreferencesRepository(appContext)

            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                val prefs = prefsRepo.userPreferencesFlow.first()
                val excluded = prefs.privatePackages + prefs.notificationExcludedPackages
                if (excluded.isNotEmpty()) {
                    database.interceptedNotificationDao().deleteByPackages(excluded.toList())
                }
                val notifications = database.interceptedNotificationDao()
                    .getNotificationsByScheduleId(-1L)
                    .filterNot { it.packageName in excluded }
                if (notifications.isEmpty()) {
                    database.interceptedNotificationDao().deleteByScheduleId(-1L)
                    return@launch
                }

                val channelId = "zenith_restored_notifications"
                val channel = NotificationChannel(
                    channelId,
                    "Restored Notifications",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                notificationManager.createNotificationChannel(channel)

                notifications.forEach { intercepted ->
                    val launchIntent = appContext.packageManager.getLaunchIntentForPackage(intercepted.packageName)
                    val pendingIntent = if (launchIntent != null) {
                        PendingIntent.getActivity(appContext, intercepted.id.toInt(), launchIntent, PendingIntent.FLAG_IMMUTABLE)
                    } else null

                    val appName = com.etrisad.zenith.util.InstalledAppsCache.getAppLabel(appContext, intercepted.packageName)
                    val (appIcon, shouldRecycle) = loadBoundedIconBitmap(appContext, intercepted.packageName)

                    try {
                        val builder = NotificationCompat.Builder(appContext, channelId)
                            .setContentTitle(intercepted.title ?: appName)
                            .setContentText(intercepted.text)
                            .setSubText(appName)
                            .setSmallIcon(R.drawable.ic_notifications)
                            .setLargeIcon(appIcon)
                            .setAutoCancel(true)
                            .setWhen(intercepted.timestamp)
                            .setShowWhen(true)
                            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                            .setGroup("zenith_restored")

                        pendingIntent?.let { builder.setContentIntent(it) }

                        notificationManager.notify(intercepted.id.toInt(), builder.build())
                    } finally {
                        if (shouldRecycle && appIcon != null && !appIcon.isRecycled) {
                            appIcon.recycle()
                        }
                    }
                }
                database.interceptedNotificationDao().deleteByScheduleId(-1L)
            }
        }

        fun restoreNotifications(context: Context, scheduleId: Long) {
            val appContext = context.applicationContext
            val database = ZenithDatabase.getDatabase(appContext)
            val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val prefsRepo = (appContext as? com.etrisad.zenith.ZenithApplication)?.userPreferencesRepository
                ?: UserPreferencesRepository(appContext)

            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                val prefs = prefsRepo.userPreferencesFlow.first()
                val excluded = prefs.privatePackages + prefs.notificationExcludedPackages
                if (excluded.isNotEmpty()) {
                    database.interceptedNotificationDao().deleteByPackages(excluded.toList())
                }
                val notifications = database.interceptedNotificationDao()
                    .getNotificationsByScheduleId(scheduleId)
                    .filterNot { it.packageName in excluded }

                val channelId = "zenith_restored_notifications"
                val channel = NotificationChannel(
                    channelId,
                    "Restored Notifications",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                notificationManager.createNotificationChannel(channel)

                notifications.forEach { intercepted ->
                    val launchIntent = appContext.packageManager.getLaunchIntentForPackage(intercepted.packageName)
                    val pendingIntent = if (launchIntent != null) {
                        PendingIntent.getActivity(appContext, intercepted.id.toInt(), launchIntent, PendingIntent.FLAG_IMMUTABLE)
                    } else null

                    val appName = com.etrisad.zenith.util.InstalledAppsCache.getAppLabel(appContext, intercepted.packageName)
                    val (appIcon, shouldRecycle) = loadBoundedIconBitmap(appContext, intercepted.packageName)

                    try {
                        val builder = NotificationCompat.Builder(appContext, channelId)
                            .setContentTitle(intercepted.title ?: appName)
                            .setContentText(intercepted.text)
                            .setSubText(appName)
                            .setSmallIcon(R.drawable.ic_notifications)
                            .setLargeIcon(appIcon)
                            .setAutoCancel(true)
                            .setWhen(intercepted.timestamp)
                            .setShowWhen(true)
                            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                            .setGroup("zenith_restored")

                        pendingIntent?.let { builder.setContentIntent(it) }

                        notificationManager.notify(intercepted.id.toInt(), builder.build())
                    } finally {
                        if (shouldRecycle && appIcon != null && !appIcon.isRecycled) {
                            appIcon.recycle()
                        }
                    }
                }
                database.interceptedNotificationDao().deleteByScheduleId(scheduleId)
            }
        }
    }
}
