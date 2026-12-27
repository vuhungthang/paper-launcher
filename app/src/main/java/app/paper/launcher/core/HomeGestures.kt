package app.paper.launcher.core

object HomeGestures {
    fun favoritesScrollEnabled(maxScrollPx: Int): Boolean =
        maxScrollPx in 1 until Int.MAX_VALUE

    fun isInEdgeZone(x: Float, width: Int, edgeZonePx: Float): Boolean =
        width > 0 && edgeZonePx > 0f && x >= width - edgeZonePx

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
