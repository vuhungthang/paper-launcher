package app.paper.launcher

import app.paper.launcher.core.CalendarGrid
import app.paper.launcher.core.CalendarStyle
import app.paper.launcher.core.ClockStyle
import app.paper.launcher.core.DatePatternProvider
import app.paper.launcher.core.HeaderChoice
import app.paper.launcher.core.HeaderFormatting
import app.paper.launcher.core.HeaderLayoutPolicy
import app.paper.launcher.core.HeaderMetrics
import app.paper.launcher.core.HomeCompactLayout
import app.paper.launcher.core.LetteringPolicy
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.TimeScheduling
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private class RecordingPatterns(
    private val patterns: Map<String, String>,
) : DatePatternProvider {
    val calls = ArrayList<Pair<Locale, String>>()

    override fun bestPattern(locale: Locale, skeleton: String): String {
        calls.add(locale to skeleton)
        return patterns[skeleton] ?: error("unexpected skeleton $skeleton")
    }
}

class HeaderFormattingTest {
    @Test
    fun digitalUsesHmSkeletonFor24HourAndHmFor12HourWithoutAmPm() {
        val patterns24 = RecordingPatterns(mapOf("Hm" to "HH:mm"))
        val time24 = HeaderFormatting.digitalTime(
            time = LocalTime.of(21, 40),
            locale = Locale.US,
            is24Hour = true,
            patterns = patterns24,
        )
        assertEquals("21:40", time24)
        assertEquals(listOf(Locale.US to "Hm"), patterns24.calls)

        val patterns12 = RecordingPatterns(mapOf("hm" to "h:mm a"))
        val time12 = HeaderFormatting.digitalTime(
            time = LocalTime.of(9, 40),
            locale = Locale.US,
            is24Hour = false,
            patterns = patterns12,
        )
        assertEquals("9:40", time12)
        assertEquals(listOf(Locale.US to "hm"), patterns12.calls)
        assertFalse(time12.contains("AM", ignoreCase = true))
    }

    @Test
    fun withoutAmPmPreservesQuotedLiterals() {
        assertEquals("h:mm", HeaderFormatting.withoutAmPm("h:mm a"))
        assertEquals("h:mm", HeaderFormatting.withoutAmPm("a h:mm"))
        assertEquals("hh:mm", HeaderFormatting.withoutAmPm("hh:mm"))
        assertEquals("h'h a'", HeaderFormatting.withoutAmPm("h'h a' a"))
        assertEquals("H.mm", HeaderFormatting.withoutAmPm("H.mm"))
        assertEquals("h:mm", HeaderFormatting.withoutAmPm("h:mm b"))
        assertEquals("h:mm", HeaderFormatting.withoutAmPm("B h:mm"))
        assertEquals("h:mm", HeaderFormatting.withoutAmPm("h:mm B"))
        assertEquals("h:mm", HeaderFormatting.withoutAmPm("h:mm\u202Fa"))
        assertEquals("h:mm z", HeaderFormatting.withoutAmPm("h:mm a B z"))
        assertEquals("h 'a'", HeaderFormatting.withoutAmPm("h 'a' B"))
        // 'A' is not a day-period letter and stays untouched.
        assertEquals("h:mm A", HeaderFormatting.withoutAmPm("h:mm A"))
    }

    @Test
    fun digitalTimeStripsDayPeriodLettersWithoutHardcodedFallback() {
        val patterns24 = RecordingPatterns(mapOf("Hm" to "HH.mm B"))
        assertEquals(
            "21.40",
            HeaderFormatting.digitalTime(
                time = LocalTime.of(21, 40),
                locale = Locale.US,
                is24Hour = true,
                patterns = patterns24,
            ),
        )
        val patterns12 = RecordingPatterns(mapOf("hm" to "h:mm b"))
        assertEquals(
            "9:40",
            HeaderFormatting.digitalTime(
                time = LocalTime.of(9, 40),
                locale = Locale.US,
                is24Hour = false,
                patterns = patterns12,
            ),
        )
    }

