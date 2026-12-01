package com.etrisad.zenith.ui.screens.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Stars
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.WorkHistory
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.recap.RecapApp
import com.etrisad.zenith.data.model.recap.RecapCategoryShare
import com.etrisad.zenith.data.model.recap.RecapRange
import com.etrisad.zenith.data.model.recap.RecapStats
import com.etrisad.zenith.ui.components.appCategoryColor
import com.etrisad.zenith.ui.components.appCategoryIcon
import android.graphics.drawable.Drawable
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val MonoHint: TextStyle
    @Composable get() = MaterialTheme.typography.labelLarge.copy(
        fontFamily = FontFamily.Monospace,
        letterSpacing = 2.sp
    )

private fun Modifier.at(x: Float, y: Float): Modifier = offset { IntOffset(x.roundToInt(), y.roundToInt()) }

private fun Modifier.placedCenterAt(cx: Float, cy: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        placeable.placeRelative(
            (cx - placeable.width / 2f).roundToInt(),
            (cy - placeable.height / 2f).roundToInt()
        )
    }
}

private fun Modifier.lineMotion(
    anim: PageAnim,
    index: Int,
    count: Int,
    enterFromDp: Float = 0f,
    exitToDp: Float = -110f,
    riseDp: Float = 26f,
    exitRiseDp: Float = 0f,
    drag: () -> Float = { 0f }
): Modifier = graphicsLayer {
    val e = easeOutCubic(stagger(anim.enter.value, index, count))
    val x = easeInCubic(stagger(anim.exit.value, index, count, length = 0.7f))
    alpha = e * (1f - x)
    translationX = (1f - e) * enterFromDp.dp.toPx() + x * exitToDp.dp.toPx() + drag()
    translationY = (1f - e) * riseDp.dp.toPx() + x * exitRiseDp.dp.toPx()
}

private fun Modifier.textMotion(
    progress: Float,
    index: Int,
    count: Int,
    riseDp: Float = 18f,
    length: Float = 0.78f,
    exit: Float = 0f,
    drag: () -> Float = { 0f }
): Modifier = graphicsLayer {
    val p = stagger(progress, index, count, length = length)
    val e = easeOutCubic(p)
    val x = easeInCubic(exit)
    alpha = e * (1f - x)
    translationY = (1f - e) * riseDp.dp.toPx()
    translationX = drag()
}

private fun Modifier.slideAway(exit: () -> Float): Modifier = graphicsLayer {
    val x = exit()
    if (x <= 0f) return@graphicsLayer
    translationX = -easeInOutCubic(x) * size.width
    alpha = 1f - ((x - 0.9f) / 0.1f).coerceIn(0f, 1f)
}

private fun Modifier.panIn(enter: () -> Float): Modifier = graphicsLayer {
    val e = easeOutCubic((enter() / 0.2f).coerceIn(0f, 1f))
    translationX = (1f - e) * size.width
}

private fun Modifier.zoomBlurOut(exit: () -> Float): Modifier = graphicsLayer {
    val x = exit()
    if (x <= 0f) return@graphicsLayer
    val e = easeInOutCubic(x)
    scaleX = 1f - 0.2f * e
    scaleY = 1f - 0.2f * e
    alpha = 1f - e
}

@Composable
private fun visible(vararg anims: PageAnim): Boolean {
    val state = remember(*anims) { derivedStateOf { anims.any { it.enter.value > 0f && it.exit.value < 1f } } }
    return state.value
}

@Composable
private fun rememberRecapIconDrawables(pkgs: List<String>): Map<String, Drawable> {
    val context = LocalContext.current
    val loader = remember(context) { coil.Coil.imageLoader(context) }
    val keys = remember(pkgs) { pkgs.filter { it.isNotBlank() }.distinct() }
    val icons = remember(keys) { mutableStateMapOf<String, Drawable>() }
    LaunchedEffect(keys) {
        coroutineScope {
            keys.forEach { pkg ->
                launch(Dispatchers.IO) {
                    val request = ImageRequest.Builder(context)
                        .data("app-icon://$pkg")
                        .crossfade(false)
                        .build()
                    val result = loader.execute(request)
                    if (result is SuccessResult) icons[pkg] = result.drawable
                }
            }
        }
    }
    return icons
}

@Composable
private fun LoadedRecapIcon(drawable: Drawable?, shape: Shape, modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        if (drawable != null) {
            Spacer(
                modifier = Modifier.fillMaxSize().drawWithCache {
                    val w = size.width.toInt()
                    val h = size.height.toInt()
                    onDrawBehind {
                        drawable.setBounds(0, 0, w, h)
                        drawIntoCanvas { drawable.draw(it.nativeCanvas) }
                    }
                }
            )
        }
    }
}

@Composable
internal fun RecapIcon(pkg: String?, modifier: Modifier, shape: Shape = CircleShape) {
    val context = LocalContext.current
    val request = remember(pkg) {
        pkg?.let {
            ImageRequest.Builder(context)
                .data("app-icon://$it")
                .crossfade(false)
                .build()
        }
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
        error = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    )
}

@Composable
private fun StoryPageSlot(pan: PageAnim, content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().panIn { pan.enter.value }) { content() }
}

@Composable
internal fun StoryPages(s: StoryState, data: RecapStoryData, time: RecapTime) {
    val p = s.pages
    Box(modifier = Modifier.fillMaxSize()) {
        if (visible(p[P_HEY])) StoryPageSlot(p[P_HEY]) { HeyPage(s, data) }
        if (visible(p[P_JOURNEY])) StoryPageSlot(p[P_JOURNEY]) { JourneyPage(s, data) }
        if (visible(p[P_PERIOD])) StoryPageSlot(p[P_PERIOD]) { PeriodPage(s, data, time) }
        if (visible(p[P_WEEKDAY])) StoryPageSlot(p[P_WEEKDAY]) { WeekdayPage(s, data) }
        if (visible(p[P_CATEGORY])) StoryPageSlot(p[P_CATEGORY]) { CategoryPage(s, data, time) }
        if (visible(p[P_APPS], p[P_APP])) StoryPageSlot(p[P_APPS]) { AppSequence(s, data) }
        if (visible(p[P_OP_TOP_FIVE], p[P_TOP_FIVE])) StoryPageSlot(p[P_OP_TOP_FIVE]) {
            TopFiveSequence(s, data, time)
        }
        if (visible(p[P_TILES], p[P_PEAK])) StoryPageSlot(p[P_TILES]) { PeakSequence(s, data, time) }
        if (visible(p[P_STREAK])) StoryPageSlot(p[P_STREAK]) { StreakPage(s, data) }
        if (visible(p[P_BUSIEST])) StoryPageSlot(p[P_BUSIEST]) { BusiestPage(s, data) }
        if (visible(p[P_SHIELDED])) StoryPageSlot(p[P_SHIELDED]) { ShieldedPage(s, data) }
        if (visible(p[P_PERSONA])) StoryPageSlot(p[P_PERSONA]) { PersonaPage(s, data) }
        if (visible(p[P_RECEIPT])) StoryPageSlot(p[P_RECEIPT]) { ReceiptPage(s, data) }
        if (visible(p[P_END])) StoryPageSlot(p[P_END]) { EndPage(s, data) }
    }
}

@Composable
private fun HeyPage(s: StoryState, data: RecapStoryData) {
    val geo = s.geo
    val anim = s.pages[P_HEY]
    val av = geo.avatar(P_HEY)
    val colors = LocalRecapColors.current
    Text(
        text = "Hey, ${data.name}!",
        style = MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.Bold,
            color = colors.text
        ),
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier = Modifier
            .fillMaxWidth()
            .at(0f, av[1] + av[2] / 2f + geo.dp(34f))
            .padding(horizontal = 24.dp)
            .graphicsLayer {
                val e = easeOutCubic(anim.enter.value)
                val x = easeInCubic(anim.exit.value)
                alpha = e * (1f - x)
                translationY = (1f - e) * 22.dp.toPx() - x * 36.dp.toPx()
            }
    )
}

@Composable
private fun JourneyPage(s: StoryState, data: RecapStoryData) {
    val geo = s.geo
    val anim = s.pages[P_JOURNEY]
    val drag = { s.dragX }
    val started = data.stats.firstTrackedDate
    val colors = LocalRecapColors.current
    val shapes = recapShapeFamily()

    val exitP = easeInCubic(anim.exit.value)
    val enterVal = anim.enter.value
    val enterP = easeOutCubic(enterVal)
    val enterSlideX = (1f - enterP) * geo.dp(80f)

    val infiniteTransition = rememberInfiniteTransition(label = "journeyPhoton")
    val photonProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "photonProgress"
    )

    val originTileSize = 135.dp
    val originShape = shapes.getOrElse(4) { shapes.first() }
    val highContrastText = if (colors.isDark) Color.Black else Color.White

    Box(
        modifier = Modifier
            .fillMaxSize()
            .slideAway { anim.exit.value }
    ) {
        val arcP = stagger(enterVal, 0, 4, length = 0.78f)
        val arcAlpha = easeOutCubic(arcP) * (1f - exitP)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = arcAlpha
                    translationX = enterSlideX + drag()
                }
        ) {
            val startPt = Offset(geo.dp(24f), geo.fy(630f))
            val endPt = Offset(geo.width - geo.dp(95f), geo.top + geo.dp(180f))
            val c1 = Offset(geo.width * 0.28f, geo.fy(570f))
            val c2 = Offset(geo.width * 0.65f, geo.top + geo.dp(240f))

            val path = Path().apply {
                moveTo(startPt.x, startPt.y)
                cubicTo(c1.x, c1.y, c2.x, c2.y, endPt.x, endPt.y)
            }

            drawPath(
                path = path,
                color = colors.container.copy(alpha = 0.55f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            val t = photonProgress
            val omt = 1f - t
            val px = omt * omt * omt * startPt.x + 3 * omt * omt * t * c1.x + 3 * omt * t * t * c2.x + t * t * t * endPt.x
            val py = omt * omt * omt * startPt.y + 3 * omt * omt * t * c1.y + 3 * omt * t * t * c2.y + t * t * t * endPt.y

            drawCircle(
                color = colors.accentTertiary,
                radius = 6.dp.toPx(),
                center = Offset(px, py)
            )
            drawCircle(
                color = colors.accentTertiary.copy(alpha = 0.35f),
                radius = 12.dp.toPx(),
                center = Offset(px, py)
            )
        }

        val milestoneP = stagger(enterVal, 1, 4, length = 0.78f)
        val milestoneEase = easeOutBack(milestoneP, overshoot = 1.25f)
        val milestoneScale = (0.75f + 0.25f * milestoneEase).coerceIn(0f, 1.15f)
        val milestoneAlpha = easeOutCubic(milestoneP) * (1f - exitP)

        Box(
            modifier = Modifier
                .at(geo.width - geo.dp(160f), geo.top + geo.dp(105f))
                .size(originTileSize)
                .graphicsLayer {
                    scaleX = milestoneScale
                    scaleY = milestoneScale
                    alpha = milestoneAlpha
                    translationX = enterSlideX + drag()
                }
                .clip(originShape)
                .background(colors.accentTertiary),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = started?.format(DateTimeFormatter.ofPattern("yyyy")) ?: "2024",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Black,
                        color = highContrastText
                    )
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = started?.format(DateTimeFormatter.ofPattern("d MMMM")) ?: "Day 1",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = highContrastText.copy(alpha = 0.85f)
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .at(0f, geo.top + geo.dp(105f))
                .padding(start = 24.dp)
                .graphicsLayer {
                    translationX = enterSlideX + drag()
                }
        ) {
            Text(
                text = "${data.name}, since day one,",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = colors.dim
                ),
                modifier = Modifier.textMotion(enterVal, 0, 4, riseDp = 16f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "The Lifetime Story",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                    color = colors.text
                ),
                modifier = Modifier.textMotion(enterVal, 1, 4, riseDp = 18f, length = 0.78f, exit = exitP)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(440f))
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    translationX = enterSlideX + drag()
                }
        ) {
            OdometerText(
                text = formatHoursMinutes(data.stats.allTimeMs),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 72.sp,
                    lineHeight = 76.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-2).sp,
                    color = colors.accent
                ),
                progress = { easeOutCubic(stagger(enterVal, 1, 4, length = 0.78f)) },
                modifier = Modifier.textMotion(enterVal, 1, 4, riseDp = 18f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "total lifetime hours across all screens",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.text
                ),
                modifier = Modifier.textMotion(enterVal, 2, 4, riseDp = 16f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Every focused minute accumulated since your very first session.",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Normal,
                    color = colors.dim
                ),
                modifier = Modifier.textMotion(enterVal, 3, 4, riseDp = 14f, length = 0.78f, exit = exitP)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PeriodPage(s: StoryState, data: RecapStoryData, time: RecapTime) {
    val geo = s.geo
    val anim = s.pages[P_PERIOD]
    val drag = { s.dragX }
    val colors = LocalRecapColors.current

    val exitP = easeInCubic(anim.exit.value)
    val enterVal = anim.enter.value
    val enterP = easeOutCubic(enterVal)
    val enterSlideX = (1f - enterP) * geo.dp(80f)

    val cx = geo.width / 2f
    val heroCy = geo.height * 0.44f
    val gaugeSize = 240.dp
    val highContrastText = if (colors.isDark) Color.Black else Color.White

    Box(
        modifier = Modifier
            .fillMaxSize()
            .slideAway { anim.exit.value }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.top + geo.dp(105f))
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    translationX = enterSlideX + drag()
                }
        ) {
            Text(
                text = "For this chapter,",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = colors.dim
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(enterVal, 0, 4, riseDp = 16f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = data.periodName,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                    color = colors.text
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(enterVal, 1, 4, riseDp = 18f, length = 0.78f, exit = exitP)
            )
        }

        val gaugeP = stagger(enterVal, 0, 4, length = 0.78f)
        val gaugeEase = easeOutBack(gaugeP, overshoot = 1.15f)
        val gaugeScale = (0.80f + 0.20f * gaugeEase).coerceIn(0f, 1.15f)
        val gaugeAlpha = easeOutCubic(gaugeP) * (1f - exitP)

        Box(
            modifier = Modifier
                .placedCenterAt(cx, heroCy)
                .size(gaugeSize)
                .graphicsLayer {
                    scaleX = gaugeScale
                    scaleY = gaugeScale
                    alpha = gaugeAlpha
                    translationX = enterSlideX + drag()
                },
            contentAlignment = Alignment.Center
        ) {
            val strokeW = with(LocalDensity.current) { 14.dp.toPx() }
            val targetFraction = (data.periodProgress / 100f).coerceIn(0f, 1f)
            val animatedProgress = (targetFraction * easeOutCubic(gaugeP)).coerceIn(0f, 1f)

            CircularWavyProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxSize(),
                color = colors.accent,
                trackColor = colors.container.copy(alpha = 0.45f),
                stroke = Stroke(width = strokeW, cap = StrokeCap.Round),
                trackStroke = Stroke(width = strokeW, cap = StrokeCap.Round),
                amplitude = { 1f },
                wavelength = 36.dp
            )

            val centerP = stagger(enterVal, 1, 4, length = 0.78f)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = easeOutCubic(centerP)
                    scaleX = (0.85f + 0.15f * easeOutBack(centerP, overshoot = 1.2f)).coerceIn(0f, 1.15f)
                    scaleY = (0.85f + 0.15f * easeOutBack(centerP, overshoot = 1.2f)).coerceIn(0f, 1.15f)
                }
            ) {
                OdometerText(
                    text = "${data.periodProgress}%",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 64.sp,
                        lineHeight = 66.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-2).sp,
                        color = colors.accent
                    ),
                    progress = { easeOutCubic(centerP) }
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Period passed",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.dim
                    )
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(540f))
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    translationX = enterSlideX + drag()
                }
        ) {
            OdometerText(
                text = formatHoursMinutes(data.stats.totalMs),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Black,
                    color = colors.text
                ),
                progress = { easeOutCubic(stagger(enterVal, 2, 4, length = 0.78f)) },
                modifier = Modifier.textMotion(enterVal, 2, 4, riseDp = 18f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Screen time logged so far",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = colors.dim
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(enterVal, 2, 4, riseDp = 16f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .textMotion(enterVal, 3, 4, riseDp = 14f, length = 0.78f, exit = exitP)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.accentTertiary)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "${daysLabel(data.stats.daysActive)} active · ${appsLabel(data.stats.appCount)} used",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = highContrastText
                    )
                )
            }
        }
    }
}

