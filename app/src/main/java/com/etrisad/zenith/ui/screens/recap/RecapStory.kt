package com.etrisad.zenith.ui.screens.recap

import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.etrisad.zenith.R
import coil.compose.AsyncImage
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.recap.RecapApp
import com.etrisad.zenith.data.model.recap.RecapStats
import com.etrisad.zenith.ui.screens.profile.PROFILE_SHAPES
import com.etrisad.zenith.ui.screens.profile.resolveShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Immutable
internal data class RecapStoryAtmosphere(
    val primary: Color,
    val secondary: Color
)

@Immutable
internal class RecapStoryData(
    val stats: RecapStats,
    val periodProgress: Int,
    val username: String,
    val avatarUri: String,
    val bannerUri: String = "",
    val profileShapeId: String = "circle",
    val avatarBorderId: String = "",
    val expressiveColors: Boolean = false
) {
    val name: String get() = username.trim().ifEmpty { "you" }

    val periodName: String get() = stats.range.label

    val apps: List<RecapApp> = stats.topApps.take(10)
    val heroApp: RecapApp? = apps.firstOrNull()
}

@Immutable
internal class RecapAnchors(val card: Rect, val topInset: Float)

internal const val StoryPageCount = 17
internal const val P_HEY = 0
internal const val P_JOURNEY = 1
internal const val P_PERIOD = 2
internal const val P_WEEKDAY = 3
internal const val P_CATEGORY = 4
internal const val P_APPS = 5
internal const val P_APP = 6
internal const val P_OP_TOP_FIVE = 7
internal const val P_TOP_FIVE = 8
internal const val P_TILES = 9
internal const val P_PEAK = 10
internal const val P_STREAK = 11
internal const val P_BUSIEST = 12
internal const val P_SHIELDED = 13
internal const val P_PERSONA = 14
internal const val P_RECEIPT = 15
internal const val P_END = 16

internal val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
internal val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
internal val SlotMachineEasing: Easing = CubicBezierEasing(0.35f, 0.1f, 0.15f, 1f)

internal suspend fun Animatable<Float, AnimationVector1D>.go(
    target: Float,
    ms: Int,
    easing: Easing = Emphasized,
    delayMs: Int = 0
) {
    animateTo(target, tween(ms, delayMs, easing))
}

private suspend fun together(vararg blocks: suspend CoroutineScope.() -> Unit) = coroutineScope {
    blocks.forEach { launch(block = it) }
}

@Stable
internal class PageAnim {
    val enter = Animatable(0f)
    val exit = Animatable(0f)
}

@Immutable
internal class StoryGeometry(val width: Float, val height: Float, val top: Float, val density: Float) {
    fun dp(v: Float): Float = v * density

    fun fy(designDp: Float): Float = designDp / 852f * height

    val inset: Float get() = dp(24f)

    fun avatar(page: Int): FloatArray = when (page) {
        P_HEY -> floatArrayOf(width / 2f, height * 0.43f, dp(127f))
        P_TOP_FIVE -> slot(width - inset - dp(36f), top + dp(30f), dp(36f))
        P_PERSONA -> slot(width / 2f + dp(2f), top + dp(30f), dp(36f))
        else -> slot(inset + dp(40f), top + dp(30f), dp(36f))
    }

    private fun slot(left: Float, top: Float, d: Float) = floatArrayOf(left + d / 2f, top + d / 2f, d)
}

@Stable
internal class StoryState(
    val geo: StoryGeometry,
    val startCard: Rect,
    val colors: RecapColors,
    fontFamily: FontFamily
) {
    val reveal = Animatable(0f)
    val backdrop = Animatable(1f)

    val headerClip = Animatable(0f)

    val toHeader = Animatable(0f)
    val mesh = Animatable(0f)

    var paletteFrom by mutableStateOf(RecapPalette.fallback(colors.isDark))
    var paletteTo by mutableStateOf(RecapPalette.fallback(colors.isDark))
    val paletteMix = Animatable(1f)

    val text = GiantTextState("ZENITH", half = 4, filledRows = 0..0).also {
        it.color = { textColor() }
        it.fontFamily = fontFamily
    }

    val cardX = Animatable(startCard.left)
    val cardY = Animatable(startCard.top)
    val cardRot = Animatable(0f)
    val cardAlpha = Animatable(1f)
    var cardBack by mutableStateOf(true)

    val avX = Animatable(geo.avatar(P_HEY)[0])
    val avY = Animatable(geo.avatar(P_HEY)[1])
    val avD = Animatable(geo.avatar(P_HEY)[2])
    val avAlpha = Animatable(0f)
    val avPop = Animatable(0f)
    val avRingAlpha = Animatable(1f)

    val pages = List(StoryPageCount) { PageAnim() }
    var page by mutableIntStateOf(-1)
    var swipeOpen by mutableStateOf(false)
    var dragX by mutableFloatStateOf(0f)
    var isHeld by mutableStateOf(false)
    var slideProgress by mutableFloatStateOf(0f)

    val spin = Animatable(-2.6f)
    val spinGlow = Animatable(0f)
    val heroApp = Animatable(0f)

    val gridDrift = Animatable(0f)
    val gridPick = Animatable(0f)
    val heroIcon = Animatable(0f)
    val heroIconUp = Animatable(0f)

    val hours = Animatable(0f)

    val personaSpin = Animatable(0f)
    val personaSelect = Animatable(0f)
    val personaBounce = Animatable(0f)
    val personaReveal = Animatable(0f)

    val journeyArc = Animatable(0f)
    val journeyReveal = Animatable(0f)

    val periodSweep = Animatable(0f)
    val periodReveal = Animatable(0f)

    val weekdayDial = Animatable(0f)
    val weekdayReveal = Animatable(0f)

    val streakDrop = Animatable(0f)
    val streakReveal = Animatable(0f)

    val busiestRise = Animatable(0f)
    val busiestReveal = Animatable(0f)

    val shieldLock = Animatable(0f)
    val shieldReveal = Animatable(0f)

    fun palette(): RecapPalette = lerp(paletteFrom, paletteTo, paletteMix.value)

    fun backgroundColor(): Color = lerp(colors.background, colors.header, toHeader.value)

    fun textColor(): Color = lerp(
        colors.text.copy(alpha = 0.10f),
        colors.text.copy(alpha = 0.16f),
        toHeader.value
    )

    suspend fun crossfadePalette(to: RecapPalette, ms: Int) {
        paletteFrom = palette()
        paletteTo = to
        paletteMix.snapTo(0f)
        paletteMix.go(1f, ms, FastOutSlowInEasing)
    }

    suspend fun avatarTo(page: Int, ms: Int = 900, delayMs: Int = 0) = together(
        { avX.go(geo.avatar(page)[0], ms, delayMs = delayMs) },
        { avY.go(geo.avatar(page)[1], ms, delayMs = delayMs) },
        { avD.go(geo.avatar(page)[2], ms, delayMs = delayMs) }
    )
}

