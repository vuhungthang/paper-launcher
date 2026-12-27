package app.paper.launcher

import app.paper.launcher.core.AppFreshnessPolicy
import app.paper.launcher.core.AppLoadRetryPolicy
import app.paper.launcher.core.AppRefreshPolicy
import app.paper.launcher.core.RefreshObservation
import app.paper.launcher.core.RefreshQueue
import app.paper.launcher.core.ResumeSignals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppRefreshPolicyTest {
    private val baseline = RefreshObservation(
        localeTag = "en-US",
        profileStates = listOf("s:0:q:false"),
        packageSequence = 12,
        packageTrackingAvailable = true,
    )

    private fun signals(
        locale: Boolean = false,
        profiles: Boolean = false,
        packages: Boolean? = false,
    ) = ResumeSignals(localeChanged = locale, profilesChanged = profiles, packagesChanged = packages)

    @Test
    fun unchangedObservationNeedsNoReload() {
        val diff = AppRefreshPolicy.diffObservation(baseline, baseline.copy())
        assertFalse(diff.localeChanged)
        assertFalse(diff.profilesChanged)
        assertEquals(false, diff.packagesChanged)
        assertFalse(diff.externalChange)
        assertFalse(
            AppRefreshPolicy.shouldRefreshOnResume(
                appsLoaded = true,
                refreshInFlight = false,
                dirty = false,
                signals = diff,
            ),
        )
        // Two resumes without changes: the second does zero full loads.
        assertFalse(
            AppRefreshPolicy.shouldRefreshOnResume(
                appsLoaded = true,
                refreshInFlight = false,
                dirty = false,
                signals = diff,
            ),
        )
    }

    @Test
    fun eventsThatChangeAppsOrProfilesRequestAReload() {
        // Runtime callbacks/broadcasts mark the queue dirty: install, removal,
        // update/rename, component add/remove, enable/disable, suspend/unsuspend.
        val runtimeEvents = listOf(
            "install",
            "removal",
            "update",
            "rename",
            "component add",
            "component remove",
            "enable",
            "disable",
            "suspend",
            "unsuspend",
        )
        val unchanged = AppRefreshPolicy.diffObservation(baseline, baseline.copy())
        for (event in runtimeEvents) {
            val queue = RefreshQueue()
            queue.request()
            assertTrue(
                event,
                AppRefreshPolicy.shouldRefreshOnResume(
                    appsLoaded = true,
                    refreshInFlight = false,
                    dirty = queue.hasPending(),
                    signals = unchanged,
                ),
            )
        }
        assertTrue(
            AppRefreshPolicy.shouldRefreshOnResume(
                appsLoaded = true,
                refreshInFlight = false,
                dirty = true,
                signals = signals(),
            ),
        )
        // Locale change missed while stopped.
        assertTrue(
            AppRefreshPolicy.diffObservation(
                baseline,
                baseline.copy(localeTag = "vi-VN"),
            ).let {
                AppRefreshPolicy.shouldRefreshOnResume(
                    appsLoaded = true,
                    refreshInFlight = false,
                    dirty = false,
                    signals = it,
                )
            },
        )
        // Profile add.
        assertTrue(
            AppRefreshPolicy.diffObservation(
                baseline,
                baseline.copy(profileStates = listOf("s:0:q:false", "s:10:q:false")),
            ).let {
                AppRefreshPolicy.shouldRefreshOnResume(
                    appsLoaded = true,
                    refreshInFlight = false,
                    dirty = false,
                    signals = it,
                )
            },
        )
        // Profile remove.
        assertTrue(
            AppRefreshPolicy.diffObservation(
                baseline.copy(profileStates = listOf("s:0:q:false", "s:10:q:false")),
                baseline,
            ).let {
                AppRefreshPolicy.shouldRefreshOnResume(
                    appsLoaded = true,
                    refreshInFlight = false,
                    dirty = false,
                    signals = it,
                )
            },
        )
        // Profile pause/resume (quiet mode change).
        assertTrue(
            AppRefreshPolicy.diffObservation(
                baseline,
                baseline.copy(profileStates = listOf("s:0:q:false", "s:10:q:true")),
            ).let {
                AppRefreshPolicy.shouldRefreshOnResume(
                    appsLoaded = true,
                    refreshInFlight = false,
                    dirty = false,
                    signals = it,
                )
            },
        )
        // Install/update/removal sequence advanced while stopped.
        assertTrue(
            AppRefreshPolicy.diffObservation(
                baseline,
                baseline.copy(packageSequence = 13),
            ).let {
                AppRefreshPolicy.shouldRefreshOnResume(
                    appsLoaded = true,
                    refreshInFlight = false,
                    dirty = false,
                    signals = it,
                )
            },
        )
    }

    @Test
    fun missedCallbackTrackingGapForcesSafeReload() {
        val unavailable = baseline.copy(packageTrackingAvailable = false, packageSequence = null)
        val diff = AppRefreshPolicy.diffObservation(baseline, unavailable)
        assertNull(diff.packagesChanged)
        assertTrue(diff.externalChange)
        assertTrue(
            AppRefreshPolicy.shouldRefreshOnResume(
                appsLoaded = true,
                refreshInFlight = false,
                dirty = false,
                signals = diff,
            ),
        )
        val profileUnavailable = baseline.copy(profileStates = null)
        val profileDiff = AppRefreshPolicy.diffObservation(baseline, profileUnavailable)
        assertTrue(profileDiff.profilesChanged)
        assertTrue(profileDiff.externalChange)
    }

    @Test
    fun initialLoadAndFirstResumeDoNotDuplicateLoads() {
        assertFalse(
            AppRefreshPolicy.shouldRefreshOnResume(
                appsLoaded = false,
                refreshInFlight = true,
                dirty = false,
                signals = signals(locale = false, profiles = false, packages = false),
            ),
        )
        // If the initial load failed and nothing is in flight, resume retries.
        assertTrue(
            AppRefreshPolicy.shouldRefreshOnResume(
                appsLoaded = false,
                refreshInFlight = false,
                dirty = false,
                signals = signals(),
            ),
        )
    }

    @Test
    fun eventsDuringAnInFlightLoadAreNotDropped() {
        assertFalse(
            AppRefreshPolicy.shouldRefreshOnResume(
                appsLoaded = true,
                refreshInFlight = true,
                dirty = true,
                signals = signals(),
            ),
        )
        assertTrue(
            AppRefreshPolicy.shouldRefreshOnResume(
                appsLoaded = true,
                refreshInFlight = true,
                dirty = false,
                signals = signals(packages = true),
            ),
        )

        val queue = RefreshQueue()
        queue.request()
        assertTrue(queue.hasPending())
        val first = queue.begin()
        assertEquals(1L, first)
        assertTrue(queue.inFlight)

        // An install/removal callback arrives while the load is running.
        queue.request()
        assertTrue(queue.complete(first!!))
        assertTrue(queue.inFlight.not())
        assertTrue(queue.hasPending())

        val second = queue.begin()
        assertEquals(2L, second)
        assertFalse(queue.complete(second!!))
        assertFalse(queue.hasPending())
        assertFalse(queue.inFlight)
        // A later event starts a fresh load.
        queue.request()
        val third = queue.begin()
        assertEquals(3L, third)
    }

    @Test
    fun sequenceResetAfterRebootIsTreatedAsChangedNotClean() {
        val beforeReboot = baseline.copy(packageSequence = 50)
        val afterReboot = baseline.copy(packageSequence = 5)
        val diff = AppRefreshPolicy.diffObservation(beforeReboot, afterReboot)
        assertEquals(true, diff.packagesChanged)
        assertTrue(diff.externalChange)
        assertTrue(
            AppRefreshPolicy.shouldRefreshOnResume(
                appsLoaded = true,
                refreshInFlight = false,
                dirty = false,
                signals = diff,
            ),
        )
    }

    @Test
    fun requestsArrivingDuringDebounceAreCoalescedIntoOneLoad() {
        val queue = RefreshQueue()
        queue.request()
        queue.request()
        queue.request()
        val ticket = queue.begin()
        assertEquals(3L, ticket)
        assertFalse(queue.complete(ticket!!))
        assertFalse(queue.hasPending())
    }
}

