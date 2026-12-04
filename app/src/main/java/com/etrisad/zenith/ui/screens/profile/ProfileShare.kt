package com.etrisad.zenith.ui.screens.profile

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlin.math.sqrt
import com.etrisad.zenith.R
import com.etrisad.zenith.ui.components.renderComposableImage
import com.etrisad.zenith.ui.components.sharePng
import com.etrisad.zenith.ui.screens.recap.RecapIcon
import com.etrisad.zenith.ui.screens.recap.ShareDecor
import com.etrisad.zenith.ui.screens.recap.ShareDecorLayer
import com.etrisad.zenith.ui.screens.recap.ShareHeatmapDay
import com.etrisad.zenith.ui.screens.recap.ShareYearHeatmap
import com.etrisad.zenith.ui.screens.recap.formatHoursMinutes
import com.etrisad.zenith.ui.screens.recap.loadTrailingYearHeatmap
import com.etrisad.zenith.ui.screens.recap.recapShapeOf
import java.io.File

internal const val ProfileShareWidthDp = 600f
internal const val ProfileShareWidthPx = 1200
internal const val ProfileShareStoryHeightDp = ProfileShareWidthDp * (16f / 9f)
internal const val ProfileShareClassicHeightDp = ProfileShareWidthDp * (1290f / 600f)
internal const val ProfileShareStoryContentScale = 0.8f
private const val ProfileShareStoryUiBoost = 1.15f
private const val ProfileShareContentTopDp = 234f
private const val ProfileShareSunScale = 1.45f
private const val ProfileShareSunValleyRatio = 0.4f
private const val ProfileShareHeroContentRise = 0.64f
private const val ProfileShareHeroContentGapDp = 18f
private const val ProfileShareHeroContentLiftDp = 26f

internal suspend fun shareProfileImage(
    context: Context,
    colors: ColorScheme,
    typography: Typography,
    shapes: Shapes,
    userName: String,
    userTitle: String,
    userBio: String,
    level: Int,
    xpTotal: Long,
    streakBest: Int,
    topApps: List<LifetimeApp>,
    achievements: List<AchievementState>,
    avatarUri: String,
    bannerUri: String,
    profileShapeId: String,
    avatarBorderId: String,
    heroShapeId: String,
    showBackgroundShape: Boolean = true,
    showDecorShapes: Boolean = true,
    isYouTubeMusicRatio: Boolean = true
): Boolean {
    val story = isYouTubeMusicRatio
    val heightDp = if (story) ProfileShareStoryHeightDp else ProfileShareClassicHeightDp
    val heightPx = (ProfileShareWidthPx * heightDp / ProfileShareWidthDp).toInt()
    val heatmap = loadTrailingYearHeatmap(context)
    val contentScale = if (story) ProfileShareStoryContentScale else 1f
    val cardTypography = if (story) typography.shareStory() else typography.shareClassic()
    val bitmap = renderComposableImage(
        context = context,
        widthPx = ProfileShareWidthPx,
        heightPx = heightPx,
        settleFrames = 20,
        settleMillis = 64L
    ) {
        MaterialTheme(colorScheme = colors, typography = cardTypography, shapes = shapes) {
            CompositionLocalProvider(
                LocalDensity provides Density(ProfileShareWidthPx / ProfileShareWidthDp, fontScale = 1f)
            ) {
                ProfileShareCard(
                    userName = userName,
                    userTitle = userTitle,
                    userBio = userBio,
                    level = level,
                    xpTotal = xpTotal,
                    streakBest = streakBest,
                    topApps = topApps,
                    achievements = achievements,
                    heatmap = heatmap,
                    avatarUri = avatarUri,
                    bannerUri = bannerUri,
                    profileShapeId = profileShapeId,
                    avatarBorderId = avatarBorderId,
                    heroShapeId = heroShapeId,
                    showBackgroundShape = showBackgroundShape,
                    showDecorShapes = showDecorShapes,
                    contentScale = contentScale,
                    bannerTintAlpha = if (story) 0.45f else 0.4f
                )
            }
        }
    }
    val caption = buildString {
        append(userName)
        if (userTitle.isNotBlank()) append(" ($userTitle)")
        append(" - Zenith Level $level (${formatXp(xpTotal)} XP), best streak $streakBest days")
    }
    return sharePng(
        context = context,
        bitmap = bitmap,
        fileName = "zenith-profile.png",
        caption = caption,
        chooserTitle = "Share your profile"
    )
}

