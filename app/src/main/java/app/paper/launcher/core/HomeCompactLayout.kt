package app.paper.launcher.core

data class HomeCompactPlan(
    val rowHeightDp: Float,
    val viewportHeightDp: Float,
    val topSlackDp: Float,
)

object HomeCompactLayout {
    const val ROW_HEIGHT_DP = 48f
    const val TOP_GAP_DP = 8f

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
}