    @Test
    fun talkBackTimeIncludesAmPmInTwelveHourWhileVisibleClockDoesNot() {
        val time = LocalTime.of(9, 40)
        val am = RecordingPatterns(mapOf("hm" to "h:mm a"))
        assertEquals(
            "9:40",
            HeaderFormatting.digitalTime(time, Locale.US, is24Hour = false, patterns = am),
        )
        assertEquals(
            "9:40 AM",
            HeaderFormatting.spokenTime(
                time = time,
                clock = ClockStyle.DIGITAL,
                locale = Locale.US,
                is24Hour = false,
                patterns = am,
            ),
        )
        assertEquals(
            "9:40 AM",
            HeaderFormatting.spokenTime(
                time = time,
                clock = ClockStyle.ANALOG,
                locale = Locale.US,
                is24Hour = false,
                patterns = am,
            ),
        )
        val dayPeriodB = RecordingPatterns(mapOf("hm" to "h:mm B"))
        assertEquals(
            "9:40",
            HeaderFormatting.digitalTime(time, Locale.US, is24Hour = false, patterns = dayPeriodB),
        )
        assertEquals(
            "9:40 AM",
            HeaderFormatting.spokenTime(
                time = time,
                clock = ClockStyle.DIGITAL,
                locale = Locale.US,
                is24Hour = false,
                patterns = dayPeriodB,
            ),
        )
        val missingMarker = RecordingPatterns(mapOf("hm" to "h:mm"))
        assertEquals(
            "9:40 AM",
            HeaderFormatting.spokenTime(
                time = time,
                clock = ClockStyle.DIGITAL,
                locale = Locale.US,
                is24Hour = false,
                patterns = missingMarker,
            ),
        )
        val hour24 = RecordingPatterns(mapOf("Hm" to "HH:mm"))
        assertEquals(
            "21:40",
            HeaderFormatting.spokenTime(
                time = LocalTime.of(21, 40),
                clock = ClockStyle.DIGITAL,
                locale = Locale.US,
                is24Hour = true,
                patterns = hour24,
            ),
        )
    }

    @Test
    fun digitalReserveSamplesAreFixedAndCoverAllHours() {
        val samples = HeaderFormatting.digitalReserveSamples()
        assertEquals(24, samples.size)
        assertEquals(LocalTime.of(0, 0), samples.first())
        assertEquals(LocalTime.of(23, 41), samples.last())
        assertEquals((0..23).toList(), samples.map { it.hour })
        assertEquals(samples, HeaderFormatting.digitalReserveSamples())
    }

    @Test
    fun digitalReserveTimesCacheByLanguageAndHourFormat() {
        val locale = Locale.forLanguageTag("en-CA")
        val patterns = RecordingPatterns(mapOf("Hm" to "HH:mm", "hm" to "hh:mm"))
        val first = HeaderFormatting.digitalReserveTimes(locale, is24Hour = true, patterns = patterns)
        assertEquals(24, first.size)
        assertEquals("00:00", first.first())
        val callsAfterFirst = patterns.calls.size
        val second = HeaderFormatting.digitalReserveTimes(locale, is24Hour = true, patterns = patterns)
        assertSame(first, second)
        assertEquals(callsAfterFirst, patterns.calls.size)

        val twelve = HeaderFormatting.digitalReserveTimes(locale, is24Hour = false, patterns = patterns)
        assertEquals("12:00", twelve.first())
        assertFalse(first === twelve)
        assertTrue(patterns.calls.size > callsAfterFirst)
        val twelveAgain = HeaderFormatting.digitalReserveTimes(locale, is24Hour = false, patterns = patterns)
        assertSame(twelve, twelveAgain)
    }

    @Test
    fun digitalReserveTimesCacheEvictsBeyondEightEntries() {
        val patterns = RecordingPatterns(mapOf("Hm" to "HH:mm"))
        val locales = listOf(
            Locale.US,
            Locale.UK,
            Locale.CANADA,
            Locale.FRANCE,
            Locale.GERMANY,
            Locale.ITALY,
            Locale.JAPAN,
            Locale.CHINA,
            Locale.KOREA,
        )
        val first = HeaderFormatting.digitalReserveTimes(locales[0], true, patterns)
        assertSame(first, HeaderFormatting.digitalReserveTimes(locales[0], true, patterns))
        for (index in 1 until 8) {
            HeaderFormatting.digitalReserveTimes(locales[index], true, patterns)
        }
        val callsAfterEight = patterns.calls.size
        // The ninth distinct key evicts the oldest entry (locales[0]).
        HeaderFormatting.digitalReserveTimes(locales[8], true, patterns)
        assertEquals(callsAfterEight + 24, patterns.calls.size)
        val callsAfterNinth = patterns.calls.size
        val recomputed = HeaderFormatting.digitalReserveTimes(locales[0], true, patterns)
        assertFalse(first === recomputed)
        assertEquals(callsAfterNinth + 24, patterns.calls.size)
    }

    @Test
    fun defaultHeaderMatchesOnlyNoneAndFullDate() {
        assertEquals(
            true,
            HeaderFormatting.usesDefaultHeader(ClockStyle.NONE, CalendarStyle.FULL),
        )
        assertEquals(
            false,
            HeaderFormatting.usesDefaultHeader(ClockStyle.NONE, CalendarStyle.SHORT),
        )
        assertEquals(
            false,
            HeaderFormatting.usesDefaultHeader(ClockStyle.DIGITAL, CalendarStyle.FULL),
        )
        assertEquals(
            false,
            HeaderFormatting.usesDefaultHeader(ClockStyle.NONE, CalendarStyle.MONTH),
        )
    }

