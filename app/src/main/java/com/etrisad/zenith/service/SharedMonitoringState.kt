package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.PerformanceConfig
import com.etrisad.zenith.data.preferences.PerformanceLevel
import com.etrisad.zenith.data.preferences.ScreenTimeEngineMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.service.earlykick.EarlyKickManager
import com.etrisad.zenith.util.DateTimeUtils
import java.util.concurrent.ConcurrentHashMap

class ParsedSchedule(
    val id: Long,
    val startMinutes: Int,
    val endMinutes: Int,
    val mode: ScheduleMode,
    val packageNames: Set<String>,
    val activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
)

object SharedMonitoringState {
    @Volatile var allShieldsCache = emptyMap<String, ShieldEntity>()
    @Volatile var goalShieldsCache = listOf<ShieldEntity>()
    @Volatile var parsedSchedulesCache = listOf<ParsedSchedule>()
    @Volatile var currentPreferences: UserPreferences? = null
    @Volatile var appContext: android.content.Context? = null
    @Volatile var screenTimeEngineMode: ScreenTimeEngineMode = ScreenTimeEngineMode.STANDARD
    @Volatile var experimentalRawEventCacheEnabled: Boolean = false
    @Volatile var whitelistedPackages = emptySet<String>()
    @Volatile var blacklistedPackages = emptySet<String>()
    @Volatile var blockingMode = BlockingMode.WHITELIST
    @Volatile var bedtimeWhitelistedPackages = emptySet<String>()
    @Volatile var mindfulGatewayExcludedPackages = emptySet<String>()
    @Volatile var excludedFromTrackingPackages = emptySet<String>()
    @Volatile var privatePackages = emptySet<String>()
    @Volatile var accessibilityLimitedMode = true
    @Volatile var notificationInterceptionEnabled = false
    @Volatile var notificationExcludedPackages = emptySet<String>()
    @Volatile var storeInterceptedNotificationContent = false
    @Volatile var restrictedPackages = emptySet<String>()
    @Volatile var targetedPackages = emptySet<String>()
    @Volatile var hasGlobalAllowSchedule = false
    @Volatile var launcherAppsCache = emptySet<String>()
    @Volatile var launcherPackages = emptySet<String>()
    @Volatile var defaultLauncherPackage: String? = null
    @Volatile var lastLauncherAppsRefreshTime = 0L
    @Volatile var cachedBedtimeStartMinutes = -1
    @Volatile var cachedBedtimeEndMinutes = -1
    @Volatile var cachedGracePeriodStartMinutes = -1
    @Volatile var cachedGracePeriodEndMinutes = -1
    @Volatile var isGracePeriodActive = false
    @Volatile var isBedtimeActive = false
    @Volatile var isWindDownActive = false
    @Volatile var isBedtimeBlockingActive = false
    @Volatile var isBedtimeStrictLockMode = false
    @Volatile var bedtimeStrictLockAllowZenith = false
    @Volatile var isDeviceCharging = false
    @Volatile var isZenithAlarmRinging = false
    @Volatile var isDeviceFaceDown = false
    @Volatile var bedtimeFaceDownRestMillis: Long = 0L
    @Volatile var bedtimeFaceDownSessionKey: String = ""
    @Volatile var bedtimeFaceDownLastTickMs: Long = 0L
    @Volatile var isPomodoroActive = false
    @Volatile var isPomodoroBlockingActive = false
    @Volatile var isPomodoroRelaxedMode = false
    @Volatile var isPomodoroStrictLockMode = false
    @Volatile var isPomodoroFaceDownOnly = false
    @Volatile var isPomodoroPausedByFaceDown = false
    @Volatile var pomodoroFaceDownGraceStartMs: Long = 0L
    @Volatile var strictLockAllowZenith = false
    @Volatile var isPomodoroCountUp = false
    @Volatile var pomodoroSessionEndTimestamp: Long = 0L
    @Volatile var pomodoroSessionStartTimestamp: Long = 0L
    @Volatile var pomodoroPausedElapsedMillis: Long = -1L
    @Volatile var isPomodoroBreakActive = false
    @Volatile var isPomodoroPaused = false
    @Volatile var pomodoroPauseTimestamp: Long = 0L
    @Volatile var pomodoroAllowedPackages = emptySet<String>()
    @Volatile var pomodoroBlockAllowedApps = true
    @Volatile var pomodoroNextBreakAllowedTimestamp: Long = 0L
    const val POMODORO_BREAK_COOLDOWN_MINUTES = 30
    @Volatile var lastBankingAppsCount = -1
    val windDownUsedPackages = ConcurrentHashMap<String, Boolean>()
    val systemAppCache = ConcurrentHashMap<String, Boolean>()
    val dailyUsageCache = ConcurrentHashMap<String, Long>()
    val notifiedGoals = ConcurrentHashMap.newKeySet<String>()
    val lastKnownPackageUsage = ConcurrentHashMap<String, Long>()
    @Volatile var activeSchedules = listOf<com.etrisad.zenith.data.local.entity.ScheduleEntity>()
    @Volatile var performanceLevel: PerformanceLevel = PerformanceLevel.BALANCED
    @Volatile var performanceConfig: PerformanceConfig = PerformanceConfig()

