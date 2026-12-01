package com.etrisad.zenith.ui.screens.profile

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import kotlin.math.sqrt
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import coil.compose.AsyncImage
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

private const val ProfileShareWidthDp = 400f
private const val ProfileShareWidthPx = 1200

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
    isYouTubeMusicRatio: Boolean = true
): Boolean {
    return if (isYouTubeMusicRatio) {
        shareProfileImageClassic(
            context = context,
            colors = colors,
            typography = typography,
            shapes = shapes,
            userName = userName,
            userTitle = userTitle,
            userBio = userBio,
            level = level,
            xpTotal = xpTotal,
            streakBest = streakBest,
            topApps = topApps,
            achievements = achievements,
            avatarUri = avatarUri,
            bannerUri = bannerUri,
            profileShapeId = profileShapeId,
            avatarBorderId = avatarBorderId,
            heroShapeId = heroShapeId
        )
    } else {
        shareProfileImage916(
            context = context,
            colors = colors,
            typography = typography,
            shapes = shapes,
            userName = userName,
            userTitle = userTitle,
            userBio = userBio,
            level = level,
            xpTotal = xpTotal,
            streakBest = streakBest,
            topApps = topApps,
            achievements = achievements,
            avatarUri = avatarUri,
            bannerUri = bannerUri,
            profileShapeId = profileShapeId,
            avatarBorderId = avatarBorderId,
            heroShapeId = heroShapeId
        )
    }
}

