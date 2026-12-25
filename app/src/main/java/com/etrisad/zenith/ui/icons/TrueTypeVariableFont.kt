package com.etrisad.zenith.ui.icons

import kotlin.math.min

/**
 * Receiver for TrueType outline commands in top-down em-square coordinates
 * (`[0..unitsPerEm]` horizontally and vertically).
 */
internal interface GlyphPathSink {
    fun moveTo(x: Float, y: Float)
    fun lineTo(x: Float, y: Float)
    fun quadraticTo(cx: Float, cy: Float, x: Float, y: Float)
    fun close()
}

/**
 * Pure-Kotlin TrueType variable font (`glyf` + `gvar` + `fvar` + `avar` + `cmap`) outline parser.
 *
 * Parses glyph outlines directly from raw `.ttf` bytes into vector path commands without using
 * Android's `Typeface`, `Resources.getFont`, `Paint.setFontVariationSettings`, or text shaping
 * pipeline. This makes icon rendering completely immune to OEM font overrides (e.g. MIUI/HyperOS
 * theme fonts, third-party font changers, Magisk/LSPosed global font modules) and device-specific
 * variable font `Typeface` bugs.
 */
internal class TrueTypeVariableFont(private val data: ByteArray) {

    private data class TableRange(val offset: Int, val length: Int)

    private data class AxisDef(
        val tag: String,
        val minValue: Float,
        val defaultValue: Float,
        val maxValue: Float
    )

    private data class AvarSegment(
        val fromCoords: FloatArray,
        val toCoords: FloatArray
    )

    private data class SimpleGlyph(
        val endPtsOfContours: IntArray,
        val onCurve: BooleanArray,
        val xCoords: FloatArray,
        val yCoords: FloatArray
    )

    val unitsPerEm: Float
    private val numGlyphs: Int
    private val indexToLocFormat: Int
    private val locaOffset: Int
    private val glyfOffset: Int
    private val cmap: HashMap<Int, Int>

    private val axes: List<AxisDef>
    private val avarSegments: List<AvarSegment?>

    private val gvarOffset: Int
    private val gvarAxisCount: Int
    private val gvarGlyphCount: Int
    private val gvarFlags: Int
    private val gvarDataArrayOffset: Int
    private val gvarSharedTuples: Array<FloatArray>

    init {
        val tables = parseTableDirectory()
        val head = tables["head"] ?: error("Missing head table")
        val maxp = tables["maxp"] ?: error("Missing maxp table")
        val loca = tables["loca"] ?: error("Missing loca table")
        val glyf = tables["glyf"] ?: error("Missing glyf table")
        val cmapTable = tables["cmap"] ?: error("Missing cmap table")

        unitsPerEm = u16(head.offset + 18).toFloat()
        indexToLocFormat = s16(head.offset + 50)
        numGlyphs = u16(maxp.offset + 4)
        locaOffset = loca.offset
        glyfOffset = glyf.offset
        cmap = parseCmap(cmapTable.offset)

        axes = tables["fvar"]?.let { parseFvar(it.offset) } ?: emptyList()
        avarSegments = tables["avar"]?.let { parseAvar(it.offset, axes.size) } ?: emptyList()

        val gvar = tables["gvar"]
        if (gvar != null && axes.isNotEmpty()) {
            gvarOffset = gvar.offset
            gvarAxisCount = u16(gvarOffset + 4)
            val sharedTupleCount = u16(gvarOffset + 6)
            val sharedTuplesOffset = u32(gvarOffset + 8).toInt()
            gvarGlyphCount = u16(gvarOffset + 12)
            gvarFlags = u16(gvarOffset + 14)
            gvarDataArrayOffset = u32(gvarOffset + 16).toInt()
            gvarSharedTuples = Array(sharedTupleCount) { idx ->
                val base = gvarOffset + sharedTuplesOffset + idx * gvarAxisCount * 2
                FloatArray(gvarAxisCount) { a -> f2dot14(base + a * 2) }
            }
        } else {
            gvarOffset = -1
            gvarAxisCount = 0
            gvarGlyphCount = 0
            gvarFlags = 0
            gvarDataArrayOffset = 0
            gvarSharedTuples = emptyArray()
        }
    }

    fun glyphIdForCodePoint(codePoint: Int): Int = cmap[codePoint] ?: 0

    fun hasCodePoint(codePoint: Int): Boolean {
        val gid = cmap[codePoint] ?: return false
        return gid > 0
    }

