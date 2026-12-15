package com.etrisad.zenith.ui.screens.settings
import kotlin.math.roundToInt
import com.etrisad.zenith.ui.theme.liquidGlass
import com.etrisad.zenith.ui.theme.LocalLiquidGlassEnabled
import com.etrisad.zenith.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.Switch

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.FontOption
import com.etrisad.zenith.data.preferences.ThemeConfig
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.components.settingsSubScreenContainerSharedKey
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import com.etrisad.zenith.ui.theme.ZenithMotion
import kotlinx.coroutines.delay
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun AppearanceSettings(
    preferences: UserPreferences,
    onThemeChange: (ThemeConfig) -> Unit,
    liquidGlassEnabled: Boolean = false,
    onLiquidGlassToggle: (Boolean) -> Unit = {},
    liquidGlassStrength: Float = 8.5f,
    onLiquidGlassStrengthChange: (Float) -> Unit = {},
    onFontChange: (FontOption) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onExpressiveColorsChange: (Boolean) -> Unit,
    onHeroGradientBallsChange: (Boolean) -> Unit,
    onHeroBallsIdleAnimationChange: (Boolean) -> Unit,
    onHeroAmbientGlowScaleChange: (Float) -> Unit,
    onFloatingTabBarEnabledChange: (Boolean) -> Unit,
    onHeaderInfoButtonEnabledChange: (Boolean) -> Unit,
    onSharedTransitionsEnabledChange: (Boolean) -> Unit,
    onAnimationDurationScaleChange: (Float) -> Unit = {},
    onRecapDurationUseDaysHoursChange: (Boolean) -> Unit = {},
    onNavigateToGSFlexCustomizer: () -> Unit,
    onNavigateToOverlayAppearance: () -> Unit,
    activeLanguageTag: String = "",
    onNavigateToLanguageSettings: () -> Unit = {}
) {
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    Column(modifier = Modifier.onboardingAnchor("settings.appearance")) {
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.theming))

        ThemeSelector(
            selectedTheme = preferences.themeConfig,
            onThemeChange = onThemeChange,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        FontSelector(
            selectedFont = preferences.fontOption,
            onFontChange = onFontChange,
            onCustomizeGSFlex = onNavigateToGSFlexCustomizer,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.dynamicColor),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.dynamicColorDesc),
            checked = preferences.dynamicColor,
            onCheckedChange = onDynamicColorChange,
            icon = ZenithIcons.Palette,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.expressiveColors),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.expressiveColorsDesc),
            checked = preferences.expressiveColors,
            onCheckedChange = onExpressiveColorsChange,
            icon = ZenithIcons.Layers,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.heroGlow),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.heroGlowDesc),
            checked = preferences.heroGradientBallsEnabled,
            onCheckedChange = onHeroGradientBallsChange,
            icon = ZenithIcons.Radar,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        GlowScaleSliderItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.baseGlowScale),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.baseGlowScaleDesc),
            scale = preferences.heroAmbientGlowScale,
            onScaleChange = onHeroAmbientGlowScaleChange,
            enabled = preferences.heroGradientBallsEnabled,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.glowMotion),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.glowMotionDesc),
            checked = preferences.heroBallsIdleAnimationEnabled,
            onCheckedChange = onHeroBallsIdleAnimationChange,
            icon = ZenithIcons.Animation,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            enabled = preferences.heroGradientBallsEnabled
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.languageText)
        )

        val activeLanguageSummary = if (activeLanguageTag.isBlank()) {
            strings.t(com.etrisad.zenith.i18n.StringKey.Language.english)
        } else {
            com.etrisad.zenith.i18n.TranslationRepository.displayNameFor(activeLanguageTag) +
                " (" + activeLanguageTag + ")"
        }
        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.languageCard),
            summary = activeLanguageSummary,
            onClick = onNavigateToLanguageSettings,
            icon = ZenithIcons.Translate,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
            containerSharedKey = remember {
                settingsSubScreenContainerSharedKey("language_settings", AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE)
            }
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.headerInfoButton),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.headerInfoButtonDesc),
            checked = preferences.headerInfoButtonEnabled,
            onCheckedChange = onHeaderInfoButtonEnabledChange,
            icon = ZenithIcons.Info,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = "Use days + hours for long durations",
            description = "Show durations over 24 hours as ddhh instead of hhmm.",
            checked = preferences.recapDurationUseDaysHours,
            onCheckedChange = onRecapDurationUseDaysHoursChange,
            icon = ZenithIcons.Schedule,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.layout))

        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.floatingTabBar),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.floatingTabBarDesc),
            checked = preferences.floatingTabBarEnabled,
            onCheckedChange = onFloatingTabBarEnabledChange,
            icon = ZenithIcons.Flaky,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.sharedTransitions),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.sharedTransitionsDesc),
            checked = preferences.sharedTransitionsEnabled,
            onCheckedChange = onSharedTransitionsEnabledChange,
            icon = ZenithIcons.Animation,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        AnimationDurationScaleSliderItem(
            scale = preferences.animationDurationScale,
            onScaleChange = onAnimationDurationScaleChange,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.overlayAppearance),
            summary = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.overlayAppearanceDesc),
            onClick = onNavigateToOverlayAppearance,
            icon = ZenithIcons.Style,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            containerSharedKey = remember {
                settingsSubScreenContainerSharedKey("overlay_appearance", AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE)
            }
        )

    }
}

