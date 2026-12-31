package com.etrisad.zenith.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.R
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.focus.ZenithTimeDisplayCard
import com.etrisad.zenith.ui.components.focus.ZenithVibrantTimePickerDialog
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun GeneralSettings(
    preferences: UserPreferences,
    onSetTarget: (Int) -> Unit,
    onSetBlockAppsOnTargetReached: (Boolean) -> Unit = {},
    onSetEmergencyRecharge: (Int) -> Unit,
    onSetDelayAppDuration: (Int) -> Unit,
    onSetDayStartTime: (Int, Int) -> Unit,
    onSetBlockingMode: (BlockingMode) -> Unit,
    onShowWhitelistSheetChange: (Boolean) -> Unit,
    onShowAppExclusionsSheetChange: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
    permissionsMissing: Boolean = false,
    onOpenGuidedPath: () -> Unit = {}
) {
    var showTargetSheet by remember { mutableStateOf(false) }
    var showEmergencyRechargeSheet by remember { mutableStateOf(false) }
    var showDelayAppSheet by remember { mutableStateOf(false) }
    var showDayStartSheet by remember { mutableStateOf(false) }
    var showBlockingModeSheet by remember { mutableStateOf(false) }
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val isBlacklist = preferences.blockingMode == BlockingMode.BLACKLIST
    val exclusionSummary = appExclusionSummary(
        preferences.privatePackages,
        preferences.excludedFromTrackingPackages
    )

    Column {
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.General.title))

        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.General.permissions),
            summary = if (permissionsMissing) strings.t(com.etrisad.zenith.i18n.StringKey.General.permissionsMissing)
            else strings.t(com.etrisad.zenith.i18n.StringKey.General.permissionsSummary),
            onClick = onOpenPermissions,
            icon = ZenithIcons.Security,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
            trailing = if (permissionsMissing) {
                {
                    ZenithIcon(
                        symbol = ZenithIcons.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else null
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = stringResource(R.string.onboarding_open_path),
            summary = stringResource(R.string.onboarding_open_path_summary),
            onClick = onOpenGuidedPath,
            icon = ZenithIcons.Explore,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.General.emergencyRecharge),
            summary = strings.t(
                com.etrisad.zenith.i18n.StringKey.General.emergencyRechargeSummary,
                durationLabel(strings, preferences.emergencyRechargeDurationMinutes)
            ),
            onClick = { showEmergencyRechargeSheet = true },
            icon = ZenithIcons.Shield,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.General.screenTimeTarget),
            summary = if (preferences.screenTimeTargetMinutes > 0) {
                val h = preferences.screenTimeTargetMinutes / 60
                val m = preferences.screenTimeTargetMinutes % 60
                strings.t(
                    com.etrisad.zenith.i18n.StringKey.General.screenTimeTargetSet,
                    "${if (h > 0) "${h}h " else ""}${m}m"
                )
            } else strings.t(com.etrisad.zenith.i18n.StringKey.General.screenTimeNoTarget),
            onClick = { showTargetSheet = true },
            icon = ZenithIcons.Edit,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.General.appDelay),
            summary = preferences.delayAppDurationSeconds.let { secs ->
                val label = when {
                    secs >= 3600 -> "${secs / 3600}h"
                    secs >= 60 -> "${secs / 60}m"
                    else -> "${secs}s"
                }
                strings.t(com.etrisad.zenith.i18n.StringKey.General.appDelaySummary, label)
            },
            onClick = { showDelayAppSheet = true },
            icon = ZenithIcons.History,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.General.dayStart),
            summary = if (preferences.dayStartHour == 0 && preferences.dayStartMinute == 0) {
                strings.t(com.etrisad.zenith.i18n.StringKey.General.dayStartMidnight)
            } else {
                val h = preferences.dayStartHour
                val m = preferences.dayStartMinute
                strings.t(
                    com.etrisad.zenith.i18n.StringKey.General.dayStartAt,
                    com.etrisad.zenith.util.DateTimeUtils.formatClockTime(h, m, is24Hour)
                )
            },
            onClick = { showDayStartSheet = true },
            icon = ZenithIcons.Schedule,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.General.blockingMode),
            summary = if (isBlacklist) strings.t(com.etrisad.zenith.i18n.StringKey.General.blockingModeBlacklistSummary)
                      else strings.t(com.etrisad.zenith.i18n.StringKey.General.blockingModeWhitelistSummary),
            onClick = { showBlockingModeSheet = true },
            icon = ZenithIcons.SwapVert,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        AnimatedContent(
            targetState = isBlacklist,
            transitionSpec = {
                (fadeIn(animationSpec = tween(220)) + slideInVertically { height -> height / 3 })
                    .togetherWith(fadeOut(animationSpec = tween(180)) + slideOutVertically { height -> -height / 3 })
            },
            label = "blocking_mode_card_anim"
        ) { blacklisted ->
            SettingsActionItem(
                title = if (blacklisted) strings.t(com.etrisad.zenith.i18n.StringKey.General.blockedApps)
                else strings.t(com.etrisad.zenith.i18n.StringKey.General.bypassRestrictions),
                summary = if (blacklisted) {
                    if (preferences.blacklistedPackages.isEmpty()) strings.t(com.etrisad.zenith.i18n.StringKey.General.blockedEmpty)
                    else strings.t(
                        com.etrisad.zenith.i18n.StringKey.General.blockedCount,
                        preferences.blacklistedPackages.size
                    )
                } else if (preferences.whitelistedPackages.isEmpty()) strings.t(com.etrisad.zenith.i18n.StringKey.General.bypassEmpty)
                else strings.t(
                    com.etrisad.zenith.i18n.StringKey.General.bypassCount,
                    preferences.whitelistedPackages.size
                ),
                onClick = { onShowWhitelistSheetChange(true) },
                icon = if (blacklisted) ZenithIcons.Block else ZenithIcons.VerifiedUser,
                shape = RoundedCornerShape(8.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.General.privateHiddenApps),
            summary = exclusionSummary,
            onClick = { onShowAppExclusionsSheetChange(true) },
            icon = ZenithIcons.Security,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )
    }

    if (showTargetSheet) {
        com.etrisad.zenith.ui.screens.home.ScreenTimeTargetBottomSheet(
            initialMinutes = preferences.screenTimeTargetMinutes,
            initialBlockOnTargetReached = preferences.blockAppsOnTargetReached,
            onDismiss = { showTargetSheet = false },
            onSave = { minutes: Int ->
                onSetTarget(minutes)
                showTargetSheet = false
            },
            onBlockOnTargetReachedChange = onSetBlockAppsOnTargetReached
        )
    }

    if (showEmergencyRechargeSheet) {
        EmergencyRechargeBottomSheet(
            initialMinutes = preferences.emergencyRechargeDurationMinutes,
            onDismiss = { showEmergencyRechargeSheet = false },
            onSave = { minutes: Int ->
                onSetEmergencyRecharge(minutes)
                showEmergencyRechargeSheet = false
            }
        )
    }

    if (showDelayAppSheet) {
        DelayAppBottomSheet(
            initialSeconds = preferences.delayAppDurationSeconds,
            onDismiss = { showDelayAppSheet = false },
            onSave = { seconds: Int ->
                onSetDelayAppDuration(seconds)
                showDelayAppSheet = false
            }
        )
    }

    if (showDayStartSheet) {
        DayStartTimeBottomSheet(
            initialHour = preferences.dayStartHour,
            initialMinute = preferences.dayStartMinute,
            onDismiss = { showDayStartSheet = false },
            onSave = { hour: Int, minute: Int ->
                onSetDayStartTime(hour, minute)
                showDayStartSheet = false
            }
        )
    }

    if (showBlockingModeSheet) {
        BlockingModeBottomSheet(
            initialMode = preferences.blockingMode,
            onDismiss = { showBlockingModeSheet = false },
            onSave = { mode: BlockingMode ->
                onSetBlockingMode(mode)
                showBlockingModeSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockingModeBottomSheet(
    initialMode: BlockingMode,
    onDismiss: () -> Unit,
    onSave: (BlockingMode) -> Unit
) {
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember { mutableStateOf(initialMode) }

    val scrollState = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
                ) {
                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.t(com.etrisad.zenith.i18n.StringKey.General.blockingMode),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.t(com.etrisad.zenith.i18n.StringKey.General.blockingModeSubtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                ZenithGroupedButton(size = ZenithButtonSize.Medium) {
                    val isWhitelist = mode == BlockingMode.WHITELIST
                    ZenithButtonWeighted(
                        onClick = { mode = BlockingMode.WHITELIST },
                        text = strings.t(com.etrisad.zenith.i18n.StringKey.General.whitelist),
                        type = if (isWhitelist) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                        selected = isWhitelist,
                        size = ZenithButtonSize.Medium,
                        isFirst = true,
                        contentScaleEnabled = false
                    )
                    ZenithButtonWeighted(
                        onClick = { mode = BlockingMode.BLACKLIST },
                        text = strings.t(com.etrisad.zenith.i18n.StringKey.General.blacklist),
                        type = if (mode == BlockingMode.BLACKLIST) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                        selected = mode == BlockingMode.BLACKLIST,
                        size = ZenithButtonSize.Medium,
                        isLast = true,
                        contentScaleEnabled = false
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        val direction = if (targetState == BlockingMode.BLACKLIST) 1 else -1
                        (slideInHorizontally(animationSpec = tween(220)) { width -> direction * width / 3 } + fadeIn(tween(220)))
                            .togetherWith(slideOutHorizontally(animationSpec = tween(180)) { width -> -direction * width / 3 } + fadeOut(tween(180)))
                    },
                    label = "blocking_mode_sheet_content_anim"
                ) { currentMode ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = if (currentMode == BlockingMode.BLACKLIST)
                                    strings.t(com.etrisad.zenith.i18n.StringKey.General.blacklist)
                                else strings.t(com.etrisad.zenith.i18n.StringKey.General.whitelist),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (currentMode == BlockingMode.BLACKLIST)
                                    strings.t(com.etrisad.zenith.i18n.StringKey.General.blacklistBody)
                                else
                                    strings.t(com.etrisad.zenith.i18n.StringKey.General.whitelistBody),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (currentMode == BlockingMode.BLACKLIST)
                                    strings.t(com.etrisad.zenith.i18n.StringKey.General.blacklistFooter)
                                else
                                    strings.t(com.etrisad.zenith.i18n.StringKey.General.whitelistFooter),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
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
                ZenithButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onSave(mode)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = strings.t(com.etrisad.zenith.i18n.StringKey.General.saveMode)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DelayAppBottomSheet(
    initialSeconds: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val context = LocalContext.current
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var seconds by remember { mutableIntStateOf(initialSeconds) }

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    val scrollState = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
                ) {
                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.t(com.etrisad.zenith.i18n.StringKey.General.appDelay),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.t(com.etrisad.zenith.i18n.StringKey.General.delaySubtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                    color = containerColor
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.t(com.etrisad.zenith.i18n.StringKey.General.delayDuration),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            IconButton(
                                onClick = { if (seconds >= 5) seconds -= 5 },
                                modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                            ) {
                                Text("-", style = MaterialTheme.typography.headlineMedium)
                            }
                            Text(
                                text = if (seconds >= 60) "${seconds / 60}m ${seconds % 60}s" else "${seconds}s",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            IconButton(
                                onClick = { if (seconds < 3600) seconds += 5 },
                                modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                            ) {
                                Text("+", style = MaterialTheme.typography.headlineMedium)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                ZenithGroupedButton(size = ZenithButtonSize.Small) {
                    val presets = listOf(15, 30, 60)
                    presets.forEachIndexed { index, preset ->
                        val isSelected = seconds == preset
                        val label = "${preset}s"
                        val pShape = when (index) {
                            0 -> RoundedCornerShape(bottomStart = 28.dp, topStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp)
                            presets.lastIndex -> RoundedCornerShape(bottomEnd = 28.dp, topEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                        ZenithButtonWeighted(
                            onClick = { seconds = preset },
                            text = label,
                            type = if (isSelected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                            size = ZenithButtonSize.Small,
                            selected = isSelected,
                            shape = pShape,
                            isFirst = index == 0,
                            isLast = index == presets.lastIndex,
                            contentScaleEnabled = false
                        )
                    }
                }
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
                ZenithButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onSave(seconds)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = strings.t(com.etrisad.zenith.i18n.StringKey.General.saveDelay)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyRechargeBottomSheet(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val context = LocalContext.current
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var minutes by remember { mutableIntStateOf(initialMinutes) }

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    val scrollState = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
                ) {
                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.t(com.etrisad.zenith.i18n.StringKey.General.emergencyRechargeTitle),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.t(com.etrisad.zenith.i18n.StringKey.General.emergencyRechargeSubtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                    color = containerColor
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.t(com.etrisad.zenith.i18n.StringKey.General.rechargeDuration),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            IconButton(
                                onClick = { if (minutes >= 5) minutes -= 5 },
                                modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                            ) {
                                Text("-", style = MaterialTheme.typography.headlineMedium)
                            }
                            Text(
                                text = when {
                                    minutes >= 1440 -> "${minutes / 1440}d" + if (minutes % 1440 > 0) " ${(minutes % 1440) / 60}h" else ""
                                    minutes >= 60 -> "${minutes / 60}h" + if (minutes % 60 > 0) " ${minutes % 60}m" else ""
                                    else -> "${minutes}m"
                                },
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            IconButton(
                                onClick = { if (minutes < 1440) minutes += 5 },
                                modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                            ) {
                                Text("+", style = MaterialTheme.typography.headlineMedium)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                ZenithGroupedButton(size = ZenithButtonSize.Small) {
                    val presets = listOf(60, 180, 1440)
                    presets.forEachIndexed { index, preset ->
                        val isSelected = minutes == preset
                        val label = when {
                            preset >= 1440 -> "${preset / 1440}d"
                            preset >= 60 -> "${preset / 60}h"
                            else -> "${preset}m"
                        }
                        val pShape = when (index) {
                            0 -> RoundedCornerShape(bottomStart = 28.dp, topStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp)
                            presets.lastIndex -> RoundedCornerShape(bottomEnd = 28.dp, topEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                        ZenithButtonWeighted(
                            onClick = { minutes = preset },
                            text = label,
                            type = if (isSelected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                            size = ZenithButtonSize.Small,
                            selected = isSelected,
                            shape = pShape,
                            isFirst = index == 0,
                            isLast = index == presets.lastIndex,
                            contentScaleEnabled = false
                        )
                    }
                }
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
                ZenithButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onSave(minutes)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = strings.t(com.etrisad.zenith.i18n.StringKey.General.saveDuration)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayStartTimeBottomSheet(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    val context = LocalContext.current
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentLocale = androidx.compose.ui.text.intl.Locale.current.platformLocale

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    val scrollState = rememberScrollState()

    var showTimePicker by remember { mutableStateOf(false) }
    var selectedHour by remember { mutableIntStateOf(initialHour) }
    var selectedMinute by remember { mutableIntStateOf(initialMinute) }

    val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()

    if (showTimePicker) {
        ZenithVibrantTimePickerDialog(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            is24Hour = is24Hour,
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                selectedHour = h
                selectedMinute = m
                showTimePicker = false
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
                ) {
                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.t(com.etrisad.zenith.i18n.StringKey.General.dayStart),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.t(com.etrisad.zenith.i18n.StringKey.General.dayStartSubtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                ZenithTimeDisplayCard(
                    label = strings.t(com.etrisad.zenith.i18n.StringKey.General.dayResetsAt),
                    timeText = com.etrisad.zenith.util.DateTimeUtils.formatClockTime(selectedHour, selectedMinute, is24Hour, currentLocale),
                    onClick = { showTimePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                    containerColor = containerColor
                )

                Spacer(modifier = Modifier.height(4.dp))

                ZenithGroupedButton(size = ZenithButtonSize.Small) {
                    val presets = listOf(0 to 0, 6 to 0, 9 to 0, 12 to 0)
                    presets.forEachIndexed { index, (ph, pm) ->
                        val isSelected = selectedHour == ph && selectedMinute == pm
                        val label = if (ph == 0 && pm == 0) {
                            strings.t(com.etrisad.zenith.i18n.StringKey.General.midnight)
                        } else {
                            com.etrisad.zenith.util.DateTimeUtils.formatClockTime(ph, pm, is24Hour, currentLocale)
                        }
                        val pShape = when (index) {
                            0 -> RoundedCornerShape(bottomStart = 28.dp, topStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp)
                            presets.lastIndex -> RoundedCornerShape(bottomEnd = 28.dp, topEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                        ZenithButtonWeighted(
                            onClick = {
                                selectedHour = ph
                                selectedMinute = pm
                            },
                            text = label,
                            type = if (isSelected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                            size = ZenithButtonSize.Small,
                            selected = isSelected,
                            shape = pShape,
                            isFirst = index == 0,
                            isLast = index == presets.lastIndex,
                            contentScaleEnabled = false
                        )
                    }
                }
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
                ZenithButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onSave(selectedHour, selectedMinute)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = strings.t(com.etrisad.zenith.i18n.StringKey.General.saveDayStartTime)
                )
            }
        }
    }
}

private fun durationLabel(strings: com.etrisad.zenith.i18n.AppStrings, minutes: Int): String = when {
    minutes >= 1440 -> if (minutes / 1440 > 1) {
        strings.t(com.etrisad.zenith.i18n.StringKey.General.durationDays, minutes / 1440)
    } else {
        strings.t(com.etrisad.zenith.i18n.StringKey.General.durationDay, minutes / 1440)
    }
    minutes >= 60 -> if (minutes / 60 > 1) {
        strings.t(com.etrisad.zenith.i18n.StringKey.General.durationHours, minutes / 60)
    } else {
        strings.t(com.etrisad.zenith.i18n.StringKey.General.durationHour, minutes / 60)
    }
    minutes > 1 -> strings.t(com.etrisad.zenith.i18n.StringKey.General.durationMinutes, minutes)
    else -> strings.t(com.etrisad.zenith.i18n.StringKey.General.durationMinute, minutes)
}
