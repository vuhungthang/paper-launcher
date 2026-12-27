package app.paper.launcher.core

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class StyleSetting(val stored: String) {
    MONO("mono"),
    PAPER("paper");

    companion object {
        val DEFAULT = MONO

        fun fromStored(value: String?): StyleSetting =
            entries.firstOrNull { it.stored.equals(value?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

object DateFormatting {
    const val FULL_DATE_SKELETON = "MMMMd"
    private data class FormatterKey(val locale: Locale, val pattern: String)
    private val formatters = ConcurrentHashMap<FormatterKey, DateTimeFormatter>()

    private fun formatter(locale: Locale, pattern: String): DateTimeFormatter =
        formatters.computeIfAbsent(FormatterKey(locale, pattern)) {
            DateTimeFormatter.ofPattern(pattern, locale)
                .withDecimalStyle(DecimalStyle.of(locale))
        }

    fun format(instant: Instant, zone: ZoneId, locale: Locale, patterns: DatePatternProvider): DateLabels {
        val zoned = instant.atZone(zone)
        return format(zoned, locale, patterns)
    }

    fun format(zoned: ZonedDateTime, locale: Locale, patterns: DatePatternProvider): DateLabels {
        val weekday = formatter(locale, "EEEE").format(zoned)
        val monthDayPattern = patterns.bestPattern(locale, FULL_DATE_SKELETON)
        val monthDay = formatter(locale, monthDayPattern).format(zoned)
        return DateLabels(weekday = weekday, monthDay = monthDay)
    }

    fun millisUntilNextMidnight(now: ZonedDateTime): Long {
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        val remaining = Duration.between(now, nextMidnight)
        val millis = remaining.toMillis()
        val roundedUp = if (remaining.nano > 0 && millis * 1_000_000L < remaining.toNanos()) {
            millis + 1L
        } else {
            millis
        }
        return roundedUp.coerceAtLeast(1L)
    }
}

object StoredChoicePolicy {
    fun <T> resolve(current: T, stored: T, touched: Boolean): T =
        if (touched) current else stored
}

data class DateLabels(
    val weekday: String,
    val monthDay: String,
)

object Motion {
    const val DURATION_MS = 160

    fun effectiveDuration(animatorScale: Float): Int =
        if (animatorScale <= 0f) 0 else DURATION_MS
}