    @Test
    fun shortDateUsesBestSkeletonAndLocaleOrderAndNames() {
        val usPatterns = RecordingPatterns(mapOf("EEEMMMd" to "EEE, MMM d"))
        val us = HeaderFormatting.shortDate(
            date = LocalDate.of(2026, 12, 27),
            locale = Locale.US,
            patterns = usPatterns,
        )
        assertEquals("Sun, Dec 27", us)
        assertEquals(listOf(Locale.US to "EEEMMMd"), usPatterns.calls)

        val gb = Locale.forLanguageTag("en-GB")
        val gbPatterns = RecordingPatterns(mapOf("EEEMMMd" to "EEE d MMM"))
        assertEquals(
            "Sun 27 Dec",
            HeaderFormatting.shortDate(LocalDate.of(2026, 12, 27), gb, gbPatterns),
        )

        val fr = Locale.FRENCH
        val frPatterns = RecordingPatterns(mapOf("EEEMMMd" to "EEE d MMM"))
        assertEquals(
            "dim. 27 déc.",
            HeaderFormatting.shortDate(LocalDate.of(2026, 12, 27), fr, frPatterns),
        )
    }

    @Test
    fun visibleTimesAndShortDateUseLocaleDecimalDigitsAndReserveCoversEveryDigit() {
        val patterns = RecordingPatterns(
            mapOf(
                "Hm" to "H:mm",
                "hm" to "h:mm a",
                "EEEMMMd" to "d MMM",
            ),
        )
        val time = LocalTime.of(21, 40)
        val ar = Locale.forLanguageTag("ar-EG")
        val fa = Locale.forLanguageTag("fa-IR")
        val th = Locale.forLanguageTag("th-TH-u-nu-thai")
        assertEquals("٢١:٤٠", HeaderFormatting.digitalTime(time, ar, is24Hour = true, patterns = patterns))
        assertEquals("۲۱:۴۰", HeaderFormatting.digitalTime(time, fa, is24Hour = true, patterns = patterns))
        assertEquals("๒๑:๔๐", HeaderFormatting.digitalTime(time, th, is24Hour = true, patterns = patterns))
        assertEquals("21:40", HeaderFormatting.digitalTime(time, Locale.US, is24Hour = true, patterns = patterns))
        assertEquals(
            "٩:٤٠",
            HeaderFormatting.digitalTime(LocalTime.of(9, 40), ar, is24Hour = false, patterns = patterns),
        )
        val arShort = HeaderFormatting.shortDate(LocalDate.of(2026, 12, 27), ar, patterns)
        val thShort = HeaderFormatting.shortDate(LocalDate.of(2026, 12, 27), th, patterns)
        assertTrue(arShort.startsWith("٢٧ "))
        assertTrue(thShort.startsWith("๒๗ "))
        assertFalse(arShort.any { it in '0'..'9' })
        assertFalse(thShort.any { it in '0'..'9' })
        assertEquals("27 Dec", HeaderFormatting.shortDate(LocalDate.of(2026, 12, 27), Locale.US, patterns))

        val samples = HeaderFormatting.digitalReserveSamples()
        assertEquals(24, samples.size)
        val cases = listOf(
            Locale.forLanguageTag("ar-EG") to '٠',
            Locale.forLanguageTag("fa-IR") to '۰',
            Locale.forLanguageTag("th-TH-u-nu-thai") to '๐',
        )
        for ((locale, zero) in cases) {
            val outputs = samples.map { HeaderFormatting.digitalTime(it, locale, is24Hour = true, patterns = patterns) }
            assertTrue(outputs.all { it.none { ch -> ch in '0'..'9' } })
            for (digit in 0..9) {
                val expected = (zero.code + digit).toChar()
                assertTrue("missing locale digit $expected for $locale", outputs.any { it.contains(expected) })
            }
        }
    }

