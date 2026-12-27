package app.paper.launcher

import app.paper.launcher.core.CalendarStyle
import app.paper.launcher.core.ClockStyle
import app.paper.launcher.core.LetteringPolicy
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.TimeWords
import java.text.Normalizer
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LetteringPolicyTest {
    private val englishWeekdays = listOf(
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
    )
    private val englishMonths = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )
    private val vietnameseWeekdays = listOf(
        "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật",
    )
    private val vietnameseMonths = (1..12).map { "tháng $it" }
    private val arabicWeekdays = listOf(
        "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد",
    )
    private val arabicMonths = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )
    private val arabicDigits = "٠١٢٣٤٥٦٧٨٩"
    private val handwriting = LetteringStyle.entries.filter { it != LetteringStyle.PRINT }

    private fun vietnameseLetters(): String {
        val bases = "aăâeêioôơuưy"
        val tones = listOf("", "\u0301", "\u0300", "\u0309", "\u0303", "\u0323")
        val letters = LinkedHashSet<Char>()
        letters.add('đ')
        letters.add('Đ')
        for (base in bases) {
            for (case in listOf(base, base.uppercaseChar())) {
                for (tone in tones) {
                    val normalized = Normalizer.normalize("$case$tone", Normalizer.Form.NFC)
                    if (normalized.length == 1) letters.add(normalized[0])
                }
            }
        }
        return letters.joinToString("")
    }

    @Test
    fun englishWeekdayMonthAndClockTextIsCoveredByAllFourFonts() {
        val text = (englishWeekdays + englishMonths + TimeWords.widestCandidates() + "0123456789")
            .joinToString(" ")
        for (style in handwriting) {
            assertTrue("$style should cover English", LetteringPolicy.supports(style, text))
            assertEquals(style, LetteringPolicy.resolve(style, text))
        }
        assertEquals(LetteringStyle.PRINT, LetteringPolicy.resolve(LetteringStyle.PRINT, text))
    }

    @Test
    fun vietnameseWeekdayAndMonthTextFallsBackToPatrickHandWhenChosenFontLacksGlyphs() {
        val weekdays = vietnameseWeekdays.joinToString(" ")
        val months = vietnameseMonths.joinToString(" ")
        val text = "$weekdays $months"
        assertTrue(LetteringPolicy.supports(LetteringStyle.PRINT, text))
        assertTrue(LetteringPolicy.supports(LetteringStyle.PATRICK, text))
        assertTrue(LetteringPolicy.supports(LetteringStyle.DANCING, text))
        assertFalse(LetteringPolicy.supports(LetteringStyle.CAVEAT, text))
        assertFalse(LetteringPolicy.supports(LetteringStyle.REENIE, text))

        // Month-only Vietnamese text is covered, but the weekday text lacks these letters.
        assertTrue(LetteringPolicy.supports(LetteringStyle.CAVEAT, months))
        assertTrue(LetteringPolicy.supports(LetteringStyle.REENIE, months))
        val expectedMissing = setOf('ư', 'ả', 'ậ', 'ủ', 'ứ')
        assertEquals(
            expectedMissing,
            LetteringPolicy.missingCharacters(LetteringStyle.CAVEAT, weekdays).toSet(),
        )
        assertEquals(
            expectedMissing,
            LetteringPolicy.missingCharacters(LetteringStyle.REENIE, weekdays).toSet(),
        )

        assertEquals(LetteringStyle.PATRICK, LetteringPolicy.resolve(LetteringStyle.CAVEAT, text))
        assertEquals(LetteringStyle.PATRICK, LetteringPolicy.resolve(LetteringStyle.REENIE, text))
        assertEquals(LetteringStyle.PATRICK, LetteringPolicy.resolve(LetteringStyle.PATRICK, text))
        assertEquals(LetteringStyle.DANCING, LetteringPolicy.resolve(LetteringStyle.DANCING, text))

        val allLetters = vietnameseLetters()
        assertEquals(146, allLetters.length)
        assertTrue(LetteringPolicy.supports(LetteringStyle.PATRICK, allLetters))
        assertTrue(LetteringPolicy.supports(LetteringStyle.DANCING, allLetters))
        assertFalse(LetteringPolicy.supports(LetteringStyle.CAVEAT, allLetters))
        assertFalse(LetteringPolicy.supports(LetteringStyle.REENIE, allLetters))
        assertEquals(
            LetteringStyle.PATRICK,
            LetteringPolicy.resolve(LetteringStyle.REENIE, Locale.forLanguageTag("vi-VN")),
        )
        assertEquals(
            LetteringStyle.DANCING,
            LetteringPolicy.resolve(LetteringStyle.DANCING, Locale.forLanguageTag("vi-VN")),
        )
    }

    @Test
    fun arabicWeekdayMonthAndDigitsFallBackToPrintForEveryFont() {
        val text = (arabicWeekdays + arabicMonths + arabicDigits).joinToString(" ")
        assertTrue(LetteringPolicy.supports(LetteringStyle.PRINT, text))
        for (style in handwriting) {
            assertFalse("$style should lack Arabic text/digits", LetteringPolicy.supports(style, text))
            assertEquals(LetteringStyle.PRINT, LetteringPolicy.resolve(style, text))
        }
        for (style in LetteringStyle.entries) {
            assertEquals(
                LetteringStyle.PRINT,
                LetteringPolicy.resolve(style, Locale.forLanguageTag("ar-EG")),
            )
        }
        val viRequired = LetteringPolicy.requiredLocaleText(Locale.forLanguageTag("vi-VN"))
        assertTrue(viRequired.contains("Thứ Hai"))
        assertTrue(viRequired.contains("tháng 12"))
        val arRequired = LetteringPolicy.requiredLocaleText(Locale.forLanguageTag("ar-EG"))
        assertTrue(arRequired.contains("الأحد"))
        assertTrue(arRequired.contains(arabicDigits))
    }

    @Test
    fun letteringMetricsNormalizeHandwritingSizeToPrintWithSafeLineBoxes() {
        assertEquals(1f, LetteringPolicy.metrics(LetteringStyle.PRINT).sizeScale, 0.0001f)
        val expectedScales = mapOf(
            LetteringStyle.PATRICK to 1.049f,
            LetteringStyle.DANCING to 1.217f,
            LetteringStyle.CAVEAT to 1.180f,
            LetteringStyle.REENIE to 0.985f,
        )
        for ((style, expected) in expectedScales) {
            val metrics = LetteringPolicy.metrics(style)
            assertEquals("$style scale", expected, metrics.sizeScale, 0.002f)
            assertTrue("$style line box should fit glyphs", metrics.lineHeightFactor >= 1.19f)
        }
    }

    @Test
    fun defaultHeaderRequiresPrintLetteringAsWellAsDefaultClockAndCalendar() {
        assertTrue(
            LetteringPolicy.usesDefaultHeader(
                clock = ClockStyle.NONE,
                calendar = CalendarStyle.FULL,
                lettering = LetteringStyle.PRINT,
            ),
        )
        for (style in handwriting) {
            assertFalse(
                LetteringPolicy.usesDefaultHeader(
                    clock = ClockStyle.NONE,
                    calendar = CalendarStyle.FULL,
                    lettering = style,
                ),
            )
        }
        assertFalse(
            LetteringPolicy.usesDefaultHeader(
                clock = ClockStyle.DIGITAL,
                calendar = CalendarStyle.FULL,
                lettering = LetteringStyle.PRINT,
            ),
        )
        assertFalse(
            LetteringPolicy.usesDefaultHeader(
                clock = ClockStyle.NONE,
                calendar = CalendarStyle.MONTH,
                lettering = LetteringStyle.PRINT,
            ),
        )
    }
}
