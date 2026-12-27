package app.paper.launcher.core

data class HomeCompactPlan(
    val rowHeightDp: Float,
    val viewportHeightDp: Float,
    val topSlackDp: Float,
    val overflow: Boolean,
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
        val usable = (available - bottom - TOP_GAP_DP).coerceAtLeast(0f)
        val maxRows = (usable / ROW_HEIGHT_DP).toInt()
        val rows = minOf(visibleCount.coerceAtLeast(0), maxRows)
        val viewport = rows * ROW_HEIGHT_DP
        return HomeCompactPlan(
            rowHeightDp = ROW_HEIGHT_DP,
            viewportHeightDp = viewport,
            topSlackDp = (available - bottom - viewport).coerceAtLeast(0f),
            overflow = visibleCount > maxRows,
        )
    }
}