    @Test
    fun wordsClockFallsBackToDigitalOutsideEnglish() {
        val us = Locale.US
        val gb = Locale.forLanguageTag("en-GB")
        val vietnamese = Locale.forLanguageTag("vi-VN")
        assertEquals(ClockStyle.WORDS, HeaderFormatting.effectiveClock(ClockStyle.WORDS, us))
        assertEquals(ClockStyle.WORDS, HeaderFormatting.effectiveClock(ClockStyle.WORDS, gb))
        assertEquals(ClockStyle.DIGITAL, HeaderFormatting.effectiveClock(ClockStyle.WORDS, vietnamese))
        assertEquals(ClockStyle.ANALOG, HeaderFormatting.effectiveClock(ClockStyle.ANALOG, vietnamese))
        assertEquals(ClockStyle.NONE, HeaderFormatting.effectiveClock(ClockStyle.NONE, vietnamese))
        assertEquals(
            "twenty to ten",
            HeaderFormatting.spokenTime(
                time = LocalTime.of(9, 40),
                clock = ClockStyle.WORDS,
                locale = us,
                is24Hour = false,
                patterns = RecordingPatterns(emptyMap()),
            ),
        )
        assertNull(
            HeaderFormatting.spokenTime(
                time = LocalTime.of(9, 40),
                clock = ClockStyle.NONE,
                locale = us,
                is24Hour = false,
                patterns = RecordingPatterns(emptyMap()),
            ),
        )
    }
}

class CalendarGridTest {
    @Test
    fun firstDayOfWeekAndWeekdayLabelsFollowLocale() {
        assertEquals(DayOfWeek.SUNDAY, CalendarGrid.firstDayOfWeek(Locale.US))
        assertEquals(DayOfWeek.MONDAY, CalendarGrid.firstDayOfWeek(Locale.forLanguageTag("en-GB")))

        for (locale in listOf(Locale.US, Locale.forLanguageTag("en-GB"), Locale.FRENCH)) {
            val first = CalendarGrid.firstDayOfWeek(locale)
            val labels = CalendarGrid.weekdayLabels(locale)
            assertEquals(7, labels.size)
            for (index in 0..6) {
                val day = DayOfWeek.of(((first.value - 1 + index) % 7) + 1)
                assertEquals(day.getDisplayName(TextStyle.NARROW, locale), labels[index])
            }
        }
    }

    @Test
    fun weekRowStartsOnLocaleFirstDayAndMarksToday() {
        val date = LocalDate.of(2026, 12, 23) // Wednesday
        val usWeek = CalendarGrid.week(date, Locale.US)
        assertEquals(LocalDate.of(2026, 12, 20), usWeek.days.first().date)
        assertEquals(DayOfWeek.SUNDAY, usWeek.days.first().date.dayOfWeek)
        assertEquals(7, usWeek.days.size)
        assertEquals(1, usWeek.days.count { it.isToday })
        assertTrue(usWeek.days[3].isToday)
        assertEquals(LocalDate.of(2026, 12, 23), usWeek.days[3].date)

        val gbWeek = CalendarGrid.week(date, Locale.forLanguageTag("en-GB"))
        assertEquals(LocalDate.of(2026, 12, 21), gbWeek.days.first().date)
        assertEquals(DayOfWeek.MONDAY, gbWeek.days.first().date.dayOfWeek)
        assertTrue(gbWeek.days[2].isToday)
    }

    @Test
    fun monthGridSpansSixWeeksForAugust2026AndMarksToday() {
        val yearMonth = YearMonth.of(2026, 8)
        val today = LocalDate.of(2026, 8, 15)
        val grid = CalendarGrid.month(yearMonth, today, Locale.US)
        assertEquals(6, grid.weeks.size)
        assertTrue(grid.weeks.all { it.size == 7 })
        assertEquals(31, grid.weeks.sumOf { row -> row.count { it.day != null } })
        assertEquals(6, grid.weeks.first().count { it.day == null })
        assertEquals(1, grid.weeks.first()[6].day)
        assertEquals(2, grid.todayRow)
        assertEquals(6, grid.todayColumn)
        assertTrue(grid.weeks[2][6].isToday)
        assertEquals("August", grid.monthName)
    }

    @Test
    fun leapFebruaryHas29DaysAndNoDay30() {
        val yearMonth = YearMonth.of(2024, 2)
        val grid = CalendarGrid.month(yearMonth, LocalDate.of(2024, 2, 29), Locale.US)
        val days = grid.weeks.flatten().mapNotNull { it.day }
        assertEquals(29, days.size)
        assertTrue(days.contains(29))
        assertFalse(days.contains(30))
        assertEquals(5, grid.weeks.size)
        assertEquals(29, grid.weeks[grid.todayRow!!][grid.todayColumn!!].day)
        assertTrue(grid.weeks[grid.todayRow][grid.todayColumn].isToday)
    }

    @Test
    fun monthNameFollowsLocale() {
        assertEquals("December", CalendarGrid.month(YearMonth.of(2026, 12), null, Locale.US).monthName)
        assertEquals("décembre", CalendarGrid.month(YearMonth.of(2026, 12), null, Locale.FRENCH).monthName)
        assertEquals(
            "tháng 12",
            CalendarGrid.month(YearMonth.of(2026, 12), null, Locale.forLanguageTag("vi-VN")).monthName,
        )
    }

