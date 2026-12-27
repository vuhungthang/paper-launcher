package app.paper.launcher.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

interface DatePatternProvider {
    fun bestPattern(locale: Locale, skeleton: String): String
}

object TimeWords {
    private val ones = listOf(
        "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen",
        "eighteen", "nineteen",
    )

    private fun numberWord(value: Int): String {
        if (value in 1..19) return ones[value - 1]
        val tens = when (value / 10) {
            2 -> "twenty"
            3 -> "thirty"
            4 -> "forty"
            5 -> "fifty"
            else -> error("unsupported minute number $value")
        }
        val unit = value % 10
        return if (unit == 0) tens else "$tens-${ones[unit - 1]}"
    }

    private fun hourWord(hour12: Int): String = ones[hour12 - 1]

    fun words(time: LocalTime): String {
        val minute = time.minute
        val hour24 = time.hour
        if (hour24 == 0 && minute == 0) return "midnight"
        if (hour24 == 12 && minute == 0) return "noon"
        val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
        val nextHour = if (hour12 == 12) 1 else hour12 + 1
        return when {
            minute == 0 -> "${hourWord(hour12)} o'clock"
            minute == 15 -> "quarter past ${hourWord(hour12)}"
            minute == 30 -> "half past ${hourWord(hour12)}"
            minute == 45 -> "quarter to ${hourWord(nextHour)}"
            minute < 30 -> "${numberWord(minute)} past ${hourWord(hour12)}"
            else -> "${numberWord(60 - minute)} to ${hourWord(nextHour)}"
        }
    }

    private val phrases: List<String> by lazy {
        val all = LinkedHashSet<String>()
        for (hour in 0..23) {
            for (minute in 0..59) {
                all.add(words(LocalTime.of(hour, minute)))
            }
        }
        all.toList()
    }

    /**
     * Long-enough phrases used to reserve the widest measured Words header so the
     * header height does not jump when the minute changes.
     */
    fun widestCandidates(): List<String> {
        val maxLength = phrases.maxOfOrNull { it.length } ?: 0
        return phrases.filter { it.length >= maxLength - 2 }
    }
}

object HeaderFormatting {
    fun isEnglish(locale: Locale): Boolean = locale.language.equals("en", ignoreCase = true)

    fun effectiveClock(clock: ClockStyle, locale: Locale): ClockStyle =
        if (clock == ClockStyle.WORDS && !isEnglish(locale)) ClockStyle.DIGITAL else clock

    /**
     * Removes the unquoted AM/PM marker from a time pattern, as Digital shows plain
     * numerals. Quoted literals are preserved.
     */
    fun withoutAmPm(pattern: String): String {
        if (pattern.none { it == 'a' || it == 'A' }) return pattern
        val out = StringBuilder()
        var inQuote = false
        var index = 0
        while (index < pattern.length) {
            val ch = pattern[index]
            if (ch == '\'') {
                if (index + 1 < pattern.length && pattern[index + 1] == '\'') {
                    out.append("''")
                    index += 2
                    continue
                }
                inQuote = !inQuote
                out.append(ch)
                index++
                continue
            }
            if (!inQuote && (ch == 'a' || ch == 'A')) {
                index++
                continue
            }
            out.append(ch)
            index++
        }
        return out.toString()
            .replace(Regex("[ \\u00A0\\u202F]{2,}"), " ")
            .trim { it.isWhitespace() || it == '\u00A0' || it == '\u202F' }
    }

    private fun timePattern(
        patterns: DatePatternProvider,
        locale: Locale,
        is24Hour: Boolean,
    ): String = withoutAmPm(
        patterns.bestPattern(locale, if (is24Hour) "Hm" else "hm"),
    )

    private fun shortDatePattern(patterns: DatePatternProvider, locale: Locale): String =
        patterns.bestPattern(locale, "EEEMMMd")

    fun digitalTime(
        time: LocalTime,
        locale: Locale,
        is24Hour: Boolean,
        patterns: DatePatternProvider,
    ): String {
        val pattern = timePattern(patterns, locale, is24Hour)
        return runCatching {
            DateTimeFormatter.ofPattern(pattern, locale).format(time)
        }.getOrElse {
            time.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale))
        }
    }

    fun shortDate(
        date: LocalDate,
        locale: Locale,
        patterns: DatePatternProvider,
    ): String {
        val pattern = shortDatePattern(patterns, locale)
        return runCatching {
            DateTimeFormatter.ofPattern(pattern, locale).format(date)
        }.getOrElse {
            date.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
        }
    }

    fun spokenTime(
        time: LocalTime,
        clock: ClockStyle,
        locale: Locale,
        is24Hour: Boolean,
        patterns: DatePatternProvider,
    ): String? = when (clock) {
        ClockStyle.NONE -> null
        ClockStyle.WORDS -> TimeWords.words(time)
        ClockStyle.DIGITAL, ClockStyle.ANALOG ->
            digitalTime(time, locale, is24Hour, patterns)
    }
}