    /**
     * Extracts the glyph outline for [codePoint] at the requested variation coordinates and emits
     * top-down em-square path commands into [sink].
     *
     * @return `true` if the glyph existed and emitted at least one contour.
     */
    fun buildGlyphOutline(
        codePoint: Int,
        fill: Float,
        weight: Float,
        grade: Float,
        opsz: Float,
        sink: GlyphPathSink
    ): Boolean {
        val gid = cmap[codePoint] ?: return false
        if (gid <= 0 || gid >= numGlyphs) return false

        val normalizedCoords = normalizeAxes(fill, weight, grade, opsz)
        return emitGlyph(
            gid = gid,
            normalizedCoords = normalizedCoords,
            a = 1f,
            b = 0f,
            c = 0f,
            d = 1f,
            tx = 0f,
            ty = 0f,
            depth = 0,
            sink = sink
        )
    }

    private fun emitGlyph(
        gid: Int,
        normalizedCoords: FloatArray,
        a: Float,
        b: Float,
        c: Float,
        d: Float,
        tx: Float,
        ty: Float,
        depth: Int,
        sink: GlyphPathSink
    ): Boolean {
        if (depth > 8 || gid < 0 || gid >= numGlyphs) return false

        val glyphStart = glyphDataOffset(gid)
        val glyphEnd = glyphDataOffset(gid + 1)
        if (glyphEnd <= glyphStart) return false

        val absStart = glyfOffset + glyphStart
        val numberOfContours = s16(absStart)

        if (numberOfContours >= 0) {
            val simple = parseSimpleGlyph(absStart, numberOfContours) ?: return false
            val xCoords = simple.xCoords.copyOf()
            val yCoords = simple.yCoords.copyOf()

            if (gvarOffset >= 0 && normalizedCoords.isNotEmpty() && hasNonZeroCoord(normalizedCoords)) {
                applyGvarDeltas(
                    gid = gid,
                    normalizedCoords = normalizedCoords,
                    endPtsOfContours = simple.endPtsOfContours,
                    origX = simple.xCoords,
                    origY = simple.yCoords,
                    outX = xCoords,
                    outY = yCoords
                )
            }

            if (a != 1f || b != 0f || c != 0f || d != 1f || tx != 0f || ty != 0f) {
                for (i in xCoords.indices) {
                    val ox = xCoords[i]
                    val oy = yCoords[i]
                    xCoords[i] = a * ox + c * oy + tx
                    yCoords[i] = b * ox + d * oy + ty
                }
            }

            emitContours(
                endPtsOfContours = simple.endPtsOfContours,
                onCurve = simple.onCurve,
                xCoords = xCoords,
                yCoords = yCoords,
                sink = sink
            )
            return simple.endPtsOfContours.isNotEmpty()
        }

        // Composite glyph (numberOfContours == -1)
        var pos = absStart + 10
        var emittedAny = false
        while (pos + 4 <= glyfOffset + glyphEnd) {
            val flags = u16(pos)
            val compGid = u16(pos + 2)
            pos += 4

            val arg1: Int
            val arg2: Int
            if ((flags and ARG_1_AND_2_ARE_WORDS) != 0) {
                if ((flags and ARGS_ARE_XY_VALUES) != 0) {
                    arg1 = s16(pos)
                    arg2 = s16(pos + 2)
                } else {
                    arg1 = u16(pos)
                    arg2 = u16(pos + 2)
                }
                pos += 4
            } else {
                if ((flags and ARGS_ARE_XY_VALUES) != 0) {
                    arg1 = s8(pos)
                    arg2 = s8(pos + 1)
                } else {
                    arg1 = u8(pos)
                    arg2 = u8(pos + 1)
                }
                pos += 2
            }

            var ca = 1f
            var cb = 0f
            var cc = 0f
            var cd = 1f
            when {
                (flags and WE_HAVE_A_SCALE) != 0 -> {
                    val s = f2dot14(pos)
                    pos += 2
                    ca = s
                    cd = s
                }
                (flags and WE_HAVE_AN_X_AND_Y_SCALE) != 0 -> {
                    ca = f2dot14(pos)
                    cd = f2dot14(pos + 2)
                    pos += 4
                }
                (flags and WE_HAVE_A_TWO_BY_TWO) != 0 -> {
                    ca = f2dot14(pos)
                    cb = f2dot14(pos + 2)
                    cc = f2dot14(pos + 4)
                    cd = f2dot14(pos + 6)
                    pos += 8
                }
            }

            val compTx = if ((flags and ARGS_ARE_XY_VALUES) != 0) arg1.toFloat() else 0f
            val compTy = if ((flags and ARGS_ARE_XY_VALUES) != 0) arg2.toFloat() else 0f

            // Compose parent transform * component transform
            val na = a * ca + c * cb
            val nb = b * ca + d * cb
            val nc = a * cc + c * cd
            val nd = b * cc + d * cd
            val ntx = a * compTx + c * compTy + tx
            val nty = b * compTx + d * compTy + ty

            if (emitGlyph(compGid, normalizedCoords, na, nb, nc, nd, ntx, nty, depth + 1, sink)) {
                emittedAny = true
            }

            if ((flags and MORE_COMPONENTS) == 0) break
        }
        return emittedAny
    }

