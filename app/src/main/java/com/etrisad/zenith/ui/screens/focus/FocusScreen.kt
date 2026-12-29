package com.etrisad.zenith.ui.screens.focus

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import com.etrisad.zenith.ui.theme.LocalLiquidGlassEnabled
import com.etrisad.zenith.ui.theme.zenithLiquidGlass
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.components.ShieldSortHeader
import com.etrisad.zenith.ui.components.UninstalledAppCard
import com.etrisad.zenith.ui.theme.ZenithTheme
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import com.etrisad.zenith.ui.viewmodel.FocusViewModel
import com.etrisad.zenith.ui.viewmodel.ShieldSortType
import com.etrisad.zenith.ui.components.focus.*
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(
    viewModel: FocusViewModel,
    innerPadding: PaddingValues,
    scrollBehavior: TopAppBarScrollBehavior,
    onAppClick: (AppClickTarget) -> Unit,
    onDeleteShield: (ShieldEntity) -> Unit,
    onDismissUninstalled: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val uiState by viewModel.uiState.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext as com.etrisad.zenith.ZenithApplication
    val preferences by app.userPreferencesRepository.userPreferencesFlow.collectAsState(initial = null)
    val isInLockdown = preferences?.isInLockdown() ?: false

    var lockdownShakeTrigger by remember { mutableIntStateOf(0) }

    val isAppPickerOpen = remember { mutableStateOf(false) }
    var isFabMenuExpanded by remember { mutableStateOf(false) }

    val guideActions = com.etrisad.zenith.ui.onboarding.LocalOnboardingActions.current
    androidx.compose.runtime.DisposableEffect(guideActions) {
        guideActions.register(com.etrisad.zenith.ui.onboarding.GuideAction.ExpandFocusFab) {
            isFabMenuExpanded = true
        }
        guideActions.register(com.etrisad.zenith.ui.onboarding.GuideAction.CollapseFocusFab) {
            isFabMenuExpanded = false
        }
        onDispose {
            guideActions.unregister(com.etrisad.zenith.ui.onboarding.GuideAction.ExpandFocusFab)
            guideActions.unregister(com.etrisad.zenith.ui.onboarding.GuideAction.CollapseFocusFab)
        }
    }

    var pendingDeleteShield by remember { mutableStateOf<ShieldEntity?>(null) }
    var pendingDeleteSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }

    val fabProgress by animateFloatAsState(
        targetValue = if (isFabMenuExpanded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 150f),
        label = "fabProgress"
    )

    val rotation = fabProgress * 45f
    val fabOffset = (fabProgress * 12).dp
    val iconSize = (44 - (fabProgress * 8)).dp

    val onEditShield = remember(viewModel) { { it: ShieldEntity -> viewModel.editShield(it) } }
    val onEditSchedule = remember(viewModel) { { it: ScheduleEntity -> viewModel.editSchedule(it) } }
    val onShieldSortTypeChange = remember(viewModel) { { it: ShieldSortType -> viewModel.onShieldSortTypeChange(it) } }
    val onGoalSortTypeChange = remember(viewModel) { { it: ShieldSortType -> viewModel.onGoalSortTypeChange(it) } }
    val onToggleShieldSelection = remember(viewModel) { { it: String -> viewModel.toggleShieldSelection(it) } }
    val onToggleScheduleSelection = remember(viewModel) { { it: Long -> viewModel.toggleScheduleSelection(it) } }

    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val focusBgColor = MaterialTheme.colorScheme.background
    val focusBackdrop = rememberLayerBackdrop {
        drawRect(focusBgColor)
        drawContent()
    }
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (liquidGlassEnabled) Modifier.layerBackdrop(focusBackdrop) else Modifier)
        ) {
        FocusScreenContent(
            uiState = uiState,
            innerPadding = innerPadding,
            scrollBehavior = scrollBehavior,
            isInLockdown = isInLockdown,
            onEditShield = { shield ->
                if (!isInLockdown) onEditShield(shield)
                else lockdownShakeTrigger++
            },
            onDeleteShield = { shield ->
                if (!isInLockdown) pendingDeleteShield = shield
                else lockdownShakeTrigger++
            },
            onDismissUninstalled = onDismissUninstalled,
            onEditSchedule = { schedule ->
                if (!isInLockdown) onEditSchedule(schedule)
                else lockdownShakeTrigger++
            },
            onDeleteSchedule = { schedule ->
                if (!isInLockdown) pendingDeleteSchedule = schedule
                else lockdownShakeTrigger++
            },
            onShieldSortTypeChange = onShieldSortTypeChange,
            onGoalSortTypeChange = onGoalSortTypeChange,
            onAppClick = { target ->
                if (!isInLockdown) {
                    if (uiState.isSelectionMode) {
                        viewModel.toggleShieldSelection(target.packageName)
                    } else {
                        onAppClick(target)
                    }
                } else lockdownShakeTrigger++
            },
            onAppLongClick = { pkg ->
                if (!isInLockdown) {
                    if (!uiState.isSelectionMode) {
                        viewModel.toggleSelectionMode()
                    }
                    viewModel.toggleShieldSelection(pkg)
                } else lockdownShakeTrigger++
            },
            onScheduleLongClick = { id ->
                if (!isInLockdown) {
                    if (!uiState.isSelectionMode) {
                        viewModel.toggleSelectionMode()
                    }
                    viewModel.toggleScheduleSelection(id)
                } else lockdownShakeTrigger++
            },
            isSelectionMode = uiState.isSelectionMode,
            selectedShields = uiState.selectedShields,
            selectedSchedules = uiState.selectedSchedules,
            onToggleShieldSelection = onToggleShieldSelection,
            onToggleScheduleSelection = onToggleScheduleSelection
        )
        }

        if (isInLockdown) {
            var isLockDetailExpanded by remember { mutableStateOf(false) }
            val shakeOffset = remember { Animatable(0f) }
            val haptic = LocalHapticFeedback.current
            LaunchedEffect(lockdownShakeTrigger) {
                if (lockdownShakeTrigger > 0) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    shakeOffset.snapTo(0f)
                    shakeOffset.animateTo(-10f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(10f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(-8f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(8f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(-5f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(5f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(0f, animationSpec = spring(stiffness = Spring.StiffnessMedium))
                }
            }
            Card(
                onClick = { isLockDetailExpanded = !isLockDetailExpanded },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 110.dp)
                    .fillMaxWidth()
                    .offset(x = shakeOffset.value.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ZenithIcon(
                            ZenithIcons.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            strings.t(StringKey.Focus.editingRestricted),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        ZenithIcon(
                            symbol = if (isLockDetailExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    AnimatedVisibility(visible = isLockDetailExpanded) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                strings.t(StringKey.Focus.editingRestrictedDesc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        } else if (liquidGlassEnabled) {
            androidx.activity.compose.BackHandler(enabled = isFabMenuExpanded) {
                isFabMenuExpanded = false
            }

            if (isFabMenuExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { isFabMenuExpanded = false }
                        )
                )
            }

            var item0Visible by remember { mutableStateOf(false) }
            var item1Visible by remember { mutableStateOf(false) }
            var item2Visible by remember { mutableStateOf(false) }
            LaunchedEffect(isFabMenuExpanded) {
                if (isFabMenuExpanded) {
                    item2Visible = true
                    kotlinx.coroutines.delay(35L)
                    item1Visible = true
                    kotlinx.coroutines.delay(35L)
                    item0Visible = true
                } else {
                    item0Visible = false
                    kotlinx.coroutines.delay(25L)
                    item1Visible = false
                    kotlinx.coroutines.delay(25L)
                    item2Visible = false
                }
            }

            val menuEnter = fadeIn(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ) + scaleIn(
                initialScale = 0.8f,
                transformOrigin = TransformOrigin(1f, 0.5f),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            val menuExit = fadeOut(
                animationSpec = tween(durationMillis = 150)
            ) + scaleOut(
                targetScale = 0.8f,
                transformOrigin = TransformOrigin(1f, 0.5f),
                animationSpec = tween(durationMillis = 170)
            ) + slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(durationMillis = 170)
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 126.dp),
                horizontalAlignment = Alignment.End
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    AnimatedVisibility(visible = item0Visible, enter = menuEnter, exit = menuExit) {
                        Box(modifier = Modifier.onboardingAnchor("focus.fab.add_shield")) {
                            LiquidGlassFabMenuItem(
                                onClick = {
                                    isFabMenuExpanded = false
                                    viewModel.selectAppForFocus(null, FocusType.SHIELD)
                                    isAppPickerOpen.value = true
                                },
                                icon = { ZenithIcon(ZenithIcons.Shield, contentDescription = null) },
                                text = { Text(strings.t(StringKey.Focus.addShield)) },
                                backdrop = focusBackdrop,
                                isDarkSurface = isDarkSurface
                            )
                        }
                    }

                    AnimatedVisibility(visible = item1Visible, enter = menuEnter, exit = menuExit) {
                        Box(modifier = Modifier.onboardingAnchor("focus.fab.add_goal")) {
                            LiquidGlassFabMenuItem(
                                onClick = {
                                    isFabMenuExpanded = false
                                    viewModel.selectAppForFocus(null, FocusType.GOAL)
                                    isAppPickerOpen.value = true
                                },
                                icon = { ZenithIcon(ZenithIcons.Flag, contentDescription = null) },
                                text = { Text(strings.t(StringKey.Focus.addGoal)) },
                                backdrop = focusBackdrop,
                                isDarkSurface = isDarkSurface
                            )
                        }
                    }

                    AnimatedVisibility(visible = item2Visible, enter = menuEnter, exit = menuExit) {
                        Box(modifier = Modifier.onboardingAnchor("focus.fab.add_schedule")) {
                            LiquidGlassFabMenuItem(
                                onClick = {
                                    isFabMenuExpanded = false
                                    viewModel.openSchedulePicker()
                                },
                                icon = { ZenithIcon(ZenithIcons.Schedule, contentDescription = null) },
                                text = { Text(strings.t(StringKey.Focus.addSchedule)) },
                                backdrop = focusBackdrop,
                                isDarkSurface = isDarkSurface
                            )
                        }
                    }
                }

                val fabSize = (80f - (24f * fabProgress)).dp.coerceIn(52.dp, 84.dp)
                val fabTint by animateColorAsState(
                    targetValue = (if (isFabMenuExpanded) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }).copy(alpha = if (isDarkSurface) 0.44f else 0.56f),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "glassFabTint"
                )
                val fabContentColor by animateColorAsState(
                    targetValue = if (isFabMenuExpanded) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "glassFabContentColor"
                )
                val fabShape = RoundedCornerShape(28.dp)

                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .offset(x = fabOffset, y = -fabOffset)
                        .onboardingAnchor("focus.fab"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        onClick = { isFabMenuExpanded = !isFabMenuExpanded },
                        modifier = Modifier
                            .size(fabSize)
                            .zenithLiquidGlass(
                                shape = { fabShape },
                                backdrop = focusBackdrop,
                                refractionHeight = 16.dp,
                                refractionAmount = 24.dp,
                                surfaceTint = fabTint
                            ),
                        shape = fabShape,
                        color = Color.Transparent,
                        contentColor = fabContentColor,
                        shadowElevation = 0.dp
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Add,
                                contentDescription = if (isFabMenuExpanded) strings.t(StringKey.Focus.closeMenu) else strings.t(StringKey.Focus.addShield),
                                modifier = Modifier
                                    .size(iconSize)
                                    .rotate(rotation),
                                tint = fabContentColor
                            )
                        }
                    }
                }
            }
        } else {
            FloatingActionButtonMenu(
                expanded = isFabMenuExpanded,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 110.dp),
                button = {
                    ToggleFloatingActionButton(
                        checked = isFabMenuExpanded,
                        onCheckedChange = { isFabMenuExpanded = it },
                        modifier = Modifier
                            .size(80.dp)
                            .offset(x = fabOffset, y = -fabOffset)
                            .onboardingAnchor("focus.fab"),
                        containerColor = ToggleFloatingActionButtonDefaults.containerColor(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.primary
                        ),
                        containerCornerRadius = ToggleFloatingActionButtonDefaults.containerCornerRadius(
                            28.dp,
                            50.dp
                        ),
                        containerSize = ToggleFloatingActionButtonDefaults.containerSize(
                            80.dp,
                            56.dp
                        )
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Add,
                                contentDescription = if (isFabMenuExpanded) strings.t(StringKey.Focus.closeMenu) else strings.t(StringKey.Focus.addShield),
                                modifier = Modifier
                                    .size(iconSize)
                                    .rotate(rotation),
                                tint = if (isFabMenuExpanded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            ) {
                Box(modifier = Modifier.onboardingAnchor("focus.fab.add_shield")) {
                    ExpressiveFabMenuItem(
                        onClick = {
                            isFabMenuExpanded = false
                            viewModel.selectAppForFocus(null, FocusType.SHIELD)
                            isAppPickerOpen.value = true
                        },
                        icon = { ZenithIcon(ZenithIcons.Shield, contentDescription = null) },
                        text = { Text(strings.t(StringKey.Focus.addShield)) }
                    )
                }

                Box(modifier = Modifier.onboardingAnchor("focus.fab.add_goal")) {
                    ExpressiveFabMenuItem(
                        onClick = {
                            isFabMenuExpanded = false
                            viewModel.selectAppForFocus(null, FocusType.GOAL)
                            isAppPickerOpen.value = true
                        },
                        icon = { ZenithIcon(ZenithIcons.Flag, contentDescription = null) },
                        text = { Text(strings.t(StringKey.Focus.addGoal)) }
                    )
                }

                Box(modifier = Modifier.onboardingAnchor("focus.fab.add_schedule")) {
                    ExpressiveFabMenuItem(
                        onClick = {
                            isFabMenuExpanded = false
                            viewModel.openSchedulePicker()
                        },
                        icon = { ZenithIcon(ZenithIcons.Schedule, contentDescription = null) },
                        text = { Text(strings.t(StringKey.Focus.addSchedule)) }
                    )
                }
            }
        }

        if (isAppPickerOpen.value) {
            AppPickerBottomSheet(
                uiState = uiState,
                onDismiss = { isAppPickerOpen.value = false },
                onAppSelected = {
                    viewModel.selectAppForFocus(it, uiState.selectedFocusType)
                    isAppPickerOpen.value = false
                },
                onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
                onTabChange = { viewModel.setPickerTab(it) },
                onWebsiteSearchChange = { viewModel.onWebsiteSearchQueryChange(it) },
                onWebsiteSelected = {
                    viewModel.confirmWebsite(it)
                    isAppPickerOpen.value = false
                }
            )
        }

        if (uiState.isScheduleSettingsOpen) {
            ScheduleSettingsBottomSheet(
                uiState = uiState,
                editingSchedule = uiState.editingSchedule,
                onDismiss = { viewModel.closeScheduleSettings() },
                onSave = { name, start, end, mode, maxEmergency, intercept, linkedGoal, days ->
                    viewModel.saveSchedule(name, start, end, mode, maxEmergency, intercept, linkedGoal, days)
                },
                onEditApps = {
                    viewModel.openSchedulePicker(resetSelection = false)
                }
            )
        }

        if (uiState.isSchedulePickerOpen) {
            MultiAppPickerBottomSheet(
                uiState = uiState,
                onDismiss = { viewModel.closeSchedulePicker() },
                onAppToggled = { viewModel.toggleAppSelectionForSchedule(it) },
                onConfirm = { viewModel.proceedToScheduleSettings() },
                onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
                onTabChange = { viewModel.setPickerTab(it) },
                onWebsiteSearchChange = { viewModel.onWebsiteSearchQueryChange(it) },
                onWebsiteToggled = { viewModel.confirmWebsiteForSchedule(it) }
            )
        }

        if (uiState.isSettingsSheetOpen && uiState.selectedAppForFocus != null && !isInLockdown) {
            val appInfo = uiState.selectedAppForFocus!!
            val existingShield = (uiState.activeShields + uiState.activeGoals).find { it.packageName == appInfo.packageName }

            if (uiState.selectedFocusType == FocusType.GOAL) {
                GoalSettingsBottomSheet(
                    appInfo = appInfo,
                    usageToday = uiState.selectedAppUsageToday,
                    existingShield = existingShield,
                    onDismiss = { viewModel.closeSettingsSheet() },
                    onSave = { limit, reminders, goalReminder, isCaller, isSound, soundUri, period, isHudEnabled, isGoalOverlayEnabled ->
                        viewModel.saveFocus(
                            packageName = appInfo.packageName,
                            appName = appInfo.appName,
                            timeLimitMinutes = limit,
                            maxEmergencyUses = 3,
                            isRemindersEnabled = reminders,
                            isStrictModeEnabled = false,
                            isAutoQuitEnabled = false,
                            maxUsesPerPeriod = 5,
                            refreshPeriodMinutes = 60,
                            goalReminderPeriodMinutes = goalReminder,
                            isDelayAppEnabled = false,
                            isGoalCallerEnabled = isCaller,
                            isGoalCallerSoundEnabled = isSound,
                            goalCallerSoundUri = soundUri,
                            limitPeriod = period,
                            isHUDEnabled = isHudEnabled,
                            isGoalOverlayEnabled = isGoalOverlayEnabled
                        )
                    }
                )
            } else {
                ShieldSettingsBottomSheet(
                    appInfo = appInfo,
                    usageToday = uiState.selectedAppUsageToday,
                    existingShield = existingShield,
                    onDismiss = { viewModel.closeSettingsSheet() },
                    onSave = { limit, emergency, sessionPrompt, reminders, strict, pausePoint, endOverlay, autoQuit, maxUses, refresh, delayApp, period, days ->
                        viewModel.saveFocus(
                            packageName = appInfo.packageName,
                            appName = appInfo.appName,
                            timeLimitMinutes = limit,
                            maxEmergencyUses = emergency,
                            isSessionPromptEnabled = sessionPrompt,
                            isRemindersEnabled = reminders,
                            isStrictModeEnabled = strict,
                            isPausePointEnabled = pausePoint,
                            isAutoQuitEnabled = autoQuit,
                            isEndOverlayEnabled = endOverlay,
                            maxUsesPerPeriod = maxUses,
                            refreshPeriodMinutes = refresh,
                            goalReminderPeriodMinutes = 120,
                            isDelayAppEnabled = delayApp,
                            limitPeriod = period,
                            activeDays = days
                        )
                    }
                )
            }
        }

        pendingDeleteShield?.let { shield ->
            ConfirmBottomSheet(
                onDismiss = { pendingDeleteShield = null },
                onConfirm = {
                    viewModel.deleteShield(shield)
                    pendingDeleteShield = null
                },
                leverCount = 3,
                showTimeSelection = false
            )
        }

        pendingDeleteSchedule?.let { schedule ->
            ConfirmBottomSheet(
                onDismiss = { pendingDeleteSchedule = null },
                onConfirm = {
                    viewModel.deleteSchedule(schedule)
                    pendingDeleteSchedule = null
                },
                leverCount = 3,
                showTimeSelection = false
            )
        }
    }
}



@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FocusScreenContent(
    uiState: FocusUiState,
    innerPadding: PaddingValues,
    scrollBehavior: TopAppBarScrollBehavior,
    isInLockdown: Boolean = false,
    onEditShield: (ShieldEntity) -> Unit,
    onDeleteShield: (ShieldEntity) -> Unit,
    onEditSchedule: (ScheduleEntity) -> Unit,
    onDeleteSchedule: (ScheduleEntity) -> Unit,
    onShieldSortTypeChange: (ShieldSortType) -> Unit,
    onGoalSortTypeChange: (ShieldSortType) -> Unit,
    onAppClick: (AppClickTarget) -> Unit,
    onAppLongClick: (String) -> Unit = {},
    onScheduleLongClick: (Long) -> Unit = {},
    isSelectionMode: Boolean = false,
    selectedShields: Set<String> = emptySet(),
    selectedSchedules: Set<Long> = emptySet(),
    onToggleShieldSelection: (String) -> Unit = {},
    onToggleScheduleSelection: (Long) -> Unit = {},
    onDismissUninstalled: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60000)
            value = System.currentTimeMillis()
        }
    }

    val isAccessibilityEnabled = rememberAccessibilityServiceEnabled()

    var activeTab by remember { mutableStateOf(AppTypeTab.APPS) }

    val listState = rememberLazyListState()
    val canScroll by remember {
        derivedStateOf { listState.canScrollForward || listState.canScrollBackward }
    }
    LaunchedEffect(canScroll) {
        if (!canScroll) {
            scrollBehavior.state.heightOffset = 0f
            scrollBehavior.state.contentOffset = 0f
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(innerPadding.calculateTopPadding() + 16.dp))
        Box(modifier = Modifier.onboardingAnchor("focus.tabs")) {
            AppTypeTabRow(
                selectedTab = activeTab,
                onTabChange = { activeTab = it }
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (fadeIn(animationSpec = tween(300)) + slideInHorizontally { direction * it / 4 })
                        .togetherWith(fadeOut(animationSpec = tween(300)) + slideOutHorizontally { -direction * it / 4 })
                },
                label = "TabContent"
            ) { tab ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 24.dp,
                        bottom = 150.dp
                    )
                ) {

                activeShieldSection(
                    key = "goals",
                title = strings.t(StringKey.Focus.activeGoals),
                shields = uiState.activeGoals,
                sortType = uiState.goalSortType,
                onSortTypeChange = onGoalSortTypeChange,
                tabValue = tab,
                isHomeScreen = false,
                onClick = onAppClick,
                sharedOrigin = AppSharedTransition.ORIGIN_FOCUS,
                nowMillis = nowMillis,
                uninstalledPackages = uiState.uninstalledShields,
                onDeleteShield = onDeleteShield,
                onDismissUninstalled = onDismissUninstalled,
                isSelectionMode = isSelectionMode,
                selectedShields = selectedShields,
                onEditShield = onEditShield,
                onLongClick = onAppLongClick,
                onToggleSelection = onToggleShieldSelection
            )
    
            item { Spacer(modifier = Modifier.height(24.dp)) }
    
            item(key = "shields_header") {
                ShieldSortHeader(
                    title = strings.t(StringKey.Focus.activeShields),
                    currentSortType = uiState.shieldSortType,
                    onSortTypeChange = onShieldSortTypeChange
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
    
            if (uiState.incentiveLockEnabled && !uiState.incentiveLockGoalsMetToday) {
                item(key = "incentive_lock_encourage") {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            val tierLabel = when {
                                uiState.incentiveProgress < 0.25f -> strings.t(StringKey.Focus.incentiveLocked)
                                uiState.incentiveProgress < 0.5f -> strings.t(StringKey.Focus.incentiveLimited)
                                uiState.incentiveProgress < 0.75f -> strings.t(StringKey.Focus.incentiveModerate)
                                else -> strings.t(StringKey.Focus.incentiveAlmost)
                            }
                            val animatedProgress by animateFloatAsState(
                                targetValue = uiState.incentiveProgress,
                                animationSpec = spring(dampingRatio = 0.5f, stiffness = 100f),
                                label = "IncentiveProgress"
                            )
                            val percentage = (uiState.incentiveProgress * 100).toInt()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                                    Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                                        ZenithIcon(symbol = ZenithIcons.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(24.dp), filled = true)
                                    }
                                    if (uiState.incentiveTier.bonusUses < Int.MAX_VALUE) {
                                        val total = uiState.incentiveTier.bonusUses
                                        Surface(shape = RoundedCornerShape(8.dp), color = if (uiState.bonusUsesLeft > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 2.dp, shadowElevation = 2.dp, modifier = Modifier.align(Alignment.BottomCenter).offset(y = 3.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)) {
                                                ZenithIcon(symbol = ZenithIcons.Timer, contentDescription = strings.t(StringKey.Focus.bonus), modifier = Modifier.size(10.dp), tint = if (uiState.bonusUsesLeft > 0) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant, filled = uiState.bonusUsesLeft > 0)
                                                Text(text = "${uiState.bonusUsesLeft}/$total", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = if (uiState.bonusUsesLeft > 0) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp))
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = strings.t(StringKey.Focus.shieldsTier, tierLabel), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(text = strings.t(StringKey.Focus.shieldsHint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = "$percentage%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            LinearWavyProgressIndicator(progress = { animatedProgress }, modifier = Modifier.fillMaxWidth().height(10.dp), color = MaterialTheme.colorScheme.tertiary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                        }
                    }
                }
            }

            if (tab == AppTypeTab.WEBSITES && !isAccessibilityEnabled) {
                item(key = "accessibility_warning") {
                    AccessibilityWarningCard()
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            activeShieldSection(
                key = "shields",
                title = strings.t(StringKey.Focus.activeShields),
                shields = uiState.activeShields,
                sortType = uiState.shieldSortType,
                onSortTypeChange = onShieldSortTypeChange,
                tabValue = tab,
                isHomeScreen = false,
                onClick = onAppClick,
                sharedOrigin = AppSharedTransition.ORIGIN_FOCUS,
                nowMillis = nowMillis,
                uninstalledPackages = uiState.uninstalledShields,
                onDeleteShield = onDeleteShield,
                onDismissUninstalled = onDismissUninstalled,
                isSelectionMode = isSelectionMode,
                selectedShields = selectedShields,
                onEditShield = onEditShield,
                onLongClick = onAppLongClick,
                onToggleSelection = onToggleShieldSelection,
                showHeader = false
            )
    
            item { Spacer(modifier = Modifier.height(24.dp)) }
            val completedGoalPackages = uiState.activeGoals
                .filter { it.remainingTimeMillis <= 0L }
                .map { it.packageName }
                .toSet()

            activeScheduleSection(
                key = "schedules",
                schedules = uiState.activeSchedules,
                tabValue = tab,
                isHomeScreen = false,
                onEditSchedule = onEditSchedule,
                nowMillis = nowMillis,
                isSelectionMode = isSelectionMode,
                selectedSchedules = selectedSchedules,
                onDeleteSchedule = onDeleteSchedule,
                onLongClick = { onScheduleLongClick(it) },
                onToggleSelection = onToggleScheduleSelection,
                completedGoalPackages = completedGoalPackages
            )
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
}





@Composable
private fun LiquidGlassFabMenuItem(
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    text: @Composable () -> Unit,
    backdrop: Backdrop,
    isDarkSurface: Boolean
) {
    val pillShape = CircleShape
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        onClick = onClick,
        shape = pillShape,
        color = Color.Transparent,
        contentColor = contentColor,
        shadowElevation = 0.dp,
        modifier = Modifier
            .height(56.dp)
            .zenithLiquidGlass(
                shape = { pillShape },
                backdrop = backdrop,
                refractionHeight = 14.dp,
                refractionAmount = 22.dp,
                surfaceTint = MaterialTheme.colorScheme.primaryContainer.copy(
                    alpha = if (isDarkSurface) 0.46f else 0.58f
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                icon()
                ProvideTextStyle(
                    value = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                ) {
                    text()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingActionButtonMenuScope.ExpressiveFabMenuItem(
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    text: @Composable () -> Unit
) {
    FloatingActionButtonMenuItem(
        onClick = onClick,
        icon = icon,
        text = text
    )
}

@Preview(showBackground = true)
@Composable
fun FocusScreenPreview() {
    ZenithTheme {
        FocusScreenContent(
            uiState = FocusUiState(
                activeShields = listOf(
                    ShieldEntity("com.instagram", "Instagram", FocusType.SHIELD, 60),
                    ShieldEntity("com.twitter", "X", FocusType.SHIELD, 30, isStrictModeEnabled = true)
                )
            ),
            innerPadding = PaddingValues(0.dp),
            scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
            onEditShield = {},
            onDeleteShield = {},
            onEditSchedule = {},
            onDeleteSchedule = {},
            onShieldSortTypeChange = {},
            onGoalSortTypeChange = {},
            onAppClick = {}
        )
    }
}
