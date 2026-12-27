package app.paper.launcher.core

import java.time.DayOfWeek
import java.time.Month
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.util.Locale

enum class LetteringStyle(val stored: String) {
    PRINT("print"),
    PATRICK("patrick"),
    DANCING("dancing"),
    CAVEAT("caveat"),
    REENIE("reenie");

    companion object {
        val DEFAULT = PRINT

        fun fromStored(value: String?): LetteringStyle =
            entries.firstOrNull { it.stored.equals(value?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

data class LetteringMetrics(
    val sizeScale: Float,
    val lineHeightFactor: Float,
    val xHeightEm: Float,
    val capHeightEm: Float,
)

object LetteringPolicy {
    // Mean of the printed header's Newsreader (.426/.670) and Inter (.546/.728)
    // x-height/cap-height ratios: handwriting fonts are matched to that visual size.
    private const val PRINT_X_HEIGHT_EM = 0.486f
    private const val PRINT_CAP_HEIGHT_EM = 0.699f

    private fun metrics(
        xHeightEm: Float,
        capHeightEm: Float,
        lineHeightFactor: Float,
    ): LetteringMetrics {
        val scale = ((PRINT_X_HEIGHT_EM / xHeightEm) + (PRINT_CAP_HEIGHT_EM / capHeightEm)) / 2f
        return LetteringMetrics(
            sizeScale = scale,
            lineHeightFactor = lineHeightFactor,
            xHeightEm = xHeightEm,
            capHeightEm = capHeightEm,
        )
    }

    private val PRINT_METRICS = LetteringMetrics(
        sizeScale = 1f,
        lineHeightFactor = 1f,
        xHeightEm = PRINT_X_HEIGHT_EM,
        capHeightEm = PRINT_CAP_HEIGHT_EM,
    )
    private val PATRICK_METRICS = metrics(xHeightEm = 0.467f, capHeightEm = 0.661f, lineHeightFactor = 1.40f)
    private val DANCING_METRICS = metrics(xHeightEm = 0.332f, capHeightEm = 0.720f, lineHeightFactor = 1.45f)
    private val CAVEAT_METRICS = metrics(xHeightEm = 0.400f, capHeightEm = 0.610f, lineHeightFactor = 1.33f)
    private val REENIE_METRICS = metrics(xHeightEm = 0.500f, capHeightEm = 0.700f, lineHeightFactor = 1.19f)

    fun metrics(style: LetteringStyle): LetteringMetrics = when (style) {
        LetteringStyle.PRINT -> PRINT_METRICS
        LetteringStyle.PATRICK -> PATRICK_METRICS
        LetteringStyle.DANCING -> DANCING_METRICS
        LetteringStyle.CAVEAT -> CAVEAT_METRICS
        LetteringStyle.REENIE -> REENIE_METRICS
    }

    fun usesHandwrittenHeader(style: LetteringStyle): Boolean = style != LetteringStyle.PRINT

    fun usesDefaultHeader(
        clock: ClockStyle,
        calendar: CalendarStyle,
        lettering: LetteringStyle,
    ): Boolean = lettering == LetteringStyle.PRINT &&
        HeaderFormatting.usesDefaultHeader(clock, calendar)

    /**
     * All letter/digit text a header may need in this locale: localized full/short/narrow
     * weekday and month names (including standalone forms) and locale/ASCII digits.
     */
    fun requiredLocaleText(locale: Locale): String = buildString {
        val styles = listOf(
            TextStyle.FULL,
            TextStyle.SHORT,
            TextStyle.NARROW,
            TextStyle.FULL_STANDALONE,
            TextStyle.SHORT_STANDALONE,
            TextStyle.NARROW_STANDALONE,
        )
        for (textStyle in styles) {
            for (day in DayOfWeek.entries) {
                runCatching { day.getDisplayName(textStyle, locale) }.getOrNull()?.let {
                    append(it)
                    append(' ')
                }
            }
            for (month in Month.entries) {
                runCatching { month.getDisplayName(textStyle, locale) }.getOrNull()?.let {
                    append(it)
                    append(' ')
                }
            }
        }
        val zero = DecimalStyle.of(locale).zeroDigit
        for (digit in 0..9) append(zero + digit)
        append("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789")
    }

    fun missingCharacters(style: LetteringStyle, text: String): String {
        if (style == LetteringStyle.PRINT) return ""
        val ranges = rangesFor(style)
        val missing = StringBuilder()
        val seen = HashSet<Int>()
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            index += Character.charCount(codePoint)
            if (!Character.isLetterOrDigit(codePoint)) continue
            if (!seen.add(codePoint)) continue
            if (!inRanges(ranges, codePoint)) {
                missing.appendCodePoint(codePoint)
            }
        }
        return missing.toString()
    }

    fun supports(style: LetteringStyle, text: String): Boolean =
        missingCharacters(style, text).isEmpty()

    fun resolve(chosen: LetteringStyle, requiredText: String): LetteringStyle = when {
        chosen == LetteringStyle.PRINT -> LetteringStyle.PRINT
        supports(chosen, requiredText) -> chosen
        supports(LetteringStyle.PATRICK, requiredText) -> LetteringStyle.PATRICK
        else -> LetteringStyle.PRINT
    }

    fun resolve(chosen: LetteringStyle, locale: Locale): LetteringStyle =
        resolve(chosen, requiredLocaleText(locale))

    private fun inRanges(ranges: IntArray, codePoint: Int): Boolean {
        var low = 0
        var high = ranges.size / 2 - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val start = ranges[mid * 2]
            val end = ranges[mid * 2 + 1]
            when {
                codePoint < start -> high = mid - 1
                codePoint > end -> low = mid + 1
                else -> return true
            }
        }
        return false
    }

    private fun rangesFor(style: LetteringStyle): IntArray = when (style) {
        LetteringStyle.PRINT -> IntArray(0)
        LetteringStyle.PATRICK -> PATRICK_RANGES
        LetteringStyle.DANCING -> DANCING_RANGES
        LetteringStyle.CAVEAT -> CAVEAT_RANGES
        LetteringStyle.REENIE -> REENIE_RANGES
    }

    // Exact cmap letter/digit ranges from the unmodified bundled TTF files.
    private val PATRICK_RANGES = intArrayOf(
        0x0030, 0x0039, 0x0041, 0x005A, 0x0061, 0x007A, 0x00AA, 0x00AA, 0x00B2, 0x00B3,
        0x00B9, 0x00BA, 0x00BC, 0x00BE, 0x00C0, 0x00D6, 0x00D8, 0x00F6, 0x00F8, 0x017F,
        0x0192, 0x0192, 0x01A0, 0x01A1, 0x01AF, 0x01B0, 0x01CD, 0x01D4, 0x01F0, 0x01F0,
        0x01FA, 0x01FF, 0x0218, 0x021B, 0x0237, 0x0237, 0x02BC, 0x02BC, 0x02C6, 0x02C7,
        0x03A9, 0x03A9, 0x03BB, 0x03BC, 0x03C0, 0x03C0, 0x1E00, 0x1E01, 0x1E3E, 0x1E3F,
        0x1E80, 0x1E85, 0x1EA0, 0x1EF9, 0x2070, 0x2070, 0x2074, 0x2079, 0x207F, 0x207F,
    )
    private val DANCING_RANGES = intArrayOf(
        0x0030, 0x0039, 0x0041, 0x005A, 0x0061, 0x007A, 0x00AA, 0x00AA, 0x00B2, 0x00B3,
        0x00B5, 0x00B5, 0x00B9, 0x00BA, 0x00BC, 0x00BE, 0x00C0, 0x00D6, 0x00D8, 0x00F6,
        0x00F8, 0x017E, 0x018F, 0x018F, 0x0192, 0x0192, 0x01A0, 0x01A1, 0x01AF, 0x01B0,
        0x01C4, 0x01CC, 0x01E6, 0x01E7, 0x01EA, 0x01EB, 0x01FA, 0x021B, 0x022A, 0x022D,
        0x0230, 0x0233, 0x0237, 0x0237, 0x0259, 0x0259, 0x02BC, 0x02BC, 0x02C6, 0x02C7,
        0x02C9, 0x02C9, 0x1E80, 0x1E85, 0x1E9E, 0x1E9E, 0x1EA0, 0x1EF9, 0x2074, 0x2074,
        0xFB01, 0xFB02,
    )
    private val CAVEAT_RANGES = intArrayOf(
        0x0030, 0x0039, 0x0041, 0x005A, 0x0061, 0x007A, 0x00AA, 0x00AA, 0x00B2, 0x00B3,
        0x00B5, 0x00B5, 0x00B9, 0x00BA, 0x00BC, 0x00BE, 0x00C0, 0x00D6, 0x00D8, 0x00F6,
        0x00F8, 0x017E, 0x018F, 0x018F, 0x0192, 0x0192, 0x01C4, 0x01CC, 0x01D4, 0x01D4,
        0x01E5, 0x01E5, 0x01E7, 0x01E7, 0x01E9, 0x01EB, 0x01EF, 0x01EF, 0x01F1, 0x01F5,
        0x01FA, 0x021B, 0x021F, 0x021F, 0x0237, 0x0237, 0x0259, 0x0259, 0x0292, 0x0292,
        0x02BC, 0x02BC, 0x02C6, 0x02C7, 0x02C9, 0x02C9, 0x03BC, 0x03BC, 0x0400, 0x045F,
        0x0462, 0x0463, 0x046A, 0x046B, 0x0472, 0x0475, 0x048A, 0x04A5, 0x04A8, 0x04FF,
        0x0510, 0x0513, 0x051A, 0x051D, 0x0524, 0x0529, 0x052E, 0x052F, 0x1E0C, 0x1E0D,
        0x1E24, 0x1E25, 0x1E44, 0x1E45, 0x1E5A, 0x1E5B, 0x1E62, 0x1E63, 0x1E6C, 0x1E6D,
        0x1E80, 0x1E85, 0x1E92, 0x1E93, 0x1EB8, 0x1EB9, 0x1EBC, 0x1EBD, 0x1ECA, 0x1ECD,
        0x1EE4, 0x1EE5, 0x1EF2, 0x1EF3, 0x1EF8, 0x1EF9, 0x2070, 0x2070, 0x2074, 0x2079,
        0x2080, 0x2089, 0x2153, 0x2154, 0x215B, 0x215E, 0xFB00, 0xFB04,
    )
    private val REENIE_RANGES = intArrayOf(
        0x0030, 0x0039, 0x0041, 0x005A, 0x0061, 0x007A, 0x00AA, 0x00AA, 0x00B2, 0x00B3,
        0x00B5, 0x00B5, 0x00B9, 0x00BA, 0x00BC, 0x00BE, 0x00C0, 0x00D6, 0x00D8, 0x00F6,
        0x00F8, 0x0107, 0x010C, 0x0113, 0x0116, 0x011B, 0x0122, 0x0123, 0x012A, 0x012B,
        0x012E, 0x012F, 0x0131, 0x0131, 0x0136, 0x0137, 0x0139, 0x013E, 0x0141, 0x0148,
        0x014C, 0x014D, 0x0150, 0x015B, 0x0160, 0x0165, 0x016A, 0x016B, 0x016E, 0x0173,
        0x0178, 0x017E, 0x0192, 0x0192, 0x0218, 0x0219, 0x02C6, 0x02C7, 0x0394, 0x0394,
        0x03A9, 0x03A9, 0x03BC, 0x03BC, 0x03C0, 0x03C0, 0x2126, 0x2126, 0xFB01, 0xFB02,
    )
}
