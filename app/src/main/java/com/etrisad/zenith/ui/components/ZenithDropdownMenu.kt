package com.etrisad.zenith.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.ZenithMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenithDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val durationScale = LocalAnimationDurationScale.current
    val menuScale by animateFloatAsState(
        targetValue = if (expanded || reduceMotion) 1f else 0.92f,
        animationSpec = ZenithMotion.scaledSpring(
            dampingRatio = 0.85f,
            baseStiffness = ZenithMotion.DEFAULT_SPATIAL_STIFFNESS,
            durationScale = durationScale
        ),
        label = "zenithDropdownMenuScale"
    )
    val menuAlpha by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = ZenithMotion.defaultEffects(durationScale = durationScale),
        label = "zenithDropdownMenuAlpha"
    )

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.graphicsLayer {
            scaleX = menuScale
            scaleY = menuScale
            alpha = menuAlpha
            transformOrigin = TransformOrigin(0.5f, 0f)
        },
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        content = content
    )
}

@Composable
fun zenithDropdownMenuItemColors(): MenuItemColors {
    val contentColor = MaterialTheme.colorScheme.onTertiaryContainer
    val disabledColor = contentColor.copy(alpha = 0.38f)
    return MenuDefaults.itemColors(
        textColor = contentColor,
        leadingIconColor = contentColor,
        trailingIconColor = contentColor,
        disabledTextColor = disabledColor,
        disabledLeadingIconColor = disabledColor,
        disabledTrailingIconColor = disabledColor
    )
}

@Composable
fun ZenithDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: MaterialSymbol? = null
) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        },
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = icon?.let {
            {
                ZenithIcon(
                    symbol = it,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        colors = zenithDropdownMenuItemColors()
    )
}
