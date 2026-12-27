package app.paper.launcher

import app.paper.launcher.core.AccessibilityLabels
import org.junit.Assert.assertEquals
import org.junit.Test

class AccessibilityLabelsTest {
    @Test
    fun appLabelIncludesWorkProfileOnlyForWorkApps() {
        assertEquals("Notes", AccessibilityLabels.app("Notes", isWork = false))
        assertEquals("Notes, work profile", AccessibilityLabels.app("Notes", isWork = true))
    }

    @Test
    fun dateLabelAnnouncesWeekdayAndMonthDay() {
        assertEquals("Friday, December 27", AccessibilityLabels.date("Friday", "December 27"))
    }

    @Test
    fun homeHeaderOptionsActionHasClearLabel() {
        assertEquals("Options", AccessibilityLabels.HEADER_OPTIONS_ACTION)
    }
}
