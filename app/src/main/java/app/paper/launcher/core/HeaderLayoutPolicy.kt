package app.paper.launcher.core

import java.time.Duration
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

object HeaderMetrics {
    const val CLOCK_CALENDAR_GAP_DP = 8f
    const val ANALOG_CALENDAR_GAP_DP = 16f
    const val MARK_TOP_GAP_DP = 19.8f
    const val MARK_HEIGHT_DP = 16.8f
    const val ANALOG_SIZE_DP = 52f
    const val WEEK_ROW_GAP_DP = 2f
    const val MONTH_TITLE_GAP_DP = 4f
    const val MONTH_WEEKDAY_GAP_DP = 4f
    const val MONTH_ROW_GAP_DP = 2f
    const val MONTH_ROW_VERTICAL_PADDING_DP = 2f
    const val TODAY_MARK_GAP_DP = 2f
    const val TODAY_MARK_HEIGHT_DP = 1.2f
    const val TODAY_MARK_WIDTH_FRACTION = 0.32f
    const val TODAY_PEN_STROKE_DP = 1.0f
    const val TODAY_PEN_SIDE_GAP_DP = 3.5f
    const val TODAY_PEN_VERTICAL_GAP_DP = 2.75f
    const val TODAY_PEN_NEIGHBOR_CLEARANCE_DP = 0.75f
    const val TODAY_PEN_OUTER_MARGIN_DP = 24f
    const val HANDWRITTEN_FULL_DATE_LINE_HEIGHT_SP = 46f
    const val HANDWRITTEN_FULL_DATE_COMPACT_LINE_HEIGHT_SP = 38f
    const val HANDWRITTEN_MONTH_DAY_LINE_HEIGHT_SP = 20.3f
    const val HANDWRITTEN_MONTH_DAY_COMPACT_LINE_HEIGHT_SP = 18.8f
    const val FAVORITES_EPSILON_DP = 0.001f
}

object HeaderLayoutPolicy {
    /**
     * Fallback order: Month -> Week -> Short date for the calendar, then Analog/Words
     * -> Digital for the clock. Full date and Short date remain as the final calendar
     * choices; None and Digital remain as the final clock choices.
     */
    fun fallbackCandidates(clock: ClockStyle, calendar: CalendarStyle): List<HeaderChoice> {
        val result = ArrayList<HeaderChoice>()
        var reducedCalendar = calendar
        result.add(HeaderChoice(clock, reducedCalendar))
        if (reducedCalendar == CalendarStyle.MONTH) {
            reducedCalendar = CalendarStyle.WEEK
            result.add(HeaderChoice(clock, reducedCalendar))
        }
        if (reducedCalendar == CalendarStyle.WEEK) {
            reducedCalendar = CalendarStyle.SHORT
            result.add(HeaderChoice(clock, reducedCalendar))
        }
        if (clock == ClockStyle.ANALOG || clock == ClockStyle.WORDS) {
            result.add(HeaderChoice(ClockStyle.DIGITAL, reducedCalendar))
        }
        return result
    }

    fun compactFallback(): HeaderChoice = HeaderChoice(ClockStyle.NONE, CalendarStyle.SHORT)

    fun needsCalendar(candidates: List<HeaderChoice>, calendar: CalendarStyle): Boolean =
        candidates.any { it.calendar == calendar }

    fun needsClock(candidates: List<HeaderChoice>, clock: ClockStyle): Boolean =
        candidates.any { it.clock == clock }

    fun clockHeightDp(clock: ClockStyle, digitalHeightDp: Float, wordsHeightDp: Float): Float =
        when (clock) {
            ClockStyle.NONE -> 0f
            ClockStyle.DIGITAL -> digitalHeightDp
            ClockStyle.WORDS -> wordsHeightDp
            ClockStyle.ANALOG -> HeaderMetrics.ANALOG_SIZE_DP
        }

