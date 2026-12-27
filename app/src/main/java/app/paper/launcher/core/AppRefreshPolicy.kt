package app.paper.launcher.core

data class RefreshObservation(
    val localeTag: String,
    val profileStates: List<String>?,
    val packageSequence: Int?,
    val packageTrackingAvailable: Boolean,
)

data class ResumeSignals(
    val localeChanged: Boolean,
    val profilesChanged: Boolean,
    val packagesChanged: Boolean?,
) {
    val externalChange: Boolean
        get() = localeChanged || profilesChanged || packagesChanged != false
}

object AppRefreshPolicy {
    const val RETRY_DEBOUNCE_MS = 60L

    fun diffObservation(
        previous: RefreshObservation?,
        current: RefreshObservation?,
    ): ResumeSignals {
        if (previous == null || current == null) {
            return ResumeSignals(localeChanged = true, profilesChanged = true, packagesChanged = null)
        }
        val localeChanged = previous.localeTag != current.localeTag
        val previousProfiles = previous.profileStates
        val currentProfiles = current.profileStates
        val profilesChanged = previousProfiles == null || currentProfiles == null ||
            previousProfiles != currentProfiles
        val packagesChanged: Boolean? = when {
            !previous.packageTrackingAvailable || !current.packageTrackingAvailable -> null
            previous.packageSequence == null || current.packageSequence == null -> null
            previous.packageSequence != current.packageSequence -> true
            else -> false
        }
        return ResumeSignals(
            localeChanged = localeChanged,
            profilesChanged = profilesChanged,
            packagesChanged = packagesChanged,
        )
    }

    fun shouldRefreshOnResume(
        appsLoaded: Boolean,
        refreshInFlight: Boolean,
        dirty: Boolean,
        signals: ResumeSignals,
    ): Boolean {
        if (!appsLoaded) return !refreshInFlight
        if (refreshInFlight) return signals.externalChange
        if (dirty) return true
        return signals.externalChange
    }
}

class RefreshQueue {
    var inFlight: Boolean = false
        private set
    private var requests: Long = 0L
    private var completed: Long = 0L

    fun request() {
        requests++
    }

    fun hasPending(): Boolean = requests > completed

    fun hasRequestsAfter(ticket: Long): Boolean = requests > ticket

    fun begin(): Long? {
        if (inFlight) return null
        inFlight = true
        return requests
    }

    fun complete(ticket: Long): Boolean {
        inFlight = false
        if (ticket > completed) completed = ticket
        return requests > ticket
    }

    /**
     * Ends an attempt that could not complete without advancing [completed], leaving the
     * request pending so a resume/event can retry it later.
     */
    fun release(ticket: Long) {
        inFlight = false
    }
}

object AppLoadRetryPolicy {
    const val MAX_ATTEMPTS = 3
    const val RETRY_DELAY_MS = 250L
    const val SLOW_RETRY_DELAY_MS = 5_000L
    const val MAX_SLOW_RETRIES = 12
    const val CONTINUOUS_RETRY_DELAY_MS = 60_000L

    fun retryDelayMs(failedAttempts: Int): Long =
        RETRY_DELAY_MS * failedAttempts.coerceAtLeast(1)

    fun shouldRetryAfterFailure(failedAttempts: Int, activityResumed: Boolean): Boolean =
        activityResumed && failedAttempts in 1 until MAX_ATTEMPTS

    fun slowRetryDelayMs(completedSlowRetries: Int): Long =
        if (completedSlowRetries < MAX_SLOW_RETRIES) {
            SLOW_RETRY_DELAY_MS
        } else {
            CONTINUOUS_RETRY_DELAY_MS
        }

    fun shouldSlowRetryWhileUnloaded(
        activityResumed: Boolean,
        appsLoaded: Boolean,
        slowRetries: Int,
    ): Boolean = activityResumed && !appsLoaded && slowRetries >= 0
}

object AppFreshnessPolicy {
    const val SETTLED_DELAY_MS = 1500L
    const val SINGLE_PROFILE_INTERVAL_MS = 10 * 60 * 1000L

    fun hasOtherProfiles(observation: RefreshObservation?): Boolean =
        (observation?.profileStates?.size ?: 0) > 1

    fun shouldScheduleSettledFullCheck(
        activityResumed: Boolean,
        changedPackagesReportedNoChange: Boolean,
        hasOtherProfiles: Boolean,
        nowElapsedRealtimeMs: Long,
        lastFullCheckElapsedRealtimeMs: Long?,
    ): Boolean {
        if (!activityResumed || !changedPackagesReportedNoChange) return false
        if (hasOtherProfiles) return true
        return intervalElapsed(nowElapsedRealtimeMs, lastFullCheckElapsedRealtimeMs)
    }

    fun shouldRunSettledFullCheck(
        hasOtherProfiles: Boolean,
        nowElapsedRealtimeMs: Long,
        lastFullCheckElapsedRealtimeMs: Long?,
    ): Boolean {
        if (hasOtherProfiles) return true
        return intervalElapsed(nowElapsedRealtimeMs, lastFullCheckElapsedRealtimeMs)
    }

    private fun intervalElapsed(nowMs: Long, lastMs: Long?): Boolean {
        if (lastMs == null) return true
        val elapsed = nowMs - lastMs
        return elapsed < 0L || elapsed >= SINGLE_PROFILE_INTERVAL_MS
    }
}
