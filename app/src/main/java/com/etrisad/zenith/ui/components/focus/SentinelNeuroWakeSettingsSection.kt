package com.etrisad.zenith.ui.components.focus

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.etrisad.zenith.data.model.NeuroWakeConfig
import com.etrisad.zenith.data.model.NeuroWakeProfile
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun SentinelNeuroWakeSettingsSection(
    config: NeuroWakeConfig,
    onConfigChange: (NeuroWakeConfig) -> Unit,
    containerColor: Color,
    onTestSentinel: (() -> Unit)? = null
) {
    var showAdvanced by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
    }

    val singleShape = RoundedCornerShape(28.dp)
    val topShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)

    val masterShape = if (config.enabled) topShape else singleShape

    Column(modifier = Modifier.fillMaxWidth()) {
        // 1. Master Switch CardGroup
        CardGroup(shape = masterShape, containerColor = containerColor) {
            SettingsToggle(
                title = "Sentinel Neuro-Wake",
                description = if (config.enabled) "${config.profile.displayName} profile active"
                else "Adaptive anti-habituation wake engine",
                checked = config.enabled,
                onCheckedChange = { checked ->
                    onConfigChange(
                        if (checked && !config.sentinelAudioEnabled && !config.adaptivePvtEnabled) {
                            config.profile.toDefaultConfig(
                                enabled = true,
                                userDisplayName = config.userDisplayName
                            )
                        } else {
                            config.copy(enabled = checked)
                        }
                    )
                },
                icon = ZenithIcons.Psychology,
                shape = masterShape
            )
        }

        AnimatedVisibility(
            visible = config.enabled,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ) + fadeIn(),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ) + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(4.dp))

                // 2. Profile, Own Name & Pre-Wake Primer CardGroup
                CardGroup(shape = middleShape, containerColor = containerColor) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        ZenithGroupedButton(size = ZenithButtonSize.Small) {
                            val profiles = NeuroWakeProfile.entries
                            profiles.forEachIndexed { idx, profile ->
                                val selected = config.profile == profile
                                ZenithButtonWeighted(
                                    onClick = {
                                        onConfigChange(
                                            profile.toDefaultConfig(
                                                enabled = true,
                                                userDisplayName = config.userDisplayName,
                                                vocalAwakeningEnabled = config.vocalAwakeningEnabled
                                            )
                                        )
                                    },
                                    text = profile.displayName,
                                    type = if (selected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                    size = ZenithButtonSize.Small,
                                    selected = selected,
                                    isFirst = idx == 0,
                                    isLast = idx == profiles.lastIndex,
                                    contentScaleEnabled = false
                                )
                            }
                        }
                        Text(
                            text = config.profile.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )

                        OutlinedTextField(
                            value = config.userDisplayName,
                            onValueChange = { raw ->
                                onConfigChange(config.copy(userDisplayName = raw.take(32)))
                            },
                            label = { Text("Your Name") },
                            placeholder = { Text("Used by Sentinel Voice") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )

                        Text(
                            text = "Pre-Wake Light Primer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val primerOptions = listOf(0 to "Off", 5 to "5m", 10 to "10m", 15 to "15m")
                        ZenithGroupedButton(size = ZenithButtonSize.Small) {
                            primerOptions.forEachIndexed { idx, (mins, label) ->
                                val selected = config.preWakePrimerMinutes == mins
                                ZenithButtonWeighted(
                                    onClick = { onConfigChange(config.copy(preWakePrimerMinutes = mins)) },
                                    text = label,
                                    type = if (selected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                    size = ZenithButtonSize.Small,
                                    selected = selected,
                                    isFirst = idx == 0,
                                    isLast = idx == primerOptions.lastIndex,
                                    contentScaleEnabled = false
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // 3. Collapsible Neuro Modules CardGroup (includes Speak Aloud & Mic Breath Verification)
                val modulesShape = if (onTestSentinel != null) middleShape else bottomShape
                val arrowRotation by animateFloatAsState(
                    targetValue = if (showAdvanced) 90f else 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "modulesChevron"
                )
                CardGroup(shape = modulesShape, containerColor = containerColor) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(modulesShape)
                                .clickable { showAdvanced = !showAdvanced }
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
                                    symbol = ZenithIcons.AutoMode,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Neuro Modules",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (showAdvanced) "Tap to collapse module options"
                                    else "Audio, voice, light, speak aloud, breath & relapse guard",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ZenithIcon(
                                symbol = ZenithIcons.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer { rotationZ = arrowRotation }
                            )
                        }

                        AnimatedVisibility(
                            visible = showAdvanced,
                            enter = expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            ) + fadeIn(),
                            exit = shrinkVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            ) + fadeOut()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SettingsToggle(
                                    title = "520 Hz Looming Audio",
                                    description = "Anti-habituation pulse with 110 BPM melodic crossfade",
                                    checked = config.sentinelAudioEnabled,
                                    onCheckedChange = { onConfigChange(config.copy(sentinelAudioEnabled = it)) },
                                    icon = ZenithIcons.VolumeUp,
                                    shape = middleShape,
                                    showDivider = true
                                )
                                SettingsToggle(
                                    title = "Unfamiliar Voice Escalation",
                                    description = "Rotates offline TTS voices calling your name",
                                    checked = config.sentinelVoiceEnabled,
                                    onCheckedChange = { onConfigChange(config.copy(sentinelVoiceEnabled = it)) },
                                    icon = ZenithIcons.RecordVoiceOver,
                                    shape = middleShape,
                                    showDivider = true
                                )
                                SettingsToggle(
                                    title = "480 nm Light Ramp",
                                    description = "Smooth screen brightness ramp + ambient room light boost",
                                    checked = config.melanopicLightEnabled,
                                    onCheckedChange = { onConfigChange(config.copy(melanopicLightEnabled = it)) },
                                    icon = ZenithIcons.LightMode,
                                    shape = middleShape,
                                    showDivider = true
                                )
                                SettingsToggle(
                                    title = "Adaptive Focus Check",
                                    description = "Closed-loop reaction & Go/No-Go readiness gate",
                                    checked = config.adaptivePvtEnabled,
                                    onCheckedChange = { onConfigChange(config.copy(adaptivePvtEnabled = it)) },
                                    icon = ZenithIcons.Speed,
                                    shape = middleShape,
                                    showDivider = true
                                )
                                SettingsToggle(
                                    title = "Postural Upright Lock",
                                    description = "Requires holding the phone upright during check",
                                    checked = config.posturalUprightLockEnabled,
                                    onCheckedChange = { onConfigChange(config.copy(posturalUprightLockEnabled = it)) },
                                    icon = ZenithIcons.Smartphone,
                                    shape = middleShape,
                                    showDivider = true
                                )
                                SettingsToggle(
                                    title = "Speak Aloud",
                                    description = "Read a morning phrase aloud to verify voice offline",
                                    checked = config.vocalAwakeningEnabled,
                                    onCheckedChange = { enabled ->
                                        onConfigChange(config.copy(vocalAwakeningEnabled = enabled))
                                        if (enabled && !hasMicPermission) {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    icon = ZenithIcons.Mic,
                                    shape = middleShape,
                                    showDivider = true
                                )
                                SettingsToggle(
                                    title = "Energizing Breath",
                                    description = "Brisk inhale cycles before the cognitive check",
                                    checked = config.arousalBreathEnabled,
                                    onCheckedChange = { onConfigChange(config.copy(arousalBreathEnabled = it)) },
                                    icon = ZenithIcons.Nature,
                                    shape = middleShape,
                                    showDivider = true
                                )
                                if (config.arousalBreathEnabled) {
                                    SettingsToggle(
                                        title = "Mic Breath Verification",
                                        description = "Uses offline mic airflow to track breath cycles",
                                        checked = config.acousticBreathVerifyEnabled,
                                        onCheckedChange = { enabled ->
                                            onConfigChange(config.copy(acousticBreathVerifyEnabled = enabled))
                                            if (enabled && !hasMicPermission) {
                                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        },
                                        icon = ZenithIcons.Mic,
                                        shape = middleShape,
                                        showDivider = true
                                    )
                                }
                                if ((config.vocalAwakeningEnabled || (config.arousalBreathEnabled && config.acousticBreathVerifyEnabled)) && !hasMicPermission) {
                                    Surface(
                                        onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ZenithIcon(
                                                symbol = ZenithIcons.Mic,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                text = "Allow Microphone for offline voice & breath check",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                                SettingsToggle(
                                    title = "Relapse Guard",
                                    description = "Passive light & motion check 8 min after waking",
                                    checked = config.relapseGuardEnabled,
                                    onCheckedChange = { onConfigChange(config.copy(relapseGuardEnabled = it)) },
                                    icon = ZenithIcons.Shield,
                                    shape = modulesShape,
                                    showDivider = true
                                )
                            }
                        }
                    }
                }

                // 4. Test Sentinel Bottom CardGroup
                if (onTestSentinel != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    CardGroup(shape = bottomShape, containerColor = containerColor) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            ZenithButton(
                                onClick = onTestSentinel,
                                text = "Test Sentinel Neuro-Wake",
                                icon = ZenithIcons.PlayArrow,
                                type = ZenithButtonType.Filled,
                                size = ZenithButtonSize.Medium,
                                fillMaxWidth = true
                            )
                        }
                    }
                }
            }
        }
    }
}