    @Test
    fun dayNumbersUseLocaleDecimalDigitsAndLatinLocalesStayUnchanged() {
        val today = LocalDate.of(2026, 12, 27)
        val yearMonth = YearMonth.of(2026, 12)
        val cases = listOf(
            Locale.forLanguageTag("ar-EG") to "٢٧",
            Locale.forLanguageTag("fa-IR") to "۲۷",
            Locale.forLanguageTag("th-TH-u-nu-thai") to "๒๗",
        )
        for ((locale, expected) in cases) {
            val week = CalendarGrid.week(today, locale)
            assertEquals(expected, week.days.first { it.date == today }.dayLabel)
            val month = CalendarGrid.month(yearMonth, today, locale)
            assertEquals(expected, month.weeks.flatten().first { it.day == 27 }.label)
            assertFalse(expected.any { it in '0'..'9' })
        }
        assertEquals(
            "27",
            CalendarGrid.week(today, Locale.US).days.first { it.date == today }.dayLabel,
        )
        assertEquals(
            "27",
            CalendarGrid.month(yearMonth, today, Locale.US).weeks.flatten().first { it.day == 27 }.label,
        )
    }
}

class HeaderLayoutPolicyTest {
    private fun c(clock: ClockStyle, calendar: CalendarStyle) = HeaderChoice(clock, calendar)

    @Test
    fun fallbackOrderIsMonthWeekShortThenAnalogWordsDigital() {
        assertEquals(
            listOf(
                c(ClockStyle.ANALOG, CalendarStyle.MONTH),
                c(ClockStyle.ANALOG, CalendarStyle.WEEK),
                c(ClockStyle.ANALOG, CalendarStyle.SHORT),
                c(ClockStyle.DIGITAL, CalendarStyle.SHORT),
            ),
            HeaderLayoutPolicy.fallbackCandidates(ClockStyle.ANALOG, CalendarStyle.MONTH),
        )
        assertEquals(
            listOf(
                c(ClockStyle.WORDS, CalendarStyle.WEEK),
                c(ClockStyle.WORDS, CalendarStyle.SHORT),
                c(ClockStyle.DIGITAL, CalendarStyle.SHORT),
            ),
            HeaderLayoutPolicy.fallbackCandidates(ClockStyle.WORDS, CalendarStyle.WEEK),
        )
        assertEquals(
            listOf(
                c(ClockStyle.DIGITAL, CalendarStyle.MONTH),
                c(ClockStyle.DIGITAL, CalendarStyle.WEEK),
                c(ClockStyle.DIGITAL, CalendarStyle.SHORT),
            ),
            HeaderLayoutPolicy.fallbackCandidates(ClockStyle.DIGITAL, CalendarStyle.MONTH),
        )
        assertEquals(
            listOf(
                c(ClockStyle.ANALOG, CalendarStyle.FULL),
                c(ClockStyle.DIGITAL, CalendarStyle.FULL),
            ),
            HeaderLayoutPolicy.fallbackCandidates(ClockStyle.ANALOG, CalendarStyle.FULL),
        )
        assertEquals(
            listOf(
                c(ClockStyle.NONE, CalendarStyle.MONTH),
                c(ClockStyle.NONE, CalendarStyle.WEEK),
                c(ClockStyle.NONE, CalendarStyle.SHORT),
            ),
            HeaderLayoutPolicy.fallbackCandidates(ClockStyle.NONE, CalendarStyle.MONTH),
        )
        assertEquals(
            listOf(c(ClockStyle.NONE, CalendarStyle.FULL)),
            HeaderLayoutPolicy.fallbackCandidates(ClockStyle.NONE, CalendarStyle.FULL),
        )
    }

    @Test
    fun selectionPicksFirstFittingCandidateThenSmallest() {
        val candidates = HeaderLayoutPolicy.fallbackCandidates(
            ClockStyle.ANALOG,
            CalendarStyle.MONTH,
        )
        val heights = mapOf(
            candidates[0] to 300f,
            candidates[1] to 220f,
            candidates[2] to 160f,
            candidates[3] to 130f,
        )
        assertEquals(
            candidates[0],
            HeaderLayoutPolicy.selectHeader(candidates, heights, availableHeightDp = 700f, favoritesHeightDp = 350f),
        )
        assertEquals(
            candidates[1],
            HeaderLayoutPolicy.selectHeader(candidates, heights, availableHeightDp = 600f, favoritesHeightDp = 350f),
        )
        assertEquals(
            candidates[2],
            HeaderLayoutPolicy.selectHeader(candidates, heights, availableHeightDp = 540f, favoritesHeightDp = 350f),
        )
        assertEquals(
            candidates[3],
            HeaderLayoutPolicy.selectHeader(candidates, heights, availableHeightDp = 480f, favoritesHeightDp = 350f),
        )
        // Even the smallest does not fit: keep the smallest and let compact scrolling work.
        assertEquals(
            candidates[3],
            HeaderLayoutPolicy.selectHeader(candidates, heights, availableHeightDp = 300f, favoritesHeightDp = 350f),
        )
    }

