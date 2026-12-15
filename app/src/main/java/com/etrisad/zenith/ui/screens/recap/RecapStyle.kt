package com.etrisad.zenith.ui.screens.recap

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.etrisad.zenith.data.model.AppCategory

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun recapShapeFamily(): List<Shape> {
    val cookie9 = MaterialShapes.Cookie9Sided.toShape()
    val clover = MaterialShapes.Clover4Leaf.toShape()
    val pixel = MaterialShapes.PixelCircle.toShape()
    val puffy = MaterialShapes.Puffy.toShape()
    val gem = MaterialShapes.Gem.toShape()
    val flower = MaterialShapes.Flower.toShape()
    val burst = MaterialShapes.SoftBurst.toShape()
    val bun = MaterialShapes.Bun.toShape()
    val cookie12 = MaterialShapes.Cookie12Sided.toShape()
    val sunny = MaterialShapes.Sunny.toShape()
    return listOf(cookie9, clover, pixel, puffy, gem, flower, burst, bun, cookie12, sunny)
}

@Composable
internal fun recapShapeAt(index: Int): Shape {
    val family = recapShapeFamily()
    return family[Math.floorMod(index, family.size)]
}

@Composable
internal fun recapShapeOf(key: Any?): Shape = recapShapeAt(key?.hashCode() ?: 0)

internal fun recapGroupShape(top: Boolean): Shape = if (top) {
    RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
} else {
    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
}

internal fun recapCardShape(radius: Int = 24): Shape = RoundedCornerShape(radius.dp)

internal val RecapPill: Shape get() = CircleShape

@Immutable
internal class RecapColors(
    val isDark: Boolean,
    val background: Color,
    val header: Color,
    val text: Color,
    val dim: Color,
    val paper: Color,
    val ink: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val container: Color,
    val onContainer: Color
)

internal val LocalRecapColors = staticCompositionLocalOf {
    RecapColors(
        isDark = true,
        background = Color(0xFF101114),
        header = Color(0xFF1B1D24),
        text = Color(0xFFECEDF1),
        dim = Color(0xFFB4B6BE),
        paper = Color(0xFF1E2026),
        ink = Color(0xFFF1F0F7),
        accent = Color(0xFF8A7DFF),
        accentSecondary = Color(0xFF67B0FF),
        accentTertiary = Color(0xFFFF85A1),
        container = Color(0xFF2B2F55),
        onContainer = Color(0xFFE3E2F5)
    )
}

@Composable
internal fun rememberRecapColors(expressive: Boolean = false): RecapColors {
    val cs = MaterialTheme.colorScheme
    return remember(cs, expressive) {
        val isDark = cs.surfaceContainerLowest.luminance() < 0.5f
        if (isDark) {
            RecapColors(
                isDark = true,
                background = if (expressive) cs.surfaceContainerLow else cs.surfaceContainerLowest,
                header = cs.surfaceContainerHigh,
                text = cs.onSurface,
                dim = cs.onSurfaceVariant,
                paper = Color(0xFF1E2026),
                ink = Color(0xFFF1F0F7),
                accent = cs.primary,
                accentSecondary = cs.secondary,
                accentTertiary = cs.tertiary,
                container = cs.surfaceContainerHighest,
                onContainer = cs.onSurface
            )
        } else {
            RecapColors(
                isDark = false,
                background = if (expressive) cs.surfaceContainerLow else cs.surfaceContainerLowest,
                header = cs.surfaceContainerHigh,
                text = cs.onSurface,
                dim = cs.onSurfaceVariant,
                paper = Color(0xFFF6F4ED),
                ink = Color(0xFF1B1B1F),
                accent = cs.primary,
                accentSecondary = cs.secondary,
                accentTertiary = cs.tertiary,
                container = cs.surfaceContainerHighest,
                onContainer = cs.onSurface
            )
        }
    }
}

@Composable
internal fun recapCategoryColor(category: AppCategory): Color {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.surfaceContainerLowest.luminance() < 0.5f

    category.colorArgb?.let { argb ->
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[1] = hsl[1].coerceIn(0.60f, 0.95f)
        hsl[2] = if (isDark) hsl[2].coerceIn(0.55f, 0.72f) else hsl[2].coerceIn(0.35f, 0.48f)
        return Color(ColorUtils.HSLToColor(hsl))
    }

    return when (category.id) {
        AppCategory.PRODUCTIVE.id -> cs.primary
        AppCategory.SOCIAL.id -> cs.tertiary
        AppCategory.LEISURE.id -> cs.secondary
        AppCategory.UTILITIES.id -> if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
        else -> cs.primary
    }
}

@Composable
internal fun RecapTheme(colors: RecapColors, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalRecapColors provides colors,
        LocalContentColor provides colors.text,
        content = content
    )
}
