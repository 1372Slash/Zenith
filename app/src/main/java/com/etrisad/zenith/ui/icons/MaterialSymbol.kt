package com.etrisad.zenith.ui.icons

import android.util.LruCache
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.R
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import kotlin.math.roundToInt

/**
 * A Material Symbols Rounded icon backed by the bundled variable font.
 *
 * @property glyph Unicode codepoint string from MaterialSymbolsRounded[FILL,GRAD,opsz,wght].ttf.
 * @property autoMirrored Whether the glyph should flip horizontally in RTL layouts.
 */
@Immutable
data class MaterialSymbol(
    val glyph: String,
    val autoMirrored: Boolean = false
)

private data class SymbolFontKey(
    val fillStep: Int,
    val weight: Int,
    val grade: Int,
    val opsz: Int
)

private object MaterialSymbolFontCache {
    private val cache = LruCache<SymbolFontKey, FontFamily>(64)

    @OptIn(ExperimentalTextApi::class)
    fun get(fillStep: Int, weight: Int, grade: Int, opsz: Int): FontFamily {
        val clampedFill = fillStep.coerceIn(0, 10)
        val clampedWeight = weight.coerceIn(100, 700)
        val clampedGrade = grade.coerceIn(-50, 200)
        val clampedOpsz = opsz.coerceIn(20, 48)
        val key = SymbolFontKey(clampedFill, clampedWeight, clampedGrade, clampedOpsz)
        cache.get(key)?.let { return it }

        val family = FontFamily(
            Font(
                resId = R.font.material_symbols_rounded_variable,
                variationSettings = FontVariation.Settings(
                    FontVariation.Setting("FILL", clampedFill / 10f),
                    FontVariation.weight(clampedWeight),
                    FontVariation.grade(clampedGrade),
                    FontVariation.Setting("opsz", clampedOpsz.toFloat())
                )
            )
        )
        cache.put(key, family)
        return family
    }
}

private fun snapOpsz(dp: Float): Int = when {
    dp <= 22f -> 20
    dp <= 32f -> 24
    dp <= 44f -> 40
    else -> 48
}

/**
 * Renders a [MaterialSymbol] using the Material Symbols Rounded variable font.
 *
 * Respects caller sizing via [modifier] (defaulting to 24.dp like Material3 `Icon`),
 * ignores system font scaling so icons stay crisp at their layout dp size,
 * automatically selects optical size (`opsz`), and smoothly animates the `FILL` axis
 * when [filled] toggles.
 */
@Composable
fun ZenithIcon(
    symbol: MaterialSymbol,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    filled: Boolean = false,
    weight: Int = 400,
    grade: Int = 0
) {
    val reduceMotion = LocalReduceMotion.current
    val fillProgress by animateFloatAsState(
        targetValue = if (filled) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "MaterialSymbolFill"
    )
    val effectiveFillStep = if (reduceMotion) {
        if (filled) 10 else 0
    } else {
        (fillProgress * 10f).roundToInt().coerceIn(0, 10)
    }

    val textMeasurer = rememberTextMeasurer()
    val layoutDirection = LocalLayoutDirection.current
    val shouldMirror = symbol.autoMirrored && layoutDirection == LayoutDirection.Rtl
    val resolvedTint = if (tint == Color.Unspecified) LocalContentColor.current else tint

    val semantics = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(24.dp)
            .then(semantics)
            .drawWithCache {
                val iconPx = size.minDimension
                if (iconPx <= 0f) {
                    return@drawWithCache onDrawBehind {}
                }
                val iconDp = iconPx / density
                val opsz = snapOpsz(iconDp)
                val fontFamily = MaterialSymbolFontCache.get(
                    fillStep = effectiveFillStep,
                    weight = weight,
                    grade = grade,
                    opsz = opsz
                )
                val iconSp = iconPx.toSp()
                val textLayoutResult = textMeasurer.measure(
                    text = symbol.glyph,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontSize = iconSp,
                        lineHeight = iconSp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both
                        )
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible
                )
                val topLeft = Offset(
                    x = (size.width - textLayoutResult.size.width) / 2f,
                    y = (size.height - textLayoutResult.size.height) / 2f
                )
                onDrawBehind {
                    if (shouldMirror) {
                        scale(scaleX = -1f, scaleY = 1f, pivot = center) {
                            drawText(
                                textLayoutResult = textLayoutResult,
                                color = resolvedTint,
                                topLeft = topLeft
                            )
                        }
                    } else {
                        drawText(
                            textLayoutResult = textLayoutResult,
                            color = resolvedTint,
                            topLeft = topLeft
                        )
                    }
                }
            }
    )
}
