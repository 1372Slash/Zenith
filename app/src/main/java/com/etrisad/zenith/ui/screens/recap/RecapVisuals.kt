package com.etrisad.zenith.ui.screens.recap

import android.content.Context
import android.graphics.RuntimeShader
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal object RecapClock {
    private val epoch = System.nanoTime()
    fun seconds(frameNanos: Long): Double = (frameNanos - epoch) / 1_000_000_000.0
}

@Stable
internal class RecapTime {
    var frameNanos by mutableLongStateOf(System.nanoTime())
    val seconds: Double get() = RecapClock.seconds(frameNanos)

    val sway: Float get() = (seconds % 3600.0).toFloat()
}

@Composable
internal fun rememberRecapTime(running: Boolean = true, held: () -> Boolean = { false }): RecapTime {
    val time = remember { RecapTime() }
    val isHeld by rememberUpdatedState(held)
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (true) {
            if (isHeld()) snapshotFlow { isHeld() }.first { !it }
            withInfiniteAnimationFrameNanos { time.frameNanos = it }
        }
    }
    return time
}

internal fun easeOutCubic(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)
internal fun easeInCubic(t: Float): Float = t * t * t
internal fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).let { it * it * it } / 2f

internal fun easeOutBack(t: Float, overshoot: Float = 1.5f): Float {
    val c3 = overshoot + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + overshoot * x * x
}

internal fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

internal fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun stagger(progress: Float, index: Int, count: Int, length: Float = 0.55f): Float {
    if (count <= 1) return progress.coerceIn(0f, 1f)
    val start = index * (1f - length) / (count - 1)
    return ((progress - start) / length).coerceIn(0f, 1f)
}


internal val RecapGiantFontSize = 178.dp

@Stable
internal class GiantRow(word: String, filled: Boolean) {
    var word by mutableStateOf(word)

    val fill = Animatable(if (filled) 1f else 0f)
    var side by mutableFloatStateOf(1f)

    suspend fun slideOut(durationMs: Int = 520) {
        side = -1f
        fill.animateTo(0f, tween(durationMs, easing = FastOutSlowInEasing))
    }

    suspend fun slideIn(newWord: String = word, durationMs: Int = 900) {
        if (fill.value <= 0.001f) {
            word = newWord
        } else if (newWord != word) {
            slideOut()
            word = newWord
        }
        side = 1f
        fill.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
    }
}

@Stable
internal class GiantTextState(word: String, val half: Int = 4, filledRows: IntRange = 0..0) {
    val rows: List<GiantRow> = (-half..half).map { GiantRow(word, it in filledRows) }
    fun row(index: Int): GiantRow = rows[index + half]

    val rotation = Animatable(0f)

    val centerX = Animatable(CardColumnCenterX)

    val offsetY = Animatable(0f)
    val scale = Animatable(1f)
    val alpha = Animatable(1f)

    var color: () -> Color = { Color(0xFF272727) }

    var fontFamily: FontFamily = FontFamily.Default

    companion object {
        const val CardColumnCenterX = 0.5f
    }
}

private class GiantWordCache(private val measurer: TextMeasurer) {
    class Word(val image: ImageBitmap, val tileWidth: Float, val drawSize: IntSize, val capCenterY: Float)

    private val words = HashMap<String, Word>()

    fun get(
        word: String,
        fontPx: Float,
        density: Density,
        family: FontFamily
    ): Word = words.getOrPut("$word|${family.hashCode()}") {
        val renderScale = 0.5f
        val sizePx = fontPx * renderScale
        val style = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = (sizePx / density.density / density.fontScale).sp,
            letterSpacing = (-0.03).em,
            color = Color.White
        )
        val layout = measurer.measure(word, style, softWrap = false, maxLines = 1, overflow = TextOverflow.Visible)
        val w = layout.size.width.coerceAtLeast(1)
        val h = layout.size.height.coerceAtLeast(1)
        val image = ImageBitmap(w, h)
        CanvasDrawScope().draw(
            density,
            LayoutDirection.Ltr,
            Canvas(image),
            Size(w.toFloat(), h.toFloat())
        ) {
            drawText(layout)
        }
        val capCenter = layout.firstBaseline - 0.71f * sizePx / 2f
        Word(
            image = image,
            tileWidth = (w + sizePx * 0.22f) / renderScale,
            drawSize = IntSize((w / renderScale).roundToInt(), (h / renderScale).roundToInt()),
            capCenterY = capCenter / renderScale
        )
    }
}

