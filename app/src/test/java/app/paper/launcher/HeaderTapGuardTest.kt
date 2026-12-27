package app.paper.launcher

import app.paper.launcher.core.HeaderTapGuard
import app.paper.launcher.core.Motion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeaderTapGuardTest {
    @Test
    fun allowsFirstTapAndTapsAfterTheTransitionGuard() {
        assertTrue(HeaderTapGuard.TRANSITION_GUARD_MS >= Motion.DURATION_MS.toLong())
        assertTrue(HeaderTapGuard.allowTapNavigation(1_000L, null))
        assertTrue(
            HeaderTapGuard.allowTapNavigation(
                1_000L + HeaderTapGuard.TRANSITION_GUARD_MS,
                1_000L,
            ),
        )
        assertTrue(HeaderTapGuard.allowTapNavigation(9_000L, 1_000L))
    }

    @Test
    fun blocksFastRepeatedHeaderTapsInEitherDirection() {
        val last = 1_000L
        assertFalse(HeaderTapGuard.allowTapNavigation(last, last))
        assertFalse(HeaderTapGuard.allowTapNavigation(last + 1L, last))
        assertFalse(HeaderTapGuard.allowTapNavigation(last + 349L, last))
        assertTrue(HeaderTapGuard.allowTapNavigation(last + 350L, last))
        // Monotonic uptime should not move backward; a negative delta is allowed conservatively.
        assertTrue(HeaderTapGuard.allowTapNavigation(999L, last))
    }

    @Test
    fun lateDeliveredSecondTapIsJudgedByItsTouchDownTime() {
        val firstDown = 1_000L
        val secondDown = firstDown + 250L
        // The main thread was busy with the first transition, so the second callback
        // runs >350 ms after the first callback, but its finger went down only 250 ms later.
        val secondCallbackUptime = firstDown + 1_000L
        assertTrue(secondCallbackUptime - firstDown >= HeaderTapGuard.TRANSITION_GUARD_MS)
        assertFalse(HeaderTapGuard.allowTapNavigation(secondDown, firstDown))
        // A deliberately timed second finger-down after the guard works even if delivered late.
        assertTrue(
            HeaderTapGuard.allowTapNavigation(
                firstDown + HeaderTapGuard.TRANSITION_GUARD_MS,
                firstDown,
            ),
        )
    }

    @Test
    fun nonTouchTapUsesCallbackTimeAndNeverWaitsLongerThanBefore() {
        val last = 1_000L
        assertFalse(HeaderTapGuard.allowTapNavigation(1_349L, last))
        assertTrue(HeaderTapGuard.allowTapNavigation(1_350L, last))
        // A delayed touch callback timestamp is never stored as the navigation time;
        // a non-touch tap at the current callback time is allowed after the same 350 ms.
        assertTrue(HeaderTapGuard.allowTapNavigation(1_400L, last))
    }
}
