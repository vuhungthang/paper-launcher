package app.paper.launcher

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledFontTest {
    private val staticFontWeights = linkedMapOf(
        "inter_400.ttf" to 400,
        "inter_450.ttf" to 450,
        "inter_500.ttf" to 500,
        "inter_600.ttf" to 600,
        "inter_700.ttf" to 700,
        "newsreader_400.ttf" to 400,
        "newsreader_450.ttf" to 450,
        "newsreader_italic_400.ttf" to 400,
    )

    private fun projectFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("Missing test file: $relative (cwd=${File(".").absolutePath})")
    }

    private class StaticFont(bytes: ByteArray) {
        private val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        private val tableOffsets: Map<String, Int>

        init {
            val numTables = u16(4)
            val offsets = LinkedHashMap<String, Int>()
            for (index in 0 until numTables) {
                val base = 12 + index * 16
                val tag = String(bytes, base, 4, Charsets.US_ASCII)
                offsets[tag] = buffer.getInt(base + 8)
            }
            tableOffsets = offsets
        }

        private fun u16(offset: Int): Int = buffer.getShort(offset).toInt() and 0xFFFF

        private fun table(tag: String): Int =
            tableOffsets[tag] ?: error("Missing table $tag")

        val tags: Set<String> get() = tableOffsets.keys
        val weightClass: Int get() = u16(table("OS/2") + 4)
        val isItalic: Boolean get() = (u16(table("head") + 44) and 0x0002) != 0

        private val numberOfHMetrics: Int by lazy { u16(table("hhea") + 34) }
        private val hmtxOffset: Int by lazy { table("hmtx") }

        private val cmap4Offset: Int by lazy {
            val cmap = table("cmap")
            val count = u16(cmap + 2)
            var subtable = -1
            for (index in 0 until count) {
                val record = cmap + 4 + index * 8
                val platform = u16(record)
                val encoding = u16(record + 2)
                val candidate = cmap + buffer.getInt(record + 4)
                if (u16(candidate) == 4 &&
                    ((platform == 3 && encoding == 1) || platform == 0)
                ) {
                    subtable = candidate
                    if (platform == 3 && encoding == 1) break
                }
            }
            check(subtable >= 0) { "No format 4 cmap subtable" }
            subtable
        }

        private fun advance(glyphId: Int): Int {
            val index = glyphId.coerceAtMost(numberOfHMetrics - 1)
            return u16(hmtxOffset + index * 4)
        }

        private fun glyphId(codePoint: Int): Int {
            check(codePoint in 0..0xFFFF) { "BMP code point required" }
            val segCount = u16(cmap4Offset + 6) / 2
            val endBase = cmap4Offset + 14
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
                    val glyphAddress = rangeBase + segment * 2 + rangeOffset + (codePoint - start) * 2
                    val glyph = u16(glyphAddress)
                    return if (glyph == 0) 0 else (glyph + delta) and 0xFFFF
                }
            }
            return 0
        }

        fun wordWidth(word: String): Int = word.sumOf { char ->
            val glyph = glyphId(char.code)
            check(glyph != 0) { "Missing glyph for '$char'" }
            advance(glyph)
        }
    }

    private fun font(name: String): StaticFont =
        StaticFont(projectFile("src/main/res/font/$name").readBytes())

    @Test
    fun staticFontsHaveRightWeightClassAndNoVariationTables() {
        val variationTables = listOf("fvar", "gvar", "avar", "HVAR", "MVAR", "cvar")
        for ((name, expectedWeight) in staticFontWeights) {
            val parsed = font(name)
            assertEquals("$name OS/2 weight", expectedWeight, parsed.weightClass)
            for (table in variationTables) {
                assertFalse("$name still has variable table $table", table in parsed.tags)
            }
            assertEquals(name.contains("italic"), parsed.isItalic)
        }
    }

    @Test
    fun staticFontWeightsHaveDifferentGlyphWidths() {
        val inter = listOf(400, 450, 500, 600, 700).map { font("inter_$it.ttf").wordWidth("Phone") }
        assertTrue("Inter widths should increase with weight: $inter", inter.zipWithNext().all { (a, b) -> b > a })

        val newsreader = listOf(400, 450).map { font("newsreader_$it.ttf").wordWidth("Quiet") }
        assertTrue("Newsreader widths should differ: $newsreader", newsreader[1] > newsreader[0])

        val roman = font("newsreader_400.ttf").wordWidth("Quiet")
        val italic = font("newsreader_italic_400.ttf").wordWidth("Quiet")
        assertTrue("Italic width should differ from roman", roman != italic)
    }

    @Test
    fun fontThemeUsesStaticFilesForEachUsedWeight() {
        val theme = projectFile("src/main/java/app/paper/launcher/ui/PaperTheme.kt").readText()
        staticFontWeights.keys.forEach { file ->
            val resource = "R.font." + file.removeSuffix(".ttf")
            assertTrue("PaperTheme missing $resource", theme.contains(resource))
        }
        assertFalse(theme.contains("FontVariation"))
        assertFalse(theme.contains("inter_vf"))
        assertFalse(theme.contains("newsreader_vf"))
        assertFalse(theme.contains("newsreader_italic_vf"))
    }

    @Test
    fun oflLicensesAreBundledInTheApkAssets() {
        val inter = projectFile("src/main/assets/licenses/OFL-Inter.txt").readText()
        val newsreader = projectFile("src/main/assets/licenses/OFL-Newsreader.txt").readText()
        assertTrue(inter.contains("SIL Open Font License"))
        assertTrue(inter.contains("Version 1.1"))
        assertTrue(newsreader.contains("SIL Open Font License"))
        assertTrue(newsreader.contains("Version 1.1"))
    }
}
