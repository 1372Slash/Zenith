package com.etrisad.zenith.util

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/**
 * Stores Developer Mode per-app daily usage overrides for the current day.
 *
 * Overrides are delta-based: when the user sets an app's usage to [targetMillis] while the
 * system's raw usage is [baselineSystemMillis], effective usage is:
 *   `targetMillis + max(0L, currentSystemMillis - baselineSystemMillis)`
 *
 * This ensures:
 * - Both increases and decreases (including setting to 0) take effect immediately everywhere
 *   (Home dashboard, App Detail, Shields/Goals, UsageSyncManager DB writes, Widgets, Services).
 * - Continued real usage of the app after editing still accumulates naturally on top of the
 *   edited value.
 * - Overrides automatically expire when the logical day (`dateStr`) rolls over, while the
 *   previous day's synced Room DB record preserves the edited value.
 */
object DevUsageOverrideStore {
    private const val PREFS_NAME = "zenith_dev_usage_overrides"
    private const val KEY_PREFIX_APP = "app_"
    private const val MAX_DAY_MS = 86_400_000L

    data class AppUsageOverride(
        val dateStr: String,
        val targetMillis: Long,
        val baselineSystemMillis: Long
    )

    private val appOverrides = ConcurrentHashMap<String, AppUsageOverride>()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                for ((key, rawValue) in prefs.all) {
                    if (!key.startsWith(KEY_PREFIX_APP)) continue
                    val pkg = key.removePrefix(KEY_PREFIX_APP)
                    val parsed = parseOverride(rawValue as? String) ?: continue
                    appOverrides[pkg] = parsed
                }
            } catch (_: Exception) {
            }
            initialized = true
        }
    }

    fun setAppOverride(
        context: Context,
        packageName: String,
        dateStr: String,
        targetMillis: Long,
        currentSystemMillis: Long
    ) {
        init(context)
        val clampedTarget = targetMillis.coerceIn(0L, MAX_DAY_MS)
        val clampedBaseline = currentSystemMillis.coerceAtLeast(0L)
        val entry = AppUsageOverride(
            dateStr = dateStr,
            targetMillis = clampedTarget,
            baselineSystemMillis = clampedBaseline
        )
        appOverrides[packageName] = entry

        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            // Prune expired overrides from prior days while persisting
            val stalePackages = appOverrides.entries
                .filter { it.value.dateStr != dateStr }
                .map { it.key }
            for (stalePkg in stalePackages) {
                appOverrides.remove(stalePkg)
                editor.remove(KEY_PREFIX_APP + stalePkg)
            }
            editor.putString(
                KEY_PREFIX_APP + packageName,
                "$dateStr|$clampedTarget|$clampedBaseline"
            )
            editor.apply()
        } catch (_: Exception) {
        }
    }

    fun clearAppOverride(context: Context, packageName: String) {
        init(context)
        appOverrides.remove(packageName)
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_PREFIX_APP + packageName)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun clearAll(context: Context) {
        appOverrides.clear()
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        } catch (_: Exception) {
        }
    }

    fun hasAppOverride(packageName: String, dateStr: String): Boolean {
        val entry = appOverrides[packageName] ?: return false
        return entry.dateStr == dateStr
    }

    fun hasAnyAppOverride(dateStr: String): Boolean {
        if (appOverrides.isEmpty()) return false
        return appOverrides.values.any { it.dateStr == dateStr }
    }

    fun applyAppOverrides(
        rawAppUsageMap: Map<String, Long>,
        dateStr: String
    ): Map<String, Long> {
        if (appOverrides.isEmpty()) return rawAppUsageMap
        var result: MutableMap<String, Long>? = null
        for ((pkg, override) in appOverrides) {
            if (override.dateStr != dateStr) continue
            if (result == null) {
                result = HashMap(rawAppUsageMap)
            }
            val currentSys = rawAppUsageMap[pkg] ?: 0L
            val delta = (currentSys - override.baselineSystemMillis).coerceAtLeast(0L)
            val effective = (override.targetMillis + delta).coerceIn(0L, MAX_DAY_MS)
            if (effective > 0L) {
                result[pkg] = effective
            } else {
                result.remove(pkg)
            }
        }
        return result ?: rawAppUsageMap
    }

    internal fun setAppOverrideForTest(
        packageName: String,
        dateStr: String,
        targetMillis: Long,
        currentSystemMillis: Long
    ) {
        appOverrides[packageName] = AppUsageOverride(
            dateStr = dateStr,
            targetMillis = targetMillis.coerceIn(0L, MAX_DAY_MS),
            baselineSystemMillis = currentSystemMillis.coerceAtLeast(0L)
        )
    }

    internal fun clearForTest() {
        appOverrides.clear()
    }

    private fun parseOverride(raw: String?): AppUsageOverride? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('|')
        if (parts.size != 3) return null
        val dateStr = parts[0]
        val target = parts[1].toLongOrNull() ?: return null
        val baseline = parts[2].toLongOrNull() ?: return null
        if (dateStr.length != 10) return null
        return AppUsageOverride(
            dateStr = dateStr,
            targetMillis = target.coerceIn(0L, MAX_DAY_MS),
            baselineSystemMillis = baseline.coerceAtLeast(0L)
        )
    }
}
