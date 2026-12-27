package app.paper.launcher

import app.paper.launcher.core.HomeCompactLayout
import app.paper.launcher.core.ListLayoutPolicy
import app.paper.launcher.core.ListMaskStop
import app.paper.launcher.core.ListScreenKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListLayoutPolicyTest {
    private fun assertValidMask(
        stops: List<ListMaskStop>,
        listHeightDp: Float,
        bottomInsetDp: Float,
        expectVisible: Boolean = listHeightDp - bottomInsetDp > 0f,
    ) {
        if (stops.isEmpty()) {
            assertFalse("empty mask only allowed for non-positive height", expectVisible)
            return
        }
        assertTrue(stops.size >= 2)
        for (index in 1 until stops.size) {
            assertTrue("positions must be strictly increasing", stops[index].position > stops[index - 1].position)
        }
        for (stop in stops) {
            assertTrue(stop.position in 0f..1f)
            assertTrue(stop.alpha in 0f..1f)
        }
        assertEquals(0f, stops.last().alpha, 0.0001f)
        if (expectVisible) {
            assertTrue("mask must leave a visible band", stops.any { it.alpha >= 0.999f })
        }
        if (listHeightDp > 0f && bottomInsetDp > 0f) {
            val barTop = ((listHeightDp - bottomInsetDp) / listHeightDp).coerceIn(0f, 1f)
            for (index in 0 until stops.size) {
                if (stops[index].position >= barTop - 1e-4f) {
                    assertEquals(0f, stops[index].alpha, 0.0001f)
                }
            }
        }
    }

    @Test
    fun allAppsCollapsesDateHeaderForLandscapeWithTallKeyboard() {
        val sectionNormal = ListLayoutPolicy.SECTION_HEADER_TOP_DP +
            ListLayoutPolicy.SECTION_HEADER_BOTTOM_DP +
            ListLayoutPolicy.SECTION_HEADER_LINE_DP
        val sectionCompact = ListLayoutPolicy.COMPACT_SECTION_HEADER_TOP_DP +
            ListLayoutPolicy.COMPACT_SECTION_HEADER_BOTTOM_DP +
            ListLayoutPolicy.SECTION_HEADER_LINE_DP
        for (keyboardDp in listOf(200f, 250f, 300f)) {
            val plan = ListLayoutPolicy.plan(
                kind = ListScreenKind.ALL_APPS,
                availableHeightDp = 411f - keyboardDp,
                topInsetDp = 24f,
                bottomInsetDp = 0f,
                fontScale = 1f,
            )
            assertFalse("keyboard=$keyboardDp should collapse header", plan.showHeader)
            assertTrue("keyboard=$keyboardDp should keep search", plan.showSearch || keyboardDp >= 300f)
            val sectionHeight = if (plan.compactSectionHeaders) sectionCompact else sectionNormal
            val usable = plan.listHeightDp - plan.bottomSafeInsetDp
            assertTrue(
                "keyboard=$keyboardDp should show a full first row: usable=$usable",
                usable >= ListLayoutPolicy.ALL_APPS_ROW_MIN_DP + sectionHeight,
            )
            assertTrue(plan.topFadeDp + plan.bottomFadeDp <= usable * 0.4f + 0.01f)
            assertValidMask(
                ListLayoutPolicy.maskStops(
                    plan.listHeightDp,
                    plan.topFadeDp,
                    plan.bottomFadeDp,
                    plan.bottomSafeInsetDp,
                ),
                plan.listHeightDp,
                plan.bottomSafeInsetDp,
            )
        }
        val at250 = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 411f - 250f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertTrue(at250.showSearch)
        assertTrue(at250.compactSectionHeaders)
        val at300 = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 411f - 300f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(at300.showHeader)
        assertFalse(at300.showSearch)
        assertTrue(at300.listHeightDp >= ListLayoutPolicy.ALL_APPS_ROW_MIN_DP)
    }

    @Test
    fun pickerAppliesTheSameShortHeightCollapseRule() {
        val required = ListLayoutPolicy.PICKER_ROW_MIN_DP + ListLayoutPolicy.PICKER_LIST_TOP_PADDING_DP
        val at200 = ListLayoutPolicy.plan(
            kind = ListScreenKind.PICKER,
            availableHeightDp = 411f - 200f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(at200.showHeader)
        assertTrue(at200.showSearch)
        assertTrue(at200.listHeightDp - at200.bottomSafeInsetDp >= required)

        val at250 = ListLayoutPolicy.plan(
            kind = ListScreenKind.PICKER,
            availableHeightDp = 411f - 250f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(at250.showHeader)
        assertTrue(at250.showSearch)
        assertTrue(at250.listHeightDp >= required)

        val at300 = ListLayoutPolicy.plan(
            kind = ListScreenKind.PICKER,
            availableHeightDp = 411f - 300f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(at300.showHeader)
        assertTrue(at300.listHeightDp >= required)
    }

    @Test
    fun short320At200PercentKeepsOneFullRowVisibleAndScaledFades() {
        val plan = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 457f,
            topInsetDp = 24f,
            bottomInsetDp = 24f,
            fontScale = 2f,
        )
        assertTrue(plan.showHeader)
        val rowHeight = maxOf(ListLayoutPolicy.ALL_APPS_ROW_MIN_DP, 21.4f * 1.21f * 2f + 8f)
        val sectionHeight = ListLayoutPolicy.SECTION_HEADER_TOP_DP +
            ListLayoutPolicy.SECTION_HEADER_BOTTOM_DP +
            ListLayoutPolicy.SECTION_HEADER_LINE_DP * 2f
        val usable = plan.listHeightDp - plan.bottomSafeInsetDp
        assertTrue("usable=$usable row=$rowHeight", usable >= rowHeight + sectionHeight)
        assertTrue(plan.topFadeDp + plan.bottomFadeDp <= usable * 0.4f + 0.01f)
        assertValidMask(
            ListLayoutPolicy.maskStops(
                plan.listHeightDp,
                plan.topFadeDp,
                plan.bottomFadeDp,
                plan.bottomSafeInsetDp,
            ),
            plan.listHeightDp,
            plan.bottomSafeInsetDp,
        )

        val withKeyboard = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 457f - 200f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 2f,
        )
        assertFalse(withKeyboard.showHeader)
        val compactSectionHeight = ListLayoutPolicy.COMPACT_SECTION_HEADER_TOP_DP +
            ListLayoutPolicy.COMPACT_SECTION_HEADER_BOTTOM_DP +
            ListLayoutPolicy.SECTION_HEADER_LINE_DP * 2f
        val withKeyboardSection = if (withKeyboard.compactSectionHeaders) compactSectionHeight else sectionHeight
        assertTrue(withKeyboard.listHeightDp - withKeyboard.bottomSafeInsetDp >= rowHeight + withKeyboardSection)
    }

    @Test
    fun spaciousAllAppsAddsListGapAndKeepsFades() {
        val plan = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 915.6f,
            topInsetDp = 24f,
            bottomInsetDp = 24f,
            fontScale = 1f,
        )
        assertFalse(plan.compact)
        assertTrue(plan.showHeader)
        assertTrue(plan.showSearch)
        assertEquals(ListLayoutPolicy.SPACIOUS_LIST_GAP_DP, plan.listTopGapDp, 0.001f)
        assertEquals(ListLayoutPolicy.TOP_FADE_DP, plan.topFadeDp, 0.001f)
        assertEquals(ListLayoutPolicy.BOTTOM_FADE_DP, plan.bottomFadeDp, 0.001f)
    }

    @Test
    fun tinyHeightsNeverProduceNegativeLayoutOrTransparentList() {
        for (available in listOf(220f, 150f, 100f, 60f, 20f, 0f)) {
            for (kind in ListScreenKind.values()) {
                val plan = ListLayoutPolicy.plan(
                    kind = kind,
                    availableHeightDp = available,
                    topInsetDp = 24f,
                    bottomInsetDp = 16f,
                    fontScale = 1f,
                )
                assertTrue(plan.listHeightDp >= 0f)
                assertTrue(plan.topFadeDp >= 0f)
                assertTrue(plan.bottomFadeDp >= 0f)
                val stops = ListLayoutPolicy.maskStops(
                    plan.listHeightDp,
                    plan.topFadeDp,
                    plan.bottomFadeDp,
                    plan.bottomSafeInsetDp,
                )
                assertValidMask(stops, plan.listHeightDp, plan.bottomSafeInsetDp)
            }
        }

        for (height in listOf(44f, 20f, 10f, 4f)) {
            val stops = ListLayoutPolicy.maskStops(
                listHeightDp = height,
                topFadeDp = 18f,
                bottomFadeDp = 26f,
                bottomInsetDp = 0f,
            )
            assertValidMask(stops, height, 0f)
        }

        val withInset = ListLayoutPolicy.maskStops(
            listHeightDp = 80f,
            topFadeDp = 18f,
            bottomFadeDp = 26f,
            bottomInsetDp = 24f,
        )
        assertValidMask(withInset, 80f, 24f)
    }
}