internal enum class StoryGesture { SwipeLeft, SwipeDown, Tap }

private const val MinPageMillis = 350L

@Composable
internal fun RecapStoryHost(
    data: RecapStoryData,
    anchors: RecapAnchors,
    onCovered: () -> Unit,
    onReturned: () -> Unit,
    onClosed: () -> Unit
) {
    val exitRequests = remember { Channel<Unit>(Channel.CONFLATED) }
    val lightBars = MaterialTheme.colorScheme.surfaceContainerLowest.luminance() > 0.5f
    Dialog(
        onDismissRequest = { exitRequests.trySend(Unit) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false
        )
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val setSystemBarsVisible: (Boolean) -> Unit = remember(window, lightBars) {
            { visible ->
                window?.let { win ->
                    val insetsController = WindowCompat.getInsetsController(win, win.decorView)
                    insetsController.apply {
                        isAppearanceLightStatusBars = lightBars
                        isAppearanceLightNavigationBars = lightBars
                        if (visible) {
                            show(WindowInsetsCompat.Type.systemBars())
                        } else {
                            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            hide(WindowInsetsCompat.Type.systemBars())
                        }
                    }
                }
            }
        }

        SideEffect {
            window?.run {
                setWindowAnimations(0)
                setDimAmount(0f)
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                @Suppress("DEPRECATION")
                clearFlags(
                    WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                        WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
                )
                addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
                @Suppress("DEPRECATION")
                statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= 28) {
                    attributes = attributes.also {
                        it.layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    isNavigationBarContrastEnforced = false
                    isStatusBarContrastEnforced = false
                }
                if (Build.VERSION.SDK_INT >= 30) {
                    attributes = attributes.also { it.fitInsetsTypes = 0 }
                } else {
                    addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                }
                WindowCompat.setDecorFitsSystemWindows(this, false)
                val insetsController = WindowCompat.getInsetsController(this, decorView)
                insetsController.apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                setSystemBarsVisible(true)
            }
        }

        RecapStory(data, anchors, exitRequests, setSystemBarsVisible, onCovered, onReturned, onClosed)
    }
}

