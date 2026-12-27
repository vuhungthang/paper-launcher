package app.paper.launcher.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.LinkedHashMap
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
    private val digitalSamples: List<LocalTime> =
        (0..23).map { hour -> LocalTime.of(hour, (hour * 7) % 60) }

    fun isEnglish(locale: Locale): Boolean = locale.language.equals("en", ignoreCase = true)

    fun effectiveClock(clock: ClockStyle, locale: Locale): ClockStyle =
        if (clock == ClockStyle.WORDS && !isEnglish(locale)) ClockStyle.DIGITAL else clock

    fun usesDefaultHeader(clock: ClockStyle, calendar: CalendarStyle): Boolean =
        clock == ClockStyle.NONE && calendar == CalendarStyle.FULL

    private fun isDayPeriodLetter(ch: Char): Boolean = ch == 'a' || ch == 'b' || ch == 'B'

    private fun trimPatternSpaces(pattern: String): String = pattern
        .replace(Regex("[ \\u00A0\\u202F]{2,}"), " ")
        .trim { it.isWhitespace() || it == '\u00A0' || it == '\u202F' }

    private fun scanPattern(pattern: String, transform: (StringBuilder, Char, Boolean) -> Unit): String {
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
            transform(out, ch, inQuote)
            index++
        }
        return out.toString()
    }

    /**
     * Removes unquoted day-period letters (a, b, B) and their adjoining spaces, as the
     * visible Digital clock shows plain numerals. Quoted literals are preserved.
     */
    fun withoutAmPm(pattern: String): String {
        if (pattern.none { isDayPeriodLetter(it) }) return pattern
        val stripped = scanPattern(pattern) { out, ch, inQuote ->
            if (!inQuote && isDayPeriodLetter(ch)) return@scanPattern
            out.append(ch)
        }
        return trimPatternSpaces(stripped)
    }

    private fun withAmPm(pattern: String): String {
        var sawDayPeriod = false
        val replaced = scanPattern(pattern) { out, ch, inQuote ->
            if (!inQuote && isDayPeriodLetter(ch)) {
                if (!sawDayPeriod) {
                    out.append('a')
                    sawDayPeriod = true
                }
                return@scanPattern
            }
            out.append(ch)
        }
        if (!sawDayPeriod) {
            val base = trimPatternSpaces(replaced)
            return if (base.isEmpty()) "a" else "$base a"
        }
        return trimPatternSpaces(replaced)
    }

    private fun visibleTimePattern(
        patterns: DatePatternProvider,
        locale: Locale,
        is24Hour: Boolean,
    ): String = withoutAmPm(
        patterns.bestPattern(locale, if (is24Hour) "Hm" else "hm"),
    )

    private fun speechTimePattern(
        patterns: DatePatternProvider,
        locale: Locale,
        is24Hour: Boolean,
    ): String {
        val raw = patterns.bestPattern(locale, if (is24Hour) "Hm" else "hm")
        return if (is24Hour) withoutAmPm(raw) else withAmPm(raw)
    }

    private fun shortDatePattern(patterns: DatePatternProvider, locale: Locale): String =
        patterns.bestPattern(locale, "EEEMMMd")

    private fun formatter(pattern: String, locale: Locale): DateTimeFormatter =
        DateTimeFormatter.ofPattern(pattern, locale)
            .withDecimalStyle(DecimalStyle.of(locale))

    fun digitalTime(
        time: LocalTime,
        locale: Locale,
        is24Hour: Boolean,
        patterns: DatePatternProvider,
    ): String {
        val pattern = visibleTimePattern(patterns, locale, is24Hour)
        return formatter(pattern, locale).format(time)
    }

    private fun spokenDigitalTime(
        time: LocalTime,
        locale: Locale,
        is24Hour: Boolean,
        patterns: DatePatternProvider,
    ): String {
        val pattern = speechTimePattern(patterns, locale, is24Hour)
        return formatter(pattern, locale).format(time)
    }

    fun digitalReserveSamples(): List<LocalTime> = digitalSamples

    private data class DigitalReserveKey(
        val localeTag: String,
        val is24Hour: Boolean,
        val patterns: DatePatternProvider,
    )

    private const val DIGITAL_RESERVE_CACHE_LIMIT = 8

    private val digitalReserveCache = object :
        LinkedHashMap<DigitalReserveKey, List<String>>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<DigitalReserveKey, List<String>>,
        ): Boolean = size > DIGITAL_RESERVE_CACHE_LIMIT
    }

    /**
     * The 24 formatted reserve sample times are identical for every recomposition with
     * the same language/region, hour format and pattern provider, so cache them (small
     * LRU of [DIGITAL_RESERVE_CACHE_LIMIT] entries).
     */
    fun digitalReserveTimes(
        locale: Locale,
        is24Hour: Boolean,
        patterns: DatePatternProvider,
    ): List<String> {
        val key = DigitalReserveKey(locale.toLanguageTag(), is24Hour, patterns)
        synchronized(digitalReserveCache) {
            return digitalReserveCache.getOrPut(key) {
                digitalSamples.map { sample -> digitalTime(sample, locale, is24Hour, patterns) }
            }
        }
    }

    fun shortDate(
        date: LocalDate,
        locale: Locale,
        patterns: DatePatternProvider,
    ): String {
        val pattern = shortDatePattern(patterns, locale)
        return runCatching {
            formatter(pattern, locale).format(date)
        }.getOrElse {
            date.format(formatter("EEE, MMM d", locale))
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
            spokenDigitalTime(time, locale, is24Hour, patterns)
    }
}
