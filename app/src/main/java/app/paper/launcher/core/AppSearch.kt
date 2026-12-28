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
        val matched = apps.filter { it.searchKey.contains(normalizedQuery) }
        // Best match first. Within a tier, the existing alphabetical order is
        // kept via comparePrepared(), so the result is deterministic.
        return matched.sortedWith(
            compareBy<AppEntry> { rank(it.searchKey, normalizedQuery) }
                .then(AppAlphabet.comparePrepared()),
        )
    }

    // Lower is better. Both keys are already normalized (case/accent folded,
    // spaces collapsed and trimmed) by searchKey(), so boundaries are judged
    // on the normalized text and length-changing folds (ß -> ss, æ -> ae)
    // cannot shift them.
    private fun rank(normalizedLabel: String, normalizedQuery: String): Int = when {
        normalizedLabel == normalizedQuery -> 0
        normalizedLabel.startsWith(normalizedQuery) -> 1
        startsAfterBoundary(normalizedLabel, normalizedQuery) -> 2
        normalizedLabel.contains(normalizedQuery) -> 3
        // Any other match kind (none reachable through the contains filter
        // above today) is kept, ranked last.
        else -> 4
    }

    // A later word starts with the query (which may itself be several
    // words) when the query occurs right after a character that is not a
    // letter or digit: space, hyphen, dot, apostrophe, bracket, etc.
    // An occurrence at index 0 is the startsWith tier, handled above;
    // an occurrence inside unspaced text is preceded by a letter/digit
    // and so stays in the plain-contains tier.
    private fun startsAfterBoundary(normalizedLabel: String, normalizedQuery: String): Boolean {
        var fromIndex = normalizedLabel.indexOf(normalizedQuery, 1)
        while (fromIndex >= 0) {
            if (!normalizedLabel[fromIndex - 1].isLetterOrDigit()) return true
            fromIndex = normalizedLabel.indexOf(normalizedQuery, fromIndex + 1)
        }
        return false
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
