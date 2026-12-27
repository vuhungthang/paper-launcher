package app.paper.launcher.core

object HeaderTapGuard {
    const val TRANSITION_GUARD_MS = 350L

    /**
     * Tap times are uptimeMillis: touch taps pass the pointer-down uptimeMillis so a
     * delayed click callback cannot make a quick double tap look old; non-touch taps
     * (TalkBack/keyboard) pass the callback's SystemClock.uptimeMillis().
     */
    fun allowTapNavigation(tapUptimeMs: Long, lastTapNavigationUptimeMs: Long?): Boolean {
        if (lastTapNavigationUptimeMs == null) return true
        val elapsed = tapUptimeMs - lastTapNavigationUptimeMs
        return elapsed < 0L || elapsed >= TRANSITION_GUARD_MS
    }
}
