package app.paper.launcher.core

import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite

data class AppListGrouping(
    val sections: List<AppSection>,
    val headerIndices: Set<Int>,
) {
    companion object {
        val EMPTY = AppListGrouping(emptyList(), emptySet())
    }
}

object AllAppsGrouping {
    fun build(apps: List<AppEntry>, query: String): AppListGrouping {
        // Empty (or whitespace/normalizes-to-empty) query: today's
        // alphabetical letter grouping, unchanged.
        if (AppSearch.searchKey(query).isEmpty()) {
            val sections = AppAlphabet.groupSorted(apps)
            val headerIndices = HashSet<Int>()
            var index = 0
            for (section in sections) {
                headerIndices.add(index)
                index += 1 + section.apps.size
            }
            return AppListGrouping(sections = sections, headerIndices = headerIndices)
        }
        // Non-empty query: one flat ranked list (best match first). Letter
        // groups would contradict relevance order, so there is a single
        // section holding every result in ranked order.
        val ranked = AppSearch.filter(apps, query)
        if (ranked.isEmpty()) return AppListGrouping(sections = emptyList(), headerIndices = emptySet())
        val section = AppSection(ranked.first().baseLetter, ranked)
        return AppListGrouping(sections = listOf(section), headerIndices = setOf(0))
    }

    fun resolve(
        apps: List<AppEntry>,
        query: String,
        fullGrouping: AppListGrouping,
        computedQuery: String? = null,
        computedGrouping: AppListGrouping? = null,
    ): AppListGrouping = when {
        query.isBlank() -> fullGrouping
        computedGrouping != null && computedQuery == query -> computedGrouping
        else -> build(apps, query)
    }
}

data class AppLoadInput(
    val sortedApps: List<AppEntry>,
    val mainUserSerial: Long,
    val suspendedByFavoriteCheck: Set<AppKey>,
    val favorites: List<Favorite>,
    val initialized: Boolean,
    val canAutoWrite: Boolean,
    val ownPackage: String,
    val preferredPackages: Map<String, List<String>>,
    val selectedLetter: Char,
    val query: String,
)

data class AppLoadState(
    val apps: List<AppEntry>,
    val mainUserSerial: Long,
    val alphabetLetters: List<Char>,
    val selectedLetter: Char,
    val favorites: List<Favorite>,
    val visibleFavorites: List<Favorite>,
    val initialized: Boolean,
    val suspendedKeys: Set<AppKey>,
    val appsByKey: Map<AppKey, AppEntry>,
    val defaultsCreated: Boolean,
    val favoritesChanged: Boolean,
    val fullGrouping: AppListGrouping,
    val grouping: AppListGrouping,
)

object AppLoadReducer {
    fun resolveSelectedLetter(selected: Char, alphabetLetters: List<Char>): Char =
        if (selected in alphabetLetters) selected else alphabetLetters.firstOrNull() ?: 'A'

    fun reduce(input: AppLoadInput): AppLoadState {
        val apps = input.sortedApps
        val appsByKey = apps.associateBy { it.key }
        val alphabetLetters = AppAlphabet.stripLetters(apps)
        val selectedLetter = resolveSelectedLetter(input.selectedLetter, alphabetLetters)

        var stored = input.favorites
        var initialized = input.initialized
        var defaultsCreated = false
        if (FavoritesDefaultsPolicy.shouldCreateDefaults(input.initialized, input.canAutoWrite, appsLoaded = true)) {
            stored = DefaultFavorites.pick(
                apps = apps,
                mainUserSerial = input.mainUserSerial,
                ownPackage = input.ownPackage,
                preferredPackages = input.preferredPackages,
            )
            initialized = true
            defaultsCreated = true
        }

        val suspendedKeys = HashSet<AppKey>()
        suspendedKeys.addAll(input.suspendedByFavoriteCheck)
        for ((key, app) in appsByKey) {
            if (app.isSuspended) suspendedKeys.add(key)
        }

        val reconciled = FavoritesReconciler.reconcile(
            favorites = stored,
            apps = emptyList(),
            appsByKey = appsByKey,
            suspendedKeys = suspendedKeys,
        )
        val visibleByKey = reconciled.visible.associateBy { it.key }
        val resolved = stored.map { fav -> visibleByKey[fav.key] ?: fav }
        val finalVisible = resolved.filter { it.key in visibleByKey }

        val fullGrouping = AllAppsGrouping.build(apps, "")
        val grouping = if (input.query.isBlank()) {
            fullGrouping
        } else {
            AllAppsGrouping.build(apps, input.query)
        }

        return AppLoadState(
            apps = apps,
            mainUserSerial = input.mainUserSerial,
            alphabetLetters = alphabetLetters,
            selectedLetter = selectedLetter,
            favorites = resolved,
            visibleFavorites = finalVisible,
            initialized = initialized,
            suspendedKeys = suspendedKeys,
            appsByKey = appsByKey,
            defaultsCreated = defaultsCreated,
            favoritesChanged = input.canAutoWrite && (resolved != input.favorites || defaultsCreated),
            fullGrouping = fullGrouping,
            grouping = grouping,
        )
    }
}
