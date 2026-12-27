package app.paper.launcher

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledFontTest {
    private fun projectFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("Missing test file: $relative (cwd=${File(".").absolutePath})")
    }

    private fun readAxes(file: File): Map<String, Triple<Float, Float, Float>> {
        val bytes = file.readBytes()
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val numTables = buffer.getShort(4).toInt() and 0xFFFF
        var fvarOffset = -1
        for (index in 0 until numTables) {
            val base = 12 + index * 16
            val tag = String(bytes, base, 4, Charsets.US_ASCII)
            if (tag == "fvar") {
                fvarOffset = buffer.getInt(base + 8)
                break
            }
        }
        assertTrue("${file.name} has no fvar table", fvarOffset >= 0)
        val axisOffset = buffer.getShort(fvarOffset + 4).toInt() and 0xFFFF
        val axisCount = buffer.getShort(fvarOffset + 8).toInt() and 0xFFFF
        val axisSize = buffer.getShort(fvarOffset + 10).toInt() and 0xFFFF
        val axes = LinkedHashMap<String, Triple<Float, Float, Float>>()
        for (index in 0 until axisCount) {
            val base = fvarOffset + axisOffset + index * axisSize
            val tag = String(bytes, base, 4, Charsets.US_ASCII)
            val min = buffer.getInt(base + 4) / 65536f
            val default = buffer.getInt(base + 8) / 65536f
            val max = buffer.getInt(base + 12) / 65536f
            axes[tag] = Triple(min, default, max)
        }
        return axes
    }

    @Test
    fun bundledFontsAreVariableWithWeightAndOpticalSizeAxes() {
        val inter = readAxes(projectFile("src/main/res/font/inter_vf.ttf"))
        assertTrue("Inter needs wght", "wght" in inter)
        assertTrue("Inter needs opsz", "opsz" in inter)
        val interWeight = inter.getValue("wght")
        assertTrue(interWeight.first <= 400f && interWeight.second == 400f && interWeight.third >= 700f)

        val newsreader = readAxes(projectFile("src/main/res/font/newsreader_vf.ttf"))
        val newsreaderItalic = readAxes(projectFile("src/main/res/font/newsreader_italic_vf.ttf"))
        for (axes in listOf(newsreader, newsreaderItalic)) {
            assertTrue("Newsreader needs wght", "wght" in axes)
            assertTrue("Newsreader needs opsz", "opsz" in axes)
            val weight = axes.getValue("wght")
            assertTrue(weight.first <= 400f && weight.third >= 500f)
        }
    }

    @Test
    fun fontThemeAppliesExplicitVariationSettingsForEachWeight() {
        val theme = projectFile("src/main/java/app/paper/launcher/ui/PaperTheme.kt").readText()
        assertTrue("Variable weight setting missing", theme.contains("FontVariation.weight(weight)"))
        assertTrue("Explicit opsz setting missing", theme.contains("FontVariation.Setting(\"opsz\""))
        listOf("interFont(400)", "interFont(450)", "interFont(500)", "interFont(600)", "interFont(700)").forEach {
            assertTrue("Missing Inter weight $it", theme.contains(it))
        }
        listOf(
            "newsreaderFont(400, FontStyle.Normal)",
            "newsreaderFont(450, FontStyle.Normal)",
            "newsreaderFont(500, FontStyle.Normal)",
            "newsreaderFont(400, FontStyle.Italic)",
            "newsreaderFont(450, FontStyle.Italic)",
        ).forEach {
            assertTrue("Missing Newsreader weight/style $it", theme.contains(it))
        }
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
