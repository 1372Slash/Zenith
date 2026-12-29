package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.appSharedElement
import com.etrisad.zenith.ui.components.featureContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.preferences.isLockdownWindowActive
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.screens.bedtime.DaysSelectionCard
import com.etrisad.zenith.ui.screens.bedtime.TimePickerDialog
import com.etrisad.zenith.ui.screens.bedtime.TimeSelectionRow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalTime
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LockdownSettings(
    preferences: UserPreferences,
    innerPadding: PaddingValues,
    preferencesRepository: UserPreferencesRepository,
    sharedOrigin: String? = null
) {
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showDisableSheet by remember { mutableStateOf(false) }

    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalTime.now()
            val nextMinute = currentTime.plusMinutes(1).withSecond(0).withNano(0)
            val delayMillis = Duration.between(currentTime, nextMinute).toMillis()
            delay(delayMillis.coerceAtLeast(1000))
        }
    }

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        label = "containerColor"
    )

    val sharedKey = remember(sharedOrigin) {
        featureContainerSharedKey("lockdown", sharedOrigin)
    }

    SharedScreenContainer(key = sharedKey) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .sharedSkipToLookaheadSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = !preferences.lockdownEnabled,
                enter = fadeIn(spring(stiffness = Spring.StiffnessLow)) +
                        expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessLow)) +
                       shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow))
            ) {
                Column {
                    LockdownToggleCard(
                        enabled = preferences.lockdownEnabled,
                        switchModifier = Modifier.appSharedElement(
                            key = com.etrisad.zenith.ui.components.featureSwitchSharedKey("lockdown"),
                            zIndexInOverlay = com.etrisad.zenith.ui.components.AppSharedTransition.Z_HERO_CHROME,
                            alwaysActive = true,
                            animatedVisibilityScopeOverride = this@AnimatedVisibility
                        ),
                        onToggle = {
                            coroutineScope.launch {
                                preferencesRepository.setLockdownEnabled(!preferences.lockdownEnabled)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            val inLockdownNow = remember(preferences, currentTime) {
                preferences.isInLockdown()
            }

            if (preferences.lockdownEnabled) {
                LockdownStatus(
                    startTimeStr = preferences.lockdownStartTime,
                    endTimeStr = preferences.lockdownEndTime,
                    currentTime = currentTime,
                    selectedDays = preferences.lockdownDays
                )

                Spacer(modifier = Modifier.height(16.dp))
            }

            TimeSelectionRow(
                startTime = preferences.lockdownStartTime,
                endTime = preferences.lockdownEndTime,
                onStartTimeClick = {
                    if (inLockdownNow) {
                        android.widget.Toast.makeText(
                            context,
                            "Cannot change time during lockdown",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        showStartTimePicker = true
                    }
                },
                onEndTimeClick = {
                    if (inLockdownNow) {
                        android.widget.Toast.makeText(
                            context,
                            "Cannot change time during lockdown",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        showEndTimePicker = true
                    }
                }
            )

            Spacer(modifier = Modifier.height(4.dp))

            DaysSelectionCard(
                selectedDays = preferences.lockdownDays,
                onDaysChange = { days ->
                    if (inLockdownNow) {
                        android.widget.Toast.makeText(
                            context,
                            "Cannot change days during lockdown",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        coroutineScope.launch {
                            preferencesRepository.setLockdownDays(days)
                        }
                    }
                },
                containerColor = containerColor,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZenithIcon(
                        ZenithIcons.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "During lockdown hours, adding, editing, or deleting shields, goals, and schedules is blocked to help you stay focused.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (preferences.lockdownEnabled) {
                Spacer(modifier = Modifier.height(16.dp))
                ZenithButton(
                    onClick = {
                        if (inLockdownNow) {
                            showDisableSheet = true
                        } else {
                            coroutineScope.launch {
                                preferencesRepository.setLockdownEnabled(false)
                            }
                        }
                    },
                    text = "Disable Lockdown",
                    icon = ZenithIcons.Lock,
                    type = ZenithButtonType.Text,
                    size = ZenithButtonSize.Large,
                    contentColor = MaterialTheme.colorScheme.error,
                    fillMaxWidth = true
                )
            }
        }
    }

    if (showDisableSheet) {
        ConfirmBottomSheet(
            onDismiss = { showDisableSheet = false },
            onConfirm = {
                coroutineScope.launch {
                    preferencesRepository.setLockdownEnabled(false)
                }
                showDisableSheet = false
            },
            leverCount = 10,
            puzzleTimeoutSeconds = 10,
            showTimeSelection = false
        )
    }

    if (showStartTimePicker) {
        TimePickerDialog(
            initialTime = preferences.lockdownStartTime,
            onDismiss = { showStartTimePicker = false },
            onTimeSelected = { selected ->
                coroutineScope.launch {
                    preferencesRepository.setLockdownStartTime(selected)
                }
                if (selected == preferences.lockdownEndTime) {
                    android.widget.Toast.makeText(
                        context,
                        "Start and end times match; set a different end time to activate lockdown",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                showStartTimePicker = false
            }
        )
    }

    if (showEndTimePicker) {
        TimePickerDialog(
            initialTime = preferences.lockdownEndTime,
            onDismiss = { showEndTimePicker = false },
            onTimeSelected = { selected ->
                coroutineScope.launch {
                    preferencesRepository.setLockdownEndTime(selected)
                }
                if (selected == preferences.lockdownStartTime) {
                    android.widget.Toast.makeText(
                        context,
                        "Start and end times match; set a different start time to activate lockdown",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                showEndTimePicker = false
            }
        )
    }
}

@Composable
fun LockdownToggleCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    switchModifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (enabled) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "toggleCardColor"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (enabled) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f)
                        else MaterialTheme.colorScheme.primaryContainer,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                    filled = enabled
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lockdown",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (enabled) "Editing is restricted during lockdown hours" else "Currently disabled",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                modifier = switchModifier,
                thumbContent = {
                    val thumbSize by animateDpAsState(
                        targetValue = if (enabled) 28.dp else 24.dp,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                        label = "thumb_size"
                    )
                    val iconColor by animateColorAsState(
                        targetValue = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "switch_icon_color"
                    )
                    Box(
                        modifier = Modifier.size(thumbSize),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = enabled,
                            transitionSpec = {
                                (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                 scaleIn(initialScale = 0.5f, animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow)))
                                    .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                            scaleOut(targetScale = 0.5f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                            },
                            label = "switch_icon_anim"
                        ) { isChecked ->
                            ZenithIcon(
                                symbol = if (isChecked) ZenithIcons.Check else ZenithIcons.Close,
                                contentDescription = null,
                                modifier = Modifier.size(if (isChecked) 18.dp else 16.dp),
                                tint = iconColor
                            )
                        }
                    }
                }
            )
        }
    }
}

internal data class LockdownStatusDisplay(
    val isLockdown: Boolean,
    val label: String,
    val remainingText: String,
    val progress: Float
)

internal fun computeLockdownStatus(
    startTime: LocalTime,
    endTime: LocalTime,
    currentTime: LocalTime,
    todayCalDay: Int,
    yesterdayCalDay: Int,
    selectedDays: Set<Int>
): LockdownStatusDisplay {
    val startMinutes = startTime.hour * 60 + startTime.minute
    val endMinutes = endTime.hour * 60 + endTime.minute
    val nowMinutes = currentTime.hour * 60 + currentTime.minute

    if (startMinutes == endMinutes) {
        return LockdownStatusDisplay(
            isLockdown = false,
            label = "Set different times",
            remainingText = "--",
            progress = 0f
        )
    }

    if (selectedDays.isEmpty()) {
        return LockdownStatusDisplay(
            isLockdown = false,
            label = "No repeat days set",
            remainingText = "--",
            progress = 0f
        )
    }

    val isLockdown = isLockdownWindowActive(
        startMinutes = startMinutes,
        endMinutes = endMinutes,
        nowMinutes = nowMinutes,
        dayOfWeek = todayCalDay,
        yesterdayDayOfWeek = yesterdayCalDay,
        lockdownDays = selectedDays
    )

    return if (isLockdown) {
        val totalMinutes = if (endMinutes > startMinutes) {
            endMinutes - startMinutes
        } else {
            (24 * 60) - (startMinutes - endMinutes)
        }
        val elapsedMinutes = if (nowMinutes >= startMinutes) {
            nowMinutes - startMinutes
        } else {
            (24 * 60 - startMinutes) + nowMinutes
        }
        val remainingMinutes = (totalMinutes - elapsedMinutes).coerceAtLeast(1)
        val hours = remainingMinutes / 60
        val minutes = remainingMinutes % 60
        LockdownStatusDisplay(
            isLockdown = true,
            label = "Lockdown ends in",
            remainingText = if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m",
            progress = (elapsedMinutes.toFloat() / totalMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        )
    } else {
        val minutesToStart = if (nowMinutes < startMinutes && todayCalDay in selectedDays) {
            startMinutes - nowMinutes
        } else {
            val daysAhead = (1..7).firstOrNull { offset ->
                (((todayCalDay - 1 + offset) % 7) + 1) in selectedDays
            } ?: 1
            daysAhead * 24 * 60 + (startMinutes - nowMinutes)
        }
        val days = minutesToStart / (24 * 60)
        val hours = (minutesToStart % (24 * 60)) / 60
        val minutes = minutesToStart % 60
        val remainingText = when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${minutes}m"
            else -> "${minutes}m"
        }
        LockdownStatusDisplay(
            isLockdown = false,
            label = "Lockdown starts in",
            remainingText = remainingText,
            progress = 1f - (minutesToStart.toFloat() / (24 * 60).toFloat()).coerceIn(0f, 1f)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LockdownStatus(
    startTimeStr: String,
    endTimeStr: String,
    currentTime: LocalTime,
    selectedDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
) {
    val startTime = try { LocalTime.parse(startTimeStr) } catch (_: Exception) { LocalTime.of(22, 0) }
    val endTime = try { LocalTime.parse(endTimeStr) } catch (_: Exception) { LocalTime.of(7, 0) }

    val todayCalDay = remember(currentTime) {
        java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
    }
    val yesterdayCalDay = remember(currentTime) {
        val c = java.util.Calendar.getInstance()
        c.add(java.util.Calendar.DATE, -1)
        c.get(java.util.Calendar.DAY_OF_WEEK)
    }

    val status = remember(currentTime, startTime, endTime, todayCalDay, yesterdayCalDay, selectedDays) {
        computeLockdownStatus(
            startTime = startTime,
            endTime = endTime,
            currentTime = currentTime,
            todayCalDay = todayCalDay,
            yesterdayCalDay = yesterdayCalDay,
            selectedDays = selectedDays
        )
    }
    val isLockdown = status.isLockdown
    val label = status.label
    val remainingText = status.remainingText
    val progressValue = status.progress

    val animatedProgress by animateFloatAsState(
        targetValue = progressValue,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "LockdownProgress"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "lockdown_wavy")
    val waveAmplitude by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "amplitude"
    )
    val iconScale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iconScale"
    )

    val density = LocalDensity.current
    val strokeWidthPx = remember(density) { with(density) { 4.dp.toPx() } }
    val accentColor = if (isLockdown) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(240.dp)
            .padding(16.dp)
    ) {
        CircularWavyProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.fillMaxSize(),
            color = accentColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            stroke = Stroke(width = strokeWidthPx),
            trackStroke = Stroke(width = strokeWidthPx),
            amplitude = { waveAmplitude },
            wavelength = 48.dp
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ZenithIcon(
                symbol = if (isLockdown) ZenithIcons.Lock else ZenithIcons.Schedule,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier
                    .size(32.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = remainingText,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
