package app.paper.launcher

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
