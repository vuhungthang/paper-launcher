package app.paper.launcher

import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.FavoritesReconciler
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesReconcilerTest {
    private fun favorite(pkg: String, label: String = pkg, serial: Long = 0L) =
        Favorite(pkg, "Main", label, serial)

    private fun app(
        pkg: String,
        label: String = pkg,
        serial: Long = 0L,
        system: Boolean = false,
        suspended: Boolean = false,
    ) = AppEntry(pkg, "Main", label, serial, isSystemApp = system, isSuspended = suspended)

    @Test
    fun availableAppsAreVisibleInFavoriteOrderWithRefreshedLabels() {
        val favorites = listOf(favorite("a", "Old A"), favorite("b"), favorite("c", "Old C"))
        val apps = listOf(app("c", "New C", system = true), app("a", "New A"))
        val result = FavoritesReconciler.reconcile(
            favorites,
            apps,
            installedKeys = setOf(favorites[1].key),
        )
        assertEquals(listOf("a", "c"), result.visible.map { it.packageName })
        assertEquals(listOf("New A", "New C"), result.visible.map { it.label })
        assertTrue(result.visible[1].isSystemApp)
        assertEquals(listOf("b"), result.hidden.map { it.packageName })
        assertTrue(result.removed.isEmpty())
    }

    @Test
    fun missingFavoriteIsHiddenInPlaceNotDeletedAndReturnsWhenAppReturns() {
        val favorites = listOf(favorite("a"), favorite("missing"), favorite("c"))
        val whileMissing = FavoritesReconciler.reconcile(favorites, listOf(app("a"), app("c")))
        assertEquals(listOf("a", "c"), whileMissing.visible.map { it.packageName })
        assertEquals(listOf("missing"), whileMissing.hidden.map { it.packageName })
        assertTrue(whileMissing.removed.isEmpty())

        val whenBack = FavoritesReconciler.reconcile(
            favorites,
            listOf(app("a"), app("missing"), app("c")),
        )
        assertEquals(listOf("a", "missing", "c"), whenBack.visible.map { it.packageName })
        assertTrue(whenBack.hidden.isEmpty())
        assertTrue(whenBack.removed.isEmpty())
    }

    @Test
    fun updatingUnavailableAndSuspendedFavoritesAreHiddenNotLost() {
        val favorites = listOf(
            favorite("a"),
            favorite("disabled"),
            favorite("updating"),
            favorite("suspended"),
            favorite("suspendedFlag"),
        )
        val apps = listOf(
            app("a"),
            app("suspendedFlag", suspended = true),
        )
        val result = FavoritesReconciler.reconcile(
            favorites = favorites,
            apps = apps,
            installedKeys = setOf(favorites[1].key),
            updatingKeys = setOf(favorites[2].key),
            suspendedKeys = setOf(favorites[3].key),
        )
        assertEquals(listOf("a"), result.visible.map { it.packageName })
        assertEquals(
            listOf("disabled", "updating", "suspended", "suspendedFlag"),
            result.hidden.map { it.packageName },
        )
        assertTrue(result.removed.isEmpty())

        val afterUnsuspend = FavoritesReconciler.reconcile(
            favorites,
            listOf(app("a"), app("disabled"), app("updating"), app("suspended"), app("suspendedFlag")),
        )
        assertEquals(listOf("a", "disabled", "updating", "suspended", "suspendedFlag"), afterUnsuspend.visible.map { it.packageName })
    }

    @Test
    fun atMostSixVisibleAndOverflowStaysHiddenThenReturnsWhenSpaceOpens() {
        val favorites = ('a'..'g').map { favorite(it.toString()) }
        val apps = ('a'..'g').map { app(it.toString()) }
        val result = FavoritesReconciler.reconcile(favorites, apps)
        assertEquals(listOf("a", "b", "c", "d", "e", "f"), result.visible.map { it.packageName })
        assertEquals(listOf("g"), result.hidden.map { it.packageName })
        assertTrue(result.removed.isEmpty())

        val afterRemovingFirst = FavoritesReconciler.reconcile(favorites.drop(1), apps)
        assertEquals(listOf("b", "c", "d", "e", "f", "g"), afterRemovingFirst.visible.map { it.packageName })
        assertTrue(afterRemovingFirst.hidden.isEmpty())
    }

    @Test
    fun confirmedFullRemovalSignalRemovesOnlyThatFavorite() {
        val favorites = listOf(favorite("a"), favorite("b"))
        val result = FavoritesReconciler.reconcile(
            favorites = favorites,
            apps = listOf(app("a"), app("b")),
            confirmedRemovedKeys = setOf(favorites[1].key),
        )
        assertEquals(listOf("a"), result.visible.map { it.packageName })
        assertEquals(listOf("b"), result.removed.map { it.packageName })
        assertTrue(result.hidden.isEmpty())
    }

    @Test
    fun workProfileFavoritesMatchBySerial() {
        val main = Favorite("pkg", "Main", "Chrome", 0L)
        val work = Favorite("pkg", "Main", "Chrome work", 10L)
        val apps = listOf(app("pkg", "Chrome", serial = 0L), app("pkg", "Chrome work", serial = 10L))
        val result = FavoritesReconciler.reconcile(listOf(main, work), apps)
        assertEquals(listOf(main, work), result.visible)
        assertTrue(result.removed.isEmpty())
    }

    @Test
    fun emptyFavoritesStayEmpty() {
        val result = FavoritesReconciler.reconcile(emptyList(), listOf(app("a")))
        assertTrue(result.visible.isEmpty())
        assertTrue(result.hidden.isEmpty())
        assertTrue(result.removed.isEmpty())
    }
}

