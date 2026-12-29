package com.etrisad.zenith.ui.screens.alarm

import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.featureContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.etrisad.zenith.ui.theme.LocalLiquidGlassEnabled
import com.etrisad.zenith.ui.theme.zenithLiquidGlass
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import com.etrisad.zenith.data.model.AlarmItem
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.receiver.AlarmBroadcastReceiver
import com.etrisad.zenith.service.AlarmOverlayActivity
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.components.focus.AlarmItemSettingsBottomSheet
import com.etrisad.zenith.ui.components.focus.SwipeableItemContainer
import com.etrisad.zenith.ui.screens.bedtime.TimePickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

private enum class AlarmSortType { TIME, NAME, CLOSEST }
private enum class AlarmScreenTab { ALARMS, STATS }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun AlarmScreen(
    preferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    onBack: () -> Unit,
    sharedOrigin: String? = null
) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val strings = LocalAppStrings.current
    val prefs by preferencesRepository.alarmPrefsFlow.collectAsState(initial = UserPreferencesRepository.AlarmPrefs())

    var sortType by remember { mutableStateOf(AlarmSortType.TIME) }
    var activeTab by remember { mutableStateOf(AlarmScreenTab.ALARMS) }

    val allAlarms = remember(prefs.alarmsJson) {
        preferencesRepository.parseAlarms(prefs.alarmsJson)
    }

    val wakeHistoryEntries = remember(prefs.neuroWakeHistoryJson) {
        preferencesRepository.parseNeuroWakeHistory(prefs.neuroWakeHistoryJson)
    }

    val alarmList = remember(sortType, allAlarms) {
        when (sortType) {
            AlarmSortType.TIME -> allAlarms.sortedBy { it.hour * 60 + it.minute }
            AlarmSortType.NAME -> allAlarms.sortedBy { it.name.lowercase() }
            AlarmSortType.CLOSEST -> {
                val now = java.util.Calendar.getInstance()
                allAlarms.sortedWith(
                    compareByDescending<AlarmItem> { it.enabled && prefs.alarmMasterEnabled }
                        .thenBy { alarm ->
                            val alarmCal = java.util.Calendar.getInstance().apply {
                                set(java.util.Calendar.HOUR_OF_DAY, alarm.hour)
                                set(java.util.Calendar.MINUTE, alarm.minute)
                                set(java.util.Calendar.SECOND, alarm.second)
                                set(java.util.Calendar.MILLISECOND, 0)
                            }
                            if (alarm.days.isEmpty()) {
                                if (alarmCal.before(now)) alarmCal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                            } else {
                                for (i in 0..7) {
                                    val dayOfWeek = alarmCal.get(java.util.Calendar.DAY_OF_WEEK)
                                    if (alarm.days.contains(dayOfWeek) && alarmCal.after(now)) break
                                    alarmCal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                                }
                            }
                            alarmCal.timeInMillis
                        }
                )
            }
        }
    }

    var editingAlarm by remember { mutableStateOf<AlarmItem?>(null) }
    var newAlarm by remember { mutableStateOf<AlarmItem?>(null) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pendingName by remember { mutableStateOf("") }

    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedAlarmIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var pendingSwipeDelete by remember { mutableStateOf<AlarmItem?>(null) }
    
    val today = remember { java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) }

    fun exitSelectionMode() {
        isSelectionMode = false
        selectedAlarmIds = emptySet()
    }

    fun toggleSelection(id: Long) {
        selectedAlarmIds = if (id in selectedAlarmIds) {
            val newSet = selectedAlarmIds - id
            if (newSet.isEmpty()) { isSelectionMode = false }
            newSet
        } else {
            selectedAlarmIds + id
        }
    }

    fun selectAll() {
        selectedAlarmIds = if (selectedAlarmIds.size == alarmList.size) {
            exitSelectionMode()
            emptySet()
        } else {
            alarmList.map { it.id }.toSet()
        }
    }

    fun deleteSelected() {
        scope.launch {
            val targets = alarmList.filter { it.id in selectedAlarmIds }
            targets.forEach { target ->
                try {
                    AlarmBroadcastReceiver.cancelAlarm(context, target.timeString, target.id)
                } catch (_: Exception) { }
            }
            selectedAlarmIds.forEach { id ->
                preferencesRepository.deleteAlarm(id)
            }
            exitSelectionMode()
            withContext(Dispatchers.IO) {
                rescheduleAlarms(context, preferencesRepository, prefs.alarmMasterEnabled)
            }
        }
    }

    fun duplicateSelected() {
        val targets = alarmList.filter { it.id in selectedAlarmIds }
        if (targets.isEmpty()) return
        scope.launch {
            val created = mutableListOf<AlarmItem>()
            targets.forEach { orig ->
                val freshId = AlarmItem.createNew(hour = orig.hour, minute = orig.minute, name = orig.name).id
                val baseName = orig.name.trim()
                val genericNumber = Regex("""^Alarm #(\d+)$""").find(baseName)?.groupValues?.get(1)?.toIntOrNull()
                val newName = if (genericNumber != null) {
                    AlarmItem.nextName(allAlarms + created)
                } else {
                    val copyBase = if (baseName.endsWith(" (Copy)")) baseName else "$baseName (Copy)"
                    var candidate = copyBase
                    var suffix = 2
                    val taken = (allAlarms.map { it.name } + created.map { it.name }).toSet()
                    while (candidate in taken) {
                        candidate = "$copyBase $suffix"
                        suffix++
                    }
                    candidate
                }
                val copy = orig.copy(id = freshId, name = newName)
                preferencesRepository.addAlarm(copy)
                created.add(copy)
            }
            exitSelectionMode()
            withContext(Dispatchers.IO) {
                rescheduleAlarms(context, preferencesRepository, prefs.alarmMasterEnabled)
            }
        }
    }

    fun openNewAlarm() {
        val name = AlarmItem.nextName(allAlarms)
        pendingName = name
        newAlarm = AlarmItem.createNew(hour = 7, minute = 0, name = name)
    }

    val animatedTopPadding by animateDpAsState(
        targetValue = if (isSelectionMode) 72.dp else 16.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "selectionTopPadding"
    )

    val sharedKey = remember(sharedOrigin) {
        featureContainerSharedKey("alarm", sharedOrigin)
    }

    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val alarmBgColor = MaterialTheme.colorScheme.background
    val alarmBackdrop = rememberLayerBackdrop {
        drawRect(alarmBgColor)
        drawContent()
    }
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    SharedScreenContainer(key = sharedKey) { isExiting ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (liquidGlassEnabled) Modifier.layerBackdrop(alarmBackdrop) else Modifier)
                .sharedSkipToLookaheadSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(innerPadding.calculateTopPadding() + animatedTopPadding))

            AnimatedVisibility(
                visible = !isSelectionMode,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                PrimaryTabRow(
                    selectedTabIndex = activeTab.ordinal,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clip(RoundedCornerShape(24.dp))
                ) {
                    Tab(
                        selected = activeTab == AlarmScreenTab.ALARMS,
                        onClick = { activeTab = AlarmScreenTab.ALARMS },
                        text = { Text("Alarms") }
                    )
                    Tab(
                        selected = activeTab == AlarmScreenTab.STATS,
                        onClick = {
                            exitSelectionMode()
                            activeTab = AlarmScreenTab.STATS
                        },
                        text = { Text("Stats") }
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                        (fadeIn(animationSpec = tween(300)) + slideInHorizontally { direction * it / 4 })
                            .togetherWith(fadeOut(animationSpec = tween(300)) + slideOutHorizontally { -direction * it / 4 })
                    },
                    label = "AlarmTabContent"
                ) { tab ->
                    if (tab == AlarmScreenTab.STATS) {
                        AlarmStatsTabContent(
                            entries = wakeHistoryEntries,
                            contentPadding = PaddingValues(
                                top = 16.dp,
                                bottom = innerPadding.calculateBottomPadding() + 96.dp
                            )
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            userScrollEnabled = !isExiting,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            contentPadding = PaddingValues(
                                top = 12.dp,
                                bottom = innerPadding.calculateBottomPadding() + 96.dp
                            )
                        ) {
            if (alarmList.isEmpty()) {
                item(key = "empty_state") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 80.dp)
                            .then(Modifier.onboardingAnchor("alarm.master_switch")),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ZenithIcon(
                                symbol = ZenithIcons.Alarm,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = strings.t(StringKey.Alarm.noAlarms),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = strings.t(StringKey.Alarm.tapToAdd),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            } else {
                item(key = "sort_header") {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isSelectionMode,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.t(StringKey.Alarm.sortBy),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            ZenithToggleButtonGroup(
                                modifier = Modifier.width(180.dp),
                                size = ZenithButtonSize.Medium,
                                options = listOf(
                                    ZenithToggleOption(
                                        icon = if (sortType == AlarmSortType.TIME) ZenithIcons.Schedule else ZenithIcons.Schedule,
                                    ),
                                    ZenithToggleOption(
                                        icon = if (sortType == AlarmSortType.NAME) ZenithIcons.SortByAlpha else ZenithIcons.SortByAlpha,
                                    ),
                                    ZenithToggleOption(
                                        icon = if (sortType == AlarmSortType.CLOSEST) ZenithIcons.NotificationsActive else ZenithIcons.NotificationsActive,
                                    )
                                ),
                                selectedIndices = setOf(
                                    when (sortType) {
                                        AlarmSortType.TIME -> 0
                                        AlarmSortType.NAME -> 1
                                        AlarmSortType.CLOSEST -> 2
                                    }
                                ),
                                onToggle = { index ->
                                    sortType = when (index) {
                                        0 -> AlarmSortType.TIME
                                        1 -> AlarmSortType.NAME
                                        else -> AlarmSortType.CLOSEST
                                    }
                                }
                            )
                        }
                    }
                }

                val total = alarmList.size
                itemsIndexed(alarmList, key = { _, alarm -> alarm.id }) { index, alarm ->
                    val isSelected = alarm.id in selectedAlarmIds
                    val isActuallyActiveToday = alarm.enabled && prefs.alarmMasterEnabled && 
                                               (alarm.days.isEmpty() || alarm.days.contains(today))
                    
    val isHighlighted = isSelected || isActuallyActiveToday

                    val topStartRadius by animateDpAsState(
                        targetValue = if (isHighlighted || total == 1 || index == 0) 24.dp else 8.dp,
                        label = "topStartRadius"
                    )
                    val topEndRadius by animateDpAsState(
                        targetValue = if (isHighlighted || total == 1 || index == 0) 24.dp else 8.dp,
                        label = "topEndRadius"
                    )
                    val bottomStartRadius by animateDpAsState(
                        targetValue = if (isHighlighted || total == 1 || index == total - 1) 24.dp else 8.dp,
                        label = "bottomStartRadius"
                    )
                    val bottomEndRadius by animateDpAsState(
                        targetValue = if (isHighlighted || total == 1 || index == total - 1) 24.dp else 8.dp,
                        label = "bottomEndRadius"
                    )

                    val animatedShape = RoundedCornerShape(
                        topStart = topStartRadius,
                        topEnd = topEndRadius,
                        bottomStart = bottomStartRadius,
                        bottomEnd = bottomEndRadius
                    )

                    Column(
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = spring(stiffness = Spring.StiffnessLow),
                                fadeOutSpec = spring(stiffness = Spring.StiffnessLow),
                                placementSpec = spring(
                                    dampingRatio = 0.8f,
                                    stiffness = Spring.StiffnessLow
                                )
                            )
                            .then(
                                if (index == 0) Modifier.onboardingAnchor("alarm.master_switch")
                                else Modifier
                            )
                    ) {
                        SwipeableItemContainer(
                            onEdit = {
                                editingAlarm = alarm
                            },
                            onDelete = {
                                pendingSwipeDelete = alarm
                            },
                            shape = animatedShape,
                            enabled = !isSelectionMode
                        ) {
                            AlarmListItem(
                                alarm = alarm,
                                masterEnabled = prefs.alarmMasterEnabled,
                                shape = animatedShape,
                                isSelectionMode = isSelectionMode,
                                isSelected = isSelected,
                                onToggle = { enabled ->
                                    if (isSelectionMode) {
                                        toggleSelection(alarm.id)
                                    } else {
                                        scope.launch {
                                            preferencesRepository.updateAlarm(alarm.copy(enabled = enabled))
                                            withContext(Dispatchers.IO) {
                                                rescheduleAlarms(context, preferencesRepository, prefs.alarmMasterEnabled)
                                            }
                                        }
                                    }
                                },
                                onClick = {
                                    if (isSelectionMode) {
                                        toggleSelection(alarm.id)
                                    } else {
                                        editingAlarm = alarm
                                    }
                                },
                                onLongClick = if (!isSelectionMode) {
                                    {
                                        isSelectionMode = true
                                        selectedAlarmIds = setOf(alarm.id)
                                    }
                                } else null
                            )
                        }
                        if (index < alarmList.lastIndex) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(MaterialTheme.colorScheme.surface, Color.Transparent)
                            )
                        )
                )
            }
        }

        AnimatedVisibility(
            visible = isSelectionMode,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionTopBar(
                    selectedCount = selectedAlarmIds.size,
                    totalCount = alarmList.size,
                    onClose = { exitSelectionMode() },
                    onSelectAll = { selectAll() },
                    onDuplicate = { duplicateSelected() },
                    onDelete = { showDeleteConfirmation = true },
                    innerPadding = innerPadding
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = !isSelectionMode && activeTab == AlarmScreenTab.ALARMS,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = innerPadding.calculateBottomPadding() + 24.dp),
                enter = scaleIn(
                    initialScale = 0.5f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                ) + fadeIn(),
                exit = scaleOut(
                    targetScale = 0.5f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut()
            ) {
                val fabShape = RoundedCornerShape(28.dp)
                MediumFloatingActionButton(
                    onClick = { openNewAlarm() },
                    modifier = if (liquidGlassEnabled) {
                        Modifier.zenithLiquidGlass(
                            shape = { fabShape },
                            backdrop = alarmBackdrop,
                            refractionHeight = 16.dp,
                            refractionAmount = 24.dp,
                            surfaceTint = MaterialTheme.colorScheme.primaryContainer.copy(
                                alpha = if (isDarkSurface) 0.42f else 0.54f
                            )
                        )
                    } else {
                        Modifier
                    },
                    containerColor = if (liquidGlassEnabled) Color.Transparent else MaterialTheme.colorScheme.primaryContainer,
                    elevation = if (liquidGlassEnabled) {
                        FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
                    } else {
                        FloatingActionButtonDefaults.elevation()
                    },
                    shape = fabShape,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    ZenithIcon(
                        ZenithIcons.Add,
                        contentDescription = strings.t(StringKey.Alarm.addAlarm),
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        if (showTimePicker) {
            val currentAlarm = editingAlarm ?: newAlarm
            if (currentAlarm != null) {
                TimePickerDialog(
                    initialTime = currentAlarm.timeString,
                    onDismiss = { showTimePicker = false },
                    onTimeSelected = { time ->
                        val parts = time.split(":")
                        val updated = currentAlarm.copy(hour = parts[0].toInt(), minute = parts[1].toInt())
                        if (editingAlarm != null) {
                            editingAlarm = updated
                        } else {
                            newAlarm = updated
                        }
                        showTimePicker = false
                    }
                )
            }
        }

        val currentEditing = editingAlarm
        if (currentEditing != null) {
            AlarmItemSettingsBottomSheet(
                alarmName = currentEditing.name,
                soundUri = currentEditing.soundUri,
                soundList = currentEditing.soundList,
                playedSoundIds = currentEditing.playedSoundIds,
                soundEnabled = currentEditing.soundEnabled,
                autoRepeatEnabled = currentEditing.autoRepeatEnabled,
                selectedDays = currentEditing.days,
                vibrateEnabled = currentEditing.vibrateEnabled,
                snoozeDurationMinutes = currentEditing.snoozeDurationMinutes,
                snoozeMaxCount = currentEditing.snoozeMaxCount,
                gradualVolumeEnabled = currentEditing.gradualVolumeEnabled,
                gradualVolumeDurationSeconds = currentEditing.gradualVolumeDurationSeconds,
                mathChallengeEnabled = currentEditing.mathChallengeEnabled,
                alarmVolume = currentEditing.alarmVolume,
                ttsEnabled = currentEditing.ttsEnabled,
                ttsCustomPhrase = currentEditing.ttsCustomPhrase,
                ttsLanguage = currentEditing.ttsLanguage,
                ttsTalkAfterSeconds = currentEditing.ttsTalkAfterSeconds,
                ttsRepeatCount = currentEditing.ttsRepeatCount,
                ttsIntervalSeconds = currentEditing.ttsIntervalSeconds,
                preventVolumeDrop = currentEditing.preventVolumeDrop,
                wakeUpAppPackageNames = currentEditing.wakeUpAppPackageNames,
                wakeUpAppDurationSeconds = currentEditing.wakeUpAppDurationSeconds,
                dismissTaskTypeNames = currentEditing.dismissTaskTypeNames,
                neuroWakeConfig = currentEditing.neuroWakeConfig,
                pausePointQrCodeCount = prefs.pausePointQrCodeCount,
                pausePointNfcTagCount = prefs.pausePointNfcTagCount,
                initialAlarmId = currentEditing.id,
                alarmSecond = currentEditing.second,
                existingAlarms = allAlarms,
                bedtimeEnabled = prefs.bedtimeEnabled,
                bedtimeStartTime = prefs.bedtimeStartTime,
                bedtimeEndTime = prefs.bedtimeEndTime,
                onTestAlarm = { draft ->
                    AlarmOverlayActivity.startTest(
                        context,
                        draft.timeString,
                        preferencesRepository.serializeAlarms(listOf(draft))
                    )
                },
                onDismiss = { editingAlarm = null },
                onSave = { name, soundUri, soundList, soundEnabled, autoRepeatEnabled, selectedDays, vibrateEnabled, snoozeDurationMinutes, snoozeMaxCount, gradualVolumeEnabled, gradualVolumeDurationSeconds, mathChallengeEnabled, alarmVolume, ttsEnabled, ttsCustomPhrase, ttsLanguage, ttsTalkAfterSeconds, ttsRepeatCount, ttsIntervalSeconds, preventVolumeDrop, wakeUpAppPackageNames, wakeUpAppDurationSeconds, dismissTaskTypeNames, neuroWakeConfig, resolvedHour, resolvedMinute, resolvedSecond ->
                    val original = alarmList.find { it.id == currentEditing.id }
                    val timeChanged = original != null && (original.hour != resolvedHour || original.minute != resolvedMinute || original.second != resolvedSecond)
                    val daysChanged = original != null && original.days != selectedDays
                    if (original != null && timeChanged) {
                        withContext(Dispatchers.IO) {
                            try {
                                AlarmBroadcastReceiver.cancelAlarm(context, original.timeString, original.id)
                            } catch (_: Exception) { }
                        }
                    }
                    val validIds = soundList.map { it.id }.toSet()
                    preferencesRepository.updateAlarm(
                        currentEditing.copy(
                            hour = resolvedHour,
                            minute = resolvedMinute,
                            second = resolvedSecond,
                            name = name,
                            soundUri = soundUri,
                            soundList = soundList,
                            playedSoundIds = currentEditing.playedSoundIds.intersect(validIds),
                            soundEnabled = soundEnabled,
                            autoRepeatEnabled = autoRepeatEnabled,
                            days = selectedDays,
                            vibrateEnabled = vibrateEnabled,
                            snoozeDurationMinutes = snoozeDurationMinutes,
                            snoozeMaxCount = snoozeMaxCount,
                            gradualVolumeEnabled = gradualVolumeEnabled,
                            gradualVolumeDurationSeconds = gradualVolumeDurationSeconds,
                            mathChallengeEnabled = mathChallengeEnabled,
                            alarmVolume = alarmVolume,
                            ttsEnabled = ttsEnabled,
                            ttsCustomPhrase = ttsCustomPhrase,
                            ttsLanguage = ttsLanguage,
                            ttsTalkAfterSeconds = ttsTalkAfterSeconds,
                            ttsRepeatCount = ttsRepeatCount,
                            ttsIntervalSeconds = ttsIntervalSeconds,
                            preventVolumeDrop = preventVolumeDrop,
                            wakeUpAppPackageNames = wakeUpAppPackageNames,
                            wakeUpAppDurationSeconds = wakeUpAppDurationSeconds,
                            dismissTaskTypeNames = dismissTaskTypeNames,
                            neuroWakeConfig = neuroWakeConfig,
                            enabled = if (timeChanged || daysChanged) true else currentEditing.enabled
                        )
                    )
                    withContext(Dispatchers.IO) {
                        rescheduleAlarms(context, preferencesRepository, prefs.alarmMasterEnabled)
                    }
                },
                onTimeClick = { showTimePicker = true },
                onTimeChanged = { h, m, s ->
                    editingAlarm = currentEditing.copy(hour = h, minute = m, second = s)
                },
                alarmTimeText = currentEditing.timeString
            )
        }

        val currentNew = newAlarm
        if (currentNew != null) {
            AlarmItemSettingsBottomSheet(
                alarmName = currentNew.name,
                soundUri = currentNew.soundUri,
                soundList = currentNew.soundList,
                playedSoundIds = currentNew.playedSoundIds,
                soundEnabled = currentNew.soundEnabled,
                autoRepeatEnabled = currentNew.autoRepeatEnabled,
                selectedDays = currentNew.days,
                vibrateEnabled = currentNew.vibrateEnabled,
                snoozeDurationMinutes = currentNew.snoozeDurationMinutes,
                snoozeMaxCount = currentNew.snoozeMaxCount,
                gradualVolumeEnabled = currentNew.gradualVolumeEnabled,
                gradualVolumeDurationSeconds = currentNew.gradualVolumeDurationSeconds,
                mathChallengeEnabled = currentNew.mathChallengeEnabled,
                alarmVolume = currentNew.alarmVolume,
                ttsEnabled = currentNew.ttsEnabled,
                ttsCustomPhrase = currentNew.ttsCustomPhrase,
                ttsLanguage = currentNew.ttsLanguage,
                ttsTalkAfterSeconds = currentNew.ttsTalkAfterSeconds,
                ttsRepeatCount = currentNew.ttsRepeatCount,
                ttsIntervalSeconds = currentNew.ttsIntervalSeconds,
                preventVolumeDrop = currentNew.preventVolumeDrop,
                wakeUpAppPackageNames = currentNew.wakeUpAppPackageNames,
                wakeUpAppDurationSeconds = currentNew.wakeUpAppDurationSeconds,
                dismissTaskTypeNames = currentNew.dismissTaskTypeNames,
                neuroWakeConfig = currentNew.neuroWakeConfig,
                pausePointQrCodeCount = prefs.pausePointQrCodeCount,
                pausePointNfcTagCount = prefs.pausePointNfcTagCount,
                initialAlarmId = currentNew.id,
                alarmSecond = currentNew.second,
                existingAlarms = allAlarms,
                bedtimeEnabled = prefs.bedtimeEnabled,
                bedtimeStartTime = prefs.bedtimeStartTime,
                bedtimeEndTime = prefs.bedtimeEndTime,
                onTestAlarm = { draft ->
                    AlarmOverlayActivity.startTest(
                        context,
                        draft.timeString,
                        preferencesRepository.serializeAlarms(listOf(draft))
                    )
                },
                onDismiss = { newAlarm = null },
                onSave = { name, soundUri, soundList, soundEnabled, autoRepeatEnabled, selectedDays, vibrateEnabled, snoozeDurationMinutes, snoozeMaxCount, gradualVolumeEnabled, gradualVolumeDurationSeconds, mathChallengeEnabled, alarmVolume, ttsEnabled, ttsCustomPhrase, ttsLanguage, ttsTalkAfterSeconds, ttsRepeatCount, ttsIntervalSeconds, preventVolumeDrop, wakeUpAppPackageNames, wakeUpAppDurationSeconds, dismissTaskTypeNames, neuroWakeConfig, resolvedHour, resolvedMinute, resolvedSecond ->
                    preferencesRepository.addAlarm(
                        currentNew.copy(
                            hour = resolvedHour,
                            minute = resolvedMinute,
                            second = resolvedSecond,
                            name = name,
                            soundUri = soundUri,
                            soundList = soundList,
                            playedSoundIds = emptySet(),
                            soundEnabled = soundEnabled,
                            autoRepeatEnabled = autoRepeatEnabled,
                            days = selectedDays,
                            vibrateEnabled = vibrateEnabled,
                            snoozeDurationMinutes = snoozeDurationMinutes,
                            snoozeMaxCount = snoozeMaxCount,
                            gradualVolumeEnabled = gradualVolumeEnabled,
                            gradualVolumeDurationSeconds = gradualVolumeDurationSeconds,
                            mathChallengeEnabled = mathChallengeEnabled,
                            alarmVolume = alarmVolume,
                            ttsEnabled = ttsEnabled,
                            ttsCustomPhrase = ttsCustomPhrase,
                            ttsLanguage = ttsLanguage,
                            ttsTalkAfterSeconds = ttsTalkAfterSeconds,
                            ttsRepeatCount = ttsRepeatCount,
                            ttsIntervalSeconds = ttsIntervalSeconds,
                            preventVolumeDrop = preventVolumeDrop,
                            wakeUpAppPackageNames = wakeUpAppPackageNames,
                            wakeUpAppDurationSeconds = wakeUpAppDurationSeconds,
                            dismissTaskTypeNames = dismissTaskTypeNames,
                            neuroWakeConfig = neuroWakeConfig
                        )
                    )
                    withContext(Dispatchers.IO) {
                        rescheduleAlarms(context, preferencesRepository, prefs.alarmMasterEnabled)
                    }
                    newAlarm = null
                },
                onTimeClick = { showTimePicker = true },
                onTimeChanged = { h, m, s ->
                    newAlarm = currentNew.copy(hour = h, minute = m, second = s)
                },
                alarmTimeText = currentNew.timeString
            )
        }

        if (showDeleteConfirmation) {
            ConfirmBottomSheet(
                onDismiss = { showDeleteConfirmation = false },
                onConfirm = {
                    deleteSelected()
                    showDeleteConfirmation = false
                },
                leverCount = 3,
                showTimeSelection = false
            )
        }

        if (pendingSwipeDelete != null) {
            ConfirmBottomSheet(
                onDismiss = { pendingSwipeDelete = null },
                onConfirm = {
                    val target = pendingSwipeDelete
                    pendingSwipeDelete = null
                    if (target != null) {
                        scope.launch {
                            try {
                                AlarmBroadcastReceiver.cancelAlarm(context, target.timeString, target.id)
                            } catch (_: Exception) { }
                            preferencesRepository.deleteAlarm(target.id)
                            withContext(Dispatchers.IO) {
                                rescheduleAlarms(context, preferencesRepository, prefs.alarmMasterEnabled)
                            }
                        }
                    }
                },
                leverCount = 3,
                showTimeSelection = false
            )
        }
    }
}

@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    totalCount: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    innerPadding: PaddingValues
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 4.dp,
                end = 4.dp,
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = 4.dp
            )
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed) 0.92f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
            label = "SelectScale"
        )

        IconButton(
            onClick = onClose,
            modifier = Modifier
                .padding(start = 8.dp)
                .clip(CircleShape)
                .scale(scale),
            interactionSource = interactionSource
        ) {
            ZenithIcon(
                symbol = ZenithIcons.Close,
                contentDescription = strings.t(StringKey.Alarm.closeSelection),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = strings.t(StringKey.Alarm.selectedCount, selectedCount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )

        IconButton(
            onClick = onSelectAll,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
        ) {
            ZenithIcon(
                symbol = if (selectedCount == totalCount) ZenithIcons.Deselect else ZenithIcons.SelectAll,
                contentDescription = if (selectedCount == totalCount) strings.t(StringKey.Alarm.deselectAll) else strings.t(StringKey.Alarm.selectAll),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        IconButton(
            onClick = onDuplicate,
            enabled = selectedCount > 0,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
        ) {
            ZenithIcon(
                symbol = ZenithIcons.ContentCopy,
                contentDescription = strings.t(StringKey.Alarm.duplicateSelected),
                tint = if (selectedCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            )
        }

        IconButton(
            onClick = onDelete,
            enabled = selectedCount > 0,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
        ) {
            ZenithIcon(
                symbol = ZenithIcons.Delete,
                contentDescription = strings.t(StringKey.Alarm.deleteSelected),
                tint = if (selectedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlarmListItem(
    alarm: AlarmItem,
    masterEnabled: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val enabled = alarm.enabled && masterEnabled
    val strings = LocalAppStrings.current
    val today = remember { java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) }
    val isActuallyActiveToday = enabled && (alarm.days.isEmpty() || alarm.days.contains(today))
    val isHighlighted = isSelected || isActuallyActiveToday
    val isEnabledButInactive = alarm.enabled && !isActuallyActiveToday
    val haptic = LocalHapticFeedback.current

    val timeUntilMillis = remember(alarm, masterEnabled) {
        if (!enabled) -1L else {
            val now = java.util.Calendar.getInstance()
            val alarmCal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, alarm.hour)
                set(java.util.Calendar.MINUTE, alarm.minute)
                set(java.util.Calendar.SECOND, alarm.second)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            if (alarm.days.isEmpty()) {
                if (alarmCal.before(now)) alarmCal.add(java.util.Calendar.DAY_OF_YEAR, 1)
            } else {
                var found = false
                for (i in 0..7) {
                    val dayOfWeek = alarmCal.get(java.util.Calendar.DAY_OF_WEEK)
                    if (alarm.days.contains(dayOfWeek) && alarmCal.after(now)) {
                        found = true
                        break
                    }
                    alarmCal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                }
                if (!found) return@remember -1L
            }
            alarmCal.timeInMillis - now.timeInMillis
        }
    }
    val showCountdown = timeUntilMillis in 0 until (12 * 3600 * 1000L)

    val containerColor by animateColorAsState(
        targetValue = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "alarmItemColor"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = isSelectionMode,
                enter = expandHorizontally(
                    expandFrom = Alignment.Start,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn() + scaleIn(
                    initialScale = 0.7f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                exit = shrinkHorizontally(
                    shrinkTowards = Alignment.Start,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut() + scaleOut(
                    targetScale = 0.7f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                )
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggle(it) },
                    modifier = Modifier.padding(end = 12.dp),
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        uncheckedColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = alarm.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                        color = if (isHighlighted) MaterialTheme.colorScheme.onPrimaryContainer
                                else if (isEnabledButInactive) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                    if (showCountdown) {
                        Surface(
                            shape = CircleShape,
                            color = if (isHighlighted) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f)
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            val hours = timeUntilMillis / (3600 * 1000)
                            val minutes = (timeUntilMillis % (3600 * 1000)) / (60 * 1000)
                            val countdownText = if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"

                            Text(
                                text = strings.t(StringKey.Alarm.inCountdown, countdownText),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                color = if (isHighlighted) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                Text(
                    text = com.etrisad.zenith.util.DateTimeUtils.formatClockTime(alarm.hour, alarm.minute, is24Hour),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black,
                    color = if (isHighlighted) MaterialTheme.colorScheme.onPrimaryContainer
                            else if (isEnabledButInactive) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
                if (alarm.days.isNotEmpty()) {
                    Text(
                        text = alarm.daysLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (isHighlighted) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                else if (isEnabledButInactive) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }

            AnimatedVisibility(
                visible = !isSelectionMode,
                enter = expandHorizontally(
                    expandFrom = Alignment.End,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(),
                exit = shrinkHorizontally(
                    shrinkTowards = Alignment.End,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut()
            ) {
                val activeIcons = buildList {
                    if (alarm.neuroWakeConfig.enabled) {
                        add(
                            Triple(
                                ZenithIcons.Psychology,
                                "Sentinel Neuro-Wake",
                                if (isHighlighted) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                            )
                        )
                    }
                    if (alarm.vibrateEnabled) {
                        add(
                            Triple(
                                ZenithIcons.Vibration,
                                null,
                                if (isHighlighted) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                    if (alarm.autoRepeatEnabled) {
                        add(
                            Triple(
                                ZenithIcons.Repeat,
                                null,
                                if (isHighlighted) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                    if (alarm.dismissTaskTypeNames.isNotEmpty() || alarm.mathChallengeEnabled) {
                        add(
                            Triple(
                                ZenithIcons.Extension,
                                strings.t(StringKey.Alarm.dismissMission),
                                if (isHighlighted) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
                if (activeIcons.isNotEmpty()) {
                    val columns = maxOf(2, (activeIcons.size + 1) / 2)
                    val rows = activeIcons.chunked(columns)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        rows.forEach { rowIcons ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowIcons.forEach { (symbol, desc, tint) ->
                                    ZenithIcon(
                                        symbol = symbol,
                                        contentDescription = desc,
                                        modifier = Modifier.size(16.dp),
                                        tint = tint
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !isSelectionMode,
                enter = expandHorizontally(
                    expandFrom = Alignment.Start,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(),
                exit = shrinkHorizontally(
                    shrinkTowards = Alignment.Start,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut()
            ) {
                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggle,
                    thumbContent = {
                        val thumbSize by animateDpAsState(
                            targetValue = if (alarm.enabled) 28.dp else 24.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "thumbSize"
                        )
                        val iconColor by animateColorAsState(
                            targetValue = if (alarm.enabled) MaterialTheme.colorScheme.primary
                                          else MaterialTheme.colorScheme.surfaceContainerHighest,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "iconColor"
                        )
                        Box(
                            modifier = Modifier.size(thumbSize),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = alarm.enabled,
                                transitionSpec = {
                                    (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                            scaleIn(
                                                initialScale = 0.5f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioHighBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            ))
                                        .togetherWith(
                                            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                                    scaleOut(
                                                        targetScale = 0.5f,
                                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                                    )
                                        )
                                },
                                label = "switchIcon"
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
}

private suspend fun rescheduleAlarms(
    context: android.content.Context,
    preferencesRepository: UserPreferencesRepository,
    masterEnabled: Boolean
) = withContext(Dispatchers.IO) {
    val alarms = preferencesRepository.getAlarmsSnapshot()
    if (!masterEnabled) {
        AlarmBroadcastReceiver.cancelAlarm(context)
        for (alarm in alarms) {
            AlarmBroadcastReceiver.cancelAlarm(context, alarm.timeString, alarm.id)
        }
        try {
            AlarmBroadcastReceiver.cancelAllAlarmNotifications(context)
        } catch (_: Exception) { }
        return@withContext
    }

    for (alarm in alarms) {
        if (!alarm.enabled) {
            AlarmBroadcastReceiver.cancelAlarm(context, alarm.timeString, alarm.id)
        }
    }
    val enabledAlarms = alarms.filter { it.enabled }
    AlarmBroadcastReceiver.rescheduleAllAlarms(context, enabledAlarms)
    try {
        AlarmBroadcastReceiver.cancelMissedAlarmNotification(context)
    } catch (_: Exception) { }
}