@Composable
private fun RecapStory(
    data: RecapStoryData,
    anchors: RecapAnchors,
    exitRequests: Channel<Unit>,
    setSystemBarsVisible: (Boolean) -> Unit,
    onCovered: () -> Unit,
    onReturned: () -> Unit,
    onClosed: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()
    val currentOnCovered by rememberUpdatedState(onCovered)
    val currentOnReturned by rememberUpdatedState(onReturned)
    val currentOnClosed by rememberUpdatedState(onClosed)
    val gestures = remember { Channel<StoryGesture>(Channel.CONFLATED) }
    val colors = rememberRecapColors(data.expressiveColors)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val statusBarTop = WindowInsets.statusBars.getTop(density).toFloat()
        val effectiveTop = if (anchors.topInset > 0f) anchors.topInset else statusBarTop
        val geo = remember(constraints.maxWidth, constraints.maxHeight, effectiveTop) {
            StoryGeometry(
                width = constraints.maxWidth.toFloat(),
                height = constraints.maxHeight.toFloat(),
                top = effectiveTop,
                density = density.density
            )
        }
        val fontFamily = MaterialTheme.typography.bodyLarge.fontFamily ?: FontFamily.Default
        val s = remember(geo, colors, fontFamily) {
            StoryState(geo, anchors.card, colors, fontFamily)
        }
        val time = rememberRecapTime(running = true, held = { s.isHeld })
        val director = remember(s, setSystemBarsVisible) {
            StoryDirector(
                s = s,
                data = data,
                gestures = gestures,
                haptic = { haptics.performHapticFeedback(it) },
                setSystemBarsVisible = setSystemBarsVisible
            )
        }

        val heroCategoryColor = recapCategoryColor(
            data.stats.heroCategory?.category ?: AppCategory.PRODUCTIVE
        )
        val heroAppColor = recapCategoryColor(
            data.heroApp?.category ?: data.stats.heroCategory?.category ?: AppCategory.PRODUCTIVE
        )

        val targetAtmosphere = when (s.page) {
            P_HEY -> RecapStoryAtmosphere(
                primary = colors.accent,
                secondary = colors.accentSecondary
            )
            P_JOURNEY -> RecapStoryAtmosphere(
                primary = colors.accent,
                secondary = colors.accentTertiary
            )
            P_PERIOD -> RecapStoryAtmosphere(
                primary = colors.accentSecondary,
                secondary = colors.accent
            )
            P_WEEKDAY -> RecapStoryAtmosphere(
                primary = colors.accentSecondary,
                secondary = colors.accentTertiary
            )
            P_CATEGORY -> RecapStoryAtmosphere(
                primary = heroCategoryColor,
                secondary = colors.accent
            )
            P_APPS, P_APP, P_OP_TOP_FIVE, P_TOP_FIVE, P_TILES -> RecapStoryAtmosphere(
                primary = heroAppColor,
                secondary = colors.accent
            )
            P_PEAK -> RecapStoryAtmosphere(
                primary = colors.accent,
                secondary = colors.accentSecondary
            )
            P_STREAK -> RecapStoryAtmosphere(
                primary = colors.accentTertiary,
                secondary = colors.accentSecondary
            )
            P_BUSIEST -> RecapStoryAtmosphere(
                primary = colors.accent,
                secondary = colors.accentTertiary
            )
            P_SHIELDED -> RecapStoryAtmosphere(
                primary = colors.accent,
                secondary = colors.accentTertiary
            )
            P_PERSONA -> RecapStoryAtmosphere(
                primary = if (colors.isDark) Color(0xFF4A684F) else Color(0xFF3F5541),
                secondary = if (colors.isDark) Color(0xFFDCD07A) else Color(0xFF6E5D16)
            )
            P_RECEIPT -> RecapStoryAtmosphere(
                primary = colors.accent,
                secondary = colors.accentSecondary
            )
            P_END -> RecapStoryAtmosphere(
                primary = colors.accent,
                secondary = colors.header
            )
            else -> RecapStoryAtmosphere(
                primary = colors.accent,
                secondary = colors.accentSecondary
            )
        }

        val currentPrimaryGlow by animateColorAsState(
            targetValue = targetAtmosphere.primary,
            animationSpec = tween(durationMillis = 1000, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
            label = "AmbientPrimaryGlow"
        )

        val currentSecondaryGlow by animateColorAsState(
            targetValue = targetAtmosphere.secondary,
            animationSpec = tween(durationMillis = 1000, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
            label = "AmbientSecondaryGlow"
        )

        val ambientGlow by animateFloatAsState(
            targetValue = if (s.page >= 0) 1f else 0f,
            animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            label = "AmbientGlow"
        )

        LaunchedEffect(data, colors.isDark) {
            director.appPalette = RecapPalettes.fromIcon(context, data.heroApp?.packageName, colors.isDark)
        }

        LaunchedEffect(director) {
            val script = launch { director.run(onCovered = { currentOnCovered() }) }
            val exit = launch {
                while (true) {
                    exitRequests.receive()
                    if (director.covered) break
                }
                script.cancel()
            }
            script.join()
            exit.cancel()
            if (script.isCancelled) director.abortToPage() else director.returnToPage()
            currentOnReturned()
            withFrameNanos { }
            withFrameNanos { }
            s.backdrop.go(0f, 260, LinearEasing)
            currentOnClosed()
        }

        val swipeThreshold = with(density) { 56.dp.toPx() }
        val dragThreshold = with(density) { 18.dp.toPx() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = s.reveal.value }
                .drawBehind {
                    val backdropAlpha = s.backdrop.value * (1f - s.toHeader.value)
                    if (backdropAlpha > 0.001f) {
                        drawRect(Color.Black, alpha = backdropAlpha)
                    }
                }
                .pointerInput(s) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downTime = SystemClock.uptimeMillis()
                        s.isHeld = true
                        var isDrag = false
                        var totalX = 0f
                        var totalY = 0f
                        var hasChildConsumed = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break

                            if (change.isConsumed) {
                                hasChildConsumed = true
                            }

                            val diff = change.position - change.previousPosition
                            totalX += diff.x
                            totalY += diff.y

                            val isReceipt = s.page == P_RECEIPT

                            if (!hasChildConsumed) {
                                if (!isDrag) {
                                    if (isReceipt) {
                                        if (abs(totalX) > dragThreshold && abs(totalX) > abs(totalY)) {
                                            isDrag = true
                                        }
                                    } else {
                                        if (abs(totalX) > dragThreshold || abs(totalY) > dragThreshold) {
                                            isDrag = true
                                        }
                                    }
                                }

                                if (isDrag) {
                                    change.consume()
                                    if (s.swipeOpen && abs(totalX) > abs(totalY)) {
                                        s.dragX = (totalX * 0.28f).coerceIn(-geo.dp(70f), geo.dp(14f))
                                    }
                                }
                            }

                            if (!change.pressed) {
                                break
                            }
                        }

                        s.isHeld = false
                        val pressDuration = SystemClock.uptimeMillis() - downTime

                        if (isDrag) {
                            val horizontal = abs(totalX) > abs(totalY)
                            val isReceipt = s.page == P_RECEIPT
                            when {
                                horizontal && totalX < -swipeThreshold ->
                                    gestures.trySend(StoryGesture.SwipeLeft)

                                !horizontal && totalY > swipeThreshold && !isReceipt ->
                                    gestures.trySend(StoryGesture.SwipeDown)
                            }
                            scope.launch { animateDragBack(s) }
                        } else if (!hasChildConsumed &&
                            abs(totalX) <= dragThreshold &&
                            abs(totalY) <= dragThreshold &&
                            pressDuration < 400L
                        ) {
                            gestures.trySend(StoryGesture.Tap)
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val path = Path()
                        val corner = 26.dp.toPx()
                        onDrawWithContent {
                            val hc = s.headerClip.value
                            if (hc > 0f) {
                                val bottom = lerpF(size.height, geo.height, hc)
                                val r = corner * hc
                                path.reset()
                                path.addRoundRect(
                                    RoundRect(
                                        rect = Rect(0f, 0f, size.width, bottom),
                                        bottomLeft = CornerRadius(r),
                                        bottomRight = CornerRadius(r)
                                    )
                                )
                                clipPath(path) { this@onDrawWithContent.drawContent() }
                            } else {
                                drawContent()
                            }
                        }
                    }
            ) {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val bgAlpha = (s.reveal.value * (1f - s.toHeader.value)).coerceIn(0f, 1f)
                            if (bgAlpha > 0.001f) {
                                drawRect(s.backgroundColor(), alpha = bgAlpha)
                                if (ambientGlow > 0.001f) {
                                    val t = time.seconds
                                    val swayX = (cos(t * 0.6) * 0.04f).toFloat()
                                    val swayY = (sin(t * 0.5) * 0.035f).toFloat()
                                    val breathe = (sin(t * 0.85) * 0.025f).toFloat()

                                    val baseGlow = if (colors.isDark) 0.38f else 0.20f
                                    val glowAlpha = (baseGlow + breathe) * bgAlpha * ambientGlow

                                    val primaryCenter = Offset(
                                        x = size.width * (0.50f + swayX),
                                        y = size.height * (0.84f + swayY)
                                    )
                                    val primaryRadius = size.height * 0.72f
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                currentPrimaryGlow.copy(alpha = glowAlpha),
                                                currentPrimaryGlow.copy(alpha = glowAlpha * 0.45f),
                                                Color.Transparent
                                            ),
                                            center = primaryCenter,
                                            radius = primaryRadius
                                        ),
                                        radius = primaryRadius,
                                        center = primaryCenter
                                    )

                                    val secondaryCenter = Offset(
                                        x = size.width * (0.82f - swayX * 0.7f),
                                        y = size.height * (0.16f + swayY * 0.6f)
                                    )
                                    val secondaryRadius = size.width * 0.85f
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                currentSecondaryGlow.copy(alpha = glowAlpha * 0.45f),
                                                currentSecondaryGlow.copy(alpha = glowAlpha * 0.12f),
                                                Color.Transparent
                                            ),
                                            center = secondaryCenter,
                                            radius = secondaryRadius
                                        ),
                                        radius = secondaryRadius,
                                        center = secondaryCenter
                                    )

                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to currentSecondaryGlow.copy(alpha = glowAlpha * 0.10f),
                                                0.42f to Color.Transparent,
                                                0.72f to currentPrimaryGlow.copy(alpha = glowAlpha * 0.22f),
                                                1.0f to currentPrimaryGlow.copy(alpha = glowAlpha * 0.60f)
                                            ),
                                            startY = 0f,
                                            endY = size.height
                                        )
                                    )
                                }
                            }
                        }
                )
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .giantText(s.text, time, measurer)
                )

                RecapTheme(colors) { StoryPages(s, data, time) }

                StoryLogo(s)
                StoryAvatar(s, data)
                StoryCard(s, data, time, cardWidth = anchors.card.width)
                StoryTapPrompt(
                    s = s,
                    gestures = gestures,
                    colors = colors,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = 28.dp)
                )
            }
        }
    }
}