@Composable
private fun WeekdayPage(s: StoryState, data: RecapStoryData) {
    val geo = s.geo
    val anim = s.pages[P_WEEKDAY]
    val drag = { s.dragX }
    val day = weekdayName(data.stats.favouriteWeekday)
    val colors = LocalRecapColors.current
    val shapes = recapShapeFamily()

    val exitP = easeInCubic(anim.exit.value)
    val enterVal = anim.enter.value
    val enterP = easeOutCubic(enterVal)
    val enterSlideX = (1f - enterP) * geo.dp(80f)

    val infiniteTransition = rememberInfiniteTransition(label = "weekdaySway")
    val pendulumTilt by infiniteTransition.animateFloat(
        initialValue = -4.5f,
        targetValue = 4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pendulumTilt"
    )

    val heroCy = geo.height * 0.44f
    val crestCx = geo.width - geo.dp(40f)
    val highContrastText = if (colors.isDark) Color.Black else Color.White

    val density = LocalDensity.current
    val dayHeadingStyle = MaterialTheme.typography.displayMedium.copy(
        fontWeight = FontWeight.Black,
        letterSpacing = (-1.0).sp,
        color = colors.accent
    )
    val dayHeadingMeasurer = rememberTextMeasurer()
    val dayHeadingWidth = (geo.width * 0.56f - geo.dp(24f)).coerceAtLeast(geo.dp(80f))
    val dayHeadingFitStyle = remember(day, dayHeadingStyle, dayHeadingWidth, density) {
        val measured = dayHeadingMeasurer
            .measure(day, dayHeadingStyle, maxLines = 1, softWrap = false)
            .size.width
        if (measured > dayHeadingWidth && measured > 0) {
            dayHeadingStyle.copy(fontSize = dayHeadingStyle.fontSize * (dayHeadingWidth / measured))
        } else {
            dayHeadingStyle
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .slideAway { anim.exit.value }
    ) {
        val arcP = stagger(enterVal, 0, 5, length = 0.78f)
        val arcAlpha = easeOutCubic(arcP) * (1f - exitP)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = arcAlpha
                    translationX = enterSlideX + drag()
                }
        ) {
            val center = Offset(geo.width + geo.dp(20f), heroCy)
            val r1 = 140.dp.toPx()
            val r2 = 195.dp.toPx()
            val arcColor = colors.container.copy(alpha = 0.50f)

            drawCircle(
                color = arcColor,
                radius = r1,
                center = center,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(
                color = arcColor.copy(alpha = 0.30f),
                radius = r2,
                center = center,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            val angles = listOf(140.0, 165.0, 190.0, 215.0, 240.0, 265.0)
            angles.forEachIndexed { i, deg ->
                val rad = Math.toRadians(deg)
                val nodeX = center.x + (r2 * kotlin.math.cos(rad)).toFloat()
                val nodeY = center.y + (r2 * kotlin.math.sin(rad)).toFloat()
                val nodeColor = if (i % 2 == 0) colors.accentTertiary else colors.container
                drawCircle(
                    color = nodeColor,
                    radius = 10.dp.toPx(),
                    center = Offset(nodeX, nodeY)
                )
            }
        }

        val crestP = stagger(enterVal, 1, 5, length = 0.78f)
        val crestEase = easeOutBack(crestP, overshoot = 1.25f)
        val crestScale = (0.75f + 0.25f * crestEase).coerceIn(0f, 1.15f)
        val crestAlpha = easeOutCubic(crestP) * (1f - exitP)
        val crestShape = shapes.getOrElse(9) { shapes.first() }

        Box(
            modifier = Modifier
                .placedCenterAt(crestCx, heroCy)
                .size(185.dp)
                .graphicsLayer {
                    rotationZ = pendulumTilt
                    scaleX = crestScale
                    scaleY = crestScale
                    alpha = crestAlpha
                    translationX = enterSlideX + drag()
                }
                .clip(crestShape)
                .background(colors.accent),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = day.take(3),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Black,
                        color = highContrastText
                    )
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Peak Day",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = highContrastText.copy(alpha = 0.85f)
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth(0.56f)
                .at(0f, geo.top + geo.dp(105f))
                .padding(start = 24.dp)
                .graphicsLayer {
                    translationX = enterSlideX + drag()
                }
        ) {
            Text(
                text = "And this is the day you give it the most,",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = colors.dim
                ),
                modifier = Modifier.textMotion(enterVal, 0, 5, riseDp = 16f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = day,
                style = dayHeadingFitStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.textMotion(enterVal, 1, 5, riseDp = 18f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Every week, without fail.",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text
                ),
                modifier = Modifier.textMotion(enterVal, 2, 5, riseDp = 16f, length = 0.78f, exit = exitP)
            )
        }

        val hoursMs = data.stats.favouriteWeekdayMs
        val more = percentMore(hoursMs, data.stats.runnerUpWeekdayMs)

        Column(
            modifier = Modifier
                .fillMaxWidth(0.56f)
                .at(0f, geo.fy(540f))
                .padding(start = 24.dp)
                .graphicsLayer {
                    translationX = enterSlideX + drag()
                }
        ) {
            OdometerText(
                text = formatShort(hoursMs),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Black,
                    color = colors.text
                ),
                progress = { easeOutCubic(stagger(enterVal, 2, 5, length = 0.78f)) },
                modifier = Modifier.textMotion(enterVal, 2, 5, riseDp = 18f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(10.dp))
            if (more >= 0) {
                Box(
                    modifier = Modifier
                        .textMotion(enterVal, 3, 5, riseDp = 16f, length = 0.78f, exit = exitP)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accentTertiary)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "+$more% more than 2nd place",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = highContrastText
                        )
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            Text(
                text = if (more >= 0) "Your undeniable peak rhythm of the week." else "Nothing else came close.",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Normal,
                    color = colors.dim
                ),
                modifier = Modifier.textMotion(enterVal, 4, 5, riseDp = 14f, length = 0.78f, exit = exitP)
            )
        }
    }
}

