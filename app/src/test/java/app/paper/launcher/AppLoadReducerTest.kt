package app.paper.launcher

import app.paper.launcher.core.AllAppsGrouping
import app.paper.launcher.core.AppAlphabet
import app.paper.launcher.core.AppLoadInput
import app.paper.launcher.core.AppLoadReducer
import app.paper.launcher.core.AppSearch
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLoadReducerTest {
    private fun app(
        pkg: String,
        label: String = pkg,
        serial: Long = 0L,
        system: Boolean = false,
        suspended: Boolean = false,
    ) = AppEntry(
        packageName = pkg,
        activityName = "Main",
        label = label,
        userSerial = serial,
        isSystemApp = system,
        isSuspended = suspended,
        isWorkProfile = serial != 0L,
    )

    private fun favorite(pkg: String, label: String = pkg, system: Boolean = false) =
        Favorite(pkg, "Main", label, 0L, isSystemApp = system)

    private fun input(
        apps: List<AppEntry>,
        favorites: List<Favorite> = emptyList(),
        initialized: Boolean = true,
        canAutoWrite: Boolean = true,
        suspendedByFavoriteCheck: Set<AppKey> = emptySet(),
        selectedLetter: Char = 'A',
        query: String = "",
        ownPackage: String = "app.paper.launcher",
    ) = AppLoadInput(
        sortedApps = AppAlphabet.sortPrepared(apps),
        mainUserSerial = 0L,
        suspendedByFavoriteCheck = suspendedByFavoriteCheck,
        favorites = favorites,
        initialized = initialized,
        canAutoWrite = canAutoWrite,
        ownPackage = ownPackage,
        preferredPackages = emptyMap(),
        selectedLetter = selectedLetter,
        query = query,
    )

    @Test
    fun equalStateDoesNotRewriteFavoritesOrRepublishChanges() {
        val apps = listOf(app("pkg.a", "Alpha"), app("pkg.b", "Beta"))
        val favorites = listOf(favorite("pkg.a", "Alpha"), favorite("pkg.b", "Beta"))
        val state = AppLoadReducer.reduce(input(apps, favorites))
        assertEquals(apps, state.apps)
        assertEquals(favorites, state.favorites)
        assertEquals(favorites, state.visibleFavorites)
        assertFalse(state.favoritesChanged)
        assertFalse(state.defaultsCreated)
        assertEquals(apps.associateBy { it.key }, state.appsByKey)
        assertTrue(state.suspendedKeys.isEmpty())
    }

    @Test
    fun equalKeysWithChangedLabelSystemOrSuspendedAreDistinctStates() {
        val oldApp = app("pkg.a", "Old label", system = false, suspended = false)
        val oldFav = favorite("pkg.a", "Old label", system = false)
        val base = AppLoadReducer.reduce(input(listOf(oldApp), listOf(oldFav)))

        val renamed = app("pkg.a", "New label", system = false, suspended = false)
        val labelState = AppLoadReducer.reduce(input(listOf(renamed), listOf(oldFav)))
        assertTrue(base.apps != labelState.apps)
        assertEquals("New label", labelState.apps.single().label)
        assertEquals("New label", labelState.favorites.single().label)
        assertTrue(labelState.favoritesChanged)

        val systemChanged = app("pkg.a", "Old label", system = true, suspended = false)
        val systemState = AppLoadReducer.reduce(input(listOf(systemChanged), listOf(oldFav)))
        assertTrue(base.apps != systemState.apps)
        assertTrue(systemState.apps.single().isSystemApp)
        assertTrue(systemState.visibleFavorites.single().isSystemApp)
        assertTrue(systemState.favoritesChanged)

        val suspended = app("pkg.a", "Old label", system = false, suspended = true)
        val suspendedState = AppLoadReducer.reduce(input(listOf(suspended), listOf(oldFav)))
        assertTrue(base.apps != suspendedState.apps)
        assertTrue(suspendedState.apps.single().isSuspended)
        assertTrue(suspendedState.visibleFavorites.isEmpty())
        assertTrue(suspendedState.suspendedKeys.contains(suspended.key))
        assertFalse(suspendedState.favoritesChanged)
    }

    @Test
    fun blockedStorageOrInitializedListDoesNotCreateDefaults() {
        val apps = listOf(app("com.google.android.dialer", "Phone"))
        val blocked = AppLoadReducer.reduce(
            input(apps = apps, initialized = false, canAutoWrite = false),
        )
        assertTrue(blocked.favorites.isEmpty())
        assertFalse(blocked.initialized)
        assertFalse(blocked.favoritesChanged)

        val initializedEmpty = AppLoadReducer.reduce(
            input(apps = apps, initialized = true, canAutoWrite = true),
        )
        assertTrue(initializedEmpty.favorites.isEmpty())
        assertTrue(initializedEmpty.initialized)
        assertFalse(initializedEmpty.favoritesChanged)

        val firstRun = AppLoadReducer.reduce(
            input(apps = apps, initialized = false, canAutoWrite = true),
        )
        assertTrue(firstRun.defaultsCreated)
        assertTrue(firstRun.initialized)
        assertTrue(firstRun.favoritesChanged)
        assertEquals("com.google.android.dialer", firstRun.favorites.single().packageName)
        assertEquals(firstRun.favorites, firstRun.visibleFavorites)
    }

    @Test
    fun reconcileHidesSuchUnavailableSuspendedAndOverflowFavoritesWithoutDeleting() {
        val favorites = (1..7).map { favorite("pkg.$it", "App $it") }
        val apps = listOf(
            app("pkg.1", "App 1"),
            app("pkg.2", "App 2"),
            app("pkg.3", "App 3"),
            app("pkg.4", "App 4"),
            app("pkg.5", "App 5"),
            app("pkg.7", "App 7", suspended = true),
        )
        val state = AppLoadReducer.reduce(input(apps, favorites))
        assertEquals(listOf("pkg.1", "pkg.2", "pkg.3", "pkg.4", "pkg.5"), state.visibleFavorites.map { it.packageName })
        // pkg.6 is missing, pkg.7 suspended, and overflow keeps every stored favorite.
        assertEquals(7, state.favorites.size)
        assertEquals(favorites.map { it.key }.toSet(), state.favorites.map { it.key }.toSet())
        assertTrue(state.suspendedKeys.contains(app("pkg.7").key))
    }

    @Test
    fun groupingMatchesAlphabetGroupingAndFilteringForQuery() {
        val apps = listOf(
            app("pkg.dao", "Đào"),
            app("pkg.notes1", "Notes"),
            app("pkg.notes2", "Notes"),
            app("pkg.3m", "3M"),
            app("pkg.apple", "Apple"),
        )
        val sorted = AppAlphabet.sortPrepared(apps)
        val full = AppLoadReducer.reduce(input(apps, initialized = true))
        val expectedFull = AppAlphabet.groupSorted(sorted)
        assertEquals(expectedFull, full.fullGrouping.sections)
        assertEquals(full.fullGrouping, full.grouping)
        assertEquals(expectedFull, full.grouping.sections)
        assertEquals(
            setOf(0, 2, 4, 6),
            full.grouping.headerIndices,
        )

        val query = "notes"
        val filteredState = AppLoadReducer.reduce(input(apps, initialized = true, query = query))
        val expectedFiltered = AppAlphabet.groupSorted(AppSearch.filter(sorted, query))
        assertEquals(expectedFiltered, filteredState.grouping.sections)
        assertEquals(expectedFiltered, AllAppsGrouping.build(sorted, query).sections)
        assertEquals(
            setOf(0),
            filteredState.grouping.headerIndices,
        )
        assertEquals(full.fullGrouping, filteredState.fullGrouping)
    }

    @Test
    fun searchGroupingIsOneFlatRankedListThroughReducerAndCachedResolve() {
        val labels = listOf(
            "X", "X Pro", "Xender", "XX", "Xylophone", "Pro X", "Box", "Dex",
            "Firefox", "Max", "Pixel", "Text",
        )
        val apps = labels.mapIndexed { index, label -> app("p$index", label) }
        val state = AppLoadReducer.reduce(input(apps, initialized = true, query = "x"))
        // Reducer grouping (the cached computed grouping) is flat ranked.
        assertEquals(1, state.grouping.sections.size)
        assertEquals(labels, state.grouping.sections.flatMap { it.apps }.map { it.label })
        assertEquals(setOf(0), state.grouping.headerIndices)
        // Full grouping keeps today's alphabetical letter groups.
        assertEquals(
            listOf('B', 'D', 'F', 'M', 'P', 'T', 'X'),
            state.fullGrouping.sections.map { it.letter },
        )
        val sorted = AppAlphabet.sortPrepared(apps)
        assertEquals(
            state.grouping,
            AllAppsGrouping.resolve(
                apps = sorted,
                query = "x",
                fullGrouping = state.fullGrouping,
                computedQuery = "x",
                computedGrouping = state.grouping,
            ),
        )
        assertEquals(
            state.grouping,
            AllAppsGrouping.resolve(apps = sorted, query = "x", fullGrouping = state.fullGrouping),
        )
    }

    @Test
    fun selectedLetterFallsBackWhenAlphabetChanges() {
        val apps = listOf(app("pkg.3m", "3M"), app("pkg.a", "Alpha"))
        val fallback = AppLoadReducer.reduce(input(apps, selectedLetter = '?'))
        assertTrue(fallback.alphabetLetters.contains('#'))
        assertEquals('#', fallback.selectedLetter)
        assertTrue(fallback.alphabetLetters.drop(1) == ('A'..'Z').toList())

        val kept = AppLoadReducer.reduce(input(apps, selectedLetter = 'A'))
        assertEquals('A', kept.selectedLetter)
    }

    @Test
    fun workProfileUpdateAndSuspendUnsuspendAreDistinctPublishedStates() {
        val mainApp = app("pkg.a", "Alpha", serial = 0L)
        val workOld = app("pkg.work", "Work Old", serial = 10L)
        val base = AppLoadReducer.reduce(
            input(listOf(mainApp, workOld), initialized = true),
        )
        val workUpdated = app("pkg.work", "Work New", serial = 10L)
        val updated = AppLoadReducer.reduce(
            input(listOf(mainApp, workUpdated), initialized = true),
        )
        assertTrue(base.apps != updated.apps)
        assertEquals("Work New", updated.apps.first { it.packageName == "pkg.work" }.label)

        val suspendedApp = app("pkg.a", "Alpha", serial = 0L, suspended = true)
        val suspended = AppLoadReducer.reduce(
            input(listOf(suspendedApp, workOld), initialized = true),
        )
        assertTrue(base.apps != suspended.apps)
        assertTrue(suspended.apps.first { it.packageName == "pkg.a" }.isSuspended)
        assertTrue(suspended.suspendedKeys.contains(suspendedApp.key))

        val unsuspended = AppLoadReducer.reduce(
            input(listOf(app("pkg.a", "Alpha", serial = 0L, suspended = false), workOld), initialized = true),
        )
        assertTrue(suspended.apps != unsuspended.apps)
        assertFalse(unsuspended.apps.first { it.packageName == "pkg.a" }.isSuspended)
        assertFalse(unsuspended.suspendedKeys.contains(suspendedApp.key))
    }
}