internal fun Modifier.giantText(
    state: GiantTextState,
    time: RecapTime,
    measurer: TextMeasurer,
    centerY: (DrawScope.() -> Float)? = null
): Modifier = drawWithCache {
    val cache = GiantWordCache(measurer)
    val fontPx = RecapGiantFontSize.toPx()
    val capHeight = 0.71f * fontPx
    val pitch = capHeight * 1.16f
    val baseSpeed = 22.dp.toPx()
    var lastColor = Color.Unspecified
    var filter: ColorFilter? = null
    onDrawBehind {
        val planeAlpha = state.alpha.value
        if (planeAlpha <= 0.003f) return@onDrawBehind
        val color = state.color()
        if (color != lastColor) {
            lastColor = color
            filter = ColorFilter.tint(color, BlendMode.SrcIn)
        }
        val span = hypot(size.width, size.height) * 1.1f / state.scale.value.coerceAtLeast(0.2f)
        val seconds = time.seconds
        withTransform({
            translate(
                state.centerX.value * size.width,
                (centerY?.invoke(this@onDrawBehind) ?: (size.height / 2f)) + state.offsetY.value
            )
            rotate(state.rotation.value, pivot = Offset.Zero)
            scale(state.scale.value, state.scale.value, pivot = Offset.Zero)
        }) {
            state.rows.forEachIndexed { i, row ->
                val fill = row.fill.value
                if (fill <= 0.002f) return@forEachIndexed
                val index = i - state.half
                val word = cache.get(row.word, fontPx, this, state.fontFamily)
                val direction = if (index % 2 == 0) -1.0 else 1.0
                val speed = baseSpeed * (1.0 + 0.18 * ((index + 8) % 3))
                val phase = ((seconds * speed) % word.tileWidth) * direction
                val slide = (1f - easeOutCubic(fill)) * span * row.side
                val base = phase.toFloat() + slide
                val tiles = ceil((base + span / 2f) / word.tileWidth)
                var x = base - tiles * word.tileWidth
                val top = index * pitch - word.capCenterY
                while (x < span / 2f) {
                    drawImage(
                        image = word.image,
                        dstOffset = IntOffset(x.roundToInt(), top.roundToInt()),
                        dstSize = word.drawSize,
                        alpha = planeAlpha * fill,
                        colorFilter = filter
                    )
                    x += word.tileWidth
                }
            }
        }
    }
}

@Stable
internal class RecapPalette(val c0: Color, val c1: Color, val c2: Color, val c3: Color) {
    companion object {
        val Fallback = RecapPalette(Color(0xFF2B2F55), Color(0xFF3A3F74), Color(0xFF1B1F3D), Color(0xFF454B85))

        fun fallback(isDark: Boolean): RecapPalette = if (isDark) {
            Fallback
        } else {
            RecapPalette(Color(0xFFE8EAF6), Color(0xFFEDE7F6), Color(0xFFD1C4E9), Color(0xFFE1BEE7))
        }
    }
}

internal fun lerp(a: RecapPalette, b: RecapPalette, t: Float): RecapPalette = when {
    t <= 0f -> a
    t >= 1f -> b
    else -> RecapPalette(lerp(a.c0, b.c0, t), lerp(a.c1, b.c1, t), lerp(a.c2, b.c2, t), lerp(a.c3, b.c3, t))
}

internal object RecapPalettes {
    private val cache = LruCache<String, RecapPalette>(24)

    fun clearCache() {
        try {
            cache.evictAll()
        } catch (_: Exception) {
        }
    }

