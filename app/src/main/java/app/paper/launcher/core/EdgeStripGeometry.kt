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
     * The system caps gesture exclusion to 200dp vertically per edge. We request the
     * bottom part of the touch area (aligned with its left/right/bottom edges), so the
     * exclusion rectangle is deterministic and always inside the strip's touch area.
     */
    fun exclusionRect(
        touch: PixelRect,
        exclusionHeightPx: Float,
    ): PixelRect {
        val cappedHeight = exclusionHeightPx.toInt().coerceAtLeast(0).coerceAtMost(touch.height)
        return PixelRect(
            left = touch.left,
            top = touch.bottom - cappedHeight,
            right = touch.right,
            bottom = touch.bottom,
        )
    }
}
