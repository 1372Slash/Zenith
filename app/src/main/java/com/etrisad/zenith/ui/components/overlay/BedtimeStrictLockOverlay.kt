package com.etrisad.zenith.ui.components.overlay

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.R
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.service.FaceDownSessionCoordinator
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.PomodoroCountUp
import kotlinx.coroutines.delay
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BedtimeStrictLockOverlayContent(
    userPreferences: UserPreferences,
    allowedPackages: Set<String>,
    onLaunchAllowedApp: (String) -> Unit,
    onBackToZenith: () -> Unit,
    onBedtimeFinished: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
    val faceDownState = if (userPreferences.bedtimeFaceDownOnly) {
        FaceDownSessionCoordinator.uiState.collectAsState().value
    } else {
        null
    }

    var remainingText by remember { mutableStateOf("") }
    var isCharging by remember { mutableStateOf(SharedMonitoringState.isDeviceCharging) }

    val formattedEndTime = remember(userPreferences.bedtimeEndTime, is24Hour) {
        DateTimeUtils.formatClockTimeString(userPreferences.bedtimeEndTime, is24Hour)
    }

    val endMinutes = remember(userPreferences.bedtimeEndTime) {
        val endParts = userPreferences.bedtimeEndTime.split(":")
        (endParts.getOrNull(0)?.toIntOrNull() ?: 7) * 60 +
            (endParts.getOrNull(1)?.toIntOrNull() ?: 0)
    }

    val isScreenOn by com.etrisad.zenith.service.AppStateHolder.isScreenOn.collectAsState()

    LaunchedEffect(endMinutes, userPreferences.bedtimeFaceDownOnly, isScreenOn) {
        if (!isScreenOn) return@LaunchedEffect
        val cal = Calendar.getInstance()
        val pollDelayMs = if (userPreferences.bedtimeFaceDownOnly) 5_000L else 15_000L
        while (true) {
            if (!SharedMonitoringState.isBedtimeActive || !SharedMonitoringState.isBedtimeStrictLockMode) {
                onBedtimeFinished()
                break
            }
            isCharging = SharedMonitoringState.isDeviceCharging
            cal.timeInMillis = System.currentTimeMillis()
            val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val remainingMinutes = if (endMinutes >= currentMinutes) {
                endMinutes - currentMinutes
            } else {
                (1440 - currentMinutes) + endMinutes
            }.coerceAtLeast(0)
            val hours = remainingMinutes / 60
            val mins = remainingMinutes % 60
            val formatted = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
            if (formatted != remainingText) {
                remainingText = formatted
            }
            delay(pollDelayMs)
        }
    }

    val allowedApps = remember(allowedPackages) {
        val pm = context.packageManager
        allowedPackages.mapNotNull { pkg ->
            try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                val label = pm.getApplicationLabel(appInfo).toString()
                val icon = try {
                    pm.getApplicationIcon(pkg)
                } catch (_: Exception) {
                    null
                }
                ExpressiveAllowedApp(pkg, label, icon)
            } catch (_: Exception) {
                null
            }
        }.sortedBy { it.label.lowercase() }
    }

    val mainReadout = if (userPreferences.bedtimeFaceDownOnly) {
        PomodoroCountUp.formatClock(faceDownState?.bedtimeRestMillis ?: 0L)
    } else {
        remainingText.ifEmpty { "0m" }
    }

    val headerBlock: @Composable () -> Unit = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Bedtime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = strings.t(StringKey.Bedtime.bedtimeMode),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isLandscape) 14.dp else 24.dp))

            Text(
                text = mainReadout,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (isLandscape) 52.sp else 64.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (userPreferences.bedtimeFaceDownOnly && remainingText.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.t(StringKey.Bedtime.leftUntilWakeUp, remainingText),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (formattedEndTime.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = strings.t(StringKey.Bedtime.endsAt, formattedEndTime),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (userPreferences.bedtimeOnlyWhenCharging && isCharging) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.BatteryChargingFull,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = strings.t(StringKey.Bedtime.charging),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (userPreferences.bedtimeFaceDownOnly) {
                    val isCounting = faceDownState?.isBedtimeRestCounting == true
                    Surface(
                        shape = CircleShape,
                        color = if (isCounting) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Smartphone,
                                contentDescription = null,
                                tint = if (isCounting) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isCounting) {
                                    strings.t(StringKey.Bedtime.faceDownLockCounting)
                                } else {
                                    strings.t(StringKey.Bedtime.faceDownLockPrompt)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCounting) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }

    val actionsBlock: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ZenithButton(
                onClick = onBackToZenith,
                type = ZenithButtonType.Tonal,
                size = if (isLandscape) ZenithButtonSize.Medium else ZenithButtonSize.Large,
                fillMaxWidth = true
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_zenith),
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.t(StringKey.Bedtime.backToZenith),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            ZenithButton(
                onClick = {
                    try {
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(dialIntent)
                    } catch (_: Exception) {
                    }
                },
                text = strings.t(StringKey.Bedtime.emergencyCall),
                icon = ZenithIcons.Call,
                type = ZenithButtonType.Outlined,
                size = if (isLandscape) ZenithButtonSize.Medium else ZenithButtonSize.Large,
                fillMaxWidth = true
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(if (allowedApps.isNotEmpty()) 0.44f else 1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    headerBlock()
                    actionsBlock()
                }
                if (allowedApps.isNotEmpty()) {
                    ExpressiveAllowedAppsGrid(
                        allowedApps = allowedApps,
                        onLaunchAllowedApp = onLaunchAllowedApp,
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    headerBlock()
                }

                ExpressiveAllowedAppsGrid(
                    allowedApps = allowedApps,
                    onLaunchAllowedApp = onLaunchAllowedApp,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 20.dp)
                )

                actionsBlock()
            }
        }
    }
}