    @Test
    fun minimumFavoritesReservePrefersFittingCandidateThenCompactFallback() {
        val fallback = HeaderLayoutPolicy.compactFallback()
        val higher = c(ClockStyle.DIGITAL, CalendarStyle.MONTH)
        val smaller = c(ClockStyle.DIGITAL, CalendarStyle.SHORT)
        val heights = mapOf(
            higher to 300f,
            smaller to 250f,
            fallback to 100f,
        )
        // Full favorites fit for none; the smaller real candidate still fits the one-row reserve.
        assertEquals(
            smaller,
            HeaderLayoutPolicy.selectHeader(
                candidates = listOf(higher, smaller),
                headerHeightsDp = heights,
                availableHeightDp = 320f,
                favoritesHeightDp = 100f,
                minimumFavoritesHeightDp = 60f,
                compactFallback = fallback,
            ),
        )
        // When no real candidate leaves one row, use the final compact fallback.
        val tight = heights + (smaller to 280f)
        assertEquals(
            fallback,
            HeaderLayoutPolicy.selectHeader(
                candidates = listOf(higher, smaller),
                headerHeightsDp = tight,
                availableHeightDp = 320f,
                favoritesHeightDp = 100f,
                minimumFavoritesHeightDp = 60f,
                compactFallback = fallback,
            ),
        )
        // Full-favorites fit has priority over the compact fallback.
        val roomy = mapOf(higher to 120f, smaller to 110f, fallback to 80f)
        assertEquals(
            higher,
            HeaderLayoutPolicy.selectHeader(
                candidates = listOf(higher, smaller),
                headerHeightsDp = roomy,
                availableHeightDp = 320f,
                favoritesHeightDp = 150f,
                minimumFavoritesHeightDp = 60f,
                compactFallback = fallback,
            ),
        )
    }

    @Test
    fun digitalFullNeverStealsFavoritesAt320CompactForAnyLetteringAndScale() {
        val fallback = HeaderLayoutPolicy.compactFallback()
        val digitalFull = c(ClockStyle.DIGITAL, CalendarStyle.FULL)
        val minimumFavorites = HomeCompactLayout.minimumFavoritesHeightDp(
            compact = true,
            bottomInsetDp = 24f,
        )
        assertEquals(80f, minimumFavorites, 0.001f)
        for (style in LetteringStyle.entries) {
            for (fontScale in listOf(1f, 2f)) {
                val heights = compactDigitalFullHeights(style, fontScale)
                val chosen = HeaderLayoutPolicy.selectHeader(
                    candidates = listOf(digitalFull),
                    headerHeightsDp = heights,
                    availableHeightDp = 320f,
                    favoritesHeightDp = HomeCompactLayout.requiredFavoritesHeightDp(
                        visibleCount = 6,
                        compact = true,
                        bottomInsetDp = 24f,
                    ),
                    minimumFavoritesHeightDp = minimumFavorites,
                    compactFallback = fallback,
                )
                val chosenHeight = heights.getValue(chosen)
                val fitsMin = heights.getValue(digitalFull) + minimumFavorites <= 320f + 0.001f
                val label = "$style@$fontScale"
                if (fitsMin) assertEquals(label, digitalFull, chosen)
                else assertEquals(label, fallback, chosen)
                assertTrue(
                    "$style@$fontScale still reserves one row",
                    chosenHeight + minimumFavorites <= 320f + 0.001f,
                )
                val plan = HomeCompactLayout.plan(
                    availableHeightDp = 320f - chosenHeight,
                    bottomInsetDp = 24f,
                    visibleCount = 6,
                )
                assertTrue(
                    "$style@$fontScale favorites viewport ${plan.viewportHeightDp}",
                    plan.viewportHeightDp >= HomeCompactLayout.ROW_HEIGHT_DP,
                )
            }
        }
    }

