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
    )

    @Test
    fun filter_ignoresCase() {
        assertEquals(listOf("Camera"), AppSearch.filter(apps, "CAMERA").map { it.label })
        assertEquals(listOf("Messages"), AppSearch.filter(apps, "mess").map { it.label })
    }

    @Test
    fun filter_ignoresAccentsIncludingVietnamese() {
        assertEquals(listOf("Điện thoại"), AppSearch.filter(apps, "dien").map { it.label })
        assertEquals(listOf("Điện thoại"), AppSearch.filter(apps, " DIEN THOAI ").map { it.label })
        assertEquals(listOf("Café"), AppSearch.filter(apps, "cafe").map { it.label })
        assertEquals(listOf("École"), AppSearch.filter(apps, "eco").map { it.label })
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
