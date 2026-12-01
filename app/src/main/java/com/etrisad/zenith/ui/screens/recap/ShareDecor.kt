package com.etrisad.zenith.ui.screens.recap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.LayoutDirection
import kotlin.random.Random

internal enum class ShareDecorLayer { Background, Midground }

private class DecorItem(
    val shape: Int,
    val color: Int,
    val x: Float,
    val y: Float,
    val size: Float,
    val rotation: Float,
    val alpha: Float
)

@Composable
internal fun ShareDecor(
    layer: ShareDecorLayer,
    seed: Long,
    modifier: Modifier = Modifier,
    edgeOnly: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    val shapes = recapShapeFamily()
    val palette = remember(cs.primary, cs.secondary, cs.tertiary) {
        listOf(cs.primary, cs.secondary, cs.tertiary)
    }
    val items = remember(seed, layer, edgeOnly) { decorItems(layer, seed, edgeOnly) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        items.forEach { item ->
            val extent = item.size * width
            val cx = item.x * width
            val cy = item.y * height
            val shape = shapes[item.shape % shapes.size]
            withTransform({
                translate(cx - extent / 2f, cy - extent / 2f)
                rotate(item.rotation, Offset(extent / 2f, extent / 2f))
            }) {
                val outline = shape.createOutline(
                    size = Size(extent, extent),
                    layoutDirection = LayoutDirection.Ltr,
                    density = this
                )
                drawOutline(
                    outline = outline,
                    color = palette[item.color % palette.size].copy(alpha = item.alpha)
                )
            }
        }
    }
}

private fun decorItems(layer: ShareDecorLayer, seed: Long, edgeOnly: Boolean): List<DecorItem> {
    val random = Random(seed * 31L + layer.ordinal)
    val count = when (layer) {
        ShareDecorLayer.Background -> if (edgeOnly) 6 else 3
        ShareDecorLayer.Midground -> if (edgeOnly) 8 else 4
    }
    val sizes = when (layer) {
        ShareDecorLayer.Background -> 0.28f..0.48f
        ShareDecorLayer.Midground -> 0.12f..0.22f
    }
    val alphas = when (layer) {
        ShareDecorLayer.Background -> 0.07f..0.12f
        ShareDecorLayer.Midground -> 0.10f..0.16f
    }

    return List(count) {
        val x: Float
        val y: Float
        if (edgeOnly) {
            when (random.nextInt(3)) {
                0 -> {
                    x = random.nextFloat() * 0.12f
                    y = 0.30f + random.nextFloat() * 0.65f
                }
                1 -> {
                    x = 0.88f + random.nextFloat() * 0.12f
                    y = 0.30f + random.nextFloat() * 0.65f
                }
                else -> {
                    x = random.nextFloat()
                    y = 0.90f + random.nextFloat() * 0.10f
                }
            }
        } else {
            x = 0.1f + random.nextFloat() * 0.8f
            y = 0.1f + random.nextFloat() * 0.55f
        }
        DecorItem(
            shape = random.nextInt(10),
            color = random.nextInt(3),
            x = x,
            y = y,
            size = sizes.start + random.nextFloat() * (sizes.endInclusive - sizes.start),
            rotation = -120f + random.nextFloat() * 240f,
            alpha = alphas.start + random.nextFloat() * (alphas.endInclusive - alphas.start)
        )
    }
}