    @Test
    fun defaultNoneFullPrintHeaderStillFitsAt320Compact() {
        val fallback = HeaderLayoutPolicy.compactFallback()
        val defaultChoice = c(ClockStyle.NONE, CalendarStyle.FULL)
        val minimumFavorites = HomeCompactLayout.minimumFavoritesHeightDp(true, 24f)
        for (fontScale in listOf(1f, 2f)) {
            val line = 29f * 1.14f * fontScale
            val heights = mapOf(
                defaultChoice to (3f + HeaderMetrics.MARK_TOP_GAP_DP + HeaderMetrics.MARK_HEIGHT_DP + 2f * line),
                fallback to (3f + HeaderMetrics.MARK_TOP_GAP_DP + HeaderMetrics.MARK_HEIGHT_DP + line),
            )
            assertEquals(
                defaultChoice,
                HeaderLayoutPolicy.selectHeader(
                    candidates = HeaderLayoutPolicy.fallbackCandidates(
                        ClockStyle.NONE,
                        CalendarStyle.FULL,
                    ),
                    headerHeightsDp = heights,
                    availableHeightDp = 320f,
                    favoritesHeightDp = 296f,
                    minimumFavoritesHeightDp = minimumFavorites,
                    compactFallback = fallback,
                ),
            )
        }
    }

    @Test
    fun fullOnlyNeverNeedsWeekOrMonthBuilds() {
        val fullOnly = HeaderLayoutPolicy.fallbackCandidates(ClockStyle.DIGITAL, CalendarStyle.FULL)
        assertFalse(HeaderLayoutPolicy.needsCalendar(fullOnly, CalendarStyle.WEEK))
        assertFalse(HeaderLayoutPolicy.needsCalendar(fullOnly, CalendarStyle.MONTH))
        val month = HeaderLayoutPolicy.fallbackCandidates(ClockStyle.DIGITAL, CalendarStyle.MONTH)
        assertTrue(HeaderLayoutPolicy.needsCalendar(month, CalendarStyle.WEEK))
        assertTrue(HeaderLayoutPolicy.needsCalendar(month, CalendarStyle.MONTH))
    }

    private fun compactDigitalFullHeights(
        style: LetteringStyle,
        fontScale: Float,
    ): Map<HeaderChoice, Float> {
        val fallback = HeaderLayoutPolicy.compactFallback()
        val digitalFull = c(ClockStyle.DIGITAL, CalendarStyle.FULL)
        val metrics = LetteringPolicy.metrics(style)
        val chrome = 3f + HeaderMetrics.MARK_TOP_GAP_DP + HeaderMetrics.MARK_HEIGHT_DP
        val dateLine = 33.06f * fontScale
        val isPrint = style == LetteringStyle.PRINT
        val digital = if (isPrint) {
            dateLine
        } else {
            29f * LetteringPolicy.scale(style, app.paper.launcher.core.LetteringRole.DIGIT) *
                metrics.lineHeightFactor * fontScale
        }
        val full = if (isPrint) {
            2f * dateLine
        } else {
            2f * HeaderMetrics.HANDWRITTEN_FULL_DATE_COMPACT_LINE_HEIGHT_SP * fontScale
        }
        val short = if (isPrint) {
            dateLine
        } else {
            24f * LetteringPolicy.scale(style, app.paper.launcher.core.LetteringRole.WORD) *
                metrics.lineHeightFactor * fontScale
        }
        return mapOf(
            digitalFull to (chrome + digital + HeaderMetrics.CLOCK_CALENDAR_GAP_DP + full),
            fallback to (chrome + short),
        )
    }