    suspend fun fromIcon(context: Context, packageName: String?, isDark: Boolean = true): RecapPalette {
        if (packageName.isNullOrBlank()) return RecapPalette.fallback(isDark)
        val key = "$packageName|$isDark"
        cache.get(key)?.let { return it }
        return try {
            withContext(Dispatchers.IO) {
                val pm = context.packageManager
                val drawable = pm.getApplicationIcon(packageName)
                val bitmap = drawable.toBitmap(width = 96, height = 96)
                val palette = try {
                    withContext(Dispatchers.Default) {
                        val p = Palette.from(bitmap).maximumColorCount(16).generate()
                        val dominant = p.swatches.maxByOrNull { it.population }?.rgb
                            ?: return@withContext RecapPalette.fallback(isDark)
                        if (isDark) {
                            RecapPalette(
                                c0 = tone(dominant, 0.28f, 0f),
                                c1 = tone(p.vibrantSwatch?.rgb ?: p.lightVibrantSwatch?.rgb ?: dominant, 0.32f, 14f),
                                c2 = tone(p.darkVibrantSwatch?.rgb ?: p.darkMutedSwatch?.rgb ?: dominant, 0.18f, -10f),
                                c3 = tone(p.mutedSwatch?.rgb ?: p.lightMutedSwatch?.rgb ?: dominant, 0.24f, 24f)
                            )
                        } else {
                            RecapPalette(
                                c0 = tone(dominant, 0.88f, 0f),
                                c1 = tone(p.vibrantSwatch?.rgb ?: p.lightVibrantSwatch?.rgb ?: dominant, 0.90f, 14f),
                                c2 = tone(p.darkVibrantSwatch?.rgb ?: p.darkMutedSwatch?.rgb ?: dominant, 0.82f, -10f),
                                c3 = tone(p.mutedSwatch?.rgb ?: p.lightMutedSwatch?.rgb ?: dominant, 0.85f, 24f)
                            )
                        }
                    }
                } finally {
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
                cache.put(key, palette)
                palette
            }
        } catch (_: Exception) {
            RecapPalette.fallback(isDark)
        }
    }

    private fun tone(argb: Int, lightness: Float, hueShift: Float): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        val grey = hsl[1] < 0.08f
        hsl[0] = (hsl[0] + if (grey) 0f else hueShift + 360f) % 360f
        hsl[1] = if (grey) hsl[1] else hsl[1].coerceIn(0.32f, 0.68f)
        hsl[2] = lightness
        return Color(ColorUtils.HSLToColor(hsl))
    }
}

@Composable
internal fun MeshGradient(
    palette: () -> RecapPalette,
    time: RecapTime,
    alpha: () -> Float,
    modifier: Modifier = Modifier
) {
    val shader = remember {
        if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(MeshShaderSource) }.getOrNull() else null
    }
    Spacer(
        modifier = modifier.drawWithCache {
            onDrawBehind {
                val a = alpha()
                if (a <= 0.003f) return@onDrawBehind
                val p = palette()
                val t = time.sway * 0.22f
                val aspect = size.height / size.width
                val centers = floatArrayOf(
                    0.15f + 0.30f * sin(t * 0.9f), aspect * (0.18f + 0.14f * cos(t * 0.7f)),
                    0.85f + 0.22f * cos(t * 0.8f + 1.3f), aspect * (0.38f + 0.20f * sin(t * 0.6f + 2.1f)),
                    0.25f + 0.28f * cos(t * 0.55f + 3.2f), aspect * (0.72f + 0.16f * sin(t * 0.85f + 0.7f)),
                    0.80f + 0.20f * sin(t * 0.75f + 4.1f), aspect * (0.94f + 0.10f * cos(t * 0.95f))
                )
                if (shader != null && Build.VERSION.SDK_INT >= 33) {
                    val painted = runCatching {
                        shader.setFloatUniform("resolution", size.width, size.height)
                        shader.setFloatUniform("time", t)
                        shader.setFloatUniform("a", centers[0], centers[1])
                        shader.setFloatUniform("b", centers[2], centers[3])
                        shader.setFloatUniform("c", centers[4], centers[5])
                        shader.setFloatUniform("d", centers[6], centers[7])
                        shader.setFloatUniform("c0", p.c0.red, p.c0.green, p.c0.blue)
                        shader.setFloatUniform("c1", p.c1.red, p.c1.green, p.c1.blue)
                        shader.setFloatUniform("c2", p.c2.red, p.c2.green, p.c2.blue)
                        shader.setFloatUniform("c3", p.c3.red, p.c3.green, p.c3.blue)
                        android.graphics.Paint().apply {
                            this.shader = shader
                            isAntiAlias = true
                        }
                    }.getOrNull()
                    if (painted != null) {
                        drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, painted)
                    } else {
                        drawMeshFallback(p, centers, a)
                    }
                } else {
                    drawMeshFallback(p, centers, a)
                }
            }
        }
    )
}

