package app.paper.launcher.platform

import android.text.format.DateFormat
import app.paper.launcher.core.DatePatternProvider
import java.util.Locale

object AndroidDatePatternProvider : DatePatternProvider {
    override fun bestPattern(locale: Locale, skeleton: String): String =
        DateFormat.getBestDateTimePattern(locale, skeleton)
}
