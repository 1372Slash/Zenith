package com.etrisad.zenith.ui.components.focus

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.viewmodel.AppInfo
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShieldSettingsBottomSheet(
    appInfo: AppInfo,
    usageToday: Long,
    existingShield: ShieldEntity?,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Int, Int, Boolean, LimitPeriod, Set<Int>) -> Unit
) {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    val screenHeight = configuration.screenHeightDp.dp
    var timeLimitEnabled by remember { mutableStateOf(existingShield?.hasTimeLimit ?: true) }
    val initialMinutes = existingShield?.takeIf { it.hasTimeLimit }?.timeLimitMinutes ?: 30
    val initialHours = initialMinutes / 60
    var selectedPeriod by remember { mutableStateOf(existingShield?.limitPeriod ?: LimitPeriod.DAILY) }
    var selectedHours by remember { mutableIntStateOf(initialHours) }
    val hourItemCount = when (selectedPeriod) {
        LimitPeriod.DAILY -> maxOf(24, if (existingShield?.limitPeriod == LimitPeriod.DAILY) initialHours + 1 else 24)
        LimitPeriod.WEEKLY -> maxOf(100, initialHours + 1)
    }
    val hourState = key(hourItemCount) {
        rememberZenithScrollFieldState(
            itemCount = hourItemCount,
            index = selectedHours.coerceIn(0, hourItemCount - 1)
        )
    }
    val minuteState = rememberZenithScrollFieldState(
        itemCount = 60,
        index = (initialMinutes % 60).coerceIn(0, 59)
    )
    LaunchedEffect(hourState.selectedOption) {
        selectedHours = hourState.selectedOption
    }
    val initialMaxEmergency = (existingShield?.maxEmergencyUses ?: 3).coerceAtLeast(0)
    val maxEmergencyItemCount = maxOf(21, initialMaxEmergency + 1)
    val maxEmergencyState = rememberZenithScrollFieldState(
        itemCount = maxEmergencyItemCount,
        index = initialMaxEmergency
    )
    var sessionPromptEnabled by remember { mutableStateOf(existingShield?.isSessionPromptEnabled ?: true) }
    var remindersEnabled by remember { mutableStateOf(existingShield?.isRemindersEnabled ?: true) }
    var strictModeEnabled by remember { mutableStateOf(existingShield?.isStrictModeEnabled ?: false) }
    var autoQuitEnabled by remember { mutableStateOf(existingShield?.isAutoQuitEnabled ?: false) }
    var endOverlayEnabled by remember { mutableStateOf(existingShield?.isEndOverlayEnabled ?: true) }
    var pausePointEnabled by remember { mutableStateOf(existingShield?.isPausePointEnabled ?: true) }
    var isDelayAppEnabled by remember { mutableStateOf(existingShield?.isDelayAppEnabled ?: false) }
    val initialMaxUses = (existingShield?.maxUsesPerPeriod ?: 5).coerceAtLeast(0)
    val maxUsesItemCount = maxOf(100, initialMaxUses + 1)
    val maxUsesState = rememberZenithScrollFieldState(
        itemCount = maxUsesItemCount,
        index = initialMaxUses
    )
    var refreshPeriodMinutes by remember { mutableIntStateOf(existingShield?.refreshPeriodMinutes ?: 60) }
    var activeDays by remember { mutableStateOf(existingShield?.activeDays ?: setOf(1, 2, 3, 4, 5, 6, 7)) }

    val isPreventEdit = remember(existingShield, usageToday) {
        if (existingShield != null) {
            if (existingShield.hasTimeLimit) {
                val limitMillis = existingShield.timeLimitMinutes * 60 * 1000L
                limitMillis > 0 && usageToday >= (limitMillis * 0.5)
            } else {
                val now = System.currentTimeMillis()
                val refreshMillis = existingShield.refreshPeriodMinutes * 60 * 1000L
                val periodExpired = existingShield.lastPeriodResetTimestamp > 0L &&
                    (now - existingShield.lastPeriodResetTimestamp) >= refreshMillis
                val effectiveUses = if (periodExpired) 0 else existingShield.currentPeriodUses
                existingShield.maxUsesPerPeriod > 0 && effectiveUses >= (existingShield.maxUsesPerPeriod * 0.5)
            }
        } else false
    }

    val refreshOptions = listOf(
        "Every 30 Minutes" to 30,
        "Every 1 Hour" to 60,
        "Every 2 Hours" to 120,
        "Every 6 Hours" to 360,
        "Every 12 Hours" to 720,
        "Every 24 Hours" to 1440
    )

    var isLockDetailExpanded by remember { mutableStateOf(false) }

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
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val isWebsite = appInfo.packageName.startsWith("zenith-web:")
                        val settingsIconShape = appIconShape(isWebsite)
                        SubcomposeAsyncImage(
                            model = "app-icon://${appInfo.packageName}",
                            contentDescription = null,
                            modifier = Modifier
                                .size(72.dp)
                                .then(
                                    if (isWebsite) Modifier.background(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        settingsIconShape
                                    ) else Modifier
                                )
                                .clip(settingsIconShape),
                            contentScale = ContentScale.Crop,
                            error = {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(settingsIconShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        if (isWebsite) ZenithIcons.Language else ZenithIcons.Android,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = appInfo.appName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Shield Settings",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Today: ${formatRemainingTime(usageToday)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                    ) {
                        val topShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                        val middleShape = RoundedCornerShape(8.dp)
                        val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)

                        Spacer(modifier = Modifier.height(24.dp))

                        val timeLimitBlockAlpha by animateFloatAsState(
                            targetValue = if (timeLimitEnabled) 1f else 0.5f,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "timeLimitBlockAlpha"
                        )

                        Column(modifier = Modifier.alpha(timeLimitBlockAlpha)) {
                            ZenithGroupedButton(size = ZenithButtonSize.Medium) {
                                val isDaily = selectedPeriod == LimitPeriod.DAILY
                                ZenithButtonWeighted(
                                    onClick = { selectedPeriod = LimitPeriod.DAILY },
                                    text = "Daily",
                                    type = if (isDaily) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                    selected = isDaily,
                                    enabled = timeLimitEnabled,
                                    size = ZenithButtonSize.Medium,
                                    shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                                    isLast = false,
                                    isDisableWeight = true,
                                    containerColor = if (isDaily) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                    contentColor = if (isDaily) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                ZenithButtonWeighted(
                                    onClick = { selectedPeriod = LimitPeriod.WEEKLY },
                                    text = "Weekly",
                                    type = if (!isDaily) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                    selected = !isDaily,
                                    enabled = timeLimitEnabled,
                                    size = ZenithButtonSize.Medium,
                                    shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp),
                                    isFirst = false,
                                    isDisableWeight = true,
                                    containerColor = if (!isDaily) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                    contentColor = if (!isDaily) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = middleShape,
                                    color = containerColor
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Hours",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        ZenithScrollField(
                                            state = hourState,
                                            contentDescription = "Select hours between 0 and ${hourItemCount - 1}",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(76.dp),
                                            enabled = timeLimitEnabled,
                                            parentContainerColor = containerColor,
                                            showContainer = false,
                                            fieldAccessibilityDescription = { index ->
                                                if (index == 1) "$index hour" else "$index hours"
                                            }
                                        )
                                    }
                                }

                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = middleShape,
                                    color = containerColor
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Minutes",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        ZenithScrollField(
                                            state = minuteState,
                                            contentDescription = "Select minutes between 0 and 59",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(76.dp),
                                            enabled = timeLimitEnabled,
                                            parentContainerColor = containerColor,
                                            showContainer = false,
                                            fieldAccessibilityDescription = { index ->
                                                if (index == 1) "$index minute" else "$index minutes"
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            ZenithGroupedButton(size = ZenithButtonSize.Small) {
                                val presets = when (selectedPeriod) {
                                    LimitPeriod.DAILY -> listOf(15, 30, 60, 120)
                                    LimitPeriod.WEEKLY -> listOf(60, 120, 300, 600)
                                }
                                presets.forEachIndexed { index, preset ->
                                    val isPresetSelected = (hourState.selectedOption * 60 + minuteState.selectedOption) == preset
                                    val pShape = RoundedCornerShape(8.dp)
                                    ZenithButtonWeighted(
                                        onClick = {
                                            scope.launch {
                                                launch { hourState.animateScrollToOption(preset / 60) }
                                                launch { minuteState.animateScrollToOption(preset % 60) }
                                            }
                                        },
                                        text = if (preset >= 60) "${preset / 60}h" else "${preset}m",
                                        type = if (isPresetSelected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                        size = ZenithButtonSize.Small,
                                        selected = isPresetSelected,
                                        enabled = timeLimitEnabled,
                                        shape = pShape,
                                        isFirst = index == 0,
                                        isLast = index == presets.lastIndex,
                                        contentScaleEnabled = false
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                val dayNames = listOf("S", "M", "T", "W", "T", "F", "S")
                ZenithGroupedButton(size = ZenithButtonSize.Small) {
                    dayNames.forEachIndexed { index, dayLabel ->
                        val dayNum = index + 1
                        val isSelected = dayNum in activeDays
                        val pShape = when (index) {
                            0 -> RoundedCornerShape(bottomStart = 28.dp, topStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp)
                            dayNames.lastIndex -> RoundedCornerShape(bottomEnd = 28.dp, topEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                        ZenithButtonWeighted(
                            onClick = {
                                activeDays = if (isSelected) {
                                    if (activeDays.size > 1) activeDays - dayNum else activeDays
                                } else {
                                    activeDays + dayNum
                                }
                            },
                            text = dayLabel,
                            type = if (isSelected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                            size = ZenithButtonSize.Small,
                            selected = isSelected,
                            shape = pShape,
                            isFirst = index == 0,
                            isLast = index == dayNames.lastIndex,
                            contentScaleEnabled = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                PreferenceCategory(title = "Limits")

                CardGroup(shape = topShape, containerColor = containerColor, enabled = sessionPromptEnabled) {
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
                                text = "Opening Limit",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Max opens per refresh period",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ZenithScrollField(
                            state = maxUsesState,
                            contentDescription = "Select daily opening limit between 0 and ${maxUsesItemCount - 1}",
                            modifier = Modifier.size(width = 68.dp, height = 60.dp),
                            enabled = sessionPromptEnabled,
                            parentContainerColor = containerColor,
                            compact = true,
                            fieldAccessibilityDescription = { index ->
                                if (index == 1) "$index use" else "$index uses"
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                CardGroup(shape = middleShape, containerColor = containerColor, enabled = sessionPromptEnabled) {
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
                                text = "Reset Every",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "How often your opening limit refreshes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ZenithDropdown(
                            options = refreshOptions,
                            selectedOption = refreshPeriodMinutes,
                            onOptionSelected = { refreshPeriodMinutes = it },
                            width = 160.dp,
                            enabled = sessionPromptEnabled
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
                                text = "Emergency Passes",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Extra unlocks for urgent moments",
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

                PreferenceCategory(title = "Protection Mode")

                CardGroup(shape = topShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = "Time Limit",
                        description = "Cap total daily or weekly screen time. Turn off to only prompt on open",
                        checked = timeLimitEnabled,
                        onCheckedChange = { value ->
                            timeLimitEnabled = value
                            if (!value) sessionPromptEnabled = true
                        },
                        icon = ZenithIcons.Timer,
                        shape = topShape
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                CardGroup(shape = bottomShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = "Session Prompt",
                        description = "Choose how long to stay each time you open this app",
                        checked = sessionPromptEnabled,
                        onCheckedChange = { value ->
                            sessionPromptEnabled = value
                            if (!value) timeLimitEnabled = true
                        },
                        icon = ZenithIcons.HourglassTop,
                        shape = bottomShape
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                PreferenceCategory(title = "Extra Friction")

                CardGroup(shape = topShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = "Strict Mode",
                        description = "Block extra time extensions once your limit runs out",
                        checked = strictModeEnabled,
                        onCheckedChange = { strictModeEnabled = it },
                        icon = ZenithIcons.GppGood,
                        shape = topShape
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                CardGroup(shape = middleShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = "Reopen Cooldown",
                        description = "Wait briefly before reopening after leaving the app",
                        checked = isDelayAppEnabled,
                        onCheckedChange = { isDelayAppEnabled = it },
                        icon = ZenithIcons.History,
                        shape = middleShape
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                CardGroup(shape = bottomShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = "Pause Point",
                        description = "Complete a quick mindful task before opening",
                        checked = pausePointEnabled,
                        onCheckedChange = { pausePointEnabled = it },
                        icon = ZenithIcons.PauseCircle,
                        shape = bottomShape
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                PreferenceCategory(title = "When Time Runs Out")

                CardGroup(shape = topShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = "Time-Up Warning",
                        description = "Notify you shortly before your session or limit ends",
                        checked = remindersEnabled,
                        onCheckedChange = { remindersEnabled = it },
                        icon = ZenithIcons.NotificationsActive,
                        shape = topShape
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                CardGroup(shape = middleShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = "Shield Screen",
                        description = "Show the blocking screen when your session ends",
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
                        title = "Auto Close App",
                        description = "Automatically return to the home screen when time is up",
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

            val currentLimit = hourState.selectedOption * 60 + minuteState.selectedOption
            val effectiveLimit = if (timeLimitEnabled) currentLimit else 0
            val currentMaxUses = maxUsesState.selectedOption
            val currentMaxEmergency = maxEmergencyState.selectedOption

            val canSave = remember(
                existingShield, isPreventEdit, timeLimitEnabled, currentLimit, currentMaxUses, currentMaxEmergency,
                sessionPromptEnabled, remindersEnabled, strictModeEnabled, pausePointEnabled, autoQuitEnabled, endOverlayEnabled,
                isDelayAppEnabled, refreshPeriodMinutes, selectedPeriod, activeDays
            ) {
                if (timeLimitEnabled && currentLimit <= 0) {
                    false
                } else if (existingShield == null) {
                    true
                } else {
                    val timeLimitEnabledNew = !existingShield.hasTimeLimit && timeLimitEnabled
                    val timeLimitDisabled = existingShield.hasTimeLimit && !timeLimitEnabled
                    val timeLimitChanged = timeLimitEnabled != existingShield.hasTimeLimit

                    val limitDecreased = existingShield.hasTimeLimit && timeLimitEnabled && currentLimit < existingShield.timeLimitMinutes
                    val limitIncreased = existingShield.hasTimeLimit && timeLimitEnabled && currentLimit > existingShield.timeLimitMinutes

                    val usesDecreased = currentMaxUses < existingShield.maxUsesPerPeriod
                    val usesIncreased = currentMaxUses > existingShield.maxUsesPerPeriod

                    val emergencyDecreased = currentMaxEmergency < existingShield.maxEmergencyUses
                    val emergencyIncreased = currentMaxEmergency > existingShield.maxEmergencyUses

                    val sessionPromptChanged = sessionPromptEnabled != existingShield.isSessionPromptEnabled
                    val sessionPromptEnabledNew = !existingShield.isSessionPromptEnabled && sessionPromptEnabled
                    val sessionPromptDisabled = existingShield.isSessionPromptEnabled && !sessionPromptEnabled

                    val remindersEnabledNew = !existingShield.isRemindersEnabled && remindersEnabled
                    val strictEnabled = !existingShield.isStrictModeEnabled && strictModeEnabled
                    val strictDisabled = existingShield.isStrictModeEnabled && !strictModeEnabled

                    val autoQuitEnabledNew = !existingShield.isAutoQuitEnabled && autoQuitEnabled
                    val autoQuitDisabled = existingShield.isAutoQuitEnabled && !autoQuitEnabled

                    val endOverlayChanged = endOverlayEnabled != existingShield.isEndOverlayEnabled
                    val endOverlayDisabled = existingShield.isEndOverlayEnabled && !endOverlayEnabled
                    val endOverlayEnabledNew = !existingShield.isEndOverlayEnabled && endOverlayEnabled

                    val pausePointChanged = pausePointEnabled != existingShield.isPausePointEnabled
                    val pausePointEnabledNew = !existingShield.isPausePointEnabled && pausePointEnabled
                    val pausePointDisabled = existingShield.isPausePointEnabled && !pausePointEnabled

                    val delayEnabledNew = !existingShield.isDelayAppEnabled && isDelayAppEnabled
                    val delayDisabled = existingShield.isDelayAppEnabled && !isDelayAppEnabled

                    val remindersChanged = remindersEnabled != existingShield.isRemindersEnabled
                    val refreshChanged = refreshPeriodMinutes != existingShield.refreshPeriodMinutes
                    val periodChanged = timeLimitEnabled && selectedPeriod != existingShield.limitPeriod
                    val daysChanged = activeDays != existingShield.activeDays

                    val hasPositiveChange = timeLimitEnabledNew || limitDecreased || usesDecreased || emergencyDecreased ||
                            sessionPromptEnabledNew || strictEnabled || autoQuitEnabledNew || pausePointEnabledNew || endOverlayDisabled || delayEnabledNew || remindersEnabledNew || daysChanged

                    val hasNegativeChange = timeLimitDisabled || limitIncreased || usesIncreased || emergencyIncreased ||
                            sessionPromptDisabled || strictDisabled || autoQuitDisabled || endOverlayEnabledNew || pausePointDisabled || delayDisabled || (!remindersEnabledNew && remindersChanged)

                    val hasAnyChange = hasPositiveChange || hasNegativeChange || timeLimitChanged || sessionPromptChanged || remindersChanged || pausePointChanged || endOverlayChanged || refreshChanged || periodChanged || daysChanged

                    if (isPreventEdit) {
                        hasPositiveChange && !hasNegativeChange
                    } else {
                        hasAnyChange
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding()
            ) {
                if (isPreventEdit) {
                    Card(
                        onClick = { isLockDetailExpanded = !isLockDetailExpanded },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ZenithIcon(
                                    symbol = ZenithIcons.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Settings are currently restricted",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                ZenithIcon(
                                    symbol = if (isLockDetailExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            AnimatedVisibility(visible = isLockDetailExpanded) {
                                Column {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = if (existingShield?.hasTimeLimit == false) {
                                            "Shield settings are locked because you've used at least 50% of your opening uses for this period. You can only save changes that make the shield more restrictive (e.g., fewer uses or enabling a time limit) to prevent bypassing."
                                        } else {
                                            "Shield settings are locked because your remaining limit is less than 50%. You can only save changes that make the shield more restrictive (e.g., lower limit) to prevent bypassing."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                ZenithButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onSave(
                                effectiveLimit,
                                currentMaxEmergency,
                                sessionPromptEnabled,
                                remindersEnabled,
                                strictModeEnabled,
                                pausePointEnabled,
                                endOverlayEnabled,
                                autoQuitEnabled,
                                currentMaxUses,
                                refreshPeriodMinutes,
                                isDelayAppEnabled,
                                selectedPeriod,
                                activeDays
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = "Save Shield",
                    enabled = canSave
                )
            }
            }
        }
    }
}