@Composable
private fun CategoryPage(s: StoryState, data: RecapStoryData, time: RecapTime) {
    val geo = s.geo
    val anim = s.pages[P_CATEGORY]
    val drag = { s.dragX }
    val shares = data.stats.categories
    val hero = data.stats.heroCategory
    val heroCategory = hero?.category
    val colors = LocalRecapColors.current
    val heroColor = heroCategory?.let { recapCategoryColor(it) } ?: colors.accent

    val categoryApps = remember(data.stats, heroCategory) {
        if (heroCategory != null) {
            val matched = data.stats.topApps.filter { it.category == heroCategory }
            if (matched.isNotEmpty()) matched.take(5)
            else data.stats.topApps.take(4)
        } else {
            data.stats.topApps.take(4)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CategoryBigPieCorner(
            shares = shares,
            hero = hero,
            enter = anim.enter.value,
            exit = anim.exit.value,
            geo = geo,
            colors = colors,
            modifier = Modifier.align(Alignment.BottomEnd)
        )

        val n = 5
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.top + geo.dp(105f))
                .padding(horizontal = 24.dp)
        ) {
            Text(
                "Most of your time went to",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = colors.dim
                ),
                modifier = Modifier.lineMotion(anim, 0, n, enterFromDp = 60f, drag = drag)
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.lineMotion(anim, 1, n, enterFromDp = 60f, drag = drag)
            ) {
                if (heroCategory != null) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(recapShapeOf(heroCategory.id))
                            .background(heroColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = appCategoryIcon(heroCategory),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Text(
                    text = heroCategory?.label ?: "No Category",
                    style = MaterialTheme.typography.displaySmall.copy(
                        color = heroColor
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            if (hero != null) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.lineMotion(anim, 2, n, enterFromDp = 60f, drag = drag)
                ) {
                    OdometerText(
                        "${(hero.fraction * 100).roundToInt()}%",
                        style = MaterialTheme.typography.displayLarge.copy(
                            color = heroColor
                        ),
                        progress = { stagger(anim.enter.value, 2, n) }
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${formatHoursMinutes(hero.totalMs)} total",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.dim
                        ),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Text(
                    "${appsLabel(hero.appCount)} tracked in this category",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.dim
                    ),
                    modifier = Modifier.lineMotion(anim, 3, n, enterFromDp = 60f, drag = drag)
                )
            }
        }

        CategoryAppScatter(
            apps = categoryApps,
            heroColor = heroColor,
            enter = anim.enter.value,
            exit = anim.exit.value,
            geo = geo,
            colors = colors,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun CategoryBigPieCorner(
    shares: List<RecapCategoryShare>,
    hero: RecapCategoryShare?,
    enter: Float,
    exit: Float,
    geo: StoryGeometry,
    colors: RecapColors,
    modifier: Modifier = Modifier
) {
    if (shares.isEmpty()) return

    val visibleSlices = remember(shares) { shares.filter { it.fraction > 0f } }
    val sliceColors = visibleSlices.associate { it.category to recapCategoryColor(it.category) }
    val heroFraction = hero?.fraction ?: visibleSlices.firstOrNull()?.fraction ?: 0.5f

    val heroSweep = heroFraction * 360f
    val heroMidAngle = heroSweep / 2f

    val targetPointingAngle = 215f
    val targetRotation = targetPointingAngle - heroMidAngle

    val spinRevolutions = 540f
    val startRotation = targetRotation - spinRevolutions
    val spinEasing = CubicBezierEasing(0.12f, 0.95f, 0.22f, 1f)
    val enterP = spinEasing.transform(enter.coerceIn(0f, 1f))
    val currentRotation = startRotation + (spinRevolutions * enterP)

    val chartSize = geo.dp(390f)
    val exitP = easeInCubic(exit)
    val exitScale = (1f - exitP * 0.4f).coerceAtLeast(0.01f)
    val exitAlpha = (1f - exitP).coerceIn(0f, 1f)

    val trackColor = colors.container.copy(alpha = 0.50f)

    Box(
        modifier = modifier
            .offset(x = 60.dp, y = 60.dp)
            .size(with(LocalDensity.current) { chartSize.toDp() })
            .graphicsLayer {
                scaleX = exitScale
                scaleY = exitScale
                alpha = enter.coerceIn(0f, 1f) * exitAlpha
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 42.dp.toPx()
            val radius = (size.minDimension - strokeW) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            drawCircle(
                color = trackColor,
                radius = radius,
                center = center,
                style = Stroke(strokeW)
            )

            val gap = if (visibleSlices.size > 1) 16f else 0f
            var currentAngle = currentRotation

            visibleSlices.forEach { share ->
                val sliceSweep = share.fraction * 360f * enterP
                if (sliceSweep > 1.5f) {
                    val sweep = (sliceSweep - gap).coerceAtLeast(1.5f)
                    val color = sliceColors[share.category] ?: Color.Gray
                    drawArc(
                        color = color,
                        startAngle = currentAngle + gap / 2f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
                currentAngle += sliceSweep
            }
        }
    }
}

@Composable
private fun CategoryAppScatter(
    apps: List<RecapApp>,
    heroColor: Color,
    enter: Float,
    exit: Float,
    geo: StoryGeometry,
    colors: RecapColors,
    modifier: Modifier = Modifier
) {
    if (apps.isEmpty()) return

    val anchorOffsets = listOf(
        Offset(geo.dp(24f), geo.fy(340f)),
        Offset(geo.width * 0.44f, geo.fy(395f)),
        Offset(geo.dp(28f), geo.fy(450f)),
        Offset(geo.width * 0.46f, geo.fy(505f)),
        Offset(geo.dp(36f), geo.fy(565f))
    )

    val scaleAnims = remember(apps.size) { List(apps.size) { Animatable(0f) } }

    LaunchedEffect(enter > 0.25f) {
        if (enter > 0.25f) {
            scaleAnims.forEachIndexed { index, anim ->
                launch {
                    delay(index * 90L + 120L)
                    anim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.65f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        } else {
            scaleAnims.forEach { it.snapTo(0f) }
        }
    }

    val exitP = easeInCubic(exit)
    val exitFactor = (1f - exitP).coerceIn(0f, 1f)

    Box(modifier = modifier) {
        apps.take(anchorOffsets.size).forEachIndexed { index, app ->
            val pos = anchorOffsets[index]
            val scale = (scaleAnims.getOrNull(index)?.value ?: 0f) * exitFactor
            val alpha = exitFactor.coerceIn(0f, 1f)

            if (scale > 0.01f) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .at(pos.x, pos.y)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        }
                ) {
                    RecapIcon(
                        pkg = app.packageName,
                        shape = recapShapeOf(app.packageName),
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.widthIn(max = 160.dp)) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.text
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatShort(app.totalMs),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = colors.dim
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppSequence(s: StoryState, data: RecapStoryData) {
    val geo = s.geo
    val spinAnim = s.pages[P_APPS]
    val reveal = s.pages[P_APP]
    val apps = data.apps
    val hero = data.heroApp ?: return
    val n = apps.size.coerceAtLeast(1)
    val heroIndex = 3 * n
    val d = geo.dp(229f)
    val pitch = geo.dp(254f)
    val colCx = geo.width / 2f + d / 2f
    val heroEndD = geo.dp(132f)
    val heroEndCx = geo.dp(40f) + heroEndD / 2f
    val heroEndCy = geo.fy(381f) + heroEndD / 2f
    val density = LocalDensity.current
    val discDp = with(density) { d.toDp() }
    val colors = LocalRecapColors.current
    val glow = colors.accent
    val iconPkgs = remember(apps, hero) { apps.map { it.packageName } + hero.packageName }
    val icons = rememberRecapIconDrawables(iconPkgs)

    fun heroCenter(): FloatArray {
        val m = s.heroApp.value
        val startCy = geo.height / 2f + (heroIndex - s.spin.value) * pitch
        return floatArrayOf(lerpF(colCx, heroEndCx, m), lerpF(startCy, heroEndCy, m), lerpF(d, heroEndD, m))
    }

    Box(modifier = Modifier.fillMaxSize().slideAway { reveal.exit.value }) {
        if (visible(spinAnim)) {
            Text(
                "Again\nand\nagain",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 42.sp,
                    color = colors.text
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .at(0f, geo.top + geo.dp(118f))
                    .padding(horizontal = 24.dp)
                    .lineMotion(spinAnim, 0, 2, exitToDp = -140f)
            )
            Text(
                "this\napp..",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 50.sp,
                    color = colors.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .at(0f, geo.fy(578f))
                    .padding(horizontal = 24.dp)
                    .lineMotion(spinAnim, 1, 2, exitToDp = -140f)
            )
            val first by remember { derivedStateOf { kotlin.math.floor(s.spin.value).toInt() - 3 } }
            for (j in first..first + 6) {
                if (j == heroIndex) continue
                key(j) {
                    val app = apps[Math.floorMod(j, n)]
                    LoadedRecapIcon(
                        drawable = icons[app.packageName],
                        shape = recapShapeOf(app.packageName),
                        modifier = Modifier
                            .requiredSize(discDp)
                            .at(0f, 0f)
                            .graphicsLayer {
                                val e = easeOutCubic(spinAnim.enter.value)
                                val x = easeInCubic(spinAnim.exit.value)
                                translationX = colCx - d / 2f + (1f - e) * geo.dp(120f) + x * geo.width * 0.6f
                                translationY = geo.height / 2f + (j - s.spin.value) * pitch - d / 2f
                                alpha = e * (1f - x)
                            }
                    )
                }
            }
        }

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val g = s.spinGlow.value
                    if (g <= 0f || g >= 1f || s.heroApp.value > 0.6f) return@drawBehind
                    val c = heroCenter()
                    for (k in 0 until 3) {
                        val t = ((g - k * 0.16f) / 0.68f).coerceIn(0f, 1f)
                        if (t <= 0f || t >= 1f) continue
                        drawCircle(
                            glow,
                            radius = c[2] / 2f * (1f + 0.9f * easeOutCubic(t)),
                            center = Offset(c[0], c[1]),
                            style = Stroke(width = geo.dp(5f) * (1f - t) + 1f),
                            alpha = 0.7f * (1f - t)
                        )
                    }
                }
        )

        if (visible(reveal)) AppReveal(s, hero, reveal, heroEndCx, heroEndCy, heroEndD)

        LoadedRecapIcon(
            drawable = icons[hero.packageName],
            shape = recapShapeOf(hero.packageName),
            modifier = Modifier
                .requiredSize(discDp)
                .at(0f, 0f)
                .graphicsLayer {
                    val c = heroCenter()
                    val pulse = 1f + 0.07f * sin(PI.toFloat() * s.spinGlow.value.coerceIn(0f, 0.5f) * 2f)
                    val k = c[2] / d * pulse
                    translationX = c[0] - d / 2f + (1f - easeOutCubic(spinAnim.enter.value)) * geo.dp(120f)
                    translationY = c[1] - d / 2f
                    scaleX = k
                    scaleY = k
                    alpha = easeOutCubic(spinAnim.enter.value)
                }
        )
    }
}

@Composable
private fun AppReveal(s: StoryState, hero: RecapApp, anim: PageAnim, cx: Float, cy: Float, d: Float) {
    val geo = s.geo
    val density = LocalDensity.current
    val drag = { s.dragX }
    val n = 5
    val colors = LocalRecapColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .at(0f, geo.top + geo.dp(105f))
            .padding(horizontal = 24.dp)
    ) {
        Text(
            "Recognize\nthis one?",
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Bold,
                color = colors.text
            ),
            modifier = Modifier.lineMotion(anim, 0, n, enterFromDp = 90f, drag = drag)
        )
        Text(
            "that's where the hours went this ${if (hero.daysUsed == 1) "day" else "month"}",
            style = MaterialTheme.typography.titleMedium.copy(color = colors.dim),
            modifier = Modifier
                .padding(top = 4.dp)
                .lineMotion(anim, 1, n, enterFromDp = 90f, drag = drag)
        )
    }

    val tagD = geo.dp(46f)
    val endCx = cx + geo.dp(96f)
    val endCy = cy - geo.dp(72f)
    val catColor = recapCategoryColor(hero.category)
    Box(
        modifier = Modifier
            .requiredSize(with(density) { tagD.toDp() })
            .at(0f, 0f)
            .graphicsLayer {
                val t = stagger(anim.enter.value, 2, n)
                val e = easeOutCubic(t)
                translationX = lerpF(cx, endCx, e) - tagD / 2f + drag()
                translationY = lerpF(cy, endCy, e) - tagD / 2f
                rotationZ = -30f * e
                val k = 0.85f + 0.15f * e
                scaleX = k
                scaleY = k
                alpha = (t * 2.5f).coerceAtMost(1f)
            }
            .clip(recapShapeOf(hero.category.id))
            .background(catColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = appCategoryIcon(hero.category),
            contentDescription = hero.category.label,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .at(0f, cy + d / 2f + geo.dp(10f))
            .padding(horizontal = 24.dp)
    ) {
        Text(
            hero.appName,
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.ExtraBold,
                color = colors.text
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .lineMotion(anim, 3, n, enterFromDp = 90f, drag = drag)
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.lineMotion(anim, 4, n, enterFromDp = 90f, drag = drag)
        ) {
            OdometerText(
                formatShort(hero.totalMs),
                MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.accent
                ),
                progress = { stagger(anim.enter.value, 4, n) }
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "· ${daysLabel(hero.daysUsed)}",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.text
                )
            )
        }
    }
}

private data class OpeningAppConfig(
    val targetCxRel: Float,
    val targetCyRel: Float,
    val sizeDp: Float,
    val chipCxRel: Float,
    val chipCyRel: Float
)

private val OpeningAppConfigs = listOf(
    OpeningAppConfig(targetCxRel = 0.04f, targetCyRel = 0.44f, sizeDp = 175f, chipCxRel = 0.24f, chipCyRel = 0.28f),
    OpeningAppConfig(targetCxRel = 0.40f, targetCyRel = 0.67f, sizeDp = 180f, chipCxRel = 0.21f, chipCyRel = 0.79f),
    OpeningAppConfig(targetCxRel = 0.88f, targetCyRel = 0.55f, sizeDp = 135f, chipCxRel = 0.78f, chipCyRel = 0.67f),
    OpeningAppConfig(targetCxRel = 0.80f, targetCyRel = 0.35f, sizeDp = 95f, chipCxRel = 0.86f, chipCyRel = 0.26f),
    OpeningAppConfig(targetCxRel = 0.48f, targetCyRel = 0.28f, sizeDp = 70f, chipCxRel = 0.60f, chipCyRel = 0.20f)
)

private fun openingChipShape(index: Int): Shape = when (index) {
    0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 4.dp)
    1 -> RoundedCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    2 -> RoundedCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    3 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 4.dp)
    4 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 4.dp)
    else -> RoundedCornerShape(16.dp)
}

private data class TopFiveRankConfig(
    val iconSizeDp: Float,
    val rankFontSizeSp: Float
)

private val TopFiveRankConfigs = listOf(
    TopFiveRankConfig(iconSizeDp = 88f, rankFontSizeSp = 70f),
    TopFiveRankConfig(iconSizeDp = 76f, rankFontSizeSp = 62f),
    TopFiveRankConfig(iconSizeDp = 66f, rankFontSizeSp = 54f),
    TopFiveRankConfig(iconSizeDp = 56f, rankFontSizeSp = 46f),
    TopFiveRankConfig(iconSizeDp = 46f, rankFontSizeSp = 38f)
)

@Composable
private fun rememberTopAppsShapes(apps: List<RecapApp>, periodName: String): List<Shape> {
    val family = recapShapeFamily()
    return remember(apps, periodName) {
        val seed = kotlin.math.abs(periodName.hashCode() * 31 + apps.fold(0) { acc, a -> acc * 31 + a.packageName.hashCode() })
        val shuffled = family.shuffled(java.util.Random(seed.toLong()))
        apps.mapIndexed { index, app ->
            shuffled.getOrElse(index) {
                family[Math.floorMod(app.packageName.hashCode(), family.size)]
            }
        }
    }
}

@Composable
private fun TopFiveSequence(s: StoryState, data: RecapStoryData, time: RecapTime) {
    val geo = s.geo
    val opAnim = s.pages[P_OP_TOP_FIVE]
    val listAnim = s.pages[P_TOP_FIVE]
    val drag = { s.dragX }
    val colors = LocalRecapColors.current
    val topApps = data.stats.topApps.take(5)
    val appShapes = rememberTopAppsShapes(topApps, data.periodName)

    val morphT = easeInOutCubic(listAnim.enter.value.coerceIn(0f, 1f))

    val screenCenterX = geo.width / 2f
    val screenCenterY = geo.height / 2f

    val listIconCenters = remember(geo.width, geo.height, geo.top) {
        val listStartY = geo.top + geo.dp(142f)
        val availableH = (geo.height - geo.dp(70f) - listStartY).coerceAtLeast(geo.dp(440f))
        val totalIconsH = geo.dp(88f + 76f + 66f + 56f + 46f)
        val dynamicGap = ((availableH - totalIconsH) / 4.2f).coerceIn(geo.dp(28f), geo.dp(42f))

        val gaps = listOf(
            dynamicGap * 1.15f,
            dynamicGap * 1.05f,
            dynamicGap * 0.95f,
            dynamicGap * 0.85f
        )

        var curY = listStartY
        TopFiveRankConfigs.mapIndexed { index, cfg ->
            val iconSize = geo.dp(cfg.iconSizeDp)
            val iconCx = geo.dp(48f + cfg.iconSizeDp / 2f)
            val iconCy = curY + iconSize / 2f
            val gap = if (index < gaps.size) gaps[index] else 0f
            curY += iconSize + gap
            Offset(iconCx, iconCy)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .slideAway { listAnim.exit.value }
    ) {
        if (morphT < 0.99f) {
            val bgSeed = remember(data.periodName) { kotlin.math.abs(data.periodName.hashCode()) }
            val shapeFamily = recapShapeFamily()
            val bgShapes = remember(bgSeed, shapeFamily) {
                val pool = listOf(
                    shapeFamily[3 % shapeFamily.size],
                    shapeFamily[7 % shapeFamily.size],
                    shapeFamily[0 % shapeFamily.size],
                    shapeFamily[8 % shapeFamily.size],
                    shapeFamily[9 % shapeFamily.size],
                    shapeFamily[5 % shapeFamily.size]
                )
                listOf(
                    pool[bgSeed % pool.size],
                    pool[(bgSeed + 1) % pool.size],
                    pool[(bgSeed + 2) % pool.size],
                    pool[(bgSeed + 3) % pool.size]
                )
            }

            val bgEnterP = easeOutCubic(opAnim.enter.value)
            val bgAlpha = ((1f - morphT) * bgEnterP).coerceIn(0f, 1f)
            val blobPrimary = colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.22f)
            val blobSecondary = colors.accentSecondary.copy(alpha = if (colors.isDark) 0.12f else 0.18f)

            val bgCorners = listOf(
                Offset(geo.width * 0.16f, geo.height * 0.05f),
                Offset(geo.width * 0.90f, geo.height * 0.05f),
                Offset(geo.width * 0.88f, geo.height * 0.90f),
                Offset(geo.width * 0.10f, geo.height * 0.94f)
            )
            val bgSizes = listOf(240.dp, 230.dp, 270.dp, 240.dp)
            val bgColors = listOf(blobPrimary, blobSecondary, blobPrimary, blobSecondary)
            val bgScale = (0.25f + 0.75f * bgEnterP).coerceIn(0f, 1.2f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = bgAlpha }
            ) {
                bgCorners.forEachIndexed { i, dest ->
                    val deltaX = dest.x - screenCenterX
                    val deltaY = dest.y - screenCenterY
                    val targetRadius = hypot(deltaX, deltaY)
                    val targetAngle = atan2(deltaY, deltaX)

                    val spiralTwist = 2.1f
                    val currentRadius = targetRadius * bgEnterP
                    val currentAngle = targetAngle + (1f - bgEnterP) * spiralTwist

                    val curCx = screenCenterX + currentRadius * cos(currentAngle)
                    val curCy = screenCenterY + currentRadius * sin(currentAngle)
                    val curRotation = (1f - bgEnterP) * -120f

                    Box(
                        modifier = Modifier
                            .placedCenterAt(curCx, curCy)
                            .size(bgSizes[i])
                            .graphicsLayer {
                                scaleX = bgScale
                                scaleY = bgScale
                                rotationZ = curRotation
                            }
                            .clip(bgShapes[i])
                            .background(bgColors[i])
                    )
                }
            }
        }

        val headerY = lerpF(geo.height * 0.455f - geo.dp(48f), geo.top + geo.dp(36f), morphT)
        val alignBias = lerpF(0f, -1f, morphT)
        val startPad = lerpF(0f, 24f, morphT).dp

        Column(
            horizontalAlignment = BiasAlignment.Horizontal(alignBias),
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, headerY)
                .padding(start = startPad)
                .graphicsLayer { translationX = drag() }
        ) {
            Text(
                text = "Here is your",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Medium,
                    color = colors.text
                ),
                modifier = Modifier.graphicsLayer {
                    val p = stagger(opAnim.enter.value, 0, 5)
                    alpha = easeOutCubic(p)
                    translationY = (1f - easeOutCubic(p)) * 20.dp.toPx()
                }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "TOP 5",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = lerpF(54f, 44f, morphT).sp,
                    letterSpacing = (-1.5).sp,
                    color = colors.text
                ),
                modifier = Modifier.graphicsLayer {
                    val p = stagger(opAnim.enter.value, 1, 5)
                    alpha = easeOutCubic(p)
                    translationY = (1f - easeOutCubic(p)) * 20.dp.toPx()
                }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "In ${data.periodName}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = colors.text.copy(alpha = 0.85f)
                ),
                modifier = Modifier.graphicsLayer {
                    val p = stagger(opAnim.enter.value, 2, 5)
                    alpha = easeOutCubic(p)
                    translationY = (1f - easeOutCubic(p)) * 20.dp.toPx()
                }
            )
        }

        if (morphT < 0.99f) {
            topApps.forEachIndexed { index, app ->
                val config = OpeningAppConfigs.getOrNull(index) ?: return@forEachIndexed
                val chipShape = openingChipShape(index)

                val entranceStep = (topApps.size - 1) - index
                val chipP = stagger(opAnim.enter.value, entranceStep + 1, 7)
                val chipE = easeOutBack(chipP, overshoot = 1.25f)
                val chipAlpha = (chipE * (1f - morphT)).coerceIn(0f, 1f)

                val t = time.sway + index * 1.5f
                val floatX = sin(t * 1.2f) * geo.dp(3.5f)
                val floatY = cos(t * 1.4f) * geo.dp(4.5f)

                val chipDestX = config.chipCxRel * geo.width + floatX
                val chipDestY = config.chipCyRel * geo.height + floatY

                Box(
                    modifier = Modifier
                        .placedCenterAt(chipDestX, chipDestY)
                        .graphicsLayer {
                            alpha = chipAlpha
                            scaleX = (0.65f + 0.35f * chipE).coerceIn(0f, 1.2f)
                            scaleY = (0.65f + 0.35f * chipE).coerceIn(0f, 1.2f)
                            translationX = drag()
                        }
                        .clip(chipShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = formatHoursMinutes(app.totalMs).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        )
                    }
                }
            }
        }

        if (morphT > 0.01f) {
            val rankColor = MaterialTheme.colorScheme.primary.copy(alpha = if (colors.isDark) 0.48f else 0.32f)
            val textSlideProgress = easeOutCubic(((morphT - 0.15f) / 0.85f).coerceIn(0f, 1f))
            val textAlpha = textSlideProgress

            topApps.forEachIndexed { index, app ->
                val rank = index + 1
                val catColor = recapCategoryColor(app.category)
                val rankCfg = TopFiveRankConfigs.getOrElse(index) { TopFiveRankConfigs.last() }
                val center = listIconCenters.getOrElse(index) { Offset.Zero }

                val rankNumberX = center.x - geo.dp(rankCfg.iconSizeDp) / 2f - geo.dp(4f)
                Box(
                    modifier = Modifier
                        .placedCenterAt(rankNumberX, center.y)
                        .graphicsLayer {
                            alpha = textAlpha
                            translationX = (1f - textSlideProgress) * -20.dp.toPx() + drag()
                        }
                ) {
                    Text(
                        text = "$rank",
                        style = TextStyle(
                            fontSize = rankCfg.rankFontSizeSp.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = MaterialTheme.typography.displayLarge.fontFamily
                        ),
                        color = rankColor
                    )
                }

                val detailsLeftX = center.x + geo.dp(rankCfg.iconSizeDp) / 2f + geo.dp(16f)
                Box(
                    modifier = Modifier
                        .at(detailsLeftX, center.y - geo.dp(if (index == 0) 36f else 32f))
                        .graphicsLayer {
                            alpha = textAlpha
                            translationX = (1f - textSlideProgress) * 36.dp.toPx() + drag()
                        }
                        .fillMaxWidth()
                        .padding(end = 24.dp)
                ) {
                    Column {
                        Text(
                            text = app.appName,
                            style = (if (index == 0) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium).copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.text
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = formatHoursMinutes(app.totalMs).uppercase(),
                            style = (if (index == 0) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall).copy(
                                fontWeight = FontWeight.Black,
                                fontSize = if (index == 0) 22.sp else 19.sp,
                                color = colors.text,
                                letterSpacing = (-0.5).sp
                            )
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(catColor)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = app.category.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = colors.dim,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }
            }
        }

        topApps.forEachIndexed { index, app ->
            val config = OpeningAppConfigs.getOrNull(index) ?: return@forEachIndexed
            val shape = appShapes.getOrElse(index) { recapShapeOf(app.packageName) }
            val rankCfg = TopFiveRankConfigs.getOrElse(index) { TopFiveRankConfigs.last() }

            val destX = config.targetCxRel * geo.width
            val destY = config.targetCyRel * geo.height
            val deltaX = destX - screenCenterX
            val deltaY = destY - screenCenterY
            val targetRadius = hypot(deltaX, deltaY)
            val targetAngle = atan2(deltaY, deltaX)

            val entranceStep = (topApps.size - 1) - index
            val p = stagger(opAnim.enter.value, entranceStep, 6)
            val e = easeOutCubic(p)
            val popScale = easeOutBack(p, overshoot = 1.35f)

            val spiralTwist = 2.1f
            val currentRadius = targetRadius * e
            val currentAngle = targetAngle + (1f - e) * spiralTwist

            val t = time.sway + index * 1.5f
            val floatX = sin(t * 1.2f) * geo.dp(3.5f)
            val floatY = cos(t * 1.4f) * geo.dp(4.5f)

            val opCx = screenCenterX + currentRadius * cos(currentAngle)
            val opCy = screenCenterY + currentRadius * sin(currentAngle)
            val opRotation = (1f - e) * -90f

            val listCenter = listIconCenters.getOrElse(index) { Offset(screenCenterX, screenCenterY) }

            val currentCx = lerpF(opCx + floatX * (1f - morphT), listCenter.x, morphT)
            val currentCy = lerpF(opCy + floatY * (1f - morphT), listCenter.y, morphT)
            val currentSizeDp = lerpF(config.sizeDp * popScale, rankCfg.iconSizeDp, morphT)
            val currentRotation = lerpF(opRotation, 0f, morphT)

            Box(
                modifier = Modifier
                    .placedCenterAt(currentCx, currentCy)
                    .graphicsLayer {
                        alpha = e.coerceIn(0f, 1f)
                        rotationZ = currentRotation
                        translationX = drag()
                    }
                    .size(currentSizeDp.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                RecapIcon(
                    pkg = app.packageName,
                    shape = shape,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

private const val TileTilt = -30f
private const val TileCols = 2
private const val TileRows = 3

@Composable
private fun PeakSequence(s: StoryState, data: RecapStoryData, time: RecapTime) {
    val geo = s.geo
    val tilesAnim = s.pages[P_TILES]
    val peakAnim = s.pages[P_PEAK]
    val drag = { s.dragX }
    val colors = LocalRecapColors.current
    val apps = data.apps.ifEmpty { data.stats.topApps }
    val hero = data.heroApp ?: apps.firstOrNull() ?: return
    val stats = data.stats
    val peak = stats.peakHour
    val density = LocalDensity.current

    val morphT = peakAnim.enter.value.coerceIn(0f, 1f)

    val iconBase = geo.dp(135f)
    val colPitch = geo.dp(184f)
    val rowPitch = geo.dp(184f)
    val iconDp = with(density) { iconBase.toDp() }
    val driftPx = geo.dp(150f)
    val cx = geo.width / 2f
    val cy = geo.height / 2f
    val rad = Math.toRadians(TileTilt.toDouble())
    val cosT = cos(rad).toFloat()
    val sinT = sin(rad).toFloat()

    fun columnEnter(c: Int): Float =
        easeOutCubic(stagger(tilesAnim.enter.value, c + TileCols, 2 * TileCols + 1, length = 0.7f))

    fun column(c: Int): Float {
        val dir = if (c % 2 == 0) -1f else 1f
        return dir * driftPx * (1f - s.gridDrift.value) + (1f - columnEnter(c)) * dir * geo.height * 1.3f
    }

    fun enterX(c: Int): Float = (1f - columnEnter(c)) * geo.width * 0.9f

    val peakIconSize = geo.dp(84f)
    val peakCx = geo.width - geo.dp(24f) - peakIconSize / 2f
    val peakCy = geo.top + geo.dp(88f) + peakIconSize / 2f

    val gy = column(0)
    val gridHeroCx = cx - gy * sinT + enterX(0) * (1f - morphT)
    val gridHeroCy = cy + gy * cosT
    val pulse = 1f + 0.12f * sin(PI.toFloat() * s.gridPick.value)

    val currentIconCx = lerpF(gridHeroCx, peakCx, morphT)
    val currentIconCy = lerpF(gridHeroCy, peakCy, morphT)
    val currentRotation = lerpF(TileTilt, 0f, morphT)
    val currentScale = lerpF(iconBase * pulse / peakIconSize, 1f, morphT)
    val heroAlpha = easeOutCubic(stagger(tilesAnim.enter.value, TileCols, 2 * TileCols + 1, length = 0.7f))

    val tilesOutAlpha = ((1f - morphT / 0.40f)).coerceIn(0f, 1f)
    val tilesOutSlideY = (morphT / 0.40f).coerceIn(0f, 1f) * geo.dp(16f)

    val peakEnterP = easeOutCubic(((morphT - 0.22f) / 0.78f).coerceIn(0f, 1f))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .slideAway { peakAnim.exit.value }
    ) {
        if (morphT < 0.99f) {
            val gridAlpha = (1f - morphT * 1.8f).coerceIn(0f, 1f)
            val n = apps.size.coerceAtLeast(1)

            if (gridAlpha > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = gridAlpha }
                ) {
                    for (c in -TileCols..TileCols) for (r in -TileRows..TileRows) {
                        if (c == 0 && r == 0) continue
                        val slot = (c + TileCols) * (2 * TileRows + 1) + (r + TileRows)
                        val app = apps[Math.floorMod(slot - (TileCols * (2 * TileRows + 1) + TileRows), n)]
                        key(c, r) {
                            RecapIcon(
                                pkg = app.packageName,
                                shape = recapShapeOf(app.packageName),
                                modifier = Modifier
                                    .requiredSize(iconDp)
                                    .at(0f, 0f)
                                    .graphicsLayer {
                                        val gx = c * colPitch
                                        val gyRow = (r + if (c % 2 != 0) 0.5f else 0f) * rowPitch + column(c)
                                        translationX = cx + gx * cosT - gyRow * sinT - iconBase / 2f + enterX(c)
                                        translationY = cy + gx * sinT + gyRow * cosT - iconBase / 2f
                                        rotationZ = TileTilt
                                        val dist = hypot(c.toFloat(), r.toFloat()) / 4f
                                        val p = ((s.gridPick.value - (1f - dist) * 0.35f) / 0.65f).coerceIn(0f, 1f)
                                        val k = 1f - 0.35f * easeInCubic(p)
                                        scaleX = k
                                        scaleY = k
                                        alpha = 1f - p
                                    }
                            )
                        }
                    }
                }
            }

            if (tilesOutAlpha > 0.001f) {
                val pickProgress = easeInOutCubic(s.gridPick.value)
                val teaserAlpha = ((1f - pickProgress * 2.2f).coerceIn(0f, 1f) * tilesOutAlpha)
                val revealAlpha = (((pickProgress - 0.35f) / 0.65f).coerceIn(0f, 1f) * tilesOutAlpha)
                val revealSlideY = (1f - easeOutCubic(((pickProgress - 0.35f) / 0.65f).coerceIn(0f, 1f))) * geo.dp(16f)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .at(0f, geo.fy(590f))
                        .padding(horizontal = 24.dp)
                        .graphicsLayer {
                            translationY = tilesOutSlideY
                            translationX = drag()
                        }
                ) {
                    if (teaserAlpha > 0.001f) {
                        Column(
                            modifier = Modifier.graphicsLayer { alpha = teaserAlpha }
                        ) {
                            Text(
                                "When your day\nreaches its peak...",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.text
                                ),
                                modifier = Modifier.lineMotion(tilesAnim, 0, 2, enterFromDp = 120f)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "which app rules the clock?",
                                style = MaterialTheme.typography.titleLarge.copy(color = colors.dim),
                                modifier = Modifier.lineMotion(tilesAnim, 1, 2, enterFromDp = 120f)
                            )
                        }
                    }

                    if (revealAlpha > 0.001f) {
                        Column(
                            modifier = Modifier.graphicsLayer {
                                alpha = revealAlpha
                                translationY = revealSlideY
                            }
                        ) {
                            Text(
                                "It's ${hero.appName}.",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.text
                                )
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Dominating your daily rhythm.",
                                style = MaterialTheme.typography.titleMedium.copy(color = colors.dim)
                            )
                        }
                    }
                }
            }
        }

        RecapIcon(
            pkg = hero.packageName,
            shape = recapShapeOf(hero.packageName),
            modifier = Modifier
                .requiredSize(with(density) { peakIconSize.toDp() })
                .at(0f, 0f)
                .graphicsLayer {
                    translationX = currentIconCx - peakIconSize / 2f + drag()
                    translationY = currentIconCy - peakIconSize / 2f
                    scaleX = currentScale
                    scaleY = currentScale
                    rotationZ = currentRotation
                    alpha = heroAlpha
                }
        )

        if (peakEnterP > 0.001f) {
            val contentAlpha = peakEnterP
            val topTextSlideX = (1f - peakEnterP) * -geo.dp(24f)
            val slideY = (1f - peakEnterP) * geo.dp(24f)

            val maxTextWidth = (peakCx - peakIconSize / 2f - geo.dp(36f)).coerceAtLeast(geo.dp(140f))
            Column(
                modifier = Modifier
                    .at(geo.dp(24f), geo.top + geo.dp(88f))
                    .widthIn(max = with(density) { maxTextWidth.toDp() })
                    .graphicsLayer {
                        alpha = contentAlpha
                        translationX = topTextSlideX + drag()
                    }
            ) {
                Text(
                    text = hero.appName,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.text
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${formatShort(hero.totalMs)} with it this period",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.dim,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .at(0f, geo.fy(300f))
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        alpha = contentAlpha
                        translationY = slideY
                        translationX = drag()
                    }
            ) {
                if (peak >= 0 && stats.hourMs.isNotEmpty()) {
                    val sharePct = (
                        stats.peakHourMs.toFloat() / stats.totalMs.coerceAtLeast(1L) * 100f
                        ).coerceIn(0f, 100f)

                    OdometerText(
                        hourLabel(peak),
                        MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.accent
                        ),
                        progress = { s.hours.value }
                    )
                    Text(
                        "${formatShort(stats.peakHourMs)} in sixty minutes",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Medium,
                            color = colors.dim
                        )
                    )

                    Spacer(Modifier.height(22.dp))
                    val chartWidth = with(density) {
                        minOf(geo.dp(300f), (geo.width - geo.dp(48f)).coerceAtLeast(1f)).toDp()
                    }
                    HourDots(
                        hours = stats.hourMs,
                        peak = peak,
                        progress = { s.hours.value },
                        colors = colors,
                        modifier = Modifier
                            .width(chartWidth)
                            .height(with(density) { geo.fy(44f).toDp() })
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.width(chartWidth)) {
                        listOf("12 AM", "6 AM", "12 PM", "6 PM", "12 AM").forEachIndexed { i, label ->
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall.copy(color = colors.dim),
                                textAlign = when (i) {
                                    0 -> TextAlign.Start
                                    4 -> TextAlign.End
                                    else -> TextAlign.Center
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        "${sharePct.roundToInt()}% of your screen time, in a single hour",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.text
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "each dot is one hour of your day",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.dim),
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        "and your hourly detail\nhas already been cleaned up",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.text
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Zenith keeps three weeks of it, so the peak hour is only in the newest recaps.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.dim),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun HourDots(
    hours: List<Long>,
    peak: Int,
    progress: () -> Float,
    colors: RecapColors,
    modifier: Modifier = Modifier
) {
    val shapes = recapShapeFamily()
    Canvas(modifier = modifier) {
        val p = progress().coerceIn(0f, 1f)
        if (p <= 0f || hours.isEmpty()) return@Canvas
        val count = hours.size
        val max = hours.maxOrNull()?.coerceAtLeast(1L) ?: 1L

        val gap = 2.dp.toPx()
        val slot = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)

        hours.forEachIndexed { hour, value ->
            val grow = ((p - hour * 0.014f) / 0.55f).coerceIn(0f, 1f)
            if (grow <= 0f) return@forEachIndexed
            val f = (value.toFloat() / max).coerceIn(0f, 1f)
            val isPeak = hour == peak
            val diameter = slot * (0.50f + 0.70f * f) * easeOutCubic(grow)
            if (diameter <= 0f) return@forEachIndexed
            val shape = if (isPeak) shapes[9 % shapes.size] else shapes[hour % shapes.size]
            translate(
                left = hour * (slot + gap) + (slot - diameter) / 2f,
                top = (size.height - diameter) / 2f
            ) {
                drawOutline(
                    outline = shape.createOutline(Size(diameter, diameter), layoutDirection, this),
                    color = if (isPeak) colors.accent
                    else colors.text.copy(alpha = 0.18f + 0.36f * f)
                )
            }
        }
    }
}

private val OrbitShapeOffsets = listOf(
    Pair(0.dp, (-122).dp),
    Pair(122.dp, 0.dp),
    Pair(0.dp, 122.dp),
    Pair((-122).dp, 0.dp)
)

@Composable
private fun HeroStreakEmblem(
    streakNumber: Int,
    shape: Shape,
    odometerProgress: () -> Float,
    colors: RecapColors,
    modifier: Modifier = Modifier
) {
    val highContrastText = if (colors.isDark) Color.Black else Color.White

    Box(
        modifier = modifier
            .size(215.dp)
            .clip(shape)
            .background(colors.accent),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Streak Record",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Black,
                    color = highContrastText.copy(alpha = 0.85f)
                )
            )
            Spacer(Modifier.height(4.dp))
            OdometerText(
                text = "$streakNumber",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 88.sp,
                    lineHeight = 90.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-2.5).sp,
                    color = highContrastText
                ),
                progress = odometerProgress
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (streakNumber == 1) "Day in a row" else "Days in a row",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = highContrastText.copy(alpha = 0.85f)
                )
            )
        }
    }
}

