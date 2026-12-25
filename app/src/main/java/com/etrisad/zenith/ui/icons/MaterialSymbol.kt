package com.etrisad.zenith.ui.icons

import android.content.Context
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.R
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import kotlin.math.roundToInt

/**
 * A Material Symbols Rounded icon backed by the bundled variable font outlines.
 *
 * @property glyph Unicode codepoint string from MaterialSymbolsRounded[FILL,GRAD,opsz,wght].ttf.
 * @property autoMirrored Whether the glyph should flip horizontally in RTL layouts.
 */
@Immutable
data class MaterialSymbol(
    val glyph: String,
    val autoMirrored: Boolean = false
)

private data class SymbolPathKey(
    val codePoint: Int,
    val fillStep: Int,
    val weight: Int,
    val grade: Int,
    val opsz: Int
)

internal class CachedGlyphPath(
    val path: Path,
    val unitsPerEm: Float
)

private class ComposePathSink(private val path: Path) : GlyphPathSink {
    override fun moveTo(x: Float, y: Float) = path.moveTo(x, y)
    override fun lineTo(x: Float, y: Float) = path.lineTo(x, y)
    override fun quadraticTo(cx: Float, cy: Float, x: Float, y: Float) =
        path.quadraticTo(cx, cy, x, y)
    override fun close() = path.close()
}

internal object MaterialSymbolPathCache {
    private val fontLock = Any()
    @Volatile
    private var font: TrueTypeVariableFont? = null

    private val cache = LruCache<SymbolPathKey, CachedGlyphPath>(256)

    private fun getFont(context: Context): TrueTypeVariableFont? {
        font?.let { return it }
        synchronized(fontLock) {
            font?.let { return it }
            val bytes = try {
                context.resources
                    .openRawResource(R.raw.material_symbols_rounded_variable)
                    .use { it.readBytes() }
            } catch (_: Exception) {
                return null
            }
            return try {
                TrueTypeVariableFont(bytes).also { font = it }
            } catch (_: Exception) {
                null
            }
        }
    }

    fun get(
        context: Context,
        codePoint: Int,
        fillStep: Int,
        weight: Int,
        grade: Int,
        opsz: Int
    ): CachedGlyphPath? {
        val clampedFill = fillStep.coerceIn(0, 10)
        val clampedWeight = weight.coerceIn(100, 700)
        val clampedGrade = grade.coerceIn(-50, 200)
        val clampedOpsz = opsz.coerceIn(20, 48)
        val key = SymbolPathKey(codePoint, clampedFill, clampedWeight, clampedGrade, clampedOpsz)
        cache.get(key)?.let { return it }

        val parsedFont = getFont(context) ?: return null
        val path = Path().apply { fillType = PathFillType.NonZero }
        val built = parsedFont.buildGlyphOutline(
            codePoint = codePoint,
            fill = clampedFill / 10f,
            weight = clampedWeight.toFloat(),
            grade = clampedGrade.toFloat(),
            opsz = clampedOpsz.toFloat(),
            sink = ComposePathSink(path)
        )
        if (!built) return null

        val cached = CachedGlyphPath(path = path, unitsPerEm = parsedFont.unitsPerEm)
        cache.put(key, cached)
        return cached
    }

    fun clearCache() {
        cache.evictAll()
    }
}

private fun snapOpsz(dp: Float): Int = when {
    dp <= 22f -> 20
    dp <= 32f -> 24
    dp <= 44f -> 40
    else -> 48
}

/**
 * Renders a [MaterialSymbol] by directly rasterizing its TrueType variable-font vector outline
 * onto a Compose [Path].
 *
 * Drawing directly from the bundled `.ttf` outline tables bypasses Android's `Typeface` and text
 * rendering pipeline, making icons completely immune to OEM/custom font overrides (such as MIUI /
 * HyperOS theme fonts or global force-font modules) and device-specific variable-font bugs.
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

    val context = LocalContext.current
    val resourceContext = context.applicationContext ?: context
    val layoutDirection = LocalLayoutDirection.current
    val shouldMirror = symbol.autoMirrored && layoutDirection == LayoutDirection.Rtl
    val resolvedTint = if (tint == Color.Unspecified) LocalContentColor.current else tint
    val codePoint = if (symbol.glyph.isNotEmpty()) symbol.glyph.codePointAt(0) else 0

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
                if (iconPx <= 0f || codePoint == 0) {
                    return@drawWithCache onDrawBehind {}
                }
                val iconDp = iconPx / density
                val opsz = snapOpsz(iconDp)
                val cachedGlyph = MaterialSymbolPathCache.get(
                    context = resourceContext,
                    codePoint = codePoint,
                    fillStep = effectiveFillStep,
                    weight = weight,
                    grade = grade,
                    opsz = opsz
                ) ?: return@drawWithCache onDrawBehind {}

                val scaleFactor = iconPx / cachedGlyph.unitsPerEm
                val offsetX = (size.width - iconPx) / 2f
                val offsetY = (size.height - iconPx) / 2f

                onDrawBehind {
                    withTransform({
                        if (shouldMirror) {
                            scale(scaleX = -1f, scaleY = 1f, pivot = center)
                        }
                        translate(left = offsetX, top = offsetY)
                        scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero)
                    }) {
                        drawPath(
                            path = cachedGlyph.path,
                            color = resolvedTint
                        )
                    }
                }
            }
    )
}
