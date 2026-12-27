package app.paper.launcher.core

object AccessibilityLabels {
    const val HEADER_OPTIONS_ACTION = "Options"

    fun app(label: String, isWork: Boolean): String =
        if (isWork) "$label, work profile" else label

    fun date(weekday: String, monthDay: String): String = "$weekday, $monthDay"

    fun header(clockDescription: String?, dateDescription: String): String =
        if (clockDescription.isNullOrBlank()) dateDescription else "$clockDescription, $dateDescription"
}
