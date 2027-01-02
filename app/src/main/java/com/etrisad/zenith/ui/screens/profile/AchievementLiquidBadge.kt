package com.etrisad.zenith.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.ExpressiveLiquidShapeTile
import com.etrisad.zenith.ui.components.expressiveLiquidPaletteFor
import com.etrisad.zenith.ui.components.expressiveShapeCount
import com.etrisad.zenith.ui.components.resolveExpressiveShapeIndices
import com.etrisad.zenith.ui.icons.ZenithIcon

private val CANONICAL_ACHIEVEMENT_SHAPE_INDEX: Map<String, Int> by lazy {
    val count = expressiveShapeCount()
    buildAchievementDefs().mapIndexed { index, def ->
        def.id to (index % count)
    }.toMap()
}

internal fun resolveAchievementShapeIndices(
    achievements: List<AchievementState>,
    preferAllUnique: Boolean = false
): List<Int> = resolveExpressiveShapeIndices(
    ids = achievements.map { it.def.id },
    canonicalIndices = CANONICAL_ACHIEVEMENT_SHAPE_INDEX,
    preferAllUnique = preferAllUnique
)

internal fun formatAchievementBadgeValue(defId: String, value: Long): String {
    val formatted = formatProgressNumber(defId, value)
    return if (value >= 1_000L && formatted == value.toString()) {
        formatXp(value)
    } else {
        formatted
    }
}

@Composable
internal fun AchievementLiquidBadge(
    achievement: AchievementState,
    index: Int,
    shapeIndex: Int,
    modifier: Modifier = Modifier,
    shapeSize: Dp = 104.dp,
    iconSize: Dp = 20.dp,
    tierIconSize: Dp = 13.dp,
    valueTextStyle: TextStyle = MaterialTheme.typography.titleMedium,
    targetTextStyle: TextStyle = MaterialTheme.typography.labelSmall,
    titleTextStyle: TextStyle = MaterialTheme.typography.labelMedium,
    animateProgress: Boolean = true,
    reserveUniformHeight: Boolean = true,
    enableHoldDrag: Boolean = true,
    maxTierIcons: Int = 5,
    onClick: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val colorScheme = MaterialTheme.colorScheme
    val palette = expressiveLiquidPaletteFor(index, colorScheme)
    val earned = achievement.earnedTier != null
    val rawProgress = achievement.progressFraction.coerceIn(0f, 1f)

    val valueText = remember(achievement.def.id, achievement.current) {
        formatAchievementBadgeValue(achievement.def.id, achievement.current)
    }
    val next = achievement.next
    val targetText = when {
        next != null -> strings.t(
            StringKey.Profile.achievementToTarget,
            formatAchievementBadgeValue(achievement.def.id, next.required)
        )
        achievement.def.thresholds.size <= 1 -> strings.t(StringKey.Profile.achievementDone)
        else -> strings.t(StringKey.Profile.achievementMax)
    }
    val titleText = if (earned) {
        tierDisplayName(achievement.def, achievement.earnedLevel)
    } else {
        achievement.def.title
    }

    val isComplete = rawProgress >= 0.995f
    val hasProgress = rawProgress > 0.001f

    val iconTint = when {
        isComplete -> palette.onLiquidColor
        hasProgress || earned -> palette.accentColor
        else -> colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }

    ExpressiveLiquidShapeTile(
        itemKey = achievement.def.id,
        progress = rawProgress,
        index = index,
        shapeIndex = shapeIndex,
        palette = palette,
        modifier = modifier,
        shapeSize = shapeSize,
        animateProgress = animateProgress,
        enableHoldDrag = enableHoldDrag,
        onClick = onClick,
        shapeContent = { displayProgress ->
            val valueColor = when {
                isComplete || displayProgress >= 0.78f -> palette.onLiquidColor
                hasProgress || earned -> colorScheme.onSurface
                else -> colorScheme.onSurface.copy(alpha = 0.65f)
            }
            val targetColor = when {
                isComplete || displayProgress >= 0.58f -> palette.onLiquidColor.copy(alpha = 0.82f)
                hasProgress || earned -> colorScheme.onSurfaceVariant
                else -> colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                ZenithIcon(
                    symbol = achievement.def.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(iconSize),
                    filled = earned
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = valueText,
                    style = valueTextStyle.copy(lineHeight = valueTextStyle.fontSize * 1.12f),
                    fontWeight = FontWeight.Black,
                    color = valueColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = targetText,
                    style = targetTextStyle.copy(lineHeight = targetTextStyle.fontSize * 1.12f),
                    fontWeight = FontWeight.Medium,
                    color = targetColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        belowContent = {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = titleText,
                style = titleTextStyle,
                fontWeight = FontWeight.SemiBold,
                color = if (earned) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                minLines = if (reserveUniformHeight) 2 else 1,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            if (reserveUniformHeight) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(tierIconSize + 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (earned) {
                        AchievementBadgeTierRow(
                            level = achievement.earnedLevel,
                            iconSize = tierIconSize,
                            tint = palette.accentColor,
                            maxIcons = maxTierIcons
                        )
                    }
                }
            } else if (earned) {
                Spacer(modifier = Modifier.height(4.dp))
                AchievementBadgeTierRow(
                    level = achievement.earnedLevel,
                    iconSize = tierIconSize,
                    tint = palette.accentColor,
                    maxIcons = maxTierIcons
                )
            }
        }
    )
}

@Composable
private fun AchievementBadgeTierRow(
    level: Int,
    iconSize: Dp,
    tint: Color,
    maxIcons: Int
) {
    val icons = remember(level, maxIcons) {
        tierIconsForLevel(level).take(maxIcons)
    }
    if (icons.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icons.forEach { symbol ->
            ZenithIcon(
                symbol = symbol,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
