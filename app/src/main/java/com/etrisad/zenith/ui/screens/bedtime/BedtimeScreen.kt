package com.etrisad.zenith.ui.screens.bedtime

import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.appSharedElement
import com.etrisad.zenith.ui.components.featureContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.etrisad.zenith.util.hasNotificationPolicyAccess
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.components.UsageHistoryCard
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.components.focus.CardGroup
import com.etrisad.zenith.ui.components.focus.PreferenceCategory
import com.etrisad.zenith.ui.components.focus.SettingsToggle
import com.etrisad.zenith.ui.viewmodel.AppUsageInfo
import com.etrisad.zenith.ui.viewmodel.BedtimeViewModel
import com.etrisad.zenith.ui.viewmodel.HourlyUsageInfo
import com.etrisad.zenith.ui.viewmodel.HourlySortType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalTime
import java.util.Locale
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BedtimeScreen(
    viewModel: BedtimeViewModel,
    innerPadding: PaddingValues,
    sharedOrigin: String? = null
) {
    val preferences by viewModel.userPreferences.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val bedtimeContext = LocalContext.current
    val strings = LocalAppStrings.current

    val bedtimeTargetMillis = remember(uiState.bedtimeDurationTotalMillis) { (uiState.bedtimeDurationTotalMillis * 0.1f).toLong() }

    var showAppPicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showPauseSheet by remember { mutableStateOf(false) }
    var selectedHour by remember { mutableStateOf<Int?>(null) }
    var isOtherHourAppsExpanded by remember(selectedHour) { mutableStateOf(false) }
    var hourlySortType by remember { mutableStateOf(HourlySortType.USAGE_TIME) }
    
    val hourlyAppsData = remember(uiState.hourlyUsage, selectedHour, hourlySortType) {
        val hourData = uiState.hourlyUsage.find { it.hour == selectedHour }
        if (hourData != null && hourData.apps.isNotEmpty()) {
            val nonWebsiteApps = hourData.apps.filterNot {
                WebsiteRepository.isWebsitePackageName(it.packageName)
            }
            val sortedApps = when(hourlySortType) {
                HourlySortType.USAGE_TIME -> nonWebsiteApps.sortedByDescending { it.totalTimeVisible }
                HourlySortType.RECENTLY_USED -> nonWebsiteApps.sortedByDescending { it.lastTimeUsed }
            }
            val (regular, low) = sortedApps.partition { it.totalTimeVisible >= 60000L }
            val totalLowTime = low.sumOf { it.totalTimeVisible }
            Triple(hourData, regular, Triple(low, totalLowTime, hourData.hour))
        } else null
    }

    val hourlyWebsiteUsage = remember(uiState.hourlyUsage, selectedHour) {
        val hourData = uiState.hourlyUsage.find { it.hour == selectedHour }
        if (hourData != null && hourData.apps.isNotEmpty()) {
            hourData.apps.filter {
                WebsiteRepository.isWebsitePackageName(it.packageName)
            }
        } else emptyList()
    }

    var isWebsiteExpanded by remember(selectedHour) { mutableStateOf(false) }

    val hourlyGroupTotal = remember(hourlyAppsData, isOtherHourAppsExpanded, hourlyWebsiteUsage.size, isWebsiteExpanded) {
        val appsCount = if (hourlyAppsData != null) {
            val (_, regular, lowData) = hourlyAppsData
            val (low, totalLowTime, _) = lowData
            val appsListSize = regular.size + (if (totalLowTime > 0) (if (isOtherHourAppsExpanded) 1 + low.size else 1) else 0)
            1 + appsListSize
        } else 0
        val webSize = if (hourlyWebsiteUsage.isNotEmpty()) 1 + (if (isWebsiteExpanded) hourlyWebsiteUsage.size else 0) else 0
        2 + appsCount + webSize
    }
    
    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while(true) {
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
        featureContainerSharedKey("bedtime", sharedOrigin)
    }

    SharedScreenContainer(key = sharedKey) { isExiting ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .sharedSkipToLookaheadSize()
            .padding(horizontal = 16.dp),
        userScrollEnabled = !isExiting,
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding() + 16.dp,
            bottom = innerPadding.calculateBottomPadding() + 24.dp
        )
    ) {
        item(key = "bedtime_toggle_card") {
            AnimatedVisibility(
                visible = !preferences.bedtimeEnabled,
                enter = fadeIn(spring(stiffness = Spring.StiffnessLow)) + 
                        expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessLow)) + 
                       shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)),
                modifier = Modifier.animateItem()
            ) {
                Column(modifier = Modifier.onboardingAnchor("bedtime.hero")) {
                    BedtimeToggleCard(
                        enabled = preferences.bedtimeEnabled,
                        switchModifier = Modifier.appSharedElement(
                            key = com.etrisad.zenith.ui.components.featureSwitchSharedKey("bedtime"),
                            zIndexInOverlay = com.etrisad.zenith.ui.components.AppSharedTransition.Z_HERO_CHROME,
                            alwaysActive = true,
                            animatedVisibilityScopeOverride = this@AnimatedVisibility
                        ),
                        onToggle = { 
                            if (preferences.bedtimeEnabled) {
                                showPauseSheet = true
                            } else {
                                viewModel.setBedtimeEnabled(true)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        if (preferences.bedtimeEnabled) {
            item(key = "bedtime_status_progress") {
                Column(
                    modifier = Modifier
                        .animateItem()
                        .onboardingAnchor("bedtime.hero")
                ) {
                    BedtimeStatusProgress(
                        startTimeStr = preferences.bedtimeStartTime,
                        endTimeStr = preferences.bedtimeEndTime,
                        currentTime = currentTime
                    )
                }
            }
            
            item(key = "time_selection_row") {
                Column(modifier = Modifier.animateItem()) {
                    TimeSelectionRow(
                        startTime = preferences.bedtimeStartTime,
                        endTime = preferences.bedtimeEndTime,
                        onStartTimeClick = { showStartTimePicker = true },
                        onEndTimeClick = { showEndTimePicker = true }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            item(key = "days_selection_card") {
                Column(modifier = Modifier.animateItem()) {
                    DaysSelectionCard(
                        selectedDays = preferences.bedtimeDays,
                        onDaysChange = { viewModel.setBedtimeDays(it) },
                        containerColor = containerColor,
                        shape = RoundedCornerShape(8.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            item(key = "bedtime_streak_card") {
                Column(modifier = Modifier.animateItem()) {
                    BedtimeStreakCard(
                        currentStreak = preferences.bedtimeCurrentStreak,
                        bestStreak = preferences.bedtimeBestStreak,
                        containerColor = containerColor,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            if (preferences.bedtimeFaceDownOnly) {
                item(key = "bedtime_face_down_rest_card") {
                    val faceDownState by com.etrisad.zenith.service.FaceDownSessionCoordinator.uiState.collectAsState()
                    val formattedRest = remember(faceDownState.bedtimeRestMillis) {
                        com.etrisad.zenith.util.PomodoroCountUp.formatClock(faceDownState.bedtimeRestMillis)
                    }
                    Column(modifier = Modifier.animateItem()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = containerColor
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ZenithIcon(
                                            symbol = ZenithIcons.Smartphone,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = strings.t(StringKey.Bedtime.faceDownRest),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = when {
                                                !com.etrisad.zenith.service.SharedMonitoringState.isBedtimeActive &&
                                                    preferences.bedtimeOnlyWhenCharging &&
                                                    !com.etrisad.zenith.service.SharedMonitoringState.isDeviceCharging ->
                                                    strings.t(StringKey.Bedtime.faceDownWaitingCharger)
                                                !com.etrisad.zenith.service.SharedMonitoringState.isBedtimeActive ->
                                                    strings.t(StringKey.Bedtime.faceDownStartsAuto)
                                                faceDownState.isBedtimeRestCounting ->
                                                    strings.t(StringKey.Bedtime.faceDownCounting)
                                                else ->
                                                    strings.t(StringKey.Bedtime.faceDownPaused)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = formattedRest,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }

            item(key = "usage_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .animateItem(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.t(StringKey.Bedtime.usage),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            item(key = "bedtime_hourly_chart") {
                Column(modifier = Modifier.animateItem()) {
                    BedtimeHourlyUsageChart(
                        hourlyUsage = uiState.hourlyUsage,
                        selectedHour = selectedHour,
                        dateRange = uiState.bedtimeDateRange,
                        onHourClick = { selectedHour = if (selectedHour == it) null else it },
                        formatDuration = viewModel::formatDuration,
                        index = 0,
                        total = hourlyGroupTotal,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                    )
                }
            }

            if (hourlyAppsData != null) {
                val (_, regularHourApps, lowData) = hourlyAppsData
                val (lowUsageHourApps, totalLowUsageHourTime, currentTargetHour) = lowData

                item(key = "hourly_apps_label_$currentTargetHour") {
                    Column(modifier = Modifier.animateItem()) {
                        val locale = LocalConfiguration.current.locales[0]
                        Spacer(modifier = Modifier.height(4.dp))
                        GroupedCard(
                            index = 1,
                            total = hourlyGroupTotal,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ZenithIcon(
                                    symbol = ZenithIcons.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                                Text(
                                    text = strings.t(StringKey.Bedtime.appsUsedAt, com.etrisad.zenith.util.DateTimeUtils.formatHourLabel(currentTargetHour, is24Hour, locale)),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.weight(1f)
                                )
                                ZenithToggleButtonGroup(
                                    options = listOf(
                                        ZenithToggleOption(text = strings.t(StringKey.Bedtime.usage), icon = ZenithIcons.Sort),
                                        ZenithToggleOption(text = strings.t(StringKey.Bedtime.recent), icon = ZenithIcons.Schedule)
                                    ),
                                    selectedIndices = setOf(if (hourlySortType == HourlySortType.USAGE_TIME) 0 else 1),
                                    onToggle = { index ->
                                        hourlySortType = if (index == 0) HourlySortType.USAGE_TIME else HourlySortType.RECENTLY_USED
                                    },
                                    modifier = Modifier.widthIn(min = 160.dp, max = 220.dp),
                                    size = ZenithButtonSize.Small,
                                    isScalingEnabled = false,
                                    isShowingCheck = false,
                                    showTextSelected = true,
                                    isFillMaxWidth = false
                                )
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = regularHourApps,
                    key = { _, app -> "hourly-$currentTargetHour-${app.packageName}" }
                ) { index, app ->
                    val groupIndex = 2 + index
                    Column(modifier = Modifier.animateItem()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        UsageItem(
                            app = app,
                            type = if (app.packageName in preferences.bedtimeWhitelistedPackages) "ALLOWED" else "OTHER",
                            formatDuration = viewModel::formatDuration,
                            index = groupIndex,
                            total = hourlyGroupTotal,
                            onClick = { },
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                            accentColor = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                if (hourlyWebsiteUsage.isNotEmpty()) {
                    val otherWebIndex = 2 + regularHourApps.size
                    item(key = "hourly_other_web_header_$currentTargetHour") {
                        Column(modifier = Modifier.animateItem()) {
                            GroupedCard(
                                index = otherWebIndex,
                                total = hourlyGroupTotal,
                                onClick = { isWebsiteExpanded = !isWebsiteExpanded },
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                            ) {
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            text = strings.t(StringKey.Bedtime.otherWebsites),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    supportingContent = {
                                        Text(
                                            text = strings.t(StringKey.Bedtime.domainsVisited, hourlyWebsiteUsage.size),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    },
                                    trailingContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = viewModel.formatDuration(hourlyWebsiteUsage.sumOf { it.totalTimeVisible }),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                            ZenithIcon(
                                                symbol = if (isWebsiteExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp).padding(start = 4.dp),
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                    },
                                    leadingContent = {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.1f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ZenithIcon(
                                                symbol = ZenithIcons.Language,
                                                contentDescription = null,
                                                modifier = Modifier.size(24.dp),
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                )
                            }
                            if (isWebsiteExpanded) {
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }

                    if (isWebsiteExpanded) {
                        itemsIndexed(
                            items = hourlyWebsiteUsage,
                            key = { _, site -> "hourly-web-$currentTargetHour-${site.packageName}" }
                        ) { index, site ->
                            Column(modifier = Modifier.animateItem()) {
                                UsageItem(
                                    app = site,
                                    type = "WEBSITE",
                                    formatDuration = viewModel::formatDuration,
                                    index = otherWebIndex + 1 + index,
                                    total = hourlyGroupTotal,
                                    onClick = { },
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                    accentColor = MaterialTheme.colorScheme.tertiary
                                )
                                if (index < hourlyWebsiteUsage.size - 1) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            }
                        }
                    }
                }

                if (totalLowUsageHourTime > 0) {
                    val otherWebSectionSize = if (hourlyWebsiteUsage.isNotEmpty()) 1 + (if (isWebsiteExpanded) hourlyWebsiteUsage.size else 0) else 0
                    val otherIndexInGroup = 2 + regularHourApps.size + otherWebSectionSize
                    item(key = "hourly_other_header_$currentTargetHour") {
                        Column(modifier = Modifier.animateItem()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            GroupedCard(
                                index = otherIndexInGroup,
                                total = hourlyGroupTotal,
                                onClick = { isOtherHourAppsExpanded = !isOtherHourAppsExpanded },
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                            ) {
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            text = strings.t(StringKey.Bedtime.otherApps),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    supportingContent = {
                                        Text(
                                            text = strings.t(StringKey.Bedtime.minimalUsageApps, lowUsageHourApps.size),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    },
                                    trailingContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = viewModel.formatDuration(totalLowUsageHourTime),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                            ZenithIcon(
                                                symbol = if (isOtherHourAppsExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp).padding(start = 4.dp),
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                    },
                                    leadingContent = {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.1f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ZenithIcon(
                                                symbol = ZenithIcons.Android,
                                                contentDescription = null,
                                                modifier = Modifier.size(24.dp),
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                )
                            }
                        }
                    }

                    if (isOtherHourAppsExpanded) {
                        itemsIndexed(
                            items = lowUsageHourApps,
                            key = { _, app -> "hourly-low-$currentTargetHour-${app.packageName}" }
                        ) { index, app ->
                            val otherWebSectionSize = if (hourlyWebsiteUsage.isNotEmpty()) 1 + (if (isWebsiteExpanded) hourlyWebsiteUsage.size else 0) else 0
                            val groupIndex = 2 + regularHourApps.size + otherWebSectionSize + 1 + index
                            Column(modifier = Modifier.animateItem()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                UsageItem(
                                    app = app,
                                    type = if (app.packageName in preferences.bedtimeWhitelistedPackages) "ALLOWED" else "OTHER",
                                    formatDuration = viewModel::formatDuration,
                                    index = groupIndex,
                                    total = hourlyGroupTotal,
                                    onClick = { },
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                    accentColor = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }
            }

            item(key = "bedtime_history_card") {
                Column(modifier = Modifier.animateItem()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    UsageHistoryCard(
                        history = uiState.bedtimeHistory,
                        targetMillis = bedtimeTargetMillis,
                        focusType = FocusType.SHIELD,
                        formatDuration = { viewModel.formatDuration(it) },
                        title = strings.t(StringKey.Bedtime.history),
                        containerColor = containerColor,
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            item(key = "bedtime_efficiency_card") {
                Column(modifier = Modifier.animateItem()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    val limitMillis = (uiState.bedtimeDurationTotalMillis * 0.1f).toLong()
                    val remainingMillis = limitMillis - uiState.bedtimeUsageTotalMillis
                    val isExceeded = remainingMillis < 0
                    
                    BedtimeEfficiencyCard(
                        percentage = uiState.bedtimeUsagePercentage,
                        totalUsage = viewModel.formatDuration(uiState.bedtimeUsageTotalMillis),
                        totalDuration = viewModel.formatDuration(uiState.bedtimeDurationTotalMillis),
                        usageLeft = viewModel.formatDuration(kotlin.math.abs(remainingMillis)),
                        isExceeded = isExceeded,
                        index = hourlyGroupTotal - 1,
                        total = hourlyGroupTotal,
                        containerColor = containerColor
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            item(key = "settings_activation_section") {
                val topShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                Column(modifier = Modifier.fillMaxWidth().animateItem()) {
                    PreferenceCategory(title = strings.t(StringKey.Bedtime.sectionActivation))
                    CardGroup(shape = topShape, containerColor = containerColor) {
                        SettingsToggle(
                            title = strings.t(StringKey.Bedtime.onlyWhenCharging),
                            description = strings.t(StringKey.Bedtime.onlyWhenChargingDesc),
                            checked = preferences.bedtimeOnlyWhenCharging,
                            onCheckedChange = { viewModel.setBedtimeOnlyWhenCharging(it) },
                            icon = ZenithIcons.BatteryChargingFull,
                            shape = topShape
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    CardGroup(shape = bottomShape, containerColor = containerColor) {
                        SettingsToggle(
                            title = strings.t(StringKey.Bedtime.faceDownRestTimer),
                            description = strings.t(StringKey.Bedtime.faceDownRestTimerDesc),
                            checked = preferences.bedtimeFaceDownOnly,
                            onCheckedChange = { viewModel.setBedtimeFaceDownOnly(it) },
                            icon = ZenithIcons.Smartphone,
                            shape = bottomShape
                        )
                    }
                }
            }

            item(key = "settings_lock_apps_section") {
                val topShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                Column(modifier = Modifier.fillMaxWidth().animateItem()) {
                    PreferenceCategory(title = strings.t(StringKey.Bedtime.sectionLockApps))
                    AllowedAppsCard(
                        allowedCount = preferences.bedtimeWhitelistedPackages.size,
                        onClick = { showAppPicker = true },
                        containerColor = containerColor,
                        shape = topShape
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    CardGroup(shape = bottomShape, containerColor = containerColor) {
                        SettingsToggle(
                            title = strings.t(StringKey.Bedtime.strictLockMode),
                            description = strings.t(StringKey.Bedtime.strictLockModeDesc),
                            checked = preferences.bedtimeStrictLockMode,
                            onCheckedChange = { viewModel.setBedtimeStrictLockMode(it) },
                            icon = ZenithIcons.Lock,
                            shape = bottomShape
                        )
                    }
                }
            }

            item(key = "settings_wind_down_section") {
                val topShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                val middleShape = RoundedCornerShape(8.dp)
                val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                Column(modifier = Modifier.fillMaxWidth().animateItem()) {
                    PreferenceCategory(title = strings.t(StringKey.Bedtime.sectionWindDown))
                    CardGroup(shape = topShape, containerColor = containerColor) {
                        SettingsToggle(
                            title = strings.t(StringKey.Bedtime.dnd),
                            description = strings.t(StringKey.Bedtime.dndDesc),
                            checked = preferences.bedtimeDndEnabled,
                            onCheckedChange = {
                                if (it && !hasNotificationPolicyAccess(bedtimeContext)) {
                                    Toast.makeText(bedtimeContext, strings.t(StringKey.Bedtime.dndPermissionToast), Toast.LENGTH_LONG).show()
                                    bedtimeContext.startActivity(
                                        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } else {
                                    viewModel.setBedtimeDndEnabled(it)
                                }
                            },
                            icon = ZenithIcons.DoNotDisturbOn,
                            shape = topShape
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    CardGroup(shape = middleShape, containerColor = containerColor) {
                        SettingsToggle(
                            title = strings.t(StringKey.Bedtime.windDownNotification),
                            description = strings.t(StringKey.Bedtime.windDownNotificationDesc),
                            checked = preferences.bedtimeNotificationEnabled,
                            onCheckedChange = { viewModel.setBedtimeNotificationEnabled(it) },
                            icon = ZenithIcons.NotificationsActive,
                            shape = middleShape
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    CardGroup(shape = bottomShape, containerColor = containerColor) {
                        SettingsToggle(
                            title = strings.t(StringKey.Bedtime.windDownRestrictions),
                            description = strings.t(StringKey.Bedtime.windDownRestrictionsDesc),
                            checked = preferences.bedtimeWindDownEnabled,
                            onCheckedChange = { viewModel.setBedtimeWindDownEnabled(it) },
                            icon = ZenithIcons.Block,
                            shape = bottomShape
                        )
                    }
                }
            }
        }
    }
    }

    if (showAppPicker) {
        AllowedBedAppsBottomSheet(
            initialWhitelisted = preferences.bedtimeWhitelistedPackages,
            generalWhitelisted = if (preferences.blockingMode == BlockingMode.BLACKLIST) emptySet()
                                 else preferences.whitelistedPackages,
            onDismiss = { showAppPicker = false },
            onSave = {
                viewModel.setBedtimeWhitelistedPackages(it)
                showAppPicker = false
            }
        )
    }

    if (showPauseSheet) {
        ConfirmBottomSheet(
            onDismiss = { showPauseSheet = false },
            onConfirm = { _ ->
                viewModel.setBedtimeEnabled(false)
                showPauseSheet = false
            },
            leverCount = 10,
            puzzleTimeoutSeconds = 10,
            showTimeSelection = false
        )
    }

    if (showStartTimePicker) {
        TimePickerDialog(
            initialTime = preferences.bedtimeStartTime,
            onDismiss = { showStartTimePicker = false },
            onTimeSelected = {
                viewModel.setBedtimeStartTime(it)
                showStartTimePicker = false
            }
        )
    }

    if (showEndTimePicker) {
        TimePickerDialog(
            initialTime = preferences.bedtimeEndTime,
            onDismiss = { showEndTimePicker = false },
            onTimeSelected = {
                viewModel.setBedtimeEndTime(it)
                showEndTimePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BedtimeStatusProgress(
    startTimeStr: String,
    endTimeStr: String,
    currentTime: LocalTime
) {
    val startTime = try { LocalTime.parse(startTimeStr) } catch(_: Exception) { LocalTime.MIDNIGHT }
    val endTime = try { LocalTime.parse(endTimeStr) } catch(_: Exception) { LocalTime.MIDNIGHT }
    
    val isBedtime = if (endTime.isAfter(startTime)) {
        currentTime.isAfter(startTime) && currentTime.isBefore(endTime)
    } else {
        currentTime.isAfter(startTime) || currentTime.isBefore(endTime)
    }

    val locale = LocalConfiguration.current.locales[0]
    val strings = LocalAppStrings.current
    val (label, remainingText, progressValue) = remember(currentTime, startTime, endTime, isBedtime, locale, strings) {
        if (isBedtime) {
            val totalDuration = if (endTime.isAfter(startTime)) {
                Duration.between(startTime, endTime)
            } else {
                Duration.ofHours(24).minus(Duration.between(endTime, startTime))
            }
            
            val elapsed = if (currentTime.isAfter(startTime)) {
                Duration.between(startTime, currentTime)
            } else {
                Duration.between(startTime, LocalTime.MAX).plus(Duration.between(LocalTime.MIDNIGHT, currentTime))
            }
            
            val remaining = totalDuration.minus(elapsed)
            val hours = remaining.toHours()
            val minutes = remaining.toMinutes() % 60
            
            Triple(
                strings.t(StringKey.Bedtime.endsIn),
                if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m",
                (elapsed.toMinutes().toFloat() / totalDuration.toMinutes().toFloat()).coerceIn(0f, 1f)
            )
        } else {
            val timeToStart = if (currentTime.isBefore(startTime)) {
                Duration.between(currentTime, startTime)
            } else {
                Duration.between(currentTime, LocalTime.MAX).plus(Duration.between(LocalTime.MIDNIGHT, startTime))
            }
            
            val hours = timeToStart.toHours()
            val minutes = timeToStart.toMinutes() % 60
            
            Triple(
                strings.t(StringKey.Bedtime.startsIn),
                if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m",
                1f - (timeToStart.toMinutes().toFloat() / (24 * 60).toFloat()).coerceIn(0f, 1f)
            )
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progressValue,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "BedtimeStatusProgress"
    )

    val density = LocalDensity.current
    val strokeWidth = remember(density) { with(density) { 4.dp.toPx() } }

    val infiniteTransition = rememberInfiniteTransition(label = "wavy")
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

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(240.dp)
            .padding(16.dp)
    ) {
        CircularWavyProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.fillMaxSize(),
            color = if (isBedtime) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            stroke = Stroke(width = strokeWidth),
            trackStroke = Stroke(width = strokeWidth),
            amplitude = { waveAmplitude },
            wavelength = 48.dp
        )
        
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ZenithIcon(
                symbol = if (isBedtime) ZenithIcons.Bedtime else ZenithIcons.WbSunny,
                contentDescription = null,
                tint = if (isBedtime) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BedtimeHourlyUsageChart(
    hourlyUsage: List<HourlyUsageInfo>,
    selectedHour: Int?,
    dateRange: String,
    onHourClick: (Int) -> Unit,
    formatDuration: (Long) -> String,
    index: Int,
    total: Int,
    containerColor: Color
) {
    val maxUsage = remember(hourlyUsage) { hourlyUsage.maxOfOrNull { it.usageTimeMillis }?.coerceAtLeast(1L) ?: 1L }
    val accentColor = MaterialTheme.colorScheme.tertiary
    val locale = LocalConfiguration.current.locales[0]
    val strings = LocalAppStrings.current

    GroupedCard(index = index, total = total, containerColor = containerColor) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZenithIcon(
                        symbol = ZenithIcons.Schedule,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.t(StringKey.Bedtime.activity),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                AnimatedContent(
                    targetState = selectedHour,
                    transitionSpec = {
                        (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                         slideInVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) { it / 2 })
                            .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                                         slideOutVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) { -it / 2 })
                    },
                    label = "SelectedHourText"
                ) { hour ->
                    if (hour != null) {
                        val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                        val usage = hourlyUsage.find { it.hour == hour }?.usageTimeMillis ?: 0L
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = com.etrisad.zenith.util.DateTimeUtils.formatHourRange(hour, (hour + 1) % 24, is24Hour, locale),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = formatDuration(usage),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor
                            )
                        }
                    } else {
                        Text(
                            text = dateRange,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                hourlyUsage.forEach { hourInfo ->
                    val isSelected = selectedHour == hourInfo.hour
                    val isCurrentHour = hourInfo.isLive
                    
                    val barHeight = (hourInfo.usageTimeMillis.toFloat() / maxUsage).coerceIn(0.05f, 1f)
                    val animatedHeight by animateFloatAsState(
                        targetValue = barHeight,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "BedtimeHourlyBarHeight_${hourInfo.hour}"
                    )
                    
                    val barColor = when {
                        isSelected -> accentColor
                        isCurrentHour -> accentColor.copy(alpha = 0.7f)
                        else -> accentColor.copy(alpha = 0.2f)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(animatedHeight)
                            .clip(CircleShape)
                            .background(barColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onHourClick(hourInfo.hour) }
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (hourlyUsage.isNotEmpty()) {
                    val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
                    Text(com.etrisad.zenith.util.DateTimeUtils.formatHourLabel(hourlyUsage.first().hour, is24Hour, locale), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(strings.t(StringKey.Bedtime.timeDistribution), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                    Text(com.etrisad.zenith.util.DateTimeUtils.formatHourLabel((hourlyUsage.last().hour + 1) % 24, is24Hour, locale), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BedtimeEfficiencyCard(
    percentage: Float,
    totalUsage: String,
    totalDuration: String,
    usageLeft: String,
    isExceeded: Boolean,
    index: Int,
    total: Int,
    containerColor: Color
) {
    val animatedProgress by animateFloatAsState(
        targetValue = percentage,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "BedtimeEfficiencyProgress"
    )

    val isGoalMet = !isExceeded
    val statusColor = if (isGoalMet) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    val strings = LocalAppStrings.current

    GroupedCard(index = index, total = total, containerColor = containerColor) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = if (isGoalMet) ZenithIcons.CheckCircle else ZenithIcons.Warning,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.t(StringKey.Bedtime.usageEfficiency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isGoalMet) strings.t(StringKey.Bedtime.efficiencyGood) else strings.t(StringKey.Bedtime.efficiencyHigh),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${(percentage * 100).toInt()}%",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = statusColor
                )
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                LinearWavyProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = statusColor,
                    trackColor = statusColor.copy(alpha = 0.1f),
                    stroke = Stroke(width = with(LocalDensity.current) { 4.dp.toPx() }, cap = StrokeCap.Round)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(MaterialTheme.colorScheme.tertiary, CircleShape)
                            .background(MaterialTheme.colorScheme.surface, CircleShape)
                            .padding(2.dp)
                            .background(MaterialTheme.colorScheme.tertiary, CircleShape)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = strings.t(StringKey.Bedtime.usage),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = totalUsage,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = strings.t(StringKey.Bedtime.totalPeriod),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = totalDuration,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isExceeded) strings.t(StringKey.Bedtime.exceeded) else strings.t(StringKey.Bedtime.left),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = usageLeft,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }
        }
    }
}

@Composable
fun BedtimeToggleCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    switchModifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val containerColor by animateColorAsState(
        targetValue = if (enabled) MaterialTheme.colorScheme.primaryContainer 
                      else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "toggleCardColor"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        )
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
                    symbol = ZenithIcons.Bedtime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                    filled = enabled
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.t(StringKey.Bedtime.bedtimeMode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (enabled) strings.t(StringKey.Bedtime.activeSchedule) else strings.t(StringKey.Bedtime.currentlyDisabled),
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
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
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

@Composable
fun TimeSelectionRow(
    startTime: String,
    endTime: String,
    onStartTimeClick: () -> Unit,
    onEndTimeClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val is24Hour = com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat()
    val displayStart = com.etrisad.zenith.util.DateTimeUtils.formatClockTimeString(startTime, is24Hour)
    val displayEnd = com.etrisad.zenith.util.DateTimeUtils.formatClockTimeString(endTime, is24Hour)
    val timeTextStyle = if (is24Hour) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Card(
            onClick = onStartTimeClick,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            ZenithIcons.Schedule, 
                            null, 
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.t(StringKey.Bedtime.start), 
                        style = MaterialTheme.typography.labelLarge, 
                        color = MaterialTheme.colorScheme.primary, 
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = displayStart,
                    style = timeTextStyle,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Card(
            onClick = onEndTimeClick,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            ZenithIcons.Alarm, 
                            null, 
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.t(StringKey.Bedtime.end), 
                        style = MaterialTheme.typography.labelLarge, 
                        color = MaterialTheme.colorScheme.primary, 
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = displayEnd,
                    style = timeTextStyle,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun DaysSelectionCard(
    selectedDays: Set<Int>,
    onDaysChange: (Set<Int>) -> Unit,
    containerColor: Color,
    shape: androidx.compose.ui.graphics.Shape
) {
    val strings = LocalAppStrings.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        ZenithIcons.CalendarToday, 
                        null, 
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = strings.t(StringKey.Bedtime.repeatDays),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            DaysSelector(selectedDays = selectedDays, onDaysChange = onDaysChange)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BedtimeStreakCard(
    currentStreak: Int,
    bestStreak: Int,
    containerColor: Color,
    shape: androidx.compose.ui.graphics.Shape
) {
    val strings = LocalAppStrings.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = strings.t(StringKey.Bedtime.streakTitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$bestStreak",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = strings.t(StringKey.Bedtime.bestStreak),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiary,
                    shape = MaterialShapes.Sunny.toShape(),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "$currentStreak",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onTertiary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.t(StringKey.Bedtime.nightStreak),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun DaysSelector(selectedDays: Set<Int>, onDaysChange: (Set<Int>) -> Unit) {
    val days = listOf("S", "M", "T", "W", "T", "F", "S")
    ZenithToggleButtonGroup(
        options = days.map { ZenithToggleOption(text = it) },
        selectedIndices = selectedDays.map { it - 1 }.toSet(),
        onToggle = { index ->
            val dayNum = index + 1
            val newDays = if (dayNum in selectedDays) selectedDays - dayNum else selectedDays + dayNum
            onDaysChange(newDays)
        },
        isMultiSelect = true,
        size = ZenithButtonSize.Medium,
        isInsideContainer = true,
        isShowingCheck = false
    )
}

@Composable
fun GroupedCard(
    index: Int,
    total: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable () -> Unit
) {
    val shape = when {
        total == 1 -> RoundedCornerShape(24.dp)
        index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        index == total - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        else -> RoundedCornerShape(8.dp)
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        content = { content() }
    )
}

@Composable
fun UsageItem(
    app: AppUsageInfo,
    type: String?,
    formatDuration: (Long) -> String,
    index: Int,
    total: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    accentColor: Color = MaterialTheme.colorScheme.secondary
) {
    val strings = LocalAppStrings.current
    GroupedCard(index = index, total = total, onClick = onClick, modifier = modifier, containerColor = containerColor) {
        ListItem(
            headlineContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val badgeColor = when (type) {
                        "GOAL" -> MaterialTheme.colorScheme.tertiary
                        "SHIELD" -> MaterialTheme.colorScheme.primary
                        "ALLOWED" -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.secondary
                    }
                    val badgeText = when (type) {
                        "GOAL" -> strings.t(StringKey.Bedtime.typeGoal)
                        "SHIELD" -> strings.t(StringKey.Bedtime.typeShield)
                        "ALLOWED" -> strings.t(StringKey.Bedtime.typeAllowed)
                        else -> strings.t(StringKey.Bedtime.typeOther)
                    }
                    Surface(
                        color = badgeColor.copy(alpha = 0.1f),
                        contentColor = badgeColor,
                        shape = CircleShape,
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            },
            trailingContent = {
                Text(
                    text = formatDuration(app.totalTimeVisible),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            },
            leadingContent = {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data("app-icon://${app.packageName}")
                        .crossfade(500)
                        .build(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                    error = {
                        val isWebsite = app.packageName.startsWith("zenith-web:")
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = if (isWebsite) ZenithIcons.Language else ZenithIcons.Android,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                )
            },
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent
            )
        )
    }
}

@Composable
fun AllowedAppsCard(
    allowedCount: Int,
    onClick: () -> Unit,
    containerColor: Color,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp)
) {
    val strings = LocalAppStrings.current
    CardGroup(
        shape = shape,
        containerColor = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Apps,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.t(StringKey.Bedtime.allowedApps),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = strings.t(StringKey.Bedtime.allowedAppsSummary, allowedCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ZenithIcon(
                symbol = ZenithIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
fun FeatureCard(
    icon: MaterialSymbol,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    containerColor: Color,
    shape: androidx.compose.ui.graphics.Shape
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier.padding(20.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp), filled = enabled)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                thumbContent = {
                    val thumbSize by animateDpAsState(
                        targetValue = if (enabled) 28.dp else 24.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    initialTime: String,
    onDismiss: () -> Unit,
    onTimeSelected: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val parts = initialTime.split(":")
    val initialHour = (parts.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, 23)
    val initialMinute = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)

    com.etrisad.zenith.ui.components.focus.ZenithVibrantTimePickerDialog(
        initialHour = initialHour,
        initialMinute = initialMinute,
        confirmText = strings.t(StringKey.Bedtime.ok),
        dismissText = strings.t(StringKey.Bedtime.cancel),
        onDismiss = onDismiss,
        onConfirm = { hour, minute ->
            onTimeSelected(String.format(java.util.Locale.US, "%02d:%02d", hour, minute))
        }
    )
}
