package app.paper.launcher.core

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
    fun format(instant: java.time.Instant, zone: java.time.ZoneId, locale: java.util.Locale): DateLabels {
        val zoned = instant.atZone(zone)
        return format(zoned, locale)
    }

    fun format(zoned: java.time.ZonedDateTime, locale: java.util.Locale): DateLabels {
        val weekday = java.time.format.DateTimeFormatter.ofPattern("EEEE", locale).format(zoned)
        val monthDay = java.time.format.DateTimeFormatter.ofPattern("MMMM d", locale).format(zoned)
        return DateLabels(weekday = weekday, monthDay = monthDay)
    }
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
