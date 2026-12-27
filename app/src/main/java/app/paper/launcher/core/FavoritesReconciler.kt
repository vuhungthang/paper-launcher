package app.paper.launcher.core

import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite

data class ReconcileResult(
    val visible: List<Favorite>,
    val hidden: List<Favorite>,
    val removed: List<Favorite>,
)

object FavoritesReconciler {
    /**
     * Splits saved favorites into what is shown, what is remembered but hidden, and what
     * is deleted on a definite full-removal signal.
     *
     * A favorite missing from the query is never deleted here: it stays in [hidden] in
     * its stored position so it returns to its place when the app returns. At most
     * [maxVisible] favorites are shown; overflow favorites stay hidden, not deleted.
     */
    fun reconcile(
        favorites: List<Favorite>,
        apps: List<AppEntry>,
        installedKeys: Set<AppKey> = emptySet(),
        updatingKeys: Set<AppKey> = emptySet(),
        suspendedKeys: Set<AppKey> = emptySet(),
        confirmedRemovedKeys: Set<AppKey> = emptySet(),
        maxVisible: Int = FavoriteListOps.MAX_VISIBLE,
        appsByKey: Map<AppKey, AppEntry>? = null,
    ): ReconcileResult {
        val byKey = appsByKey ?: apps.associateBy { it.key }
        val visible = ArrayList<Favorite>()
        val hidden = ArrayList<Favorite>()
        val removed = ArrayList<Favorite>()

        for (favorite in favorites) {
            if (favorite.key in confirmedRemovedKeys) {
                removed.add(favorite)
                continue
            }
            val app = byKey[favorite.key]
            val suspended = favorite.key in suspendedKeys || (app != null && app.isSuspended)
            if (app != null && !suspended && visible.size < maxVisible) {
                visible.add(
                    favorite.copy(
                        label = app.displayLabel,
                        isSystemApp = app.isSystemApp,
                    )
                )
            } else {
                // Missing from the query, unavailable, updating, suspended or overflow:
                // remembered in place, never deleted by absence.
                hidden.add(favorite)
            }
        }
        return ReconcileResult(visible = visible, hidden = hidden, removed = removed)
    }
}
