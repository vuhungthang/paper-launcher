package app.paper.launcher

import app.paper.launcher.core.AllAppsGrouping
import app.paper.launcher.core.AppAlphabet
import app.paper.launcher.core.AppListGrouping
import app.paper.launcher.core.AppLoadInput
import app.paper.launcher.core.AppLoadReducer
import app.paper.launcher.core.AppSearch
import app.paper.launcher.core.AppSection
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AllAppsAndPickerSyncTest {
    private fun app(pkg: String, label: String) = AppEntry(pkg, "Main", label, 0L)

    @Test
    fun pickerCandidatesFilterPrecomputedKeysForCurrentQueryOnly() {
        val apps = listOf(
            app("pkg.notes", "Notes"),
            app("pkg.cafe", "Café"),
            app("pkg.maps", "Maps"),
        )
        val favoriteKeys = setOf(AppKey("pkg.notes", "Main", 0L))
        assertEquals(
            listOf("pkg.cafe", "pkg.maps"),
            AppSearch.pickerCandidates(
                apps = apps,
                favoriteKeys = favoriteKeys,
                excludeFavorites = true,
                query = "",
            ).map { it.packageName },
        )
        assertEquals(
            listOf("pkg.cafe"),
            AppSearch.pickerCandidates(
                apps = apps,
                favoriteKeys = favoriteKeys,
                excludeFavorites = true,
                query = "cafe",
            ).map { it.packageName },
        )
        assertEquals(
            listOf("pkg.notes"),
            AppSearch.pickerCandidates(
                apps = apps,
                favoriteKeys = favoriteKeys,
                excludeFavorites = false,
                query = "notes",
            ).map { it.packageName },
        )
    }

    @Test
    fun pickerCandidatesFollowRecoveredOrSeededFavoritesThroughSamePath() {
        val apps = listOf(
            app("pkg.notes", "Notes"),
            app("pkg.cafe", "Café"),
            app("pkg.maps", "Maps"),
        )
        val before = listOf(
            Favorite(packageName = "pkg.notes", activityName = "Main", label = "Notes", userSerial = 0L),
        )
        assertEquals(
            listOf("pkg.cafe", "pkg.maps"),
            AppSearch.pickerCandidates(
                apps = apps,
                favorites = before,
                excludeFavorites = true,
                query = "",
            ).map { it.packageName },
        )
        // Recovery/seeding replaced favorites while the picker stayed open.
        val recoveredOrSeeded = listOf(
            Favorite(packageName = "pkg.notes", activityName = "Main", label = "Notes", userSerial = 0L),
            Favorite(packageName = "pkg.cafe", activityName = "Main", label = "Café", userSerial = 0L),
        )
        assertEquals(
            listOf("pkg.maps"),
            AppSearch.pickerCandidates(
                apps = apps,
                favorites = recoveredOrSeeded,
                excludeFavorites = true,
                query = "",
            ).map { it.packageName },
        )
        assertTrue(
            AppSearch.pickerHasCandidates(
                apps = apps,
                favorites = recoveredOrSeeded,
                excludeFavorites = true,
            ),
        )
        // Replace picker keeps all apps visible regardless of favorites.
        assertEquals(
            apps.map { it.packageName },
            AppSearch.pickerCandidates(
                apps = apps,
                favorites = recoveredOrSeeded,
                excludeFavorites = false,
                query = "",
            ).map { it.packageName },
        )
    }

    @Test
    fun allAppsGroupingAlwaysMatchesCurrentQueryWithNoStaleSections() {
        val apps = AppAlphabet.sortPrepared(
            listOf(app("pkg.apple", "Apple"), app("pkg.notes", "Notes"), app("pkg.maps", "Maps")),
        )
        val notes = AllAppsGrouping.build(apps, "notes")
        val maps = AllAppsGrouping.build(apps, "maps")
        assertEquals(listOf("Notes"), notes.sections.flatMap { it.apps }.map { it.label })
        assertEquals(listOf("Maps"), maps.sections.flatMap { it.apps }.map { it.label })
        assertFalse(notes.sections == maps.sections)
        val blank = AllAppsGrouping.build(apps, "")
        assertEquals(3, blank.sections.flatMap { it.apps }.size)
    }

    @Test
    fun computedGroupingIsReusedOnlyWhileQueryStillMatches() {
        val apps = AppAlphabet.sortPrepared(
            listOf(app("pkg.apple", "Apple"), app("pkg.notes", "Notes"), app("pkg.maps", "Maps")),
        )
        val full = AllAppsGrouping.build(apps, "")
        val sentinel = AppListGrouping(
            sections = listOf(AppSection('Z', emptyList())),
            headerIndices = setOf(0),
        )
        assertSame(
            sentinel,
            AllAppsGrouping.resolve(
                apps = apps,
                query = "notes",
                fullGrouping = full,
                computedQuery = "notes",
                computedGrouping = sentinel,
            ),
        )
        assertSame(
            full,
            AllAppsGrouping.resolve(
                apps = apps,
                query = "",
                fullGrouping = full,
                computedQuery = "notes",
                computedGrouping = sentinel,
            ),
        )
        assertEquals(
            AllAppsGrouping.build(apps, "maps"),
            AllAppsGrouping.resolve(
                apps = apps,
                query = "maps",
                fullGrouping = full,
                computedQuery = "notes",
                computedGrouping = sentinel,
            ),
        )
        assertEquals(
            AllAppsGrouping.build(apps, "notes"),
            AllAppsGrouping.resolve(apps = apps, query = "notes", fullGrouping = full),
        )

        val loaded = AppLoadReducer.reduce(
            AppLoadInput(
                sortedApps = apps,
                mainUserSerial = 0L,
                suspendedByFavoriteCheck = emptySet(),
                favorites = emptyList(),
                initialized = true,
                canAutoWrite = true,
                ownPackage = "app.paper.launcher",
                preferredPackages = emptyMap(),
                selectedLetter = 'A',
                query = "notes",
            ),
        )
        assertSame(
            loaded.grouping,
            AllAppsGrouping.resolve(
                apps = apps,
                query = "notes",
                fullGrouping = loaded.fullGrouping,
                computedQuery = "notes",
                computedGrouping = loaded.grouping,
            ),
        )
    }

    @Test
    fun liveValidLetterSelectionIsNotOverwrittenByALoad() {
        val alphabet = listOf('#') + ('A'..'Z')
        // A load started with snapshot 'A'; a live scrub selected 'M', still valid.
        assertEquals('M', AppLoadReducer.resolveSelectedLetter('M', alphabet))
        assertEquals('M', AppLoadReducer.resolveSelectedLetter('M', ('A'..'Z').toList()))
        // Only an invalid live selection falls back.
        assertEquals('#', AppLoadReducer.resolveSelectedLetter('?', alphabet))
        assertEquals('A', AppLoadReducer.resolveSelectedLetter('?', ('A'..'Z').toList()))
        assertTrue(AppLoadReducer.resolveSelectedLetter('M', alphabet) != 'A')
    }
}
