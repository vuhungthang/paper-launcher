package app.paper.launcher.core

object HomeMetrics {
    const val SCREEN_WIDTH_DP = 412f
    const val SCREEN_HEIGHT_DP = 915.6f
    const val LEFT_MARGIN_DP = 36.6f
    const val ROW_HEIGHT_DP = 50.3f
    const val BOTTOM_GAP_DP = 28f
    const val REFERENCE_FAVORITES_TOP_DP = 561.6f

    /**
     * Top of the bottom-anchored favourites block. The root is edge-to-edge, so the
     * bottom system inset is counted exactly once here.
     */
    fun favoritesTopDp(screenHeightDp: Float, bottomInsetDp: Float, rows: Int): Float =
        screenHeightDp - bottomInsetDp - BOTTOM_GAP_DP - rows * ROW_HEIGHT_DP
}