@Composable
private fun StreakPage(s: StoryState, data: RecapStoryData) {
    val geo = s.geo
    val anim = s.pages[P_STREAK]
    val drag = { s.dragX }
    val stats = data.stats
    val colors = LocalRecapColors.current
    val shapes = recapShapeFamily()

    val cx = geo.width / 2f
    val heroCy = geo.height * 0.475f

    val exitP = easeInCubic(anim.exit.value)
    val enterVal = anim.enter.value
    val enterP = easeOutCubic(enterVal)
    val enterSlideX = (1f - enterP) * geo.dp(80f)

    val orbitShapes = remember(shapes) {
        listOf(
            shapes.getOrElse(4) { shapes.first() },
            shapes.getOrElse(9) { shapes.first() },
            shapes.getOrElse(1) { shapes.first() },
            shapes.getOrElse(7) { shapes.first() }
        )
    }

    val orbitColors = remember(colors) {
        listOf(
            colors.accent,
            colors.accentTertiary,
            colors.accent,
            colors.accentTertiary
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "streakOrbit")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .slideAway { anim.exit.value }
    ) {
        val orbitP = stagger(enterVal, 0, 5, length = 0.78f)
        val orbitEase = easeOutCubic(orbitP)
        val orbitScale = (0.70f + 0.30f * easeOutBack(orbitP, 1.20f)).coerceIn(0f, 1.15f)
        val orbitAlpha = orbitEase * (1f - exitP)

        Box(
            modifier = Modifier
                .placedCenterAt(cx, heroCy)
                .size(355.dp)
                .graphicsLayer {
                    rotationZ = orbitAngle
                    scaleX = orbitScale
                    scaleY = orbitScale
                    alpha = orbitAlpha
                    translationX = enterSlideX + drag()
                },
            contentAlignment = Alignment.Center
        ) {
            OrbitShapeOffsets.forEachIndexed { i, offset ->
                Box(
                    modifier = Modifier
                        .offset(x = offset.first * 1.15f, y = offset.second * 1.15f)
                        .size(60.dp)
                        .clip(orbitShapes[i])
                        .background(orbitColors[i])
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.top + geo.dp(105f))
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    translationX = enterSlideX + drag()
                }
        ) {
            Text(
                text = "You kept showing up,",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = colors.dim
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(enterVal, 0, 5, riseDp = 16f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Day After Day",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                    color = colors.text
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(enterVal, 1, 5, riseDp = 18f, length = 0.78f, exit = exitP)
            )
        }

        val heroP = stagger(enterVal, 0, 5, length = 0.78f)
        val heroEase = easeOutBack(heroP, overshoot = 1.20f)
        val heroScale = (0.75f + 0.25f * heroEase).coerceIn(0f, 1.15f)
        val heroAlpha = easeOutCubic(heroP) * (1f - exitP)
        val dynamicTilt = 7.5f + (1f - easeOutCubic(heroP)) * 4.0f
        val dropOffsetY = -(1f - easeOutBack(heroP, 1.20f)) * geo.dp(50f)

        val statP = stagger(enterVal, 1, 5, length = 0.78f)
        val heroStreakShape = shapes.getOrElse(6) { shapes.first() }

        Box(
            modifier = Modifier
                .placedCenterAt(cx, heroCy)
                .size(280.dp)
                .graphicsLayer {
                    rotationZ = dynamicTilt
                    scaleX = heroScale
                    scaleY = heroScale
                    translationY = dropOffsetY
                    alpha = heroAlpha
                    translationX = enterSlideX + drag()
                },
            contentAlignment = Alignment.Center
        ) {
            HeroStreakEmblem(
                streakNumber = stats.longestStreak,
                shape = heroStreakShape,
                odometerProgress = { easeOutCubic(statP) },
                colors = colors
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(560f))
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    translationX = enterSlideX + drag()
                }
        ) {
            Text(
                text = "${daysLabel(stats.daysActive)} with screen on in ${stats.range.label}",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(enterVal, 2, 5, riseDp = 18f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "A usual day came to ${formatHoursMinutes(stats.averageActiveDayMs)}",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Normal,
                    color = colors.dim
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(enterVal, 3, 5, riseDp = 16f, length = 0.78f, exit = exitP)
            )
        }

        DayStrip(
            values = stats.bucketMs,
            progress = { easeOutCubic(stagger(enterVal, 4, 5, length = 0.78f)) },
            colors = colors,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(620f))
                .height(72.dp)
                .padding(horizontal = 24.dp)
                .textMotion(enterVal, 4, 5, riseDp = 14f, length = 0.78f, exit = exitP, drag = { enterSlideX + drag() })
        )
        Text(
            text = "Every tile is a day, brighter is longer",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal, color = colors.dim),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(705f))
                .padding(horizontal = 24.dp)
                .textMotion(enterVal, 4, 5, riseDp = 12f, length = 0.78f, exit = exitP, drag = { enterSlideX + drag() })
        )
    }
}