class AppLoadRetryPolicyTest {
    @Test
    fun retriesAReasonableNumberOfTimesWithDelayOnlyWhileResumed() {
        assertEquals(3, AppLoadRetryPolicy.MAX_ATTEMPTS)
        assertTrue(AppLoadRetryPolicy.shouldRetryAfterFailure(failedAttempts = 1, activityResumed = true))
        assertTrue(AppLoadRetryPolicy.shouldRetryAfterFailure(failedAttempts = 2, activityResumed = true))
        assertFalse(AppLoadRetryPolicy.shouldRetryAfterFailure(failedAttempts = 3, activityResumed = true))
        assertFalse(AppLoadRetryPolicy.shouldRetryAfterFailure(failedAttempts = 1, activityResumed = false))
        assertEquals(250L, AppLoadRetryPolicy.retryDelayMs(1))
        assertEquals(500L, AppLoadRetryPolicy.retryDelayMs(2))
    }

    @Test
    fun failedLoadKeepsRequestPendingWithoutCompletingOrDroppingOldRows() {
        val queue = RefreshQueue()
        queue.request()
        val ticket = queue.begin()!!
        assertTrue(queue.inFlight)
        // Failure releases the in-flight slot but leaves the ticket pending.
        queue.release(ticket)
        assertFalse(queue.inFlight)
        assertTrue(queue.hasPending())
        val retryTicket = queue.begin()
        assertEquals(ticket, retryTicket)
        assertFalse(queue.hasRequestsAfter(ticket))
        assertFalse(queue.complete(retryTicket!!))
        assertFalse(queue.hasPending())
        assertFalse(queue.inFlight)
        queue.request()
        assertTrue(queue.hasRequestsAfter(ticket))
        assertTrue(queue.hasPending())
        val waitingTicket = queue.begin()
        assertEquals(2L, waitingTicket)
        assertFalse(queue.complete(waitingTicket!!))
        assertFalse(queue.hasPending())
        assertFalse(queue.inFlight)
    }

