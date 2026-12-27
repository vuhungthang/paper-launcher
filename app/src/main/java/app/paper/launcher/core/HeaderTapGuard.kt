package app.paper.launcher.core

object HeaderTapGuard {
    const val TRANSITION_GUARD_MS = 350L

    fun allowTapNavigation(nowUptimeMs: Long, lastTapNavigationUptimeMs: Long?): Boolean {
        if (lastTapNavigationUptimeMs == null) return true
        val elapsed = nowUptimeMs - lastTapNavigationUptimeMs
        return elapsed < 0L || elapsed >= TRANSITION_GUARD_MS
    }
}
