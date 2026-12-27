package app.paper.launcher.core

import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite

object AppSearch {
    fun searchKey(label: String): String =
        TextNormalizer.collapseSpaces(TextNormalizer.normalize(label))

    fun matches(label: String, query: String): Boolean {
        val normalizedQuery = searchKey(query)
        if (normalizedQuery.isEmpty()) return true
        return searchKey(label).contains(normalizedQuery)
    }

    fun filter(apps: List<AppEntry>, query: String): List<AppEntry> {
        if (query.isBlank()) return apps
        val normalizedQuery = searchKey(query)
        if (normalizedQuery.isEmpty()) return apps
        return apps.filter { it.searchKey.contains(normalizedQuery) }
    }

    fun pickerCandidates(
        apps: List<AppEntry>,
        favoriteKeys: Set<AppKey>,
        excludeFavorites: Boolean,
        query: String,
    ): List<AppEntry> {
        val candidates = if (excludeFavorites) apps.filter { it.key !in favoriteKeys } else apps
        return filter(candidates, query)
    }

    fun pickerCandidates(
        apps: List<AppEntry>,
        favorites: List<Favorite>,
        excludeFavorites: Boolean,
        query: String,
    ): List<AppEntry> = pickerCandidates(
        apps = apps,
        favoriteKeys = if (excludeFavorites) favorites.map { it.key }.toHashSet() else emptySet(),
        excludeFavorites = excludeFavorites,
        query = query,
    )

    fun pickerHasCandidates(
        apps: List<AppEntry>,
        favorites: List<Favorite>,
        excludeFavorites: Boolean,
    ): Boolean = if (excludeFavorites) {
        val favoriteKeys = favorites.map { it.key }.toHashSet()
        apps.any { it.key !in favoriteKeys }
    } else {
        apps.isNotEmpty()
    }
}