    @Test
    fun slowRetryStaysFrequentThenContinuesEveryMinuteWhileUnloadedAndResumed() {
        assertEquals(5_000L, AppLoadRetryPolicy.SLOW_RETRY_DELAY_MS)
        assertEquals(12, AppLoadRetryPolicy.MAX_SLOW_RETRIES)
        assertEquals(60_000L, AppLoadRetryPolicy.CONTINUOUS_RETRY_DELAY_MS)
        assertTrue(AppLoadRetryPolicy.shouldSlowRetryWhileUnloaded(true, false, 0))
        assertTrue(AppLoadRetryPolicy.shouldSlowRetryWhileUnloaded(true, false, 11))
        assertTrue(AppLoadRetryPolicy.shouldSlowRetryWhileUnloaded(true, false, 12))
        assertTrue(AppLoadRetryPolicy.shouldSlowRetryWhileUnloaded(true, false, 100))
        assertFalse(AppLoadRetryPolicy.shouldSlowRetryWhileUnloaded(false, false, 12))
        assertFalse(AppLoadRetryPolicy.shouldSlowRetryWhileUnloaded(true, true, 0))
        assertFalse(AppLoadRetryPolicy.shouldSlowRetryWhileUnloaded(true, true, 12))
        assertEquals(5_000L, AppLoadRetryPolicy.slowRetryDelayMs(0))
        assertEquals(5_000L, AppLoadRetryPolicy.slowRetryDelayMs(11))
        assertEquals(60_000L, AppLoadRetryPolicy.slowRetryDelayMs(12))
        assertEquals(60_000L, AppLoadRetryPolicy.slowRetryDelayMs(100))
    }
}

class AppFreshnessPolicyTest {
    private fun observation(profiles: List<String>) = RefreshObservation(
        localeTag = "en-US",
        profileStates = profiles,
        packageSequence = 12,
        packageTrackingAvailable = true,
    )

