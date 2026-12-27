package app.paper.launcher.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

data class WeekDayCell(
    val date: LocalDate,
    val label: String,
    val dayLabel: String,
    val isToday: Boolean,
)

data class WeekRow(
    val days: List<WeekDayCell>,
)

data class MonthDayCell(
    val day: Int?,
    val label: String?,
    val isToday: Boolean,
)

data class MonthGrid(
    val yearMonth: YearMonth,
    val monthName: String,
    val weekdayLabels: List<String>,
    val weeks: List<List<MonthDayCell>>,
    val todayRow: Int?,
    val todayColumn: Int?,
)

object CalendarGrid {
    fun firstDayOfWeek(locale: Locale): DayOfWeek = WeekFields.of(locale).firstDayOfWeek

    private fun formatter(pattern: String, locale: Locale): DateTimeFormatter =
        DateTimeFormatter.ofPattern(pattern, locale)
            .withDecimalStyle(DecimalStyle.of(locale))

    private fun orderedWeekdays(locale: Locale): List<DayOfWeek> {
        val first = firstDayOfWeek(locale)
        return (0..6).map { offset ->
            DayOfWeek.of(((first.value - 1 + offset) % 7) + 1)
        }
    }

    fun weekdayLabels(locale: Locale): List<String> =
        orderedWeekdays(locale).map { it.getDisplayName(TextStyle.NARROW, locale) }

    fun week(date: LocalDate, locale: Locale): WeekRow {
        val first = firstDayOfWeek(locale)
        val offset = (date.dayOfWeek.value - first.value + 7) % 7
        val start = date.minusDays(offset.toLong())
        val dayFormatter = formatter("d", locale)
        val days = (0..6).map { index ->
            val day = start.plusDays(index.toLong())
            WeekDayCell(
                date = day,
                label = day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                dayLabel = dayFormatter.format(day),
                isToday = day == date,
            )
        }
        return WeekRow(days = days)
    }

    fun month(yearMonth: YearMonth, today: LocalDate?, locale: Locale): MonthGrid {
        val first = firstDayOfWeek(locale)
        val firstOfMonth = yearMonth.atDay(1)
        val offset = (firstOfMonth.dayOfWeek.value - first.value + 7) % 7
        val dayFormatter = formatter("d", locale)
        val cells = ArrayList<MonthDayCell>()
        repeat(offset) { cells.add(MonthDayCell(day = null, label = null, isToday = false)) }
        for (day in 1..yearMonth.lengthOfMonth()) {
            val date = yearMonth.atDay(day)
            cells.add(
                MonthDayCell(
                    day = day,
                    label = dayFormatter.format(date),
                    isToday = today != null && date == today,
                )
            )
        }
        while (cells.size % 7 != 0) {
            cells.add(MonthDayCell(day = null, label = null, isToday = false))
        }
        val weeks = cells.chunked(7)
        var todayRow: Int? = null
        var todayColumn: Int? = null
        for (row in weeks.indices) {
            for (column in weeks[row].indices) {
                if (weeks[row][column].isToday) {
                    todayRow = row
                    todayColumn = column
                }
            }
        }
        val monthName = yearMonth.format(formatter("MMMM", locale))
        return MonthGrid(
            yearMonth = yearMonth,
            monthName = monthName,
            weekdayLabels = weekdayLabels(locale),
            weeks = weeks,
            todayRow = todayRow,
            todayColumn = todayColumn,
        )
    }
}