@Composable
internal fun ProfileShareCard(
    userName: String,
    userTitle: String,
    userBio: String,
    level: Int,
    xpTotal: Long,
    streakBest: Int,
    topApps: List<LifetimeApp>,
    achievements: List<AchievementState>,
    heatmap: List<ShareHeatmapDay>,
    avatarUri: String,
    bannerUri: String,
    profileShapeId: String,
    avatarBorderId: String,
    heroShapeId: String,
    showBackgroundShape: Boolean,
    showDecorShapes: Boolean,
    contentScale: Float,
    bannerTintAlpha: Float
) {
    val cs = MaterialTheme.colorScheme
    val name = userName.trim().ifBlank { "User" }
    val unlocked = achievements.count { it.earnedTier != null }
    val equippedShape = remember(profileShapeId, level) {
        PROFILE_SHAPES.find { it.id == profileShapeId }
            ?.takeIf { it.requiredLevel <= level } ?: PROFILE_SHAPES.first()
    }
    val profileShape = equippedShape.resolveShape()
    val avatarBorder = remember(avatarBorderId) {
        AVATAR_BORDERS.find { it.id == avatarBorderId }
    }
    val heroShape = remember(heroShapeId, level) {
        HERO_SHAPES.find { it.id == heroShapeId }
            ?.takeIf { it.requiredLevel <= level } ?: HERO_SHAPES.first()
    }.resolveShape()
    val apps = topApps.take(3)
    val achievementCards = remember(achievements) {
        val earned = achievements.filter { it.earnedTier != null }
        if (earned.isEmpty()) {
            achievements.take(3)
        } else {
            val highest = earned.maxByOrNull { it.earnedTier?.value ?: 0 }
            val remaining = earned.filter { it != highest }
                .sortedByDescending { it.earnedLevel }
                .take(2)
            val selected = mutableListOf<AchievementState>()
            if (highest != null) selected.add(highest)
            selected.addAll(remaining)
            if (selected.size < 3) {
                val others = achievements.filter { it !in selected }.take(3 - selected.size)
                selected.addAll(others)
            }
            selected.take(3)
        }
    }
    val decorSeed = remember { System.nanoTime() }
    val baseDensity = LocalDensity.current
    val ui = if (contentScale < 1f) ProfileShareStoryUiBoost else 1f

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .clipToBounds()
    ) {
        val sunSize = maxWidth * ProfileShareSunScale
        val contentTop = (ProfileShareContentTopDp * contentScale).dp
        val valleyRadius = sunSize * ProfileShareSunValleyRatio
        val contentHalfWidth = maxWidth / 2f - 32.dp
        val arcDrop = sqrt(
            (valleyRadius.value * valleyRadius.value -
                contentHalfWidth.value * contentHalfWidth.value).coerceAtLeast(0f)
        ).dp
        val heroDrop = (sunSize / 2f - arcDrop + ProfileShareHeroContentGapDp.dp) *
            ProfileShareHeroContentRise
        val sunTop = (contentTop + ProfileShareHeroContentLiftDp.dp - heroDrop)
            .coerceAtLeast(0.dp)
        val bannerHeight = sunTop + sunSize / 2f
        val contentWidth = (maxWidth.value / contentScale).dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(bannerHeight)
                .background(cs.primaryContainer.copy(alpha = bannerTintAlpha))
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                cs.background.copy(alpha = 0.55f),
                                cs.background
                            ),
                            startY = size.height * 0.35f,
                            endY = size.height
                        )
                    )
                }
        ) {
            val bannerFile = remember(bannerUri) {
                if (bannerUri.isNotBlank()) File(bannerUri) else null
            }
            if (bannerFile != null && bannerFile.exists()) {
                AsyncImage(
                    model = bannerFile,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Optional: the background shape behind the avatar and the low opacity decorative
        // shapes can each be turned off independently.
        if (showBackgroundShape) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = sunTop)
                    .requiredSize(sunSize)
                    .background(cs.background, heroShape)
            )
        }

        if (showDecorShapes) {
            ShareDecor(
                layer = ShareDecorLayer.Background,
                seed = decorSeed,
                edgeOnly = true,
                modifier = Modifier.fillMaxSize()
            )
            ShareDecor(
                layer = ShareDecorLayer.Midground,
                seed = decorSeed,
                edgeOnly = true,
                modifier = Modifier.fillMaxSize()
            )
        }

        CompositionLocalProvider(
            LocalDensity provides Density(baseDensity.density * contentScale, fontScale = 1f)
        ) {
            Column(
                modifier = Modifier
                    .width(contentWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 32.dp)
                    .padding(top = ProfileShareContentTopDp.dp, bottom = 27.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size((132f * ui).dp)
                        .then(
                            if (avatarBorder != null) {
                                Modifier
                                    .avatarRing(
                                        border = avatarBorder,
                                        width = 6.dp,
                                        fallback = SolidColor(cs.primary.copy(alpha = 0.35f)),
                                        animate = false,
                                        shape = profileShape
                                    )
                                    .padding(6.dp)
                            } else {
                                Modifier
                                    .border(
                                        3.dp,
                                        SolidColor(cs.primary.copy(alpha = 0.35f)),
                                        profileShape
                                    )
                                    .padding(3.dp)
                            }
                        )
                        .clip(profileShape)
                        .background(cs.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    val avatarFile = remember(avatarUri) {
                        if (avatarUri.isNotBlank()) File(avatarUri) else null
                    }
                    if (avatarFile != null && avatarFile.exists()) {
                        AsyncImage(
                            model = avatarFile,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = cs.onTertiaryContainer,
                            modifier = Modifier.size((60f * ui).dp)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (userTitle.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = userTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (userBio.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = userBio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.weight(16f))
                Row(
                    modifier = Modifier.fillMaxWidth().weight(105f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShareStatCard(
                        label = "Level",
                        value = "$level",
                        shape = statCardShape(0, 3),
                        modifier = Modifier.weight(1f)
                    )
                    ShareStatCard(
                        label = "Total XP",
                        value = formatXp(xpTotal),
                        shape = statCardShape(1, 3),
                        modifier = Modifier.weight(1f)
                    )
                    ShareStatCard(
                        label = "Best streak",
                        value = "$streakBest d",
                        shape = statCardShape(2, 3),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.weight(16f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Achievements",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$unlocked of ${achievements.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                }
                Spacer(Modifier.weight(16f))
                Row(
                    modifier = Modifier.fillMaxWidth().weight(156f * ui),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    achievementCards.forEachIndexed { index, achievement ->
                        ShareAchievementCard(
                            achievement = achievement,
                            shape = statCardShape(index, achievementCards.size),
                            ui = ui,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.weight(16f))
                Text(
                    text = "Most used apps",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.weight(16f))
                Column(
                    modifier = Modifier.fillMaxWidth().weight(appsWeight(apps.size)),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    apps.forEachIndexed { index, app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(stackedCardShape(index, apps.size))
                                .background(cs.surfaceContainerLow)
                                .padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RecapIcon(
                                pkg = app.packageName,
                                shape = recapShapeOf(app.packageName),
                                modifier = Modifier.size((36f * ui).dp)
                            )
                            Spacer(Modifier.width((14f * ui).dp))
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatHoursMinutes(app.totalMillis),
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                    if (apps.isEmpty()) {
                        Text(
                            text = "No app history yet",
                            style = MaterialTheme.typography.bodyLarge,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.weight(16f))
                ShareYearHeatmap(
                    days = heatmap,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 109.dp),
                    cellMax = 24.dp
                )
                Spacer(Modifier.weight(16f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_zenith),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(cs.onSurfaceVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.size((18f * ui).dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Zenith",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = cs.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareStatCard(
    label: String,
    value: String,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShareAchievementCard(
    achievement: AchievementState,
    shape: Shape,
    ui: Float = 1f,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val earned = achievement.earnedTier != null
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(
                if (earned) cs.secondaryContainer.copy(alpha = 0.65f) else cs.surfaceContainerLow
            )
            .padding(horizontal = 12.dp, vertical = (16f * ui).dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size((48f * ui).dp)
                .clip(CircleShape)
                .background(
                    if (earned) cs.primary.copy(alpha = 0.18f)
                    else cs.surfaceVariant.copy(alpha = 0.5f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = achievement.def.icon,
                contentDescription = null,
                tint = if (earned) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size((26f * ui).dp)
            )
        }
        Spacer(Modifier.height((8f * ui).dp))
        Text(
            text = if (earned) tierDisplayName(achievement.def, achievement.earnedLevel)
            else achievement.def.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = if (earned) cs.tertiary else cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height((10f * ui).dp))
        if (earned) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tierIconsForLevel(achievement.earnedLevel).take(4).forEach { icon ->
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = cs.tertiary,
                        modifier = Modifier.size((16f * ui).dp)
                    )
                }
            }
        } else {
            Text(
                text = "${(achievement.progressFraction * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant
            )
        }
    }
}

private fun appsWeight(count: Int): Float =
    if (count == 0) 30f else 70f * count + 6f * (count - 1)

private fun Typography.shareStory(): Typography {
    val base = shareClassic()
    val k = ProfileShareStoryUiBoost
    return base.copy(
        displaySmall = base.displaySmall.copy(
            fontSize = base.displaySmall.fontSize * k,
            lineHeight = base.displaySmall.lineHeight * k
        ),
        titleLarge = base.titleLarge.copy(
            fontSize = base.titleLarge.fontSize * k,
            lineHeight = base.titleLarge.lineHeight * k
        ),
        titleSmall = base.titleSmall.copy(
            fontSize = base.titleSmall.fontSize * k,
            lineHeight = base.titleSmall.lineHeight * k
        ),
        bodyLarge = base.bodyLarge.copy(
            fontSize = base.bodyLarge.fontSize * k,
            lineHeight = base.bodyLarge.lineHeight * k
        ),
        bodyMedium = base.bodyMedium.copy(
            fontSize = base.bodyMedium.fontSize * k,
            lineHeight = base.bodyMedium.lineHeight * k
        )
    )
}

private fun Typography.shareClassic(): Typography = copy(
    displaySmall = displaySmall.copy(fontSize = 38.sp, lineHeight = 46.sp),
    titleLarge = titleLarge.copy(fontSize = 26.sp, lineHeight = 32.sp),
    titleSmall = titleSmall.copy(fontSize = 16.sp, lineHeight = 21.sp),
    bodyLarge = bodyLarge.copy(fontSize = 22.sp, lineHeight = 27.sp),
    bodyMedium = bodyMedium.copy(fontSize = 18.sp, lineHeight = 24.sp)
)

private fun stackedCardShape(index: Int, count: Int): Shape {
    if (count <= 1) return RoundedCornerShape(24.dp)
    val start = 24.dp
    val join = 8.dp
    return when {
        index == 0 -> RoundedCornerShape(
            topStart = start, topEnd = start, bottomStart = join, bottomEnd = join
        )
        index == count - 1 -> RoundedCornerShape(
            topStart = join, topEnd = join, bottomStart = start, bottomEnd = start
        )
        else -> RoundedCornerShape(join)
    }
}

private fun statCardShape(index: Int, count: Int): Shape {
    if (count <= 1) return RoundedCornerShape(24.dp)
    val start = 24.dp
    return when {
        index == 0 -> RoundedCornerShape(
            topStart = start, topEnd = 8.dp, bottomStart = start, bottomEnd = 8.dp
        )
        index == count - 1 -> RoundedCornerShape(
            topStart = 8.dp, topEnd = start, bottomStart = 8.dp, bottomEnd = start
        )
        else -> RoundedCornerShape(8.dp)
    }
}