    private fun parseSimpleGlyph(absStart: Int, numberOfContours: Int): SimpleGlyph? {
        if (numberOfContours == 0) return null

        var pos = absStart + 10
        val endPts = IntArray(numberOfContours)
        for (i in 0 until numberOfContours) {
            endPts[i] = u16(pos)
            pos += 2
        }
        val numPoints = endPts[numberOfContours - 1] + 1
        if (numPoints <= 0) return null

        val instructionLength = u16(pos)
        pos += 2 + instructionLength

        val flags = IntArray(numPoints)
        var i = 0
        while (i < numPoints) {
            val flag = u8(pos++)
            flags[i++] = flag
            if ((flag and REPEAT_FLAG) != 0) {
                val repeatCount = u8(pos++)
                var r = 0
                while (r < repeatCount && i < numPoints) {
                    flags[i++] = flag
                    r++
                }
            }
        }

        val onCurve = BooleanArray(numPoints) { idx -> (flags[idx] and ON_CURVE_POINT) != 0 }
        val xCoords = FloatArray(numPoints)
        var x = 0
        for (p in 0 until numPoints) {
            val flag = flags[p]
            val dx = when {
                (flag and X_SHORT_VECTOR) != 0 -> {
                    val v = u8(pos++)
                    if ((flag and X_IS_SAME_OR_POSITIVE) != 0) v else -v
                }
                (flag and X_IS_SAME_OR_POSITIVE) != 0 -> 0
                else -> {
                    val v = s16(pos)
                    pos += 2
                    v
                }
            }
            x += dx
            xCoords[p] = x.toFloat()
        }

        val yCoords = FloatArray(numPoints)
        var y = 0
        for (p in 0 until numPoints) {
            val flag = flags[p]
            val dy = when {
                (flag and Y_SHORT_VECTOR) != 0 -> {
                    val v = u8(pos++)
                    if ((flag and Y_IS_SAME_OR_POSITIVE) != 0) v else -v
                }
                (flag and Y_IS_SAME_OR_POSITIVE) != 0 -> 0
                else -> {
                    val v = s16(pos)
                    pos += 2
                    v
                }
            }
            y += dy
            yCoords[p] = y.toFloat()
        }

        return SimpleGlyph(endPts, onCurve, xCoords, yCoords)
    }

