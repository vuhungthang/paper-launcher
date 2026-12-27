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
    const val EMPTY_FAVORITES_HINT = "Long press empty space to add favorites"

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
     * Minimum space that keeps at least one full favorites row visible and scrollable.
     */
    fun minimumFavoritesHeightDp(
        compact: Boolean,
        bottomInsetDp: Float,
    ): Float = requiredFavoritesHeightDp(
        visibleCount = 1,
        compact = compact,
        bottomInsetDp = bottomInsetDp,
    )

    /**
     * Reserve used by the header's second selection pass: one full row when favorites
     * exist, otherwise the measured empty-favorites hint height (zero when no hint shows).
     */
    fun headerSelectionMinimumFavoritesHeightDp(
        visibleCount: Int,
        compact: Boolean,
        bottomInsetDp: Float,
        emptyHintHeightDp: Float,
    ): Float = if (visibleCount > 0) {
        minimumFavoritesHeightDp(compact, bottomInsetDp)
    } else {
        requiredFavoritesHeightDp(
            visibleCount = 0,
            compact = compact,
            bottomInsetDp = bottomInsetDp,
            emptyHintHeightDp = emptyHintHeightDp,
        )
    }

    /**
     * Height the favorites need from the existing compact/normal layout metrics so the
     * header policy can shrink the header before stealing favorite space.
     */
    fun requiredFavoritesHeightDp(
        visibleCount: Int,
        compact: Boolean,
        bottomInsetDp: Float,
        emptyHintHeightDp: Float = 0f,
    ): Float {
        val rows = visibleCount.coerceAtLeast(0)
        val inset = bottomInsetDp.coerceAtLeast(0f)
        if (rows == 0) {
            if (emptyHintHeightDp <= 0f) return 0f
            return if (compact) {
                TOP_GAP_DP + emptyHintHeightDp + inset
            } else {
                NORMAL_TOP_PADDING_DP + emptyHintHeightDp +
                    HomeMetrics.BOTTOM_GAP_DP + inset
            }
        }
        return if (compact) {
            TOP_GAP_DP + rows * ROW_HEIGHT_DP + inset
        } else {
            NORMAL_TOP_PADDING_DP + rows * HomeMetrics.ROW_HEIGHT_DP +
                HomeMetrics.BOTTOM_GAP_DP + inset
        }
    }
}
