package com.etrisad.zenith.ui.screens.recap

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.components.focus.CardGroup
import com.etrisad.zenith.ui.components.focus.SettingsToggle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExportRatioBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    hasBanner: Boolean = false,
    hasBackgroundShape: Boolean = false,
    cardWidthDp: Float = 400f,
    preview: @Composable ((isYouTubeMusic: Boolean, showBackgroundShape: Boolean, showDecorShapes: Boolean, useBannerColors: Boolean) -> Unit)? = null,
    onExport: (ExportOptions) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var isYouTubeMusic by remember { mutableStateOf(true) }
    var showBackgroundShape by remember { mutableStateOf(true) }
    var showDecorShapes by remember { mutableStateOf(true) }
    var useBannerColors by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    val animateDismiss = { onComplete: () -> Unit ->
        scope.launch {
            runCatching { sheetState.hide() }
            onComplete()
        }
    }

    val previewWidth by animateDpAsState(
        targetValue = if (isYouTubeMusic) 108.dp else 100.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "previewWidth"
    )
    val previewHeight by animateDpAsState(
        targetValue = if (isYouTubeMusic) 192.dp else 215.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "previewHeight"
    )
    val previewBgColor by animateColorAsState(
        targetValue = if (isYouTubeMusic) cs.primaryContainer.copy(alpha = 0.35f) else cs.tertiaryContainer.copy(alpha = 0.35f),
        label = "previewBgColor"
    )

    ModalBottomSheet(
        onDismissRequest = { animateDismiss(onDismiss) },
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = cs.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Choose canvas export format ratio",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .width(previewWidth)
                    .height(previewHeight)
                    .clip(RoundedCornerShape(18.dp))
                    .background(previewBgColor)
                    .clipToBounds(),
                contentAlignment = Alignment.Center
            ) {
                if (preview != null) {
                    preview(isYouTubeMusic, showBackgroundShape, showDecorShapes, useBannerColors)
                } else {
                    AnimatedContent(
                        targetState = isYouTubeMusic,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "previewContent"
                    ) { targetIsYt ->
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (targetIsYt) "9:16 Story\n(750 × 1333)" else "Classic Long\n(600 × 1290)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = cs.onSurface,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            ZenithGroupedButton(size = ZenithButtonSize.Large) {
                ZenithButtonWeighted(
                    onClick = { isYouTubeMusic = true },
                    text = "9:16 (750 × 1333)",
                    type = if (isYouTubeMusic) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                    selected = isYouTubeMusic,
                    size = ZenithButtonSize.Large,
                    isFirst = true,
                    contentScaleEnabled = false
                )
                ZenithButtonWeighted(
                    onClick = { isYouTubeMusic = false },
                    text = "Classic (600 × 1290)",
                    type = if (!isYouTubeMusic) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                    selected = !isYouTubeMusic,
                    size = ZenithButtonSize.Large,
                    isLast = true,
                    contentScaleEnabled = false
                )
            }

            Spacer(Modifier.height(16.dp))

            val topShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            val middleShape = RoundedCornerShape(8.dp)
            val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 16.dp, bottomEnd = 16.dp)

            data class ToggleItem(
                val title: String,
                val description: String,
                val icon: androidx.compose.ui.graphics.vector.ImageVector,
                val checked: Boolean,
                val onChange: (Boolean) -> Unit
            )

            val toggleItems = buildList {
                if (hasBackgroundShape) add(
                    ToggleItem(
                        title = "Background shapes",
                        description = "Draw the Material shape behind the avatar",
                        icon = Icons.Outlined.Layers,
                        checked = showBackgroundShape,
                        onChange = { v -> showBackgroundShape = v }
                    )
                )
                add(
                    ToggleItem(
                        title = "Shape decor",
                        description = "Draw the low opacity shapes scattered in the background",
                        icon = Icons.Outlined.AutoAwesome,
                        checked = showDecorShapes,
                        onChange = { v -> showDecorShapes = v }
                    )
                )
                if (hasBanner) add(
                    ToggleItem(
                        title = "Banner colors",
                        description = "Tint the card with your banner's palette",
                        icon = Icons.Outlined.Palette,
                        checked = useBannerColors,
                        onChange = { v -> useBannerColors = v }
                    )
                )
            }

            toggleItems.forEachIndexed { index, item ->
                val shape = when {
                    toggleItems.size == 1 -> RoundedCornerShape(16.dp)
                    index == 0 -> topShape
                    index == toggleItems.lastIndex -> bottomShape
                    else -> middleShape
                }
                CardGroup(shape = shape, containerColor = cs.surfaceContainerHigh) {
                    SettingsToggle(
                        title = item.title,
                        description = item.description,
                        checked = item.checked,
                        onCheckedChange = item.onChange,
                        icon = item.icon,
                        shape = shape
                    )
                }
                if (index < toggleItems.lastIndex) {
                    Spacer(Modifier.height(4.dp))
                }
            }

            Spacer(Modifier.height(20.dp))

            ZenithButton(
                text = "Export & Share",
                onClick = {
                    val options = ExportOptions(
                        isYouTubeMusicRatio = isYouTubeMusic,
                        showBackgroundShape = showBackgroundShape,
                        showDecorShapes = showDecorShapes,
                        useBannerColors = hasBanner && useBannerColors
                    )
                    animateDismiss { onExport(options) }
                },
                type = ZenithButtonType.Filled,
                size = ZenithButtonSize.Large,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

