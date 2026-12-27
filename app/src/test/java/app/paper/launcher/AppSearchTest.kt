package app.paper.launcher

import app.paper.launcher.core.AppSearch
import app.paper.launcher.model.AppEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class AppSearchTest {
    private val apps = listOf(
        AppEntry("p1", "Main", "Điện thoại", 0L),
        AppEntry("p2", "Main", "Café", 0L),
        AppEntry("p3", "Main", "École", 0L),
        AppEntry("p4", "Main", "Messages", 0L),
        AppEntry("p5", "Main", "日本語", 0L),
        AppEntry("p6", "Main", "Camera", 0L),
        AppEntry("p7", "Main", "Đào", 0L),
        AppEntry("p8", "Main", "Éclair", 0L),
        AppEntry("p9", "Main", "3M", 0L),
        AppEntry("p10", "Main", "😀 Fun", 0L),
        AppEntry("p11", "Main", "", 0L),
        AppEntry("p12", "Main", "Notes", 0L),
        AppEntry("p13", "Main", "Notes", 0L),
    )

    @Test
    fun filter_ignoresCase() {
        assertEquals(listOf("Camera"), AppSearch.filter(apps, "CAMERA").map { it.label })
        assertEquals(listOf("Messages"), AppSearch.filter(apps, "mess").map { it.label })
    }

    @Test
    fun filter_ignoresAccentsIncludingVietnameseAndCombiningForms() {
        assertEquals(listOf("Điện thoại"), AppSearch.filter(apps, "dien").map { it.label })
        assertEquals(listOf("Điện thoại"), AppSearch.filter(apps, " DIEN THOAI ").map { it.label })
        assertEquals(listOf("Café"), AppSearch.filter(apps, "cafe").map { it.label })
        assertEquals(listOf("École"), AppSearch.filter(apps, "eco").map { it.label })
        assertEquals(listOf("Đào"), AppSearch.filter(apps, "dao").map { it.label })
        assertEquals(listOf("Éclair"), AppSearch.filter(apps, "eclair").map { it.label })
        assertEquals(listOf("Éclair"), AppSearch.filter(apps, "ÉCLAIR").map { it.label })
        assertEquals(listOf("Éclair"), AppSearch.filter(apps, "E\u0301CLAIR").map { it.label })
    }

    @Test
    fun filter_matchesVietnameseQueryAgainstPrecomposedText() {
        assertEquals(listOf("Điện thoại"), AppSearch.filter(apps, "điện").map { it.label })
        assertEquals(listOf("Điện thoại"), AppSearch.filter(apps, "ĐIỆN THOẠI").map { it.label })
    }

    @Test
    fun filter_matchesNonLatinText() {
        assertEquals(listOf("日本語"), AppSearch.filter(apps, "日本").map { it.label })
    }

    @Test
    fun filter_matchesDigitsAndEmoji() {
        assertEquals(listOf("3M"), AppSearch.filter(apps, "3m").map { it.label })
        assertEquals(listOf("3M"), AppSearch.filter(apps, "3").map { it.label })
        assertEquals(listOf("😀 Fun"), AppSearch.filter(apps, "😀").map { it.label })
    }

    @Test
    fun filter_blankLabelMatchesFallbackPackageNameAndDuplicateLabelsBothReturn() {
        assertEquals(listOf("p11"), AppSearch.filter(apps, "p11").map { it.packageName })
        val notes = AppSearch.filter(apps, "notes")
        assertEquals(listOf("p12", "p13"), notes.map { it.packageName })
    }

    @Test
    fun filter_blankQueryReturnsAllInOriginalOrder() {
        assertEquals(apps, AppSearch.filter(apps, ""))
        assertEquals(apps, AppSearch.filter(apps, "   "))
        assertEquals(apps, AppSearch.filter(apps, "\t\n"))
    }

    @Test
    fun filter_collapsesExtraWhitespace() {
        val list = listOf(AppEntry("x", "Main", "Google  Maps", 0L))
        assertEquals(listOf("Google  Maps"), AppSearch.filter(list, "google maps").map { it.label })
        assertEquals(listOf("Google  Maps"), AppSearch.filter(list, "  GOOGLE   MAPS ").map { it.label })
    }

    @Test
    fun filter_noMatchReturnsEmpty() {
        assertEquals(emptyList<String>(), AppSearch.filter(apps, "zzzz").map { it.label })
    }
}
