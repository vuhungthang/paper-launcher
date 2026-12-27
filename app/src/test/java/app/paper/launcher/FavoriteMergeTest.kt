package app.paper.launcher

import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.FavoriteMerge
import app.paper.launcher.core.FavoritesReconciler
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteMergeTest {
    private fun favorite(pkg: String, label: String = pkg, system: Boolean = false) =
        Favorite(pkg, "Main", label, 0L, isSystemApp = system)

    @Test
    fun mergeByKeyPreservesUserEditsAndUpdatesRefreshedLabels() {
        val current = listOf(
            favorite("b", "B renamed by user"),
            favorite("a", "Old A"),
            favorite("user.added", "Added during load"),
        )
        val refreshed = listOf(
            favorite("a", "New A", system = true),
            favorite("b", "B renamed by user"),
            favorite("removed.by.user", "Should not return"),
        )
        val merged = FavoriteMerge.mergeByKey(current, refreshed)
        assertEquals(
            listOf("b", "a", "user.added"),
            merged.map { it.packageName },
        )
        assertEquals(
            listOf("B renamed by user", "New A", "Added during load"),
            merged.map { it.label },
        )
        assertTrue(merged[1].isSystemApp)
        assertFalse(merged.any { it.packageName == "removed.by.user" })
    }

    @Test
    fun mergeByKeyReturnsCurrentWhenNothingReallyChanged() {
        val current = listOf(favorite("a", "Alpha"), favorite("b", "Beta"))
        val refreshed = listOf(favorite("b", "Beta"), favorite("a", "Alpha"))
        assertSame(current, FavoriteMerge.mergeByKey(current, refreshed))
    }

    @Test
    fun syncReconcileAfterRemoveThenAddUsesUpdatedSixLimitImmediately() {
        val favorites = (1..6).map { favorite("p$it", "App $it") }
        val apps = (1..7).map { AppEntry("p$it", "Main", "App $it", 0L) }
        val appsByKey = apps.associateBy { it.key }
        val initialKeys = FavoritesReconciler.reconcile(
            favorites = favorites,
            apps = emptyList(),
            appsByKey = appsByKey,
        ).visible.map { it.key }.toSet()
        assertEquals(6, initialKeys.size)

        val afterRemove = FavoriteListOps.remove(favorites, AppKey("p3", "Main", 0L))
        val visibleAfterRemove = FavoritesReconciler.reconcile(
            favorites = afterRemove,
            apps = emptyList(),
            appsByKey = appsByKey,
        ).visible
        assertEquals(5, visibleAfterRemove.size)
        val visibleKeysAfterRemove = visibleAfterRemove.map { it.key }.toSet()

        val addedEntry = apps.first { it.packageName == "p7" }
        val afterAdd = FavoriteListOps.add(afterRemove, addedEntry, visibleKeysAfterRemove)
        val visibleAfterAdd = FavoritesReconciler.reconcile(
            favorites = afterAdd,
            apps = emptyList(),
            appsByKey = appsByKey,
        ).visible
        assertEquals(6, visibleAfterAdd.size)
        assertTrue(visibleAfterAdd.any { it.packageName == "p7" })
    }
}
