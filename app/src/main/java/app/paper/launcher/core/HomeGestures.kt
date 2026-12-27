package app.paper.launcher.core

object HomeGestures {
    fun favoritesScrollEnabled(maxScrollPx: Int): Boolean =
        maxScrollPx in 1 until Int.MAX_VALUE

    fun isInEdgeZone(x: Float, width: Int, edgeZonePx: Float): Boolean =
        width > 0 && edgeZonePx > 0f && x >= width - edgeZonePx

    fun isSwipeUp(totalDy: Float, thresholdPx: Float): Boolean =
        thresholdPx > 0f && totalDy <= -thresholdPx
}
