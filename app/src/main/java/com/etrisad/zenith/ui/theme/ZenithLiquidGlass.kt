package com.etrisad.zenith.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow

@Immutable
data class LiquidGlassConfig(
    val enabled: Boolean = false,
    val frostBlurDp: Float = DEFAULT_BLUR_DP,
    val refractionScale: Float = DEFAULT_REFRACTION,
    val vibrance: Float = DEFAULT_VIBRANCE,
    val chromaticAberration: Boolean = DEFAULT_PRISM
) {
    val isDefault: Boolean
        get() = kotlin.math.abs(frostBlurDp - DEFAULT_BLUR_DP) < 0.05f &&
            kotlin.math.abs(refractionScale - DEFAULT_REFRACTION) < 0.02f &&
            kotlin.math.abs(vibrance - DEFAULT_VIBRANCE) < 0.02f &&
            chromaticAberration == DEFAULT_PRISM

    companion object {
        const val DEFAULT_BLUR_DP = 8f
        const val DEFAULT_REFRACTION = 1.0f
        const val DEFAULT_VIBRANCE = 1.4f
        const val DEFAULT_PRISM = true
    }
}

val LocalZenithBackdrop = staticCompositionLocalOf<Backdrop?> { null }

val LocalLiquidGlassEnabled = staticCompositionLocalOf { false }

val LocalLiquidGlassConfig = staticCompositionLocalOf { LiquidGlassConfig() }

@Composable
fun Modifier.zenithLiquidGlass(
    shape: () -> Shape,
    backdrop: Backdrop? = LocalZenithBackdrop.current,
    config: LiquidGlassConfig = LocalLiquidGlassConfig.current,
    enabled: Boolean = config.enabled || LocalLiquidGlassEnabled.current,
    blurScale: Float = 1f,
    blurRadiusOverride: Dp? = null,
    refractionHeight: Dp = 20.dp,
    refractionAmount: Dp = 28.dp,
    depthEffect: Boolean = true,
    chromaticAberration: Boolean = true,
    surfaceTint: Color = Color.Unspecified,
    highlight: (() -> Highlight?)? = { Highlight.Default },
    shadow: (() -> Shadow?)? = { Shadow.Default },
    innerShadow: (() -> InnerShadow?)? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null
): Modifier {
    if (!enabled || backdrop == null) return this

    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val effectiveBlur = (blurRadiusOverride ?: (config.frostBlurDp.coerceIn(0f, 24f) * blurScale).dp)
        .coerceIn(0.dp, 28.dp)
    val effectiveRefractionScale = config.refractionScale.coerceIn(0f, 2.0f)
    val effectiveHeight = refractionHeight * effectiveRefractionScale
    val effectiveAmount = refractionAmount * effectiveRefractionScale
    val effectiveVibrance = config.vibrance.coerceIn(0.8f, 2.0f)
    val effectivePrism = chromaticAberration && config.chromaticAberration

    val resolvedTint = if (surfaceTint.isSpecified) {
        surfaceTint
    } else {
        val base = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLowest
        val blurFactor = (effectiveBlur.value / 24f).coerceIn(0f, 1f)
        val alpha = when {
            !supportsBlur -> if (isDark) 0.76f else 0.84f
            isDark -> 0.24f + blurFactor * 0.22f
            else -> 0.30f + blurFactor * 0.24f
        }
        base.copy(alpha = alpha)
    }

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = shape,
        effects = {
            if (kotlin.math.abs(effectiveVibrance - 1f) > 0.01f) {
                colorControls(saturation = effectiveVibrance)
            }
            if (effectiveBlur > 0.dp) {
                blur(effectiveBlur.toPx())
            }
            if (effectiveHeight > 0.dp && effectiveAmount > 0.dp) {
                lens(
                    refractionHeight = effectiveHeight.toPx(),
                    refractionAmount = effectiveAmount.toPx(),
                    depthEffect = depthEffect,
                    chromaticAberration = effectivePrism
                )
            }
        },
        highlight = highlight,
        shadow = shadow,
        innerShadow = innerShadow,
        layerBlock = layerBlock,
        onDrawSurface = {
            drawRect(resolvedTint)
        }
    )
}