private suspend fun animateDragBack(s: StoryState) {
    val a = Animatable(s.dragX)
    a.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) { s.dragX = value }
}

@Composable
private fun StoryLogo(s: StoryState) {
    val geo = s.geo
    val colors = s.colors
    val targetLogoTint = if (s.page == P_PERSONA) {
        if (colors.isDark) Color(0xFFDCD07A) else Color(0xFF6E5D16)
    } else {
        if (colors.isDark) Color.White else Color.Black
    }
    val animatedLogoTint by animateColorAsState(
        targetValue = targetLogoTint,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "StoryLogoTint"
    )

    val targetX = when (s.page) {
        P_TOP_FIVE -> geo.width - geo.inset - geo.dp(78f)
        P_PERSONA -> geo.width / 2f - geo.dp(38f)
        else -> geo.inset
    }
    val animatedX by animateFloatAsState(
        targetValue = targetX,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "StoryLogoX"
    )

    Image(
        painter = painterResource(id = R.drawable.ic_zenith),
        contentDescription = "Zenith",
        colorFilter = ColorFilter.tint(animatedLogoTint),
        modifier = Modifier
            .requiredSize(32.dp, 32.dp)
            .graphicsLayer {
                translationX = animatedX
                translationY = geo.top + 32.dp.toPx()
                alpha = (1f - s.toHeader.value).coerceIn(0f, 1f)
            }
            .layoutAtOrigin()
    )
}

