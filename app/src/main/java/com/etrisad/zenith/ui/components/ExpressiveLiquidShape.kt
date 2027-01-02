package com.etrisad.zenith.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.ZenithMotion
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh

enum class ExpressiveLiquidTone {
    PRIMARY,
    SECONDARY,
    TERTIARY,
    ERROR
}

data class ExpressiveLiquidPalette(
    val baseContainer: Color,
    val liquidColor: Color,
    val accentColor: Color,
    val onLiquidColor: Color
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val CURATED_EXPRESSIVE_SHAPES: List<@Composable () -> Shape> = listOf(
    { MaterialShapes.Sunny.toShape() },
    { MaterialShapes.Clover4Leaf.toShape() },
    { MaterialShapes.Cookie9Sided.toShape() },
    { MaterialShapes.Cookie7Sided.toShape() },
    { MaterialShapes.SoftBurst.toShape() },
    { MaterialShapes.Gem.toShape() },
    { MaterialShapes.Flower.toShape() },
    { MaterialShapes.Cookie6Sided.toShape() },
    { MaterialShapes.VerySunny.toShape() },
    { MaterialShapes.Puffy.toShape() },
    { MaterialShapes.Cookie12Sided.toShape() },
    { MaterialShapes.Clover8Leaf.toShape() },
    { MaterialShapes.Pentagon.toShape() },
    { MaterialShapes.SoftBoom.toShape() },
    { MaterialShapes.Cookie4Sided.toShape() },
    { MaterialShapes.Arch.toShape() },
    { MaterialShapes.PuffyDiamond.toShape() },
    { MaterialShapes.Ghostish.toShape() },
    { MaterialShapes.PixelCircle.toShape() },
    { MaterialShapes.Slanted.toShape() }
)

fun expressiveShapeCount(): Int = CURATED_EXPRESSIVE_SHAPES.size

fun resolveExpressiveShapeIndices(
    ids: List<String>,
    canonicalIndices: Map<String, Int> = emptyMap(),
    preferAllUnique: Boolean = false
): List<Int> {
    val shapeCount = CURATED_EXPRESSIVE_SHAPES.size
    if (ids.isEmpty() || shapeCount == 0) return emptyList()
    val used = mutableSetOf<Int>()
    val resolved = ArrayList<Int>(ids.size)
    ids.forEachIndexed { index, id ->
        val raw = canonicalIndices[id] ?: ((id.hashCode() and 0x7fffffff) % shapeCount)
        var candidate = ((raw % shapeCount) + shapeCount) % shapeCount
        val prev = resolved.lastOrNull()
        if (preferAllUnique && shapeCount >= ids.size) {
            var guard = 0
            while (candidate in used && guard < shapeCount) {
                candidate = (candidate + 1) % shapeCount
                guard++
            }
            used.add(candidate)
        } else if (prev != null && candidate == prev) {
            candidate = (candidate + 1) % shapeCount
        }
        resolved.add(candidate)
    }
    return resolved
}

@Composable
fun resolveExpressiveShape(shapeIndex: Int): Shape {
    val count = CURATED_EXPRESSIVE_SHAPES.size
    val safeIndex = ((shapeIndex % count) + count) % count
    return CURATED_EXPRESSIVE_SHAPES[safeIndex]()
}

fun expressiveLiquidPaletteFor(
    index: Int,
    colorScheme: ColorScheme,
    toneOverride: ExpressiveLiquidTone? = null,
    baseContainerOverride: Color? = null
): ExpressiveLiquidPalette {
    val baseContainer = baseContainerOverride ?: colorScheme.surfaceContainerLow
    val tone = toneOverride ?: when (((index % 3) + 3) % 3) {
        0 -> ExpressiveLiquidTone.PRIMARY
        1 -> ExpressiveLiquidTone.SECONDARY
        else -> ExpressiveLiquidTone.TERTIARY
    }
    return when (tone) {
        ExpressiveLiquidTone.PRIMARY -> ExpressiveLiquidPalette(
            baseContainer = baseContainer,
            liquidColor = colorScheme.primaryContainer,
            accentColor = colorScheme.primary,
            onLiquidColor = colorScheme.onPrimaryContainer
        )
        ExpressiveLiquidTone.SECONDARY -> ExpressiveLiquidPalette(
            baseContainer = baseContainer,
            liquidColor = colorScheme.secondaryContainer,
            accentColor = colorScheme.secondary,
            onLiquidColor = colorScheme.onSecondaryContainer
        )
        ExpressiveLiquidTone.TERTIARY -> ExpressiveLiquidPalette(
            baseContainer = baseContainer,
            liquidColor = colorScheme.tertiaryContainer,
            accentColor = colorScheme.tertiary,
            onLiquidColor = colorScheme.onTertiaryContainer
        )
        ExpressiveLiquidTone.ERROR -> ExpressiveLiquidPalette(
            baseContainer = baseContainer,
            liquidColor = colorScheme.errorContainer,
            accentColor = colorScheme.error,
            onLiquidColor = colorScheme.onErrorContainer
        )
    }
}

internal fun dampedElasticOffset(raw: Float, maxDisplacementPx: Float): Float {
    if (maxDisplacementPx <= 0f) return 0f
    return (maxDisplacementPx * tanh((raw / (maxDisplacementPx * 2.1f)).toDouble())).toFloat()
}

fun Modifier.drawExpressiveWaveFill(
    progress: Float,
    baseColor: Color,
    liquidColor: Color,
    phaseOffset: Float
): Modifier = drawWithCache {
    val clamped = progress.coerceIn(0f, 1f)
    val width = size.width
    val height = size.height
    val wavePath = if (clamped > 0.001f && clamped < 0.995f && width > 0f && height > 0f) {
        val visualFill = 0.14f + clamped * 0.74f
        val baseY = height * (1f - visualFill)
        val amplitude = (height * 0.042f).coerceIn(2.5f, 7f)
        val frequency = (2f * PI.toFloat()) / (width * 1.15f)
        val steps = 28
        val stepX = width / steps
        Path().apply {
            val startY = baseY + amplitude * sin(phaseOffset)
            moveTo(0f, startY)
            for (i in 1..steps) {
                val x = i * stepX
                val y = baseY + amplitude * sin(x * frequency + phaseOffset)
                lineTo(x, y)
            }
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
    } else {
        null
    }

    onDrawBehind {
        drawRect(color = baseColor)
        when {
            clamped >= 0.995f -> drawRect(color = liquidColor)
            wavePath != null -> drawPath(path = wavePath, color = liquidColor)
        }
    }
}

@Composable
fun ExpressiveLiquidShapeTile(
    itemKey: Any,
    progress: Float,
    index: Int,
    shapeIndex: Int,
    palette: ExpressiveLiquidPalette,
    modifier: Modifier = Modifier,
    shapeModifier: Modifier = Modifier,
    shapeSize: Dp = 104.dp,
    shapeInnerHorizontalPadding: Dp = 12.dp,
    shapeInnerVerticalPadding: Dp = 8.dp,
    animateProgress: Boolean = true,
    animateOnEnter: Boolean = true,
    enableHoldDrag: Boolean = true,
    onClick: (() -> Unit)? = null,
    shapeContent: @Composable BoxScope.(displayProgress: Float) -> Unit,
    belowContent: @Composable ColumnScope.() -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val durationScale = LocalAnimationDurationScale.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val shape = resolveExpressiveShape(shapeIndex)
    val clampedProgress = progress.coerceIn(0f, 1f)

    var animatedTarget by remember(itemKey, animateProgress, animateOnEnter) {
        mutableFloatStateOf(if (animateProgress && animateOnEnter && !reduceMotion) 0f else clampedProgress)
    }
    LaunchedEffect(itemKey, clampedProgress, animateProgress, animateOnEnter, reduceMotion) {
        animatedTarget = clampedProgress
    }
    val displayProgress by animateFloatAsState(
        targetValue = if (animateProgress && !reduceMotion) animatedTarget else clampedProgress,
        animationSpec = ZenithMotion.defaultSpatial(durationScale = durationScale),
        label = "ExpressiveLiquidFill"
    )

    val maxDragXPx = with(density) { 14.dp.toPx() }
    val maxDragYPx = with(density) { 10.dp.toPx() }
    var isPressed by remember(itemKey) { mutableStateOf(false) }
    var isHolding by remember(itemKey) { mutableStateOf(false) }
    var targetDragOffset by remember(itemKey) { mutableStateOf(Offset.Zero) }

    val latestOnClick by rememberUpdatedState(onClick)
    val latestReduceMotion by rememberUpdatedState(reduceMotion)
    val latestEnableHoldDrag by rememberUpdatedState(enableHoldDrag)

    val animatedOffset by animateOffsetAsState(
        targetValue = if (!reduceMotion) targetDragOffset else Offset.Zero,
        animationSpec = if (isHolding) {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh
            )
        } else {
            ZenithMotion.scaledSpring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                baseStiffness = 420f,
                durationScale = durationScale
            )
        },
        label = "ExpressiveHoldOffset"
    )

    val targetScale = when {
        reduceMotion || onClick == null -> 1f
        isHolding -> 1.07f
        isPressed -> 0.94f
        else -> 1f
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = ZenithMotion.fastSpatial(durationScale = durationScale),
        label = "ExpressiveTileScale"
    )
    val animatedRotation = if (!reduceMotion && maxDragXPx > 0f) {
        (animatedOffset.x / maxDragXPx) * 5.5f
    } else {
        0f
    }

    val baseWavePhase = remember(index, shapeIndex) {
        ((index * 1.15f + shapeIndex * 0.45f) % (2f * PI.toFloat()))
    }
    val sloshPhase = if (!reduceMotion && maxDragXPx > 0f) {
        (animatedOffset.x / maxDragXPx) * 0.9f
    } else {
        0f
    }

    val interactiveModifier = if (onClick != null) {
        Modifier
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick {
                    latestOnClick?.invoke()
                    true
                }
            }
            .pointerInput(itemKey, maxDragXPx, maxDragYPx) {
                val holdThresholdMs = viewConfiguration.longPressTimeoutMillis.coerceIn(180L, 280L)
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id
                    isPressed = true
                    var rawOffset = Offset.Zero
                    var gestureFinished = false
                    var holdActivated = false

                    val waitResult = withTimeoutOrNull(holdThresholdMs) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == pointerId }
                            if (change == null || !change.pressed) {
                                if (change != null && !change.isConsumed) {
                                    isPressed = false
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnClick?.invoke()
                                } else {
                                    isPressed = false
                                }
                                gestureFinished = true
                                break
                            }
                            if (change.isConsumed) {
                                isPressed = false
                                gestureFinished = true
                                break
                            }
                            val moved = change.position - down.position
                            if (moved.getDistance() > touchSlop) {
                                isPressed = false
                                gestureFinished = true
                                break
                            }
                        }
                    }

                    if (!gestureFinished && waitResult == null) {
                        if (latestEnableHoldDrag && !latestReduceMotion) {
                            holdActivated = true
                            isHolding = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == pointerId }
                                if (change == null || !change.pressed) {
                                    break
                                }
                                val delta = change.positionChange()
                                if (delta != Offset.Zero) {
                                    rawOffset += delta
                                    targetDragOffset = Offset(
                                        x = dampedElasticOffset(rawOffset.x, maxDragXPx),
                                        y = dampedElasticOffset(rawOffset.y, maxDragYPx)
                                    )
                                }
                                change.consume()
                            }
                        } else {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == pointerId }
                                if (change == null || !change.pressed) {
                                    if (change != null && !change.isConsumed) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnClick?.invoke()
                                    }
                                    break
                                }
                                if (change.isConsumed) break
                            }
                        }
                    }

                    isPressed = false
                    if (holdActivated) {
                        isHolding = false
                        targetDragOffset = Offset.Zero
                    }
                }
            }
    } else {
        Modifier
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .zIndex(if (isHolding || animatedOffset != Offset.Zero) 2f else 0f)
            .then(interactiveModifier)
    ) {
        Box(
            modifier = Modifier
                .size(shapeSize)
                .graphicsLayer {
                    translationX = animatedOffset.x
                    translationY = animatedOffset.y
                    scaleX = animatedScale
                    scaleY = animatedScale
                    rotationZ = animatedRotation
                }
                .then(shapeModifier)
                .clip(shape)
                .drawExpressiveWaveFill(
                    progress = displayProgress,
                    baseColor = palette.baseContainer,
                    liquidColor = palette.liquidColor,
                    phaseOffset = baseWavePhase + sloshPhase
                )
                .padding(
                    horizontal = shapeInnerHorizontalPadding,
                    vertical = shapeInnerVerticalPadding
                ),
            contentAlignment = Alignment.Center
        ) {
            shapeContent(displayProgress)
        }
        belowContent()
    }
}