    @Test
    fun measuredHeightsCombineWithExistingSpacingConstants() {
        assertEquals(
            HeaderMetrics.CLOCK_CALENDAR_GAP_DP + 40f + 80f +
                HeaderMetrics.MARK_TOP_GAP_DP + HeaderMetrics.MARK_HEIGHT_DP,
            HeaderLayoutPolicy.contentHeightDp(
                clock = ClockStyle.DIGITAL,
                calendar = CalendarStyle.FULL,
                clockHeightDp = 40f,
                calendarHeightDp = 80f,
                showMark = true,
            ),
            0.001f,
        )
        assertEquals(
            80f,
            HeaderLayoutPolicy.contentHeightDp(
                clock = ClockStyle.NONE,
                calendar = CalendarStyle.FULL,
                clockHeightDp = 0f,
                calendarHeightDp = 80f,
                showMark = false,
            ),
            0.001f,
        )
        assertEquals(
            HeaderMetrics.ANALOG_CALENDAR_GAP_DP + HeaderMetrics.ANALOG_SIZE_DP + 60f,
            HeaderLayoutPolicy.contentHeightDp(
                clock = ClockStyle.ANALOG,
                calendar = CalendarStyle.WEEK,
                clockHeightDp = HeaderMetrics.ANALOG_SIZE_DP,
                calendarHeightDp = 60f,
                showMark = false,
            ),
            0.001f,
        )
        assertEquals(16f, HeaderMetrics.ANALOG_CALENDAR_GAP_DP, 0.001f)
        assertEquals(2f, HeaderMetrics.TODAY_MARK_GAP_DP, 0.001f)
        assertEquals(2f, HeaderMetrics.MONTH_ROW_VERTICAL_PADDING_DP, 0.001f)
        assertEquals(
            HeaderMetrics.ANALOG_SIZE_DP,
            HeaderLayoutPolicy.clockHeightDp(ClockStyle.ANALOG, digitalHeightDp = 30f, wordsHeightDp = 25f),
            0.001f,
        )
        assertEquals(
            20f + HeaderMetrics.MONTH_TITLE_GAP_DP +
                12f + HeaderMetrics.MONTH_WEEKDAY_GAP_DP +
                5 * (
                    16f + HeaderMetrics.TODAY_MARK_GAP_DP +
                        HeaderMetrics.TODAY_MARK_HEIGHT_DP +
                        2f * HeaderMetrics.MONTH_ROW_VERTICAL_PADDING_DP
                    ) +
                4 * HeaderMetrics.MONTH_ROW_GAP_DP,
            HeaderLayoutPolicy.calendarHeightDp(
                calendar = CalendarStyle.MONTH,
                fullDateHeightDp = 80f,
                shortDateHeightDp = 30f,
                weekLabelHeightDp = 12f,
                weekDayHeightDp = 16f,
                monthTitleHeightDp = 20f,
                monthWeekdayHeightDp = 12f,
                monthDayHeightDp = 16f,
                monthWeekCount = 5,
            ),
            0.001f,
        )
        assertEquals(
            12f + HeaderMetrics.WEEK_ROW_GAP_DP + 16f +
                HeaderMetrics.TODAY_MARK_GAP_DP + HeaderMetrics.TODAY_MARK_HEIGHT_DP,
            HeaderLayoutPolicy.calendarHeightDp(
                calendar = CalendarStyle.WEEK,
                fullDateHeightDp = 80f,
                shortDateHeightDp = 30f,
                weekLabelHeightDp = 12f,
                weekDayHeightDp = 16f,
                monthTitleHeightDp = 20f,
                monthWeekdayHeightDp = 12f,
                monthDayHeightDp = 16f,
                monthWeekCount = 5,
            ),
            0.001f,
        )
    }

    @Test
    fun minuteSchedulingIsActiveOnlyWhenHomeShowsAClock() {
        assertTrue(TimeScheduling.minuteTickActive(true, true, ClockStyle.DIGITAL))
        assertTrue(TimeScheduling.minuteTickActive(true, true, ClockStyle.WORDS))
        assertTrue(TimeScheduling.minuteTickActive(true, true, ClockStyle.ANALOG))
        assertFalse(TimeScheduling.minuteTickActive(true, true, ClockStyle.NONE))
        assertFalse(TimeScheduling.minuteTickActive(false, true, ClockStyle.DIGITAL))
        assertFalse(TimeScheduling.minuteTickActive(true, false, ClockStyle.DIGITAL))
        assertFalse(TimeScheduling.minuteTickActive(false, false, ClockStyle.ANALOG))
    }

    @Test
    fun nextMinuteDelayLandsOnTheMinuteBoundary() {
        val zone = ZoneId.of("UTC")
        fun at(hour: Int, minute: Int, second: Int, nano: Int = 0) =
            ZonedDateTime.of(2026, 12, 27, hour, minute, second, nano, zone)

        assertEquals(60_000L, TimeScheduling.millisUntilNextMinute(at(12, 34, 0)))
        assertEquals(45_000L, TimeScheduling.millisUntilNextMinute(at(12, 34, 15)))
        assertEquals(44_500L, TimeScheduling.millisUntilNextMinute(at(12, 34, 15, 500_000_000)))
        assertEquals(500L, TimeScheduling.millisUntilNextMinute(at(12, 34, 59, 500_000_000)))
        assertEquals(1L, TimeScheduling.millisUntilNextMinute(at(12, 34, 59, 999_000_000)))
        assertEquals(1L, TimeScheduling.millisUntilNextMinute(at(12, 34, 59, 999_500_000)))
        assertEquals(1L, TimeScheduling.millisUntilNextMinute(at(12, 34, 59, 999_999_999)))
        val boundary = at(12, 35, 0)
        assertEquals(
            boundary,
            at(12, 34, 15).plusNanos(TimeScheduling.millisUntilNextMinute(at(12, 34, 15)) * 1_000_000L)
                .let { it.withSecond(0).withNano(0) },
        )
        assertEquals(true, TimeScheduling.WAKE_MARGIN_MS > 0L)
        assertEquals(
            TimeScheduling.WAKE_MARGIN_MS + 1L,
            TimeScheduling.wakeDelayMs(0L),
        )
        assertEquals(
            500L + TimeScheduling.WAKE_MARGIN_MS,
            TimeScheduling.wakeDelayMs(500L),
        )
    }
}
