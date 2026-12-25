package com.etrisad.zenith.ui.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class TrueTypeVariableFontTest {

    private fun loadBundledFont(): TrueTypeVariableFont {
        val candidates = listOf(
            File("src/main/res/raw/material_symbols_rounded_variable.ttf"),
            File("app/src/main/res/raw/material_symbols_rounded_variable.ttf")
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Could not locate material_symbols_rounded_variable.ttf from ${File(".").absolutePath}")
        return TrueTypeVariableFont(file.readBytes())
    }

    private class RecordingSink : GlyphPathSink {
        var moveCount = 0
        var lineCount = 0
        var quadCount = 0
        var closeCount = 0
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var coordChecksum = 0.0

        private fun record(x: Float, y: Float) {
            assertTrue("Non-finite X coordinate: $x", x.isFinite())
            assertTrue("Non-finite Y coordinate: $y", y.isFinite())
            if (x < minX) minX = x
            if (y < minY) minY = y
            if (x > maxX) maxX = x
            if (y > maxY) maxY = y
            coordChecksum += x.toDouble() * 31.0 + y.toDouble()
        }

        override fun moveTo(x: Float, y: Float) {
            moveCount++
            record(x, y)
        }

        override fun lineTo(x: Float, y: Float) {
            lineCount++
            record(x, y)
        }

        override fun quadraticTo(cx: Float, cy: Float, x: Float, y: Float) {
            quadCount++
            record(cx, cy)
            record(x, y)
        }

        override fun close() {
            closeCount++
        }
    }

    @Test
    fun allZenithIconsResolveAndProduceValidOutlinesAcrossAxes() {
        val font = loadBundledFont()
        assertEquals(960f, font.unitsPerEm, 0.001f)

        val symbols = ZenithIcons::class.java.declaredFields
            .filter { it.type == MaterialSymbol::class.java }
            .map { field ->
                field.isAccessible = true
                field.name to (field.get(ZenithIcons) as MaterialSymbol)
            }

        assertTrue("Expected >300 icons in ZenithIcons, found ${symbols.size}", symbols.size > 300)

        val configurations = listOf(
            floatArrayOf(0f, 400f, 0f, 24f),
            floatArrayOf(1f, 400f, 0f, 24f),
            floatArrayOf(0.5f, 400f, 0f, 24f),
            floatArrayOf(0f, 400f, 0f, 20f),
            floatArrayOf(0f, 400f, 0f, 40f),
            floatArrayOf(0f, 400f, 0f, 48f),
            floatArrayOf(0f, 200f, -25f, 24f),
            floatArrayOf(1f, 700f, 200f, 48f)
        )

        for ((name, symbol) in symbols) {
            val cp = symbol.glyph.codePointAt(0)
            assertTrue("Missing codepoint for $name (U+${cp.toString(16)})", font.hasCodePoint(cp))

            for (cfg in configurations) {
                val sink = RecordingSink()
                val ok = font.buildGlyphOutline(
                    codePoint = cp,
                    fill = cfg[0],
                    weight = cfg[1],
                    grade = cfg[2],
                    opsz = cfg[3],
                    sink = sink
                )
                assertTrue("Failed to build outline for $name at ${cfg.contentToString()}", ok)
                assertTrue("No contours for $name", sink.moveCount > 0)
                assertEquals("Unbalanced close() for $name", sink.moveCount, sink.closeCount)
                assertTrue("No drawing commands for $name", sink.lineCount + sink.quadCount > 0)
                assertTrue(
                    "Out-of-bounds geometry for $name: [${sink.minX}, ${sink.maxX}] x [${sink.minY}, ${sink.maxY}]",
                    sink.minX > -250f && sink.maxX < 1210f && sink.minY > -250f && sink.maxY < 1210f
                )
            }
        }
    }

    @Test
    fun variableAxesActuallyMorphGlyphOutlines() {
        val font = loadBundledFont()
        val fillable = listOf(
            "Home" to ZenithIcons.Home,
            "Lock" to ZenithIcons.Lock,
            "Star" to ZenithIcons.Star,
            "Shield" to ZenithIcons.Shield,
            "Settings" to ZenithIcons.Settings,
            "Info" to ZenithIcons.Info,
            "Timer" to ZenithIcons.Timer
        )

        for ((name, symbol) in fillable) {
            val cp = symbol.glyph.codePointAt(0)

            val outlined = RecordingSink()
            assertTrue(font.buildGlyphOutline(cp, fill = 0f, weight = 400f, grade = 0f, opsz = 24f, sink = outlined))

            val filled = RecordingSink()
            assertTrue(font.buildGlyphOutline(cp, fill = 1f, weight = 400f, grade = 0f, opsz = 24f, sink = filled))

            val bold = RecordingSink()
            assertTrue(font.buildGlyphOutline(cp, fill = 0f, weight = 700f, grade = 0f, opsz = 24f, sink = bold))

            val thin = RecordingSink()
            assertTrue(font.buildGlyphOutline(cp, fill = 0f, weight = 200f, grade = 0f, opsz = 24f, sink = thin))

            assertNotEquals("FILL axis did not change $name", outlined.coordChecksum, filled.coordChecksum, 1.0)
            assertNotEquals("wght axis did not change $name", thin.coordChecksum, bold.coordChecksum, 1.0)
        }
    }

    @Test
    fun unknownCodePointReturnsFalseWithoutThrowing() {
        val font = loadBundledFont()
        val sink = RecordingSink()
        assertFalse(font.buildGlyphOutline(0x10FFFF, 0f, 400f, 0f, 24f, sink))
        assertEquals(0, sink.moveCount)
    }

    @Test
    fun optionalVisualContactSheetRender() {
        val outputPath = System.getProperty("zenith.renderIconSheet")
            ?: System.getenv("ZENITH_RENDER_ICON_SHEET")
            ?: return
        val font = loadBundledFont()
        val sample = listOf(
            ZenithIcons.Home to 0f,
            ZenithIcons.Home to 1f,
            ZenithIcons.Settings to 0f,
            ZenithIcons.Settings to 1f,
            ZenithIcons.Lock to 0f,
            ZenithIcons.Lock to 1f,
            ZenithIcons.Timer to 0f,
            ZenithIcons.Timer to 1f,
            ZenithIcons.Add to 0f,
            ZenithIcons.Search to 0f,
            ZenithIcons.Info to 0f,
            ZenithIcons.Info to 1f,
            ZenithIcons.Shield to 0f,
            ZenithIcons.Shield to 1f,
            ZenithIcons.ArrowBack to 0f,
            ZenithIcons.Close to 0f,
            ZenithIcons.Check to 0f,
            ZenithIcons.Alarm to 0f,
            ZenithIcons.Notifications to 0f,
            ZenithIcons.Notifications to 1f,
            ZenithIcons.Favorite to 0f,
            ZenithIcons.Favorite to 1f,
            ZenithIcons.Star to 0f,
            ZenithIcons.Star to 1f
        )

        val cols = 6
        val rows = (sample.size + cols - 1) / cols
        val cellSize = 128
        val pad = 16
        val img = BufferedImage(cols * cellSize, rows * cellSize, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(0xFFFDF8F6.toInt())
        g.fillRect(0, 0, img.width, img.height)

        for ((index, pair) in sample.withIndex()) {
            val (symbol, fill) = pair
            val col = index % cols
            val row = index / cols
            val ox = col * cellSize + pad
            val oy = row * cellSize + pad
            val iconPx = (cellSize - pad * 2).toFloat()
            val scale = iconPx / font.unitsPerEm

            val path = Path2D.Float(Path2D.WIND_NON_ZERO)
            val sink = object : GlyphPathSink {
                override fun moveTo(x: Float, y: Float) = path.moveTo((ox + x * scale).toDouble(), (oy + y * scale).toDouble())
                override fun lineTo(x: Float, y: Float) = path.lineTo((ox + x * scale).toDouble(), (oy + y * scale).toDouble())
                override fun quadraticTo(cx: Float, cy: Float, x: Float, y: Float) =
                    path.quadTo((ox + cx * scale).toDouble(), (oy + cy * scale).toDouble(), (ox + x * scale).toDouble(), (oy + y * scale).toDouble())
                override fun close() = path.closePath()
            }
            font.buildGlyphOutline(symbol.glyph.codePointAt(0), fill, 400f, 0f, 24f, sink)

            g.color = Color(0xFFEEE4E0.toInt())
            g.drawRect(ox, oy, iconPx.toInt(), iconPx.toInt())
            g.color = Color(0xFF2B1D17.toInt())
            g.fill(path)
        }
        g.dispose()

        val outFile = File(outputPath)
        outFile.parentFile?.mkdirs()
        ImageIO.write(img, "png", outFile)
    }
}