    private fun applyGvarDeltas(
        gid: Int,
        normalizedCoords: FloatArray,
        endPtsOfContours: IntArray,
        origX: FloatArray,
        origY: FloatArray,
        outX: FloatArray,
        outY: FloatArray
    ) {
        if (gid >= gvarGlyphCount) return
        val varStartRel = gvarGlyphDataOffset(gid)
        val varEndRel = gvarGlyphDataOffset(gid + 1)
        if (varEndRel <= varStartRel) return

        val varStart = gvarOffset + gvarDataArrayOffset + varStartRel
        val varEnd = gvarOffset + gvarDataArrayOffset + varEndRel
        if (varStart + 4 > varEnd || varEnd > data.size) return

        val tupleVariationCount = u16(varStart)
        val hasSharedPoints = (tupleVariationCount and TUPLES_SHARE_POINT_NUMBERS) != 0
        val tupleCount = tupleVariationCount and TUPLE_COUNT_MASK
        val dataOffset = u16(varStart + 2)
        if (tupleCount == 0) return

        var headerPos = varStart + 4
        var dataPos = varStart + dataOffset
        if (dataPos > varEnd) return

        val sharedPoints: IntArray? = if (hasSharedPoints) {
            val (pts, nextPos) = readPackedPointNumbers(dataPos, varEnd)
            dataPos = nextPos
            pts
        } else {
            null
        }

        val numOutlinePoints = origX.size
        val allPointCount = numOutlinePoints + 4 // +4 TrueType phantom points
        val accX = FloatArray(numOutlinePoints)
        val accY = FloatArray(numOutlinePoints)

        // Reusable scratch buffers for sparse tuples (IUP)
        var touched: BooleanArray? = null
        var tupleDx: FloatArray? = null
        var tupleDy: FloatArray? = null

        val peakBuf = FloatArray(gvarAxisCount)
        val startBuf = FloatArray(gvarAxisCount)
        val endBuf = FloatArray(gvarAxisCount)

        for (t in 0 until tupleCount) {
            if (headerPos + 4 > varEnd) break
            val variationDataSize = u16(headerPos)
            val tupleIndex = u16(headerPos + 2)
            headerPos += 4

            val embeddedPeak = (tupleIndex and EMBEDDED_PEAK_TUPLE) != 0
            val intermediateRegion = (tupleIndex and INTERMEDIATE_REGION) != 0
            val privatePoints = (tupleIndex and PRIVATE_POINT_NUMBERS) != 0

            if (embeddedPeak) {
                for (a in 0 until gvarAxisCount) {
                    peakBuf[a] = f2dot14(headerPos)
                    headerPos += 2
                }
            } else {
                val sharedIdx = tupleIndex and TUPLE_INDEX_MASK
                val shared = gvarSharedTuples.getOrNull(sharedIdx)
                if (shared != null) {
                    shared.copyInto(peakBuf)
                } else {
                    peakBuf.fill(0f)
                }
            }

            if (intermediateRegion) {
                for (a in 0 until gvarAxisCount) {
                    startBuf[a] = f2dot14(headerPos)
                    headerPos += 2
                }
                for (a in 0 until gvarAxisCount) {
                    endBuf[a] = f2dot14(headerPos)
                    headerPos += 2
                }
            } else {
                for (a in 0 until gvarAxisCount) {
                    val p = peakBuf[a]
                    if (p < 0f) {
                        startBuf[a] = p
                        endBuf[a] = 0f
                    } else {
                        startBuf[a] = 0f
                        endBuf[a] = p
                    }
                }
            }

            val sliceStart = dataPos
            val sliceEnd = min(varEnd, sliceStart + variationDataSize)
            dataPos = sliceEnd

            if (variationDataSize == 0) continue

            val scalar = computeTupleScalar(normalizedCoords, peakBuf, startBuf, endBuf)
            if (scalar == 0f) continue

            var pCursor = sliceStart
            val points: IntArray? = if (privatePoints) {
                val (pts, nextPos) = readPackedPointNumbers(pCursor, sliceEnd)
                pCursor = nextPos
                pts
            } else {
                sharedPoints
            }

            val deltaCount = points?.size ?: allPointCount
            val dxList = IntArray(deltaCount)
            pCursor = readPackedDeltas(pCursor, sliceEnd, dxList)
            val dyList = IntArray(deltaCount)
            readPackedDeltas(pCursor, sliceEnd, dyList)

            if (points == null) {
                val count = min(numOutlinePoints, deltaCount)
                for (p in 0 until count) {
                    accX[p] += scalar * dxList[p]
                    accY[p] += scalar * dyList[p]
                }
            } else {
                val tFlags = touched ?: BooleanArray(numOutlinePoints).also { touched = it }
                val tDx = tupleDx ?: FloatArray(numOutlinePoints).also { tupleDx = it }
                val tDy = tupleDy ?: FloatArray(numOutlinePoints).also { tupleDy = it }
                tFlags.fill(false)
                tDx.fill(0f)
                tDy.fill(0f)

                for (k in points.indices) {
                    val pt = points[k]
                    if (pt in 0 until numOutlinePoints) {
                        tFlags[pt] = true
                        tDx[pt] = dxList[k].toFloat()
                        tDy[pt] = dyList[k].toFloat()
                    }
                }

                interpolateUntouchedPoints(
                    endPtsOfContours = endPtsOfContours,
                    origX = origX,
                    origY = origY,
                    touched = tFlags,
                    dx = tDx,
                    dy = tDy
                )

                for (p in 0 until numOutlinePoints) {
                    accX[p] += scalar * tDx[p]
                    accY[p] += scalar * tDy[p]
                }
            }
        }

        for (p in 0 until numOutlinePoints) {
            outX[p] = origX[p] + accX[p]
            outY[p] = origY[p] + accY[p]
        }
    }

