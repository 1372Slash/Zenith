package com.etrisad.zenith.ui.screens.settings

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.settingsSubScreenContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.theme.LiquidGlassConfig
import com.etrisad.zenith.ui.theme.zenithLiquidGlass
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

@Composable
fun LiquidGlassCustomizerScreen(
    repository: UserPreferencesRepository,
    onBack: () -> Unit,
    innerPadding: PaddingValues,
    sharedOrigin: String? = null
) {
    val preferences by repository.userPreferencesFlow.collectAsState(initial = UserPreferences())
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var glassBlurSlider by remember(preferences.liquidGlassBlurDp) {
        mutableFloatStateOf(preferences.liquidGlassBlurDp)
    }
    var glassRefractionSlider by remember(preferences.liquidGlassRefraction) {
        mutableFloatStateOf(preferences.liquidGlassRefraction)
    }
    var glassVibranceSlider by remember(preferences.liquidGlassVibrance) {
        mutableFloatStateOf(preferences.liquidGlassVibrance)
    }

    val liveGlassConfig = LiquidGlassConfig(
        enabled = true,
        frostBlurDp = glassBlurSlider,
        refractionScale = glassRefractionSlider,
        vibrance = glassVibranceSlider,
        chromaticAberration = preferences.liquidGlassPrism
    )
    val glassEnabled = preferences.liquidGlassEnabled
    val showPrismControl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val sharedKey = remember(sharedOrigin) {
        settingsSubScreenContainerSharedKey("liquid_glass_customizer", sharedOrigin)
    }

    SharedScreenContainer(key = sharedKey) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .sharedSkipToLookaheadSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 32.dp
                )
        ) {
            PreferenceCategory(title = strings.t(StringKey.Appearance.glassPreviewSection))

            SettingsToggle(
                title = strings.t(StringKey.Appearance.liquidGlass),
                description = strings.t(StringKey.Appearance.liquidGlassDesc),
                checked = glassEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { repository.setLiquidGlassEnabled(enabled) }
                },
                icon = ZenithIcons.WaterDrop,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            LiquidGlassPreviewCard(
                config = liveGlassConfig,
                enabled = glassEnabled,
                onReset = {
                    glassBlurSlider = LiquidGlassConfig.DEFAULT_BLUR_DP
                    glassRefractionSlider = LiquidGlassConfig.DEFAULT_REFRACTION
                    glassVibranceSlider = LiquidGlassConfig.DEFAULT_VIBRANCE
                    scope.launch { repository.resetLiquidGlassDefaults() }
                },
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = strings.t(StringKey.Appearance.glassStyleSection))

            LiquidGlassSliderCard(
                title = strings.t(StringKey.Appearance.glassFrost),
                description = strings.t(StringKey.Appearance.glassFrostDesc),
                icon = ZenithIcons.Opacity,
                leadingIcon = ZenithIcons.Visibility,
                trailingIcon = ZenithIcons.Opacity,
                value = glassBlurSlider,
                valueRange = 0f..24f,
                valueLabel = if (glassBlurSlider < 0.5f) {
                    strings.t(StringKey.Appearance.glassClear)
                } else {
                    "${glassBlurSlider.toInt()} dp"
                },
                enabled = glassEnabled,
                onValueChange = { glassBlurSlider = it },
                onValueChangeFinished = {
                    scope.launch { repository.setLiquidGlassBlurDp(glassBlurSlider) }
                },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            LiquidGlassSliderCard(
                title = strings.t(StringKey.Appearance.lensBend),
                description = strings.t(StringKey.Appearance.lensBendDesc),
                icon = ZenithIcons.AspectRatio,
                leadingIcon = ZenithIcons.ZoomOut,
                trailingIcon = ZenithIcons.ZoomIn,
                value = glassRefractionSlider,
                valueRange = 0f..2.0f,
                valueLabel = if (glassRefractionSlider < 0.05f) {
                    strings.t(StringKey.Appearance.glassOff)
                } else {
                    String.format(java.util.Locale.US, "%.1fx", glassRefractionSlider)
                },
                enabled = glassEnabled,
                onValueChange = { glassRefractionSlider = it },
                onValueChangeFinished = {
                    scope.launch { repository.setLiquidGlassRefraction(glassRefractionSlider) }
                },
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            LiquidGlassSliderCard(
                title = strings.t(StringKey.Appearance.colorPop),
                description = strings.t(StringKey.Appearance.colorPopDesc),
                icon = ZenithIcons.Contrast,
                leadingIcon = ZenithIcons.Contrast,
                trailingIcon = ZenithIcons.AutoAwesome,
                value = glassVibranceSlider,
                valueRange = 0.8f..2.0f,
                valueLabel = String.format(java.util.Locale.US, "%.1fx", glassVibranceSlider),
                enabled = glassEnabled,
                onValueChange = { glassVibranceSlider = it },
                onValueChangeFinished = {
                    scope.launch { repository.setLiquidGlassVibrance(glassVibranceSlider) }
                },
                shape = if (showPrismControl) {
                    RoundedCornerShape(8.dp)
                } else {
                    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                }
            )

            if (showPrismControl) {
                Spacer(modifier = Modifier.height(4.dp))
                SettingsToggle(
                    title = strings.t(StringKey.Appearance.rainbowEdge),
                    description = strings.t(StringKey.Appearance.rainbowEdgeDesc),
                    checked = preferences.liquidGlassPrism,
                    onCheckedChange = { prism ->
                        if (glassEnabled) {
                            scope.launch { repository.setLiquidGlassPrism(prism) }
                        }
                    },
                    icon = ZenithIcons.AutoAwesome,
                    enabled = glassEnabled,
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LiquidGlassPreviewCard(
    config: LiquidGlassConfig,
    enabled: Boolean,
    onReset: () -> Unit,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val strings = LocalAppStrings.current
    val stageBg = MaterialTheme.colorScheme.surface
    val previewBackdrop = rememberLayerBackdrop {
        drawRect(stageBg)
        drawContent()
    }
    val cardAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.55f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassPreviewAlpha"
    )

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
                        symbol = ZenithIcons.WaterDrop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                        filled = enabled
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.t(StringKey.Appearance.glassPreview),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.t(StringKey.Appearance.glassPreviewDesc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (enabled && !config.isDefault) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = onReset,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.RestartAlt,
                                contentDescription = strings.t(StringKey.Appearance.glassReset),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = strings.t(StringKey.Appearance.glassReset),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = stageBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(previewBackdrop)
                            .background(stageBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = 18.dp, y = (-8).dp)
                                .size(60.dp)
                                .clip(MaterialShapes.Sunny.toShape())
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .offset(x = (-12).dp, y = 14.dp)
                                .size(56.dp)
                                .clip(MaterialShapes.Cookie9Sided.toShape())
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .offset(x = (-22).dp, y = (-6).dp)
                                .size(60.dp)
                                .clip(MaterialShapes.Clover4Leaf.toShape())
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ZENITH",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            )
                            Text(
                                text = "GLASS",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .zenithLiquidGlass(
                                shape = { RoundedCornerShape(100) },
                                backdrop = previewBackdrop,
                                config = config,
                                enabled = enabled,
                                refractionHeight = 16.dp,
                                refractionAmount = 24.dp
                            )
                            .then(
                                if (!enabled) {
                                    Modifier.background(
                                        MaterialTheme.colorScheme.surfaceContainerHigh,
                                        RoundedCornerShape(100)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .height(50.dp)
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.WaterDrop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                            filled = enabled
                        )
                        Text(
                            text = strings.t(StringKey.Appearance.liquidGlass),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassSliderCard(
    title: String,
    description: String,
    icon: MaterialSymbol,
    leadingIcon: MaterialSymbol,
    trailingIcon: MaterialSymbol,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val cardAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassSliderAlpha"
    )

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
                        symbol = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                        filled = enabled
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
                    text = valueLabel,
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
                    symbol = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Slider(
                    value = value,
                    onValueChange = onValueChange,
                    onValueChangeFinished = onValueChangeFinished,
                    valueRange = valueRange,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                )
                ZenithIcon(
                    symbol = trailingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
