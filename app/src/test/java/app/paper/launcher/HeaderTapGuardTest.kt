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
}
