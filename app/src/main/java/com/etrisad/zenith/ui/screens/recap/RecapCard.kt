package com.etrisad.zenith.ui.screens.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.etrisad.zenith.data.model.recap.RecapRange
import com.etrisad.zenith.data.model.recap.RecapStats
import com.etrisad.zenith.ui.screens.profile.AVATAR_BORDERS
import com.etrisad.zenith.ui.screens.profile.PROFILE_SHAPES
import com.etrisad.zenith.ui.screens.profile.avatarRing
import com.etrisad.zenith.ui.screens.profile.resolveShape
import java.io.File

internal const val RecapCardAspect = 1.586f

@Composable
internal fun RecapCard(
    username: String,
    periodLabel: String,
    stats: RecapStats?,
    time: RecapTime,
    modifier: Modifier = Modifier,
    avatarUri: String = "",
    bannerUri: String = "",
    profileShapeId: String = "circle",
    avatarBorderId: String = "",
    isInProgress: Boolean = false
) {
    val name = username.trim().ifEmpty { "You" }
    val cs = MaterialTheme.colorScheme

    val equippedDef = remember(profileShapeId) {
        PROFILE_SHAPES.find { it.id == profileShapeId } ?: PROFILE_SHAPES.first()
    }
    val profileShape: Shape = equippedDef.resolveShape()
    val avatarBorder = remember(avatarBorderId) {
        AVATAR_BORDERS.find { it.id == avatarBorderId }
    }
    val cardShape: Shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(RecapCardAspect)
            .graphicsLayer { alpha = if (isInProgress) 0.55f else 1f }
            .clip(cardShape)
            .background(cs.surfaceContainerHigh)
    ) {

        if (bannerUri.isNotBlank()) {
            val bannerFile = remember(bannerUri) { File(bannerUri) }
            if (bannerFile.exists()) {
                AsyncImage(
                    model = bannerFile,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cardShape)
                        .drawWithCache {
                            onDrawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            cs.surfaceContainerHigh,
                                            cs.surfaceContainerHigh.copy(alpha = 0.96f),
                                            cs.surfaceContainerHigh.copy(alpha = 0.65f),
                                            cs.surfaceContainerHigh.copy(alpha = 0.2f),
                                            Color.Transparent
                                        ),
                                        startX = 0f,
                                        endX = size.width * 0.88f
                                    )
                                )
                            }
                        }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            val monthTitle = remember(periodLabel, stats) {
                val label = stats?.range?.label ?: periodLabel
                label.split(" ").firstOrNull() ?: label
            }
            AnimatedContent(
                targetState = monthTitle,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(300)) + slideInVertically { it / 2 })
                        .togetherWith(fadeOut(animationSpec = tween(300)) + slideOutVertically { -it / 2 })
                },
                label = "RecapCardMonthAnimation",
                modifier = Modifier.align(Alignment.TopEnd)
            ) { targetMonth ->
                Text(
                    text = targetMonth,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.72f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .then(
                            if (avatarBorder != null) {
                                Modifier
                                    .avatarRing(
                                        border = avatarBorder,
                                        width = 3.dp,
                                        fallback = SolidColor(cs.primary.copy(alpha = 0.3f)),
                                        animate = true,
                                        shape = profileShape
                                    )
                                    .padding(3.dp)
                            } else {
                                Modifier
                            }
                        )
                        .clip(profileShape)
                        .background(cs.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    val avatarFile = remember(avatarUri) { if (avatarUri.isNotBlank()) File(avatarUri) else null }
                    if (avatarFile != null && avatarFile.exists()) {
                        AsyncImage(
                            model = avatarFile,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = name.firstOrNull()?.uppercase() ?: "Z",
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                            color = cs.onPrimaryContainer
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val periodSubtitle = if (isInProgress) {
                    "This month is still in progress, keep going"
                } else {
                    stats?.range?.let { r ->
                        if (r.kind == RecapRange.Kind.Month) {
                            "${r.label} Recap"
                        } else {
                            "${r.label} Focus Year"
                        }
                    } ?: periodLabel
                }
                Text(
                    text = periodSubtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
