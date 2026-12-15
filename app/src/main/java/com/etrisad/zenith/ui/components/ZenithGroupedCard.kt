package com.etrisad.zenith.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.ZenithMotion

object ZenithGroupedCardDefaults {
    val OuterRadius: Dp = 24.dp
    val InnerRadius: Dp = 6.dp
    val ActivePillRadius: Dp = 50.dp
    val ItemSpacing: Dp = 3.dp
}

/**
 * Computes an animated grouped-card [RoundedCornerShape] based on item position.
 *
 * - Single item (`count <= 1`): all corners use [outerRadius].
 * - First item (`index == 0`): top corners use [outerRadius], bottom corners use [innerRadius].
 * - Middle items: all corners use [innerRadius].
 * - Last item (`index == count - 1`): top corners use [innerRadius], bottom corners use [outerRadius].
 * - When [active] is `true`: all four corners animate smoothly to [activePillRadius] (full pill).
 */
@Composable
fun rememberZenithGroupedCardShape(
    index: Int,
    count: Int,
    active: Boolean = false,
    outerRadius: Dp = ZenithGroupedCardDefaults.OuterRadius,
    innerRadius: Dp = ZenithGroupedCardDefaults.InnerRadius,
    activePillRadius: Dp = ZenithGroupedCardDefaults.ActivePillRadius
): RoundedCornerShape {
    val isFirst = index <= 0
    val isLast = index >= count - 1
    return rememberZenithGroupedCardShape(
        isFirst = isFirst,
        isLast = isLast,
        active = active,
        outerRadius = outerRadius,
        innerRadius = innerRadius,
        activePillRadius = activePillRadius
    )
}

@Composable
fun rememberZenithGroupedCardShape(
    isFirst: Boolean,
    isLast: Boolean,
    active: Boolean = false,
    outerRadius: Dp = ZenithGroupedCardDefaults.OuterRadius,
    innerRadius: Dp = ZenithGroupedCardDefaults.InnerRadius,
    activePillRadius: Dp = ZenithGroupedCardDefaults.ActivePillRadius
): RoundedCornerShape {
    val durationScale = LocalAnimationDurationScale.current
    val spec = ZenithMotion.defaultSpatial<Dp>(durationScale)

    val targetTop = when {
        active -> activePillRadius
        isFirst -> outerRadius
        else -> innerRadius
    }
    val targetBottom = when {
        active -> activePillRadius
        isLast -> outerRadius
        else -> innerRadius
    }

    val topCorner by animateDpAsState(
        targetValue = targetTop,
        animationSpec = spec,
        label = "groupedCardTopCorner"
    )
    val bottomCorner by animateDpAsState(
        targetValue = targetBottom,
        animationSpec = spec,
        label = "groupedCardBottomCorner"
    )

    return RoundedCornerShape(
        topStart = topCorner,
        topEnd = topCorner,
        bottomStart = bottomCorner,
        bottomEnd = bottomCorner
    )
}

@Composable
fun ZenithGroupedCardColumn(
    modifier: Modifier = Modifier,
    itemSpacing: Dp = ZenithGroupedCardDefaults.ItemSpacing,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
        content = content
    )
}

@Composable
fun ZenithGroupedCardItem(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    activeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    activeContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    outerRadius: Dp = ZenithGroupedCardDefaults.OuterRadius,
    innerRadius: Dp = ZenithGroupedCardDefaults.InnerRadius,
    activePillRadius: Dp = ZenithGroupedCardDefaults.ActivePillRadius,
    content: @Composable () -> Unit
) {
    val durationScale = LocalAnimationDurationScale.current
    val shape = rememberZenithGroupedCardShape(
        index = index,
        count = count,
        active = active,
        outerRadius = outerRadius,
        innerRadius = innerRadius,
        activePillRadius = activePillRadius
    )
    val animatedContainerColor by animateColorAsState(
        targetValue = if (active) activeContainerColor else containerColor,
        animationSpec = ZenithMotion.defaultEffects(durationScale),
        label = "groupedCardContainerColor"
    )
    val animatedContentColor by animateColorAsState(
        targetValue = if (active) activeContentColor else contentColor,
        animationSpec = ZenithMotion.defaultEffects(durationScale),
        label = "groupedCardContentColor"
    )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            enabled = enabled,
            shape = shape,
            color = animatedContainerColor,
            contentColor = animatedContentColor,
            content = content
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = animatedContainerColor,
            contentColor = animatedContentColor,
            content = content
        )
    }
}