private fun DrawScope.drawMeshFallback(p: RecapPalette, centers: FloatArray, alpha: Float) {
    drawRect(p.c0, alpha = alpha)
    val blobs = arrayOf(p.c1, p.c2, p.c3)
    val radius = size.width * 0.95f
    for (i in blobs.indices) {
        val c = Offset(centers[(i + 1) * 2] * size.width, centers[(i + 1) * 2 + 1] * size.width)
        drawCircle(
            Brush.radialGradient(listOf(blobs[i], blobs[i].copy(alpha = 0f)), center = c, radius = radius),
            radius = radius,
            center = c,
            alpha = alpha
        )
    }
}

private const val MeshShaderSource = """
uniform float2 resolution;
uniform float time;
uniform float2 a;
uniform float2 b;
uniform float2 c;
uniform float2 d;
uniform float3 c0;
uniform float3 c1;
uniform float3 c2;
uniform float3 c3;

float weight(float2 p, float2 q) {
    float2 v = p - q;
    float w = 1.0 / (0.03 + dot(v, v) * 2.4);
    return w * w;
}

half4 main(float2 fragCoord) {
    float2 p = fragCoord / resolution.x;
    p += 0.06 * float2(sin(p.y * 3.3 + time * 2.1), cos(p.x * 2.9 - time * 1.7));
    float wa = weight(p, a);
    float wb = weight(p, b);
    float wc = weight(p, c);
    float wd = weight(p, d);
    float3 col = (c0 * wa + c1 * wb + c2 * wc + c3 * wd) / (wa + wb + wc + wd);
    float n = fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453);
    col += (n - 0.5) / 255.0;
    return half4(half3(col), 1.0);
}
"""

@Composable
internal fun OdometerText(
    text: String,
    style: TextStyle,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: () -> Color = { style.color }
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val full = remember(text, style) { measurer.measure(text, style, softWrap = false, maxLines = 1) }
    val lefts = remember(full, text) { FloatArray(text.length) { full.getBoundingBox(it).left } }
    val glyphs = remember(text, style) {
        text.mapIndexed { index, ch -> ch to measurer.measure(ch.toString(), style, softWrap = false, maxLines = 1) }
    }
    val width = with(density) { full.size.width.toDp() }
    val height = with(density) { full.size.height.toDp() }
    Spacer(
        modifier = modifier
            .size(width, height)
            .drawWithCache {
                val lineHeight = full.size.height.toFloat()
                onDrawBehind {
                    val p = progress().coerceIn(0f, 1f)
                    val c = color()
                    glyphs.forEachIndexed { index, (ch, layout) ->
                        if (ch == ' ') return@forEachIndexed
                        val start = index * 0.55f / glyphs.size.coerceAtLeast(1)
                        val local = ((p - start) / 0.45f).coerceIn(0f, 1f)
                        val eased = easeOutCubic(local)
                        drawText(
                            textLayoutResult = layout,
                            color = c,
                            topLeft = Offset(lefts[index], (1f - eased) * lineHeight),
                            alpha = eased
                        )
                    }
                }
            }
    )
}

internal fun Modifier.gradientToWhite(
    colors: () -> List<Color>,
    whiteness: () -> Float,
    time: RecapTime
): Modifier = drawWithCache {
    var lastKey: List<Color>? = null
    var brush: Brush? = null
    onDrawBehind {
        val palette = colors()
        if (palette != lastKey) {
            lastKey = palette
            brush = Brush.verticalGradient(palette)
        }
        val w = whiteness().coerceIn(0f, 1f)
        val b = brush ?: return@onDrawBehind
        drawRect(b, alpha = 0.35f)
        drawRect(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = w),
                    Color.White.copy(alpha = w * 0.55f)
                )
            ),
            alpha = 1f
        )
    }
}
