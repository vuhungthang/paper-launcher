package app.paper.launcher

import app.paper.launcher.core.OverlayInsets
import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayInsetsTest {
    @Test
    fun keyboardVisibleReplacesNavigationBarBottomInset() {
        assertEquals(0f, OverlayInsets.bottomInsetDp(imeBottomDp = 320f, navigationBarsInsetDp = 24f), 0.001f)
        assertEquals(0f, OverlayInsets.bottomInsetDp(imeBottomDp = 0.5f, navigationBarsInsetDp = 48f), 0.001f)
    }

    @Test
    fun keyboardHiddenKeepsNavigationBarInsetAndClampsNegative() {
        assertEquals(24f, OverlayInsets.bottomInsetDp(imeBottomDp = 0f, navigationBarsInsetDp = 24f), 0.001f)
        assertEquals(0f, OverlayInsets.bottomInsetDp(imeBottomDp = 0f, navigationBarsInsetDp = -8f), 0.001f)
    }
}