@Composable
private fun StoryTapPrompt(
    s: StoryState,
    gestures: Channel<StoryGesture>,
    colors: RecapColors,
    modifier: Modifier = Modifier
) {
    var showPrompt by remember { mutableStateOf(false) }

    LaunchedEffect(s.page) {
        showPrompt = false
        if (s.page in 0..P_END) {
            delay(500L)
            showPrompt = true
        }
    }

    val visible = showPrompt && !s.isHeld && s.page in 0..P_END && s.toHeader.value < 0.1f

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(350)) + scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)),
        exit = fadeOut(tween(150)) + scaleOut(tween(150)),
        modifier = modifier
    ) {
        ZenithButton(
            onClick = { gestures.trySend(StoryGesture.Tap) },
            type = ZenithButtonType.Tonal,
            size = ZenithButtonSize.Medium,
            backgroundProgress = s.slideProgress,
            backgroundProgressProvider = { s.slideProgress },
            containerColor = colors.paper.copy(alpha = if (colors.isDark) 0.85f else 0.94f),
            contentColor = colors.accent,
            pillCornerRadius = 20.dp,
            content = {
                Text(
                    text = if (s.page == P_END) "Finish" else "Next",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.text.copy(alpha = 0.95f)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = if (s.page == P_END) Icons.Filled.Check else Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = colors.accent
                )
            }
        )
    }
}

private fun Modifier.layoutAtOrigin(): Modifier = this.then(
    Modifier.layout { measurable, constraints ->
        val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(p.width, p.height) { p.place(0, 0) }
    }
)

private const val AvatarBaseDp = 160