    private fun computeTupleScalar(
        coords: FloatArray,
        peak: FloatArray,
        start: FloatArray,
        end: FloatArray
    ): Float {
        var scalar = 1f
        val axisCount = min(coords.size, peak.size)
        for (a in 0 until axisCount) {
            val p = peak[a]
            if (p == 0f) continue
            val c = coords[a]
            if (c == p) continue
            val s = start[a]
            val e = end[a]
            if (s > p || p > e) return 0f
            if (s < 0f && e > 0f && p != 0f) return 0f
            if (c <= s || c >= e) return 0f
            scalar *= if (c < p) {
                (c - s) / (p - s)
            } else {
                (e - c) / (e - p)
            }
        }
        return scalar
    }

    private fun interpolateUntouchedPoints(
        endPtsOfContours: IntArray,
        origX: FloatArray,
        origY: FloatArray,
        touched: BooleanArray,
        dx: FloatArray,
        dy: FloatArray
    ) {
        var contourStart = 0
        for (contourEnd in endPtsOfContours) {
            val contourLen = contourEnd - contourStart + 1
            if (contourLen <= 0) {
                contourStart = contourEnd + 1
                continue
            }

            var touchedCount = 0
            var firstTouched = -1
            for (p in contourStart..contourEnd) {
                if (touched[p]) {
                    if (firstTouched == -1) firstTouched = p
                    touchedCount++
                }
            }

            if (touchedCount == 1) {
                val shiftX = dx[firstTouched]
                val shiftY = dy[firstTouched]
                for (p in contourStart..contourEnd) {
                    if (!touched[p]) {
                        dx[p] = shiftX
                        dy[p] = shiftY
                    }
                }
            } else if (touchedCount >= 2 && touchedCount < contourLen) {
                var prevTouched = firstTouched
                var p = firstTouched + 1
                while (p <= contourEnd) {
                    if (touched[p]) {
                        iupBetween(
                            contourStart = contourStart,
                            contourEnd = contourEnd,
                            p1 = prevTouched,
                            p2 = p,
                            origX = origX,
                            origY = origY,
                            dx = dx,
                            dy = dy
                        )
                        prevTouched = p
                    }
                    p++
                }
                // Wrap around from last touched point back to firstTouched
                iupBetween(
                    contourStart = contourStart,
                    contourEnd = contourEnd,
                    p1 = prevTouched,
                    p2 = firstTouched,
                    origX = origX,
                    origY = origY,
                    dx = dx,
                    dy = dy
                )
            }

            contourStart = contourEnd + 1
        }
    }

    private fun iupBetween(
        contourStart: Int,
        contourEnd: Int,
        p1: Int,
        p2: Int,
        origX: FloatArray,
        origY: FloatArray,
        dx: FloatArray,
        dy: FloatArray
    ) {
        val x1 = origX[p1]
        val x2 = origX[p2]
        val dx1 = dx[p1]
        val dx2 = dx[p2]

        val y1 = origY[p1]
        val y2 = origY[p2]
        val dy1 = dy[p1]
        val dy2 = dy[p2]

        var cur = if (p1 == contourEnd) contourStart else p1 + 1
        while (cur != p2) {
            dx[cur] = iupAxis(origX[cur], x1, x2, dx1, dx2)
            dy[cur] = iupAxis(origY[cur], y1, y2, dy1, dy2)
            cur = if (cur == contourEnd) contourStart else cur + 1
        }
    }

    private fun iupAxis(u: Float, c1: Float, c2: Float, d1: Float, d2: Float): Float {
        if (c1 == c2) {
            return if (d1 == d2) d1 else 0f
        }
        val minC: Float
        val maxC: Float
        val dMin: Float
        val dMax: Float
        if (c1 < c2) {
            minC = c1
            maxC = c2
            dMin = d1
            dMax = d2
        } else {
            minC = c2
            maxC = c1
            dMin = d2
            dMax = d1
        }
        return when {
            u <= minC -> dMin
            u >= maxC -> dMax
            else -> dMin + ((u - minC) / (maxC - minC)) * (dMax - dMin)
        }
    }

