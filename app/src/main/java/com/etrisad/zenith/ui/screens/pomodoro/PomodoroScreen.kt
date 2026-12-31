package com.etrisad.zenith.ui.screens.pomodoro

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.data.preferences.PomodoroTimerMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.StreakCard
import com.etrisad.zenith.ui.components.StreakGauge
import com.etrisad.zenith.ui.viewmodel.PomodoroUiState
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.PomodoroCountUp
import com.etrisad.zenith.util.PomodoroStreak
import com.etrisad.zenith.util.PomodoroXp
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.focus.CardGroup
import com.etrisad.zenith.ui.components.focus.MultiAppIconGroup
import com.etrisad.zenith.ui.components.focus.PreferenceCategory
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.util.isAccessibilityServiceEnabled
import com.etrisad.zenith.util.isNotificationListenerEnabled
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.components.focus.MultiAppPickerBottomSheet
import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.featureContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.ui.components.focus.SettingsToggle
import com.etrisad.zenith.ui.components.focus.ZenithDropdown
import com.etrisad.zenith.ui.components.focus.ZenithScrollField
import com.etrisad.zenith.ui.components.focus.rememberZenithScrollFieldState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import com.etrisad.zenith.ui.viewmodel.PickerTab
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.PomodoroViewModel
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PomodoroScreen(
    viewModel: PomodoroViewModel,
    innerPadding: PaddingValues,
    preferencesRepository: UserPreferencesRepository,
    sharedOrigin: String? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val preferences by viewModel.userPreferences.collectAsState()
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()

    var showAppPicker by remember { mutableStateOf(false) }
    var showDisableSheet by remember { mutableStateOf(false) }
    var showPermissionSheet by remember { mutableStateOf(false) }
    var showPresetSaveSheet by remember { mutableStateOf(false) }
    var showPresetApplySheet by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }
    var pendingDeletePreset by remember { mutableStateOf<String?>(null) }

    val pomoContext = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.countUpFinishEvents.collect { result ->
            val msg = when {
                !result.saved -> strings.t(StringKey.Pomodoro.countUpUnderOneMin)
                result.wasCapped -> strings.t(
                    StringKey.Pomodoro.countUpCappedSavedSummary,
                    PomodoroCountUp.formatDuration(result.elapsedMillis),
                    result.awardedXp
                )
                else -> strings.t(
                    StringKey.Pomodoro.countUpSavedSummary,
                    PomodoroCountUp.formatDuration(result.elapsedMillis),
                    result.awardedXp
                )
            }
            Toast.makeText(pomoContext, msg, Toast.LENGTH_SHORT).show()
        }
    }
    fun startWithPreflight() {
        if (uiState.relaxedMode) {
            viewModel.startSession()
            return
        }
        val hasOverlay = Settings.canDrawOverlays(pomoContext)
        val hasAccessibility = isAccessibilityServiceEnabled(pomoContext)
        val hasNotificationListener = isNotificationListenerEnabled(pomoContext)
        if (!hasOverlay || !hasAccessibility || !hasNotificationListener) {
            showPermissionSheet = true
        } else {
            viewModel.startSession()
        }
    }

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        label = "containerColor"
    )

    val sharedKey = remember(sharedOrigin) {
        featureContainerSharedKey("pomodoro", sharedOrigin)
    }

    SharedScreenContainer(key = sharedKey) { isExiting ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .sharedSkipToLookaheadSize(),
            userScrollEnabled = !isExiting,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 220.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "status") {
                val longBreakEvery = uiState.sessionsBeforeLongBreak.coerceAtLeast(1)
                val isLongBreak = uiState.isBreakActive && uiState.currentSessionNumber % longBreakEvery == 0
                val heroSize by animateDpAsState(
                    targetValue = if (uiState.isSessionActive) 320.dp else 240.dp,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "PomodoroHeroSize"
                )
                AnimatedVisibility(
                    visible = uiState.isSessionActive,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Spacer(modifier = Modifier.height(48.dp))
                }
                AnimatedContent(
                    targetState = uiState.isSessionActive,
                    transitionSpec = {
                        (fadeIn(spring(stiffness = Spring.StiffnessLow)) +
                            scaleIn(
                                initialScale = 0.9f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            ) + slideInVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            ) { it / 6 }) togetherWith
                            (fadeOut(spring(stiffness = Spring.StiffnessLow)) +
                                scaleOut(
                                    targetScale = 0.9f,
                                    animationSpec = spring(stiffness = Spring.StiffnessLow)
                                ) + slideOutVertically(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessLow
                                    )
                                ) { -it / 6 })
                    },
                    label = "PomodoroStatusMorph"
                ) {
                    PomodoroStatusProgress(
                        remainingSessionMillis = if (uiState.isSessionActive) uiState.remainingSessionMillis else uiState.sessionDurationMinutes * 60000L,
                        remainingBreakMillis = if (uiState.isSessionActive) uiState.remainingBreakMillis else uiState.breakDurationMinutes * 60000L,
                        totalSessionMillis = uiState.sessionDurationMinutes * 60000L,
                        totalBreakMillis = (if (isLongBreak) uiState.longBreakDurationMinutes else uiState.breakDurationMinutes) * 60000L,
                        isBreakActive = uiState.isBreakActive,
                        isPaused = uiState.isPaused,
                        currentSession = uiState.currentSessionNumber,
                        totalSessions = uiState.sessionCount,
                        isPreview = !uiState.isSessionActive,
                        isLongBreak = isLongBreak,
                        isCountUp = uiState.timerMode == PomodoroTimerMode.COUNT_UP,
                        elapsedSessionMillis = uiState.elapsedSessionMillis,
                        circleSize = heroSize
                    )
                }
            }

            if (uiState.isSessionActive && !uiState.isBreakActive && uiState.faceDownOnly) {
                item(key = "pomodoro_face_down_banner") {
                    val faceDownState by com.etrisad.zenith.service.FaceDownSessionCoordinator.uiState.collectAsState()
                    val statusText = when {
                        faceDownState.isPomodoroInGracePeriod -> "Phone lifted — pausing in 5s…"
                        faceDownState.isPomodoroWaitingForFaceDown -> "Paused — place phone face-down to count"
                        else -> "Face-down mode active"
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = if (faceDownState.isPomodoroWaitingForFaceDown || faceDownState.isPomodoroInGracePeriod) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            containerColor
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Smartphone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (!uiState.isSessionActive) {
                item(key = "settings") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ZenithToggleButtonGroup(
                            options = listOf(
                                ZenithToggleOption(
                                    text = strings.t(StringKey.Pomodoro.modeCountdown),
                                    icon = ZenithIcons.HourglassTop
                                ),
                                ZenithToggleOption(
                                    text = strings.t(StringKey.Pomodoro.modeCountUp),
                                    icon = ZenithIcons.Timer
                                )
                            ),
                            selectedIndices = setOf(if (uiState.timerMode == PomodoroTimerMode.COUNT_UP) 1 else 0),
                            onToggle = { index ->
                                viewModel.setTimerMode(
                                    if (index == 1) PomodoroTimerMode.COUNT_UP else PomodoroTimerMode.COUNTDOWN
                                )
                            },
                            size = ZenithButtonSize.Large,
                            isShowingCheck = false
                        )
                        AnimatedVisibility(
                            visible = uiState.timerMode == PomodoroTimerMode.COUNTDOWN,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(12.dp))
                                TimeSettingsCard(
                                    sessionDuration = uiState.sessionDurationMinutes,
                                    breakDuration = uiState.breakDurationMinutes,
                                    longBreakDuration = uiState.longBreakDurationMinutes,
                                    sessionCount = uiState.sessionCount,
                                    sessionsBeforeLongBreak = uiState.sessionsBeforeLongBreak,
                                    onSessionDurationChange = { viewModel.setSessionDurationMinutes(it) },
                                    onBreakDurationChange = { viewModel.setBreakDurationMinutes(it) },
                                    onLongBreakDurationChange = { viewModel.setLongBreakDurationMinutes(it) },
                                    onSessionCountChange = { viewModel.setSessionCount(it) },
                                    onSessionsBeforeLongBreakChange = { viewModel.setSessionsBeforeLongBreak(it) },
                                    containerColor = containerColor
                                )
                            }
                        }
                    }
                }

                item(key = "stats_and_streak") {
                    Column {
                        PreferenceCategory(title = strings.t(StringKey.Pomodoro.statistics))
                        PomodoroStatsSection(
                            viewModel = viewModel,
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                        )
                        PomodoroStreakCard(
                            currentStreak = preferences.pomodoroCurrentStreak,
                            bestStreak = preferences.pomodoroBestStreak,
                            lastStreakDate = preferences.pomodoroLastStreakDate,
                            dayStartHour = preferences.dayStartHour,
                            dayStartMinute = preferences.dayStartMinute,
                            expressiveColors = preferences.expressiveColors,
                            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                        )
                    }
                }
            }

            if (!uiState.isSessionActive) {
                item(key = "app_selection") {
                    AppSelectionCard(
                        allowedPackages = uiState.allowedPackages,
                        maxSelection = uiState.maxSelection,
                        blockAllowedApps = uiState.blockAllowedApps,
                        pauseable = uiState.pauseable,
                        relaxedMode = uiState.relaxedMode,
                        strictLockMode = uiState.strictLockMode,
                        faceDownOnly = uiState.faceDownOnly,
                        presetsJson = uiState.presetsJson,
                        onAppPickerClick = { showAppPicker = true },
                        onBlockAllowedAppsChange = { viewModel.setBlockAllowedApps(it) },
                        onPauseableChange = { viewModel.setPauseable(it) },
                        onRelaxedModeChange = { viewModel.setRelaxedMode(it) },
                        onStrictLockModeChange = { viewModel.setStrictLockMode(it) },
                        onFaceDownOnlyChange = { viewModel.setFaceDownOnly(it) },
                        onMaxSelectionChange = { viewModel.setMaxSelection(it) },
                        onSavePreset = { presetNameInput = ""; showPresetSaveSheet = true },
                        onApplyPreset = { showPresetApplySheet = true },
                        onDeletePreset = { pendingDeletePreset = it },
                        onApplyPresetPackages = { viewModel.applyPreset(it) },
                        containerColor = containerColor,
                        viewModel = viewModel
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(androidx.compose.ui.graphics.Color.Transparent, MaterialTheme.colorScheme.surface),
                        startY = 0f,
                        endY = 50f
                    )
                )
                .padding(horizontal = 24.dp)
                .padding(bottom = innerPadding.calculateBottomPadding() + 16.dp)
                .navigationBarsPadding()
        ) {
            AnimatedContent(
                targetState = uiState.isSessionActive,
                transitionSpec = {
                    (fadeIn() + expandVertically()) togetherWith
                        (fadeOut() + shrinkVertically())
                },
                label = "PomodoroButtonsMorph"
            ) { sessionActive ->
                if (!sessionActive) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PomodoroXpInfoCard(
                            uiState = uiState,
                            preferences = preferences
                        )
                        ZenithButton(
                            onClick = { startWithPreflight() },
                            text = strings.t(StringKey.Pomodoro.startFocus),
                            icon = ZenithIcons.PlayArrow,
                            size = ZenithButtonSize.ExtraLarge,
                            fillMaxWidth = true
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (uiState.pauseable) {
                            AnimatedContent(
                                targetState = uiState.isPaused,
                                transitionSpec = {
                                    (fadeIn() + scaleIn(initialScale = 0.95f))
                                        .togetherWith(fadeOut() + scaleOut(targetScale = 0.95f))
                                },
                                label = "PomodoroPauseSwap"
                            ) { paused ->
                                ZenithButton(
                                    onClick = {
                                        if (paused) viewModel.resumeSession()
                                        else viewModel.pauseSession()
                                    },
                                    text = if (paused) strings.t(StringKey.Pomodoro.resumeSession) else strings.t(StringKey.Pomodoro.pauseSession),
                                    icon = if (paused) ZenithIcons.PlayArrow else ZenithIcons.Pause,
                                    type = if (paused) ZenithButtonType.Filled else ZenithButtonType.Outlined,
                                    containerColor = if (paused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = if (paused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiaryContainer,
                                    size = ZenithButtonSize.Large,
                                    fillMaxWidth = true
                                )
                            }
                        }

                    val isCountUp = uiState.timerMode == PomodoroTimerMode.COUNT_UP
                    if (uiState.isBreakActive && !isCountUp) {
                        ZenithButton(
                            onClick = { viewModel.skipToNextSession() },
                            text = if (uiState.currentSessionNumber >= uiState.sessionCount) strings.t(StringKey.Pomodoro.skipToEnd) else strings.t(StringKey.Pomodoro.skipBreak),
                            icon = ZenithIcons.SkipNext,
                            type = ZenithButtonType.Text,
                            size = ZenithButtonSize.Large,
                            fillMaxWidth = true
                        )
                    }

                    if (isCountUp) {
                        val canSave = PomodoroCountUp.shouldSave(uiState.elapsedSessionMillis)
                        ZenithButton(
                            onClick = {
                                if (uiState.relaxedMode) {
                                    viewModel.finishCountUpSession()
                                } else {
                                    showDisableSheet = true
                                }
                            },
                            text = if (canSave) strings.t(StringKey.Pomodoro.finishAndSave) else strings.t(StringKey.Pomodoro.stopFocus),
                            icon = if (canSave) ZenithIcons.Check else ZenithIcons.Stop,
                            type = if (canSave) ZenithButtonType.Tonal else ZenithButtonType.Text,
                            size = ZenithButtonSize.Large,
                            containerColor = if (canSave) MaterialTheme.colorScheme.primaryContainer else null,
                            contentColor = if (canSave) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error,
                            fillMaxWidth = true
                        )
                    } else {
                        ZenithButton(
                            onClick = { showDisableSheet = true },
                            text = if (uiState.currentSessionNumber >= uiState.sessionCount) strings.t(StringKey.Pomodoro.endPomodoroSession) else strings.t(StringKey.Pomodoro.endSession),
                            icon = ZenithIcons.Stop,
                            type = ZenithButtonType.Text,
                            size = ZenithButtonSize.Large,
                            contentColor = MaterialTheme.colorScheme.error,
                            fillMaxWidth = true
                        )
                    }
                }
            }
        }
    }
    }

    if (showAppPicker) {
        val pickerContext = LocalContext.current
        var installedApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
        LaunchedEffect(Unit) {
            installedApps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.etrisad.zenith.util.InstalledAppsCache.getLaunchableApps(pickerContext)
                    .map { AppInfo(packageName = it.packageName, appName = it.label) }
            }
        }

        var searchQuery by remember { mutableStateOf("") }
        var tempSelection by remember { mutableStateOf(uiState.allowedPackages) }

        val pickerUiState = remember(installedApps, searchQuery, tempSelection) {
            FocusUiState(
                installedApps = installedApps,
                topApps = emptyList(),
                searchQuery = searchQuery,
                selectedAppsForSchedule = tempSelection,
                pickerTab = PickerTab.APPS
            )
        }

        MultiAppPickerBottomSheet(
            uiState = pickerUiState,
            onDismiss = { showAppPicker = false },
            onAppToggled = { pkg ->
                tempSelection = if (pkg in tempSelection) {
                    tempSelection - pkg
                } else if (tempSelection.size < uiState.maxSelection) {
                    tempSelection + pkg
                } else {
                    tempSelection
                }
            },
            onConfirm = {
                viewModel.setAllowedPackages(tempSelection)
                showAppPicker = false
            },
            onSearchQueryChange = { searchQuery = it },
            showTabs = false,
            title = strings.t(StringKey.Pomodoro.selectAllowedApps),
            maxSelection = uiState.maxSelection
        )
    }

    if (showPermissionSheet) {
        PomodoroPermissionBottomSheet(
            onDismiss = { showPermissionSheet = false },
            onStartSession = {
                showPermissionSheet = false
                viewModel.startSession()
            }
        )
    }

    if (showDisableSheet) {
        val isCountUp = uiState.timerMode == PomodoroTimerMode.COUNT_UP
        ConfirmBottomSheet(
            onDismiss = { showDisableSheet = false },
            onConfirm = {
                if (isCountUp) viewModel.finishCountUpSession() else viewModel.endSession()
                showDisableSheet = false
            },
            leverCount = if (isCountUp) 3 else 10,
            puzzleTimeoutSeconds = 10,
            showTimeSelection = false
        )
    }

    if (pendingDeletePreset != null) {
        ConfirmBottomSheet(
            onDismiss = { pendingDeletePreset = null },
            onConfirm = {
                pendingDeletePreset?.let { viewModel.deletePreset(it) }
                pendingDeletePreset = null
            },
            leverCount = 3,
            showTimeSelection = false
        )
    }

    if (showPresetSaveSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPresetSaveSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = strings.t(StringKey.Pomodoro.saveAppSelection),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.t(StringKey.Pomodoro.savePresetDesc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    placeholder = { Text(strings.t(StringKey.Pomodoro.presetPlaceholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
                Spacer(modifier = Modifier.height(24.dp))
                ZenithButton(
                    onClick = {
                        if (presetNameInput.isNotBlank()) {
                            coroutineScope.launch {
                                sheetState.hide()
                                viewModel.savePreset(presetNameInput.trim())
                                showPresetSaveSheet = false
                            }
                        }
                    },
                    text = strings.t(StringKey.Pomodoro.savePreset),
                    icon = ZenithIcons.Save,
                    fillMaxWidth = true,
                    enabled = presetNameInput.isNotBlank()
                )
                Spacer(modifier = Modifier.height(8.dp))
                ZenithButton(
                    onClick = {
                        coroutineScope.launch {
                            sheetState.hide()
                            showPresetSaveSheet = false
                        }
                    },
                    text = strings.t(StringKey.Pomodoro.cancel),
                    type = ZenithButtonType.Text,
                    fillMaxWidth = true
                )
            }
        }
    }

    if (showPresetApplySheet) {
        val presetApplySheetState = rememberModalBottomSheetState()
        val presetsMap = remember(uiState.presetsJson) { viewModel.getPresets() }
        val presetList = remember(presetsMap) { presetsMap.toList() }
        ModalBottomSheet(
            onDismissRequest = { showPresetApplySheet = false },
            sheetState = presetApplySheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = strings.t(StringKey.Pomodoro.applyPreset),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))
                
                if (presetList.isEmpty()) {
                    Text(strings.t(StringKey.Pomodoro.noPresetsSaved), modifier = Modifier.padding(vertical = 32.dp))
                } else {
                    presetList.forEachIndexed { index, pair ->
                        val name = pair.first
                        val packages = pair.second
                        
                        val shape = when {
                            presetList.size == 1 -> RoundedCornerShape(24.dp)
                            index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                            index == presetList.size - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                            else -> RoundedCornerShape(8.dp)
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .clickable {
                                    coroutineScope.launch {
                                        presetApplySheetState.hide()
                                        viewModel.applyPreset(packages)
                                        showPresetApplySheet = false
                                    }
                                },
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(strings.t(StringKey.Pomodoro.appsCount, packages.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                ZenithIcon(ZenithIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (index < presetList.size - 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun TimeSettingsCard(
    sessionDuration: Int,
    breakDuration: Int,
    longBreakDuration: Int,
    sessionCount: Int,
    sessionsBeforeLongBreak: Int,
    onSessionDurationChange: (Int) -> Unit,
    onBreakDurationChange: (Int) -> Unit,
    onLongBreakDurationChange: (Int) -> Unit,
    onSessionCountChange: (Int) -> Unit,
    onSessionsBeforeLongBreakChange: (Int) -> Unit,
    containerColor: androidx.compose.ui.graphics.Color
) {
    val strings = LocalAppStrings.current
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

    val timeAdjustmentColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TimeAdjustmentCard(
                modifier = Modifier.weight(1f),
                title = strings.t(StringKey.Pomodoro.focus),
                value = sessionDuration,
                minValue = 1,
                maxValue = maxOf(180, sessionDuration),
                onValueChange = onSessionDurationChange,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                containerColor = timeAdjustmentColor
            )
            TimeAdjustmentCard(
                modifier = Modifier.weight(1f),
                title = strings.t(StringKey.Pomodoro.breakLabel),
                value = breakDuration,
                minValue = 1,
                maxValue = maxOf(60, breakDuration),
                onValueChange = onBreakDurationChange,
                shape = middleShape,
                containerColor = timeAdjustmentColor
            )
            TimeAdjustmentCard(
                modifier = Modifier.weight(1f),
                title = strings.t(StringKey.Pomodoro.longBreak),
                value = longBreakDuration,
                minValue = 1,
                maxValue = maxOf(60, longBreakDuration),
                onValueChange = onLongBreakDurationChange,
                shape = RoundedCornerShape(topEnd = 24.dp, topStart = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                containerColor = timeAdjustmentColor
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = middleShape, containerColor = containerColor) {
            ToggleOptionRow(
                icon = ZenithIcons.Repeat,
                title = strings.t(StringKey.Pomodoro.sessions),
                subtitle = strings.t(StringKey.Pomodoro.sessionsSubtitle),
                options = listOf(2, 3, 4, 6, 8, 10),
                selected = sessionCount,
                onSelect = onSessionCountChange
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = bottomShape, containerColor = containerColor) {
            ToggleOptionRow(
                icon = ZenithIcons.HourglassEmpty,
                title = strings.t(StringKey.Pomodoro.longBreakEvery),
                subtitle = strings.t(StringKey.Pomodoro.longBreakEverySubtitle),
                options = listOf(2, 3, 4, 6, 8),
                selected = sessionsBeforeLongBreak,
                onSelect = onSessionsBeforeLongBreakChange
            )
        }
    }
}

@Composable
private fun TimeAdjustmentCard(
    modifier: Modifier = Modifier,
    title: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    onValueChange: (Int) -> Unit,
    shape: androidx.compose.ui.graphics.Shape,
    containerColor: androidx.compose.ui.graphics.Color
) {
    val safeValue = value.coerceIn(minValue, maxValue)
    val itemCount = (maxValue - minValue) + 1
    val scrollState = rememberZenithScrollFieldState(
        itemCount = itemCount,
        index = safeValue - minValue
    )

    LaunchedEffect(safeValue) {
        val targetIndex = safeValue - minValue
        if (!scrollState.isScrollInProgress && scrollState.selectedOption != targetIndex) {
            scrollState.scrollToOption(targetIndex)
        }
    }

    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.isScrollInProgress to (scrollState.selectedOption + minValue) }
            .filter { (scrolling, _) -> !scrolling }
            .distinctUntilChanged()
            .collect { (_, nextValue) ->
                if (nextValue != safeValue) onValueChange(nextValue)
            }
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            ZenithScrollField(
                state = scrollState,
                contentDescription = "Select $title between $minValue and $maxValue minutes",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                parentContainerColor = containerColor,
                showContainer = false,
                compact = true,
                valueOffset = minValue,
                fieldAccessibilityDescription = { index -> "${index + minValue} minutes" }
            )
        }
    }
}

@Composable
fun ToggleOptionRow(
    icon: MaterialSymbol,
    title: String,
    subtitle: String,
    options: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        val toggleOptions = remember(options) {
            options.map { ZenithToggleOption(text = "$it") }
        }
        val selectedIndex = remember(options, selected) { options.indexOf(selected).coerceAtLeast(0) }
        ZenithToggleButtonGroup(
            options = toggleOptions,
            selectedIndices = setOf(selectedIndex),
            onToggle = { index -> onSelect(options[index]) },
            size = ZenithButtonSize.Small,
            isInsideContainer = true
        )
    }
}

@Composable
fun AppSelectionCard(
    allowedPackages: Set<String>,
    maxSelection: Int,
    blockAllowedApps: Boolean,
    pauseable: Boolean,
    relaxedMode: Boolean,
    strictLockMode: Boolean,
    faceDownOnly: Boolean,
    presetsJson: String,
    onAppPickerClick: () -> Unit,
    onBlockAllowedAppsChange: (Boolean) -> Unit,
    onPauseableChange: (Boolean) -> Unit,
    onRelaxedModeChange: (Boolean) -> Unit,
    onStrictLockModeChange: (Boolean) -> Unit,
    onFaceDownOnlyChange: (Boolean) -> Unit,
    onMaxSelectionChange: (Int) -> Unit,
    onSavePreset: () -> Unit,
    onApplyPreset: () -> Unit,
    onDeletePreset: (String) -> Unit,
    onApplyPresetPackages: (List<String>) -> Unit,
    containerColor: androidx.compose.ui.graphics.Color,
    viewModel: PomodoroViewModel
) {
    val strings = LocalAppStrings.current
    val topShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

    Column {
        PreferenceCategory(title = strings.t(StringKey.Pomodoro.appProtection))
        CardGroup(shape = topShape, containerColor = containerColor) {
            SettingsToggle(
                title = strings.t(StringKey.Pomodoro.relaxedMode),
                description = strings.t(StringKey.Pomodoro.relaxedModeDesc),
                checked = relaxedMode,
                onCheckedChange = onRelaxedModeChange,
                icon = ZenithIcons.Spa,
                shape = topShape
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = middleShape, containerColor = containerColor, enabled = !relaxedMode) {
            SettingsToggle(
                title = strings.t(StringKey.Pomodoro.blockBehindPuzzle),
                description = strings.t(StringKey.Pomodoro.blockBehindPuzzleDesc),
                checked = blockAllowedApps,
                onCheckedChange = onBlockAllowedAppsChange,
                icon = ZenithIcons.Lock,
                shape = middleShape,
                enabled = !relaxedMode
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = middleShape, containerColor = containerColor, enabled = !relaxedMode) {
            SettingsToggle(
                title = strings.t(StringKey.Pomodoro.strictPhoneLock),
                description = strings.t(StringKey.Pomodoro.strictPhoneLockDesc),
                checked = strictLockMode,
                onCheckedChange = onStrictLockModeChange,
                icon = ZenithIcons.Lock,
                shape = middleShape,
                enabled = !relaxedMode
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = middleShape, containerColor = containerColor) {
            SettingsToggle(
                title = "Count Only When Face-Down",
                description = "Auto-pause timer when lifted (5s grace) and resume when placed face-down",
                checked = faceDownOnly,
                onCheckedChange = onFaceDownOnlyChange,
                icon = ZenithIcons.Smartphone,
                shape = middleShape
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = bottomShape, containerColor = containerColor) {
            SettingsToggle(
                title = strings.t(StringKey.Pomodoro.pauseableSession),
                description = strings.t(StringKey.Pomodoro.pauseableSessionDesc),
                checked = pauseable,
                onCheckedChange = onPauseableChange,
                icon = ZenithIcons.PauseCircle,
                shape = bottomShape
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        PreferenceCategory(title = strings.t(StringKey.Pomodoro.appSelection))
        CardGroup(shape = topShape, containerColor = containerColor) {
            val context = LocalContext.current
            val selectedCount = allowedPackages.size
            
            if (selectedCount == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            ZenithIcons.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.t(StringKey.Pomodoro.allowedApps),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            strings.t(StringKey.Pomodoro.allAppsBlocked),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val maxOptions = remember { listOf(3, 5, 7, 10, 15) }
                    val maxDropdownOptions = remember(strings) { maxOptions.map { strings.t(StringKey.Pomodoro.appsCount, it) to it } }
                    ZenithDropdown(
                        options = maxDropdownOptions,
                        selectedOption = maxSelection,
                        onOptionSelected = onMaxSelectionChange,
                        width = 80.dp
                    )
                }
            } else {
                val topAppNames = remember(allowedPackages) {
                    allowedPackages.take(2).map { pkg ->
                        try {
                            context.packageManager.getApplicationLabel(
                                context.packageManager.getApplicationInfo(pkg, 0)
                            ).toString()
                        } catch (_: Exception) { pkg }
                    }
                }
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MultiAppIconGroup(
                        packageNames = allowedPackages.toList().take(4),
                        totalCount = selectedCount,
                        size = 48.dp
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.t(StringKey.Pomodoro.appsSelected, selectedCount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = buildString {
                                topAppNames.forEachIndexed { index, name ->
                                    if (index > 0) append(", ")
                                    append(name)
                                }
                                if (selectedCount > 2) append(" " + strings.t(StringKey.Pomodoro.moreApps, selectedCount - 2))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val maxOptions = remember { listOf(3, 5, 7, 10, 15) }
                    val maxDropdownOptions = remember(strings) { maxOptions.map { strings.t(StringKey.Pomodoro.appsCount, it) to it } }
                    ZenithDropdown(
                        options = maxDropdownOptions,
                        selectedOption = maxSelection,
                        onOptionSelected = onMaxSelectionChange,
                        width = 80.dp
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = bottomShape, containerColor = containerColor) {
            Box(modifier = Modifier.padding(16.dp)) {
                ZenithButton(
                    onClick = onAppPickerClick,
                    text = if (allowedPackages.isEmpty()) strings.t(StringKey.Pomodoro.selectApps) else strings.t(StringKey.Pomodoro.changeSelection),
                    icon = ZenithIcons.Edit,
                    type = ZenithButtonType.Outlined,
                    size = ZenithButtonSize.Large,
                    fillMaxWidth = true
                )
            }
        }

        val presets = remember(presetsJson) { viewModel.getPresets() }
        if (presets.isNotEmpty() || allowedPackages.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = strings.t(StringKey.Pomodoro.presets))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZenithButton(
                    onClick = onSavePreset,
                    text = strings.t(StringKey.Pomodoro.saveCurrent),
                    icon = ZenithIcons.Save,
                    type = ZenithButtonType.Tonal,
                    size = ZenithButtonSize.Medium,
                    modifier = Modifier.weight(1f)
                )
                if (presets.isNotEmpty()) {
                    ZenithButton(
                        onClick = onApplyPreset,
                        text = strings.t(StringKey.Pomodoro.loadPreset),
                        icon = ZenithIcons.Download,
                        type = ZenithButtonType.Tonal,
                        size = ZenithButtonSize.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (presets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                val presetList = presets.toList()
                presetList.forEachIndexed { index, pair ->
                    val name = pair.first
                    val packages = pair.second
                    
                    val shape = when {
                        presetList.size == 1 -> RoundedCornerShape(24.dp)
                        index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                        index == presetList.size - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                        else -> RoundedCornerShape(8.dp)
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable { onApplyPresetPackages(packages) },
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = containerColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(strings.t(StringKey.Pomodoro.appsCount, packages.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            ZenithIcon(ZenithIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(onClick = { onDeletePreset(name) }) {
                                ZenithIcon(ZenithIcons.Delete, contentDescription = strings.t(StringKey.Pomodoro.delete), modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    if (index < presetList.size - 1) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PomodoroStatusProgress(
    remainingSessionMillis: Long,
    remainingBreakMillis: Long,
    totalSessionMillis: Long,
    totalBreakMillis: Long,
    isBreakActive: Boolean,
    isPaused: Boolean,
    currentSession: Int,
    totalSessions: Int,
    isPreview: Boolean = false,
    isLongBreak: Boolean = false,
    isCountUp: Boolean = false,
    elapsedSessionMillis: Long = 0L,
    circleSize: androidx.compose.ui.unit.Dp = 240.dp
) {
    val strings = LocalAppStrings.current
    val remaining = if (isBreakActive) remainingBreakMillis else remainingSessionMillis
    val total = if (isBreakActive) totalBreakMillis else totalSessionMillis
    val progressValue = when {
        isPreview -> 0f
        isCountUp && isBreakActive -> (remainingBreakMillis.toFloat() / PomodoroCountUp.PUZZLE_UNLOCK_MILLIS).coerceIn(0f, 1f)
        isCountUp -> PomodoroCountUp.ringProgress(elapsedSessionMillis)
        total <= 0L -> 0f
        isBreakActive -> (remaining.toFloat() / total).coerceIn(0f, 1f)
        else -> (1f - remaining.toFloat() / total).coerceIn(0f, 1f)
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progressValue,
        animationSpec = tween(durationMillis = 1000, easing = LinearEasing),
        label = "PomodoroProgress"
    )
    val waveAmplitude: Float
    val iconScale: Float
    if (!isPreview) {
        val infiniteTransition = rememberInfiniteTransition(label = "Pomodoro_wavy")
        val amp by infiniteTransition.animateFloat(
            initialValue = 0.8f,
            targetValue = 1.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(3000, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "amplitude"
        )
        val scl by infiniteTransition.animateFloat(
            initialValue = 0.9f,
            targetValue = 1.1f,
            animationSpec = infiniteRepeatable(
                animation = tween(3000, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "iconScale"
        )
        waveAmplitude = amp
        iconScale = scl
    } else {
        waveAmplitude = 1f
        iconScale = 1f
    }

    val density = LocalDensity.current
    val strokeWidthPx = remember(density) { with(density) { 4.dp.toPx() } }
    val accentColor = if (isBreakActive) MaterialTheme.colorScheme.tertiary
    else if (isPaused) MaterialTheme.colorScheme.secondary
    else MaterialTheme.colorScheme.primary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(circleSize)
            .padding(20.dp)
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
        AnimatedContent(
            targetState = listOf(isCountUp, isBreakActive, isPaused, isPreview),
            transitionSpec = {
                (fadeIn() + scaleIn(initialScale = 0.85f))
                    .togetherWith(fadeOut() + scaleOut(targetScale = 0.85f))
            },
            label = "PomodoroCenterSwap"
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ZenithIcon(
                    symbol = when {
                        isCountUp && isBreakActive -> ZenithIcons.Schedule
                        isBreakActive -> if (isLongBreak) ZenithIcons.Coffee else ZenithIcons.FreeBreakfast
                        isPaused -> ZenithIcons.Pause
                        else -> ZenithIcons.Timer
                    },
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .size(40.dp)
                        .graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                )
                Spacer(modifier = Modifier.height(8.dp))
                val minutes = (remaining / 60000).toInt()
                val seconds = ((remaining % 60000) / 1000).toInt()
                val isLongCountUp = isCountUp && !isPreview && !isBreakActive && elapsedSessionMillis >= 3_600_000L
                val timeDisplay = when {
                    isCountUp && isPreview -> "0m 00s"
                    isCountUp && isBreakActive -> "${minutes}m ${seconds}s"
                    isCountUp -> PomodoroCountUp.formatDuration(elapsedSessionMillis)
                    isPreview -> "${minutes}m"
                    else -> "${minutes}m ${seconds}s"
                }
                Text(
                    text = timeDisplay,
                    style = if (isLongCountUp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = when {
                        isCountUp && isPreview -> strings.t(StringKey.Pomodoro.openEndedFocus)
                        isCountUp && isBreakActive -> strings.t(StringKey.Pomodoro.temporaryAccess)
                        isCountUp && isPaused -> strings.t(StringKey.Pomodoro.pausedOpenFocus)
                        isCountUp -> strings.t(StringKey.Pomodoro.focusingNow)
                        isPreview -> strings.t(StringKey.Pomodoro.readyToFocus)
                        isBreakActive -> if (isLongBreak) strings.t(StringKey.Pomodoro.longBreakProgress, currentSession, totalSessions) else strings.t(StringKey.Pomodoro.breakProgress, currentSession, totalSessions)
                        isPaused -> strings.t(StringKey.Pomodoro.pausedProgress, currentSession, totalSessions)
                        else -> strings.t(StringKey.Pomodoro.sessionProgress, currentSession, totalSessions)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!isCountUp) {
                    Spacer(modifier = Modifier.height(10.dp))
                    SessionDots(
                        currentSession = currentSession,
                        totalSessions = totalSessions,
                        accentColor = accentColor,
                        isPreview = isPreview
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionDots(
    currentSession: Int,
    totalSessions: Int,
    accentColor: Color,
    isPreview: Boolean = false
) {
    val completed = if (isPreview) -1 else (currentSession - 1).coerceIn(0, totalSessions.coerceAtLeast(1))
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(totalSessions.coerceIn(1, 12)) { index ->
            val color = when {
                index < completed -> accentColor
                index == completed -> accentColor.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val dotSize = if (index == completed) 10.dp else 8.dp
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PomodoroStreakCard(
    currentStreak: Int,
    bestStreak: Int,
    lastStreakDate: String,
    dayStartHour: Int,
    dayStartMinute: Int,
    expressiveColors: Boolean,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp)
) {
    val strings = LocalAppStrings.current
    val todayDate = remember(dayStartHour, dayStartMinute) {
        DateTimeUtils.getDayStartDateString(System.currentTimeMillis(), dayStartHour, dayStartMinute)
    }
    val effective = PomodoroStreak.effectiveStreak(currentStreak, lastStreakDate, todayDate)
    val capDays = PomodoroStreak.CAP_DAYS

    val projected = PomodoroStreak.projectedStreak(currentStreak, lastStreakDate, todayDate)
    val multiplier = PomodoroStreak.multiplierLabel(projected)
    val bonus = PomodoroStreak.bonusPercent(projected)

    StreakCard(
        currentStreak = effective,
        bestStreak = bestStreak,
        expressiveColors = expressiveColors,
        shape = shape,
        title = strings.t(StringKey.Pomodoro.streakTitle),
        bestLabel = strings.t(StringKey.Pomodoro.bestStreak),
        currentLabel = strings.t(StringKey.Pomodoro.daysStreak),
        showDivider = false,
        footer = {
            StreakGauge(
                streakDays = effective,
                capDays = capDays
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = strings.t(StringKey.Pomodoro.nextSessionBoost),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.t(StringKey.Pomodoro.xpBonusNext, bonus),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = multiplier,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PomodoroXpInfoCard(
    uiState: PomodoroUiState,
    preferences: UserPreferences
) {
    val strings = LocalAppStrings.current
    val todayDate = remember(preferences.dayStartHour, preferences.dayStartMinute) {
        DateTimeUtils.getDayStartDateString(System.currentTimeMillis(), preferences.dayStartHour, preferences.dayStartMinute)
    }
    val projected = PomodoroStreak.projectedStreak(
        preferences.pomodoroCurrentStreak, preferences.pomodoroLastStreakDate, todayDate
    )
    val isCountUp = uiState.timerMode == PomodoroTimerMode.COUNT_UP
    val totalXp = PomodoroXp.totalXpForPlan(
        uiState.sessionDurationMinutes, uiState.sessionCount, uiState.relaxedMode, projected
    )
    val xpPerMin = PomodoroXp.xpForSession(1, uiState.relaxedMode, projected)
    val multiplier = PomodoroStreak.multiplierLabel(projected)
    val headlineText = if (isCountUp) {
        strings.t(StringKey.Pomodoro.earnXpPerMin, xpPerMin, multiplier)
    } else {
        strings.t(StringKey.Pomodoro.earnUpToXp, totalXp, multiplier)
    }
    val explanationText = if (isCountUp) {
        strings.t(
            StringKey.Pomodoro.countUpXpExplanation,
            multiplier,
            if (uiState.relaxedMode) strings.t(StringKey.Pomodoro.modeRelaxed) else strings.t(StringKey.Pomodoro.modeFullFocus)
        )
    } else {
        strings.t(
            StringKey.Pomodoro.xpExplanation,
            uiState.sessionCount,
            uiState.sessionDurationMinutes,
            multiplier,
            if (uiState.relaxedMode) strings.t(StringKey.Pomodoro.modeRelaxed) else strings.t(StringKey.Pomodoro.modeFullFocus)
        )
    }

    var isXpDetailExpanded by remember { mutableStateOf(false) }

    Card(
        onClick = { isXpDetailExpanded = !isXpDetailExpanded },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZenithIcon(
                    symbol = ZenithIcons.WorkspacePremium,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                AnimatedContent(
                    targetState = headlineText,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(220)) + slideInVertically { it / 2 })
                            .togetherWith(fadeOut(animationSpec = tween(140)) + slideOutVertically { -it / 2 })
                    },
                    label = "xpTextAnimation",
                    modifier = Modifier.weight(1f)
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                ZenithIcon(
                    symbol = if (isXpDetailExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
            AnimatedVisibility(visible = isXpDetailExpanded) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = explanationText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PomodoroPermissionBottomSheet(
    onDismiss: () -> Unit,
    onStartSession: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasAccessibility by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    var hasNotificationListener by remember { mutableStateOf(isNotificationListenerEnabled(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = Settings.canDrawOverlays(context)
                hasAccessibility = isAccessibilityServiceEnabled(context)
                hasNotificationListener = isNotificationListenerEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val topShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    val singleShape = RoundedCornerShape(24.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                ZenithIcon(
                    symbol = ZenithIcons.Security,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = strings.t(StringKey.Pomodoro.permissionsTitle),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.t(StringKey.Pomodoro.permissionsDesc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = strings.t(StringKey.Pomodoro.required),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, bottom = 6.dp)
                )
                PomodoroPermissionItemRow(
                    title = strings.t(StringKey.Pomodoro.overlayPermission),
                    description = strings.t(StringKey.Pomodoro.overlayPermissionDesc),
                    isGranted = hasOverlay,
                    isOptional = false,
                    icon = ZenithIcons.Layers,
                    shape = singleShape,
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.fromParts("package", context.packageName, null)
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = strings.t(StringKey.Pomodoro.optionalRecommended),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, bottom = 6.dp)
                )
                PomodoroPermissionItemRow(
                    title = strings.t(StringKey.Pomodoro.accessibilityService),
                    description = strings.t(StringKey.Pomodoro.accessibilityServiceDesc),
                    isGranted = hasAccessibility,
                    isOptional = true,
                    icon = ZenithIcons.AccessibilityNew,
                    shape = topShape,
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
                PomodoroPermissionItemRow(
                    title = strings.t(StringKey.Pomodoro.notificationAccess),
                    description = strings.t(StringKey.Pomodoro.notificationAccessDesc),
                    isGranted = hasNotificationListener,
                    isOptional = true,
                    icon = ZenithIcons.NotificationsOff,
                    shape = bottomShape,
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                )

                Spacer(modifier = Modifier.height(28.dp))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.surface)
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding()
            ) {
                val allOptionalGranted = hasAccessibility && hasNotificationListener
                ZenithButton(
                    onClick = {
                        scope.launch {
                            if (hasOverlay) {
                                sheetState.hide()
                                onStartSession()
                            } else {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.fromParts("package", context.packageName, null)
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = when {
                        !hasOverlay -> strings.t(StringKey.Pomodoro.grantOverlayPermission)
                        allOptionalGranted -> strings.t(StringKey.Pomodoro.startFocusSession)
                        else -> strings.t(StringKey.Pomodoro.continueStartSession)
                    },
                    type = if (hasOverlay) ZenithButtonType.Filled else ZenithButtonType.Outlined,
                    fillMaxWidth = true
                )
            }
        }
    }
}

@Composable
private fun PomodoroPermissionItemRow(
    title: String,
    description: String,
    isGranted: Boolean,
    isOptional: Boolean,
    icon: MaterialSymbol,
    shape: RoundedCornerShape,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val backgroundColor by animateColorAsState(
        targetValue = if (isGranted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "pomoPermBg"
    )

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape),
        shape = shape,
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        if (isGranted) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isGranted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isOptional && !isGranted) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = strings.t(StringKey.Pomodoro.optional),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            if (isGranted) {
                ZenithIcon(
                    symbol = ZenithIcons.CheckCircle,
                    contentDescription = strings.t(StringKey.Pomodoro.granted),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                ZenithIcon(
                    symbol = ZenithIcons.ChevronRight,
                    contentDescription = strings.t(StringKey.Pomodoro.openSettings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}