@Composable
private fun DayStrip(values: List<Long>, progress: () -> Float, colors: RecapColors, modifier: Modifier) {
    val max = remember(values) { values.maxOrNull()?.coerceAtLeast(1L) ?: 1L }
    val fill = colors.accent
    val shapes = recapShapeFamily()
    Spacer(
        modifier = modifier.drawBehind {
            if (values.isEmpty()) return@drawBehind
            val p = progress()
            val cols = 7
            val rows = (values.size + cols - 1) / cols
            val gap = 5.dp.toPx()
            val maxCell = 16.dp.toPx()
            val cell = minOf(
                (size.width - gap * (cols - 1)) / cols,
                (size.height - gap * (rows - 1)) / rows,
                maxCell
            ).coerceAtLeast(8.dp.toPx())

            val totalGridWidth = cols * cell + (cols - 1) * gap
            val totalGridHeight = rows * cell + (rows - 1) * gap
            val startX = (size.width - totalGridWidth) / 2f
            val startY = (size.height - totalGridHeight) / 2f

            values.forEachIndexed { index, value ->
                val shown = (p * values.size - index).coerceIn(0f, 1f)
                if (shown <= 0f) return@forEachIndexed
                val f = (value.toFloat() / max).coerceIn(0f, 1f)
                val col = index % cols
                val row = index / cols
                val d = cell * (0.60f + 0.40f * f)
                val left = startX + col * (cell + gap) + (cell - d) / 2f
                val top = startY + row * (cell + gap) + (cell - d) / 2f

                val shape = shapes[index % shapes.size]
                translate(left = left, top = top) {
                    drawOutline(
                        outline = shape.createOutline(Size(d, d), layoutDirection, this),
                        color = fill.copy(alpha = (0.16f + 0.84f * f) * shown)
                    )
                }
            }
        }
    )
}

