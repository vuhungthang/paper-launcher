package app.paper.launcher

import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.FavoritesReconciler
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesReconcilerTest {
    private fun favorite(pkg: String, label: String = pkg, serial: Long = 0L) =
        Favorite(pkg, "Main", label, serial)

    private fun app(pkg: String, label: String = pkg, serial: Long = 0L, system: Boolean = false) =
        AppEntry(pkg, "Main", label, serial, isSystemApp = system)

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
    fun uninstalledFavoriteDisappearsWithoutCrash() {
        val favorites = listOf(favorite("a"), favorite("gone"), favorite("c"))
        val apps = listOf(app("a"), app("c"))
        val result = FavoritesReconciler.reconcile(favorites, apps)
        assertEquals(listOf("a", "c"), result.visible.map { it.packageName })
        assertEquals(listOf("gone"), result.removed.map { it.packageName })
        assertTrue(result.hidden.isEmpty())
    }

    @Test
    fun temporarilyUnavailableAppIsHiddenButNotLost() {
        val favorites = listOf(favorite("a"), favorite("disabled"), favorite("c"))
        val apps = listOf(app("a"), app("c"))
        val installed = setOf(favorites[1].key)
        val result = FavoritesReconciler.reconcile(favorites, apps, installedKeys = installed)
        assertEquals(listOf("a", "c"), result.visible.map { it.packageName })
        assertEquals(listOf("disabled"), result.hidden.map { it.packageName })
        assertTrue(result.removed.isEmpty())
    }

    @Test
    fun updatingAppIsHiddenButNotLostAndReturnsAfterUpdate() {
        val favorites = listOf(favorite("a"), favorite("updating"))
        val updating = setOf(favorites[1].key)
        val duringUpdate = FavoritesReconciler.reconcile(
            favorites,
            apps = listOf(app("a")),
            updatingKeys = updating,
        )
        assertEquals(listOf("a"), duringUpdate.visible.map { it.packageName })
        assertEquals(listOf("updating"), duringUpdate.hidden.map { it.packageName })
        assertTrue(duringUpdate.removed.isEmpty())

        val afterUpdate = FavoritesReconciler.reconcile(
            favorites,
            apps = listOf(app("a"), app("updating")),
        )
        assertEquals(listOf("a", "updating"), afterUpdate.visible.map { it.packageName })
    }

    @Test
    fun updatingWinsOverNotInstalled() {
        val favorites = listOf(favorite("updating"))
        val result = FavoritesReconciler.reconcile(
            favorites,
            apps = emptyList(),
            updatingKeys = setOf(favorites[0].key),
        )
        assertTrue(result.visible.isEmpty())
        assertEquals(listOf("updating"), result.hidden.map { it.packageName })
        assertTrue(result.removed.isEmpty())
    }

    @Test
    fun suspendedAppIsHiddenButNotLostAndReturnsAfterUnsuspend() {
        val favorites = listOf(favorite("a"), favorite("suspended"))
        val suspendedApp = AppEntry("suspended", "Main", "Suspended", 0L, isSuspended = true)
        val apps = listOf(app("a"), suspendedApp)
        val whileSuspended = FavoritesReconciler.reconcile(
            favorites = favorites,
            apps = apps,
            suspendedKeys = setOf(favorites[1].key),
        )
        assertEquals(listOf("a"), whileSuspended.visible.map { it.packageName })
        assertEquals(listOf("suspended"), whileSuspended.hidden.map { it.packageName })
        assertTrue(whileSuspended.removed.isEmpty())

        val afterUnsuspend = FavoritesReconciler.reconcile(
            favorites = favorites,
            apps = listOf(app("a"), app("suspended")),
        )
        assertEquals(listOf("a", "suspended"), afterUnsuspend.visible.map { it.packageName })

        // Also hidden when the entry itself carries the suspended flag.
        val viaFlag = FavoritesReconciler.reconcile(favorites, apps)
        assertEquals(listOf("suspended"), viaFlag.hidden.map { it.packageName })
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
    private fun fav(pkg: String) = Favorite(pkg, "Main", pkg, 0L)
    private fun app(pkg: String) = AppEntry(pkg, "Main", pkg, 0L)

    @Test
    fun add_enforcesMaxSixAndRejectsDuplicates() {
        var list = emptyList<Favorite>()
        for (i in 1..6) {
            list = FavoriteListOps.add(list, app("p$i"))
            assertEquals(i, list.size)
        }
        assertEquals(6, list.size)
        assertEquals(list, FavoriteListOps.add(list, app("p7")))
        val duplicate = FavoriteListOps.add(FavoriteListOps.add(emptyList(), app("x")), app("x"))
        assertEquals(1, duplicate.size)
    }

    @Test
    fun toggle_addsRemovesAndReportsFull() {
        var list = (1..6).fold(emptyList<Favorite>()) { acc, i -> FavoriteListOps.add(acc, app("p$i")) }
        val full = FavoriteListOps.toggle(list, app("p7"))
        assertTrue(full.full)
        assertEquals(list, full.favorites)

        val removed = FavoriteListOps.toggle(list, app("p3"))
        assertEquals(5, removed.favorites.size)
        assertEquals(false, removed.added)
        assertEquals(false, removed.full)

        val added = FavoriteListOps.toggle(removed.favorites, app("p3"))
        assertTrue(added.added)
        assertEquals(6, added.favorites.size)
        assertEquals("p3", added.favorites.last().packageName)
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
}
