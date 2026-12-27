package app.paper.launcher.core

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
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
    private val weekdayFormatters = ConcurrentHashMap<Locale, DateTimeFormatter>()
    private val monthDayFormatters = ConcurrentHashMap<Locale, DateTimeFormatter>()

    fun format(instant: Instant, zone: ZoneId, locale: Locale): DateLabels {
        val zoned = instant.atZone(zone)
        return format(zoned, locale)
    }

    fun format(zoned: ZonedDateTime, locale: Locale): DateLabels {
        val weekday = weekdayFormatters
            .computeIfAbsent(locale) { DateTimeFormatter.ofPattern("EEEE", it) }
            .format(zoned)
        val monthDay = monthDayFormatters
            .computeIfAbsent(locale) { DateTimeFormatter.ofPattern("MMMM d", it) }
            .format(zoned)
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
