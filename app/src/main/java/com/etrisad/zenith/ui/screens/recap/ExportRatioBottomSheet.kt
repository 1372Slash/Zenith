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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExportRatioBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    onExport: (isYouTubeMusicRatio: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var isYouTubeMusic by remember { mutableStateOf(true) }
    val cs = MaterialTheme.colorScheme

    val animateDismiss = { onComplete: () -> Unit ->
        scope.launch {
            runCatching { sheetState.hide() }
            onComplete()
        }
    }

    val previewWidth by animateDpAsState(
        targetValue = if (isYouTubeMusic) 110.dp else 126.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "previewWidth"
    )
    val previewHeight by animateDpAsState(
        targetValue = if (isYouTubeMusic) 195.dp else 172.dp,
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
                    .background(previewBgColor),
                contentAlignment = Alignment.Center
            ) {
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

            Spacer(Modifier.height(20.dp))

            ZenithButton(
                text = "Export & Share",
                onClick = {
                    val ratioChoice = isYouTubeMusic
                    animateDismiss { onExport(ratioChoice) }
                },
                type = ZenithButtonType.Filled,
                size = ZenithButtonSize.Large,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
