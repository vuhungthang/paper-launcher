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
    const val MAX = 6

    fun contains(favorites: List<Favorite>, key: AppKey): Boolean = favorites.any { it.key == key }

    fun canAdd(favorites: List<Favorite>): Boolean = favorites.size < MAX

    fun add(favorites: List<Favorite>, app: AppEntry): List<Favorite> {
        if (favorites.size >= MAX || contains(favorites, app.key)) return favorites
        return favorites + app.toFavorite()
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

    fun toggle(favorites: List<Favorite>, app: AppEntry): ToggleResult {
        if (contains(favorites, app.key)) {
            return ToggleResult(remove(favorites, app.key), added = false, full = false)
        }
        if (!canAdd(favorites)) {
            return ToggleResult(favorites, added = false, full = true)
        }
        return ToggleResult(add(favorites, app), added = true, full = false)
    }
}
