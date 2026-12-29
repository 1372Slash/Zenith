package com.etrisad.zenith.ui.screens.settings

import android.app.WallpaperManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlinx.coroutines.launch

private const val DEFAULT_HUD_SIZE = 100
private const val DEFAULT_HUD_OPACITY = 90

@Composable
fun HudAppearanceScreen(
    repository: UserPreferencesRepository,
    onBack: () -> Unit,
    innerPadding: PaddingValues,
    sharedOrigin: String? = null
) {
    val preferences by repository.userPreferencesFlow.collectAsState(initial = UserPreferences())
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var localSize by remember(preferences.sessionUsageOverlaySize) {
        mutableFloatStateOf(preferences.sessionUsageOverlaySize.toFloat())
    }
    var localOpacity by remember(preferences.sessionUsageOverlayOpacity) {
        mutableFloatStateOf(preferences.sessionUsageOverlayOpacity.toFloat())
    }

    val hudEnabled = preferences.sessionUsageOverlayEnabled
    val isDefault = localSize.toInt() == DEFAULT_HUD_SIZE && localOpacity.toInt() == DEFAULT_HUD_OPACITY

    val sharedKey = remember(sharedOrigin) {
        settingsSubScreenContainerSharedKey("hud_appearance", sharedOrigin)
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
                title = strings.t(StringKey.Features.sessionOverlay),
                description = strings.t(StringKey.Features.sessionOverlayDesc),
                checked = hudEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { repository.setSessionUsageOverlayEnabled(enabled) }
                },
                icon = ZenithIcons.Timer,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            HudPreviewCard(
                sizePercent = localSize,
                opacityPercent = localOpacity,
                enabled = hudEnabled,
                isDefault = isDefault,
                onReset = {
                    localSize = DEFAULT_HUD_SIZE.toFloat()
                    localOpacity = DEFAULT_HUD_OPACITY.toFloat()
                    scope.launch {
                        repository.setSessionUsageOverlaySize(DEFAULT_HUD_SIZE)
                        repository.setSessionUsageOverlayOpacity(DEFAULT_HUD_OPACITY)
                    }
                },
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = strings.t(StringKey.Appearance.glassStyleSection))

            HudSliderCard(
                title = strings.t(StringKey.Features.hudSize),
                description = strings.t(StringKey.Features.hudSizeDesc),
                icon = ZenithIcons.PhotoSizeSelectLarge,
                leadingIcon = ZenithIcons.PhotoSizeSelectSmall,
                trailingIcon = ZenithIcons.PhotoSizeSelectLarge,
                value = localSize,
                valueRange = 50f..200f,
                valueLabel = "${localSize.toInt()}%",
                enabled = hudEnabled,
                onValueChange = { localSize = it },
                onValueChangeFinished = {
                    scope.launch { repository.setSessionUsageOverlaySize(localSize.toInt()) }
                },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            HudSliderCard(
                title = strings.t(StringKey.Features.hudOpacity),
                description = strings.t(StringKey.Features.hudOpacityDesc),
                icon = ZenithIcons.Opacity,
                leadingIcon = ZenithIcons.Opacity,
                trailingIcon = ZenithIcons.Contrast,
                value = localOpacity,
                valueRange = 20f..100f,
                valueLabel = "${localOpacity.toInt()}%",
                enabled = hudEnabled,
                onValueChange = { localOpacity = it },
                onValueChangeFinished = {
                    scope.launch { repository.setSessionUsageOverlayOpacity(localOpacity.toInt()) }
                },
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HudPreviewCard(
    sizePercent: Float,
    opacityPercent: Float,
    enabled: Boolean,
    isDefault: Boolean,
    onReset: () -> Unit,
    shape: Shape
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val wallpaperDrawable = remember {
        try {
            WallpaperManager.getInstance(context).drawable
        } catch (_: Exception) {
            null
        }
    }
    val cardAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.55f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hudPreviewAlpha"
    )
    val animatedScale by animateFloatAsState(
        targetValue = sizePercent / 100f,
        label = "hudPreviewScale"
    )
    val animatedOpacity by animateFloatAsState(
        targetValue = opacityPercent / 100f,
        label = "hudPreviewOpacity"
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
                        symbol = ZenithIcons.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                        filled = enabled
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.t(StringKey.Features.hudPreview),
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
                if (enabled && !isDefault) {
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (wallpaperDrawable != null) {
                    Image(
                        painter = rememberDrawablePainter(wallpaperDrawable),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.2f))
                    )
                }

                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .graphicsLayer {
                            scaleX = animatedScale
                            scaleY = animatedScale
                            alpha = animatedOpacity
                        }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(
                        progress = { 0.75f },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        stroke = Stroke(width = 6.dp.value),
                        trackStroke = Stroke(width = 6.dp.value),
                        wavelength = 20.dp,
                        waveSpeed = 0.dp
                    )
                    Text(
                        text = "15m",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun HudSliderCard(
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
    shape: Shape
) {
    val cardAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hudSliderAlpha"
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
