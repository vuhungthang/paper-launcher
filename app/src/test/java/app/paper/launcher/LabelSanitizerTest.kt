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
    fun sanitize_preservesJoinersAndHarmlessMarksWhileRemovingBidiControls() {
        assertEquals("👩\u200D💻", LabelSanitizer.sanitize("👩\u200D💻"))
        assertEquals("👩\u200D💻", LabelSanitizer.sanitize("\u200D👩\u200D💻"))
        assertEquals("می\u200Cخواهم", LabelSanitizer.sanitize("می\u200Cخواهم"))
        assertEquals(
            "e\u0301 ❤\uFE0F",
            LabelSanitizer.sanitize("e\u0301 \u202E❤\u2066\uFE0F\u2069\u200E"),
        )
    }

    @Test
    fun sanitize_capsLabelAt100CodePointsWithoutSplittingSurrogatePairs() {
        val input = "a".repeat(99) + "😀".repeat(5)
        val capped = LabelSanitizer.sanitize(input)
        assertEquals(100, capped.codePointCount(0, capped.length))
        assertEquals("a".repeat(99) + "😀", capped)
        assertEquals(101, capped.length)
        val codePoints = capped.codePoints().toArray()
        assertEquals(100, codePoints.size)
        assertEquals(0x1F600, codePoints[99])

        val emoji = LabelSanitizer.sanitize("😀".repeat(120))
        assertEquals(100, emoji.codePointCount(0, emoji.length))
        assertEquals("😀".repeat(100), emoji)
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

    @Test
    fun leavingAllAppsStopsScrubBeforeAnyLetterAndNextScrubStartsFresh() {
        var active = true
        val scrub = EdgeScrubController(canContinue = { active }) { y ->
            if (y < 50f) 'A' else 'B'
        }
        assertEquals('A', scrub.down(0f))
        active = false
        assertNull(scrub.move(60f))
        assertFalse(scrub.active)
        active = true
        assertEquals('B', scrub.down(60f))
        assertTrue(scrub.end())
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

        assertEquals(touch, EdgeStripGeometry.exclusionRect(touch))

        val clamped = EdgeStripGeometry.clampedExclusionRect(touch, 400f)
        assertEquals(touch.left, clamped.left)
        assertEquals(touch.right, clamped.right)
        assertEquals(touch.bottom, clamped.bottom)
        assertEquals(400, clamped.height)
        assertEquals(1300, clamped.top)
        assertTrue(touch.contains(clamped))
        assertTrue(clamped.contains(999, 1699))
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
        assertEquals(touch, EdgeStripGeometry.exclusionRect(touch))
        val clamped = EdgeStripGeometry.clampedExclusionRect(touch, 400f)
        assertEquals(touch.left, clamped.left)
        assertEquals(touch.right, clamped.right)
        assertEquals(touch.top, clamped.top)
        assertEquals(touch.bottom, clamped.bottom)
        assertEquals(touch.height, clamped.height)
    }

    @Test
    fun rtlEdgeStripUsesLeftEdgeWithTheSameRealEndInsetRectangle() {
        val touch = EdgeStripGeometry.touchRect(
            viewWidth = 1000,
            viewHeight = 2000,
            stripTopPx = 100f,
            stripHeightPx = 1600f,
            edgeWidthPx = 100f,
            endInsetPx = 50f,
            rtl = true,
        )
        assertEquals(50, touch.left)
        assertEquals(150, touch.right)
        assertEquals(100, touch.top)
        assertEquals(1700, touch.bottom)
        assertEquals(touch, EdgeStripGeometry.exclusionRect(touch))
        assertTrue(EdgeStripGeometry.edgeZoneContains(50f, 1000, 130f, endInsetPx = 50f, rtl = true))
        assertTrue(EdgeStripGeometry.edgeZoneContains(179.9f, 1000, 130f, endInsetPx = 50f, rtl = true))
        assertFalse(EdgeStripGeometry.edgeZoneContains(180f, 1000, 130f, endInsetPx = 50f, rtl = true))
        assertFalse(EdgeStripGeometry.edgeZoneContains(49f, 1000, 130f, endInsetPx = 50f, rtl = true))
        assertFalse(EdgeStripGeometry.edgeZoneContains(950f, 1000, 130f, endInsetPx = 50f, rtl = true))
        // LTR is unchanged.
        assertTrue(EdgeStripGeometry.edgeZoneContains(870.1f, 1000, 130f, endInsetPx = 50f))
        assertFalse(EdgeStripGeometry.edgeZoneContains(819.9f, 1000, 130f, endInsetPx = 50f))
        assertFalse(EdgeStripGeometry.edgeZoneContains(950f, 1000, 130f, endInsetPx = 50f))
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