@Composable
private fun BusiestPage(s: StoryState, data: RecapStoryData) {
    val geo = s.geo
    val anim = s.pages[P_BUSIEST]
    val drag = { s.dragX }
    val stats = data.stats
    val busiest = stats.busiestDay
    val colors = LocalRecapColors.current
    val shapes = recapShapeFamily()
    val density = LocalDensity.current

    val exitP = easeInCubic(anim.exit.value)
    val enterVal = anim.enter.value
    val enterP = easeOutCubic(enterVal)
    val enterSlideX = (1f - enterP) * geo.dp(80f)

    val highContrastText = if (colors.isDark) Color.Black else Color.White

    val dayName = busiest?.format(DateTimeFormatter.ofPattern("EEEE")) ?: "Peak Day"
    val dayStyle = MaterialTheme.typography.titleLarge.copy(
        fontWeight = FontWeight.Black,
        color = highContrastText
    )
    val dayMeasurer = rememberTextMeasurer()
    val cardInnerWidth = (geo.width - geo.dp(96f)).coerceAtLeast(geo.dp(120f))
    val dayFitStyle = remember(dayName, dayStyle, cardInnerWidth, density) {
        val measured = dayMeasurer
            .measure(dayName, dayStyle, maxLines = 1, softWrap = false)
            .size.width
        if (measured > cardInnerWidth && measured > 0) {
            dayStyle.copy(fontSize = dayStyle.fontSize * (cardInnerWidth / measured))
        } else {
            dayStyle
        }
    }

    val deltaMs = stats.busiestDayMs - stats.averageActiveDayMs
    val deltaLabel = if (deltaMs >= 60_000L) {
        "${formatShort(deltaMs)} above your daily average"
    } else {
        "Right at your daily average"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .slideAway { anim.exit.value }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.top + geo.dp(105f))
                .padding(horizontal = 24.dp)
                .graphicsLayer { translationX = enterSlideX + drag() }
        ) {
            Text(
                text = "The Peak Record",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                    color = colors.text
                ),
                modifier = Modifier.textMotion(enterVal, 0, 4, riseDp = 18f, length = 0.8f, exit = exitP)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Your heaviest day in this period",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = colors.dim
                ),
                modifier = Modifier.textMotion(enterVal, 1, 4, riseDp = 12f, length = 0.8f, exit = exitP)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(250f))
                .padding(horizontal = 24.dp)
                .graphicsLayer { translationX = enterSlideX + drag() }
        ) {
            val cardP = stagger(enterVal, 1, 4, length = 0.8f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(226.dp)
                    .graphicsLayer {
                        val k = (0.86f + 0.14f * easeOutBack(cardP, overshoot = 1.15f)).coerceIn(0f, 1.15f)
                        scaleX = k
                        scaleY = k
                        translationY = (1f - easeOutCubic(cardP)) * geo.dp(40f)
                        alpha = easeOutCubic(cardP) * (1f - exitP)
                    }
                    .clip(RoundedCornerShape(32.dp))
                    .background(colors.accent)
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Busiest day",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = highContrastText.copy(alpha = 0.72f)
                            )
                        )
                        Spacer(Modifier.height(4.dp))
                        OdometerText(
                            text = formatHoursMinutes(stats.busiestDayMs),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-1.5).sp,
                                color = highContrastText
                            ),
                            progress = { easeOutCubic(cardP) }
                        )
                    }

                    Column {
                        Text(
                            text = dayName,
                            style = dayFitStyle,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = busiest?.format(DateTimeFormatter.ofPattern("d MMMM yyyy")) ?: "",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                color = highContrastText.copy(alpha = 0.82f)
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.textMotion(enterVal, 2, 4, riseDp = 16f, length = 0.8f, exit = exitP)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(shapes.getOrElse(4) { shapes.first() })
                        .background(colors.accentSecondary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = highContrastText,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = deltaLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text
                        )
                    )
                    Text(
                        text = "daily average ${formatHoursMinutes(stats.averageActiveDayMs)}",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.dim)
                    )
                }
            }

            if (stats.bucketMs.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                val chartWidth = with(density) {
                    minOf(geo.dp(300f), (geo.width - geo.dp(48f)).coerceAtLeast(1f)).toDp()
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .textMotion(enterVal, 3, 4, riseDp = 14f, length = 0.8f, exit = exitP)
                ) {
                    DailyDots(
                        values = stats.bucketMs,
                        progress = { easeOutCubic(stagger(enterVal, 3, 4, length = 0.8f)) },
                        colors = colors,
                        modifier = Modifier
                            .width(chartWidth)
                            .height(44.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Every day in this period, one dot each",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.dim)
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyDots(
    values: List<Long>,
    progress: () -> Float,
    colors: RecapColors,
    modifier: Modifier = Modifier
) {
    val shapes = recapShapeFamily()
    Canvas(modifier = modifier) {
        val p = progress().coerceIn(0f, 1f)
        if (p <= 0f || values.isEmpty()) return@Canvas
        val shown = if (values.size > 28) values.takeLast(28) else values
        val count = shown.size
        val max = shown.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        val gap = 2.dp.toPx()
        val slot = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)

        shown.forEachIndexed { index, value ->
            val grow = ((p - index * (0.4f / count)) / 0.6f).coerceIn(0f, 1f)
            if (grow <= 0f) return@forEachIndexed
            val f = (value.toFloat() / max).coerceIn(0f, 1f)
            val isPeak = value == max
            val diameter = slot * (0.50f + 0.70f * f) * easeOutCubic(grow)
            if (diameter <= 0f) return@forEachIndexed
            val shape = if (isPeak) shapes[9 % shapes.size] else shapes[index % shapes.size]
            translate(
                left = index * (slot + gap) + (slot - diameter) / 2f,
                top = (size.height - diameter) / 2f
            ) {
                drawOutline(
                    outline = shape.createOutline(Size(diameter, diameter), layoutDirection, this),
                    color = if (isPeak) colors.accent
                    else colors.text.copy(alpha = 0.18f + 0.36f * f)
                )
            }
        }
    }
}
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawShieldOutline(
    width: Float,
    height: Float,
    scale: Float,
    color: Color
) {
    val w = width
    val h = height
    val midX = w / 2f
    val cornerR = 28.dp.toPx()
    val path = Path().apply {
        moveTo(0f, cornerR)
        quadraticTo(0f, 0f, cornerR, 0f)
        lineTo(w - cornerR, 0f)
        quadraticTo(w, 0f, w, cornerR)
        lineTo(w, h * 0.45f)
        cubicTo(w, h * 0.72f, midX + midX * 0.65f, h * 0.94f, midX, h)
        cubicTo(midX * 0.35f, h * 0.94f, 0f, h * 0.72f, 0f, h * 0.45f)
        lineTo(0f, cornerR)
        close()
    }
    translate(left = (size.width - w) / 2f, top = (size.height - h) / 2f) {
        scale(scale, scale, pivot = Offset(w / 2f, h / 2f)) {
            drawPath(path, color, style = Stroke(width = 2.5.dp.toPx()))
        }
    }
}

@Composable
private fun AegisShieldHero(
    percent: Int,
    lockProgress: () -> Float,
    pulseProgress: Float,
    odometerProgress: () -> Float,
    colors: RecapColors,
    modifier: Modifier = Modifier
) {
    val lockP = lockProgress()
    val wingSlide = 100.dp * (1f - easeOutBack(lockP, overshoot = 1.25f))

    Box(
        modifier = modifier
            .size(width = 240.dp, height = 260.dp),
        contentAlignment = Alignment.Center
    ) {
        val pulseCanvas = 320.dp
        val shieldW = 230.dp
        val shieldH = 250.dp

        val p1 = pulseProgress
        val s1 = 1.0f + 0.22f * p1
        val a1 = ((1f - p1) * (if (colors.isDark) 0.35f else 0.45f) * lockP).coerceIn(0f, 1f)

        Canvas(modifier = Modifier.size(pulseCanvas)) {
            drawShieldOutline(
                width = shieldW.toPx(),
                height = shieldH.toPx(),
                scale = s1,
                color = colors.accent.copy(alpha = a1)
            )
        }

        val p2 = (pulseProgress + 0.5f) % 1f
        val s2 = 1.0f + 0.22f * p2
        val a2 = ((1f - p2) * (if (colors.isDark) 0.35f else 0.45f) * lockP).coerceIn(0f, 1f)

        Canvas(modifier = Modifier.size(pulseCanvas)) {
            drawShieldOutline(
                width = shieldW.toPx(),
                height = shieldH.toPx(),
                scale = s2,
                color = colors.accentTertiary.copy(alpha = a2)
            )
        }

        Box(
            modifier = Modifier
                .size(width = 230.dp, height = 250.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = -wingSlide.toPx()
                    }
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        val cx = w / 2f
                        val gap = 2.dp.toPx()
                        val cornerR = 28.dp.toPx()
                        val rightX = cx - gap

                        val leftPath = Path().apply {
                            moveTo(0f, cornerR)
                            quadraticTo(0f, 0f, cornerR, 0f)
                            lineTo(rightX, 0f)
                            lineTo(rightX, h)
                            cubicTo(rightX * 0.35f, h * 0.94f, 0f, h * 0.72f, 0f, h * 0.45f)
                            lineTo(0f, cornerR)
                            close()
                        }

                        drawPath(leftPath, colors.accent)
                    }
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = wingSlide.toPx()
                    }
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        val cx = w / 2f
                        val gap = 2.dp.toPx()
                        val cornerR = 28.dp.toPx()
                        val leftX = cx + gap

                        val rightPath = Path().apply {
                            moveTo(leftX, 0f)
                            lineTo(w - cornerR, 0f)
                            quadraticTo(w, 0f, w, cornerR)
                            lineTo(w, h * 0.45f)
                            cubicTo(w, h * 0.72f, leftX + (w - leftX) * 0.65f, h * 0.94f, leftX, h)
                            lineTo(leftX, 0f)
                            close()
                        }

                        drawPath(rightPath, colors.accentTertiary)
                    }
            )

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                OdometerText(
                    text = "$percent%",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 88.sp,
                        lineHeight = 88.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-2).sp,
                        color = if (colors.isDark) Color.Black else Color.White
                    ),
                    progress = odometerProgress
                )
            }
        }
    }
}

