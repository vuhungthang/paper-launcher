package app.paper.launcher

import app.paper.launcher.core.AppAlphabet
import app.paper.launcher.core.AppSearch
import app.paper.launcher.core.EdgeScrubController
import app.paper.launcher.core.EdgeStripGeometry
import app.paper.launcher.core.HomeMetrics
import app.paper.launcher.core.LabelSanitizer
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelSanitizerTest {
    @Test
    fun sanitize_removesNewlinesControlsAndBidiAndCollapsesWhitespace() {
        assertEquals("Notes evil", LabelSanitizer.sanitize("Notes\n\t\u202Eevil\u0007"))
        assertEquals("A B C", LabelSanitizer.sanitize("  A\u0000\n\r B\u2066\u2069\tC  "))
        assertEquals("Line One", LabelSanitizer.sanitize("Line\u2028One"))
        assertEquals("One Two", LabelSanitizer.sanitize("One\u00A0\u200BTwo"))
    }

    @Test
    fun sanitize_preservesEmojiCjkAndAccents() {
        assertEquals("Café 😀 日本語", LabelSanitizer.sanitize("Café 😀 日本語"))
        assertEquals("Điện thoại", LabelSanitizer.sanitize("Điện thoại"))
    }

    @Test
    fun display_fallsBackToPackageWhenLabelIsBlankOrOnlyDirtyCharacters() {
        assertEquals("com.example.blank", LabelSanitizer.display("", "com.example.blank"))
        assertEquals("com.example.blank", LabelSanitizer.display(" \n\u202E\u0007 ", "com.example.blank"))
        val entry = AppEntry("com.example.blank", "Main", "\u202E\n", 0L)
        assertEquals("com.example.blank", entry.displayLabel)
        val favorite = Favorite("com.example.blank", "Main", "", 0L)
        assertEquals("com.example.blank", favorite.displayLabel)
    }

    @Test
    fun sanitizedLabelsDriveAlphabetAndSearch() {
        val entry = AppEntry("pkg.notes", "Main", "\u202ENotes\nPro", 0L)
        assertEquals("Notes Pro", entry.displayLabel)
        assertEquals('N', AppAlphabet.baseLetter(entry.displayLabel))
        assertEquals(listOf(entry), AppSearch.filter(listOf(entry), "notes pro"))
        assertEquals(listOf(entry), AppSearch.filter(listOf(entry), "NOTES"))
    }
}

class EdgeScrubControllerTest {
    private fun controller() = EdgeScrubController { y ->
        when {
            y < 25f -> 'A'
            y < 75f -> 'B'
            else -> 'C'
        }
    }

    @Test
    fun downMoveUpSelectsOnlyOnChangesAndEndsCleanly() {
        val scrub = controller()
        assertEquals('A', scrub.down(0f))
        assertTrue(scrub.active)
        assertNull(scrub.move(10f))
        assertEquals('B', scrub.move(50f))
        assertNull(scrub.move(60f))
        assertEquals('C', scrub.move(100f))
        assertTrue(scrub.end())
        assertFalse(scrub.active)
        assertNull(scrub.move(50f))
    }

    @Test
    fun cancelEndsScrubSoNextScrubWorksWithoutStaleLetter() {
        val scrub = controller()
        assertEquals('A', scrub.down(0f))
        assertEquals('B', scrub.move(50f))
        assertTrue(scrub.end()) // cancel/up
        assertNull(scrub.move(100f)) // cancel itself cannot change letter
        assertEquals('C', scrub.down(100f)) // next scrub starts fresh
        assertTrue(scrub.end())
        assertFalse(scrub.end())
    }
}

class EdgeStripGeometryTest {
    @Test
    fun touchAreaAndExclusionRectangleAlignAndExclusionStaysInside() {
        val touch = EdgeStripGeometry.touchRect(
            viewWidth = 1000,
            viewHeight = 2000,
            stripTopPx = 100f,
            stripHeightPx = 1600f,
            edgeWidthPx = 100f,
            endInsetPx = 0f,
        )
        assertEquals(900, touch.left)
        assertEquals(1000, touch.right)
        assertEquals(100, touch.top)
        assertEquals(1700, touch.bottom)
        assertEquals(100, touch.width)

        val exclusion = EdgeStripGeometry.exclusionRect(touch, 400f)
        assertEquals(touch.left, exclusion.left)
        assertEquals(touch.right, exclusion.right)
        assertEquals(touch.bottom, exclusion.bottom)
        assertEquals(400, exclusion.height)
        assertEquals(1300, exclusion.top)
        assertTrue(touch.contains(exclusion))
        assertTrue(exclusion.contains(999, 1699))
    }

    @Test
    fun endInsetShiftsBothAndExclusionNeverExceedsTouchHeight() {
        val touch = EdgeStripGeometry.touchRect(
            viewWidth = 1000,
            viewHeight = 2000,
            stripTopPx = 100f,
            stripHeightPx = 150f,
            edgeWidthPx = 100f,
            endInsetPx = 50f,
        )
        assertEquals(850, touch.left)
        assertEquals(950, touch.right)
        val exclusion = EdgeStripGeometry.exclusionRect(touch, 400f)
        assertEquals(touch.left, exclusion.left)
        assertEquals(touch.right, exclusion.right)
        assertEquals(touch.top, exclusion.top)
        assertEquals(touch.bottom, exclusion.bottom)
        assertEquals(touch.height, exclusion.height)
    }
}

class HomeMetricsTest {
    @Test
    fun sixHomeRowsStartAtAbout561Point6DpWithBottomInsetCountedOnce() {
        val top = HomeMetrics.favoritesTopDp(screenHeightDp = 915.6f, bottomInsetDp = 24f, rows = 6)
        assertEquals(561.6f, top, 0.5f)
        assertEquals(
            915.6f,
            top + 6 * HomeMetrics.ROW_HEIGHT_DP + HomeMetrics.BOTTOM_GAP_DP + 24f,
            0.01f,
        )
        // Changing the inset by 24dp moves the block by exactly 24dp (not twice).
        val noInset = HomeMetrics.favoritesTopDp(915.6f, 0f, 6)
        assertEquals(24f, noInset - top, 0.01f)
        assertTrue(HomeMetrics.ROW_HEIGHT_DP >= 48f)
    }
}
