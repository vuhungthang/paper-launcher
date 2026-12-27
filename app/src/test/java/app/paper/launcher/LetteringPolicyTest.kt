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
    fun letteringMetricsHitMeasuredGlyphHeightTargets() {
        assertEquals(1f, LetteringPolicy.metrics(LetteringStyle.PRINT).sizeScale, 0.0001f)
        val expectedMonthNames = mapOf(
            LetteringStyle.PATRICK to 16.66f,
            LetteringStyle.DANCING to 18.0f,
            LetteringStyle.CAVEAT to 18.5f,
            LetteringStyle.REENIE to 16.28f,
        )
        for (style in handwriting) {
            val metrics = LetteringPolicy.metrics(style)
            val digital = LetteringPolicy.digitInkHeightDp(style, 35.1f)
            val weekDay = LetteringPolicy.digitInkHeightDp(style, 16.0f)
            val monthDay = LetteringPolicy.digitInkHeightDp(style, 13.5f)
            val monthName = LetteringPolicy.monthNameInkHeightDp(style, 20.6f)
            val monthInitial = LetteringPolicy.weekdayInitialInkHeightDp(style, 10.5f)
            val weekInitial = LetteringPolicy.weekdayInitialInkHeightDp(style, 11.4f)
            assertTrue("$style digital height $digital", digital in 24f..26f)
            assertTrue("$style week day height $weekDay", weekDay in 11f..12f)
            assertTrue("$style month day height $monthDay", monthDay in 9f..10f)
            assertTrue("$style month name height $monthName", monthName in 16f..19f)
            assertTrue("$style month initial height $monthInitial", monthInitial in 7.5f..8.5f)
            assertTrue("$style week initial height $weekInitial", weekInitial in 7.5f..8.5f)
            assertEquals(expectedMonthNames.getValue(style), monthName, 0.25f)
            assertEquals(25.7985f, digital, 0.05f)
            assertEquals(11.76f, weekDay, 0.05f)
            assertEquals(9.9225f, monthDay, 0.05f)
            assertEquals(7.644f, monthInitial, 0.05f)
            assertEquals(8.299f, weekInitial, 0.05f)
            assertTrue("$style line box should fit glyphs", metrics.lineHeightFactor >= 1.19f)
        }
        // Dancing and Reenie digits are scaled from their measured digit heights.
        assertTrue(LetteringPolicy.metrics(LetteringStyle.DANCING).digitScale < 1f)
        assertTrue(LetteringPolicy.metrics(LetteringStyle.REENIE).digitScale > 1.4f)
        // Reenie's word scale is raised for Words clock/date words while its month title stays right.
        assertEquals(1.17f, LetteringPolicy.metrics(LetteringStyle.REENIE).sizeScale, 0.0001f)
        assertEquals(
            16.28f,
            LetteringPolicy.monthNameInkHeightDp(LetteringStyle.REENIE, 20.6f),
            0.2f,
        )
        assertTrue(LetteringPolicy.wordsInkHeightDp(LetteringStyle.REENIE, 29f) >= 25f)
        assertEquals(
            LetteringPolicy.REENIE_SECONDARY_INK_ALPHA,
            LetteringPolicy.secondaryInkAlpha(LetteringStyle.REENIE, 0.72f),
            0.0001f,
        )
        assertEquals(
            0.72f,
            LetteringPolicy.secondaryInkAlpha(LetteringStyle.PATRICK, 0.72f),
            0.0001f,
        )
    }

    @Test
    fun dayNumberFitFactorShrinksAllNumbersForCellAndCircleClearance() {
        val advanceLimited = LetteringPolicy.dayNumberFitFactor(
            cellWidthPx = 32f,
            maxAdvancePx = 40f,
            maxInkSpanPx = 36f,
            strokePx = 1f,
            neighborClearancePx = 0.75f,
        )
        assertEquals(0.8f, advanceLimited, 0.0001f)
        val spanLimited = LetteringPolicy.dayNumberFitFactor(
            cellWidthPx = 30f,
            maxAdvancePx = 25f,
            maxInkSpanPx = 34f,
            strokePx = 1f,
            neighborClearancePx = 0.75f,
        )
        assertEquals(27.5f / 34f, spanLimited, 0.0001f)
        assertEquals(
            1f,
            LetteringPolicy.dayNumberFitFactor(
                cellWidthPx = 100f,
                maxAdvancePx = 40f,
                maxInkSpanPx = 50f,
                strokePx = 1f,
                neighborClearancePx = 0.75f,
            ),
            0.0001f,
        )
        // Circle radius uses the requested gap when roomy, shrinks it symmetrically when
        // tight, and never goes inside the ink + half-stroke boundary.
        assertEquals(
            10f,
            LetteringPolicy.penCircleRadius(
                inkHalfPx = 6f,
                desiredGapPx = 3.5f,
                availableStrokeCenterMaxPx = 20f,
                strokeHalfPx = 0.5f,
            ),
            0.0001f,
        )
        assertEquals(
            8f,
            LetteringPolicy.penCircleRadius(
                inkHalfPx = 6f,
                desiredGapPx = 3.5f,
                availableStrokeCenterMaxPx = 8f,
                strokeHalfPx = 0.5f,
            ),
            0.0001f,
        )
        assertEquals(
            6.5f,
            LetteringPolicy.penCircleRadius(
                inkHalfPx = 6f,
                desiredGapPx = 3.5f,
                availableStrokeCenterMaxPx = 4f,
                strokeHalfPx = 0.5f,
            ),
            0.0001f,
        )
    }

    @Test
    fun printDayNumberFitFactorKeeps411And100PercentExactAndFits320At200Percent() {
        val cell411 = (411f - 36.6f - 60f) / 7f
        val cell320 = (320f - 36.6f - 60f) / 7f
        val weekTwoDigit100 = 20.2f
        val weekTwoDigit200 = 40.4f
        val monthTwoDigit100 = 17.035f
        val monthTwoDigit200 = 34.07f
        // 411 dp at 100%: both calendars fit, so the shared value is exactly 1.
        assertEquals(1f, LetteringPolicy.printDayNumberFitFactor(cell411, weekTwoDigit100), 0f)
        assertEquals(1f, LetteringPolicy.printDayNumberFitFactor(cell411, monthTwoDigit100), 0f)
        // 320 dp at 100% also fits.
        assertEquals(1f, LetteringPolicy.printDayNumberFitFactor(cell320, weekTwoDigit100), 0f)
        // 320 dp at 200%: two-digit week numbers overflow and the shared factor fits them.
        val weekFactor = LetteringPolicy.printDayNumberFitFactor(cell320, weekTwoDigit200)
        val monthFactor = LetteringPolicy.printDayNumberFitFactor(cell320, monthTwoDigit200)
        assertTrue(weekFactor < 1f)
        assertTrue(monthFactor < 1f)
        assertTrue(weekTwoDigit200 * weekFactor <= cell320 + 0.001f)
        assertTrue(monthTwoDigit200 * monthFactor <= cell320 + 0.001f)
        val shared = minOf(weekFactor, monthFactor)
        assertTrue(weekTwoDigit200 * shared <= cell320 + 0.001f)
        assertTrue(monthTwoDigit200 * shared <= cell320 + 0.001f)
        assertTrue(LetteringPolicy.isTwoDigitDayLabel("27"))
        assertFalse(LetteringPolicy.isTwoDigitDayLabel("7"))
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