@Composable
private fun GlowScaleSliderItem(
    title: String,
    description: String,
    scale: Float,
    onScaleChange: (Float) -> Unit,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val cardAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glowScaleCardAlpha"
    )

    var sliderValue by remember(scale) { mutableFloatStateOf(scale) }

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (LocalLiquidGlassEnabled.current) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.AspectRatio,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = String.format(java.util.Locale.US, "%.1fx", sliderValue),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.ZoomOut,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = { onScaleChange(sliderValue) },
                    valueRange = 0.8f..2.5f,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                )
                ZenithIcon(
                    symbol = ZenithIcons.ZoomIn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.liquid_glass_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.liquid_glass_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
                            Switch(
                    checked = liquidGlassEnabled,
                    onCheckedChange = onLiquidGlassToggle
                )
            }
            androidx.compose.animation.AnimatedVisibility(visible = liquidGlassEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.liquid_glass_refraction_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.liquid_glass_refraction_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${(liquidGlassStrength * 10).roundToInt() / 10f}x",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = liquidGlassStrength,
                        onValueChange = onLiquidGlassStrengthChange,
                        valueRange = 2f..18f
                    )
                }
            }
}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnimationDurationScaleSliderItem(
    scale: Float,
    onScaleChange: (Float) -> Unit,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    var sliderValue by remember(scale) { mutableFloatStateOf(scale) }
    var previewStep by remember { mutableIntStateOf(0) }

    // Continuously loop the spring preview so the user always sees the live motion feel
    LaunchedEffect(sliderValue) {
        while (true) {
            val beatDelay = (950L * sliderValue).toLong().coerceIn(520L, 1900L)
            delay(beatDelay)
            previewStep = (previewStep + 1) % 4
        }
    }

    val isRightSide = previewStep % 2 == 1
    val previewProgress by animateFloatAsState(
        targetValue = if (isRightSide) 1f else 0f,
        animationSpec = ZenithMotion.defaultSpatial(durationScale = sliderValue),
        label = "animSpeedPreviewPosition"
    )
    val previewRotation by animateFloatAsState(
        targetValue = previewStep * 90f,
        animationSpec = ZenithMotion.defaultSpatial(durationScale = sliderValue),
        label = "animSpeedPreviewRotation"
    )
    val previewScale by animateFloatAsState(
        targetValue = if (isRightSide) 1.08f else 0.92f,
        animationSpec = ZenithMotion.fastSpatial(durationScale = sliderValue),
        label = "animSpeedPreviewScale"
    )
    val previewShapeColor by animateColorAsState(
        targetValue = when (previewStep) {
            0 -> MaterialTheme.colorScheme.primary
            1 -> MaterialTheme.colorScheme.tertiary
            2 -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = ZenithMotion.defaultEffects(durationScale = sliderValue),
        label = "animSpeedPreviewColor"
    )

    val activeShape = when (previewStep % 4) {
        0 -> MaterialShapes.Cookie9Sided.toShape()
        1 -> MaterialShapes.Sunny.toShape()
        2 -> MaterialShapes.Clover4Leaf.toShape()
        else -> MaterialShapes.SoftBurst.toShape()
    }

    val speedLabel = when {
        sliderValue <= 0.6f -> "Fast"
        sliderValue <= 0.85f -> "Snappy"
        sliderValue <= 1.15f -> "Default"
        sliderValue <= 1.55f -> "Relaxed"
        else -> "Slow"
    }

    val presets = remember { listOf(0.5f, 0.75f, 1.0f, 1.5f, 2.0f) }
    val selectedPresetIndex = presets.indexOfFirst { kotlin.math.abs(it - sliderValue) < 0.05f }

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Animation Duration",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "M3 Expressive spring speed for transitions & motion",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = String.format(java.util.Locale.US, "%.2gx · %s", sliderValue, speedLabel),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Continuous MaterialShapes spring motion preview stage
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val objectSize = 38.dp
                    val travel = (maxWidth - objectSize).coerceAtLeast(0.dp)

                    // Subtle track line & anchor dots
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = objectSize / 2)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = objectSize / 2 - 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        )
                    }

                    // Moving MaterialShapes object
                    Box(
                        modifier = Modifier
                            .offset(x = travel * previewProgress)
                            .size(objectSize)
                            .graphicsLayer {
                                rotationZ = previewRotation
                                scaleX = previewScale
                                scaleY = previewScale
                            }
                            .clip(activeShape)
                            .background(previewShapeColor)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Bolt,
                    contentDescription = "Faster",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Slider(
                    value = sliderValue,
                    onValueChange = { raw ->
                        val snapped = (kotlin.math.round(raw * 4f) / 4f).coerceIn(
                            ZenithMotion.MIN_DURATION_SCALE,
                            ZenithMotion.MAX_DURATION_SCALE
                        )
                        sliderValue = snapped
                    },
                    onValueChangeFinished = {
                        onScaleChange(sliderValue)
                    },
                    valueRange = ZenithMotion.MIN_DURATION_SCALE..ZenithMotion.MAX_DURATION_SCALE,
                    steps = 5,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                )
                ZenithIcon(
                    symbol = ZenithIcons.SlowMotionVideo,
                    contentDescription = "Slower",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            ZenithToggleButtonGroup(
                options = presets.map { value ->
                    ZenithToggleOption(
                        text = String.format(java.util.Locale.US, "%.2gx", value)
                    )
                },
                selectedIndices = if (selectedPresetIndex >= 0) setOf(selectedPresetIndex) else emptySet(),
                onToggle = { index ->
                    val chosen = presets[index]
                    sliderValue = chosen
                    onScaleChange(chosen)
                },
                size = ZenithButtonSize.Small,
                isInsideContainer = true,
                isShowingCheck = false
            )
        }
    }
}
