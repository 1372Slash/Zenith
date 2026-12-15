package com.etrisad.zenith.ui.screens.settings

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.service.UsageSyncManager
import com.etrisad.zenith.ui.widget.PhoneFreeTimeWidget
import com.etrisad.zenith.ui.widget.RemainingTargetWidget
import com.etrisad.zenith.ui.widget.TotalScreenTimeWidget
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.util.UsagePackageFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal fun applyAppExclusions(
    privateApps: Set<String>,
    usageOnlyApps: Set<String>,
    preferencesRepository: UserPreferencesRepository,
    shieldRepository: ShieldRepository,
    scope: CoroutineScope,
    context: Context? = null
) {
    val normalizedUsageOnly = usageOnlyApps - privateApps
    val newlyPrivate = privateApps - SharedMonitoringState.privatePackages

    SharedMonitoringState.privatePackages = privateApps
    SharedMonitoringState.excludedFromTrackingPackages = normalizedUsageOnly
    SharedMonitoringState.updateRestrictedPackages()
    ScreenUsageHelper.clearCache()
    UsagePackageFilter.invalidateCache()
    UsageSyncManager.invalidateSyncCache()

    scope.launch(Dispatchers.IO) {
        preferencesRepository.setAppExclusions(privateApps, normalizedUsageOnly)
        if (newlyPrivate.isNotEmpty()) {
            shieldRepository.purgePrivateAppData(newlyPrivate)
        }
        val effectiveExcluded = if (context != null) {
            UsagePackageFilter.buildExcludedPackages(
                context = context,
                excludedFromTracking = normalizedUsageOnly,
                privatePackages = privateApps
            )
        } else {
            privateApps + normalizedUsageOnly
        }
        shieldRepository.recalculateStoredTotalsForExclusions(effectiveExcluded)

        if (context != null) {
            val appCtx = context.applicationContext
            try {
                UsageSyncManager(appCtx, shieldRepository, preferencesRepository).syncUsageData(force = true)
            } catch (_: Exception) {
            }
            try {
                appCtx.sendBroadcast(
                    Intent("com.etrisad.zenith.action.REFRESH_SERVICES").apply {
                        setPackage(appCtx.packageName)
                    }
                )
            } catch (_: Exception) {
            }
            try {
                TotalScreenTimeWidget().updateAll(appCtx)
                RemainingTargetWidget().updateAll(appCtx)
                PhoneFreeTimeWidget().updateAll(appCtx)
            } catch (_: Exception) {
            }
        }
    }
}

internal fun appExclusionSummary(
    privateApps: Set<String>,
    usageOnlyApps: Set<String>
): String {
    val privateCount = privateApps.size
    val usageOnlyCount = (usageOnlyApps - privateApps).size
    return when {
        privateCount == 0 && usageOnlyCount == 0 -> "All apps tracked normally"
        usageOnlyCount == 0 -> "$privateCount private ${if (privateCount == 1) "app" else "apps"} (fully ignored)"
        privateCount == 0 -> "$usageOnlyCount ${if (usageOnlyCount == 1) "app" else "apps"} hidden (still monitored)"
        else -> "$privateCount private · $usageOnlyCount hidden"
    }
}