    val earlyKickManager = EarlyKickManager()

    @Volatile var disableTrackingAtUnusedHours: Boolean = false
    @Volatile var disableTrackingStartHour: Int = 2
    @Volatile var disableTrackingEndHour: Int = 4

    @Volatile var cachedDayStartHour = 0
    @Volatile var cachedDayStartMinute = 0
    private var cachedStartOfDayTime = 0L
    private var cachedStartOfDayValue = 0L
    @Volatile var lastDailyUsageFetchTime = 0L

    fun getStartOfDay(): Long {
        val now = System.currentTimeMillis()
        val cacheKey = cachedDayStartHour * 60 + cachedDayStartMinute
        val currentSlot = now / 60000
        if (currentSlot == cachedStartOfDayTime && cachedStartOfDayValue > 0) {
            return cachedStartOfDayValue
        }
        val result = DateTimeUtils.getDayStartTime(now, cachedDayStartHour, cachedDayStartMinute)
        cachedStartOfDayTime = currentSlot
        cachedStartOfDayValue = result
        return result
    }

    fun clearDailyCaches() {
        dailyUsageCache.clear()
        notifiedGoals.clear()
    }

    fun performPeriodicCleanup() {
        val now = System.currentTimeMillis()
        val startOfDay = getStartOfDay()
        windDownUsedPackages.entries.removeIf { it.value && now - startOfDay > 86400000L }
        if (dailyUsageCache.size > 100) dailyUsageCache.entries.removeIf { it.value <= 0L }
        if (systemAppCache.size > 200) systemAppCache.clear()
        if (notifiedGoals.size > 500) notifiedGoals.clear()
        if (lastKnownPackageUsage.size > 500) lastKnownPackageUsage.clear()
        if (windDownUsedPackages.size > 500) windDownUsedPackages.clear()
    }

    val CRITICAL_SYSTEM_PACKAGES = setOf(
        "android", "com.android.systemui", "com.android.settings", "com.android.phone",
        "com.android.server.telecom", "com.google.android.packageinstaller",
        "com.android.packageinstaller", "com.google.android.permissioncontroller",
        "com.samsung.android.systemui", "com.miui.systemui", "com.huawei.systemui",
        "com.oppo.systemui", "com.coloros.safecenter", "com.vivo.systemui",
        "com.oneplus.twspackage", "com.android.incallui"
    )

    val BLOCKABLE_SYSTEM_APPS = setOf(
        "com.google.android.youtube", "com.android.chrome",
        "com.google.android.apps.youtube.music", "com.android.vending"
    )

    val FINANCIAL_APPS = setOf(
        "pl.mbank", "pl.pkobp.iko", "pl.ing.bmo", "pl.pekao.bm",
        "pl.bzwbk.bm", "pl.millennium.czyngasie", "pl.aliorbank.aib",
        "pl.bnpparibas.bgzbnp", "pl.creditagricole.lmpl", "pl.bosbank.bbm",
        "pl.plusbank.mobile", "pl.nestbank.mobile", "pl.toyota.mobile",
        "com.google.android.apps.walletnfcrel"
    )

    val KNOWN_ALARM_PACKAGES = setOf(
        "com.google.android.deskclock",
        "com.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock",
        "com.coloros.alarmclock",
        "com.oppo.alarmclock",
        "com.vivo.alarmclock",
        "com.huawei.deskclock",
        "com.miui.clock",
        "com.asus.deskclock",
        "com.lge.clock",
        "com.htc.android.worldclock",
        "droom.sleepIfUCan",
        "com.urbandroid.sleep",
        "com.amdroidalarmclock.amdroid",
        "com.alarmclock.xtreme.free",
        "com.alarmclock.xtreme",
        "com.better.alarm"
    )

