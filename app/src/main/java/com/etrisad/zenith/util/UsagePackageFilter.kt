package com.etrisad.zenith.util

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.view.inputmethod.InputMethodManager
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.service.SharedMonitoringState
import java.util.concurrent.ConcurrentHashMap

object UsagePackageFilter {

    @Volatile
    private var cachedLauncherApps: Set<String> = emptySet()
    @Volatile
    private var cachedDefaultLauncher: String? = null
    @Volatile
    private var cachedHomePackages: Set<String> = emptySet()
    @Volatile
    private var cachedInputMethodPackages: Set<String> = emptySet()
    @Volatile
    private var cacheDirty: Boolean = true

    private val userInstalledAppCache = ConcurrentHashMap<String, Boolean>()
    private val cacheLock = Any()

    data class PackageSnapshot(
        val launcherApps: Set<String>,
        val defaultLauncherPackage: String?,
        val homePackages: Set<String>,
        val inputMethodPackages: Set<String>
    ) {
        val isReady: Boolean get() = launcherApps.isNotEmpty()
    }

    fun getSnapshot(context: Context, forceRefresh: Boolean = false): PackageSnapshot {
        val currentApps = cachedLauncherApps
        // Event-driven cache (Issue #126): stay valid until a package broadcast invalidates it.
        // Only query PackageManager when uninitialized, invalidated by a package event, or explicitly forced while empty/dirty.
        if (!cacheDirty && currentApps.isNotEmpty() && !forceRefresh) {
            return PackageSnapshot(
                launcherApps = currentApps,
                defaultLauncherPackage = cachedDefaultLauncher,
                homePackages = cachedHomePackages,
                inputMethodPackages = cachedInputMethodPackages
            )
        }

        synchronized(cacheLock) {
            val recheckApps = cachedLauncherApps
            if (!cacheDirty && recheckApps.isNotEmpty() && !forceRefresh) {
                return PackageSnapshot(
                    launcherApps = recheckApps,
                    defaultLauncherPackage = cachedDefaultLauncher,
                    homePackages = cachedHomePackages,
                    inputMethodPackages = cachedInputMethodPackages
                )
            }

            val pm = context.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val queriedLauncherApps = try {
                val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        launcherIntent,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
                }
                activities.mapNotNull { it.activityInfo?.packageName }.toSet()
            } catch (_: Exception) {
                emptySet()
            }

            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val defaultLauncher = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.resolveActivity(
                        homeIntent,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                    )?.activityInfo?.packageName
                } else {
                    @Suppress("DEPRECATION")
                    pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                        ?.activityInfo?.packageName
                }
            } catch (_: Exception) {
                null
            }

            val homePkgs = try {
                val homeActivities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        homeIntent,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(homeIntent, PackageManager.MATCH_ALL)
                }
                homeActivities.mapNotNull { it.activityInfo?.packageName }.toSet()
            } catch (_: Exception) {
                emptySet()
            }

            val imePkgs = try {
                val imm = context.getSystemService(InputMethodManager::class.java)
                imm?.enabledInputMethodList?.mapNotNull { it.packageName }?.toSet().orEmpty()
            } catch (_: Exception) {
                emptySet()
            }

            if (queriedLauncherApps.isNotEmpty()) {
                cachedLauncherApps = queriedLauncherApps
                cachedDefaultLauncher = defaultLauncher
                cachedHomePackages = homePkgs
                cachedInputMethodPackages = imePkgs
                cacheDirty = false
                if (userInstalledAppCache.size > 500) {
                    userInstalledAppCache.clear()
                }
            }

            val effectiveApps = if (queriedLauncherApps.isNotEmpty()) queriedLauncherApps else cachedLauncherApps
            val effectiveDefaultLauncher = defaultLauncher ?: cachedDefaultLauncher
            val effectiveHome = if (homePkgs.isNotEmpty()) homePkgs else cachedHomePackages
            val effectiveIme = if (imePkgs.isNotEmpty()) imePkgs else cachedInputMethodPackages

            return PackageSnapshot(
                launcherApps = effectiveApps,
                defaultLauncherPackage = effectiveDefaultLauncher,
                homePackages = effectiveHome,
                inputMethodPackages = effectiveIme
            )
        }
    }

    fun invalidateCache() {
        synchronized(cacheLock) {
            cacheDirty = true
            userInstalledAppCache.clear()
        }
    }

    fun buildExcludedPackages(
        context: Context,
        excludedFromTracking: Set<String> = SharedMonitoringState.excludedFromTrackingPackages,
        privatePackages: Set<String> = SharedMonitoringState.privatePackages,
        snapshot: PackageSnapshot = getSnapshot(context)
    ): Set<String> {
        return buildSet {
            add(context.packageName)
            snapshot.defaultLauncherPackage?.let { add(it) }
            addAll(SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES)
            addAll(snapshot.inputMethodPackages)
            addAll(excludedFromTracking)
            addAll(privatePackages)
        }
    }

    fun isTrackableUserApp(
        context: Context,
        packageName: String,
        excludedPackages: Set<String>,
        snapshot: PackageSnapshot = getSnapshot(context)
    ): Boolean {
        if (packageName.isBlank()) return false
        if (packageName in excludedPackages) return false
        if (WebsiteRepository.isWebsitePackageName(packageName)) return true
        if (packageName in snapshot.launcherApps) return true
        if (packageName == snapshot.defaultLauncherPackage) return false

        return userInstalledAppCache.getOrPut(packageName) {
            val pm = context.packageManager
            val hasLaunchIntent = try {
                pm.getLaunchIntentForPackage(packageName) != null
            } catch (_: Exception) {
                false
            }
            hasLaunchIntent || isNonSystemUserInstalledPackage(pm, packageName, snapshot.homePackages)
        }
    }

    private fun isNonSystemUserInstalledPackage(
        pm: PackageManager,
        packageName: String,
        homePackages: Set<String>
    ): Boolean {
        if (packageName in homePackages) return false
        if (isCoreInfrastructurePackage(packageName)) return false
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            val isSystem = (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            !isSystem
        } catch (_: Exception) {
            false
        }
    }

    fun isCoreInfrastructurePackage(packageName: String): Boolean {
        return packageName == "android" ||
            packageName in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES ||
            packageName.startsWith("com.android.providers.") ||
            packageName.startsWith("com.android.systemui") ||
            packageName.startsWith("com.google.android.overlay.") ||
            packageName.contains(".auto_generated_rro_")
    }
}