    @Test
    fun missedWorkProfileUpdateSchedulesSettledFullCheckEveryResume() {
        val withWorkProfile = observation(listOf("s:0:q:false", "s:10:q:false"))
        assertTrue(AppFreshnessPolicy.hasOtherProfiles(withWorkProfile))
        assertFalse(AppFreshnessPolicy.hasOtherProfiles(observation(listOf("s:0:q:false"))))
        assertFalse(AppFreshnessPolicy.hasOtherProfiles(null))

        // Even with a recent full check, another profile means check every resume.
        assertTrue(
            AppFreshnessPolicy.shouldScheduleSettledFullCheck(
                activityResumed = true,
                changedPackagesReportedNoChange = true,
                hasOtherProfiles = true,
                nowElapsedRealtimeMs = 1_001L,
                lastFullCheckElapsedRealtimeMs = 1_000L,
            ),
        )
        assertTrue(
            AppFreshnessPolicy.shouldRunSettledFullCheck(
                hasOtherProfiles = true,
                nowElapsedRealtimeMs = 1_001L,
                lastFullCheckElapsedRealtimeMs = 1_000L,
            ),
        )
        // The settled check is cancelled on pause; changed sequence reloads immediately.
        assertFalse(
            AppFreshnessPolicy.shouldScheduleSettledFullCheck(
                activityResumed = false,
                changedPackagesReportedNoChange = true,
                hasOtherProfiles = true,
                nowElapsedRealtimeMs = 1_001L,
                lastFullCheckElapsedRealtimeMs = 1_000L,
            ),
        )
        assertFalse(
            AppFreshnessPolicy.shouldScheduleSettledFullCheck(
                activityResumed = true,
                changedPackagesReportedNoChange = false,
                hasOtherProfiles = true,
                nowElapsedRealtimeMs = 1_001L,
                lastFullCheckElapsedRealtimeMs = 1_000L,
            ),
        )
    }

    @Test
    fun missedSuspendAndUnsuspendSingleProfileChecksAtMostEveryTenMinutes() {
        val last = 1_000L
        assertFalse(
            AppFreshnessPolicy.shouldScheduleSettledFullCheck(
                activityResumed = true,
                changedPackagesReportedNoChange = true,
                hasOtherProfiles = false,
                nowElapsedRealtimeMs = last + AppFreshnessPolicy.SINGLE_PROFILE_INTERVAL_MS - 1L,
                lastFullCheckElapsedRealtimeMs = last,
            ),
        )
        assertTrue(
            AppFreshnessPolicy.shouldScheduleSettledFullCheck(
                activityResumed = true,
                changedPackagesReportedNoChange = true,
                hasOtherProfiles = false,
                nowElapsedRealtimeMs = last + AppFreshnessPolicy.SINGLE_PROFILE_INTERVAL_MS,
                lastFullCheckElapsedRealtimeMs = last,
            ),
        )
        // If a full load ran during the 1.5 s settle window, the single-profile interval wins.
        assertFalse(
            AppFreshnessPolicy.shouldRunSettledFullCheck(
                hasOtherProfiles = false,
                nowElapsedRealtimeMs = last + 1_500L,
                lastFullCheckElapsedRealtimeMs = last + 1_200L,
            ),
        )
        assertTrue(
            AppFreshnessPolicy.shouldRunSettledFullCheck(
                hasOtherProfiles = false,
                nowElapsedRealtimeMs = last + AppFreshnessPolicy.SINGLE_PROFILE_INTERVAL_MS,
                lastFullCheckElapsedRealtimeMs = last,
            ),
        )
        assertEquals(1_500L, AppFreshnessPolicy.SETTLED_DELAY_MS)
        assertEquals(600_000L, AppFreshnessPolicy.SINGLE_PROFILE_INTERVAL_MS)
    }

    @Test
    fun processDeathHasNoFullCheckBaselineAndSchedulesFirstSettledCheck() {
        assertTrue(
            AppFreshnessPolicy.shouldScheduleSettledFullCheck(
                activityResumed = true,
                changedPackagesReportedNoChange = true,
                hasOtherProfiles = false,
                nowElapsedRealtimeMs = 10_000L,
                lastFullCheckElapsedRealtimeMs = null,
            ),
        )
        assertTrue(
            AppFreshnessPolicy.shouldRunSettledFullCheck(
                hasOtherProfiles = false,
                nowElapsedRealtimeMs = 10_000L,
                lastFullCheckElapsedRealtimeMs = null,
            ),
        )
        // Negative elapsed (defensive clock reset) schedules rather than skipping.
        assertTrue(
            AppFreshnessPolicy.shouldScheduleSettledFullCheck(
                activityResumed = true,
                changedPackagesReportedNoChange = true,
                hasOtherProfiles = false,
                nowElapsedRealtimeMs = 500L,
                lastFullCheckElapsedRealtimeMs = 1_000L,
            ),
        )
    }
}
