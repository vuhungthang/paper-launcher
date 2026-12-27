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
            assertTrue("empty mask only allowed for non-positive height", listHeightDp <= 0f)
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
        if (expectVisible) {
            assertTrue("mask must leave a visible band", stops.any { it.alpha >= 0.999f })
        }
        if (listHeightDp > 0f && bottomInsetDp > 0f) {
            val barTop = ((listHeightDp - bottomInsetDp) / listHeightDp).coerceIn(0f, 1f)
            for (stop in stops) {
                if (stop.position >= barTop - 1e-5f) {
                    assertEquals(0f, stop.alpha, 0.0001f)
                }
            }
            if (expectVisible) assertEquals(0f, stops.last().alpha, 0.0001f)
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

        val at200 = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 411f - 200f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(at200.showHeader)
        assertTrue(at200.showSearch)
        assertTrue(at200.showSectionHeaders)
        assertFalse(at200.compactSectionHeaders)
        assertTrue(at200.listHeightDp >= ListLayoutPolicy.ALL_APPS_ROW_MIN_DP + sectionNormal)
        assertValidMask(
            ListLayoutPolicy.maskStops(
                at200.listHeightDp,
                at200.topFadeDp,
                at200.bottomFadeDp,
                at200.bottomSafeInsetDp,
            ),
            at200.listHeightDp,
            at200.bottomSafeInsetDp,
        )

        val at250 = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 411f - 250f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(at250.showHeader)
        assertTrue(at250.showSearch)
        assertTrue(at250.compactSectionHeaders)
        assertTrue(at250.showSectionHeaders)
        assertTrue(at250.listHeightDp >= ListLayoutPolicy.ALL_APPS_ROW_MIN_DP + sectionCompact)

        val at270 = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 411f - 270f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(at270.showHeader)
        assertTrue(at270.showSearch)
        assertTrue(at270.compactSectionHeaders)
        assertFalse(at270.showSectionHeaders)
        assertTrue(at270.listHeightDp >= ListLayoutPolicy.ALL_APPS_ROW_MIN_DP)

        val at300 = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 411f - 300f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(at300.showHeader)
        assertTrue("search stays composed and visible at tiny keyboard heights", at300.showSearch)
        assertTrue(at300.listHeightDp > 0f)
        assertTrue(at300.listHeightDp < ListLayoutPolicy.ALL_APPS_ROW_MIN_DP)
        assertEquals(0f, at300.topFadeDp, 0.001f)
        assertEquals(0f, at300.bottomFadeDp, 0.001f)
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
        assertEquals(ListLayoutPolicy.PICKER_LIST_TOP_PADDING_DP, at200.listContentTopPaddingDp, 0.001f)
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
        assertEquals(ListLayoutPolicy.PICKER_LIST_TOP_PADDING_DP, at250.listContentTopPaddingDp, 0.001f)
        assertTrue(at250.listHeightDp >= required)

        val at300 = ListLayoutPolicy.plan(
            kind = ListScreenKind.PICKER,
            availableHeightDp = 411f - 300f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(at300.showHeader)
        assertTrue("picker search stays composed and visible", at300.showSearch)
        assertEquals(0f, at300.listContentTopPaddingDp, 0.001f)
        assertTrue(at300.listHeightDp > 0f)
        assertTrue(at300.listHeightDp < ListLayoutPolicy.PICKER_ROW_MIN_DP)
        assertEquals(0f, at300.topFadeDp, 0.001f)
        assertEquals(0f, at300.bottomFadeDp, 0.001f)
    }

    @Test
    fun shortHeightsGiveUpGapsBeforeDroppingFadesAndAllowingPartialRow() {
        val picker = ListLayoutPolicy.plan(
            kind = ListScreenKind.PICKER,
            availableHeightDp = 131f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(picker.showHeader)
        assertTrue(picker.showSearch)
        assertEquals(24f, picker.searchTopPaddingDp, 0.001f)
        assertEquals(0f, picker.listContentTopPaddingDp, 0.001f)
        assertTrue(picker.listHeightDp >= ListLayoutPolicy.PICKER_ROW_MIN_DP)
        assertTrue(picker.topFadeDp > 0f || picker.bottomFadeDp > 0f)

        val allApps = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 130f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(allApps.showHeader)
        assertTrue(allApps.showSearch)
        assertEquals(24f, allApps.searchTopPaddingDp, 0.001f)
        assertFalse(allApps.showSectionHeaders)
        assertTrue(allApps.listHeightDp >= ListLayoutPolicy.ALL_APPS_ROW_MIN_DP)
        assertTrue(allApps.topFadeDp > 0f || allApps.bottomFadeDp > 0f)
    }

    @Test
    fun pickerKeepsCompactCancelWhenTitleCollapses() {
        val full = ListLayoutPolicy.plan(
            kind = ListScreenKind.PICKER,
            availableHeightDp = 411f,
            topInsetDp = 24f,
            bottomInsetDp = 24f,
            fontScale = 1f,
        )
        assertTrue(full.showHeader)
        assertTrue(full.showSearch)
        assertFalse(full.showCompactCancel)

        for (keyboard in listOf(200f, 250f, 300f)) {
            val short = ListLayoutPolicy.plan(
                kind = ListScreenKind.PICKER,
                availableHeightDp = 411f - keyboard,
                topInsetDp = 24f,
                bottomInsetDp = 0f,
                fontScale = 1f,
            )
            assertFalse("keyboard=$keyboard", short.showHeader)
            assertTrue("keyboard=$keyboard search", short.showSearch)
            assertTrue("keyboard=$keyboard compact cancel", short.showCompactCancel)
        }

        val allApps = ListLayoutPolicy.plan(
            kind = ListScreenKind.ALL_APPS,
            availableHeightDp = 411f - 300f,
            topInsetDp = 24f,
            bottomInsetDp = 0f,
            fontScale = 1f,
        )
        assertFalse(allApps.showCompactCancel)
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
        assertTrue(plan.showSearch)
        assertTrue(plan.showSectionHeaders)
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
        assertTrue(withKeyboard.showSearch)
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
        assertTrue(plan.showSectionHeaders)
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
                assertTrue("search stays present at $available for $kind", plan.showSearch)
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

        val dropped = ListLayoutPolicy.maskStops(
            listHeightDp = 30f,
            topFadeDp = 0f,
            bottomFadeDp = 0f,
            bottomInsetDp = 0f,
        )
        assertValidMask(dropped, 30f, 0f)
        assertEquals(1f, dropped.last().alpha, 0.0001f)

        val droppedWithInset = ListLayoutPolicy.maskStops(
            listHeightDp = 30f,
            topFadeDp = 0f,
            bottomFadeDp = 0f,
            bottomInsetDp = 12f,
        )
        assertValidMask(droppedWithInset, 30f, 12f)

        val withInset = ListLayoutPolicy.maskStops(
            listHeightDp = 80f,
            topFadeDp = 18f,
            bottomFadeDp = 26f,
            bottomInsetDp = 24f,
        )
        assertValidMask(withInset, 80f, 24f)
    }

    @Test
    fun keyboardSweepNeverRemovesSearchOrAlternatesStates() {
        val screenHeight = 411f
        val keyboards = (0..411 step 3).map { it.toFloat() }

        for (kind in ListScreenKind.values()) {
            fun planAt(keyboardDp: Float) = ListLayoutPolicy.plan(
                kind = kind,
                availableHeightDp = screenHeight - keyboardDp,
                topInsetDp = 24f,
                bottomInsetDp = if (keyboardDp > 0f) 0f else 24f,
                fontScale = 1f,
            )

            var headerHidden = false
            var sectionCompacted = false
            var sectionHidden = false
            var fadesDropped = false
            for (keyboard in keyboards) {
                val plan = planAt(keyboard)
                assertTrue("search removed at keyboard=$keyboard for $kind", plan.showSearch)
                assertEquals(
                    kind == ListScreenKind.PICKER && !plan.showHeader,
                    plan.showCompactCancel,
                )
                if (headerHidden) assertFalse("header reappeared at $keyboard", plan.showHeader)
                if (!plan.showHeader) headerHidden = true
                if (kind == ListScreenKind.ALL_APPS) {
                    if (sectionCompacted) assertTrue(plan.compactSectionHeaders)
                    if (plan.compactSectionHeaders) sectionCompacted = true
                    if (sectionHidden) assertFalse(plan.showSectionHeaders)
                    if (!plan.showSectionHeaders) sectionHidden = true
                }
                val dropped = plan.topFadeDp == 0f && plan.bottomFadeDp == 0f
                if (fadesDropped) assertTrue("fades returned at $keyboard", dropped)
                if (dropped) fadesDropped = true
            }

            var headerShown = false
            var sectionNormalAgain = false
            var sectionShownAgain = false
            var fadesReturned = false
            for (keyboard in keyboards.reversed()) {
                val plan = planAt(keyboard)
                assertTrue("search removed descending at keyboard=$keyboard for $kind", plan.showSearch)
                if (headerShown) assertTrue(plan.showHeader)
                if (plan.showHeader) headerShown = true
                if (kind == ListScreenKind.ALL_APPS) {
                    if (sectionNormalAgain) assertFalse(plan.compactSectionHeaders)
                    if (!plan.compactSectionHeaders) sectionNormalAgain = true
                    if (sectionShownAgain) assertTrue(plan.showSectionHeaders)
                    if (plan.showSectionHeaders) sectionShownAgain = true
                }
                val hasFades = plan.topFadeDp > 0f || plan.bottomFadeDp > 0f
                if (fadesReturned) assertTrue(hasFades)
                if (hasFades) fadesReturned = true
            }

        }
    }
}

class HomeCompactLayoutTest {
    @Test
    fun landscapeSixFavoritesShowWholeRows() {
        val plan = HomeCompactLayout.plan(
            availableHeightDp = 275f,
            bottomInsetDp = 24f,
            visibleCount = 6,
        )
        assertEquals(5 * 48f, plan.viewportHeightDp, 0.001f)
        assertEquals(48f, plan.rowHeightDp, 0.001f)
        assertTrue(plan.topSlackDp >= HomeCompactLayout.TOP_GAP_DP - 0.001f)
    }

    @Test
    fun short320ShowsAllSixRowsAtRest() {
        val plan = HomeCompactLayout.plan(
            availableHeightDp = 320.7f,
            bottomInsetDp = 24f,
            visibleCount = 6,
        )
        assertEquals(6 * 48f, plan.viewportHeightDp, 0.001f)
        assertTrue(plan.topSlackDp >= HomeCompactLayout.TOP_GAP_DP - 0.001f)
    }

    @Test
    fun viewportAlwaysLandsOnWholeRowBoundaryWithTopGap() {
        for (height in listOf(400f, 320.7f, 275f, 220f, 180f)) {
            for (count in 0..6) {
                val plan = HomeCompactLayout.plan(height, 24f, count)
                val rows = (plan.viewportHeightDp / plan.rowHeightDp).toInt()
                if (rows > 0) {
                    assertEquals(plan.viewportHeightDp, rows * plan.rowHeightDp, 0.001f)
                    assertTrue(plan.topSlackDp >= HomeCompactLayout.TOP_GAP_DP - 0.001f)
                }
            }
        }
    }

    @Test
    fun lessThanOneRowOfSpaceStillGivesPositiveViewport() {
        val plan = HomeCompactLayout.plan(
            availableHeightDp = 70f,
            bottomInsetDp = 24f,
            visibleCount = 6,
        )
        assertTrue(plan.viewportHeightDp > 0f)
        assertEquals(46f, plan.viewportHeightDp, 0.001f)

        val tighter = HomeCompactLayout.plan(
            availableHeightDp = 60f,
            bottomInsetDp = 24f,
            visibleCount = 1,
        )
        assertTrue(tighter.viewportHeightDp > 0f)
        assertEquals(36f, tighter.viewportHeightDp, 0.001f)

        val noSpace = HomeCompactLayout.plan(
            availableHeightDp = 24f,
            bottomInsetDp = 24f,
            visibleCount = 6,
        )
        assertEquals(0f, noSpace.viewportHeightDp, 0.001f)
    }

    @Test
    fun measuredOverflowDetectsWrappedOrLargeFontRows() {
        val plan = HomeCompactLayout.plan(
            availableHeightDp = 275f,
            bottomInsetDp = 24f,
            visibleCount = 6,
        )
        val standardContentPx = 6 * 48 * 3
        val wrappedContentPx = 6 * 60 * 3
        assertTrue(HomeCompactLayout.hasOverflow(wrappedContentPx, (plan.viewportHeightDp * 3).toInt()))
        assertTrue(HomeCompactLayout.hasOverflow(standardContentPx, (plan.viewportHeightDp * 3).toInt()))

        val fittingPlan = HomeCompactLayout.plan(
            availableHeightDp = 275f,
            bottomInsetDp = 24f,
            visibleCount = 4,
        )
        assertFalse(
            HomeCompactLayout.hasOverflow(
                (4 * 48 * 3),
                (fittingPlan.viewportHeightDp * 3).toInt(),
            ),
        )
        assertFalse(HomeCompactLayout.hasOverflow(0, 0))
    }
}
