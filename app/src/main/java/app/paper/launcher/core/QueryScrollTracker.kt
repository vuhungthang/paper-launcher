package app.paper.launcher.core

/**
 * Decides when a search list must scroll back to the top so the best
 * match is visible after a query change.
 *
 * A scroll is owed when the query changed since the last completed
 * scroll, or when results were absent in between (no matches or still
 * loading) and then (re)appear — including when the query returns to a
 * value that was scrolled to before, such as clearing back to empty
 * after a no-results query. [shouldScroll] does not consume the debt;
 * call [markScrolled] only after the scroll actually happened, so a
 * cancelled scroll is retried on the next evaluation.
 */
class QueryScrollTracker(initialQuery: String) {
    private var previousQuery: String = initialQuery
    private var scrollPending: Boolean = false

    fun shouldScroll(query: String, hasResults: Boolean): Boolean {
        if (query != previousQuery) {
            previousQuery = query
            scrollPending = true
        }
        if (!hasResults) {
            scrollPending = true
            return false
        }
        return scrollPending
    }

    fun markScrolled() {
        scrollPending = false
    }
}