    private fun emitContours(
        endPtsOfContours: IntArray,
        onCurve: BooleanArray,
        xCoords: FloatArray,
        yCoords: FloatArray,
        sink: GlyphPathSink
    ) {
        val upm = unitsPerEm
        var contourStart = 0
        for (contourEnd in endPtsOfContours) {
            val count = contourEnd - contourStart + 1
            if (count < 2) {
                contourStart = contourEnd + 1
                continue
            }

            // Flip Y from font space (Y-up) into screen space (Y-down).
            fun sx(idx: Int): Float = xCoords[idx]
            fun sy(idx: Int): Float = upm - yCoords[idx]

            val firstOn = onCurve[contourStart]
            val lastOn = onCurve[contourEnd]

            val startX: Float
            val startY: Float
            val iterStart: Int
            val iterEnd: Int

            when {
                firstOn -> {
                    startX = sx(contourStart)
                    startY = sy(contourStart)
                    iterStart = contourStart + 1
                    iterEnd = contourEnd
                }
                lastOn -> {
                    startX = sx(contourEnd)
                    startY = sy(contourEnd)
                    iterStart = contourStart
                    iterEnd = contourEnd - 1
                }
                else -> {
                    startX = (sx(contourEnd) + sx(contourStart)) * 0.5f
                    startY = (sy(contourEnd) + sy(contourStart)) * 0.5f
                    iterStart = contourStart
                    iterEnd = contourEnd
                }
            }

            sink.moveTo(startX, startY)

            var pendingOff = false
            var ctrlX = 0f
            var ctrlY = 0f

            for (i in iterStart..iterEnd) {
                val px = sx(i)
                val py = sy(i)
                if (onCurve[i]) {
                    if (pendingOff) {
                        sink.quadraticTo(ctrlX, ctrlY, px, py)
                        pendingOff = false
                    } else {
                        sink.lineTo(px, py)
                    }
                } else {
                    if (pendingOff) {
                        val midX = (ctrlX + px) * 0.5f
                        val midY = (ctrlY + py) * 0.5f
                        sink.quadraticTo(ctrlX, ctrlY, midX, midY)
                    }
                    ctrlX = px
                    ctrlY = py
                    pendingOff = true
                }
            }

            if (pendingOff) {
                sink.quadraticTo(ctrlX, ctrlY, startX, startY)
            } else {
                sink.lineTo(startX, startY)
            }
            sink.close()

            contourStart = contourEnd + 1
        }
    }

    private fun normalizeAxes(fill: Float, weight: Float, grade: Float, opsz: Float): FloatArray {
        if (axes.isEmpty()) return FloatArray(0)
        return FloatArray(axes.size) { idx ->
            val axis = axes[idx]
            val rawValue = when (axis.tag) {
                "FILL" -> fill
                "wght" -> weight
                "GRAD" -> grade
                "opsz" -> opsz
                else -> axis.defaultValue
            }
            val clamped = rawValue.coerceIn(axis.minValue, axis.maxValue)
            val linear = when {
                clamped < axis.defaultValue -> {
                    val span = axis.defaultValue - axis.minValue
                    if (span > 0f) (clamped - axis.defaultValue) / span else 0f
                }
                clamped > axis.defaultValue -> {
                    val span = axis.maxValue - axis.defaultValue
                    if (span > 0f) (clamped - axis.defaultValue) / span else 0f
                }
                else -> 0f
            }
            val seg = avarSegments.getOrNull(idx)
            if (seg != null) applyAvar(linear, seg) else linear
        }
    }

    private fun applyAvar(coord: Float, seg: AvarSegment): Float {
        val from = seg.fromCoords
        val to = seg.toCoords
        if (from.size < 2) return coord
        if (coord <= from[0]) return to[0]
        val last = from.lastIndex
        if (coord >= from[last]) return to[last]
        for (i in 0 until last) {
            val f0 = from[i]
            val f1 = from[i + 1]
            if (coord in f0..f1) {
                val span = f1 - f0
                return if (span == 0f) to[i] else to[i] + ((coord - f0) / span) * (to[i + 1] - to[i])
            }
        }
        return coord
    }

    private fun hasNonZeroCoord(coords: FloatArray): Boolean {
        for (c in coords) {
            if (c != 0f) return true
        }
        return false
    }

    private fun readPackedPointNumbers(startPos: Int, limit: Int): Pair<IntArray?, Int> {
        var pos = startPos
        if (pos >= limit) return null to pos
        val b0 = u8(pos++)
        if (b0 == 0) return null to pos

        val totalCount = if ((b0 and 0x80) != 0) {
            if (pos >= limit) return null to pos
            ((b0 and 0x7F) shl 8) or u8(pos++)
        } else {
            b0
        }

        val points = IntArray(totalCount)
        var written = 0
        var prev = 0
        while (written < totalCount && pos < limit) {
            val runHeader = u8(pos++)
            val is16Bit = (runHeader and 0x80) != 0
            val runLen = (runHeader and 0x7F) + 1
            for (r in 0 until runLen) {
                if (written >= totalCount) break
                val delta = if (is16Bit) {
                    if (pos + 2 > limit) break
                    val v = u16(pos)
                    pos += 2
                    v
                } else {
                    if (pos >= limit) break
                    u8(pos++)
                }
                prev += delta
                points[written++] = prev
            }
        }
        return points to pos
    }