@Composable
private fun ShieldedPage(s: StoryState, data: RecapStoryData) {
    val geo = s.geo
    val anim = s.pages[P_SHIELDED]
    val drag = { s.dragX }
    val stats = data.stats
    val percent = (stats.supervisedShare * 100).roundToInt()
    val colors = LocalRecapColors.current

    val cx = geo.width / 2f
    val heroCy = geo.height * 0.44f

    val exitP = easeInCubic(anim.exit.value)
    val enterVal = anim.enter.value
    val enterP = easeOutCubic(enterVal)
    val enterSlideX = (1f - enterP) * geo.dp(80f)

    val infiniteTransition = rememberInfiniteTransition(label = "shieldForcefield")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "forcefieldPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .slideAway { anim.exit.value }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.top + geo.dp(105f))
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    translationX = enterSlideX + drag()
                }
        ) {
            Text(
                text = "Time you put a frame around,",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = colors.dim
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(enterVal, 0, 5, riseDp = 16f, length = 0.78f, exit = exitP)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Guarded Hours",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                    color = colors.text
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(enterVal, 1, 5, riseDp = 18f, length = 0.78f, exit = exitP)
            )
        }

        val shieldP = stagger(enterVal, 0, 5, length = 0.78f)
        val heroEase = easeOutBack(shieldP, overshoot = 1.20f)
        val heroScale = (0.75f + 0.25f * heroEase).coerceIn(0f, 1.15f)
        val heroAlpha = enterP * (1f - exitP)

        val statP = stagger(enterVal, 1, 5, length = 0.78f)

        Box(
            modifier = Modifier
                .placedCenterAt(cx, heroCy)
                .size(width = 340.dp, height = 380.dp)
                .graphicsLayer {
                    scaleX = heroScale
                    scaleY = heroScale
                    alpha = heroAlpha
                    translationX = enterSlideX + drag()
                },
            contentAlignment = Alignment.Center
        ) {
            AegisShieldHero(
                percent = percent,
                lockProgress = { shieldP },
                pulseProgress = pulseProgress,
                odometerProgress = { easeOutCubic(statP) },
                colors = colors
            )

            val chipEase = easeOutBack(statP, overshoot = 1.25f)
            val chipAlpha = (chipEase * (1f - exitP)).coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .offset(y = 138.dp)
                    .graphicsLayer {
                        alpha = chipAlpha
                        scaleX = (0.75f + 0.25f * chipEase).coerceIn(0f, 1.15f)
                        scaleY = (0.75f + 0.25f * chipEase).coerceIn(0f, 1.15f)
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "Where you meant it to",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(540f))
                .padding(horizontal = 32.dp)
                .textMotion(enterVal, 2, 5, riseDp = 18f, length = 0.78f, exit = exitP, drag = { enterSlideX + drag() })
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OdometerText(
                    text = formatHoursMinutes(stats.goalTimeMs),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        color = colors.accent
                    ),
                    progress = { easeOutCubic(stagger(enterVal, 2, 5, length = 0.78f)) }
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "in goal apps",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        color = colors.dim
                    )
                )
            }

            Spacer(
                modifier = Modifier
                    .width(1.dp)
                    .height(32.dp)
                    .background(colors.container)
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OdometerText(
                    text = formatHoursMinutes(stats.shieldTimeMs),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        color = colors.accentTertiary
                    ),
                    progress = { easeOutCubic(stagger(enterVal, 2, 5, length = 0.78f)) }
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "behind a shield",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        color = colors.dim
                    )
                )
            }
        }

        ShareBar(
            fraction = stats.supervisedShare,
            progress = { easeOutCubic(stagger(enterVal, 3, 5, length = 0.78f)) },
            colors = colors,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(615f))
                .height(18.dp)
                .padding(horizontal = 28.dp)
                .textMotion(enterVal, 3, 5, riseDp = 16f, length = 0.78f, exit = exitP, drag = { enterSlideX + drag() })
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(655f))
                .padding(horizontal = 24.dp)
        ) {
            Text(
                text = "$percent% of ${stats.range.label} happened where you meant it to",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(
                    enterVal, 4, 5, riseDp = 14f, length = 0.78f, exit = exitP,
                    drag = { enterSlideX + drag() }
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Intentional time is time well guarded.",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.dim
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.textMotion(
                    enterVal, 4, 5, riseDp = 12f, length = 0.78f, exit = exitP,
                    drag = { enterSlideX + drag() }
                )
            )
        }
    }
}

@Composable
private fun ShareBar(fraction: Float, progress: () -> Float, colors: RecapColors, modifier: Modifier) {
    val accent = colors.accent
    val accentTertiary = colors.accentTertiary
    val track = colors.container.copy(alpha = 0.50f)
    Spacer(
        modifier = modifier.drawBehind {
            val r = CornerRadius(size.height / 2f)
            drawRoundRect(track, size = size, cornerRadius = r)
            val f = fraction.coerceIn(0f, 1f) * progress()
            if (f <= 0.001f) return@drawBehind
            drawRoundRect(
                Brush.horizontalGradient(listOf(accent, accentTertiary)),
                size = Size(maxOf(size.height, size.width * f), size.height),
                cornerRadius = r
            )
        }
    )
}

internal class FocusPersona(
    val title: String,
    val subtitle: String,
    val description: String,
    val icon: ImageVector,
    val shapeIndex: Int,
    val traits: List<String>
)

internal fun resolveFocusPersona(stats: RecapStats): FocusPersona {
    val totalMs = stats.totalMs
    val peak = stats.peakHour

    val heroAppShare = if (totalMs > 0L && stats.heroApp != null) {
        stats.heroApp!!.totalMs.toFloat() / totalMs
    } else 0f

    val top3Ms = stats.topApps.take(3).sumOf { it.totalMs }
    val top3Share = if (totalMs > 0L) top3Ms.toFloat() / totalMs else 0f

    val weekendMs = stats.weekdayMs.getOrElse(5) { 0L } + stats.weekdayMs.getOrElse(6) { 0L }
    val weekendShare = if (totalMs > 0L) weekendMs.toFloat() / totalMs else 0f

    val weekdayMsTotal = (0..4).sumOf { stats.weekdayMs.getOrElse(it) { 0L } }
    val weekdayShare = if (totalMs > 0L) weekdayMsTotal.toFloat() / totalMs else 0f

    val avgActiveMs = stats.averageActiveDayMs
    val busiestRatio = if (avgActiveMs > 0L) stats.busiestDayMs.toFloat() / avgActiveMs else 0f

    return when {
        stats.supervisedShare >= 0.30f -> FocusPersona(
            title = "The Mindful Guardian",
            subtitle = "Intentional & Self-Regulated",
            description = "You actively frame your screen time with shields and daily goals. Algorithms don't run your day—you do.",
            icon = Icons.Outlined.Shield,
            shapeIndex = 4,
            traits = listOf("Supervised Focus", "Intentional Rhythm")
        )

        heroAppShare >= 0.55f -> FocusPersona(
            title = "The Deep Diver",
            subtitle = "Hyper-Focused & Immersive",
            description = "When you open your device, you dive straight into your primary craft. Singular focus without spreading yourself thin.",
            icon = Icons.Outlined.CenterFocusStrong,
            shapeIndex = 8,
            traits = listOf("Deep Immersion", "Singular Flow")
        )

        top3Share >= 0.80f -> FocusPersona(
            title = "The Trifecta Master",
            subtitle = "Curated & Intentional",
            description = "Your digital life revolves around three core essentials that do it all. Clean, deliberate, and free of clutter.",
            icon = Icons.Outlined.Widgets,
            shapeIndex = 0,
            traits = listOf("Core Trio", "Curated Essentials")
        )

        stats.appCount >= 14 && heroAppShare < 0.25f -> FocusPersona(
            title = "The Digital Nomad",
            subtitle = "Curious & Multi-Disciplinary",
            description = "You move effortlessly across a wide constellation of tools and platforms, curious and versatile in every corner.",
            icon = Icons.Outlined.Explore,
            shapeIndex = 5,
            traits = listOf("Broad Horizons", "Versatile Agility")
        )

        weekendShare >= 0.42f -> FocusPersona(
            title = "The Weekend Warrior",
            subtitle = "Work Hard, Unwind Deep",
            description = "You keep your workdays lean and measured, saving your immersive screen adventures for the unhurried weekend.",
            icon = Icons.Outlined.Weekend,
            shapeIndex = 3,
            traits = listOf("Weekend Surge", "Rest & Recharge")
        )

        weekdayShare >= 0.88f && totalMs >= 5 * 3600 * 1000L -> FocusPersona(
            title = "The Weekday Anchor",
            subtitle = "Steady Work, Offline Weekends",
            description = "Your device powers your workweek momentum, then gladly takes a backseat when the weekend arrives.",
            icon = Icons.Outlined.WorkHistory,
            shapeIndex = 7,
            traits = listOf("Weekday Rhythm", "Offline Weekends")
        )

        peak in listOf(22, 23, 0, 1, 2, 3, 4) -> FocusPersona(
            title = "The Night Luminary",
            subtitle = "Midnight Thinker",
            description = "While the rest of the world rests, your peak focus and curiosity ignite beneath the quiet midnight glow.",
            icon = Icons.Outlined.Stars,
            shapeIndex = 9,
            traits = listOf("Night Owl", "Quiet Momentum")
        )

        peak in 5..9 -> FocusPersona(
            title = "The Dawn Sentinel",
            subtitle = "Morning Momentum",
            description = "You greet the day with purpose. Your sharpest focus sparks early in the calm morning light.",
            icon = Icons.Outlined.WbSunny,
            shapeIndex = 6,
            traits = listOf("Early Bird", "Morning Clarity")
        )

        peak in 17..21 -> FocusPersona(
            title = "The Twilight Wanderer",
            subtitle = "Golden Hour Unwind",
            description = "As the day winds down, your screen becomes your sanctuary for relaxation, connection, and evening stories.",
            icon = Icons.Outlined.NightsStay,
            shapeIndex = 3,
            traits = listOf("Golden Hour", "Evening Unwind")
        )

        stats.longestStreak >= 14 -> FocusPersona(
            title = "The Unshakable",
            subtitle = "Consistent & Steady",
            description = "Day in and day out, your presence never wavered. You built an unstoppable consecutive habit streak.",
            icon = Icons.Outlined.HourglassTop,
            shapeIndex = 2,
            traits = listOf("${stats.longestStreak}d Streak", "Relentless Cadence")
        )

        stats.busiestDayMs >= 4 * 3600 * 1000L && busiestRatio >= 2.5f -> FocusPersona(
            title = "The Burst Sprinter",
            subtitle = "Electric Surge & Marathoner",
            description = "You operate in intense, high-energy sprints. When inspiration strikes, you pour hours into monumental sessions.",
            icon = Icons.Outlined.ElectricBolt,
            shapeIndex = 6,
            traits = listOf("Spike Energy", "Marathon Momentum")
        )

        stats.daysActive >= 5 && avgActiveMs in 1L until (75 * 60 * 1000L) -> FocusPersona(
            title = "The Digital Minimalist",
            subtitle = "Light Footprint & Mindful",
            description = "You keep a refreshingly light touch on technology, prioritizing real-world presence over endless scrolling.",
            icon = Icons.Outlined.Spa,
            shapeIndex = 7,
            traits = listOf("Light Footprint", "Real-World Focus")
        )

        stats.daysActive >= 7 && avgActiveMs >= 6 * 3600 * 1000L -> FocusPersona(
            title = "The Power Catalyst",
            subtitle = "High Bandwidth Powerhouse",
            description = "A true digital heavyweight. Your device is a high-bandwidth command center driving non-stop action.",
            icon = Icons.Outlined.AllInclusive,
            shapeIndex = 4,
            traits = listOf("High Bandwidth", "Digital Powerhouse")
        )

        stats.daysActive >= 10 && busiestRatio <= 1.35f && avgActiveMs >= 45 * 60 * 1000L -> FocusPersona(
            title = "The Steady Metronome",
            subtitle = "Harmonic & Predictable",
            description = "Your screen time ticks with clockwork consistency. Highly disciplined, balanced, and remarkably steady day to day.",
            icon = Icons.Outlined.Tune,
            shapeIndex = 2,
            traits = listOf("Low Variance", "Harmonic Cadence")
        )

        else -> FocusPersona(
            title = "The Digital Alchemist",
            subtitle = "Balanced & Adaptive",
            description = "You balance productivity, connection, and relaxation in harmonious synergy throughout your days.",
            icon = Icons.Filled.AutoAwesome,
            shapeIndex = 1,
            traits = listOf("Balanced Flow", "Adaptive Explorer")
        )
    }
}

