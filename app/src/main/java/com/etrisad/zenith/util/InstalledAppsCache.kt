package com.etrisad.zenith.util

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Event-driven, process-wide cache for installed/launchable app metadata.
 *
 * Eliminates repeated PackageManager IPC scans (Issue #126) by caching launchable apps,
 * package names, display labels, and basic app flags indefinitely until a system package
 * broadcast (PACKAGE_ADDED, PACKAGE_REMOVED, PACKAGE_REPLACED, PACKAGE_CHANGED,
 * PACKAGES_AVAILABLE, PACKAGES_UNAVAILABLE) invalidates the cache.
 */
object InstalledAppsCache {

    data class CachedAppInfo(
        val packageName: String,
        val label: String,
        val isSystemApp: Boolean,
        val category: Int,
        val hasLauncher: Boolean = true
    )

    private val lock = Any()

    @Volatile
    private var launchableAppsCache: List<CachedAppInfo>? = null

    @Volatile
    private var allInstalledAppsCache: List<CachedAppInfo>? = null

    @Volatile
    private var launchablePackageSetCache: Set<String>? = null

    @Volatile
    private var installedPackageNamesCache: Set<String>? = null

    private val labelCache = ConcurrentHashMap<String, String>()
    private val installedCheckCache = ConcurrentHashMap<String, Boolean>()

    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    /**
     * Returns all launchable apps sorted alphabetically by label.
     * Uses a single `queryIntentActivities(ACTION_MAIN, CATEGORY_LAUNCHER)` call
     * and caches the result until a package broadcast arrives.
     */
    fun getLaunchableApps(context: Context): List<CachedAppInfo> {
        launchableAppsCache?.let { return it }
        synchronized(lock) {
            launchableAppsCache?.let { return it }
            val appContext = context.applicationContext
            val pm = appContext.packageManager
            val selfPackage = appContext.packageName
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

            val resolved = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        launcherIntent,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
                }
            } catch (_: Exception) {
                emptyList()
            }

            val seen = HashSet<String>(resolved.size)
            val apps = ArrayList<CachedAppInfo>(resolved.size)
            for (info in resolved) {
                val actInfo = info.activityInfo ?: continue
                val pkg = actInfo.packageName ?: continue
                if (pkg == selfPackage || !seen.add(pkg)) continue

                val appInfo = actInfo.applicationInfo
                val label = try {
                    (appInfo?.let { pm.getApplicationLabel(it) } ?: info.loadLabel(pm))
                        ?.toString()
                        ?.takeIf { it.isNotBlank() }
                        ?: pkg
                } catch (_: Exception) {
                    pkg
                }
                val isSystem = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val category = appInfo?.category ?: ApplicationInfo.CATEGORY_UNDEFINED

                apps.add(
                    CachedAppInfo(
                        packageName = pkg,
                        label = label,
                        isSystemApp = isSystem,
                        category = category
                    )
                )
                labelCache[pkg] = label
                installedCheckCache[pkg] = true
            }

            apps.sortBy { it.label.lowercase() }
            val immutable = apps.toList()
            if (immutable.isNotEmpty()) {
                launchableAppsCache = immutable
                launchablePackageSetCache = seen
            }
            return immutable
        }
    }

    /**
     * Returns the set of launchable package names (excluding Zenith itself).
     */
    fun getLaunchablePackageNames(context: Context): Set<String> {
        launchablePackageSetCache?.let { return it }
        getLaunchableApps(context)
        return launchablePackageSetCache ?: emptySet()
    }

    /**
     * Returns all installed applications (including non-launchable system apps), using the
     * cached launchable package set for O(1) launcher checks instead of per-app IPCs.
     * Cached until a package broadcast arrives.
     */
    fun getAllInstalledApps(context: Context): List<CachedAppInfo> {
        allInstalledAppsCache?.let { return it }
        val launchableSet = getLaunchablePackageNames(context)
        synchronized(lock) {
            allInstalledAppsCache?.let { return it }
            val pm = context.applicationContext.packageManager
            val rawApps = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledApplications(0)
                }
            } catch (_: Exception) {
                emptyList()
            }

            val result = ArrayList<CachedAppInfo>(rawApps.size)
            val pkgSet = HashSet<String>(rawApps.size)
            for (app in rawApps) {
                val pkg = app.packageName ?: continue
                pkgSet.add(pkg)
                val label = labelCache[pkg] ?: try {
                    pm.getApplicationLabel(app)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                } catch (_: Exception) {
                    pkg
                }
                labelCache[pkg] = label
                installedCheckCache[pkg] = true
                val isSystem = (app.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                result.add(
                    CachedAppInfo(
                        packageName = pkg,
                        label = label,
                        isSystemApp = isSystem,
                        category = app.category,
                        hasLauncher = pkg in launchableSet
                    )
                )
            }
            val immutable = result.toList()
            if (immutable.isNotEmpty()) {
                allInstalledAppsCache = immutable
                if (installedPackageNamesCache == null) {
                    installedPackageNamesCache = pkgSet
                }
            }
            return immutable
        }
    }

    /**
     * Returns all installed package names on the device, cached until a package broadcast arrives.
     */
    fun getInstalledPackageNames(context: Context): Set<String> {
        installedPackageNamesCache?.let { return it }
        synchronized(lock) {
            installedPackageNamesCache?.let { return it }
            val pm = context.applicationContext.packageManager
            val packages = try {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledPackages(0)
                }
                val set = HashSet<String>(list.size)
                for (pkgInfo in list) {
                    val name = pkgInfo.packageName
                    if (name != null) {
                        set.add(name)
                    }
                }
                set
            } catch (_: Exception) {
                emptySet()
            }
            if (packages.isNotEmpty()) {
                installedPackageNamesCache = packages
            }
            return packages
        }
    }

    /**
     * Resolves an app's display label from cache, falling back to a single `getApplicationInfo`
     * lookup on cache miss and storing the result.
     */
    fun getAppLabel(context: Context, packageName: String): String {
        return getAppLabel(context.applicationContext.packageManager, packageName)
    }

    fun getAppLabel(pm: PackageManager, packageName: String): String {
        labelCache[packageName]?.let { return it }
        val label = try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString().ifBlank { packageName }
        } catch (_: Exception) {
            packageName
        }
        if (labelCache.size > 1000) {
            labelCache.clear()
        }
        labelCache[packageName] = label
        return label
    }

    /**
     * Checks whether [packageName] is currently installed using cached results first.
     */
    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        installedPackageNamesCache?.let { return packageName in it }
        launchablePackageSetCache?.let { if (packageName in it) return true }
        installedCheckCache[packageName]?.let { return it }

        val pm = context.applicationContext.packageManager
        val installed = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
        if (installedCheckCache.size > 1000) {
            installedCheckCache.clear()
        }
        installedCheckCache[packageName] = installed
        return installed
    }

    /**
     * Checks whether any package in [candidates] is installed without scanning all installed apps.
     */
    fun hasAnyPackageInstalled(context: Context, candidates: Collection<String>): Boolean {
        if (candidates.isEmpty()) return false
        installedPackageNamesCache?.let { installed ->
            return candidates.any { it in installed }
        }
        return candidates.any { isPackageInstalled(context, it) }
    }

    /**
     * Returns (packageName, label) pairs for installed packages within [candidates],
     * sorted by label, without scanning the full device package list.
     */
    fun getInstalledCandidatesWithLabels(
        context: Context,
        candidates: Collection<String>
    ): List<Pair<String, String>> {
        if (candidates.isEmpty()) return emptyList()
        return candidates
            .asSequence()
            .filter { isPackageInstalled(context, it) }
            .map { pkg -> pkg to getAppLabel(context, pkg) }
            .sortedBy { it.second.lowercase() }
            .toList()
    }

    /**
     * Called by the application-level BroadcastReceiver whenever packages are installed,
     * removed, replaced, enabled/disabled, or mounted/unmounted.
     */
    fun onPackageChanged(packageName: String? = null) {
        synchronized(lock) {
            launchableAppsCache = null
            allInstalledAppsCache = null
            launchablePackageSetCache = null
            installedPackageNamesCache = null
            if (packageName != null) {
                labelCache.remove(packageName)
                installedCheckCache.remove(packageName)
            } else {
                labelCache.clear()
                installedCheckCache.clear()
            }
        }
        _version.value = _version.value + 1L
    }

    /**
     * Releases only the rarely-used full system+user app list under memory pressure while
     * keeping the compact launchable app list (~15 KB) and package sets intact so trimming
     * memory never triggers fresh PackageManager scans (Issue #126).
     */
    fun trimMemory() {
        synchronized(lock) {
            allInstalledAppsCache = null
        }
    }
}
