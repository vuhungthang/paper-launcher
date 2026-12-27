package app.paper.launcher.core

import app.paper.launcher.model.AppKey

data class MissingDecision(
    val confirmedRemoved: Set<AppKey>,
    val pendingRemoval: Set<AppKey>,
    val nextCheckAtMs: Long?,
)

/**
 * Decides when a missing favorite is really gone.
 *
 * A favorite is deleted immediately when a full-removal broadcast named its package.
 * Otherwise it must be observed missing across the grace period (a second successful
 * reconcile at or after the deadline), so a transient failure, empty query or an update
 * window never deletes the saved entry. Present favorites reset the timer.
 */
class MissingFavoritesPolicy(private val graceMs: Long) {
    private val missingSince = HashMap<AppKey, Long>()

    fun evaluate(
        missingKeys: Set<AppKey>,
        confirmedRemovedPackages: Set<String>,
        now: Long,
    ): MissingDecision {
        missingSince.keys.retainAll(missingKeys)
        val confirmed = LinkedHashSet<AppKey>()
        val pending = LinkedHashSet<AppKey>()
        var nextDeadline: Long? = null

        for (key in missingKeys) {
            if (key.packageName in confirmedRemovedPackages) {
                confirmed.add(key)
                missingSince.remove(key)
                continue
            }
            val since = missingSince.getOrPut(key) { now }
            val deadline = since + graceMs
            if (now >= deadline) {
                confirmed.add(key)
                missingSince.remove(key)
            } else {
                pending.add(key)
                if (nextDeadline == null || deadline < nextDeadline) nextDeadline = deadline
            }
        }
        return MissingDecision(
            confirmedRemoved = confirmed,
            pendingRemoval = pending,
            nextCheckAtMs = nextDeadline,
        )
    }

    fun reset() {
        missingSince.clear()
    }
}