class FavoriteListOpsTest {
    private fun fav(pkg: String, serial: Long = 0L) = Favorite(pkg, "Main", pkg, serial)
    private fun app(pkg: String, serial: Long = 0L) = AppEntry(pkg, "Main", pkg, serial)

    @Test
    fun add_enforcesSixVisibleAndRejectsDuplicates() {
        var list = emptyList<Favorite>()
        val visibleKeys = HashSet<AppKey>()
        for (i in 1..6) {
            val entry = app("p$i")
            list = FavoriteListOps.add(list, entry, visibleKeys)
            visibleKeys.add(entry.key)
            assertEquals(i, list.size)
        }
        assertEquals(6, FavoriteListOps.visibleCount(list, visibleKeys))
        assertEquals(list, FavoriteListOps.add(list, app("p7"), visibleKeys))
        assertEquals(list, FavoriteListOps.add(list, app("p1"), visibleKeys))
    }

    @Test
    fun hiddenFavoriteDoesNotBlockAddingWhileVisibleCapStaysSix() {
        var list = emptyList<Favorite>()
        val visibleKeys = HashSet<AppKey>()
        for (i in 1..6) {
            val entry = app("p$i")
            list = FavoriteListOps.add(list, entry, visibleKeys)
            visibleKeys.add(entry.key)
        }
        // p3 becomes unavailable -> hidden; visible count is 5.
        val hiddenKey = app("p3").key
        visibleKeys.remove(hiddenKey)
        assertEquals(5, FavoriteListOps.visibleCount(list, visibleKeys))
        assertTrue(FavoriteListOps.canAdd(list, visibleKeys))

        val newEntry = app("p7")
        val updated = FavoriteListOps.add(list, newEntry, visibleKeys)
        assertEquals(7, updated.size)
        assertTrue(updated.any { it.key == hiddenKey })
        assertTrue(updated.any { it.key == newEntry.key })
        val newVisibleKeys = visibleKeys + newEntry.key
        assertEquals(6, FavoriteListOps.visibleCount(updated, newVisibleKeys))
        // Now six visible -> further adds are blocked.
        assertEquals(updated, FavoriteListOps.add(updated, app("p8"), newVisibleKeys))
    }

    @Test
    fun toggle_addsRemovesAndReportsVisibleFull() {
        var list = emptyList<Favorite>()
        val visibleKeys = HashSet<AppKey>()
        for (i in 1..6) {
            val entry = app("p$i")
            list = FavoriteListOps.add(list, entry, visibleKeys)
            visibleKeys.add(entry.key)
        }
        val full = FavoriteListOps.toggle(list, app("p7"), visibleKeys)
        assertTrue(full.full)
        assertEquals(list, full.favorites)

        val removed = FavoriteListOps.toggle(list, app("p3"), visibleKeys)
        assertEquals(false, removed.added)
        assertEquals(false, removed.full)
        assertEquals(5, removed.favorites.size)
        val visibleAfterRemove = visibleKeys - app("p3").key

        val added = FavoriteListOps.toggle(removed.favorites, app("p7"), visibleAfterRemove)
        assertTrue(added.added)
        assertEquals(6, added.favorites.size)
        assertTrue(added.favorites.any { it.key == app("p7").key })
    }

