package com.etrisad.zenith.ui.components.overlay

import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.etrisad.zenith.R
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.focus.PreferenceCategory
import kotlinx.coroutines.delay
import java.util.Date

private data class StrictLockAllowedApp(
    val packageName: String,
    val label: String,
    val icon: Drawable?
)

@Composable
fun StrictPhoneLockOverlayContent(
    sessionEndTimestamp: Long,
    allowedPackages: Set<String>,
    onLaunchAllowedApp: (String) -> Unit,
    onBackToZenith: () -> Unit,
    onTimerFinished: () -> Unit
) {
    val context = LocalContext.current
    var remainingMs by remember(sessionEndTimestamp) {
        mutableStateOf((sessionEndTimestamp - System.currentTimeMillis()).coerceAtLeast(0L))
    }
    var effectiveEndTs by remember(sessionEndTimestamp) {
        mutableStateOf(sessionEndTimestamp)
    }

    LaunchedEffect(sessionEndTimestamp) {
        while (true) {
            val now = System.currentTimeMillis()
            val endTs = SharedMonitoringState.pomodoroSessionEndTimestamp.takeIf { it > 0L } ?: sessionEndTimestamp
            effectiveEndTs = endTs
            val left = (endTs - now).coerceAtLeast(0L)
            remainingMs = left
            if (left <= 0L || !SharedMonitoringState.isPomodoroActive || SharedMonitoringState.isPomodoroBreakActive || SharedMonitoringState.isPomodoroPaused || !SharedMonitoringState.isPomodoroStrictLockMode) {
                onTimerFinished()
                break
            }
            delay(500)
        }
    }

    val prefs = SharedMonitoringState.currentPreferences
    val totalSessions = (prefs?.pomodoroSessionCount ?: 1).coerceAtLeast(1)
    val currentSession = (prefs?.pomodoroCurrentSessionNumber ?: 1).coerceIn(1, totalSessions)
    val endTimeFormatted = remember(effectiveEndTs) {
        try {
            DateFormat.getTimeFormat(context).format(Date(effectiveEndTs))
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
                StrictLockAllowedApp(pkg, label, icon)
            } catch (_: Exception) {
                null
            }
        }.sortedBy { it.label.lowercase() }
    }

    val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    val timeText = if (hours > 0) {
        String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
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
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (totalSessions > 1) {
                                "Focus Session $currentSession of $totalSessions"
                            } else {
                                "Focus Session"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (totalSessions > 1) {
                    Spacer(modifier = Modifier.height(14.dp))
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

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 64.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (endTimeFormatted.isNotEmpty()) {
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
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Ends at $endTimeFormatted",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (allowedApps.isNotEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        PreferenceCategory(title = "Allowed Apps")
                    }
                    val columns = 3
                    val rows = remember(allowedApps) { allowedApps.chunked(columns) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rows.forEach { rowApps ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowApps.forEachIndexed { index, app ->
                                    val shape = when {
                                        rowApps.size == 1 -> RoundedCornerShape(24.dp)
                                        index == 0 -> RoundedCornerShape(
                                            topStart = 24.dp,
                                            bottomStart = 24.dp,
                                            topEnd = 8.dp,
                                            bottomEnd = 8.dp
                                        )
                                        index == rowApps.lastIndex -> RoundedCornerShape(
                                            topStart = 8.dp,
                                            bottomStart = 8.dp,
                                            topEnd = 24.dp,
                                            bottomEnd = 24.dp
                                        )
                                        else -> RoundedCornerShape(8.dp)
                                    }
                                    val bitmap = remember(app.packageName) {
                                        try {
                                            app.icon?.toBitmap(width = 112, height = 112)?.asImageBitmap()
                                        } catch (_: Exception) {
                                            null
                                        }
                                    }
                                    Card(
                                        onClick = { onLaunchAllowedApp(app.packageName) },
                                        shape = shape,
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 14.dp, horizontal = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            if (bitmap != null) {
                                                Image(
                                                    bitmap = bitmap,
                                                    contentDescription = app.label,
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(CircleShape)
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = app.label.take(1).uppercase(),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = app.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                repeat(columns - rowApps.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZenithButton(
                    onClick = onBackToZenith,
                    type = ZenithButtonType.Tonal,
                    size = ZenithButtonSize.Large,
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
                    icon = Icons.Outlined.Call,
                    type = ZenithButtonType.Outlined,
                    size = ZenithButtonSize.Large,
                    fillMaxWidth = true
                )
            }
        }
    }
}