@Composable
private fun StoryAvatar(s: StoryState, data: RecapStoryData) {
    val ring = MaterialTheme.colorScheme.outlineVariant
    val shapeDef = remember(data.profileShapeId) {
        PROFILE_SHAPES.find { it.id == data.profileShapeId } ?: PROFILE_SHAPES.first()
    }
    val profileShape = shapeDef.resolveShape()
    Box(
        modifier = Modifier
            .requiredSize(AvatarBaseDp.dp)
            .layoutAtOrigin()
            .graphicsLayer {
                val base = AvatarBaseDp.dp.toPx()
                translationX = s.avX.value - base / 2f
                translationY = s.avY.value - base / 2f
                val k = s.avD.value / base * s.avPop.value
                scaleX = k
                scaleY = k
                alpha = s.avAlpha.value
            }
            .drawWithCache {
                val outerFrame = profileShape.createOutline(size, layoutDirection, this)
                onDrawBehind {
                    val frameAlpha = s.avRingAlpha.value
                    if (frameAlpha > 0.001f) {
                        drawOutline(outline = outerFrame, color = ring, alpha = frameAlpha)
                    }
                }
            }
            .padding((AvatarBaseDp * 0.075f).dp)
            .clip(profileShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        val path = data.avatarUri.takeIf { it.isNotBlank() }
        if (path != null && File(path).exists()) {
            AsyncImage(
                model = File(path),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = data.name.firstOrNull()?.uppercase() ?: "Z",
                fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 64.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun StoryCard(
    s: StoryState,
    data: RecapStoryData,
    time: RecapTime,
    cardWidth: Float
) {
    val density = LocalDensity.current
    val widthDp = with(density) { cardWidth.toDp() }
    Box(
        modifier = Modifier
            .requiredWidth(widthDp)
            .layoutAtOrigin()
            .graphicsLayer {
                translationX = s.cardX.value
                translationY = s.cardY.value
                rotationZ = s.cardRot.value
                alpha = s.cardAlpha.value
                cameraDistance = 16f * this.density
            }
    ) {
        RecapCard(
            username = data.username,
            periodLabel = data.periodName,
            stats = data.stats,
            time = time,
            avatarUri = data.avatarUri,
            bannerUri = data.bannerUri,
            profileShapeId = data.profileShapeId,
            avatarBorderId = data.avatarBorderId
        )
    }
}

internal class StoryDirector(
    private val s: StoryState,
    private val data: RecapStoryData,
    private val gestures: Channel<StoryGesture>,
    private val haptic: (HapticFeedbackType) -> Unit,
    private val setSystemBarsVisible: (Boolean) -> Unit
) {
    var appPalette: RecapPalette = RecapPalette.fallback(s.colors.isDark)
    var covered = false
        private set

    private val geo get() = s.geo

    private val endCardTop get() = geo.height - (s.startCard.width / RecapCardAspect) - geo.dp(56f)

    private val slideDurationMs = 8500L

    suspend fun run(onCovered: () -> Unit) {
        intro(onCovered)
        hey()
        awaitSlide()
        journey()
        awaitSlide()
        period()
        awaitSlide()
        weekday()
        awaitSlide()
        category()
        awaitSlide()
        if (data.heroApp != null) {
            apps()
            awaitSlide()
            appReveal()
            awaitSlide()
            openingTopFive()
            awaitSlide()
            topFive()
            awaitSlide()
        } else {
            s.text.alpha.go(0f, 900)
        }
        tiles(hasHero = data.heroApp != null)
        awaitSlide()
        peak()
        awaitSlide()
        streak()
        awaitSlide()
        busiest()
        awaitSlide()
        shielded()
        awaitSlide()
        persona()
        awaitSlide()
        receipt()
        awaitSlide(15000L)
        end()
        awaitSlide(8000L)
    }

    private suspend fun awaitNext() = awaitGesture(StoryGesture.Tap, StoryGesture.SwipeLeft)

    private suspend fun awaitSlide(durationMs: Long = slideDurationMs) {
        while (gestures.tryReceive().isSuccess) Unit
        s.swipeOpen = true
        s.slideProgress = 0f
        val checkInterval = 25L
        var elapsed = 0L
        val openedAt = SystemClock.uptimeMillis()
        try {
            while (elapsed < durationMs) {
                val gesture = withTimeoutOrNull(checkInterval) {
                    gestures.receive()
                }
                if (gesture != null) {
                    val timeOnPage = SystemClock.uptimeMillis() - openedAt
                    if (timeOnPage >= MinPageMillis) {
                        when (gesture) {
                            StoryGesture.Tap, StoryGesture.SwipeLeft -> {
                                haptic(HapticFeedbackType.LongPress)
                                break
                            }
                            StoryGesture.SwipeDown -> {
                                throw CancellationException("Story dismissed by user via swipe down")
                            }
                        }
                    }
                }
                if (!s.isHeld) {
                    elapsed += checkInterval
                    s.slideProgress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                } else if (s.page == P_RECEIPT) {
                    elapsed = 0L
                    s.slideProgress = 0f
                }
            }
        } finally {
            s.slideProgress = 0f
            s.swipeOpen = false
        }
    }

    private suspend fun awaitGesture(vararg kinds: StoryGesture) {
        while (gestures.tryReceive().isSuccess) Unit
        s.swipeOpen = StoryGesture.SwipeLeft in kinds
        val openedAt = SystemClock.uptimeMillis()
        try {
            while (true) {
                val gesture = gestures.receive()
                if (gesture in kinds && SystemClock.uptimeMillis() - openedAt >= MinPageMillis) break
            }
        } finally {
            s.swipeOpen = false
        }
        haptic(HapticFeedbackType.LongPress)
    }

    private fun showPage(page: Int) {
        s.page = page
    }

    private suspend fun intro(onCovered: () -> Unit) {
        s.text.alpha.snapTo(0f)
        s.text.scale.snapTo(0.9f)
        s.reveal.go(1f, 160, LinearEasing)
        covered = true
        onCovered()
        setSystemBarsVisible(false)
        haptic(HapticFeedbackType.LongPress)
        together(
            { s.cardX.go(geo.width * 1.15f, 900, EmphasizedAccelerate) },
            { s.cardRot.go(16f, 900, EmphasizedAccelerate) },
            { s.text.alpha.go(1f, 800, Emphasized) },
            { s.text.scale.go(1f, 1200, Emphasized) },
            {
                delay(120)
                s.text.centerX.snapTo(0.5f)
                together(
                    { s.text.row(-1).slideIn("ZENITH", 900) },
                    { s.text.row(1).slideIn("ZENITH", 900) }
                )
            }
        )
        s.cardAlpha.snapTo(0f)
    }

    private suspend fun hey() {
        showPage(P_HEY)
        together(
            { s.text.rotation.go(0f, 1400, FastOutSlowInEasing) },
            { s.text.scale.go(0.74f, 1400, FastOutSlowInEasing) },
            {
                for (i in listOf(-2, 2, -3, 3, -4, 4)) {
                    launch { s.text.row(i).slideIn("ZENITH", 2800) }
                    delay(90)
                }
            },
            {
                s.avAlpha.snapTo(1f)
                haptic(HapticFeedbackType.TextHandleMove)
                s.avPop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
            },
            { s.pages[P_HEY].enter.go(1f, 2600, SlotMachineEasing, delayMs = 120) }
        )
    }

    private suspend fun journey() {
        showPage(P_JOURNEY)
        together(
            { s.pages[P_HEY].exit.go(1f, 500, FastOutSlowInEasing) },
            { s.avatarTo(P_JOURNEY, 800) },
            { s.avRingAlpha.go(0f, 800) },
            { s.text.offsetY.go(-geo.dp(46f), 800) },
            {
                for (i in -1..4) {
                    launch { s.text.row(i).slideOut(500) }
                    delay(35)
                }
            },
            { s.pages[P_JOURNEY].enter.go(1f, 3500, SlotMachineEasing) },
            { s.journeyArc.go(1f, 3500, SlotMachineEasing) }
        )
        haptic(HapticFeedbackType.TextHandleMove)
    }

    private suspend fun period() {
        showPage(P_PERIOD)
        together(
            { s.pages[P_JOURNEY].exit.go(1f, 500, FastOutSlowInEasing) },
            { s.avatarTo(P_PERIOD, 800) },
            {
                for (i in -1..3) {
                    launch { s.text.row(i).slideIn(data.periodName.uppercase(), 2800) }
                    delay(50)
                }
            },
            { s.pages[P_PERIOD].enter.go(1f, 3500, SlotMachineEasing) },
            { s.periodSweep.go(1f, 3500, SlotMachineEasing) }
        )
        haptic(HapticFeedbackType.LongPress)
    }

    private suspend fun weekday() {
        showPage(P_WEEKDAY)
        val dayWord = weekdayName(data.stats.favouriteWeekday).uppercase()
        together(
            { s.pages[P_PERIOD].exit.go(1f, 500, FastOutSlowInEasing) },
            { s.avatarTo(P_WEEKDAY, 800) },
            { s.text.offsetY.go(0f, 800) },
            {
                for (i in 3 downTo -1) {
                    launch { s.text.row(i).slideOut(400) }
                    delay(30)
                }
                delay(60)
                for (i in -4..4) {
                    launch { s.text.row(i).slideIn(dayWord, 2800) }
                    delay(50)
                }
            },
            { s.pages[P_WEEKDAY].enter.go(1f, 3500, SlotMachineEasing) },
            { s.weekdayDial.go(1f, 3500, SlotMachineEasing) }
        )
        haptic(HapticFeedbackType.LongPress)
    }

    private suspend fun category() {
        showPage(P_CATEGORY)
        together(
            { s.pages[P_WEEKDAY].exit.go(1f, 600, FastOutSlowInEasing) },
            { s.text.alpha.go(0f, 900, FastOutSlowInEasing) },
            { s.avatarTo(P_CATEGORY, 1000) },
            { s.pages[P_CATEGORY].enter.go(1f, 3500, SlotMachineEasing, delayMs = 150) }
        )
        haptic(HapticFeedbackType.LongPress)
    }

    private suspend fun apps() {
        showPage(P_APPS)
        val n = data.apps.size.coerceAtLeast(1)
        together(
            { s.pages[P_CATEGORY].exit.go(1f, 600, FastOutSlowInEasing) },
            { s.pages[P_APPS].enter.go(1f, 1800, Emphasized, delayMs = 150) },
            {
                s.spin.animateTo(
                    3f * n,
                    tween(3600, 250, CubicBezierEasing(0.35f, 0.1f, 0.15f, 1f))
                )
            }
        )
        haptic(HapticFeedbackType.LongPress)
        s.spinGlow.go(1f, 1100, LinearEasing)
    }

    private suspend fun appReveal() {
        showPage(P_APP)
        together(
            { s.heroApp.go(1f, 1200) },
            { s.pages[P_APPS].exit.go(1f, 650, FastOutSlowInEasing) },
            { s.pages[P_APP].enter.go(1f, 3500, SlotMachineEasing, delayMs = 200) }
        )
    }

    private suspend fun openingTopFive() {
        showPage(P_OP_TOP_FIVE)
        together(
            { s.pages[P_APP].exit.go(1f, 600, FastOutSlowInEasing) },
            { s.pages[P_OP_TOP_FIVE].enter.go(1f, 1600, LinearEasing, delayMs = 200) }
        )
    }

    private suspend fun topFive() {
        showPage(P_TOP_FIVE)
        together(
            { s.pages[P_OP_TOP_FIVE].exit.go(1f, 600, FastOutSlowInEasing) },
            { s.avatarTo(P_TOP_FIVE, 800) },
            { s.pages[P_TOP_FIVE].enter.go(1f, 1800, LinearEasing, delayMs = 200) }
        )
    }

    private suspend fun tiles(hasHero: Boolean) {
        showPage(P_TILES)
        together(
            {
                if (hasHero) {
                    s.pages[P_TOP_FIVE].exit.go(1f, 650, FastOutSlowInEasing)
                    s.avatarTo(P_TILES, 800)
                }
            },
            {
                if (hasHero) {
                    s.pages[P_TILES].enter.go(1f, 1400, delayMs = 150)
                    s.gridDrift.go(1f, 3800, LinearEasing)
                } else {
                    s.pages[P_TILES].enter.go(1f, 1400, delayMs = 250)
                    s.text.alpha.go(0f, 900)
                    s.gridDrift.go(1f, 3800, LinearEasing)
                }
            }
        )
        delay(700)
        haptic(HapticFeedbackType.LongPress)
        s.gridPick.go(1f, 800)
    }

    private suspend fun peak() {
        showPage(P_PEAK)
        together(
            { s.pages[P_TILES].exit.go(1f, 800, FastOutSlowInEasing) },
            { s.pages[P_PEAK].enter.go(1f, 1400, Emphasized) },
            { s.hours.go(1f, 1500, Emphasized, delayMs = 300) }
        )
    }

    private suspend fun streak() {
        showPage(P_STREAK)
        together(
            { s.pages[P_PEAK].exit.go(1f, 500, FastOutSlowInEasing) },
            { s.pages[P_STREAK].enter.go(1f, 3500, SlotMachineEasing) },
            { s.streakDrop.go(1f, 3500, SlotMachineEasing) }
        )
        haptic(HapticFeedbackType.LongPress)
    }

    private suspend fun busiest() {
        showPage(P_BUSIEST)
        together(
            { s.pages[P_STREAK].exit.go(1f, 500, FastOutSlowInEasing) },
            { s.pages[P_BUSIEST].enter.go(1f, 3500, SlotMachineEasing) },
            { s.busiestRise.go(1f, 3500, SlotMachineEasing) }
        )
        haptic(HapticFeedbackType.LongPress)
    }

    private suspend fun shielded() {
        showPage(P_SHIELDED)
        together(
            { s.pages[P_BUSIEST].exit.go(1f, 500, FastOutSlowInEasing) },
            { s.pages[P_SHIELDED].enter.go(1f, 3500, SlotMachineEasing) },
            { s.shieldLock.go(1f, 3500, SlotMachineEasing) }
        )
        haptic(HapticFeedbackType.LongPress)
    }

    private suspend fun persona() {
        showPage(P_PERSONA)
        s.personaSpin.snapTo(0f)
        s.personaSelect.snapTo(0f)
        s.personaBounce.snapTo(0f)
        s.personaReveal.snapTo(0f)

        together(
            { s.pages[P_SHIELDED].exit.go(1f, 600, FastOutSlowInEasing) },
            { s.pages[P_PERSONA].enter.go(1f, 950, Emphasized) },
            { s.avatarTo(P_PERSONA, 850) },
            {
                s.personaSpin.animateTo(
                    24f,
                    tween(2800, 180, CubicBezierEasing(0.33f, 0.05f, 0.15f, 1f))
                )
            }
        )
        haptic(HapticFeedbackType.LongPress)
        together(
            { s.personaSelect.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) },
            { s.personaBounce.animateTo(1f, tween(750, delayMillis = 120, easing = FastOutSlowInEasing)) }
        )
        s.personaReveal.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
    }

    private suspend fun receipt() {
        showPage(P_RECEIPT)
        together(
            { s.pages[P_PERSONA].exit.go(1f, 650, FastOutSlowInEasing) },
            { s.avatarTo(P_RECEIPT, 750) },
            { s.pages[P_RECEIPT].enter.go(1f, 3500, SlotMachineEasing, delayMs = 150) }
        )
    }

    private suspend fun end() {
        showPage(P_END)
        s.cardBack = true
        s.cardRot.snapTo(-8f)
        val cardW = s.startCard.width
        s.cardX.snapTo((geo.width - cardW) / 2f)
        s.cardY.snapTo(geo.height + geo.dp(40f))
        s.text.offsetY.snapTo(0f)
        together(
            { s.pages[P_RECEIPT].exit.go(1f, 700, EmphasizedAccelerate) },
            { s.avAlpha.go(0f, 500) },
            { s.text.alpha.go(0.9f, 1400, delayMs = 300) },
            {
                for (i in -4..4) {
                    launch { s.text.row(i).slideIn("ZENITH", 2800) }
                    delay(70)
                }
            },
            { s.cardAlpha.snapTo(1f) },
            { s.cardY.go(endCardTop, 1200, delayMs = 350) },
            { s.cardRot.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessVeryLow)) },
            { s.pages[P_END].enter.go(1f, 3500, SlotMachineEasing, delayMs = 200) }
        )
    }

    suspend fun returnToPage() {
        setSystemBarsVisible(true)
        val row0 = s.text.row(0)
        together(
            { s.pages[P_END].exit.go(1f, 400, FastOutSlowInEasing) },
            { s.toHeader.go(1f, 550, Emphasized) },
            { s.text.alpha.go(0f, 300) },
            {
                for (i in -4..4) if (i != 0) launch { s.text.row(i).slideOut(350) }
                if (row0.word != "ZENITH" || row0.fill.value < 1f) row0.slideIn("ZENITH", 400)
            },
            { s.text.rotation.go(90f, 550) },
            { s.text.scale.go(1f, 550) },
            { s.text.centerX.go(GiantTextState.CardColumnCenterX, 550) },
            { s.text.offsetY.go(0f, 550) },
            { s.avAlpha.go(0f, 250) },
            { s.cardAlpha.go(1f, 200) },
            { s.cardX.go(s.startCard.left, 550, Emphasized) },
            { s.cardY.go(s.startCard.top, 550, Emphasized) },
            { s.cardRot.go(0f, 500, Emphasized) },
            { s.headerClip.go(1f, 550, Emphasized) }
        )
    }

    suspend fun abortToPage() {
        setSystemBarsVisible(true)
        together(
            { s.pages.forEach { p -> launch { p.exit.go(1f, 350, FastOutSlowInEasing) } } },
            { s.avAlpha.go(0f, 250) },
            { s.text.alpha.go(0f, 250) },
            {
                s.cardAlpha.snapTo(1f)
                launch { s.cardX.go(s.startCard.left, 500, Emphasized) }
                launch { s.cardY.go(s.startCard.top, 500, Emphasized) }
                launch { s.cardRot.go(0f, 450, Emphasized) }
            },
            { s.toHeader.go(1f, 500, Emphasized) },
            { s.headerClip.go(1f, 500, Emphasized) }
        )
    }
}