    @Test
    fun storedListBoundPrunesOldestHiddenButNeverVisible() {
        val visible = (1..5).map { fav("v$it") }
        val hidden = (1..7).map { fav("h$it") }
        val list = visible + hidden
        assertEquals(FavoriteListOps.MAX_STORED, list.size)
        val visibleKeys = visible.map { it.key }.toSet()

        val newEntry = app("new")
        val updated = FavoriteListOps.add(list, newEntry, visibleKeys)
        assertEquals(FavoriteListOps.MAX_STORED, updated.size)
        visible.forEach { assertTrue(updated.any { f -> f.key == it.key }) }
        assertTrue(updated.any { it.key == newEntry.key })
        // Oldest hidden entry was pruned; the rest of the hidden tail survives.
        assertTrue(updated.none { it.key == hidden.first().key })
        assertTrue(updated.any { it.key == hidden.last().key })
        assertEquals(6, FavoriteListOps.visibleCount(updated, visibleKeys + newEntry.key))
    }

    @Test
    fun removeAndMoveKeepOrder() {
        val list = listOf(fav("a"), fav("b"), fav("c"))
        assertEquals(listOf("a", "c"), FavoriteListOps.remove(list, list[1].key).map { it.packageName })
        assertEquals(listOf("b", "a", "c"), FavoriteListOps.move(list, 0, 1).map { it.packageName })
        assertEquals(listOf("b", "c", "a"), FavoriteListOps.move(list, 0, 2).map { it.packageName })
        assertEquals(list, FavoriteListOps.move(list, 0, 0))
        assertEquals(list, FavoriteListOps.move(list, -1, 1))
        assertEquals(list, FavoriteListOps.move(list, 0, 9))
    }

    @Test
    fun replaceKeepsPositionAndDeduplicates() {
        val list = listOf(fav("a"), fav("b"), fav("c"))
        assertEquals(listOf("a", "x", "c"), FavoriteListOps.replace(list, 1, app("x")).map { it.packageName })
        assertEquals(listOf("a", "b", "x"), FavoriteListOps.replace(list, 2, app("x")).map { it.packageName })
        assertEquals(listOf("c", "b"), FavoriteListOps.replace(list, 0, app("c")).map { it.packageName })
        assertEquals(listOf("b", "a"), FavoriteListOps.replace(list, 2, app("a")).map { it.packageName })
        assertEquals(list, FavoriteListOps.replace(list, 5, app("x")))
        assertEquals(list, FavoriteListOps.replace(list, 1, app("b")))
    }

    @Test
    fun removeForPackageUserOnlyMatchesPackageAndUser() {
        val list = listOf(
            fav("pkg.a", serial = 0L),
            fav("pkg.a", serial = 10L),
            fav("pkg.b", serial = 0L),
        )
        val remaining = FavoriteListOps.removeForPackageUser(list, "pkg.a", 0L)
        assertEquals(
            listOf("pkg.a" to 10L, "pkg.b" to 0L),
            remaining.map { it.packageName to it.userSerial },
        )
    }

    @Test
    fun removeForFullRemovalDoesNothingWithoutUserIdOrMappingAndMatchesKnownUser() {
        val list = listOf(
            fav("pkg.a", serial = 0L),
            fav("pkg.a", serial = 10L),
            fav("pkg.b", serial = 0L),
        )
        assertEquals(list, FavoriteListOps.removeForFullRemoval(list, "pkg.a", -1) { 0L })
        assertEquals(list, FavoriteListOps.removeForFullRemoval(list, "pkg.a", 0) { null })
        val remaining = FavoriteListOps.removeForFullRemoval(list, "pkg.a", 0) { 0L }
        assertEquals(
            listOf("pkg.a" to 10L, "pkg.b" to 0L),
            remaining.map { it.packageName to it.userSerial },
        )
    }

    @Test
    fun resolveReplaceIndexTracksKeyWhenEarlierFavoriteRemoved() {
        val a = fav("a")
        val b = fav("b")
        val c = fav("c")
        val list = listOf(a, b, c)
        val afterRemove = list.filterNot { it.key == a.key }
        val index = FavoriteListOps.resolveReplaceIndex(afterRemove, c.key)
        assertEquals(1, index)
        val replaced = FavoriteListOps.replace(afterRemove, index!!, app("x"))
        assertEquals(listOf("b", "x"), replaced.map { it.packageName })

        assertNull(FavoriteListOps.resolveReplaceIndex(afterRemove, a.key))
    }
}
