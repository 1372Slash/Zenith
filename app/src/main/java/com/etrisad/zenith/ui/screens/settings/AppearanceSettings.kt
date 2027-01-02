package com.etrisad.zenith.ui.screens.settings

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.FontOption
import com.etrisad.zenith.data.preferences.HomeFocusCardStyle
import com.etrisad.zenith.data.preferences.ThemeConfig
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.drawExpressiveWaveFill
import com.etrisad.zenith.ui.components.expressiveLiquidPaletteFor
import com.etrisad.zenith.ui.components.resolveExpressiveShape
import com.etrisad.zenith.i18n.AppStrings
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.TranslationRepository
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithSharedKey
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.settingsSubScreenContainerSharedKey
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.onboarding.onboardingAnchor
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.ZenithMotion
import com.etrisad.zenith.ui.theme.rememberSystemReduceMotion
import kotlinx.coroutines.delay

@Composable
fun AppearanceSettings(
    preferences: UserPreferences,
    onThemeChange: (ThemeConfig) -> Unit,
    onFontChange: (FontOption) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onExpressiveColorsChange: (Boolean) -> Unit,
    onHomeFocusCardStyleChange: (HomeFocusCardStyle) -> Unit = {},
    onLiquidGlassEnabledChange: (Boolean) -> Unit = {},
    onHeroGradientBallsChange: (Boolean) -> Unit,
    onHeroBallsIdleAnimationChange: (Boolean) -> Unit = {},
    onHeroAmbientGlowScaleChange: (Float) -> Unit = {},
    onFloatingTabBarEnabledChange: (Boolean) -> Unit,
    onHeaderInfoButtonEnabledChange: (Boolean) -> Unit,
    onSharedTransitionsEnabledChange: (Boolean) -> Unit,
    onAnimationDurationScaleChange: (Float) -> Unit = {},
    onNavigateToGSFlexCustomizer: () -> Unit,
    onNavigateToLiquidGlassCustomizer: () -> Unit = {},
    onNavigateToOverlayAppearance: () -> Unit,
    activeLanguageTag: String = "",
    onNavigateToLanguageSettings: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val systemReduceMotion = rememberSystemReduceMotion()
    var showMotionSheet by remember { mutableStateOf(false) }
    var showGlowSheet by remember { mutableStateOf(false) }

    val motionSummary = when {
        systemReduceMotion -> strings.t(StringKey.Appearance.motionSummarySystem)
        !preferences.sharedTransitionsEnabled -> strings.t(StringKey.Appearance.motionSummaryReduced)
        else -> {
            val scale = preferences.animationDurationScale
            val speedLabel = animationSpeedLabel(strings, scale)
            String.format(java.util.Locale.US, "%s (%.2gx)", speedLabel, scale)
        }
    }

    if (showMotionSheet) {
        MotionSettingsBottomSheet(
            sharedTransitionsEnabled = preferences.sharedTransitionsEnabled,
            animationDurationScale = preferences.animationDurationScale,
            systemReduceMotion = systemReduceMotion,
            onSharedTransitionsEnabledChange = onSharedTransitionsEnabledChange,
            onAnimationDurationScaleChange = onAnimationDurationScaleChange,
            onDismiss = { showMotionSheet = false }
        )
    }

    if (showGlowSheet) {
        HomeAmbientGlowBottomSheet(
            scale = preferences.heroAmbientGlowScale,
            motionEnabled = preferences.heroBallsIdleAnimationEnabled,
            reduceMotionActive = LocalReduceMotion.current,
            onScaleChange = onHeroAmbientGlowScaleChange,
            onMotionEnabledChange = onHeroBallsIdleAnimationChange,
            onDismiss = { showGlowSheet = false }
        )
    }

    Column(modifier = Modifier.onboardingAnchor("settings.appearance")) {
        PreferenceCategory(title = strings.t(StringKey.Appearance.themeTypography))

        ThemeSelector(
            selectedTheme = preferences.themeConfig,
            onThemeChange = onThemeChange,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Spacer(modifier = Modifier.height(4.dp))
            SettingsToggle(
                title = strings.t(StringKey.Appearance.dynamicColor),
                description = strings.t(StringKey.Appearance.dynamicColorDesc),
                checked = preferences.dynamicColor,
                onCheckedChange = onDynamicColorChange,
                icon = ZenithIcons.Palette,
                shape = RoundedCornerShape(8.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(StringKey.Appearance.expressiveColors),
            description = strings.t(StringKey.Appearance.expressiveColorsDesc),
            checked = preferences.expressiveColors,
            onCheckedChange = onExpressiveColorsChange,
            icon = ZenithIcons.Layers,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        FontSelector(
            selectedFont = preferences.fontOption,
            onFontChange = onFontChange,
            onCustomizeGSFlex = onNavigateToGSFlexCustomizer,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(StringKey.Appearance.visualEffects))

        val liquidGlassSharedKey = remember {
            settingsSubScreenContainerSharedKey(
                "liquid_glass_customizer",
                AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE
            )
        }
        LiquidGlassSettingCard(
            title = strings.t(StringKey.Appearance.liquidGlass),
            description = strings.t(StringKey.Appearance.liquidGlassDesc),
            customizeLabel = strings.t(StringKey.Appearance.customizeGlassStyle),
            icon = ZenithIcons.WaterDrop,
            checked = preferences.liquidGlassEnabled,
            onCheckedChange = onLiquidGlassEnabledChange,
            onCustomize = onNavigateToLiquidGlassCustomizer,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
            containerSharedKey = liquidGlassSharedKey
        )

        Spacer(modifier = Modifier.height(4.dp))
        LiquidGlassSettingCard(
            title = strings.t(StringKey.Appearance.heroGlow),
            description = strings.t(StringKey.Appearance.heroGlowDesc),
            customizeLabel = strings.t(StringKey.Appearance.customizeGlow),
            icon = ZenithIcons.Radar,
            checked = preferences.heroGradientBallsEnabled,
            onCheckedChange = onHeroGradientBallsChange,
            onCustomize = { showGlowSheet = true },
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            containerSharedKey = null
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(StringKey.Appearance.interfaceMotion))

        HomeFocusStyleSelector(
            selectedStyle = preferences.homeFocusCardStyle,
            onStyleChange = onHomeFocusCardStyleChange,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(StringKey.Appearance.floatingTabBar),
            description = strings.t(StringKey.Appearance.floatingTabBarDesc),
            checked = preferences.floatingTabBarEnabled,
            onCheckedChange = onFloatingTabBarEnabledChange,
            icon = ZenithIcons.Flaky,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(StringKey.Appearance.headerInfoButton),
            description = strings.t(StringKey.Appearance.headerInfoButtonDesc),
            checked = preferences.headerInfoButtonEnabled,
            onCheckedChange = onHeaderInfoButtonEnabledChange,
            icon = ZenithIcons.Info,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(StringKey.Appearance.motionTransitions),
            summary = motionSummary,
            onClick = { showMotionSheet = true },
            icon = ZenithIcons.Animation,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(StringKey.Appearance.overlayAppearance),
            summary = strings.t(StringKey.Appearance.overlayAppearanceDesc),
            onClick = onNavigateToOverlayAppearance,
            icon = ZenithIcons.Style,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            containerSharedKey = remember {
                settingsSubScreenContainerSharedKey(
                    "overlay_appearance",
                    AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE
                )
            }
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(StringKey.Appearance.languageCard))

        val canonicalLanguage = com.etrisad.zenith.i18n.AppLocaleSync.canonicalTag(activeLanguageTag)
        val activeLanguageSummary = if (canonicalLanguage == "en") {
            strings.t(StringKey.Language.english)
        } else {
            val locale = java.util.Locale.forLanguageTag(canonicalLanguage)
            val nativeName = locale.getDisplayName(locale)
                .ifBlank { TranslationRepository.displayNameFor(canonicalLanguage) }
                .replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(locale) else it.toString()
                }
            "$nativeName ($canonicalLanguage)"
        }
        SettingsActionItem(
            title = strings.t(StringKey.Appearance.languageCard),
            summary = activeLanguageSummary,
            onClick = onNavigateToLanguageSettings,
            icon = ZenithIcons.Translate,
            shape = RoundedCornerShape(24.dp),
            containerSharedKey = remember {
                settingsSubScreenContainerSharedKey(
                    "language_settings",
                    AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE
                )
            }
        )
    }
}

@Composable
private fun HomeFocusStyleSelector(
    selectedStyle: HomeFocusCardStyle,
    onStyleChange: (HomeFocusCardStyle) -> Unit,
    shape: Shape
) {
    val strings = LocalAppStrings.current
    val colorScheme = MaterialTheme.colorScheme
    val options = listOf(
        HomeFocusCardStyle.EXPRESSIVE_SHAPES to strings.t(StringKey.Appearance.homeFocusStyleExpressive),
        HomeFocusCardStyle.CLASSIC_LIST to strings.t(StringKey.Appearance.homeFocusStyleClassic)
    )
    val selectedIndex = options.indexOfFirst { it.first == selectedStyle }.coerceAtLeast(0)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surfaceContainerLow
        )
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
                        .background(colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Category,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                        filled = selectedStyle == HomeFocusCardStyle.EXPRESSIVE_SHAPES
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.t(StringKey.Appearance.homeFocusStyle),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = strings.t(StringKey.Appearance.homeFocusStyleDesc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = selectedStyle,
                    transitionSpec = {
                        (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                            scaleIn(initialScale = 0.96f)).togetherWith(
                            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                scaleOut(targetScale = 0.96f)
                        )
                    },
                    label = "HomeFocusStylePreview",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) { style ->
                    if (style == HomeFocusCardStyle.EXPRESSIVE_SHAPES) {
                        val previewRows = listOf(
                            listOf(
                                Triple(0, 0.72f, "45m"),
                                Triple(1, 0.48f, "25m"),
                                Triple(5, 0.88f, "1h")
                            ),
                            listOf(
                                Triple(4, 0.62f, "15m"),
                                Triple(6, 0.34f, "3/5")
                            ),
                            listOf(
                                Triple(2, 0.55f, "20m"),
                                Triple(3, 0.80f, "50m"),
                                Triple(7, 0.42f, "12m")
                            )
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            previewRows.forEachIndexed { rowIdx, rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    rowItems.forEachIndexed { colIdx, (shapeIdx, fill, label) ->
                                        val palette = expressiveLiquidPaletteFor(colIdx + rowIdx * 2, colorScheme)
                                        val previewShape = resolveExpressiveShape(shapeIdx)
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(previewShape)
                                                .drawExpressiveWaveFill(
                                                    progress = fill,
                                                    baseColor = palette.baseContainer,
                                                    liquidColor = palette.liquidColor,
                                                    phaseOffset = (rowIdx * 3 + colIdx) * 1.15f
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                ZenithIcon(
                                                    symbol = when {
                                                        rowIdx == 0 && colIdx == 0 -> ZenithIcons.Flag
                                                        rowIdx == 1 && colIdx == 1 -> ZenithIcons.Language
                                                        else -> ZenithIcons.Shield
                                                    },
                                                    contentDescription = null,
                                                    tint = if (fill >= 0.8f) palette.onLiquidColor else palette.accentColor,
                                                    modifier = Modifier.size(11.dp),
                                                    filled = true
                                                )
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = if (fill >= 0.75f) palette.onLiquidColor else colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0.75f to colorScheme.primary, 0.45f to colorScheme.tertiary).forEachIndexed { idx, (fill, barColor) ->
                                val rowShape = if (idx == 0) {
                                    RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                                } else {
                                    RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(colorScheme.surfaceContainerLow)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(barColor.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ZenithIcon(
                                            symbol = if (idx == 0) ZenithIcons.Shield else ZenithIcons.Language,
                                            contentDescription = null,
                                            tint = barColor,
                                            modifier = Modifier.size(13.dp),
                                            filled = true
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.45f)
                                                .height(6.dp)
                                                .clip(CircleShape)
                                                .background(colorScheme.onSurface.copy(alpha = 0.32f))
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(CircleShape)
                                                .background(colorScheme.surfaceVariant)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(fill)
                                                    .height(5.dp)
                                                    .clip(CircleShape)
                                                    .background(barColor)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            ZenithToggleButtonGroup(
                options = options.map { (_, label) -> ZenithToggleOption(text = label) },
                selectedIndices = setOf(selectedIndex),
                onToggle = { index -> onStyleChange(options[index].first) },
                size = ZenithButtonSize.Small,
                isInsideContainer = true,
                isShowingCheck = true
            )
        }
    }
}

@Composable
private fun LiquidGlassSettingCard(
    title: String,
    description: String,
    customizeLabel: String,
    icon: MaterialSymbol,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onCustomize: () -> Unit,
    shape: Shape,
    containerSharedKey: ZenithSharedKey?
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (containerSharedKey != null) {
                    Modifier.appSharedBounds(
                        key = containerSharedKey,
                        zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                        clipShape = shape
                    )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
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
                        symbol = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                        filled = checked
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    thumbContent = {
                        val thumbSize by animateDpAsState(
                            targetValue = if (checked) 28.dp else 24.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "visual_effect_thumb_size"
                        )
                        val iconColor by animateColorAsState(
                            targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "visual_effect_switch_color"
                        )
                        Box(
                            modifier = Modifier.size(thumbSize),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = checked,
                                transitionSpec = {
                                    (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                        scaleIn(
                                            initialScale = 0.5f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioHighBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )).togetherWith(
                                        fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                            scaleOut(
                                                targetScale = 0.5f,
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                            )
                                    )
                                },
                                label = "visual_effect_switch_icon"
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

            AnimatedVisibility(
                visible = checked,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top)
            ) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    ZenithButton(
                        onClick = onCustomize,
                        modifier = Modifier.fillMaxWidth(),
                        text = customizeLabel,
                        icon = ZenithIcons.Tune,
                        type = ZenithButtonType.Outlined,
                        size = ZenithButtonSize.Large
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeAmbientGlowBottomSheet(
    scale: Float,
    motionEnabled: Boolean,
    reduceMotionActive: Boolean,
    onScaleChange: (Float) -> Unit,
    onMotionEnabledChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sliderValue by remember(scale) { mutableFloatStateOf(scale) }
    val isDefaultScale = kotlin.math.abs(sliderValue - 1.4f) < 0.05f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Radar,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        filled = true
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = strings.t(StringKey.Appearance.heroGlow),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.t(StringKey.Appearance.glowSheetSubtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Card(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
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
                                symbol = ZenithIcons.AspectRatio,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                                filled = true
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.t(StringKey.Appearance.baseGlowScale),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.t(StringKey.Appearance.baseGlowScaleDesc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (!isDefaultScale) {
                            Surface(
                                onClick = {
                                    sliderValue = 1.4f
                                    onScaleChange(1.4f)
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = strings.t(StringKey.Appearance.glassReset),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }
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
            }

            Spacer(modifier = Modifier.height(4.dp))

            SettingsToggle(
                title = strings.t(StringKey.Appearance.glowMotion),
                description = if (reduceMotionActive) {
                    strings.t(StringKey.Appearance.glowMotionPausedDesc)
                } else {
                    strings.t(StringKey.Appearance.glowMotionDesc)
                },
                checked = motionEnabled && !reduceMotionActive,
                onCheckedChange = { enabled ->
                    if (!reduceMotionActive) {
                        onMotionEnabledChange(enabled)
                    }
                },
                icon = ZenithIcons.Animation,
                enabled = !reduceMotionActive,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MotionSettingsBottomSheet(
    sharedTransitionsEnabled: Boolean,
    animationDurationScale: Float,
    systemReduceMotion: Boolean,
    onSharedTransitionsEnabledChange: (Boolean) -> Unit,
    onAnimationDurationScaleChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val effectiveReduceMotion = systemReduceMotion || !sharedTransitionsEnabled

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.Animation,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        filled = true
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = strings.t(StringKey.Appearance.motionTransitions),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.t(StringKey.Appearance.motionSheetSubtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            SettingsToggle(
                title = strings.t(StringKey.Appearance.reduceMotion),
                description = if (systemReduceMotion) {
                    strings.t(StringKey.Appearance.reduceMotionSystemDesc)
                } else {
                    strings.t(StringKey.Appearance.reduceMotionDesc)
                },
                checked = effectiveReduceMotion,
                onCheckedChange = { reduce ->
                    if (!systemReduceMotion) {
                        onSharedTransitionsEnabledChange(!reduce)
                    }
                },
                icon = ZenithIcons.Animation,
                enabled = !systemReduceMotion,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            AnimationDurationScaleSliderItem(
                scale = animationDurationScale,
                onScaleChange = onAnimationDurationScaleChange,
                enabled = !effectiveReduceMotion,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

private fun animationSpeedLabel(strings: AppStrings, scale: Float): String = when {
    scale <= 0.6f -> strings.t(StringKey.Appearance.speedFast)
    scale <= 0.85f -> strings.t(StringKey.Appearance.speedSnappy)
    scale <= 1.15f -> strings.t(StringKey.Appearance.speedDefault)
    scale <= 1.55f -> strings.t(StringKey.Appearance.speedRelaxed)
    else -> strings.t(StringKey.Appearance.speedSlow)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnimationDurationScaleSliderItem(
    scale: Float,
    onScaleChange: (Float) -> Unit,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val strings = LocalAppStrings.current
    var sliderValue by remember(scale) { mutableFloatStateOf(scale) }
    var previewStep by remember { mutableIntStateOf(0) }

    val cardAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "animSpeedCardAlpha"
    )

    LaunchedEffect(sliderValue, enabled) {
        if (!enabled) return@LaunchedEffect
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

    val speedLabel = animationSpeedLabel(strings, sliderValue)
    val presets = remember { listOf(0.5f, 0.75f, 1.0f, 1.5f, 2.0f) }
    val selectedPresetIndex = presets.indexOfFirst { kotlin.math.abs(it - sliderValue) < 0.05f }

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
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
                        symbol = ZenithIcons.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                        filled = enabled
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.t(StringKey.Appearance.animationSpeed),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.t(StringKey.Appearance.animationSpeedDesc),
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
                    contentDescription = strings.t(StringKey.Appearance.speedFast),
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
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                )
                ZenithIcon(
                    symbol = ZenithIcons.SlowMotionVideo,
                    contentDescription = strings.t(StringKey.Appearance.speedSlow),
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
                    if (enabled) {
                        val chosen = presets[index]
                        sliderValue = chosen
                        onScaleChange(chosen)
                    }
                },
                size = ZenithButtonSize.Small,
                isInsideContainer = true,
                isShowingCheck = false
            )
        }
    }
}
