package app.paper.launcher.core

import kotlin.math.max

enum class ListScreenKind {
    ALL_APPS,
    PICKER,
}

data class ListLayoutPlan(
    val compact: Boolean,
    val showHeader: Boolean,
    val showSearch: Boolean,
    val showCompactCancel: Boolean,
    val showSectionHeaders: Boolean,
    val compactSectionHeaders: Boolean,
    val sectionHeaderTopPaddingDp: Float,
    val sectionHeaderBottomPaddingDp: Float,
    val headerTopPaddingDp: Float,
    val searchTopPaddingDp: Float,
    val listTopGapDp: Float,
    val listTopPaddingDp: Float,
    val listContentTopPaddingDp: Float,
    val listHeightDp: Float,
    val bottomSafeInsetDp: Float,
    val topFadeDp: Float,
    val bottomFadeDp: Float,
)

data class ListMaskStop(
    val position: Float,
    val alpha: Float,
)

object ListLayoutPolicy {
    const val COMPACT_HEIGHT_THRESHOLD_DP = 600f
    const val ALL_APPS_ROW_MIN_DP = 54.9f
    const val PICKER_ROW_MIN_DP = 52f
    const val SEARCH_MIN_DP = 48f
    const val SPACIOUS_LIST_GAP_DP = 10f
    const val TOP_FADE_DP = 18f
    const val BOTTOM_FADE_DP = 26f
    const val MAX_FADE_FRACTION = 0.4f
    const val SECTION_HEADER_TOP_DP = 19.8f
    const val SECTION_HEADER_BOTTOM_DP = 7.6f
    const val COMPACT_SECTION_HEADER_TOP_DP = 4f
    const val COMPACT_SECTION_HEADER_BOTTOM_DP = 2f
    const val SECTION_HEADER_LINE_DP = 12f
    const val PICKER_LIST_TOP_PADDING_DP = 8f
    private const val LINE_HEIGHT_FACTOR = 1.21f
    private const val EPS = 1e-6f

    fun plan(
        kind: ListScreenKind,
        availableHeightDp: Float,
        topInsetDp: Float,
        bottomInsetDp: Float,
        fontScale: Float,
    ): ListLayoutPlan {
        val available = availableHeightDp.coerceAtLeast(0f)
        val topInset = topInsetDp.coerceAtLeast(0f)
        val bottomInset = bottomInsetDp.coerceAtLeast(0f)
        val scale = fontScale.coerceAtLeast(0f)
        val compact = available < COMPACT_HEIGHT_THRESHOLD_DP

        val searchHeight = max(SEARCH_MIN_DP, 20.6f * LINE_HEIGHT_FACTOR * scale)
        val rowHeight = when (kind) {
            ListScreenKind.ALL_APPS -> max(ALL_APPS_ROW_MIN_DP, 21.4f * LINE_HEIGHT_FACTOR * scale + 8f)
            ListScreenKind.PICKER -> max(PICKER_ROW_MIN_DP, 19.5f * LINE_HEIGHT_FACTOR * scale + 20f)
        }
        val headerTopPadding = when (kind) {
            ListScreenKind.ALL_APPS -> if (compact) topInset + 16f else max(100.7f, topInset + 48f)
            ListScreenKind.PICKER -> topInset + 20f
        }
        val headerHeight = when (kind) {
            ListScreenKind.ALL_APPS -> headerTopPadding + 2f * 33.1f * scale
            ListScreenKind.PICKER -> headerTopPadding + max(
                48f,
                max(18f * LINE_HEIGHT_FACTOR * scale + 20f, 22f * LINE_HEIGHT_FACTOR * scale),
            )
        }
        val searchTopWhenHeaderHidden = topInset + 8f
        val initialSearchTop = when (kind) {
            ListScreenKind.ALL_APPS -> if (compact) 8f else 75f
            ListScreenKind.PICKER -> 12f
        }
        val initialListGap = if (kind == ListScreenKind.ALL_APPS && !compact) SPACIOUS_LIST_GAP_DP else 0f

        var showHeader = true
        var showSectionHeaders = kind == ListScreenKind.ALL_APPS
        var compactSectionHeaders = false
        var sectionTop = if (kind == ListScreenKind.ALL_APPS) SECTION_HEADER_TOP_DP else 0f
        var sectionBottom = if (kind == ListScreenKind.ALL_APPS) SECTION_HEADER_BOTTOM_DP else 0f
        var searchTop = initialSearchTop
        var listTopGap = initialListGap
        var listTopPadding = 0f
        var listContentTopPadding = if (kind == ListScreenKind.PICKER) PICKER_LIST_TOP_PADDING_DP else 0f

        fun remainingListHeight(): Float {
            val header = if (showHeader) headerHeight else 0f
            val search = searchTop + searchHeight
            return (available - header - search - listTopGap - listTopPadding).coerceAtLeast(0f)
        }

        fun sectionHeaderSpace(): Float = if (kind == ListScreenKind.ALL_APPS && showSectionHeaders) {
            sectionTop + sectionBottom + SECTION_HEADER_LINE_DP * scale
        } else {
            0f
        }

        fun firstRowSpace(): Float = rowHeight +
            sectionHeaderSpace() +
            if (kind == ListScreenKind.PICKER) listContentTopPadding else 0f

        var listHeight = remainingListHeight()
        if (listHeight - bottomInset < firstRowSpace()) {
            showHeader = false
            searchTop = searchTopWhenHeaderHidden
            listTopGap = 0f
            listTopPadding = 0f
            listHeight = remainingListHeight()
        }
        if (kind == ListScreenKind.ALL_APPS) {
            if (listHeight - bottomInset < firstRowSpace()) {
                compactSectionHeaders = true
                sectionTop = COMPACT_SECTION_HEADER_TOP_DP
                sectionBottom = COMPACT_SECTION_HEADER_BOTTOM_DP
            }
            if (listHeight - bottomInset < firstRowSpace()) {
                showSectionHeaders = false
            }
        } else if (listHeight - bottomInset < firstRowSpace() && listContentTopPadding > 0f) {
            listContentTopPadding = 0f
        }
        if (listHeight - bottomInset < firstRowSpace() && searchTop > topInset) {
            searchTop = topInset
            listHeight = remainingListHeight()
        }

        val usable = (listHeight - bottomInset).coerceAtLeast(0f)
        val partialRow = usable < rowHeight
        val (topFade, bottomFade) = if (partialRow || usable <= 0f) {
            0f to 0f
        } else {
            scaledFades(usable)
        }

        return ListLayoutPlan(
            compact = compact,
            showHeader = showHeader,
            showSearch = true,
            showCompactCancel = kind == ListScreenKind.PICKER && !showHeader,
            showSectionHeaders = showSectionHeaders,
            compactSectionHeaders = compactSectionHeaders,
            sectionHeaderTopPaddingDp = sectionTop,
            sectionHeaderBottomPaddingDp = sectionBottom,
            headerTopPaddingDp = headerTopPadding,
            searchTopPaddingDp = searchTop,
            listTopGapDp = listTopGap,
            listTopPaddingDp = listTopPadding,
            listContentTopPaddingDp = listContentTopPadding,
            listHeightDp = listHeight,
            bottomSafeInsetDp = bottomInset,
            topFadeDp = topFade,
            bottomFadeDp = bottomFade,
        )
    }

