package app.paper.launcher.core

object AccessibilityLabels {
    fun app(label: String, isWork: Boolean): String =
        if (isWork) "$label, work profile" else label

    fun date(weekday: String, monthDay: String): String = "$weekday, $monthDay"

    fun header(clockDescription: String?, dateDescription: String): String =
        if (clockDescription.isNullOrBlank()) dateDescription else "$clockDescription, $dateDescription"
}
