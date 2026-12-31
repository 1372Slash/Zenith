package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.MindfulGatewayDefaults
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.featureContainerSharedKey
import com.etrisad.zenith.ui.components.focus.CardGroup
import com.etrisad.zenith.ui.components.focus.MultiAppPickerBottomSheet
import com.etrisad.zenith.ui.components.focus.ZenithDropdown
import com.etrisad.zenith.ui.components.focus.ZenithScrollField
import com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat
import com.etrisad.zenith.ui.components.focus.rememberZenithScrollFieldState
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import com.etrisad.zenith.ui.viewmodel.PickerTab
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.InstalledAppsCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProtectionSettings(
    preferences: UserPreferences,
    onMindfulGatewayEnabledChange: (Boolean) -> Unit,
    onMindfulGatewayDefaultsSave: (
        maxUses: Int,
        refreshMinutes: Int,
        maxEmergencyUses: Int,
        remindersEnabled: Boolean,
        strictModeEnabled: Boolean,
        pausePointEnabled: Boolean,
        endOverlayEnabled: Boolean,
        autoQuitEnabled: Boolean,
    ) -> Unit,
    onMindfulGatewayExcludedPackagesChange: (Set<String>) -> Unit = {},
    onEarlyKickEnabledChange: (Boolean) -> Unit,
    onIncentiveLockEnabledChange: (Boolean) -> Unit,
    onIncentiveLockDisableRequest: () -> Unit,
    onIncentiveLockCancelDisableRequest: () -> Unit,
    onWebsiteBlockerBlockAdultChange: (Boolean) -> Unit,
    onWebsiteBlockerKeywordsChange: (List<String>) -> Unit,
    onNavigateToPausePoint: () -> Unit,
    onNavigateToReelsShield: () -> Unit,
    onNavigateToRedirectShield: () -> Unit,
    onNavigateToLockdown: () -> Unit,
    onNavigateToTamperProtection: () -> Unit,
    goalCount: Int
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val F = StringKey.Features
    var showConfirmSheet by remember { mutableStateOf(false) }
    var showGatewayDefaultsSheet by remember { mutableStateOf(false) }
    var showGatewayExcludedSheet by remember { mutableStateOf(false) }
    var showKeywordsSheet by remember { mutableStateOf(false) }

    if (showKeywordsSheet) {
        WebsiteBlockerKeywordsBottomSheet(
            initialKeywords = preferences.websiteBlockerKeywords,
            onDismiss = { showKeywordsSheet = false },
            onSave = onWebsiteBlockerKeywordsChange
        )
    }

    if (showGatewayDefaultsSheet) {
        MindfulGatewayDefaultsBottomSheet(
            initialMaxUses = preferences.mindfulGatewayMaxUses,
            initialRefreshMinutes = preferences.mindfulGatewayRefreshMinutes,
            initialMaxEmergencyUses = preferences.mindfulGatewayMaxEmergencyUses,
            initialRemindersEnabled = preferences.mindfulGatewayRemindersEnabled,
            initialStrictModeEnabled = preferences.mindfulGatewayStrictModeEnabled,
            initialPausePointEnabled = preferences.mindfulGatewayPausePointEnabled,
            initialEndOverlayEnabled = preferences.mindfulGatewayEndOverlayEnabled,
            initialAutoQuitEnabled = preferences.mindfulGatewayAutoQuitEnabled,
            onDismiss = { showGatewayDefaultsSheet = false },
            onSave = onMindfulGatewayDefaultsSave
        )
    }

    if (showGatewayExcludedSheet) {
        MindfulGatewayExcludedAppsPickerSheet(
            initialExcluded = preferences.mindfulGatewayExcludedPackages,
            title = strings.t(F.mindfulGatewayExcludedApps),
            subtitle = strings.t(F.mindfulGatewayExcludedAppsSubtitle),
            onDismiss = { showGatewayExcludedSheet = false },
            onSave = { packages ->
                onMindfulGatewayExcludedPackagesChange(packages)
                showGatewayExcludedSheet = false
            }
        )
    }

    if (showConfirmSheet) {
        ConfirmBottomSheet(
            onDismiss = { showConfirmSheet = false },
            onConfirm = {
                onIncentiveLockDisableRequest()
                showConfirmSheet = false
            },
            leverCount = 10,
            showTimeSelection = false
        )
    }

    Column {
        PreferenceCategory(title = strings.t(F.appContentShields))

        Box(modifier = Modifier.onboardingAnchor("features.mindful_gateway")) {
            SettingsToggle(
                title = strings.t(F.mindfulGateway),
                description = strings.t(F.mindfulGatewayDesc),
                checked = preferences.mindfulGatewayEnabled,
                onCheckedChange = onMindfulGatewayEnabledChange,
                icon = ZenithIcons.AutoFixHigh,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )
        }

        AnimatedVisibility(
            visible = preferences.mindfulGatewayEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(F.mindfulGatewayDefaults),
                    summary = strings.t(F.mindfulGatewayDefaultsDesc),
                    onClick = { showGatewayDefaultsSheet = true },
                    icon = ZenithIcons.Tune,
                    shape = RoundedCornerShape(8.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(F.mindfulGatewayExcludedApps),
                    summary = when (val excludedCount = preferences.mindfulGatewayExcludedPackages.size) {
                        0 -> strings.t(F.mindfulGatewayExcludedAppsNone)
                        1 -> strings.t(F.mindfulGatewayExcludedAppsOne)
                        else -> strings.t(F.mindfulGatewayExcludedAppsCount, excludedCount)
                    },
                    onClick = { showGatewayExcludedSheet = true },
                    icon = ZenithIcons.Apps,
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.pause_point")) {
            SettingsActionItem(
                title = strings.t(F.pausePoint),
                summary = if (preferences.pausePointEnabled) {
                    val count = preferences.pausePointTaskTypes.size
                    if (count == 0) strings.t(F.pausePointEnabledNone)
                    else strings.t(F.pausePointEnabledTypes, count)
                } else {
                    strings.t(F.pausePointDisabled)
                },
                onClick = onNavigateToPausePoint,
                icon = ZenithIcons.PauseCircle,
                shape = RoundedCornerShape(8.dp),
                containerSharedKey = remember {
                    featureContainerSharedKey("pause_point", AppSharedTransition.ORIGIN_SETTINGS_PROTECTION)
                }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.reels_shield")) {
            SettingsActionItem(
                title = strings.t(F.reelsShield),
                summary = if (preferences.reelsShieldEnabled) {
                    strings.t(F.reelsShieldOn, preferences.reelsShieldDailyLimit, preferences.reelsShieldPackages.size)
                } else {
                    strings.t(F.reelsShieldOff)
                },
                onClick = onNavigateToReelsShield,
                icon = ZenithIcons.SwapVert,
                shape = RoundedCornerShape(8.dp),
                containerSharedKey = remember {
                    featureContainerSharedKey("reels_shield", AppSharedTransition.ORIGIN_SETTINGS_PROTECTION)
                }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(F.redirectShield),
            summary = if (preferences.redirectShieldEnabled) {
                strings.t(F.redirectShieldOn, preferences.redirectShieldApps.size, preferences.redirectShieldTriggerApps.size)
            } else {
                strings.t(F.redirectShieldOff)
            },
            onClick = onNavigateToRedirectShield,
            icon = ZenithIcons.Security,
            shape = RoundedCornerShape(8.dp),
            containerSharedKey = remember {
                featureContainerSharedKey("redirect_shield", AppSharedTransition.ORIGIN_SETTINGS_PROTECTION)
            }
        )

        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.onboardingAnchor("features.early_kick")) {
            SettingsToggle(
                title = strings.t(F.earlyKick),
                description = strings.t(F.earlyKickDesc),
                checked = preferences.earlyKickEnabled,
                onCheckedChange = onEarlyKickEnabledChange,
                icon = ZenithIcons.ExitToApp,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.strictnessAntiBypass))

        Box(modifier = Modifier.onboardingAnchor("features.lockdown")) {
            SettingsActionItem(
                title = strings.t(F.lockdown),
                summary = if (preferences.lockdownEnabled && preferences.isInLockdown()) {
                    strings.t(F.lockdownRestricted)
                } else {
                    strings.t(F.lockdownDesc)
                },
                onClick = onNavigateToLockdown,
                icon = ZenithIcons.Lock,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                containerSharedKey = remember {
                    featureContainerSharedKey("lockdown", AppSharedTransition.ORIGIN_SETTINGS_PROTECTION)
                }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(F.tamperProtection),
            summary = if (preferences.tamperProtectionEnabled) {
                strings.t(F.tamperProtectionOn)
            } else {
                strings.t(F.tamperProtectionOff)
            },
            onClick = onNavigateToTamperProtection,
            icon = ZenithIcons.AdminPanelSettings,
            shape = RoundedCornerShape(8.dp),
            containerSharedKey = remember {
                featureContainerSharedKey("tamper_protection", AppSharedTransition.ORIGIN_SETTINGS_PROTECTION)
            }
        )

        Spacer(modifier = Modifier.height(4.dp))
        val isDisablingIncentiveLock = preferences.incentiveLockDisableRequestTimestamp > 0

        SettingsToggle(
            title = strings.t(F.incentiveLock),
            description = strings.t(F.incentiveLockDesc),
            checked = preferences.incentiveLockEnabled,
            onCheckedChange = { enabled ->
                if (enabled) {
                    if (goalCount > 0) {
                        onIncentiveLockEnabledChange(true)
                    } else {
                        Toast.makeText(context, strings.t(F.incentiveLockAddGoal), Toast.LENGTH_SHORT).show()
                    }
                } else {
                    showConfirmSheet = true
                }
            },
            icon = ZenithIcons.Lock,
            enabled = (preferences.incentiveLockEnabled || goalCount > 0) && !isDisablingIncentiveLock,
            shape = if (isDisablingIncentiveLock) {
                RoundedCornerShape(8.dp)
            } else {
                RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            }
        )

        AnimatedVisibility(
            visible = isDisablingIncentiveLock,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            val deactivationTime = preferences.incentiveLockDisableRequestTimestamp + 3600000L
            var timeLeftMillis by remember(preferences.incentiveLockDisableRequestTimestamp) {
                mutableLongStateOf(deactivationTime - System.currentTimeMillis())
            }

            LaunchedEffect(preferences.incentiveLockDisableRequestTimestamp) {
                if (preferences.incentiveLockDisableRequestTimestamp > 0) {
                    while (timeLeftMillis > 0) {
                        timeLeftMillis = deactivationTime - System.currentTimeMillis()
                        if (timeLeftMillis <= 0) {
                            onIncentiveLockEnabledChange(false)
                            onIncentiveLockCancelDisableRequest()
                        }
                        delay(1000)
                    }
                }
            }

            Column {
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZenithIcon(
                            ZenithIcons.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                strings.t(F.incentiveLockDisabling),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            val is24Hour = rememberIs24HourFormat()
                            val minutesLeft = (timeLeftMillis / 60000).coerceAtLeast(0)
                            val secondsLeft = ((timeLeftMillis % 60000) / 1000).coerceAtLeast(0)
                            val timeStr = String.format("%02d:%02d", minutesLeft, secondsLeft)
                            val targetTimeStr = DateTimeUtils.formatClockTimeMillis(deactivationTime, is24Hour)
                            Text(
                                strings.t(F.incentiveLockDisablingIn, timeStr, targetTimeStr),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f)
                            )
                        }
                        IconButton(onClick = onIncentiveLockCancelDisableRequest) {
                            ZenithIcon(
                                ZenithIcons.Close,
                                contentDescription = strings.t(StringKey.Language.cancel),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.websiteBlocking))

        SettingsToggle(
            title = strings.t(F.blockAdultWebsites),
            description = strings.t(F.blockAdultWebsitesDesc),
            checked = preferences.websiteBlockerBlockAdult,
            onCheckedChange = onWebsiteBlockerBlockAdultChange,
            icon = ZenithIcons.Security,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(F.blockedKeywords),
            summary = strings.t(F.blockedKeywordsSummary, preferences.websiteBlockerKeywords.size),
            onClick = { showKeywordsSheet = true },
            icon = ZenithIcons.Description,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindfulGatewayDefaultsBottomSheet(
    initialMaxUses: Int,
    initialRefreshMinutes: Int,
    initialMaxEmergencyUses: Int,
    initialRemindersEnabled: Boolean,
    initialStrictModeEnabled: Boolean,
    initialPausePointEnabled: Boolean,
    initialEndOverlayEnabled: Boolean,
    initialAutoQuitEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val F = StringKey.Features
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    val safeInitialMaxUses = initialMaxUses.coerceAtLeast(0)
    val maxUsesItemCount = maxOf(100, safeInitialMaxUses + 1)
    val maxUsesState = rememberZenithScrollFieldState(
        itemCount = maxUsesItemCount,
        index = safeInitialMaxUses
    )
    var refreshMinutes by remember { mutableIntStateOf(initialRefreshMinutes) }
    val safeInitialMaxEmergency = initialMaxEmergencyUses.coerceAtLeast(0)
    val maxEmergencyItemCount = maxOf(21, safeInitialMaxEmergency + 1)
    val maxEmergencyState = rememberZenithScrollFieldState(
        itemCount = maxEmergencyItemCount,
        index = safeInitialMaxEmergency
    )
    var remindersEnabled by remember { mutableStateOf(initialRemindersEnabled) }
    var strictModeEnabled by remember { mutableStateOf(initialStrictModeEnabled) }
    var pausePointEnabled by remember { mutableStateOf(initialPausePointEnabled) }
    var endOverlayEnabled by remember { mutableStateOf(initialEndOverlayEnabled) }
    var autoQuitEnabled by remember { mutableStateOf(initialAutoQuitEnabled) }

    val refreshOptions = listOf(
        "Every 30 Minutes" to 30,
        "Every 1 Hour" to 60,
        "Every 2 Hours" to 120,
        "Every 6 Hours" to 360,
        "Every 12 Hours" to 720,
        "Every 24 Hours" to 1440
    )

    val currentMaxUses = maxUsesState.selectedOption
    val currentMaxEmergency = maxEmergencyState.selectedOption

    val hasChanges = currentMaxUses != initialMaxUses ||
        refreshMinutes != initialRefreshMinutes ||
        currentMaxEmergency != initialMaxEmergencyUses ||
        remindersEnabled != initialRemindersEnabled ||
        strictModeEnabled != initialStrictModeEnabled ||
        pausePointEnabled != initialPausePointEnabled ||
        endOverlayEnabled != initialEndOverlayEnabled ||
        autoQuitEnabled != initialAutoQuitEnabled

    val topShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.t(F.mindfulGatewayDefaults),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.t(F.gatewayDefaultsSubtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = strings.t(F.gatewayDefaultsHint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 16.dp)
                    ) {
                        Spacer(modifier = Modifier.height(24.dp))

                        PreferenceCategory(title = strings.t(F.gatewayLimitsSection))

                        CardGroup(shape = topShape, containerColor = containerColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Timer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.t(F.gatewayTimesOfUses),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.t(F.gatewayTimesOfUsesDesc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ZenithScrollField(
                                    state = maxUsesState,
                                    contentDescription = "Select skip allowance between 0 and ${maxUsesItemCount - 1}",
                                    modifier = Modifier.size(width = 68.dp, height = 60.dp),
                                    parentContainerColor = containerColor,
                                    compact = true,
                                    fieldAccessibilityDescription = { index ->
                                        if (index == 1) "$index use" else "$index uses"
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.t(F.gatewayRefreshPeriod),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.t(F.gatewayRefreshPeriodDesc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ZenithDropdown(
                                    options = refreshOptions,
                                    selectedOption = refreshMinutes,
                                    onOptionSelected = { refreshMinutes = it },
                                    width = 160.dp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = bottomShape, containerColor = containerColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.t(F.gatewayEmergencyUses),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.t(F.gatewayEmergencyUsesDesc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ZenithScrollField(
                                    state = maxEmergencyState,
                                    contentDescription = "Select emergency access uses between 0 and ${maxEmergencyItemCount - 1}",
                                    modifier = Modifier.size(width = 68.dp, height = 60.dp),
                                    parentContainerColor = containerColor,
                                    compact = true,
                                    fieldAccessibilityDescription = { index ->
                                        if (index == 1) "$index emergency use" else "$index emergency uses"
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        PreferenceCategory(title = strings.t(F.gatewaySettingsSection))

                        CardGroup(shape = topShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = strings.t(F.gatewayShowReminders),
                                description = strings.t(F.gatewayShowRemindersDesc),
                                checked = remindersEnabled,
                                onCheckedChange = { remindersEnabled = it },
                                icon = ZenithIcons.NotificationsActive,
                                shape = topShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = strings.t(F.gatewayStrictMode),
                                description = strings.t(F.gatewayStrictModeDesc),
                                checked = strictModeEnabled,
                                onCheckedChange = { strictModeEnabled = it },
                                icon = ZenithIcons.GppGood,
                                shape = middleShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = strings.t(F.pausePoint),
                                description = strings.t(F.gatewayPausePointDesc),
                                checked = pausePointEnabled,
                                onCheckedChange = { pausePointEnabled = it },
                                icon = ZenithIcons.PauseCircle,
                                shape = middleShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = middleShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = strings.t(F.gatewayEndOverlay),
                                description = strings.t(F.gatewayEndOverlayDesc),
                                checked = endOverlayEnabled,
                                onCheckedChange = { value ->
                                    endOverlayEnabled = value
                                    if (!value) autoQuitEnabled = true
                                },
                                icon = ZenithIcons.Layers,
                                shape = middleShape
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        CardGroup(shape = bottomShape, containerColor = containerColor) {
                            SettingsToggle(
                                title = strings.t(F.gatewayAutoQuit),
                                description = strings.t(F.gatewayAutoQuitDesc),
                                checked = autoQuitEnabled,
                                onCheckedChange = { value ->
                                    autoQuitEnabled = value
                                    if (!value) endOverlayEnabled = true
                                },
                                icon = ZenithIcons.ExitToApp,
                                shape = bottomShape
                            )
                        }

                        Spacer(modifier = Modifier.height(28.dp))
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
                ZenithGroupedButton {
                    ZenithButtonWeighted(
                        onClick = {
                            scope.launch {
                                launch { maxUsesState.animateScrollToOption(MindfulGatewayDefaults.MAX_USES_PER_PERIOD.coerceIn(0, maxUsesItemCount - 1)) }
                                launch { maxEmergencyState.animateScrollToOption(MindfulGatewayDefaults.MAX_EMERGENCY_USES.coerceIn(0, maxEmergencyItemCount - 1)) }
                            }
                            refreshMinutes = MindfulGatewayDefaults.REFRESH_PERIOD_MINUTES
                            remindersEnabled = MindfulGatewayDefaults.REMINDERS_ENABLED
                            strictModeEnabled = MindfulGatewayDefaults.STRICT_MODE_ENABLED
                            pausePointEnabled = MindfulGatewayDefaults.PAUSE_POINT_ENABLED
                            endOverlayEnabled = MindfulGatewayDefaults.END_OVERLAY_ENABLED
                            autoQuitEnabled = MindfulGatewayDefaults.AUTO_QUIT_ENABLED
                            onSave(
                                MindfulGatewayDefaults.MAX_USES_PER_PERIOD,
                                MindfulGatewayDefaults.REFRESH_PERIOD_MINUTES,
                                MindfulGatewayDefaults.MAX_EMERGENCY_USES,
                                MindfulGatewayDefaults.REMINDERS_ENABLED,
                                MindfulGatewayDefaults.STRICT_MODE_ENABLED,
                                MindfulGatewayDefaults.PAUSE_POINT_ENABLED,
                                MindfulGatewayDefaults.END_OVERLAY_ENABLED,
                                MindfulGatewayDefaults.AUTO_QUIT_ENABLED
                            )
                        },
                        text = strings.t(StringKey.Appearance.glassReset),
                        type = ZenithButtonType.Tonal,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        weight = 1f,
                        isFirst = true,
                        isLast = false
                    )
                    ZenithButtonWeighted(
                        onClick = {
                            scope.launch {
                                sheetState.hide()
                                onSave(
                                    currentMaxUses,
                                    refreshMinutes,
                                    currentMaxEmergency,
                                    remindersEnabled,
                                    strictModeEnabled,
                                    pausePointEnabled,
                                    endOverlayEnabled,
                                    autoQuitEnabled
                                )
                                onDismiss()
                            }
                        },
                        text = strings.t(F.gatewaySaveDefaults),
                        weight = 1.5f,
                        isFirst = false,
                        isLast = true,
                        enabled = hasChanges
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun MindfulGatewayExcludedAppsPickerSheet(
    initialExcluded: Set<String>,
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    val context = LocalContext.current
    val initialOrder = remember { initialExcluded }
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var installedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedApps by remember { mutableStateOf(initialExcluded) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val (loadedApps, installedSet) = withContext(Dispatchers.IO) {
            val launchable = InstalledAppsCache.getLaunchableApps(context)
                .map { AppInfo(packageName = it.packageName, appName = it.label) }
                .sortedWith(compareBy<AppInfo>({ it.packageName !in initialOrder }, { it.appName.lowercase() }))
            val allInstalled = InstalledAppsCache.getInstalledPackageNames(context)
            launchable to allInstalled
        }
        apps = loadedApps
        installedPackages = installedSet
    }

    val uiState = remember(apps, installedPackages, searchQuery, selectedApps) {
        FocusUiState(
            installedApps = apps,
            installedPackages = installedPackages,
            topApps = emptyList(),
            searchQuery = searchQuery,
            selectedAppsForSchedule = selectedApps,
            pickerTab = PickerTab.APPS
        )
    }

    MultiAppPickerBottomSheet(
        uiState = uiState,
        onDismiss = onDismiss,
        onAppToggled = { packageName ->
            selectedApps = if (packageName in selectedApps) {
                selectedApps - packageName
            } else {
                selectedApps + packageName
            }
        },
        onConfirm = { onSave(selectedApps) },
        onSearchQueryChange = { searchQuery = it },
        showTabs = false,
        title = title,
        subtitle = subtitle,
        allowEmptySelection = true,
        confirmIcon = ZenithIcons.Check
    )
}
