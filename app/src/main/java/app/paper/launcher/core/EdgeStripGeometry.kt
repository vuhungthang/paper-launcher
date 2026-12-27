package app.paper.launcher.core

data class PixelRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    fun contains(x: Int, y: Int): Boolean = x >= left && x < right && y >= top && y < bottom
    fun contains(other: PixelRect): Boolean =
        other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom
}

object EdgeStripGeometry {
    fun touchRect(
        viewWidth: Int,
        viewHeight: Int,
        stripTopPx: Float,
        stripHeightPx: Float,
        edgeWidthPx: Float,
        endInsetPx: Float,
    ): PixelRect {
        val right = (viewWidth - endInsetPx).toInt().coerceIn(0, viewWidth)
        val left = (right - edgeWidthPx).toInt().coerceIn(0, right)
        val top = stripTopPx.toInt().coerceIn(0, viewHeight)
        val bottom = (stripTopPx + stripHeightPx).toInt().coerceIn(top, viewHeight)
        return PixelRect(left = left, top = top, right = right, bottom = bottom)
    }

    /**
     * We request the whole touch area as exclusion. Android's 200dp vertical cap on
     * gesture exclusion rects does not apply to home activity windows, so as the default
     * home app the full strip is protected from Back.
     */
    fun exclusionRect(touch: PixelRect): PixelRect = touch

    /**
     * Bottom slice a system 200dp vertical clamp would retain if it applies (for example
     * when Paper is launched while another app is the default home, or on an OEM build).
     */
    fun clampedExclusionRect(
        touch: PixelRect,
        maxHeightPx: Float,
    ): PixelRect {
        val cappedHeight = maxHeightPx.toInt().coerceAtLeast(0).coerceAtMost(touch.height)
        return PixelRect(
            left = touch.left,
            top = touch.bottom - cappedHeight,
            right = touch.right,
            bottom = touch.bottom,
        )
    }
}
