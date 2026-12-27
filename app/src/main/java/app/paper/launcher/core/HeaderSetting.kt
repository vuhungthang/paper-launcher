package app.paper.launcher.core

enum class ClockStyle(val stored: String) {
    NONE("none"),
    DIGITAL("digital"),
    WORDS("words"),
    ANALOG("analog");

    companion object {
        val DEFAULT = NONE

        fun fromStored(value: String?): ClockStyle =
            entries.firstOrNull { it.stored.equals(value?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

enum class CalendarStyle(val stored: String) {
    FULL("full"),
    SHORT("short"),
    WEEK("week"),
    MONTH("month");

    companion object {
        val DEFAULT = FULL

        fun fromStored(value: String?): CalendarStyle =
            entries.firstOrNull { it.stored.equals(value?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

data class HeaderChoice(
    val clock: ClockStyle,
    val calendar: CalendarStyle,
)
