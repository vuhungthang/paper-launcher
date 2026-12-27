package app.paper.launcher.core

import app.paper.launcher.model.AppEntry

object AppSearch {
    fun matches(label: String, query: String): Boolean {
        val normalizedQuery = TextNormalizer.collapseSpaces(TextNormalizer.normalize(query))
        if (normalizedQuery.isEmpty()) return true
        val normalizedLabel = TextNormalizer.collapseSpaces(TextNormalizer.normalize(label))
        return normalizedLabel.contains(normalizedQuery)
    }

    fun filter(apps: List<AppEntry>, query: String): List<AppEntry> {
        if (query.isBlank()) return apps
        return apps.filter { matches(it.displayLabel, query) }
    }
}
