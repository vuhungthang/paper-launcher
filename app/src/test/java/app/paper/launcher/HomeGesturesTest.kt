package app.paper.launcher

import app.paper.launcher.core.HomeGestures
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGesturesTest {
    @Test
    fun favoritesScrollOnlyEnabledWhenContentOverflowIsKnown() {
        assertFalse(HomeGestures.favoritesScrollEnabled(0))
        assertFalse(HomeGestures.favoritesScrollEnabled(Int.MAX_VALUE))
        assertTrue(HomeGestures.favoritesScrollEnabled(1))
        assertTrue(HomeGestures.favoritesScrollEnabled(480))
    }

    @Test
    fun swipeDetectorIgnoresEdgeZoneAndRequiresUpwardThreshold() {
        assertTrue(HomeGestures.isInEdgeZone(960f, width = 1000, edgeZonePx = 100f))
        assertFalse(HomeGestures.isInEdgeZone(899f, width = 1000, edgeZonePx = 100f))
        assertTrue(HomeGestures.isSwipeUp(-46f, thresholdPx = 46f))
        assertTrue(HomeGestures.isSwipeUp(-100f, thresholdPx = 46f))
        assertFalse(HomeGestures.isSwipeUp(-45f, thresholdPx = 46f))
        assertFalse(HomeGestures.isSwipeUp(46f, thresholdPx = 46f))
    }

    @Test
    fun longPressMovementCancelsInAnyDirectionBeyondSlop() {
        assertFalse(HomeGestures.movedBeyondSlop(300f, 800f, 340f, 800f, 48f))
        assertTrue(HomeGestures.movedBeyondSlop(300f, 800f, 400f, 800f, 48f))
        assertTrue(HomeGestures.movedBeyondSlop(300f, 800f, 300f, 730f, 48f))
        assertFalse(HomeGestures.movedBeyondSlop(300f, 800f, 300f, 800f, 48f))
    }
}
