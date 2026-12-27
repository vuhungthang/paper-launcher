package app.paper.launcher.core

object OverlayInsets {
    fun bottomInsetDp(imeBottomDp: Float, navigationBarsInsetDp: Float): Float =
        if (imeBottomDp > 0f) 0f else navigationBarsInsetDp.coerceAtLeast(0f)
}