    fun isAlarmPackage(packageName: String): Boolean {
        if (packageName.isEmpty()) return false
        if (packageName in KNOWN_ALARM_PACKAGES) return true
        return packageName.contains("deskclock", ignoreCase = true) ||
            packageName.contains("alarmclock", ignoreCase = true) ||
            packageName.contains("clockpackage", ignoreCase = true) ||
            packageName.contains("alarm", ignoreCase = true) ||
            packageName.contains(".clock", ignoreCase = true)
    }

    fun isFinancialApp(packageName: String): Boolean =
        packageName in FINANCIAL_APPS
    fun isPrivatePackage(packageName: String): Boolean =
        packageName.isNotEmpty() && packageName in privatePackages

    val isBlacklistMode: Boolean
        get() = blockingMode == BlockingMode.BLACKLIST

    fun isBlacklisted(packageName: String): Boolean =
        isBlacklistMode && packageName.isNotEmpty() &&
            com.etrisad.zenith.data.website.WebsiteRepository.findMatchingWebsitePackage(packageName, blacklistedPackages) != null

    fun isBlockingExempt(packageName: String): Boolean = when (blockingMode) {
        BlockingMode.WHITELIST ->
            com.etrisad.zenith.data.website.WebsiteRepository.findMatchingWebsitePackage(packageName, whitelistedPackages) != null
        BlockingMode.BLACKLIST ->
            com.etrisad.zenith.data.website.WebsiteRepository.findMatchingWebsitePackage(packageName, blacklistedPackages) == null &&
                com.etrisad.zenith.data.website.WebsiteRepository.findMatchingWebsitePackage(packageName, targetedPackages) == null
    }

    fun isMindfulGatewayExcluded(packageName: String): Boolean =
        packageName.isNotEmpty() && packageName in mindfulGatewayExcludedPackages

    fun appliesMindfulGateway(
        packageName: String,
        gatewayEnabled: Boolean,
        bypassed: Boolean,
        excludedPackages: Set<String> = mindfulGatewayExcludedPackages
    ): Boolean {
        if (packageName.isNotEmpty() && packageName in excludedPackages) return false
        return if (isBlacklistMode) isBlacklisted(packageName) else gatewayEnabled && !bypassed
    }
    fun isNotificationExcluded(packageName: String): Boolean =
        packageName.isNotEmpty() &&
            (packageName in privatePackages || packageName in notificationExcludedPackages)

    private val shieldsCacheLock = Any()

    fun putShield(shield: ShieldEntity) {
        synchronized(shieldsCacheLock) {
            allShieldsCache = allShieldsCache + (shield.packageName to shield)
            goalShieldsCache = allShieldsCache.values.filter {
                it.type == com.etrisad.zenith.data.local.entity.FocusType.GOAL && it.goalReminderPeriodMinutes > 0
            }
            updateRestrictedPackages()
        }
    }

    fun removeShield(packageName: String) {
        synchronized(shieldsCacheLock) {
            if (allShieldsCache.containsKey(packageName)) {
                allShieldsCache = allShieldsCache - packageName
                goalShieldsCache = allShieldsCache.values.filter {
                    it.type == com.etrisad.zenith.data.local.entity.FocusType.GOAL && it.goalReminderPeriodMinutes > 0
                }
                updateRestrictedPackages()
            }
        }
    }

    fun replaceAllShields(shields: List<ShieldEntity>) {
        synchronized(shieldsCacheLock) {
            allShieldsCache = shields.associateBy { it.packageName }
            goalShieldsCache = shields.filter {
                it.type == com.etrisad.zenith.data.local.entity.FocusType.GOAL && it.goalReminderPeriodMinutes > 0
            }
            updateRestrictedPackages()
        }
    }

    fun isShieldPaused(shield: ShieldEntity, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!shield.isPaused) return false
        if (shield.pauseEndTimestamp == 0L) return true
        return nowMillis < shield.pauseEndTimestamp
    }

    fun isPackageShieldPaused(packageName: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val shield = allShieldsCache[packageName] ?: return false
        return isShieldPaused(shield, nowMillis)
    }

    fun updateRestrictedPackages() {
        val shieldPkgs = allShieldsCache.keys
        val schedulePkgs = activeSchedules.asSequence().filter { it.mode == ScheduleMode.BLOCK }
            .flatMap { it.packageNames }.toSet()
        hasGlobalAllowSchedule = activeSchedules.any { it.mode == ScheduleMode.ALLOW }
        targetedPackages = (shieldPkgs + schedulePkgs) - privatePackages
        restrictedPackages = (targetedPackages + BLOCKABLE_SYSTEM_APPS) - privatePackages
    }
}
