package com.etrisad.zenith.ui.screens.profile

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.avatarRing(
    border: AvatarBorder?,
    width: Dp,
    fallback: Brush,
    animate: Boolean = true,
    shape: Shape = CircleShape
): Modifier = composed {
    val brush = if (border == null) fallback else borderBrushFor(border)
    val effect = if (border == null || !animate) BorderEffect.NONE else border.effect
    val shaderMatrix = remember { Matrix() }

    when (effect) {
        BorderEffect.NONE -> {
            then(
                Modifier.drawWithContent {
                    drawContent()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawShapeOutline(
                        outline = outline,
                        brush = brush,
                        style = Stroke(width.toPx())
                    )
                }
            )
        }
        BorderEffect.SPIN -> {
            val transition = rememberInfiniteTransition(label = "ringSpin")
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 6000, easing = LinearEasing)
                ),
                label = "ringAngle"
            )
            then(
                Modifier.drawWithContent {
                    drawContent()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawShapeOutlineRotated(
                        outline = outline,
                        brush = brush,
                        style = Stroke(width.toPx()),
                        angle = angle,
                        matrix = shaderMatrix
                    )
                }
            )
        }
        BorderEffect.SHINE -> {
            val transition = rememberInfiniteTransition(label = "ringShine")
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3500, easing = LinearEasing)
                ),
                label = "shineAngle"
            )
            val shineBrush = remember {
                Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.1f to Color.White.copy(alpha = 0.85f),
                    0.2f to Color.Transparent,
                    1.0f to Color.Transparent
                )
            }
            then(
                Modifier.drawWithContent {
                    drawContent()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val stroke = width.toPx()
                    drawShapeOutline(
                        outline = outline,
                        brush = brush,
                        style = Stroke(stroke)
                    )
                    drawShapeOutlineRotated(
                        outline = outline,
                        brush = shineBrush,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                        angle = angle,
                        matrix = shaderMatrix
                    )
                }
            )
        }
        BorderEffect.PULSE -> {
            val transition = rememberInfiniteTransition(label = "ringPulse")
            val pulse by transition.animateFloat(
                initialValue = 0.4f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1400, easing = LinearEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                ),
                label = "pulseAlpha"
            )
            then(
                Modifier.drawWithContent {
                    drawContent()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawShapeOutline(
                        outline = outline,
                        brush = brush,
                        style = Stroke(width.toPx(), cap = StrokeCap.Round)
                    )
                    drawShapeOutline(
                        outline = outline,
                        brush = SolidColor(Color.White.copy(alpha = pulse * 0.5f)),
                        style = Stroke((width + 2.dp).toPx(), cap = StrokeCap.Round)
                    )
                }
            )
        }
        BorderEffect.WAVE -> {
            val transition = rememberInfiniteTransition(label = "ringWave")
            val angle by transition.animateFloat(
                initialValue = -12f,
                targetValue = 12f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1000, easing = LinearEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                ),
                label = "waveAngle"
            )
            then(
                Modifier.drawWithContent {
                    drawContent()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawShapeOutlineRotated(
                        outline = outline,
                        brush = brush,
                        style = Stroke(width.toPx()),
                        angle = angle,
                        matrix = shaderMatrix
                    )
                }
            )
        }
    }
}

private fun DrawScope.drawShapeOutlineRotated(
    outline: Outline,
    brush: Brush,
    style: Stroke,
    angle: Float,
    matrix: Matrix
) {
    if (brush is ShaderBrush) {
        matrix.resetToPivotedTransform(
            pivotX = size.width / 2f,
            pivotY = size.height / 2f,
            rotationZ = angle
        )
        brush.transform = matrix
    }
    drawShapeOutline(outline = outline, brush = brush, style = style)
}

private fun DrawScope.drawShapeOutline(
    outline: Outline,
    brush: Brush,
    style: Stroke
) {
    when (outline) {
        is Outline.Rectangle -> drawRect(brush, outline.rect.topLeft, outline.rect.size, style = style)
        is Outline.Rounded -> {
            val path = Path().apply { addRoundRect(outline.roundRect) }
            drawPath(path, brush, style = style)
        }
        is Outline.Generic -> drawPath(outline.path, brush, style = style)
    }
}
