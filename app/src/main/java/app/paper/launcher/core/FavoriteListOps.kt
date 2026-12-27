package app.paper.launcher.core

import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite
import app.paper.launcher.model.toFavorite

data class ToggleResult(
    val favorites: List<Favorite>,
    val added: Boolean,
    val full: Boolean,
)

object FavoriteListOps {
    const val MAX_VISIBLE = 6
    const val MAX_STORED = 12

    fun contains(favorites: List<Favorite>, key: AppKey): Boolean = favorites.any { it.key == key }

    fun visibleCount(favorites: List<Favorite>, visibleKeys: Set<AppKey>): Int =
        favorites.count { it.key in visibleKeys }

    fun canAdd(favorites: List<Favorite>, visibleKeys: Set<AppKey>): Boolean =
        visibleCount(favorites, visibleKeys) < MAX_VISIBLE

    fun add(
        favorites: List<Favorite>,
        app: AppEntry,
        visibleKeys: Set<AppKey>,
    ): List<Favorite> {
        if (contains(favorites, app.key) || !canAdd(favorites, visibleKeys)) return favorites
        val protectedKeys = HashSet<AppKey>(visibleKeys)
        protectedKeys.add(app.key)
        val working = (favorites + app.toFavorite()).toMutableList()
        pruneHidden(working, protectedKeys)
        return working
    }

    /**
     * Bounds the stored list by dropping the oldest hidden entries only; visible entries
     * (and any protected/new entry) are never dropped.
     */
    private fun pruneHidden(favorites: MutableList<Favorite>, protectedKeys: Set<AppKey>) {
        var index = 0
        while (favorites.size > MAX_STORED && index < favorites.size) {
            val item = favorites[index]
            if (item.key in protectedKeys) {
                index++
            } else {
                favorites.removeAt(index)
            }
        }
    }

    fun remove(favorites: List<Favorite>, key: AppKey): List<Favorite> =
        favorites.filterNot { it.key == key }

    fun replace(favorites: List<Favorite>, index: Int, app: AppEntry): List<Favorite> {
        if (index !in favorites.indices) return favorites
        val existingIndex = favorites.indexOfFirst { it.key == app.key }
        if (existingIndex == index) return favorites
        val working = favorites.toMutableList()
        working[index] = app.toFavorite()
        if (existingIndex >= 0) {
            working.removeAt(existingIndex)
        }
        return working
    }

    fun move(favorites: List<Favorite>, from: Int, to: Int): List<Favorite> {
        if (from !in favorites.indices || to !in favorites.indices || from == to) return favorites
        val working = favorites.toMutableList()
        val item = working.removeAt(from)
        working.add(to, item)
        return working
    }

    fun toggle(
        favorites: List<Favorite>,
        app: AppEntry,
        visibleKeys: Set<AppKey>,
    ): ToggleResult {
        if (contains(favorites, app.key)) {
            return ToggleResult(remove(favorites, app.key), added = false, full = false)
        }
        if (!canAdd(favorites, visibleKeys)) {
            return ToggleResult(favorites, added = false, full = true)
        }
        return ToggleResult(add(favorites, app, visibleKeys), added = true, full = false)
    }

    fun removeForPackageUser(
        favorites: List<Favorite>,
        packageName: String,
        userSerial: Long,
    ): List<Favorite> = favorites.filterNot {
        it.packageName == packageName && it.userSerial == userSerial
    }

    fun removeForFullRemoval(
        favorites: List<Favorite>,
        packageName: String,
        userId: Int,
        serialForUser: (Int) -> Long?,
    ): List<Favorite> {
        if (userId < 0) return favorites
        val serial = serialForUser(userId) ?: return favorites
        return removeForPackageUser(favorites, packageName, serial)
    }

    fun resolveReplaceIndex(favorites: List<Favorite>, targetKey: AppKey): Int? =
        favorites.indexOfFirst { it.key == targetKey }.takeIf { it >= 0 }
}
