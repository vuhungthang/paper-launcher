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
    fun reconcile(
        favorites: List<Favorite>,
        apps: List<AppEntry>,
        installedKeys: Set<AppKey> = emptySet(),
        updatingKeys: Set<AppKey> = emptySet(),
        suspendedKeys: Set<AppKey> = emptySet(),
    ): ReconcileResult {
        val appsByKey = apps.associateBy { it.key }
        val visible = ArrayList<Favorite>()
        val hidden = ArrayList<Favorite>()
        val removed = ArrayList<Favorite>()

        for (favorite in favorites) {
            val app = appsByKey[favorite.key]
            val suspended = favorite.key in suspendedKeys || (app != null && app.isSuspended)
            if (app != null && !suspended) {
                visible.add(
                    favorite.copy(
                        label = app.displayLabel,
                        isSystemApp = app.isSystemApp,
                    )
                )
            } else if (app != null || suspended || favorite.key in updatingKeys || favorite.key in installedKeys) {
                hidden.add(favorite)
            } else {
                removed.add(favorite)
            }
        }
        return ReconcileResult(visible = visible, hidden = hidden, removed = removed)
    }
}