internal suspend fun shareProfileImageClassic(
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
    heroShapeId: String
): Boolean {
    val heightDp = 711f
    val heightPx = (ProfileShareWidthPx * heightDp / ProfileShareWidthDp).toInt()
    val heatmap = loadTrailingYearHeatmap(context)
    val bitmap = renderComposableImage(
        context = context,
        widthPx = ProfileShareWidthPx,
        heightPx = heightPx,
        settleFrames = 20,
        settleMillis = 64L
    ) {
        MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes) {
            CompositionLocalProvider(
                LocalDensity provides Density(ProfileShareWidthPx / ProfileShareWidthDp, fontScale = 1f)
            ) {
                ProfileShareCardClassic(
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
                    heroShapeId = heroShapeId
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

internal suspend fun shareProfileImage916(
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
    heroShapeId: String
): Boolean {
    val heightDp = 860f
    val heightPx = (ProfileShareWidthPx * heightDp / ProfileShareWidthDp).toInt()
    val heatmap = loadTrailingYearHeatmap(context)
    val bitmap = renderComposableImage(
        context = context,
        widthPx = ProfileShareWidthPx,
        heightPx = heightPx,
        settleFrames = 20,
        settleMillis = 64L
    ) {
        MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes) {
            CompositionLocalProvider(
                LocalDensity provides Density(ProfileShareWidthPx / ProfileShareWidthDp, fontScale = 1f)
            ) {
                ProfileShareCard916(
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
                    heroShapeId = heroShapeId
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
private fun ProfileShareCardClassic(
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
    heroShapeId: String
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

    val avatarSize = 84.dp
    val avatarIconSize = 38.dp
    val sectionSpacer = 8.dp
    val appRowVertical = 10.dp
    val decorSeed = remember { System.nanoTime() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .clipToBounds()
    ) {
        val sunTop = 110.dp
        val sunSize = maxWidth * 1.45f
        val contentHalfWidth = (maxWidth / 2f) - 22.dp
        val valleyRadius = sunSize * 0.4f
        val arcDrop = sqrt(
            (valleyRadius.value * valleyRadius.value -
                contentHalfWidth.value * contentHalfWidth.value).coerceAtLeast(0f)
        )
        val contentTop =
            sunTop + (sunSize / 2f - arcDrop.dp + 12.dp) * 0.64f
        val bannerHeight = sunTop + sunSize / 2f

        ShareDecor(
            layer = ShareDecorLayer.Background,
            seed = decorSeed,
            edgeOnly = true,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(bannerHeight)
                .background(cs.primaryContainer.copy(alpha = 0.4f))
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

        ShareDecor(
            layer = ShareDecorLayer.Midground,
            seed = decorSeed,
            edgeOnly = true,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = sunTop)
                .requiredSize(sunSize)
                .background(cs.background, heroShape)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp)
                .padding(top = contentTop, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(avatarSize)
                    .then(
                        if (avatarBorder != null) {
                            Modifier
                                .avatarRing(
                                    border = avatarBorder,
                                    width = 4.dp,
                                    fallback = SolidColor(cs.primary.copy(alpha = 0.3f)),
                                    animate = false,
                                    shape = profileShape
                                )
                                .padding(4.dp)
                        } else {
                            Modifier
                                .border(
                                    2.dp,
                                    SolidColor(cs.primary.copy(alpha = 0.3f)),
                                    profileShape
                                )
                                .padding(2.dp)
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
                        modifier = Modifier.size(avatarIconSize)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (userTitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = userTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (userBio.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = userBio,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(sectionSpacer))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ShareStatCardClassic("Level", "$level", statCardShape(0, 3), Modifier.weight(1f))
                ShareStatCardClassic("Total XP", formatXp(xpTotal), statCardShape(1, 3), Modifier.weight(1f))
                ShareStatCardClassic("Best streak", "$streakBest d", statCardShape(2, 3), Modifier.weight(1f))
            }

            Spacer(Modifier.height(sectionSpacer))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Achievements",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$unlocked of ${achievements.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                achievementCards.forEachIndexed { index, achievement ->
                    ShareAchievementCardClassic(
                        achievement = achievement,
                        shape = statCardShape(index, achievementCards.size),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(sectionSpacer))
            Text(
                text = "Most used apps",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                apps.forEachIndexed { index, app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(stackedCardShape(index, apps.size))
                            .background(cs.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = appRowVertical),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RecapIcon(
                            pkg = app.packageName,
                            shape = recapShapeOf(app.packageName),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatHoursMinutes(app.totalMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                if (apps.isEmpty()) {
                    Text(
                        text = "No app history yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            ShareYearHeatmap(
                days = heatmap,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_zenith),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(cs.onSurfaceVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Zenith",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = cs.onSurfaceVariant.copy(alpha = 0.6f),
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ProfileShareCard916(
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
    heroShapeId: String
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

    val avatarSize = 96.dp
    val avatarIconSize = 44.dp
    val sectionSpacer = 14.dp
    val appRowVertical = 14.dp
    val decorSeed = remember { System.nanoTime() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .clipToBounds()
    ) {
        val sunTop = 130.dp
        val sunSize = maxWidth * 1.55f
        val contentHalfWidth = (maxWidth / 2f) - 24.dp
        val valleyRadius = sunSize * 0.4f
        val arcDrop = sqrt(
            (valleyRadius.value * valleyRadius.value -
                contentHalfWidth.value * contentHalfWidth.value).coerceAtLeast(0f)
        )
        val contentTop =
            sunTop + (sunSize / 2f - arcDrop.dp + 14.dp) * 0.64f
        val bannerHeight = sunTop + sunSize / 2f

        ShareDecor(
            layer = ShareDecorLayer.Background,
            seed = decorSeed,
            edgeOnly = true,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(bannerHeight)
                .background(cs.primaryContainer.copy(alpha = 0.45f))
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

        ShareDecor(
            layer = ShareDecorLayer.Midground,
            seed = decorSeed,
            edgeOnly = true,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = sunTop)
                .requiredSize(sunSize)
                .background(cs.background, heroShape)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(top = contentTop, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(avatarSize)
                    .then(
                        if (avatarBorder != null) {
                            Modifier
                                .avatarRing(
                                    border = avatarBorder,
                                    width = 5.dp,
                                    fallback = SolidColor(cs.primary.copy(alpha = 0.35f)),
                                    animate = false,
                                    shape = profileShape
                                )
                                .padding(5.dp)
                        } else {
                            Modifier
                                .border(
                                    2.5.dp,
                                    SolidColor(cs.primary.copy(alpha = 0.35f)),
                                    profileShape
                                )
                                .padding(2.5.dp)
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
                        modifier = Modifier.size(avatarIconSize)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (userTitle.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = userTitle,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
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

            Spacer(Modifier.height(sectionSpacer))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShareStatCard916("Level", "$level", statCardShape(0, 3), Modifier.weight(1f))
                ShareStatCard916("Total XP", formatXp(xpTotal), statCardShape(1, 3), Modifier.weight(1f))
                ShareStatCard916("Best streak", "$streakBest d", statCardShape(2, 3), Modifier.weight(1f))
            }

            Spacer(Modifier.height(sectionSpacer))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Achievements",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$unlocked of ${achievements.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                achievementCards.forEachIndexed { index, achievement ->
                    ShareAchievementCard916(
                        achievement = achievement,
                        shape = statCardShape(index, achievementCards.size),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(sectionSpacer))
            Text(
                text = "Most used apps",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                apps.forEachIndexed { index, app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(stackedCardShape(index, apps.size))
                            .background(cs.surfaceContainerLow)
                            .padding(horizontal = 14.dp, vertical = appRowVertical),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RecapIcon(
                            pkg = app.packageName,
                            shape = recapShapeOf(app.packageName),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatHoursMinutes(app.totalMillis),
                            style = MaterialTheme.typography.bodySmall,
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

            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cs.surfaceContainerLow.copy(alpha = 0.5f))
                    .padding(8.dp)
            ) {
                ShareYearHeatmap(
                    days = heatmap,
                    modifier = Modifier.fillMaxSize(),
                    cellMax = 32.dp
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_zenith),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(cs.onSurfaceVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.size(16.dp)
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
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ShareStatCardClassic(
    label: String,
    value: String,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .height(72.dp)
            .clip(shape)
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShareStatCard916(
    label: String,
    value: String,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .height(90.dp)
            .clip(shape)
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 12.dp),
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
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShareAchievementCardClassic(
    achievement: AchievementState,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val earned = achievement.earnedTier != null
    Column(
        modifier = modifier
            .height(102.dp)
            .clip(shape)
            .background(
                if (earned) cs.secondaryContainer.copy(alpha = 0.6f) else cs.surfaceContainerLow
            )
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(
                    if (earned) cs.primary.copy(alpha = 0.15f)
                    else cs.surfaceVariant.copy(alpha = 0.5f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = achievement.def.icon,
                contentDescription = null,
                tint = if (earned) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (earned) tierDisplayName(achievement.def, achievement.earnedLevel)
            else achievement.def.title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (earned) cs.tertiary else cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.weight(1f))
        if (earned) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                tierIconsForLevel(achievement.earnedLevel).take(4).forEach { icon ->
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = cs.tertiary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        } else {
            Text(
                text = "${(achievement.progressFraction * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ShareAchievementCard916(
    achievement: AchievementState,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val earned = achievement.earnedTier != null
    Column(
        modifier = modifier
            .height(126.dp)
            .clip(shape)
            .background(
                if (earned) cs.secondaryContainer.copy(alpha = 0.65f) else cs.surfaceContainerLow
            )
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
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
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (earned) tierDisplayName(achievement.def, achievement.earnedLevel)
            else achievement.def.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = if (earned) cs.tertiary else cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.weight(1f))
        if (earned) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                tierIconsForLevel(achievement.earnedLevel).take(4).forEach { icon ->
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = cs.tertiary,
                        modifier = Modifier.size(14.dp)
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
