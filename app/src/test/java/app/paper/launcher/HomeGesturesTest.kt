package app.paper.launcher

import app.paper.launcher.core.HomeGestures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGesturesTest {
    @Test
    fun homeHeaderTapOpensAllAppsAndLongPressOpensOptions() {
        assertEquals(HomeGestures.HeaderAction.OPEN_ALL_APPS, HomeGestures.headerAction(longPress = false))
        assertEquals(HomeGestures.HeaderAction.OPEN_OPTIONS, HomeGestures.headerAction(longPress = true))
        // The right-edge alphabet zone stays first: a touch there is not a header press.
        assertTrue(HomeGestures.isInEdgeZone(960f, width = 1000, edgeZonePx = 100f))
        assertFalse(HomeGestures.isInEdgeZone(899f, width = 1000, edgeZonePx = 100f))
    }

    @Test
    fun headerTapRequiresCleanSingleFingerReleaseInsideBounds() {
        assertTrue(
            HomeGestures.headerTapReleaseAllowed(
                longPressFired = false,
                consumed = false,
                movedBeyondSlop = false,
                inBounds = true,
                otherPointerPressed = false,
            ),
        )
        // Second finger went down.
        assertFalse(
            HomeGestures.headerTapReleaseAllowed(
                longPressFired = false,
                consumed = false,
                movedBeyondSlop = false,
                inBounds = true,
                otherPointerPressed = true,
            ),
        )
        // Release itself moved beyond the touch slop / outside bounds / consumed.
        assertFalse(
            HomeGestures.headerTapReleaseAllowed(
                longPressFired = false,
                consumed = false,
                movedBeyondSlop = true,
                inBounds = true,
                otherPointerPressed = false,
            ),
        )
        assertFalse(
            HomeGestures.headerTapReleaseAllowed(
                longPressFired = false,
                consumed = false,
                movedBeyondSlop = false,
                inBounds = false,
                otherPointerPressed = false,
            ),
        )
        assertFalse(
            HomeGestures.headerTapReleaseAllowed(
                longPressFired = false,
                consumed = true,
                movedBeyondSlop = false,
                inBounds = true,
                otherPointerPressed = false,
            ),
        )
        assertFalse(
            HomeGestures.headerTapReleaseAllowed(
                longPressFired = true,
                consumed = false,
                movedBeyondSlop = false,
                inBounds = true,
                otherPointerPressed = false,
            ),
        )
        // Bounds are checked against the current (possibly grown) header size.
        assertFalse(HomeGestures.pointInBounds(520f, 300f, width = 400, height = 400))
        assertTrue(HomeGestures.pointInBounds(520f, 300f, width = 600, height = 600))
        assertFalse(HomeGestures.pointInBounds(600f, 300f, width = 600, height = 600))
    }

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
        // RTL uses the physical left edge and the real end inset for the same guard.
        assertTrue(
            HomeGestures.isInEdgeZone(
                x = 110f,
                width = 1000,
                edgeZonePx = 100f,
                endInsetPx = 20f,
                rtl = true,
            ),
        )
        assertFalse(
            HomeGestures.isInEdgeZone(
                x = 130f,
                width = 1000,
                edgeZonePx = 100f,
                endInsetPx = 20f,
                rtl = true,
            ),
        )
        assertFalse(
            HomeGestures.isInEdgeZone(
                x = 950f,
                width = 1000,
                edgeZonePx = 100f,
                endInsetPx = 20f,
                rtl = true,
            ),
        )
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

    @Test
    fun favoritesPaddingKeepsNormalLayoutAndReservesInsetWhenOverflowing() {
        val fitting = HomeGestures.favoritesPadding(
            scrollEnabled = false,
            bottomInsetDp = 24f,
            bottomGapDp = 28f,
        )
        assertEquals(0f, fitting.outerTopDp)
        assertEquals(0f, fitting.outerBottomDp)
        assertEquals(52f, fitting.innerBottomDp)

        val overflow = HomeGestures.favoritesPadding(
            scrollEnabled = true,
            bottomInsetDp = 24f,
            bottomGapDp = 28f,
        )
        assertEquals(HomeGestures.OVERFLOW_TOP_GAP_DP, overflow.outerTopDp)
        assertEquals(24f, overflow.outerBottomDp)
        assertEquals(28f, overflow.innerBottomDp)
    }
}