    private fun readPackedDeltas(startPos: Int, limit: Int, out: IntArray): Int {
        var pos = startPos
        var written = 0
        val count = out.size
        while (written < count && pos < limit) {
            val runHeader = u8(pos++)
            val runLen = (runHeader and 0x3F) + 1
            val isZero = (runHeader and DELTAS_ARE_ZERO) != 0
            val isWords = (runHeader and DELTAS_ARE_WORDS) != 0

            if (isZero) {
                written = min(count, written + runLen)
            } else if (isWords) {
                for (r in 0 until runLen) {
                    if (written >= count || pos + 2 > limit) break
                    out[written++] = s16(pos)
                    pos += 2
                }
            } else {
                for (r in 0 until runLen) {
                    if (written >= count || pos >= limit) break
                    out[written++] = s8(pos++)
                }
            }
        }
        return pos
    }

    private fun glyphDataOffset(gid: Int): Int {
        return if (indexToLocFormat == 0) {
            u16(locaOffset + gid * 2) * 2
        } else {
            u32(locaOffset + gid * 4).toInt()
        }
    }

    private fun gvarGlyphDataOffset(gid: Int): Int {
        val offsetsStart = gvarOffset + 20
        return if ((gvarFlags and 0x0001) != 0) {
            u32(offsetsStart + gid * 4).toInt()
        } else {
            u16(offsetsStart + gid * 2) * 2
        }
    }

    private fun parseTableDirectory(): Map<String, TableRange> {
        val numTables = u16(4)
        val map = HashMap<String, TableRange>(numTables * 2)
        for (i in 0 until numTables) {
            val off = 12 + i * 16
            val tag = String(data, off, 4, Charsets.US_ASCII)
            val tableOff = u32(off + 8).toInt()
            val tableLen = u32(off + 12).toInt()
            map[tag] = TableRange(tableOff, tableLen)
        }
        return map
    }

    private fun parseCmap(cmapOffset: Int): HashMap<Int, Int> {
        val numSubtables = u16(cmapOffset + 2)
        var bestFormat = -1
        var bestSubOffset = -1
        var bestPriority = -1

        for (i in 0 until numSubtables) {
            val rec = cmapOffset + 4 + i * 8
            val platformId = u16(rec)
            val encodingId = u16(rec + 2)
            val subOffset = cmapOffset + u32(rec + 4).toInt()
            val format = u16(subOffset)
            val priority = when {
                platformId == 3 && encodingId == 10 && format == 12 -> 4
                platformId == 0 && encodingId == 4 && format == 12 -> 3
                platformId == 3 && encodingId == 1 && format == 4 -> 2
                platformId == 0 && encodingId == 3 && format == 4 -> 1
                else -> -1
            }
            if (priority > bestPriority) {
                bestPriority = priority
                bestFormat = format
                bestSubOffset = subOffset
            }
        }

        val map = HashMap<Int, Int>(512)
        if (bestFormat == 4) {
            val segCount = u16(bestSubOffset + 6) / 2
            val endCodesOff = bestSubOffset + 14
            val startCodesOff = endCodesOff + segCount * 2 + 2
            val idDeltaOff = startCodesOff + segCount * 2
            val idRangeOff = idDeltaOff + segCount * 2

            for (seg in 0 until segCount) {
                val endCode = u16(endCodesOff + seg * 2)
                val startCode = u16(startCodesOff + seg * 2)
                if (startCode == 0xFFFF) continue
                val idDelta = s16(idDeltaOff + seg * 2)
                val rangeOffPos = idRangeOff + seg * 2
                val rangeOff = u16(rangeOffPos)

                for (cp in startCode..endCode) {
                    val gid = if (rangeOff == 0) {
                        (cp + idDelta) and 0xFFFF
                    } else {
                        val glyphIdxAddr = rangeOffPos + rangeOff + (cp - startCode) * 2
                        val rawGid = u16(glyphIdxAddr)
                        if (rawGid != 0) (rawGid + idDelta) and 0xFFFF else 0
                    }
                    if (gid != 0) {
                        map[cp] = gid
                    }
                }
            }
        } else if (bestFormat == 12) {
            val numGroups = u32(bestSubOffset + 12).toInt()
            var pos = bestSubOffset + 16
            for (g in 0 until numGroups) {
                val startChar = u32(pos).toInt()
                val endChar = u32(pos + 4).toInt()
                val startGid = u32(pos + 8).toInt()
                pos += 12
                for (cp in startChar..endChar) {
                    val gid = startGid + (cp - startChar)
                    if (gid != 0) {
                        map[cp] = gid
                    }
                }
            }
        }
        return map
    }

