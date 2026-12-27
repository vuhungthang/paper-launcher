package app.paper.launcher.core

data class HomeCompactPlan(
    val rowHeightDp: Float,
    val viewportHeightDp: Float,
    val topSlackDp: Float,
)

object HomeCompactLayout {
    const val ROW_HEIGHT_DP = 48f
    const val TOP_GAP_DP = 8f
    const val NORMAL_TOP_PADDING_DP = 12f

    fun plan(
        availableHeightDp: Float,
        bottomInsetDp: Float,
        visibleCount: Int,
    ): HomeCompactPlan {
        val available = availableHeightDp.coerceAtLeast(0f)
        val bottom = bottomInsetDp.coerceAtLeast(0f)
        val maxViewport = (available - bottom).coerceAtLeast(0f)
        val usable = (maxViewport - TOP_GAP_DP).coerceAtLeast(0f)
        val maxRows = (usable / ROW_HEIGHT_DP).toInt()
        val rows = minOf(visibleCount.coerceAtLeast(0), maxRows)
        val wholeRowViewport = rows * ROW_HEIGHT_DP
        val viewport = when {
            wholeRowViewport > 0f -> wholeRowViewport
            visibleCount > 0 && maxViewport > 0f -> maxViewport
            else -> 0f
        }
        return HomeCompactPlan(
            rowHeightDp = ROW_HEIGHT_DP,
            viewportHeightDp = viewport,
            topSlackDp = (available - bottom - viewport).coerceAtLeast(0f),
        )
    }

    fun hasOverflow(contentHeightPx: Int, viewportHeightPx: Int): Boolean =
        viewportHeightPx > 0 && contentHeightPx > viewportHeightPx

    /**
     * Height the favorites need from the existing compact/normal layout metrics so the
     * header policy can shrink the header before stealing favorite space.
     */
    fun requiredFavoritesHeightDp(
        visibleCount: Int,
        compact: Boolean,
        bottomInsetDp: Float,
    ): Float {
        val rows = visibleCount.coerceAtLeast(0)
        if (rows == 0) return 0f
        val inset = bottomInsetDp.coerceAtLeast(0f)
        return if (compact) {
            TOP_GAP_DP + rows * ROW_HEIGHT_DP + inset
        } else {
            NORMAL_TOP_PADDING_DP + rows * HomeMetrics.ROW_HEIGHT_DP +
                HomeMetrics.BOTTOM_GAP_DP + inset
        }
    }
}