    fun calendarHeightDp(
        calendar: CalendarStyle,
        fullDateHeightDp: Float,
        shortDateHeightDp: Float,
        weekLabelHeightDp: Float,
        weekDayHeightDp: Float,
        monthTitleHeightDp: Float,
        monthWeekdayHeightDp: Float,
        monthDayHeightDp: Float,
        monthWeekCount: Int,
    ): Float = when (calendar) {
        CalendarStyle.FULL -> fullDateHeightDp
        CalendarStyle.SHORT -> shortDateHeightDp
        CalendarStyle.WEEK -> weekLabelHeightDp +
            HeaderMetrics.WEEK_ROW_GAP_DP +
            weekDayHeightDp +
            HeaderMetrics.TODAY_MARK_GAP_DP +
            HeaderMetrics.TODAY_MARK_HEIGHT_DP
        CalendarStyle.MONTH -> monthTitleHeightDp +
            HeaderMetrics.MONTH_TITLE_GAP_DP +
            monthWeekdayHeightDp +
            HeaderMetrics.MONTH_WEEKDAY_GAP_DP +
            monthWeekCount * (
                monthDayHeightDp +
                    HeaderMetrics.TODAY_MARK_GAP_DP +
                    HeaderMetrics.TODAY_MARK_HEIGHT_DP +
                    2f * HeaderMetrics.MONTH_ROW_VERTICAL_PADDING_DP
                ) +
            (monthWeekCount - 1).coerceAtLeast(0) * HeaderMetrics.MONTH_ROW_GAP_DP
    }

    fun contentHeightDp(
        clock: ClockStyle,
        calendar: CalendarStyle,
        clockHeightDp: Float,
        calendarHeightDp: Float,
        showMark: Boolean,
    ): Float {
        var height = calendarHeightDp
        if (clock != ClockStyle.NONE) {
            val gap = if (clock == ClockStyle.ANALOG) {
                HeaderMetrics.ANALOG_CALENDAR_GAP_DP
            } else {
                HeaderMetrics.CLOCK_CALENDAR_GAP_DP
            }
            height += gap + clockHeightDp
        }
        if (showMark) {
            height += HeaderMetrics.MARK_TOP_GAP_DP + HeaderMetrics.MARK_HEIGHT_DP
        }
        return height
    }

    fun selectHeader(
        candidates: List<HeaderChoice>,
        headerHeightsDp: Map<HeaderChoice, Float>,
        availableHeightDp: Float,
        favoritesHeightDp: Float,
        minimumFavoritesHeightDp: Float? = null,
        compactFallback: HeaderChoice? = null,
    ): HeaderChoice {
        if (candidates.isEmpty()) return HeaderChoice(ClockStyle.NONE, CalendarStyle.FULL)
        for (candidate in candidates) {
            val height = headerHeightsDp[candidate] ?: continue
            if (height + favoritesHeightDp <= availableHeightDp + HeaderMetrics.FAVORITES_EPSILON_DP) {
                return candidate
            }
        }
        if (minimumFavoritesHeightDp != null) {
            for (candidate in candidates) {
                val height = headerHeightsDp[candidate] ?: continue
                if (height + minimumFavoritesHeightDp <=
                    availableHeightDp + HeaderMetrics.FAVORITES_EPSILON_DP
                ) {
                    return candidate
                }
            }
            if (compactFallback != null) {
                val height = headerHeightsDp[compactFallback]
                if (height != null &&
                    height + minimumFavoritesHeightDp <=
                    availableHeightDp + HeaderMetrics.FAVORITES_EPSILON_DP
                ) {
                    return compactFallback
                }
            }
        }
        return candidates.last()
    }
}

object TimeScheduling {
    const val WAKE_MARGIN_MS = 10L

    fun minuteTickActive(
        activityResumed: Boolean,
        homeVisible: Boolean,
        clock: ClockStyle,
    ): Boolean = activityResumed && homeVisible && clock != ClockStyle.NONE

    /**
     * Milliseconds to the next wall-clock minute boundary, rounded up so the tick lands
     * on the new minute rather than a fraction before it.
     */
    fun millisUntilNextMinute(now: ZonedDateTime): Long {
        val nextMinute = now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
        val remaining = Duration.between(now, nextMinute)
        val millis = remaining.toMillis()
        val roundedUp = if (remaining.nano > 0 && millis * 1_000_000L < remaining.toNanos()) {
            millis + 1L
        } else {
            millis
        }
        return roundedUp.coerceAtLeast(1L)
    }

    fun wakeDelayMs(waitMs: Long): Long = waitMs.coerceAtLeast(1L) + WAKE_MARGIN_MS
}
