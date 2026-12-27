package app.paper.launcher

import app.paper.launcher.core.HeaderMetrics
import app.paper.launcher.core.LetteringPolicy
import app.paper.launcher.core.LetteringRole
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.PenCircleGeometry
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PenCircleContainmentTest {
    private data class Bound(val left: Float, val right: Float, val top: Float, val bottom: Float, val advance: Float)

    private class GlyphFont(bytes: ByteArray) {
        private val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        private val tables: Map<String, Int>

        init {
            val count = u16(4)
            val map = LinkedHashMap<String, Int>()
            for (index in 0 until count) {
                val base = 12 + index * 16
                val tag = String(bytes, base, 4, Charsets.US_ASCII)
                map[tag] = buffer.getInt(base + 8)
            }
            tables = map
        }

        private fun u16(offset: Int): Int = buffer.getShort(offset).toInt() and 0xFFFF
        private fun i16(offset: Int): Int = buffer.getShort(offset).toInt()
        private fun table(tag: String): Int = tables[tag] ?: error("Missing table $tag")

        val unitsPerEm: Int = u16(table("head") + 18)
        private val locaLong: Boolean = i16(table("head") + 50) != 0
        val ascent: Int = i16(table("hhea") + 4)
        val descent: Int = i16(table("hhea") + 6)
        private val numberOfHMetrics: Int = u16(table("hhea") + 34)
        private val loca: Int = table("loca")
        private val glyf: Int = table("glyf")
        private val hmtx: Int = table("hmtx")
        private val cmap4: Int = run {
            val cmap = table("cmap")
            val count = u16(cmap + 2)
            var chosen = -1
            for (index in 0 until count) {
                val record = cmap + 4 + index * 8
                val platform = u16(record)
                val encoding = u16(record + 2)
                val candidate = cmap + buffer.getInt(record + 4)
                if (u16(candidate) == 4 &&
                    ((platform == 3 && encoding == 1) || platform == 0)
                ) {
                    chosen = candidate
                    if (platform == 3 && encoding == 1) break
                }
            }
            check(chosen >= 0) { "No format 4 cmap" }
            chosen
        }

        private fun glyphId(codePoint: Int): Int {
            val segCount = u16(cmap4 + 6) / 2
            val endBase = cmap4 + 14
            val startBase = endBase + segCount * 2 + 2
            val deltaBase = startBase + segCount * 2
            val rangeBase = deltaBase + segCount * 2
            for (segment in 0 until segCount) {
                val end = u16(endBase + segment * 2)
                if (codePoint <= end) {
                    val start = u16(startBase + segment * 2)
                    if (codePoint < start) return 0
                    val delta = u16(deltaBase + segment * 2)
                    val rangeOffset = u16(rangeBase + segment * 2)
                    if (rangeOffset == 0) return (codePoint + delta) and 0xFFFF
                    val address = rangeBase + segment * 2 + rangeOffset + (codePoint - start) * 2
                    val glyph = u16(address)
                    return if (glyph == 0) 0 else (glyph + delta) and 0xFFFF
                }
            }
            return 0
        }

        private fun glyphOffset(glyph: Int): Int =
            if (locaLong) buffer.getInt(loca + glyph * 4) else u16(loca + glyph * 2) * 2

        private fun advance(glyph: Int): Float {
            val index = glyph.coerceAtMost(numberOfHMetrics - 1)
            return u16(hmtx + index * 4).toFloat()
        }

        private fun bbox(glyph: Int): IntArray {
            val start = glyphOffset(glyph)
            val end = glyphOffset(glyph + 1)
            if (end <= start) return intArrayOf(0, 0, 0, 0)
            return intArrayOf(
                i16(glyf + start + 2),
                i16(glyf + start + 4),
                i16(glyf + start + 6),
                i16(glyf + start + 8),
            )
        }

        fun textBounds(text: String, sizePx: Float): Bound {
            var penX = 0f
            var left = Float.POSITIVE_INFINITY
            var right = Float.NEGATIVE_INFINITY
            var topFont = Float.NEGATIVE_INFINITY
            var bottomFont = Float.POSITIVE_INFINITY
            for (ch in text) {
                val glyph = glyphId(ch.code)
                val adv = advance(glyph) / unitsPerEm * sizePx
                val box = bbox(glyph)
                left = minOf(left, penX + box[0] / unitsPerEm * sizePx)
                right = maxOf(right, penX + box[2] / unitsPerEm * sizePx)
                bottomFont = minOf(bottomFont, box[1] / unitsPerEm * sizePx)
                topFont = maxOf(topFont, box[3] / unitsPerEm * sizePx)
                penX += adv
            }
            return Bound(left, right, -topFont, -bottomFont, penX)
        }
    }

    private fun projectFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("Missing test file: $relative")
    }

    private fun fontFor(style: LetteringStyle): GlyphFont {
        val name = when (style) {
            LetteringStyle.PATRICK -> "patrick_hand_regular.ttf"
            LetteringStyle.DANCING -> "dancing_script_wght.ttf"
            LetteringStyle.CAVEAT -> "caveat_wght.ttf"
            LetteringStyle.REENIE -> "reenie_beanie.ttf"
            LetteringStyle.PRINT -> error("Print is not handwritten")
        }
        return GlyphFont(projectFile("src/main/res/font/$name").readBytes())
    }

    private fun scaled(bound: Bound, factor: Float) = Bound(
        bound.left * factor,
        bound.right * factor,
        bound.top * factor,
        bound.bottom * factor,
        bound.advance * factor,
    )

    private fun circleLayout(
        font: GlyphFont,
        metrics: app.paper.launcher.core.LetteringMetrics,
        style: LetteringStyle,
        todayLabel: String,
        factor: Float,
        fontScale: Float,
        month: Boolean,
        compact: Boolean,
        cellWidth: Float,
    ): Pair<PenCircleGeometry.Radii, List<PenCircleGeometry.Point>>? {
        val baseFontSize = when {
            month && compact -> 12.5f
            month -> 13.5f
            compact -> 15.0f
            else -> 16.0f
        }
        val baseSizeSp = baseFontSize * LetteringPolicy.scale(style, LetteringRole.DIGIT)
        val basePx = baseSizeSp * fontScale
        val fontPx = basePx * factor
        val labels = (1..31).map { it.toString() }
        val atSize = labels.associateWith { font.textBounds(it, basePx) }
        val maxAdvance = atSize.values.maxOf { it.advance } * factor
        val minLeft = atSize.values.minOf { it.left } * factor
        val maxRight = atSize.values.maxOf { it.right } * factor
        val strokeHalf = HeaderMetrics.TODAY_PEN_STROKE_DP / 2f
        val initialFactor = LetteringPolicy.dayNumberFitFactor(
            cellWidthPx = cellWidth,
            maxAdvancePx = maxAdvance,
            maxInkSpanPx = maxRight - minLeft,
            strokePx = HeaderMetrics.TODAY_PEN_STROKE_DP,
            neighborClearancePx = HeaderMetrics.TODAY_PEN_NEIGHBOR_CLEARANCE_DP,
        )
        // Callers shrink until the factor fixed point; handled below.
        val selectedFactor = if (factor == 0f) initialFactor else factor
        val today = scaled(font.textBounds(todayLabel, basePx), selectedFactor)
        val leftNeighbor = scaled(font.textBounds("28", basePx), selectedFactor)
        val rightNeighbor = scaled(font.textBounds("22", basePx), selectedFactor)
        val centerX = (today.left + today.right) / 2f
        val inkLeft = today.left
        val inkRight = today.right
        val lineHeightPx = if (month) {
            (if (compact) {
                HeaderMetrics.HANDWRITTEN_MONTH_DAY_COMPACT_LINE_HEIGHT_SP
            } else {
                HeaderMetrics.HANDWRITTEN_MONTH_DAY_LINE_HEIGHT_SP
            }) * fontScale * selectedFactor
        } else {
            basePx * metrics.lineHeightFactor * selectedFactor
        }
        val ascentPx = font.ascent / font.unitsPerEm.toFloat() * fontPx
        val descentPx = -font.descent / font.unitsPerEm.toFloat() * fontPx
        val baseline = (lineHeightPx - (ascentPx + descentPx)) / 2f + ascentPx
        val inkTop = baseline + today.top
        val inkBottom = baseline + today.bottom
        val centerY = (inkTop + inkBottom) / 2f
        val leftBound = -cellWidth + leftNeighbor.right
        val rightBound = cellWidth + rightNeighbor.left
        val maxRadiusX = minOf(centerX - leftBound, rightBound - centerX) -
            HeaderMetrics.TODAY_PEN_NEIGHBOR_CLEARANCE_DP - strokeHalf
        val maxRadiusY = minOf(centerY, lineHeightPx - centerY) - strokeHalf
        val radii = PenCircleGeometry.radiiForContainment(
            inkLeft = inkLeft,
            inkTop = inkTop,
            inkRight = inkRight,
            inkBottom = inkBottom,
            maxRadiusX = maxRadiusX,
            maxRadiusY = maxRadiusY,
            sideGapPx = HeaderMetrics.TODAY_PEN_SIDE_GAP_DP,
            verticalGapPx = HeaderMetrics.TODAY_PEN_VERTICAL_GAP_DP,
            strokeHalfPx = strokeHalf,
        ) ?: return null
        val inner = PenCircleGeometry.innerBoundaryPoints(
            centerX,
            centerY,
            radii.radiusX,
            radii.radiusY,
            strokeHalf,
        )
        return radii to inner
    }

    @Test
    fun penCircleInnerEdgeContainsRealGlyphBoxesAt411And320ForAllHandwritingFonts() {
        val labels = listOf("22", "25", "27", "28", "7")
        for (style in listOf(
            LetteringStyle.PATRICK,
            LetteringStyle.DANCING,
            LetteringStyle.CAVEAT,
            LetteringStyle.REENIE,
        )) {
            val font = fontFor(style)
            val metrics = LetteringPolicy.metrics(style)
            for (month in listOf(false, true)) {
                for ((widthDp, fontScale, compact) in listOf(
                    Triple(411f, 1f, false),
                    Triple(320f, 2f, false),
                    Triple(320f, 2f, true),
                )) {
                    val cellWidth = (widthDp - 36.6f - 60f) / 7f
                    for (label in labels) {
                        var factor = 1f
                        var result: Pair<PenCircleGeometry.Radii, List<PenCircleGeometry.Point>>? = null
                        var steps = 0
                        while (steps < 60) {
                            // Compute the shared initial factor for this style/calendar/scale.
                            val baseFontSize = when {
                                month && compact -> 12.5f
                                month -> 13.5f
                                compact -> 15.0f
                                else -> 16.0f
                            }
                            val baseSizeSp = baseFontSize *
                                LetteringPolicy.scale(style, LetteringRole.DIGIT)
                            val basePx = baseSizeSp * fontScale
                            val allBounds = (1..31).map { font.textBounds(it.toString(), basePx) }
                            val initial = if (fontScale == 1f) 1f else LetteringPolicy.dayNumberFitFactor(
                                cellWidthPx = cellWidth,
                                maxAdvancePx = allBounds.maxOf { it.advance } * factor,
                                maxInkSpanPx = allBounds.maxOf { it.right } * factor -
                                    allBounds.minOf { it.left } * factor,
                                strokePx = HeaderMetrics.TODAY_PEN_STROKE_DP,
                                neighborClearancePx = HeaderMetrics.TODAY_PEN_NEIGHBOR_CLEARANCE_DP,
                            )
                            factor = if (steps == 0) initial else PenCircleGeometry.shrinkFitFactor(factor)
                            result = circleLayout(
                                font = font,
                                metrics = metrics,
                                style = style,
                                todayLabel = label,
                                factor = factor,
                                fontScale = fontScale,
                                month = month,
                                compact = compact,
                                cellWidth = cellWidth,
                            )
                            if (result != null) break
                            steps++
                        }
                        val resolved = result
                        assertNotNull(
                            "$style $label month=$month compact=$compact ${widthDp}dp/$fontScale no circle",
                            resolved,
                        )
                        val radii = resolved!!.first
                        val inner = resolved.second
                        val baseFontSize = when {
                            month && compact -> 12.5f
                            month -> 13.5f
                            compact -> 15.0f
                            else -> 16.0f
                        }
                        val baseSizeSp = baseFontSize *
                            LetteringPolicy.scale(style, LetteringRole.DIGIT)
                        val basePx = baseSizeSp * fontScale
                        val fontPx = basePx * factor
                        val today = scaled(font.textBounds(label, basePx), factor)
                        val lineHeightPx = if (month) {
                            (if (compact) {
                                HeaderMetrics.HANDWRITTEN_MONTH_DAY_COMPACT_LINE_HEIGHT_SP
                            } else {
                                HeaderMetrics.HANDWRITTEN_MONTH_DAY_LINE_HEIGHT_SP
                            }) * fontScale * factor
                        } else {
                            basePx * metrics.lineHeightFactor * factor
                        }
                        val ascentPx = font.ascent / font.unitsPerEm.toFloat() * fontPx
                        val descentPx = -font.descent / font.unitsPerEm.toFloat() * fontPx
                        val baseline = (lineHeightPx - (ascentPx + descentPx)) / 2f + ascentPx
                        val inkLeft = today.left
                        val inkRight = today.right
                        val inkTop = baseline + today.top
                        val inkBottom = baseline + today.bottom
                        val centerX = (inkLeft + inkRight) / 2f
                        val centerY = (inkTop + inkBottom) / 2f
                        val cutPoints = PenCircleGeometry.cutCornerInkPoints(
                            inkLeft, inkTop, inkRight, inkBottom,
                        )
                        for (point in cutPoints) {
                            assertTrue(
                                "$style $label month=$month compact=$compact ${widthDp}dp/$fontScale outside inner curve",
                                PenCircleGeometry.contains(inner, point.x, point.y),
                            )
                        }
                        if (widthDp == 411f) {
                            assertEquals(
                                "$style $label month=$month 411 factor",
                                1f,
                                factor,
                                0f,
                            )
                        }
                        assertTrue(radii.radiusX >= (inkRight - inkLeft) / 2f)
                        assertTrue(radii.radiusY >= (inkBottom - inkTop) / 2f)
                        assertEquals(64, PenCircleGeometry.centerPoints(centerX, centerY, radii.radiusX, radii.radiusY).size)
                    }
                }
            }
        }
        assertEquals(0.15f, PenCircleGeometry.CORNER_CUT_FRACTION, 0f)
    }
}
