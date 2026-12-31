package com.etrisad.zenith.service

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.view.inputmethod.InputMethodManager
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.WebsiteUsageEntity
import com.etrisad.zenith.data.preferences.MindfulGatewayDefaults
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.ui.components.overlay.PomodoroAfterType
import com.etrisad.zenith.ui.components.overlay.SessionUsageOverlayManager
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.data.website.WebsiteStateHolder
import com.etrisad.zenith.service.AppStateHolder
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class OverlayActionHandler(
    private val shieldRepository: ShieldRepository,
    private val overlayManager: InterceptOverlayManager,
    private val sessionUsageOverlayManager: SessionUsageOverlayManager,
    private val packageManager: PackageManager,
    private val inputMethodManager: InputMethodManager,
    private val contextPkg: String,
    private val scope: CoroutineScope,
    private val goToHomeScreen: () -> Unit,
    private val quitWebsite: () -> Unit = goToHomeScreen,
    private val getForegroundAppName: () -> String?,
    private val recheckShield: (String) -> Unit,
    private val getTotalUsageToday: (String) -> Long,
    private val getTotalGlobalUsageToday: () -> Long,
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val isInteractiveCheck: (() -> Boolean)? = null,
) {
    private val allowedApps get() = shieldRepository.allowedApps
    private val mindfulGatewayStates get() = shieldRepository.mindfulGatewayStates
    private val reusableCalendar = Calendar.getInstance()
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val allowedSessionHandlers = ConcurrentHashMap<String, Runnable>()
    private val pausedBrowserSessions = ConcurrentHashMap<String, Long>()
    private val websiteDismissHandlers = ConcurrentHashMap<String, Runnable>()
    private val pausedWebsiteSessions = ConcurrentHashMap<String, Long>()

    private companion object {
        private const val WEBSITE_DISMISS_GRACE_MS = 60_000L
    }
    private fun publishShieldUpdate(
        updated: ShieldEntity?,
        updateShieldCache: (ShieldEntity?) -> Unit
    ) {
        try {
            if (updated != null && !WebsiteRepository.isWebsitePackageName(updated.packageName)) {
                SharedMonitoringState.allShieldsCache =
                    SharedMonitoringState.allShieldsCache + (updated.packageName to updated)
            }
        } catch (_: Exception) {}
        updateShieldCache(updated)
    }

    fun cancelPendingTimers() {
        allowedSessionHandlers.values.forEach { mainHandler.removeCallbacks(it) }
        allowedSessionHandlers.clear()
        websiteDismissHandlers.values.forEach { mainHandler.removeCallbacks(it) }
        websiteDismissHandlers.clear()
        pausedWebsiteSessions.clear()
        pausedBrowserSessions.clear()
    }

    private var keyboardPackages = emptySet<String>()
    private var lastKeyboardRefreshTime = 0L

    fun isKeyboardApp(packageName: String): Boolean {
        val currentTime = System.currentTimeMillis()
        if (keyboardPackages.isEmpty() || currentTime - lastKeyboardRefreshTime > 600000) {
            try {
                keyboardPackages = inputMethodManager.enabledInputMethodList.map { it.packageName }.toSet()
                lastKeyboardRefreshTime = currentTime
            } catch (_: Exception) {}
        }
        return packageName in keyboardPackages
    }

    fun isPaused(shield: ShieldEntity): Boolean =
        SharedMonitoringState.isShieldPaused(shield)

    fun getMindfulShield(packageName: String, appName: String): ShieldEntity {
        val existing = mindfulGatewayStates[packageName]
        val currentTime = System.currentTimeMillis()

        if (existing == null) {
            val gatewayPrefs = SharedMonitoringState.currentPreferences
            val maxEmergencyUses = gatewayPrefs?.mindfulGatewayMaxEmergencyUses
                ?: MindfulGatewayDefaults.MAX_EMERGENCY_USES
            val endOverlayEnabled = gatewayPrefs?.mindfulGatewayEndOverlayEnabled
                ?: MindfulGatewayDefaults.END_OVERLAY_ENABLED
            val autoQuitEnabled = (gatewayPrefs?.mindfulGatewayAutoQuitEnabled
                ?: MindfulGatewayDefaults.AUTO_QUIT_ENABLED) || !endOverlayEnabled
            val newShield = ShieldEntity(
                packageName = packageName,
                appName = appName,
                timeLimitMinutes = -1,
                maxUsesPerPeriod = gatewayPrefs?.mindfulGatewayMaxUses
                    ?: MindfulGatewayDefaults.MAX_USES_PER_PERIOD,
                refreshPeriodMinutes = gatewayPrefs?.mindfulGatewayRefreshMinutes
                    ?: MindfulGatewayDefaults.REFRESH_PERIOD_MINUTES,
                maxEmergencyUses = maxEmergencyUses,
                emergencyUseCount = maxEmergencyUses,
                isRemindersEnabled = gatewayPrefs?.mindfulGatewayRemindersEnabled
                    ?: MindfulGatewayDefaults.REMINDERS_ENABLED,
                isStrictModeEnabled = gatewayPrefs?.mindfulGatewayStrictModeEnabled
                    ?: MindfulGatewayDefaults.STRICT_MODE_ENABLED,
                isEndOverlayEnabled = endOverlayEnabled,
                isPausePointEnabled = gatewayPrefs?.mindfulGatewayPausePointEnabled
                    ?: MindfulGatewayDefaults.PAUSE_POINT_ENABLED,
                isAutoQuitEnabled = autoQuitEnabled,
                lastPeriodResetTimestamp = currentTime,
                lastEmergencyRechargeTimestamp = currentTime,
                lastUsedTimestamp = currentTime
            )
            mindfulGatewayStates[packageName] = newShield
            return newShield
        }

        var updated = existing
        val rechargeDurationMillis = (SharedMonitoringState.currentPreferences?.emergencyRechargeDurationMinutes ?: 60) * 60 * 1000L
        if (updated.emergencyUseCount < updated.maxEmergencyUses && rechargeDurationMillis > 0) {
            val effectiveLastRecharge = if (updated.lastEmergencyRechargeTimestamp == 0L) currentTime else updated.lastEmergencyRechargeTimestamp
            val timeSinceLastRecharge = currentTime - effectiveLastRecharge
            if (timeSinceLastRecharge >= rechargeDurationMillis) {
                val chargesToAdd = (timeSinceLastRecharge / rechargeDurationMillis).toInt()
                updated = updated.copy(
                    emergencyUseCount = (updated.emergencyUseCount + chargesToAdd).coerceAtMost(updated.maxEmergencyUses),
                    lastEmergencyRechargeTimestamp = effectiveLastRecharge + (chargesToAdd * rechargeDurationMillis)
                )
            }
        }

        if (currentTime - updated.lastPeriodResetTimestamp > updated.refreshPeriodMinutes * 60 * 1000L) {
            updated = updated.copy(
                currentPeriodUses = 0,
                lastPeriodResetTimestamp = currentTime
            )
        }

        mindfulGatewayStates[packageName] = updated
        return updated
    }

    fun getAppName(packageName: String): String {
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            val domain = WebsiteRepository.extractDomainFromPackageName(packageName)
            return WebsiteRepository.getDisplayName(domain, domain)
        }
        return com.etrisad.zenith.util.InstalledAppsCache.getAppLabel(packageManager, packageName)
    }

    fun showShieldOverlay(
        targetPackageName: String,
        shield: ShieldEntity,
        isMindfulGateway: Boolean,
        delayDurationSeconds: Int,
        totalUsageToday: Long,
        totalGlobalUsageToday: Long,
        updateShieldCache: (ShieldEntity?) -> Unit,
        getTotalUsageTodayFn: () -> Long,
    ) {
        val screenActive = AppStateHolder.isScreenOn.value || (isInteractiveCheck?.invoke() == true)
        if (!screenActive) {
            return
        }
        val effectiveShield = if (!isMindfulGateway) {
            SharedMonitoringState.allShieldsCache[targetPackageName] ?: shield
        } else {
            shield
        }
        if (!isMindfulGateway && isPaused(effectiveShield)) {
            OverlayLogBuffer.d("OverlayAct", "showShieldOverlay skipped (paused): $targetPackageName")
            return
        }
        if (effectiveShield.type == FocusType.GOAL && !effectiveShield.isGoalOverlayEnabled) {
            return
        }
        if (ShieldLaunchPolicy.shouldBypassLaunchOverlay(effectiveShield, totalUsageToday, isMindfulGateway)) {
            return
        }
        OverlayLogBuffer.d("OverlayAct", "showShieldOverlay: $targetPackageName (shield type=${effectiveShield.type})")
        val shieldWithTimestamp = processDelayForShield(effectiveShield, isMindfulGateway, delayDurationSeconds, targetPackageName)

        if (targetPackageName.startsWith("zenith-web:")) {
            WebsiteStateHolder.let { holder ->
                if (holder.lastBrowserPackage != null) {
                    scope.launch(Dispatchers.Main) {
                        sessionUsageOverlayManager.pauseSessionTimer(targetPackageName)
                    }
                }
            }
        }

        scope.launch(Dispatchers.Main) {
            if (!isMindfulGateway && SharedMonitoringState.isPackageShieldPaused(targetPackageName)) {
                OverlayLogBuffer.d("OverlayAct", "showShieldOverlay aborted on Main (paused): $targetPackageName")
                return@launch
            }
            overlayManager.showOverlay(
                packageName = targetPackageName,
                appName = shield.appName,
                shield = shieldWithTimestamp,
                totalUsageToday = totalUsageToday,
                totalGlobalUsageToday = totalGlobalUsageToday,
                delayDurationSeconds = delayDurationSeconds,
                onAllowUse = { minutes, isEmergency ->
                    handleAllowUse(
                        targetPackageName, shieldWithTimestamp, isMindfulGateway,
                        minutes, isEmergency, updateShieldCache, getTotalUsageTodayFn
                    )
                },
                onCloseApp = {
                    handleCloseApp(targetPackageName, updateShieldCache)
                },
                onGoalDismiss = {
                    val goalAllowedEnd = System.currentTimeMillis() + (shieldWithTimestamp.timeLimitMinutes * 60 * 1000L)
                    allowedApps[targetPackageName] = goalAllowedEnd

                    val currentPrefs = SharedMonitoringState.currentPreferences
                    if (currentPrefs?.sessionUsageOverlayEnabled == true) {
                        val isGoal = shieldWithTimestamp.type == FocusType.GOAL
                        val limitMillis = (shieldWithTimestamp.timeLimitMinutes) * 60 * 1000L
                        if (isGoal) {
                            ScreenUsageHelper.clearCache()
                            SharedMonitoringState.lastDailyUsageFetchTime = 0L
                        }
                        val currentUsage = getTotalUsageTodayFn()

                        val shouldShowHUD = !(isGoal && (!shieldWithTimestamp.isHUDEnabled || ((currentUsage >= limitMillis || SharedMonitoringState.notifiedGoals.contains(targetPackageName)) && limitMillis > 0)))
                        if (shouldShowHUD) {
                            val duration = shieldWithTimestamp.timeLimitMinutes
                            val currentUsageSeconds = (currentUsage / 1000).toInt()

                            scope.launch(Dispatchers.Main) {
                                sessionUsageOverlayManager.showHUD(
                                    targetPackageName,
                                    duration,
                                    currentPrefs.sessionUsageOverlaySize,
                                    currentPrefs.sessionUsageOverlayOpacity,
                                    isGoal = true,
                                    initialSeconds = currentUsageSeconds,
                                    onSessionEnd = {
                                        allowedApps.remove(targetPackageName)
                                        restoreBrowserFromWebsite()
                                    }
                                )
                                sessionUsageOverlayManager.updateHUDUsage(targetPackageName, currentUsage)
                            }
                        }
                    }
                }
            )
        }
    }

    fun restoreBrowserFromWebsite() {
        val browserPkg = WebsiteStateHolder.lastBrowserPackage
        val fg = getForegroundAppName()
        if (browserPkg != null && (fg == browserPkg || (fg != null && WebsiteRepository.isKnownBrowser(fg)))) {
            scope.launch(Dispatchers.Main) {
                sessionUsageOverlayManager.updateForegroundApp(browserPkg)
            }
            if (!resumeBrowserSession(browserPkg)) {
                recheckShield(browserPkg)
            }
        }
    }

    private fun processDelayForShield(
        shield: ShieldEntity,
        isMindfulGateway: Boolean,
        delayDurationSeconds: Int,
        targetPackageName: String,
    ): ShieldEntity {
        if (!shield.isDelayAppEnabled) return shield

        val currentTime = System.currentTimeMillis()
        val lastAction = shield.lastDelayStartTimestamp
        val lastSessionEnd = shield.lastSessionEndTimestamp
        val gracePeriodMillis = 15 * 1000L
        val isGracePeriodActive = lastSessionEnd != 0L && (currentTime - lastSessionEnd < gracePeriodMillis)

        return if (isGracePeriodActive) {
            val newDelayStart = currentTime - (delayDurationSeconds * 1000L) - 1000
            val updated = shield.copy(lastDelayStartTimestamp = newDelayStart)
            if (!isMindfulGateway) {
                scope.launch {
                    val fresh = shieldRepository.getShieldByPackageName(targetPackageName) ?: return@launch
                    shieldRepository.updateShield(fresh.copy(lastDelayStartTimestamp = newDelayStart))
                }
            } else {
                mindfulGatewayStates[targetPackageName] = updated
            }
            updated
        } else if (lastAction == 0L) {
            val updated = shield.copy(lastDelayStartTimestamp = currentTime)
            if (!isMindfulGateway) {
                scope.launch {
                    val fresh = shieldRepository.getShieldByPackageName(targetPackageName) ?: return@launch
                    shieldRepository.updateShield(fresh.copy(lastDelayStartTimestamp = currentTime))
                }
            } else {
                mindfulGatewayStates[targetPackageName] = updated
            }
            updated
        } else {
            shield
        }
    }

    private fun handleAllowUse(
        targetPackageName: String,
        shieldWithTimestamp: ShieldEntity,
        isMindfulGateway: Boolean,
        minutes: Int,
        isEmergency: Boolean,
        updateShieldCache: (ShieldEntity?) -> Unit,
        getTotalUsageTodayFn: () -> Long,
    ) {
        val currentTimeOnAllow = System.currentTimeMillis()
        val endTime = currentTimeOnAllow + (minutes * 60 * 1000L)
        allowedApps[targetPackageName] = endTime
        postSessionTimer(targetPackageName, endTime, minutes * 60 * 1000L)
        if (targetPackageName.startsWith("zenith-web:")) {
            cancelWebsiteSessionDismiss(targetPackageName)
            val browserPkg = WebsiteStateHolder.lastBrowserPackage
            if (browserPkg != null && !pausedBrowserSessions.containsKey(browserPkg)) {
                pausedBrowserSessions[browserPkg] = minutes * 60 * 1000L
            }
            WebsiteStateHolder.recordWebsiteSessionStart(targetPackageName)
        }

        scope.launch {
            if (isMindfulGateway) {
                val currentMindful = mindfulGatewayStates[targetPackageName] ?: shieldWithTimestamp
                val updatedMindful = if (isEmergency) {
                    currentMindful.copy(
                        emergencyUseCount = (currentMindful.emergencyUseCount - 1).coerceAtLeast(0),
                        lastSessionEndTimestamp = currentTimeOnAllow
                    )
                } else {
                    val periodExpired = currentTimeOnAllow - currentMindful.lastPeriodResetTimestamp > currentMindful.refreshPeriodMinutes * 60 * 1000L
                    currentMindful.copy(
                        currentPeriodUses = if (periodExpired) 1 else currentMindful.currentPeriodUses + 1,
                        lastPeriodResetTimestamp = if (periodExpired) currentTimeOnAllow else currentMindful.lastPeriodResetTimestamp,
                        lastSessionEndTimestamp = currentTimeOnAllow
                    )
                }
                mindfulGatewayStates[targetPackageName] = updatedMindful
            } else {
                val currentShield = shieldRepository.getShieldByPackageName(targetPackageName)
                if (currentShield != null) {
                    val updatedShield = if (isEmergency) {
                        currentShield.copy(
                            emergencyUseCount = (currentShield.emergencyUseCount - 1).coerceAtLeast(0),
                            lastEmergencyRechargeTimestamp = if (currentShield.emergencyUseCount == currentShield.maxEmergencyUses) System.currentTimeMillis() else currentShield.lastEmergencyRechargeTimestamp,
                            lastEmergencyUseTimestamp = currentTimeOnAllow,
                            lastDelayStartTimestamp = 0L,
                            lastSessionEndTimestamp = currentTimeOnAllow
                        )
                    } else {
                        currentShield.copy(
                            currentPeriodUses = if (System.currentTimeMillis() - currentShield.lastPeriodResetTimestamp > currentShield.refreshPeriodMinutes * 60 * 1000L) 1 else currentShield.currentPeriodUses + 1,
                            lastPeriodResetTimestamp = if (System.currentTimeMillis() - currentShield.lastPeriodResetTimestamp > currentShield.refreshPeriodMinutes * 60 * 1000L) System.currentTimeMillis() else currentShield.lastPeriodResetTimestamp,
                            lastDelayStartTimestamp = 0L,
                            lastSessionEndTimestamp = currentTimeOnAllow
                        )
                    }
                    shieldRepository.updateShield(updatedShield)
                    publishShieldUpdate(updatedShield, updateShieldCache)
                }
            }

            val currentPrefs = SharedMonitoringState.currentPreferences ?: return@launch
            if (currentPrefs.sessionUsageOverlayEnabled) {
                val isGoal = shieldWithTimestamp.type == FocusType.GOAL
                val limitMillis = (shieldWithTimestamp.timeLimitMinutes) * 60 * 1000L
                if (isGoal) {
                    ScreenUsageHelper.clearCache()
                    SharedMonitoringState.lastDailyUsageFetchTime = 0L
                }
                val currentUsage = getTotalUsageTodayFn()

                val shouldShowHUD = !(isGoal && (!shieldWithTimestamp.isHUDEnabled || ((currentUsage >= limitMillis || SharedMonitoringState.notifiedGoals.contains(targetPackageName)) && limitMillis > 0)))
                if (shouldShowHUD) {
                    val duration = if (isGoal) shieldWithTimestamp.timeLimitMinutes else minutes
                    val currentUsageSeconds = (currentUsage / 1000).toInt()

                    scope.launch(Dispatchers.Main) {
                        sessionUsageOverlayManager.showHUD(
                            targetPackageName,
                            duration,
                            currentPrefs.sessionUsageOverlaySize,
                            currentPrefs.sessionUsageOverlayOpacity,
                            isGoal = isGoal,
                            initialSeconds = if (isGoal) currentUsageSeconds else 0,
                            onSessionEnd = {
                                allowedApps.remove(targetPackageName)
                                restoreBrowserFromWebsite()
                            }
                        )
                        if (isGoal) {
                            sessionUsageOverlayManager.updateHUDUsage(targetPackageName, currentUsage)
                        }
                    }
                }
            }
        }
    }

    private fun postSessionTimer(packageName: String, endTime: Long, delayMs: Long) {
        allowedSessionHandlers[packageName]?.let { mainHandler.removeCallbacks(it) }
        val runnable = createSessionTimerRunnable(packageName, endTime)
        mainHandler.postDelayed(runnable, delayMs)
        allowedSessionHandlers[packageName] = runnable
    }

    private fun createSessionTimerRunnable(packageName: String, expectedEndTime: Long): Runnable {
        return Runnable {
            if (!AppStateHolder.isScreenOn.value) {
                return@Runnable
            }
            val entryEndTime = allowedApps[packageName]
            if (entryEndTime == null) {
                return@Runnable
            }
            if (allowedApps[packageName] != entryEndTime) {
                return@Runnable
            }
            val fg = getForegroundAppName()
            val isWebsitePackage = packageName.startsWith("zenith-web:")
            if (isWebsitePackage) {
                val activeDomain = WebsiteStateHolder.currentWebsiteDomain.value
                val sessionDomain = packageName.removePrefix("zenith-web:")
                if (activeDomain != sessionDomain) {
                    allowedApps.remove(packageName)
                    sessionUsageOverlayManager.hideHUD(packageName, invokeOnSessionEnd = false)
                    return@Runnable
                }
                if (fg == null || !WebsiteRepository.isKnownBrowser(fg)) {
                    saveWebsiteSessionUsage(packageName)
                    allowedApps.remove(packageName)
                    scope.launch(Dispatchers.Main) {
                        sessionUsageOverlayManager.hideHUD(packageName)
                    }
                    return@Runnable
                }
            } else if (fg != packageName) {
                return@Runnable
            }
            if (InterceptOverlayManager.isShowing && InterceptOverlayManager.currentPackage != packageName) {
                return@Runnable
            }
            if (packageName.startsWith("zenith-web:")) {
                saveWebsiteSessionUsage(packageName)
            }
            allowedApps.remove(packageName)
            val s = SharedMonitoringState.allShieldsCache[packageName]
            if (s != null && isPaused(s)) {
                sessionUsageOverlayManager.hideHUD(packageName, invokeOnSessionEnd = false)
                return@Runnable
            }
            val mindful = if (SharedMonitoringState.isMindfulGatewayExcluded(packageName)) {
                null
            } else {
                mindfulGatewayStates[packageName]
            }
            val shield = s ?: mindful
            if (shield == null) {
                sessionUsageOverlayManager.hideHUD(packageName, invokeOnSessionEnd = false)
                return@Runnable
            }
            sessionUsageOverlayManager.hideHUD(packageName, invokeOnSessionEnd = false)
            if (shield.isAutoQuitEnabled) {
                goToHomeScreen()
            } else {
                showShieldOverlay(
                    targetPackageName = packageName,
                    shield = shield,
                    isMindfulGateway = mindful != null,
                    delayDurationSeconds = 0,
                    totalUsageToday = getTotalUsageToday(packageName),
                    totalGlobalUsageToday = getTotalGlobalUsageToday(),
                    updateShieldCache = {},
                    getTotalUsageTodayFn = {
                        if (shield.type == FocusType.GOAL && SharedMonitoringState.notifiedGoals.contains(packageName)) {
                            Long.MAX_VALUE
                        } else {
                            getTotalUsageToday(packageName)
                        }
                    }
                )
            }
        }
    }

    fun pauseBrowserSession(browserPackage: String) {
        val endTime = allowedApps[browserPackage]
        if (endTime != null && System.currentTimeMillis() < endTime) {
            pausedBrowserSessions[browserPackage] = endTime - System.currentTimeMillis()
            allowedSessionHandlers[browserPackage]?.let { mainHandler.removeCallbacks(it) }
            allowedSessionHandlers.remove(browserPackage)
            allowedApps.remove(browserPackage)
            scope.launch(Dispatchers.Main) {
                sessionUsageOverlayManager.pauseSessionTimer(browserPackage)
            }
        }
    }

    private fun resumeBrowserSession(browserPackage: String): Boolean {
        val remaining = pausedBrowserSessions.remove(browserPackage) ?: return false
        if (remaining <= 0) return false
        val savedEndTime = System.currentTimeMillis() + remaining
        allowedApps[browserPackage] = savedEndTime
        postSessionTimer(browserPackage, savedEndTime, remaining)
        scope.launch(Dispatchers.Main) {
            if (sessionUsageOverlayManager.hasActiveSession(browserPackage)) {
                sessionUsageOverlayManager.resumeSessionTimer(browserPackage)
            } else {
                val prefs = SharedMonitoringState.currentPreferences
                if (prefs?.sessionUsageOverlayEnabled == true) {
                    sessionUsageOverlayManager.showHUD(
                        browserPackage,
                        (remaining / 60000L).toInt().coerceAtLeast(1),
                        prefs.sessionUsageOverlaySize,
                        prefs.sessionUsageOverlayOpacity,
                        onSessionEnd = {
                            allowedApps.remove(browserPackage)
                            recheckShield(browserPackage)
                        }
                    )
                }
            }
        }
        return true
    }

    fun endWebsiteSession(websitePkg: String, resumeBrowser: Boolean = true) {
        if (!websitePkg.startsWith("zenith-web:")) return
        websiteDismissHandlers.remove(websitePkg)?.let { mainHandler.removeCallbacks(it) }
        pausedWebsiteSessions.remove(websitePkg)
        saveWebsiteSessionUsage(websitePkg)
        allowedSessionHandlers[websitePkg]?.let { mainHandler.removeCallbacks(it) }
        allowedSessionHandlers.remove(websitePkg)
        allowedApps.remove(websitePkg)
        scope.launch(Dispatchers.Main) {
            sessionUsageOverlayManager.hideHUD(websitePkg)
        }
        if (resumeBrowser) {
            restoreBrowserFromWebsite()
        }
    }

    fun scheduleWebsiteSessionDismiss(websitePkg: String) {
        if (!websitePkg.startsWith("zenith-web:")) return
        val allowedUntil = allowedApps[websitePkg] ?: run {
            if (SharedMonitoringState.currentPreferences?.websiteAutoTrackingEnabled == true) {
                saveWebsiteSessionUsage(websitePkg)
            }
            return
        }
        if (System.currentTimeMillis() >= allowedUntil) return
        if (websiteDismissHandlers.containsKey(websitePkg)) return

        pausedWebsiteSessions[websitePkg] = allowedUntil - System.currentTimeMillis()
        saveWebsiteSessionUsage(websitePkg)
        allowedSessionHandlers[websitePkg]?.let { mainHandler.removeCallbacks(it) }
        allowedSessionHandlers.remove(websitePkg)
        mainHandler.post {
            sessionUsageOverlayManager.pauseSessionTimer(websitePkg)
        }

        val runnable = Runnable {
            websiteDismissHandlers.remove(websitePkg)
            endWebsiteSession(websitePkg, resumeBrowser = true)
        }
        websiteDismissHandlers[websitePkg] = runnable
        mainHandler.postDelayed(runnable, WEBSITE_DISMISS_GRACE_MS)
    }

    fun pauseWebsiteSession(websitePkg: String) {
        if (!websitePkg.startsWith("zenith-web:")) return
        val allowedUntil = allowedApps[websitePkg] ?: run {
            if (SharedMonitoringState.currentPreferences?.websiteAutoTrackingEnabled == true) {
                saveWebsiteSessionUsage(websitePkg)
            }
            return
        }
        if (System.currentTimeMillis() >= allowedUntil) return

        websiteDismissHandlers.remove(websitePkg)?.let { mainHandler.removeCallbacks(it) }
        pausedWebsiteSessions[websitePkg] = allowedUntil - System.currentTimeMillis()
        saveWebsiteSessionUsage(websitePkg)
        allowedSessionHandlers[websitePkg]?.let { mainHandler.removeCallbacks(it) }
        allowedSessionHandlers.remove(websitePkg)
        mainHandler.post {
            sessionUsageOverlayManager.pauseSessionTimer(websitePkg)
        }
    }

    fun cancelWebsiteSessionDismiss(websitePkg: String) {
        if (!websitePkg.startsWith("zenith-web:")) return
        val runnable = websiteDismissHandlers.remove(websitePkg)
        if (runnable != null) {
            mainHandler.removeCallbacks(runnable)
        }
        val remaining = pausedWebsiteSessions.remove(websitePkg) ?: return
        if (remaining > 0) {
            WebsiteStateHolder.recordWebsiteSessionStart(websitePkg)
            val endTime = System.currentTimeMillis() + remaining
            allowedApps[websitePkg] = endTime
            postSessionTimer(websitePkg, endTime, remaining)
            mainHandler.post {
                sessionUsageOverlayManager.resumeSessionTimer(websitePkg)
                sessionUsageOverlayManager.updateForegroundApp(websitePkg)
            }
        }
    }

    fun saveWebsiteSessionUsage(websitePkg: String): Long {
        val startTime = WebsiteStateHolder.consumeWebsiteSessionStart(websitePkg) ?: return 0L
        val now = System.currentTimeMillis()
        val elapsed = now - startTime
        if (elapsed <= 1000) return 0L

        val domain = websitePkg.removePrefix("zenith-web:")
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now))

        scope.launch {
            try {
                val existing = shieldRepository.getWebsiteUsage(date, domain)
                shieldRepository.insertWebsiteUsage(
                    WebsiteUsageEntity(
                        date = date,
                        domain = domain,
                        usageTimeMillis = (existing?.usageTimeMillis ?: 0L) + elapsed,
                        lastUpdated = now
                    )
                )

                val cal = Calendar.getInstance()
                cal.timeInMillis = startTime
                var currentHour = cal.get(Calendar.HOUR_OF_DAY)
                var currentHourStart = cal.timeInMillis
                val startCal = Calendar.getInstance().apply { timeInMillis = startTime }
                val startDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(startTime))
                var currentDate = startDate
                var remaining = elapsed

                val hourlyEntities = mutableListOf<HourlyUsageEntity>()
                var allExistingHourlies: List<HourlyUsageEntity>? = null

                while (remaining > 0) {
                    val nextHour = currentHour + 1
                    val nextHourCal = Calendar.getInstance().apply {
                        timeInMillis = currentHourStart
                        set(Calendar.HOUR_OF_DAY, nextHour % 24)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        if (nextHour >= 24) add(Calendar.DAY_OF_YEAR, 1)
                    }
                    val nextHourStart = nextHourCal.timeInMillis
                    val nextDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(nextHourCal.time)

                    val periodEnd = nextHourStart.coerceAtMost(now)
                    val timeInThisHour = periodEnd - currentHourStart

                    if (timeInThisHour > 0) {
                        if (allExistingHourlies == null || currentDate != date) {
                            allExistingHourlies = shieldRepository.getHourlyUsageForDateSync(currentDate)
                        }
                        val existingEntry = allExistingHourlies.find {
                            it.hour == currentHour && it.packageName == websitePkg
                        }
                        hourlyEntities.add(
                            HourlyUsageEntity(
                                date = currentDate,
                                hour = currentHour,
                                packageName = websitePkg,
                                usageTimeMillis = (existingEntry?.usageTimeMillis ?: 0L) + timeInThisHour,
                                lastUpdated = now
                            )
                        )
                    }

                    remaining -= timeInThisHour
                    currentHourStart = periodEnd
                    currentHour = nextHour % 24
                    currentDate = if (nextHour >= 24) nextDate else currentDate
                }

                if (hourlyEntities.isNotEmpty()) {
                    shieldRepository.insertHourlyUsage(hourlyEntities)
                }
            } catch (e: Exception) {
            }
        }

        return elapsed
    }

    private fun handleCloseApp(
        targetPackageName: String,
        updateShieldCache: (ShieldEntity?) -> Unit,
    ) {
        val now = System.currentTimeMillis()
        InterceptOverlayManager.lastKickTime = now
        InterceptOverlayManager.lastKickedPackage = targetPackageName
        InterceptOverlayManager.lastClosedPackage = targetPackageName
        InterceptOverlayManager.lastClosedTime = now
        OverlayLogBuffer.d("OverlayAct", "handleCloseApp: $targetPackageName")

        scope.launch {
            val s = shieldRepository.getShieldByPackageName(targetPackageName)
                ?: SharedMonitoringState.allShieldsCache[targetPackageName]
            if (s != null && s.isDelayAppEnabled) {
                val updated = s.copy(lastDelayStartTimestamp = 0L, lastSessionEndTimestamp = 0L)
                shieldRepository.updateShield(updated)
                publishShieldUpdate(updated, updateShieldCache)
            }
        }
        if (WebsiteRepository.isWebsitePackageName(targetPackageName)) {
            quitWebsite()
        } else {
            goToHomeScreen()
        }
    }

    fun showScheduleOverlay(
        packageName: String,
        schedule: ScheduleEntity,
        totalGlobalUsageToday: Long,
        updateShieldCache: (ShieldEntity?) -> Unit,
        recheckSchedules: (String) -> Unit = {},
        onAllowUseExtra: ((minutes: Int) -> Unit)? = null,
    ) {
        val screenActive = AppStateHolder.isScreenOn.value || (isInteractiveCheck?.invoke() == true)
        if (!screenActive) {
            return
        }
        scope.launch(Dispatchers.Main) {
            val appName = getAppName(packageName)

            overlayManager.showScheduleOverlay(
                packageName = packageName,
                appName = appName,
                schedule = schedule,
                totalGlobalUsageToday = totalGlobalUsageToday,
                onAllowUse = { minutes, isEmergency ->
                    if (isEmergency) {
                        onAllowUseExtra?.invoke(minutes)
                        val currentTime = System.currentTimeMillis()
                        allowedApps[packageName] = currentTime + (minutes * 60 * 1000L)

                        scope.launch {
                            val currentSchedule = shieldRepository.getScheduleById(schedule.id) ?: return@launch
                            shieldRepository.updateSchedule(currentSchedule.copy(
                                emergencyUseCount = (currentSchedule.emergencyUseCount - 1).coerceAtLeast(0)
                            ))

                            val currentPrefs = SharedMonitoringState.currentPreferences ?: return@launch
                            if (currentPrefs.sessionUsageOverlayEnabled) {
                                scope.launch(Dispatchers.Main) {
                                    sessionUsageOverlayManager.showHUD(
                                        packageName,
                                        minutes,
                                        currentPrefs.sessionUsageOverlaySize,
                                        currentPrefs.sessionUsageOverlayOpacity,
                                        onSessionEnd = {
                                            allowedApps.remove(packageName)
                                            scope.launch {
                                                checkSchedules(packageName, updateShieldCache, recheckSchedules)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                },
                onCloseApp = {
                    val now = System.currentTimeMillis()
                    InterceptOverlayManager.lastKickTime = now
                    InterceptOverlayManager.lastKickedPackage = packageName
                    InterceptOverlayManager.lastClosedPackage = packageName
                    InterceptOverlayManager.lastClosedTime = now
                    if (WebsiteRepository.isWebsitePackageName(packageName)) {
                        quitWebsite()
                    } else {
                        goToHomeScreen()
                    }
                }
            )
        }
    }

    fun showBedtimeOverlay(packageName: String) {
        val screenActive = AppStateHolder.isScreenOn.value || (isInteractiveCheck?.invoke() == true)
        if (!screenActive) {
            return
        }
        scope.launch(Dispatchers.Main) {
            val appName = getAppName(packageName)

            overlayManager.showBedtimeOverlay(
                packageName = packageName,
                appName = appName,
                onCloseApp = {
                    val now = System.currentTimeMillis()
                    InterceptOverlayManager.lastKickTime = now
                    InterceptOverlayManager.lastKickedPackage = packageName
                    InterceptOverlayManager.lastClosedPackage = packageName
                    InterceptOverlayManager.lastClosedTime = now
                    if (WebsiteRepository.isWebsitePackageName(packageName)) {
                        quitWebsite()
                    } else {
                        goToHomeScreen()
                    }
                }
            )
        }
    }

    fun showWindDownOverlay(
        packageName: String,
        sessionUsed: Boolean,
        recheckSchedules: (String) -> Unit,
        onAllowUseExtra: ((minutes: Int) -> Unit)? = null,
    ) {
        val screenActive = AppStateHolder.isScreenOn.value || (isInteractiveCheck?.invoke() == true)
        if (!screenActive) {
            return
        }
        scope.launch(Dispatchers.Main) {
            val appName = getAppName(packageName)

            overlayManager.showWindDownOverlay(
                packageName = packageName,
                appName = appName,
                sessionUsed = sessionUsed,
                onAllowUse = { minutes ->
                    val currentTime = System.currentTimeMillis()
                    onAllowUseExtra?.invoke(minutes)
                    allowedApps[packageName] = currentTime + (minutes * 60 * 1000L)
                    SharedMonitoringState.windDownUsedPackages[packageName] = true

                    val currentPrefs = SharedMonitoringState.currentPreferences ?: return@showWindDownOverlay
                    if (currentPrefs.sessionUsageOverlayEnabled) {
                        scope.launch(Dispatchers.Main) {
                            sessionUsageOverlayManager.showHUD(
                                packageName,
                                minutes,
                                currentPrefs.sessionUsageOverlaySize,
                                currentPrefs.sessionUsageOverlayOpacity,
                                onSessionEnd = {
                                    allowedApps.remove(packageName)
                                    recheckSchedules(packageName)
                                }
                            )
                        }
                    }
                },
                onCloseApp = {
                    val now = System.currentTimeMillis()
                    InterceptOverlayManager.lastKickTime = now
                    InterceptOverlayManager.lastKickedPackage = packageName
                    InterceptOverlayManager.lastClosedPackage = packageName
                    InterceptOverlayManager.lastClosedTime = now
                    if (WebsiteRepository.isWebsitePackageName(packageName)) {
                        quitWebsite()
                    } else {
                        goToHomeScreen()
                    }
                }
            )
        }
    }

    fun shouldBypassBlocking(packageName: String): Boolean {
        if (SharedMonitoringState.isPrivatePackage(packageName)) return true
        if (SharedMonitoringState.isZenithAlarmRinging || AlarmOverlayActivity.isShowing) return true
        if (SharedMonitoringState.isAlarmPackage(packageName)) return true

        if (SharedMonitoringState.isPomodoroActive && !SharedMonitoringState.isPomodoroRelaxedMode) {
            val strictLockActive = SharedMonitoringState.isPomodoroStrictLockMode &&
                !SharedMonitoringState.isPomodoroBreakActive &&
                !SharedMonitoringState.isPomodoroPaused
            if (packageName in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES) return true
            if (isKeyboardApp(packageName)) return true
            if (packageName.contains("dialer", ignoreCase = true) ||
                packageName.contains("telecom", ignoreCase = true) ||
                packageName.contains("incallui", ignoreCase = true)) return true
            if (strictLockActive) {
                if (packageName == contextPkg && SharedMonitoringState.strictLockAllowZenith) return true
                if (packageName in SharedMonitoringState.pomodoroAllowedPackages) {
                    val hasShieldOrGateway = SharedMonitoringState.allShieldsCache.containsKey(packageName) ||
                        SharedMonitoringState.currentPreferences?.mindfulGatewayEnabled == true
                    return !hasShieldOrGateway
                }
                return false
            }
            if (packageName == contextPkg) return true
            if (SharedMonitoringState.isBlockingExempt(packageName)) return true
            if (SharedMonitoringState.launcherPackages.contains(packageName) ||
                SharedMonitoringState.defaultLauncherPackage == packageName ||
                packageName.contains("launcher", ignoreCase = true) ||
                packageName.contains("home", ignoreCase = true)) return true
            if (WebsiteRepository.findMatchingWebsitePackage(packageName, SharedMonitoringState.restrictedPackages) != null) return false
            if (SharedMonitoringState.isBlacklistMode) return false
            if (SharedMonitoringState.isPomodoroPaused) {
                if (packageName in SharedMonitoringState.pomodoroAllowedPackages) return true
                val isSystem = SharedMonitoringState.systemAppCache.getOrPut(packageName) {
                    try {
                        val appInfo = packageManager.getApplicationInfo(packageName, 0)
                        (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                    } catch (_: Exception) { false }
                }
                return isSystem
            }
            if (packageName in SharedMonitoringState.pomodoroAllowedPackages) {
                if (!SharedMonitoringState.isPomodoroBreakActive && SharedMonitoringState.pomodoroBlockAllowedApps) return false
                return true
            }
            if (SharedMonitoringState.isPomodoroBreakActive) return false
            val isSystem = SharedMonitoringState.systemAppCache.getOrPut(packageName) {
                try {
                    val appInfo = packageManager.getApplicationInfo(packageName, 0)
                    (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                } catch (_: Exception) { false }
            }
            return if (isSystem) {
                packageName !in SharedMonitoringState.restrictedPackages
            } else false
        }

        if (SharedMonitoringState.isBedtimeStrictLockMode &&
            packageName !in SharedMonitoringState.bedtimeWhitelistedPackages) {
            if (packageName == contextPkg) return true
            if (packageName in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES) return true
            if (isKeyboardApp(packageName)) return true
            if (packageName.contains("settings", ignoreCase = true) ||
                packageName.contains("dialer", ignoreCase = true) ||
                packageName.contains("telecom", ignoreCase = true) ||
                packageName.contains("incallui", ignoreCase = true)) return true
            val isLauncher = SharedMonitoringState.launcherPackages.contains(packageName) ||
                SharedMonitoringState.defaultLauncherPackage == packageName ||
                packageName.contains("launcher", ignoreCase = true) ||
                packageName.contains("home", ignoreCase = true)
            if (isLauncher) return false
            val isSystem = SharedMonitoringState.systemAppCache.getOrPut(packageName) {
                try {
                    val appInfo = packageManager.getApplicationInfo(packageName, 0)
                    (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                } catch (_: Exception) { false }
            }
            if (isSystem &&
                packageName !in SharedMonitoringState.BLOCKABLE_SYSTEM_APPS &&
                packageName !in SharedMonitoringState.restrictedPackages) {
                return true
            }
            return false
        }

        if (packageName == contextPkg) return true

        if (SharedMonitoringState.isGracePeriodActive) return true

        if (SharedMonitoringState.isFinancialApp(packageName)) return true

        val prefs = SharedMonitoringState.currentPreferences
        val isBedtimeOrWindDown = SharedMonitoringState.isBedtimeActive || (SharedMonitoringState.isWindDownActive && prefs?.bedtimeWindDownEnabled == true)

        if (SharedMonitoringState.isBlockingExempt(packageName)) return true
        if (isKeyboardApp(packageName)) return true

        if (packageName in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES) return true

        if (SharedMonitoringState.launcherPackages.contains(packageName) ||
            SharedMonitoringState.defaultLauncherPackage == packageName ||
            packageName.contains("launcher", ignoreCase = true) ||
            packageName.contains("home", ignoreCase = true)) return true

        if (WebsiteRepository.findMatchingWebsitePackage(packageName, SharedMonitoringState.restrictedPackages) != null) return false

        if (SharedMonitoringState.isBlacklistMode) return false

        val isSystem = SharedMonitoringState.systemAppCache.getOrPut(packageName) {
            try {
                val appInfo = packageManager.getApplicationInfo(packageName, 0)
                (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            } catch (_: Exception) { false }
        }

        return if (isSystem) {
            if (packageName.contains("car.mode", ignoreCase = true)) true
            else if (isBedtimeOrWindDown) packageName !in SharedMonitoringState.restrictedPackages
            else !(packageName in SharedMonitoringState.restrictedPackages || SharedMonitoringState.hasGlobalAllowSchedule)
        } else false
    }

    private fun showPomodoroPuzzle(packageName: String, isBlocked: Boolean = false) {
        if (!AppStateHolder.isScreenOn.value) return
        scope.launch(Dispatchers.Main) {
            val shield = SharedMonitoringState.allShieldsCache[packageName]
            val now = System.currentTimeMillis()
            val cooldownUntil = SharedMonitoringState.pomodoroNextBreakAllowedTimestamp
                .takeIf { it > 0L }
                ?: SharedMonitoringState.currentPreferences?.pomodoroNextBreakAllowedTimestamp
                ?: 0L
            val inCooldown = shield == null && !isBlocked &&
                cooldownUntil > 0L &&
                now < cooldownUntil

            val afterType = when {
                isBlocked || inCooldown -> PomodoroAfterType.BLOCKED
                shield == null -> PomodoroAfterType.BREAK_STARTED
                shield.type == FocusType.GOAL -> PomodoroAfterType.GOAL
                else -> PomodoroAfterType.SHIELD
            }

            val appName = getAppName(packageName)
            val totalUsageToday = getTotalUsageToday(packageName)
            val totalGlobalUsageToday = getTotalGlobalUsageToday()

            val startBreak: () -> Unit = {
                val prefs = SharedMonitoringState.currentPreferences
                if (preferencesRepository != null && prefs != null) {
                    val isCountUp = prefs.pomodoroTimerMode == com.etrisad.zenith.data.preferences.PomodoroTimerMode.COUNT_UP
                    val unlockStart = System.currentTimeMillis()
                    val breakDurationMillis = if (isCountUp) {
                        com.etrisad.zenith.util.PomodoroCountUp.PUZZLE_UNLOCK_MILLIS
                    } else {
                        prefs.pomodoroBreakDurationMinutes.coerceAtLeast(1) * 60_000L
                    }
                    val breakEnd = unlockStart + breakDurationMillis
                    val cooldownUntil = breakEnd + (SharedMonitoringState.POMODORO_BREAK_COOLDOWN_MINUTES * 60 * 1000L)
                    scope.launch {
                        if (isCountUp) {
                            val elapsedBeforeUnlock = prefs.computeCountUpElapsedMillis(now = unlockStart, isPaused = false)
                            val newStartTs = (breakEnd - elapsedBeforeUnlock).coerceAtLeast(1L)
                            preferencesRepository.setPomodoroSessionStartTimestamp(newStartTs)
                            preferencesRepository.setPomodoroPausedElapsedMillis(elapsedBeforeUnlock)
                            SharedMonitoringState.pomodoroSessionStartTimestamp = newStartTs
                            SharedMonitoringState.pomodoroPausedElapsedMillis = elapsedBeforeUnlock
                        }
                        preferencesRepository.setPomodoroBreakEndTimestamp(breakEnd)
                        preferencesRepository.setPomodoroNextBreakAllowedTimestamp(cooldownUntil)
                        SharedMonitoringState.isPomodoroBreakActive = true
                        SharedMonitoringState.pomodoroNextBreakAllowedTimestamp = cooldownUntil
                    }
                }
            }

            overlayManager.showPomodoroPuzzleOverlay(
                packageName = packageName,
                appName = appName,
                afterContentType = afterType,
                skipPuzzle = isBlocked || inCooldown,
                shield = shield,
                totalUsageToday = totalUsageToday,
                totalGlobalUsageToday = totalGlobalUsageToday,
                onAllowUse = { minutes, _ ->
                    if (!isBlocked) {
                        startBreak()
                        val endTime = System.currentTimeMillis() + (minutes * 60 * 1000L)
                        allowedApps[packageName] = endTime
                    }
                },
                onGoalDismiss = {
                    if (!isBlocked) {
                        startBreak()
                        if (shield != null) {
                            val goalEnd = System.currentTimeMillis() + (shield.timeLimitMinutes * 60 * 1000L)
                            allowedApps[packageName] = goalEnd
                        }
                    }
                },
                onComplete = {
                    if (!isBlocked) {
                        startBreak()
                    }
                },
                onCloseApp = {
                    val now = System.currentTimeMillis()
                    InterceptOverlayManager.lastKickTime = now
                    InterceptOverlayManager.lastKickedPackage = packageName
                    InterceptOverlayManager.lastClosedPackage = packageName
                    InterceptOverlayManager.lastClosedTime = now
                    if (WebsiteRepository.isWebsitePackageName(packageName)) quitWebsite()
                    else goToHomeScreen()
                }
            )
        }
    }

    fun checkSchedules(
        packageName: String,
        updateShieldCache: (ShieldEntity?) -> Unit,
        recheckSchedules: (String) -> Unit,
    ): Boolean {
        if (SharedMonitoringState.isZenithAlarmRinging || AlarmOverlayActivity.isShowing) return false
        if (shouldBypassBlocking(packageName)) return false

        if (SharedMonitoringState.isPomodoroActive && !SharedMonitoringState.isPomodoroRelaxedMode) {
            val strictLockActive = SharedMonitoringState.isPomodoroStrictLockMode &&
                !SharedMonitoringState.isPomodoroBreakActive &&
                !SharedMonitoringState.isPomodoroPaused
            if (strictLockActive && packageName !in SharedMonitoringState.pomodoroAllowedPackages) {
                val endTs = SharedMonitoringState.pomodoroSessionEndTimestamp
                val startTs = SharedMonitoringState.pomodoroSessionStartTimestamp
                val isCountUp = SharedMonitoringState.isPomodoroCountUp
                if ((isCountUp && startTs > 0L) || (!isCountUp && endTs > System.currentTimeMillis())) {
                    scope.launch(Dispatchers.Main) {
                        overlayManager.showStrictPhoneLockOverlay(
                            packageName = packageName,
                            sessionEndTimestamp = endTs,
                            allowedPackages = SharedMonitoringState.pomodoroAllowedPackages,
                            isCountUp = isCountUp,
                            sessionStartTimestamp = startTs,
                            onLaunchAllowedApp = {},
                            onTimerFinished = {}
                        )
                    }
                    return true
                }
            }
            if (packageName !in SharedMonitoringState.pomodoroAllowedPackages) {
                showPomodoroPuzzle(packageName, isBlocked = true)
                return true
            }
            if (!strictLockActive && !SharedMonitoringState.isPomodoroBreakActive && SharedMonitoringState.pomodoroBlockAllowedApps) {
                showPomodoroPuzzle(packageName)
                return true
            }
            return false
        }

        if (SharedMonitoringState.isGracePeriodActive) return false

        val prefs = SharedMonitoringState.currentPreferences ?: return false

        if (prefs.blockAppsOnTargetReached && prefs.screenTimeTargetMinutes > 0 &&
            packageName !in SharedMonitoringState.excludedFromTrackingPackages &&
            !SharedMonitoringState.isPrivatePackage(packageName) &&
            !SharedMonitoringState.isBlockingExempt(packageName)
        ) {
            val targetMs = prefs.screenTimeTargetMinutes * 60_000L
            val totalGlobalUsageToday = getTotalGlobalUsageToday()
            if (totalGlobalUsageToday >= targetMs) {
                val dailyLimitSchedule = ScheduleEntity(
                    id = -999L,
                    name = "Daily Screen Time Limit",
                    packageNames = listOf(packageName),
                    startTime = "00:00",
                    endTime = "23:59",
                    mode = ScheduleMode.BLOCK,
                    isActive = true,
                    emergencyUseCount = 0,
                    maxEmergencyUses = 0
                )
                showScheduleOverlay(packageName, dailyLimitSchedule, totalGlobalUsageToday, updateShieldCache, recheckSchedules)
                return true
            }
        }

        if (SharedMonitoringState.isBedtimeActive && SharedMonitoringState.isBedtimeStrictLockMode) {
            val isAllowedBrowserWebsite = WebsiteRepository.isWebsitePackageName(packageName) &&
                WebsiteStateHolder.lastBrowserPackage in SharedMonitoringState.bedtimeWhitelistedPackages
            val currentFg = AppStateHolder.foregroundApp.value
            val isFgAllowed = currentFg != null &&
                (currentFg in SharedMonitoringState.bedtimeWhitelistedPackages || currentFg == contextPkg)
            if (packageName !in SharedMonitoringState.bedtimeWhitelistedPackages &&
                !isAllowedBrowserWebsite &&
                !isFgAllowed) {
                scope.launch(Dispatchers.Main) {
                    overlayManager.showBedtimeStrictLockOverlay(
                        packageName = packageName,
                        allowedPackages = SharedMonitoringState.bedtimeWhitelistedPackages,
                        onLaunchAllowedApp = {},
                        onBedtimeFinished = {}
                    )
                }
                return true
            }
        }

        val nowForAllow = System.currentTimeMillis()
        val exactAllowedUntil = allowedApps[packageName] ?: 0L
        if (nowForAllow < exactAllowedUntil) return false
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            val matchedAllowedKey = WebsiteRepository.findMatchingWebsitePackage(packageName, allowedApps.keys)
            if (matchedAllowedKey != null && nowForAllow < (allowedApps[matchedAllowedKey] ?: 0L)) {
                return false
            }
        }

        if (SharedMonitoringState.isBedtimeActive && !SharedMonitoringState.isBedtimeStrictLockMode) {
            if (packageName !in SharedMonitoringState.bedtimeWhitelistedPackages) {
                showBedtimeOverlay(packageName)
                return true
            }
        }

        if (SharedMonitoringState.isWindDownActive && prefs.bedtimeWindDownEnabled) {
            if (packageName !in SharedMonitoringState.bedtimeWhitelistedPackages) {
                val sessionUsed = SharedMonitoringState.windDownUsedPackages[packageName] ?: false
                showWindDownOverlay(packageName, sessionUsed, recheckSchedules)
                return true
            }
        }

        val schedules = SharedMonitoringState.parsedSchedulesCache
        if (schedules.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val currentDayOfWeek = synchronized(reusableCalendar) {
                reusableCalendar.timeInMillis = now
                reusableCalendar.get(Calendar.DAY_OF_WEEK)
            }
            val currentTotalMinutes = synchronized(reusableCalendar) {
                reusableCalendar.timeInMillis = now
                reusableCalendar.get(Calendar.HOUR_OF_DAY) * 60 + reusableCalendar.get(Calendar.MINUTE)
            }

            for (ps in schedules) {
                if (currentDayOfWeek !in ps.activeDays) continue

                val isInInterval = if (ps.startMinutes <= ps.endMinutes) {
                    currentTotalMinutes in ps.startMinutes until ps.endMinutes
                } else {
                    currentTotalMinutes >= ps.startMinutes || currentTotalMinutes < ps.endMinutes
                }

                val originalSchedule = SharedMonitoringState.activeSchedules.find { it.id == ps.id }
                val linkedGoalPkg = originalSchedule?.linkedGoalPackageName
                val isGoalStillLinked = linkedGoalPkg != null &&
                    SharedMonitoringState.allShieldsCache[linkedGoalPkg]?.type == FocusType.GOAL
                val isExtendedGoalLock = !isInInterval && isGoalStillLinked &&
                    DateTimeUtils.isPastScheduleEnd(ps.startMinutes, ps.endMinutes, currentTotalMinutes)

                if (!isInInterval && !isExtendedGoalLock) continue
                if (originalSchedule == null) return false
                if (!shouldFireSchedule(originalSchedule)) continue
                when (ps.mode) {
                    ScheduleMode.BLOCK -> {
                        val matchedPkg = WebsiteRepository.findMatchingWebsitePackage(packageName, ps.packageNames)
                        if (matchedPkg != null) {
                            val totalGlobalUsageToday = getTotalGlobalUsageToday()
                            showScheduleOverlay(matchedPkg, originalSchedule, totalGlobalUsageToday, updateShieldCache, recheckSchedules)
                            return true
                        }
                    }
                    ScheduleMode.ALLOW -> {
                        val isAllowedBySchedule = WebsiteRepository.findMatchingWebsitePackage(packageName, ps.packageNames) != null
                        if (!isAllowedBySchedule) {
                            val totalGlobalUsageToday = getTotalGlobalUsageToday()
                            showScheduleOverlay(packageName, originalSchedule, totalGlobalUsageToday, updateShieldCache, recheckSchedules)
                            return true
                        }
                    }
                }
            }
        }
        return false
    }
    private fun shouldFireSchedule(schedule: ScheduleEntity): Boolean {
        val goalPkg = schedule.linkedGoalPackageName ?: return true
        val goal = SharedMonitoringState.allShieldsCache[goalPkg]
            ?.takeIf { it.type == FocusType.GOAL } ?: return true
        val target = goal.timeLimitMinutes * 60000L
        if (target <= 0L) return true
        if (SharedMonitoringState.notifiedGoals.contains(goalPkg)) return false
        val usage = getTotalUsageToday(goalPkg)
        return usage < target
    }
}
