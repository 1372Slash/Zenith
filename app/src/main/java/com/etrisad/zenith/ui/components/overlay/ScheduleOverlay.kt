package com.etrisad.zenith.ui.components.overlay

import android.content.res.Configuration
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.util.DateTimeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScheduleOverlay(
    packageName: String,
    appName: String,
    schedule: ScheduleEntity,
    totalGlobalUsageToday: Long,
    onAllowUse: (Int, Boolean) -> Unit,
    onCloseApp: () -> Unit
) {
    var showContent by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val app = context.applicationContext as com.etrisad.zenith.ZenithApplication
    val shieldRepository = app.shieldRepository

    val userPrefsRepo = remember { UserPreferencesRepository(context) }
    val userPrefs by produceState(initialValue = UserPreferences()) {
        value = userPrefsRepo.userPreferencesFlow.first()
    }

    val backgroundAlphaState = animateFloatAsState(
        targetValue = if (showContent) 0.6f else 0f,
        animationSpec = tween(durationMillis = 250, delayMillis = 120),
        label = "backgroundAlpha"
    )

    LaunchedEffect(Unit) {
        showContent = true
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val currentOnAllowUse by rememberUpdatedState(onAllowUse)
    val currentOnCloseApp by rememberUpdatedState(onCloseApp)

    InterceptBottomSheet(
        visible = showContent,
        backgroundAlpha = backgroundAlphaState.value,
        isLandscape = isLandscape,
        showBedtimePill = true,
        userPreferences = userPrefs,
        dragHandleEmergencyCount = schedule.emergencyUseCount,
        onCloseApp = {
            scope.launch {
                showContent = false
                delay(300)
                currentOnCloseApp()
            }
        }
    ) { _ ->
        ScheduleOverlaySheetContent(
            packageName = packageName,
            appName = appName,
            schedule = schedule,
            totalGlobalUsageToday = totalGlobalUsageToday,
            userPrefs = userPrefs,
            isLandscape = isLandscape,
            onAllowUse = { minutes, emergency ->
                scope.launch {
                    showContent = false
                    delay(300)
                    currentOnAllowUse(minutes, emergency)
                }
            },
            onCloseApp = {
                scope.launch {
                    showContent = false
                    delay(300)
                    currentOnCloseApp()
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScheduleOverlaySheetContent(
    packageName: String,
    appName: String,
    schedule: ScheduleEntity,
    totalGlobalUsageToday: Long,
    userPrefs: UserPreferences,
    isLandscape: Boolean,
    onAllowUse: (Int, Boolean) -> Unit,
    onCloseApp: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as com.etrisad.zenith.ZenithApplication
    val shieldRepository = app.shieldRepository

    var isEmergencyUnlocked by remember { mutableStateOf(false) }
    val autoKickProgress = remember(packageName) { Animatable(0f) }
    var isEmergencyHolding by remember { mutableStateOf(false) }

    val currentSchedule by produceState(initialValue = schedule) {
        value = shieldRepository.allSchedules.first().find { it.id == schedule.id } ?: schedule
    }

    val linkedGoal by produceState(initialValue = null as com.etrisad.zenith.data.local.entity.ShieldEntity?) {
        val goalPkg = currentSchedule.linkedGoalPackageName ?: return@produceState
        val shields = shieldRepository.allShields.first()
        value = shields.find { it.packageName == goalPkg && it.type == com.etrisad.zenith.data.local.entity.FocusType.GOAL }
    }

    val goalProgress by produceState(initialValue = 1f, currentSchedule.linkedGoalPackageName) {
        val goalPkg = currentSchedule.linkedGoalPackageName ?: run { value = 1f; return@produceState }
        shieldRepository.getSingleGoalProgress(goalPkg).collect { value = it }
    }

    val isGoalLocked = currentSchedule.linkedGoalPackageName != null && goalProgress < 1f

    val isPastScheduleEndNow by produceState(
        initialValue = false,
        currentSchedule.startTime,
        currentSchedule.endTime
    ) {
        fun toMinutes(timeStr: String): Int = try {
            val parts = timeStr.split(":")
            parts[0].toInt() * 60 + parts[1].toInt()
        } catch (_: Exception) { 0 }
        while (true) {
            val calendar = java.util.Calendar.getInstance()
            val nowMinutes = calendar.get(java.util.Calendar.HOUR_OF_DAY) * 60 + calendar.get(java.util.Calendar.MINUTE)
            value = DateTimeUtils.isPastScheduleEnd(
                toMinutes(currentSchedule.startTime),
                toMinutes(currentSchedule.endTime),
                nowMinutes
            )
            delay(30_000)
        }
    }
    val isGoalLockExtended = isGoalLocked && isPastScheduleEndNow

    val currentTotalGlobalUsageTodayState = produceState(
        initialValue = totalGlobalUsageToday,
        totalGlobalUsageToday
    ) {
        val usm = context.getSystemService(android.content.Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
        val dayStartHour = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartHour
        val dayStartMinute = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartMinute
        var lastOfDay = 0L
        var cachedOfDay = 0L
        val pollStart = System.currentTimeMillis()
        while (true) {
            if (System.currentTimeMillis() - pollStart > 10 * 60 * 1000L) break
            val now = System.currentTimeMillis()
            if (now - lastOfDay > 60000) {
                cachedOfDay = DateTimeUtils.getDayStartTime(now, dayStartHour, dayStartMinute)
                lastOfDay = now
            }
            val timeSinceMidnight = (now - cachedOfDay).coerceAtLeast(0L)

            val totalToday = withContext(kotlinx.coroutines.Dispatchers.IO) {
                val detailedUsage = com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(
                    usm,
                    dayStartHour = dayStartHour,
                    dayStartMinute = dayStartMinute
                )
                val snapshot = com.etrisad.zenith.util.UsagePackageFilter.getSnapshot(context)
                val excluded = com.etrisad.zenith.util.UsagePackageFilter.buildExcludedPackages(
                    context = context,
                    snapshot = snapshot
                )
                var sum = 0L
                detailedUsage.appUsageMap.forEach { (pkg, dur) ->
                    if (dur > 0L && com.etrisad.zenith.util.UsagePackageFilter.isTrackableUserApp(context, pkg, excluded, snapshot)) {
                        sum += dur
                    }
                }
                sum
            }

            value = totalToday.coerceAtMost(timeSinceMidnight)
            delay(30000)
        }
    }
    val currentTotalGlobalUsageToday = currentTotalGlobalUsageTodayState.value

    val isWebsite = WebsiteRepository.isWebsitePackageName(packageName)
    val appIcon = remember(packageName) {
        if (isWebsite) null
        else try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawable.toBitmap(width = 120, height = 120).asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    val currentOnCloseApp by rememberUpdatedState(onCloseApp)
    val currentOnAllowUse by rememberUpdatedState(onAllowUse)

    LaunchedEffect(packageName, isEmergencyUnlocked, isEmergencyHolding) {
        if (!isEmergencyUnlocked) {
            if (!isEmergencyHolding) {
                delay(2000)
                if (isEmergencyUnlocked || isEmergencyHolding) return@LaunchedEffect

                autoKickProgress.snapTo(0f)
                val startTime = System.currentTimeMillis()
                while (true) {
                    val elapsed = System.currentTimeMillis() - startTime
                    val p = (elapsed.toFloat() / 4000f).coerceIn(0f, 1f)
                    autoKickProgress.snapTo(p)
                    if (p >= 1f) break
                    delay(16)
                }
                currentOnCloseApp()
            } else {
                autoKickProgress.stop()
            }
        } else {
            autoKickProgress.snapTo(0f)
        }
    }

    val progress = remember(schedule) {
        val calendar = java.util.Calendar.getInstance()
        calendar.timeInMillis = System.currentTimeMillis()
        val nowH = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val nowM = calendar.get(java.util.Calendar.MINUTE)
        val nowTotalMin = nowH * 60 + nowM

        fun toMinutes(timeStr: String): Int {
            return try {
                val parts = timeStr.split(":")
                parts[0].toInt() * 60 + parts[1].toInt()
            } catch (_: Exception) { 0 }
        }

        val startMin = toMinutes(schedule.startTime)
        var endMin = toMinutes(schedule.endTime)
        var currentMin = nowTotalMin

        if (endMin <= startMin) {
            endMin += 24 * 60
            if (currentMin < startMin) currentMin += 24 * 60
        }

        val total = (endMin - startMin).coerceAtLeast(1)
        val elapsed = (currentMin - startMin).coerceIn(0, total)

        elapsed.toFloat() / total.toFloat()
    }

    if (isLandscape) {
        LandscapeScheduleLayout(
            modifier = Modifier.displayCutoutPadding(),
            appName = appName,
            appIcon = appIcon,
            schedule = currentSchedule,
            progress = progress,
            totalGlobalUsageToday = currentTotalGlobalUsageToday,
            userPrefs = userPrefs,
            isEmergencyUnlocked = isEmergencyUnlocked,
            autoKickProgress = { autoKickProgress.value },
            onEmergencyHoldingChange = { isEmergencyHolding = it },
            onEmergencyClick = { isEmergencyUnlocked = true },
            onAllowUse = { minutes ->
                currentOnAllowUse(minutes, isEmergencyUnlocked)
            },
            onCloseApp = currentOnCloseApp,
            isWebsite = isWebsite,
            packageName = packageName,
            isGoalLocked = isGoalLocked,
            isGoalLockExtended = isGoalLockExtended,
            goalProgress = goalProgress,
            linkedGoal = linkedGoal
        )
    } else {
        PortraitScheduleLayout(
            appName = appName,
            appIcon = appIcon,
            schedule = currentSchedule,
            progress = progress,
            totalGlobalUsageToday = currentTotalGlobalUsageToday,
            userPrefs = userPrefs,
            isEmergencyUnlocked = isEmergencyUnlocked,
            autoKickProgress = { autoKickProgress.value },
            onEmergencyHoldingChange = { isEmergencyHolding = it },
            onEmergencyClick = { isEmergencyUnlocked = true },
            onAllowUse = { minutes ->
                currentOnAllowUse(minutes, isEmergencyUnlocked)
            },
            onCloseApp = currentOnCloseApp,
            isWebsite = isWebsite,
            packageName = packageName,
            isGoalLocked = isGoalLocked,
            isGoalLockExtended = isGoalLockExtended,
            goalProgress = goalProgress,
            linkedGoal = linkedGoal
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PortraitScheduleLayout(
    appName: String,
    appIcon: androidx.compose.ui.graphics.ImageBitmap?,
    schedule: ScheduleEntity,
    progress: Float,
    totalGlobalUsageToday: Long,
    userPrefs: UserPreferences,
    isEmergencyUnlocked: Boolean,
    autoKickProgress: () -> Float = { 0f },
    onEmergencyHoldingChange: (Boolean) -> Unit = {},
    onEmergencyClick: () -> Unit,
    onAllowUse: (Int) -> Unit,
    onCloseApp: () -> Unit,
    isWebsite: Boolean = false,
    packageName: String = "",
    isGoalLocked: Boolean = false,
    isGoalLockExtended: Boolean = false,
    goalProgress: Float = 1f,
    linkedGoal: com.etrisad.zenith.data.local.entity.ShieldEntity? = null
) {
    Column(
        modifier = Modifier
            .padding(bottom = 24.dp, start = 24.dp, end = 24.dp)
            .then(
                if (userPrefs.overlayFullScreen) Modifier.fillMaxSize()
                else Modifier.fillMaxWidth().wrapContentHeight()
            )
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        Column(
            modifier = if (userPrefs.overlayFullScreen) Modifier.weight(1f) else Modifier.wrapContentHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (isWebsite) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data("app-icon://$packageName")
                            .crossfade(500)
                            .build(),
                        contentDescription = null,
                        modifier = Modifier.size(60.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        error = {
                            ZenithIcon(ZenithIcons.Language, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    )
                } else if (appIcon != null) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = null,
                        modifier = Modifier.size(60.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    ZenithIcon(ZenithIcons.Schedule, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isGoalLockExtended) "Goal Lock Active: ${schedule.name}" else "Schedule Active: ${schedule.name}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = appName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                if (isGoalLocked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        ZenithIcon(
                            ZenithIcons.Flag,
                            null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Goal-Locked by: ${linkedGoal?.appName ?: "Unknown Goal"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val animatedGoalProgress by animateFloatAsState(
                        targetValue = goalProgress.coerceIn(0f, 1f),
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
                        label = "goalProgress"
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Goal Progress: ${(goalProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearWavyProgressIndicator(
                            progress = { animatedGoalProgress },
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(8.dp),
                            color = MaterialTheme.colorScheme.tertiary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Complete the linked goal to unlock this app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    val modeText = if (schedule.mode == ScheduleMode.BLOCK)
                        "This app is blocked by your schedule."
                    else "Only selected apps are allowed during this schedule."

                    Text(
                        text = modeText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZenithIcon(ZenithIcons.Timer, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${com.etrisad.zenith.util.DateTimeUtils.formatClockTimeString(schedule.startTime, com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat())} - ${com.etrisad.zenith.util.DateTimeUtils.formatClockTimeString(schedule.endTime, com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat())}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (schedule.mode == ScheduleMode.ALLOW) {
                if (userPrefs.overlayFullScreen) {
                    ScheduleFullScreenProgress(
                        progress = progress,
                        totalGlobalUsageToday = totalGlobalUsageToday,
                        schedule = schedule,
                        userPrefs = userPrefs
                    )
                } else {
                    TotalUsagePill(totalGlobalUsageToday, userPrefs)
                    CircularWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(120.dp),
                        color = MaterialTheme.colorScheme.primary,
                        amplitude = { 1f },
                        wavelength = 36.dp,
                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isEmergencyUnlocked) {
                if (schedule.emergencyUseCount > 0) {
                    EmergencyButton(onEmergencyUse = onEmergencyClick, onHoldingChange = onEmergencyHoldingChange)
                    Spacer(modifier = Modifier.height(20.dp))
                }
            } else {
                Text(
                    text = "Emergency Use: Select Duration",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(12.dp))
                DurationButtonsGrid(null, onAllowUse)
                Spacer(modifier = Modifier.height(20.dp))
            }

            CloseAppTextButton(onCloseApp, autoKickProgress, size = ZenithButtonSize.ExtraLarge, isWebsite = isWebsite)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LandscapeScheduleLayout(
    modifier: Modifier = Modifier,
    appName: String,
    appIcon: androidx.compose.ui.graphics.ImageBitmap?,
    schedule: ScheduleEntity,
    progress: Float,
    totalGlobalUsageToday: Long,
    userPrefs: UserPreferences,
    isEmergencyUnlocked: Boolean,
    autoKickProgress: () -> Float = { 0f },
    onEmergencyHoldingChange: (Boolean) -> Unit = {},
    onEmergencyClick: () -> Unit,
    onAllowUse: (Int) -> Unit,
    onCloseApp: () -> Unit,
    isWebsite: Boolean = false,
    packageName: String = "",
    isGoalLocked: Boolean = false,
    isGoalLockExtended: Boolean = false,
    goalProgress: Float = 1f,
    linkedGoal: com.etrisad.zenith.data.local.entity.ShieldEntity? = null
) {
    Column(
        modifier = modifier.then(
            if (userPrefs.overlayFullScreen) Modifier.fillMaxSize()
            else Modifier.fillMaxWidth().wrapContentHeight()
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (userPrefs.overlayFullScreen) Arrangement.Center else Arrangement.Top
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZenithIcon(
                        ZenithIcons.Bolt,
                        null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Emergency: ${schedule.emergencyUseCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    if (isWebsite) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data("app-icon://$packageName")
                                .crossfade(500)
                                .build(),
                            contentDescription = null,
                            modifier = Modifier.size(48.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop,
                            error = {
                                ZenithIcon(ZenithIcons.Language, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        )
                    } else if (appIcon != null) {
                        Image(
                            bitmap = appIcon,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = appName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = if (isGoalLockExtended) "Goal Locked: ${schedule.name}" else "Active: ${schedule.name}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(4.dp))

                if (isGoalLocked) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        ZenithIcon(ZenithIcons.Flag, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Goal-Locked: ${linkedGoal?.appName ?: "Unknown"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Progress: ${(goalProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    val modeText = if (schedule.mode == ScheduleMode.BLOCK)
                        "This app is blocked by your schedule."
                    else "Only selected apps are allowed during this schedule."

                    Text(
                        text = modeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZenithIcon(ZenithIcons.Timer, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${com.etrisad.zenith.util.DateTimeUtils.formatClockTimeString(schedule.startTime, com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat())} - ${com.etrisad.zenith.util.DateTimeUtils.formatClockTimeString(schedule.endTime, com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat())}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (schedule.mode == ScheduleMode.ALLOW) {
                    if (userPrefs.overlayFullScreen) {
                        ScheduleFullScreenProgressMini(
                            progress = progress,
                            totalGlobalUsageToday = totalGlobalUsageToday,
                            schedule = schedule,
                            userPrefs = userPrefs
                        )
                    } else {
                        Spacer(modifier = Modifier.height(12.dp))
                        TotalUsagePill(totalGlobalUsageToday, userPrefs)
                        CircularWavyProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(80.dp),
                            color = MaterialTheme.colorScheme.primary,
                            wavelength = 24.dp,
                            trackColor = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1.2f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Spacer(modifier = Modifier.weight(1f))
                if (isGoalLocked) {
                    Text(
                        text = "Goal Not Completed",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val animatedGP by animateFloatAsState(
                        targetValue = goalProgress.coerceIn(0f, 1f),
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
                        label = "landscapeGoalProgress"
                    )
                    LinearWavyProgressIndicator(
                        progress = { animatedGP },
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(6.dp),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Complete the linked goal to unlock",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (schedule.emergencyUseCount > 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        EmergencyButton(onEmergencyUse = onEmergencyClick, onHoldingChange = onEmergencyHoldingChange)
                    }
                } else if (!isEmergencyUnlocked) {
                    Text(
                        text = if (schedule.mode == ScheduleMode.BLOCK) "Blocked by Schedule" else "Not on Allow-list",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    if (schedule.emergencyUseCount > 0) {
                        Spacer(modifier = Modifier.height(16.dp))
                        EmergencyButton(onEmergencyUse = onEmergencyClick, onHoldingChange = onEmergencyHoldingChange)
                    }
                } else {
                    Text(
                        text = "Emergency Use: Select Duration",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DurationButtonsGrid(null, onAllowUse)
                }
                Spacer(modifier = Modifier.weight(1f))

                CloseAppTextButton(onCloseApp, autoKickProgress, size = ZenithButtonSize.Large, isWebsite = isWebsite)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScheduleFullScreenProgress(
    progress: Float,
    totalGlobalUsageToday: Long,
    schedule: ScheduleEntity,
    userPrefs: UserPreferences
) {
    val animatedProgress = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "scheduleFullScreenProgress"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(
                progress = { animatedProgress.value },
                modifier = Modifier.size(220.dp),
                color = MaterialTheme.colorScheme.primary,
                amplitude = { 1f },
                wavelength = 58.dp,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "used today",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = formatMillis(totalGlobalUsageToday),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Text(
            text = "${com.etrisad.zenith.util.DateTimeUtils.formatClockTimeString(schedule.startTime, com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat())} - ${com.etrisad.zenith.util.DateTimeUtils.formatClockTimeString(schedule.endTime, com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat())}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScheduleFullScreenProgressMini(
    progress: Float,
    totalGlobalUsageToday: Long,
    schedule: ScheduleEntity,
    userPrefs: UserPreferences
) {
    val animatedProgress = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "scheduleFullScreenProgressMini"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(
                progress = { animatedProgress.value },
                modifier = Modifier.size(140.dp),
                color = MaterialTheme.colorScheme.primary,
                amplitude = { 1f },
                wavelength = 36.dp,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "used today",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = formatMillis(totalGlobalUsageToday),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Text(
            text = "${com.etrisad.zenith.util.DateTimeUtils.formatClockTimeString(schedule.startTime, com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat())} - ${com.etrisad.zenith.util.DateTimeUtils.formatClockTimeString(schedule.endTime, com.etrisad.zenith.ui.components.focus.rememberIs24HourFormat())}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
    }
}