@Composable
private fun PersonaPage(s: StoryState, data: RecapStoryData) {
    val geo = s.geo
    val anim = s.pages[P_PERSONA]
    val drag = { s.dragX }
    val colors = LocalRecapColors.current
    val density = LocalDensity.current
    val shapes = recapShapeFamily()
    val persona = remember(data.stats) { resolveFocusPersona(data.stats) }
    val personaShape = shapes.getOrElse(persona.shapeIndex) { shapes.first() }

    val isDark = colors.isDark
    val ambientShapeColor = if (isDark) Color(0xFF222822) else Color(0xFFECE7DC)
    val emblemColor = if (isDark) Color(0xFF4A684F) else Color(0xFF3F5541)
    val oliveGold = if (isDark) Color(0xFFDCD07A) else Color(0xFF6E5D16)
    val charcoal = if (isDark) Color(0xFFEDEAE3) else Color(0xFF1C1B1F)

    val cx = geo.width / 2f
    val centerCy = geo.height * 0.44f
    val emblemDp = 165.dp
    val pitch = geo.dp(180f)

    val spinVal = s.personaSpin.value
    val selectVal = s.personaSelect.value
    val bounceVal = s.personaBounce.value
    val revealVal = s.personaReveal.value

    data class PersonaAmbient(
        val relX: Float,
        val yPx: Float,
        val sizeDp: Float
    )

    val ambientConfigs = remember(geo) {
        val emblemHalf = geo.dp(165f / 2f)
        val emblemGap = geo.dp(14f)
        val edgeGap = geo.dp(16f)

        val mainSize = 240f
        val endSize = 140f

        val s2Bottom = centerCy - emblemHalf - emblemGap
        val s2Top = s2Bottom - geo.dp(mainSize)
        val s2CenterY = (s2Top + s2Bottom) / 2f

        val s1Bottom = s2Top - edgeGap
        val s1CenterY = s1Bottom - geo.dp(endSize / 2f)

        val s3Top = centerCy + emblemHalf + emblemGap
        val s3Bottom = s3Top + geo.dp(mainSize)
        val s3CenterY = (s3Top + s3Bottom) / 2f

        val s4Top = s3Bottom + edgeGap
        val s4CenterY = s4Top + geo.dp(endSize / 2f)

        listOf(
            PersonaAmbient(0.50f, s1CenterY, endSize),
            PersonaAmbient(0.50f, s2CenterY, mainSize),
            PersonaAmbient(0.50f, s3CenterY, mainSize),
            PersonaAmbient(0.50f, s4CenterY, endSize)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .slideAway { anim.exit.value }
    ) {

        if (bounceVal > 0.001f) {
            ambientConfigs.forEachIndexed { i, config ->
                val bounceP = stagger(bounceVal, i, ambientConfigs.size, length = 0.55f)
                if (bounceP > 0.001f) {
                    val scale = easeOutBack(bounceP.coerceIn(0f, 1f), 1.35f)
                    val alpha = easeOutCubic(bounceP.coerceIn(0f, 1f))
                    val posX = config.relX * geo.width
                    val posY = config.yPx

                    Box(
                        modifier = Modifier
                            .placedCenterAt(posX, posY)
                            .size(config.sizeDp.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                this.alpha = alpha
                                translationX = drag()
                            }
                            .clip(personaShape)
                            .background(ambientShapeColor)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .at(0f, geo.top + geo.dp(105f))
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    val p = stagger(anim.enter.value, 1, 3)
                    alpha = easeOutCubic(p)
                    translationY = (1f - easeOutCubic(p)) * 20.dp.toPx()
                    translationX = drag()
                }
        ) {
            Text(
                text = "by every rhythm of your days,",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Normal,
                    fontSize = 17.sp,
                    color = charcoal
                ),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "You Are",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 30.sp,
                    letterSpacing = (-0.5).sp,
                    color = charcoal
                ),
                textAlign = TextAlign.Center
            )
        }

        val targetIndex = 24
        val first = kotlin.math.floor(spinVal).toInt() - 2
        val last = first + 4

        val enterP = easeOutCubic(anim.enter.value)
        val enterSlideX = (1f - enterP) * geo.dp(160f)
        val enterAlpha = enterP

        for (j in first..last) {
            key(j) {
                val deltaY = (j - spinVal) * pitch
                val isWinner = j == targetIndex
                val itemShape = if (isWinner) personaShape else shapes[Math.floorMod(j, shapes.size)]

                val baseAlpha = if (isWinner) {
                    lerpF(0.50f, 1.0f, easeOutCubic(selectVal))
                } else {
                    val edgeFade = (1f - (kotlin.math.abs(deltaY) / (pitch * 2.2f))).coerceIn(0f, 1f)
                    0.50f * (1f - selectVal) * edgeFade
                }
                val itemAlpha = baseAlpha * enterAlpha

                val itemScale = if (isWinner) {
                    1f + 0.12f * sin(PI.toFloat() * selectVal)
                } else {
                    0.88f
                }

                if (itemAlpha > 0.001f) {
                    Box(
                        modifier = Modifier
                            .placedCenterAt(cx, centerCy + deltaY)
                            .size(emblemDp)
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                                alpha = itemAlpha
                                translationX = enterSlideX + drag()
                            }
                            .clip(itemShape)
                            .background(
                                if (isWinner && selectVal > 0.5f) {
                                    emblemColor
                                } else {
                                    emblemColor.copy(alpha = 0.50f)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isWinner && selectVal > 0.01f) {
                            Icon(
                                imageVector = persona.icon,
                                contentDescription = null,
                                tint = Color(0xFFE8EFE8),
                                modifier = Modifier
                                    .size(64.dp)
                                    .graphicsLayer {
                                        val sp = easeOutBack(selectVal, 1.25f)
                                        alpha = easeOutCubic(selectVal)
                                        scaleX = 0.6f + 0.4f * sp
                                        scaleY = 0.6f + 0.4f * sp
                                    }
                            )
                        }
                    }
                }
            }
        }

        if (revealVal > 0.001f) {
            val revealP = easeOutCubic(revealVal)
            val revealSlideY = (1f - revealP) * geo.dp(18f)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .at(0f, geo.fy(490f))
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        alpha = revealP
                        translationY = revealSlideY
                        translationX = drag()
                    }
            ) {
                Text(
                    text = persona.title,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 32.sp,
                        lineHeight = 36.sp,
                        color = oliveGold
                    ),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = persona.description,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Normal,
                        color = charcoal
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 310.dp)
                )
            }
        }
    }
}

private val ReceiptMono: TextStyle
    @Composable get() = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = FontFamily.Monospace,
        color = LocalRecapColors.current.ink,
        textAlign = TextAlign.Center
    )

internal object ZigzagShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tooth = with(density) { 44.dp.toPx() }
        val depth = with(density) { 18.dp.toPx() }
        val teeth = (size.width / tooth).roundToInt().coerceAtLeast(3)
        val step = size.width / teeth
        val path = Path().apply {
            moveTo(0f, depth)
            for (i in 0 until teeth) {
                lineTo(i * step + step / 2f, 0f)
                lineTo((i + 1) * step, depth)
            }
            lineTo(size.width, size.height - depth)
            for (i in teeth downTo 1) {
                lineTo(i * step - step / 2f, size.height)
                lineTo((i - 1) * step, size.height - depth)
            }
            close()
        }
        return Outline.Generic(path)
    }
}

@Composable
private fun ReceiptPage(s: StoryState, data: RecapStoryData) {
    val geo = s.geo
    val anim = s.pages[P_RECEIPT]
    val density = LocalDensity.current
    val colors = LocalRecapColors.current
    Text(
        "Let's see your bill",
        style = MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.Bold,
            color = colors.text
        ),
        modifier = Modifier
            .fillMaxWidth()
            .at(0f, geo.top + geo.dp(105f))
            .padding(horizontal = 24.dp)
            .graphicsLayer {
                val e = easeOutCubic(anim.enter.value)
                val x = easeInCubic(anim.exit.value)
                alpha = e * (1f - x)
                translationY = (1f - e) * 20.dp.toPx() - x * 45.dp.toPx()
                translationX = s.dragX
            }
    )
    val scrollState = rememberScrollState()
    val fadeDistance = with(density) { 72.dp.toPx() }
    val topFade by remember(scrollState, fadeDistance) {
        derivedStateOf { (scrollState.value / fadeDistance).coerceIn(0f, 1f) }
    }
    val bottomFade by remember(scrollState, fadeDistance) {
        derivedStateOf {
            ((scrollState.maxValue - scrollState.value) / fadeDistance).coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .at(0f, geo.fy(240f))
            .height(with(density) { (geo.height - geo.fy(240f)).toDp() })
            .graphicsLayer {
                val e = easeOutBack(anim.enter.value.coerceIn(0f, 1f), 0.9f)
                translationY = (1f - e) * size.height + easeInCubic(anim.exit.value) * size.height * 1.15f
                translationX = s.dragX
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (topFade > 0f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = topFade),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = fadeDistance
                            ),
                            blendMode = BlendMode.DstOut
                        )
                    }
                    if (bottomFade > 0f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = bottomFade)
                                ),
                                startY = size.height - fadeDistance,
                                endY = size.height
                            ),
                            blendMode = BlendMode.DstOut
                        )
                    }
                }
                .verticalScroll(scrollState)
        ) {
            Receipt(data, colors, Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 120.dp))
        }
    }
}

@Composable
private fun Receipt(data: RecapStoryData, colors: RecapColors, modifier: Modifier) {
    val now = remember { LocalDateTime.now() }
    val dashes = "-".repeat(64)
    val stats = data.stats
    val ink = colors.ink
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.paper, ZigzagShape)
            .padding(horizontal = 26.dp, vertical = 40.dp)
    ) {
        ReceiptLine(dashes)
        ReceiptLine("ZENITH")
        ReceiptLine("${data.periodName} recap")
        ReceiptLine("printed at ${now.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}/${now.format(DateTimeFormatter.ofPattern("HH:mm"))}")
        ReceiptLine(dashes)
        Spacer(Modifier.height(18.dp))
        ReceiptHeading("Top Apps", ink)
        stats.topApps.take(10).forEachIndexed { i, app ->
            ReceiptItem(app, null, "${i + 1}x ${app.appName}", "${formatHoursDecimal(app.totalMs)}h", colors)
        }
        Spacer(Modifier.height(18.dp))
        ReceiptHeading("Categories", ink)
        stats.categories.forEach { share ->
            ReceiptItem(null, share.category, share.category.label, "${(share.fraction * 100).roundToInt()}%", colors)
        }
        Spacer(Modifier.height(18.dp))
        ReceiptHeading("Highlights", ink)
        ReceiptLine("longest streak ... ${stats.longestStreak} days")
        ReceiptLine(
            "busiest day ...... ${stats.busiestDay?.format(DateTimeFormatter.ofPattern("d MMM")) ?: "-"}" +
                " (${formatHoursMinutes(stats.busiestDayMs)})"
        )
        ReceiptLine("average day ...... ${formatHoursMinutes(stats.averageActiveDayMs)}")
        ReceiptLine("goal apps ........ ${formatHoursMinutes(stats.goalTimeMs)}")
        ReceiptLine("shielded apps .... ${formatHoursMinutes(stats.shieldTimeMs)}")
        Spacer(Modifier.height(36.dp))
        Text(
            "Total : ${formatHoursMinutes(stats.totalMs)} screen time",
            style = ReceiptMono.copy(textAlign = TextAlign.Start, fontWeight = FontWeight.Bold, color = ink)
        )
        Text(
            "${daysLabel(stats.daysActive)} · ${appsLabel(stats.appCount)}",
            style = ReceiptMono.copy(textAlign = TextAlign.Start, color = ink.copy(alpha = 0.70f))
        )
        Spacer(Modifier.height(10.dp))
        ReceiptLine(dashes)
        ReceiptLine("END OF LINE")
        ReceiptLine(dashes)
    }
}

@Composable
private fun ReceiptLine(text: String) {
    Text(
        text,
        style = ReceiptMono,
        maxLines = 1,
        overflow = TextOverflow.Clip,
        softWrap = false,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ReceiptHeading(text: String, ink: Color) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = ink),
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun ReceiptItem(app: RecapApp?, category: AppCategory?, title: String, value: String, colors: RecapColors) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
    ) {
        if (app != null) {
            RecapIcon(
                pkg = app.packageName,
                shape = recapShapeOf(app.packageName),
                modifier = Modifier.size(20.dp)
            )
        } else if (category != null) {
            val catColor = recapCategoryColor(category)
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(recapShapeOf(category.id))
                    .background(catColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = appCategoryIcon(category),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        } else {
            Box(Modifier.size(20.dp).clip(CircleShape).background(colors.ink.copy(alpha = 0.2f)))
        }
        Text(
            title,
            style = ReceiptMono.copy(
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                textAlign = TextAlign.Start
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            "- $value",
            style = ReceiptMono.copy(
                fontWeight = FontWeight.Bold,
                color = colors.ink
            )
        )
    }
}

@Composable
private fun EndPage(s: StoryState, data: RecapStoryData) {
    val geo = s.geo
    val anim = s.pages[P_END]
    val cardW = s.startCard.width
    val endTop = geo.height - (cardW / RecapCardAspect) - geo.dp(56f)
    val colors = LocalRecapColors.current
    Text(
        "There you go",
        style = MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.Bold,
            color = colors.dim
        ),
        modifier = Modifier
            .fillMaxWidth()
            .at(0f, geo.top + geo.dp(112f))
            .padding(horizontal = 24.dp)
            .lineMotion(anim, 0, 2, enterFromDp = 50f, exitToDp = 0f, exitRiseDp = -35f, drag = { s.dragX })
    )
    Text(
        "That's your\n${data.periodName} recap!",
        style = MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.ExtraBold,
            color = colors.text
        ),
        modifier = Modifier
            .fillMaxWidth()
            .at(0f, endTop - geo.dp(150f))
            .padding(horizontal = 24.dp)
            .lineMotion(anim, 1, 2, enterFromDp = 50f, exitToDp = 0f, exitRiseDp = -35f, drag = { s.dragX })
    )
}
