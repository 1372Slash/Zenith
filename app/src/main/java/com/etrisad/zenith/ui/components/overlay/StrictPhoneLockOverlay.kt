package com.etrisad.zenith.ui.components.overlay

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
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
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.util.PomodoroCountUp
import kotlinx.coroutines.delay
import java.util.Date

@Composable
fun StrictPhoneLockOverlayContent(
    sessionEndTimestamp: Long,
    allowedPackages: Set<String>,
    isCountUp: Boolean = false,
    sessionStartTimestamp: Long = 0L,
    onLaunchAllowedApp: (String) -> Unit,
    onBackToZenith: () -> Unit,
    onTimerFinished: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val strings = LocalAppStrings.current
    var remainingMs by remember(sessionEndTimestamp) {
        mutableStateOf((sessionEndTimestamp - System.currentTimeMillis()).coerceAtLeast(0L))
    }
    var effectiveEndTs by remember(sessionEndTimestamp) {
        mutableStateOf(sessionEndTimestamp)
    }
    var effectiveStartTs by remember(sessionStartTimestamp) {
        mutableStateOf(sessionStartTimestamp)
    }
    var elapsedMs by remember(sessionStartTimestamp) {
        mutableStateOf(
            if (sessionStartTimestamp > 0L) {
                PomodoroCountUp.cappedDurationMillis((System.currentTimeMillis() - sessionStartTimestamp).coerceAtLeast(0L))
            } else {
                0L
            }
        )
    }

    val isScreenOn by com.etrisad.zenith.service.AppStateHolder.isScreenOn.collectAsState()

    LaunchedEffect(sessionEndTimestamp, sessionStartTimestamp, isCountUp, isScreenOn) {
        if (!isScreenOn) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            if (isCountUp) {
                val startTs = SharedMonitoringState.pomodoroSessionStartTimestamp.takeIf { it > 0L } ?: sessionStartTimestamp
                effectiveStartTs = startTs
                elapsedMs = if (startTs > 0L) {
                    PomodoroCountUp.cappedDurationMillis((now - startTs).coerceAtLeast(0L))
                } else {
                    0L
                }
                if (startTs <= 0L || !SharedMonitoringState.isPomodoroActive || !SharedMonitoringState.isPomodoroCountUp || SharedMonitoringState.isPomodoroBreakActive || SharedMonitoringState.isPomodoroPaused || !SharedMonitoringState.isPomodoroStrictLockMode) {
                    onTimerFinished()
                    break
                }
            } else {
                val endTs = SharedMonitoringState.pomodoroSessionEndTimestamp.takeIf { it > 0L } ?: sessionEndTimestamp
                effectiveEndTs = endTs
                val left = (endTs - now).coerceAtLeast(0L)
                remainingMs = left
                if (left <= 0L || !SharedMonitoringState.isPomodoroActive || SharedMonitoringState.isPomodoroBreakActive || SharedMonitoringState.isPomodoroPaused || !SharedMonitoringState.isPomodoroStrictLockMode) {
                    onTimerFinished()
                    break
                }
            }
            delay(500)
        }
    }

    val prefs = SharedMonitoringState.currentPreferences
    val totalSessions = (prefs?.pomodoroSessionCount ?: 1).coerceAtLeast(1)
    val currentSession = (prefs?.pomodoroCurrentSessionNumber ?: 1).coerceIn(1, totalSessions)
    val anchorTimeFormatted = remember(isCountUp, effectiveEndTs, effectiveStartTs) {
        val ts = if (isCountUp) effectiveStartTs else effectiveEndTs
        if (ts <= 0L) "" else try {
            DateFormat.getTimeFormat(context).format(Date(ts))
        } catch (_: Exception) {
            ""
        }
    }

    val allowedApps = remember(allowedPackages) {
        val pm = context.packageManager
        allowedPackages.mapNotNull { pkg ->
            try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                val label = pm.getApplicationLabel(appInfo).toString()
                val icon = try { pm.getApplicationIcon(pkg) } catch (_: Exception) { null }
                ExpressiveAllowedApp(pkg, label, icon)
            } catch (_: Exception) {
                null
            }
        }.sortedBy { it.label.lowercase() }
    }

    val timeText = if (isCountUp) {
        PomodoroCountUp.formatClock(elapsedMs)
    } else {
        PomodoroCountUp.formatClock(remainingMs)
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
                        symbol = ZenithIcons.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when {
                            isCountUp -> strings.t(StringKey.Pomodoro.openFocusBadge)
                            totalSessions > 1 -> "Focus Session $currentSession of $totalSessions"
                            else -> "Focus Session"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (!isCountUp && totalSessions > 1) {
                Spacer(modifier = Modifier.height(if (isLandscape) 10.dp else 14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 1..totalSessions) {
                        val isCurrent = i == currentSession
                        val isCompleted = i < currentSession
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (isCurrent) 24.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isCurrent -> MaterialTheme.colorScheme.primary
                                        isCompleted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isLandscape) 14.dp else 24.dp))

            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (isLandscape) 52.sp else 64.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (anchorTimeFormatted.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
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
                            text = if (isCountUp) {
                                strings.t(StringKey.Pomodoro.startedAt, anchorTimeFormatted)
                            } else {
                                "Ends at $anchorTimeFormatted"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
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
                    text = "Back to Zenith",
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
                text = "Emergency Call",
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
