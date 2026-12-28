package app.paper.launcher

import app.paper.launcher.core.QueryScrollTracker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueryScrollTrackerTest {
    private fun scroll(tracker: QueryScrollTracker, query: String, hasResults: Boolean): Boolean {
        val should = tracker.shouldScroll(query, hasResults)
        if (should) tracker.markScrolled()
        return should
    }

    @Test
    fun initialQueryDoesNotScroll() {
        val tracker = QueryScrollTracker("")
        assertFalse(scroll(tracker, "", hasResults = true))
    }

    @Test
    fun typingFromBottomScrollsOncePerQuery() {
        val tracker = QueryScrollTracker("")
        assertTrue(scroll(tracker, "x", hasResults = true))
        assertFalse(scroll(tracker, "x", hasResults = true))
    }

    @Test
    fun quickTypingAndCancelledScrollAreRetried() {
        val tracker = QueryScrollTracker("")
        // First scroll attempt is cancelled before it completes.
        assertTrue(tracker.shouldScroll("x", hasResults = true))
        // The next keystroke still owes a scroll.
        assertTrue(scroll(tracker, "xy", hasResults = true))
        assertFalse(scroll(tracker, "xy", hasResults = true))
        // Same query re-evaluated (e.g. sections changed) after a
        // cancelled scroll still owes one.
        val cancelled = QueryScrollTracker("")
        assertTrue(cancelled.shouldScroll("x", hasResults = true))
        assertTrue(cancelled.shouldScroll("x", hasResults = true))
    }

    @Test
    fun deletingAndClearingScrollToTop() {
        val tracker = QueryScrollTracker("")
        assertTrue(scroll(tracker, "fire", hasResults = true))
        assertTrue(scroll(tracker, "fir", hasResults = true))
        assertTrue(scroll(tracker, "", hasResults = true))
        assertFalse(scroll(tracker, "", hasResults = true))
    }

    @Test
    fun noResultsToEmptyScrollsEvenWhenEmptyWasScrolledBefore() {
        val tracker = QueryScrollTracker("")
        assertFalse(scroll(tracker, "zzz", hasResults = false))
        assertFalse(scroll(tracker, "zzz", hasResults = false))
        // Back to the initial empty query: owed because results were
        // absent in between, even though "" needed no scroll at entry.
        assertTrue(scroll(tracker, "", hasResults = true))
        assertFalse(scroll(tracker, "", hasResults = true))
    }

    @Test
    fun noResultsToMatchScrolls() {
        val tracker = QueryScrollTracker("")
        assertFalse(scroll(tracker, "zzz", hasResults = false))
        assertTrue(scroll(tracker, "z", hasResults = true))
    }

    @Test
    fun resultsArrivingForUnchangedQueryScroll() {
        val tracker = QueryScrollTracker("")
        assertFalse(scroll(tracker, "x", hasResults = false))
        assertTrue(scroll(tracker, "x", hasResults = true))
        assertFalse(scroll(tracker, "x", hasResults = true))
    }

    @Test
    fun unchangedQueryReloadDoesNotScroll() {
        val tracker = QueryScrollTracker("x")
        assertFalse(scroll(tracker, "x", hasResults = true))
        assertTrue(scroll(tracker, "xy", hasResults = true))
        // A reload with the same query keeps the user's position.
        assertFalse(scroll(tracker, "xy", hasResults = true))
    }
}