    private fun scaledFades(usableHeightDp: Float): Pair<Float, Float> {
        if (usableHeightDp <= 0f) return 0f to 0f
        val desired = TOP_FADE_DP + BOTTOM_FADE_DP
        val maxTotal = usableHeightDp * MAX_FADE_FRACTION
        val scale = if (desired > maxTotal && desired > 0f) maxTotal / desired else 1f
        return (TOP_FADE_DP * scale) to (BOTTOM_FADE_DP * scale)
    }

    fun maskStops(
        listHeightDp: Float,
        topFadeDp: Float,
        bottomFadeDp: Float,
        bottomInsetDp: Float,
    ): List<ListMaskStop> {
        if (listHeightDp <= 0f) return emptyList()
        val inset = bottomInsetDp.coerceIn(0f, listHeightDp)
        val usable = listHeightDp - inset
        if (usable <= 0f) {
            return listOf(ListMaskStop(0f, 0f), ListMaskStop(1f, 0f))
        }
        val desiredTotal = topFadeDp.coerceAtLeast(0f) + bottomFadeDp.coerceAtLeast(0f)
        val maxTotal = usable * MAX_FADE_FRACTION
        val scale = if (desiredTotal > maxTotal && desiredTotal > 0f) maxTotal / desiredTotal else 1f
        val top = topFadeDp.coerceAtLeast(0f) * scale
        val bottom = bottomFadeDp.coerceAtLeast(0f) * scale
        val barTop = (usable / listHeightDp).coerceIn(0f, 1f)

        if (top <= 0f && bottom <= 0f) {
            if (inset <= EPS) {
                return listOf(ListMaskStop(0f, 1f), ListMaskStop(1f, 1f))
            }
            val stops = ArrayList<ListMaskStop>()
            stops.add(ListMaskStop(0f, 1f))
            val hardStart = (barTop - 1e-4f).coerceAtLeast(0f)
            if (hardStart > stops.last().position + EPS && hardStart < barTop - EPS) {
                stops.add(ListMaskStop(hardStart, 1f))
            }
            if (barTop > stops.last().position + EPS) {
                stops.add(ListMaskStop(barTop, 0f))
            } else {
                stops[stops.lastIndex] = ListMaskStop(stops.last().position, 0f)
            }
            if (barTop < 1f - EPS) stops.add(ListMaskStop(1f, 0f))
            return stops
        }

        val topEnd = (top / listHeightDp).coerceIn(0f, 1f)
        val bottomStart = ((usable - bottom) / listHeightDp).coerceIn(topEnd, barTop)
        val stops = ArrayList<ListMaskStop>()
        if (top <= 0f) {
            stops.add(ListMaskStop(0f, 1f))
        } else {
            stops.add(ListMaskStop(0f, 0f))
            stops.add(ListMaskStop(topEnd, 1f))
        }
        if (bottom > 0f) {
            if (bottomStart > stops.last().position + EPS) {
                stops.add(ListMaskStop(bottomStart, 1f))
            }
        } else {
            val hardStart = (barTop - 1e-4f).coerceIn(stops.last().position, barTop)
            if (hardStart > stops.last().position + EPS && hardStart < barTop - EPS) {
                stops.add(ListMaskStop(hardStart, 1f))
            }
        }
        if (barTop > stops.last().position + EPS) {
            stops.add(ListMaskStop(barTop, 0f))
        } else {
            stops[stops.lastIndex] = ListMaskStop(stops.last().position, 0f)
        }
        if (barTop < 1f - EPS) {
            stops.add(ListMaskStop(1f, 0f))
        }
        return if (stops.size >= 2) stops else listOf(ListMaskStop(0f, 1f), ListMaskStop(1f, 1f))
    }
}