    private fun parseFvar(fvarOffset: Int): List<AxisDef> {
        val axesArrayOffset = u16(fvarOffset + 4)
        val axisCount = u16(fvarOffset + 8)
        val axisSize = u16(fvarOffset + 10)
        val result = ArrayList<AxisDef>(axisCount)
        for (i in 0 until axisCount) {
            val off = fvarOffset + axesArrayOffset + i * axisSize
            val tag = String(data, off, 4, Charsets.US_ASCII)
            val minValue = fixed1616(off + 4)
            val defaultValue = fixed1616(off + 8)
            val maxValue = fixed1616(off + 12)
            result.add(AxisDef(tag, minValue, defaultValue, maxValue))
        }
        return result
    }

    private fun parseAvar(avarOffset: Int, expectedAxes: Int): List<AvarSegment?> {
        val axisCount = u16(avarOffset + 6)
        val result = ArrayList<AvarSegment?>(axisCount)
        var pos = avarOffset + 8
        for (a in 0 until min(axisCount, expectedAxes)) {
            val pairCount = u16(pos)
            pos += 2
            if (pairCount >= 2) {
                val from = FloatArray(pairCount)
                val to = FloatArray(pairCount)
                for (p in 0 until pairCount) {
                    from[p] = f2dot14(pos)
                    to[p] = f2dot14(pos + 2)
                    pos += 4
                }
                result.add(AvarSegment(from, to))
            } else {
                pos += pairCount * 4
                result.add(null)
            }
        }
        return result
    }

    private fun u8(off: Int): Int = data[off].toInt() and 0xFF
    private fun s8(off: Int): Int = data[off].toInt()
    private fun u16(off: Int): Int =
        ((data[off].toInt() and 0xFF) shl 8) or (data[off + 1].toInt() and 0xFF)
    private fun s16(off: Int): Int = u16(off).toShort().toInt()
    private fun u32(off: Int): Long =
        ((data[off].toLong() and 0xFF) shl 24) or
            ((data[off + 1].toLong() and 0xFF) shl 16) or
            ((data[off + 2].toLong() and 0xFF) shl 8) or
            (data[off + 3].toLong() and 0xFF)
    private fun s32(off: Int): Int = u32(off).toInt()
    private fun f2dot14(off: Int): Float = s16(off) / 16384f
    private fun fixed1616(off: Int): Float = s32(off) / 65536f

    companion object {
        // Simple glyph flags
        private const val ON_CURVE_POINT = 0x01
        private const val X_SHORT_VECTOR = 0x02
        private const val Y_SHORT_VECTOR = 0x04
        private const val REPEAT_FLAG = 0x08
        private const val X_IS_SAME_OR_POSITIVE = 0x10
        private const val Y_IS_SAME_OR_POSITIVE = 0x20

        // Composite glyph flags
        private const val ARG_1_AND_2_ARE_WORDS = 0x0001
        private const val ARGS_ARE_XY_VALUES = 0x0002
        private const val WE_HAVE_A_SCALE = 0x0008
        private const val MORE_COMPONENTS = 0x0020
        private const val WE_HAVE_AN_X_AND_Y_SCALE = 0x0040
        private const val WE_HAVE_A_TWO_BY_TWO = 0x0080

        // gvar flags
        private const val TUPLES_SHARE_POINT_NUMBERS = 0x8000
        private const val TUPLE_COUNT_MASK = 0x0FFF
        private const val EMBEDDED_PEAK_TUPLE = 0x8000
        private const val INTERMEDIATE_REGION = 0x4000
        private const val PRIVATE_POINT_NUMBERS = 0x2000
        private const val TUPLE_INDEX_MASK = 0x0FFF
        private const val DELTAS_ARE_ZERO = 0x80
        private const val DELTAS_ARE_WORDS = 0x40
    }
}
