package com.etrisad.zenith.ui.components.focus

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleSettingsBottomSheet(
    uiState: FocusUiState,
    editingSchedule: ScheduleEntity? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, String, ScheduleMode, Int, Boolean, String?, Set<Int>) -> Unit,
    onEditApps: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    var name by remember { mutableStateOf(editingSchedule?.name ?: "My Schedule") }
    var mode by remember { mutableStateOf(editingSchedule?.mode ?: ScheduleMode.BLOCK) }
    val initialMaxEmergency = (editingSchedule?.maxEmergencyUses ?: 3).coerceAtLeast(0)
    val maxEmergencyItemCount = maxOf(21, initialMaxEmergency + 1)
    val maxEmergencyState = rememberZenithScrollFieldState(
        itemCount = maxEmergencyItemCount,
        index = initialMaxEmergency
    )
    var interceptNotifications by remember { mutableStateOf(editingSchedule?.interceptNotifications ?: false) }
    var linkedGoalPackageName by remember { mutableStateOf(editingSchedule?.linkedGoalPackageName ?: "") }
    var activeDays by remember { mutableStateOf(editingSchedule?.activeDays ?: setOf(1, 2, 3, 4, 5, 6, 7)) }

    fun parseTimeOrDefault(raw: String?, defHour: Int, defMin: Int): List<Int> {
        return try {
            val parts = raw?.split(":")?.map { it.trim().toIntOrNull() } ?: return listOf(defHour, defMin)
            if (parts.size != 2 || parts[0] == null || parts[1] == null) return listOf(defHour, defMin)
            val h = (parts[0] ?: defHour).coerceIn(0, 23)
            val m = (parts[1] ?: defMin).coerceIn(0, 59)
            listOf(h, m)
        } catch (_: Exception) {
            listOf(defHour, defMin)
        }
    }
    val initialStart = parseTimeOrDefault(editingSchedule?.startTime, 9, 0)
    val initialEnd = parseTimeOrDefault(editingSchedule?.endTime, 17, 0)

    var startHour by remember { mutableIntStateOf(initialStart[0]) }
    var startMinute by remember { mutableIntStateOf(initialStart[1]) }
    var endHour by remember { mutableIntStateOf(initialEnd[0]) }
    var endMinute by remember { mutableIntStateOf(initialEnd[1]) }

    val currentLocale = Locale.current.platformLocale
    val is24Hour = rememberIs24HourFormat()
    val showStartTimePicker = remember { mutableStateOf(false) }
    val showEndTimePicker = remember { mutableStateOf(false) }

    if (showStartTimePicker.value) {
        ZenithVibrantTimePickerDialog(
            initialHour = startHour,
            initialMinute = startMinute,
            is24Hour = is24Hour,
            onDismiss = { showStartTimePicker.value = false },
            onConfirm = { h, m ->
                startHour = h
                startMinute = m
                showStartTimePicker.value = false
            }
        )
    }

    if (showEndTimePicker.value) {
        ZenithVibrantTimePickerDialog(
            initialHour = endHour,
            initialMinute = endMinute,
            is24Hour = is24Hour,
            onDismiss = { showEndTimePicker.value = false },
            onConfirm = { h, m ->
                endHour = h
                endMinute = m
                showEndTimePicker.value = false
            }
        )
    }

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
                        val packageNames = uiState.selectedAppsForSchedule.toList()
                        MultiAppIconGroup(
                            packageNames = packageNames,
                            totalCount = packageNames.size,
                            size = 72.dp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onEditApps() }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        BasicTextField(
                            value = name,
                            onValueChange = { name = it },
                            textStyle = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Schedule Settings",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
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

                        ZenithGroupedButton(size = ZenithButtonSize.Medium) {
                            val isBlock = mode == ScheduleMode.BLOCK
                            ZenithButtonWeighted(
                                onClick = { mode = ScheduleMode.BLOCK },
                                text = "Block",
                                type = if (isBlock) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                selected = isBlock,
                                size = ZenithButtonSize.Medium,
                                shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                                isLast = false,
                                isDisableWeight = true,
                                containerColor = if (isBlock) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                contentColor = if (isBlock) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            ZenithButtonWeighted(
                                onClick = { mode = ScheduleMode.ALLOW },
                                text = "Allow",
                                type = if (!isBlock) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                selected = !isBlock,
                                size = ZenithButtonSize.Medium,
                                shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp),
                                isFirst = false,
                                isDisableWeight = true,
                                containerColor = if (!isBlock) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                contentColor = if (!isBlock) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ZenithTimeDisplayCard(
                                label = "Start Time",
                                timeText = com.etrisad.zenith.util.DateTimeUtils.formatClockTime(startHour, startMinute, is24Hour, currentLocale),
                                onClick = { showStartTimePicker.value = true },
                                modifier = Modifier.weight(1f),
                                shape = middleShape,
                                containerColor = containerColor
                            )

                            ZenithTimeDisplayCard(
                                label = "End Time",
                                timeText = com.etrisad.zenith.util.DateTimeUtils.formatClockTime(endHour, endMinute, is24Hour, currentLocale),
                                onClick = { showEndTimePicker.value = true },
                                modifier = Modifier.weight(1f),
                                shape = middleShape,
                                containerColor = containerColor
                            )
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

                        Spacer(modifier = Modifier.height(24.dp))

                        PreferenceCategory(title = "Limits")

                        CardGroup(shape = RoundedCornerShape(28.dp), containerColor = containerColor) {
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
                                        text = "Emergency Uses",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (mode == ScheduleMode.ALLOW) "Uses for restricted apps" else "Uses for blocked apps",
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

                        PreferenceCategory(title = "Settings")

                        CardGroup(
                            shape = topShape,
                            containerColor = containerColor,
                            enabled = mode == ScheduleMode.BLOCK
                        ) {
                            SettingsToggle(
                                title = "Intercept Notifications",
                                description = "Hold notifications until schedule ends",
                                checked = if (mode == ScheduleMode.BLOCK) interceptNotifications else false,
                                onCheckedChange = { 
                                    if (it && !com.etrisad.zenith.util.isNotificationListenerEnabled(context)) {
                                        android.widget.Toast.makeText(context, "Please grant Notification Access in settings", android.widget.Toast.LENGTH_LONG).show()
                                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        })
                                    } else {
                                        interceptNotifications = it 
                                    }
                                },
                                icon = ZenithIcons.NotificationsPaused,
                                enabled = mode == ScheduleMode.BLOCK,
                                shape = topShape
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        PreferenceCategory(title = "Goal Unlock")

                        CardGroup(shape = RoundedCornerShape(28.dp), containerColor = containerColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Flag,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Link a Goal",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Apps stay blocked until the goal is completed, even after the window ends",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val goals = uiState.activeGoals
                                if (goals.isEmpty()) {
                                    Text(
                                        text = "No goals",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    val goalOptions = listOf("None" to "") +
                                            goals.map { "${it.appName} (${it.timeLimitMinutes}min)" to it.packageName }
                                    ZenithDropdown(
                                        options = goalOptions,
                                        selectedOption = linkedGoalPackageName,
                                        onOptionSelected = { linkedGoalPackageName = it },
                                        width = 160.dp
                                    )
                                }
                            }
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
                    ZenithButton(
                        onClick = {
                            scope.launch {
                                val startStr = String.format(
                                    java.util.Locale.US,
                                    "%02d:%02d",
                                    startHour,
                                    startMinute
                                )
                                val endStr = String.format(
                                    java.util.Locale.US,
                                    "%02d:%02d",
                                    endHour,
                                    endMinute
                                )
                                sheetState.hide()
                                onSave(name, startStr, endStr, mode, maxEmergencyState.selectedOption, interceptNotifications, linkedGoalPackageName.ifBlank { null }, activeDays)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        text = if (editingSchedule != null) "Update Schedule" else "Save Schedule",
                        enabled = uiState.selectedAppsForSchedule.isNotEmpty()
                    )
                }
            }
        }
    }
}