class HomeCompactLayoutTest {
    @Test
    fun landscapeSixFavoritesShowWholeRowsAndOverflow() {
        val plan = HomeCompactLayout.plan(
            availableHeightDp = 275f,
            bottomInsetDp = 24f,
            visibleCount = 6,
        )
        assertEquals(5 * 48f, plan.viewportHeightDp, 0.001f)
        assertEquals(48f, plan.rowHeightDp, 0.001f)
        assertTrue(plan.overflow)
        assertTrue(plan.topSlackDp >= HomeCompactLayout.TOP_GAP_DP - 0.001f)
    }

    @Test
    fun short320ShowsAllSixRowsAtRestWithoutOverflow() {
        val plan = HomeCompactLayout.plan(
            availableHeightDp = 320.7f,
            bottomInsetDp = 24f,
            visibleCount = 6,
        )
        assertEquals(6 * 48f, plan.viewportHeightDp, 0.001f)
        assertFalse(plan.overflow)
        assertTrue(plan.topSlackDp >= HomeCompactLayout.TOP_GAP_DP - 0.001f)
    }

    @Test
    fun viewportAlwaysLandsOnWholeRowBoundaryWithTopGap() {
        for (height in listOf(400f, 320.7f, 275f, 220f, 180f)) {
            for (count in 0..6) {
                val plan = HomeCompactLayout.plan(height, 24f, count)
                val rows = (plan.viewportHeightDp / plan.rowHeightDp).toInt()
                assertEquals(plan.viewportHeightDp, rows * plan.rowHeightDp, 0.001f)
                assertEquals(rows < count, plan.overflow)
                if (rows > 0) {
                    assertTrue(plan.topSlackDp >= HomeCompactLayout.TOP_GAP_DP - 0.001f)
                }
            }
        }
    }
}
