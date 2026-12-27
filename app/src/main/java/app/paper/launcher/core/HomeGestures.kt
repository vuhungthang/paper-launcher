package app.paper.launcher.core

data class HomeFavoritesPadding(
    val outerTopDp: Float,
    val outerBottomDp: Float,
    val innerBottomDp: Float,
)

object HomeGestures {
    const val OVERFLOW_TOP_GAP_DP = 8f

    enum class HeaderAction {
        OPEN_ALL_APPS,
        OPEN_OPTIONS,
    }

    fun headerAction(longPress: Boolean): HeaderAction =
        if (longPress) HeaderAction.OPEN_OPTIONS else HeaderAction.OPEN_ALL_APPS

    fun headerTapReleaseAllowed(
        longPressFired: Boolean,
        consumed: Boolean,
        movedBeyondSlop: Boolean,
        inBounds: Boolean,
        otherPointerPressed: Boolean,
    ): Boolean = !longPressFired &&
        !consumed &&
        !movedBeyondSlop &&
        inBounds &&
        !otherPointerPressed

    fun pointInBounds(
        x: Float,
        y: Float,
        width: Int,
        height: Int,
    ): Boolean = width > 0 &&
        height > 0 &&
        x >= 0f &&
        x < width.toFloat() &&
        y >= 0f &&
        y < height.toFloat()

    fun favoritesScrollEnabled(maxScrollPx: Int): Boolean =
        maxScrollPx in 1 until Int.MAX_VALUE

    fun favoritesPadding(
        scrollEnabled: Boolean,
        bottomInsetDp: Float,
        bottomGapDp: Float,
    ): HomeFavoritesPadding = if (scrollEnabled) {
        HomeFavoritesPadding(
            outerTopDp = OVERFLOW_TOP_GAP_DP,
            outerBottomDp = bottomInsetDp,
            innerBottomDp = bottomGapDp,
        )
    } else {
        HomeFavoritesPadding(
            outerTopDp = 0f,
            outerBottomDp = 0f,
            innerBottomDp = bottomInsetDp + bottomGapDp,
        )
    }

    fun isInEdgeZone(
        x: Float,
        width: Int,
        edgeZonePx: Float,
        endInsetPx: Float = 0f,
        rtl: Boolean = false,
    ): Boolean = EdgeStripGeometry.edgeZoneContains(
        x = x,
        viewWidth = width,
        edgeZonePx = edgeZonePx,
        endInsetPx = endInsetPx,
        rtl = rtl,
    )

    fun isSwipeUp(totalDy: Float, thresholdPx: Float): Boolean =
        thresholdPx > 0f && totalDy <= -thresholdPx

    fun movedBeyondSlop(
        startX: Float,
        startY: Float,
        x: Float,
        y: Float,
        touchSlopPx: Float,
    ): Boolean {
        if (touchSlopPx <= 0f) return false
        val dx = x - startX
        val dy = y - startY
        return dx * dx + dy * dy > touchSlopPx * touchSlopPx
    }
}
