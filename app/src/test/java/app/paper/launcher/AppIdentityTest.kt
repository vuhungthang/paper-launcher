package app.paper.launcher

import app.paper.launcher.core.AppAlphabet
import app.paper.launcher.core.AppSearch
import app.paper.launcher.core.DecodeResult
import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.FavoritesCodec
import app.paper.launcher.core.FavoritesData
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIdentityTest {
    private fun app(
        pkg: String,
        activity: String,
        label: String,
        serial: Long = 0L,
    ) = AppEntry(pkg, activity, label, serial)

    @Test
    fun sameLabelDifferentPackagesAreIndependent() {
        val first = app("com.a.notes", "Main", "Notes")
        val second = app("com.b.notes", "Main", "Notes")
        assertNotEquals(first.key, second.key)
        assertNotEquals(first.key as Any, second.key as Any)

        val grouped = AppAlphabet.group(listOf(first, second)).flatMap { it.apps }
        assertEquals(listOf("com.a.notes", "com.b.notes"), grouped.map { it.packageName })
        assertEquals(2, AppSearch.filter(listOf(first, second), "notes").size)

        val both = FavoriteListOps.add(FavoriteListOps.add(emptyList(), first, emptySet()), second, setOf(first.key))
        assertEquals(2, both.size)
        val afterRemove = FavoriteListOps.remove(both, first.key)
        assertEquals(listOf(second.key), afterRemove.map { it.key })

        val afterToggleFirst = FavoriteListOps.toggle(both, first, both.map { it.key }.toSet())
        assertFalse(afterToggleFirst.added)
        assertEquals(listOf(second.key), afterToggleFirst.favorites.map { it.key })
    }

    @Test
    fun samePackageWithTwoLauncherEntriesAreIndependent() {
        val first = app("com.example.two", "EntryOne", "Two")
        val second = app("com.example.two", "EntryTwo", "Two")
        assertNotEquals(first.key, second.key)

        val grouped = AppAlphabet.group(listOf(first, second)).flatMap { it.apps }
        assertEquals(listOf("EntryOne", "EntryTwo"), grouped.map { it.activityName })
        assertEquals(2, AppSearch.filter(listOf(first, second), "two").size)

        var favorites = FavoriteListOps.add(emptyList(), first, emptySet())
        favorites = FavoriteListOps.add(favorites, second, setOf(first.key))
        assertEquals(2, favorites.size)

        // Replacing one entry with a new app leaves the other entry intact.
        val replaced = FavoriteListOps.replace(favorites, 0, app("com.new.app", "Main", "New"))
        assertEquals(
            listOf("com.new.app", "com.example.two"),
            replaced.map { it.packageName },
        )
        assertEquals(listOf("Main", "EntryTwo"), replaced.map { it.activityName })

        val roundTrip = FavoritesCodec.decode(
            FavoritesCodec.encode(FavoritesData(true, favorites))
        ) as DecodeResult.Valid
        assertEquals(favorites, roundTrip.data.favorites)
        val afterRemoveFirst = FavoriteListOps.remove(favorites, first.key)
        assertEquals(listOf(second.key), afterRemoveFirst.map { it.key })
    }

    @Test
    fun samePackageAndActivityInTwoUsersAreIndependent() {
        val personal = app("com.example.chat", "Main", "Chat", serial = 0L)
        val work = app("com.example.chat", "Main", "Chat", serial = 10L)
        assertNotEquals(personal.key, work.key)

        val grouped = AppAlphabet.group(listOf(work, personal)).flatMap { it.apps }
        assertEquals(listOf(0L, 10L), grouped.map { it.userSerial })

        var favorites = FavoriteListOps.add(emptyList(), personal, emptySet())
        favorites = FavoriteListOps.add(favorites, work, setOf(personal.key))
        assertEquals(2, favorites.size)
        val afterRemovePersonal = FavoriteListOps.remove(favorites, personal.key)
        assertEquals(listOf(work.key), afterRemovePersonal.map { it.key })
        val afterRemoveWork = FavoriteListOps.remove(favorites, work.key)
        assertEquals(listOf(personal.key), afterRemoveWork.map { it.key })

        val roundTrip = FavoritesCodec.decode(
            FavoritesCodec.encode(FavoritesData(true, favorites))
        ) as DecodeResult.Valid
        assertEquals(favorites, roundTrip.data.favorites)
    }

    @Test
    fun favoriteIdentityKeepsPackageClassAndUser() {
        val favorite = Favorite("com.example.app", "com.example.app.Main", "App", 10L)
        assertEquals("com.example.app", favorite.key.packageName)
        assertEquals("com.example.app.Main", favorite.key.activityName)
        assertEquals(10L, favorite.key.userSerial)
        assertNotEquals(favorite.key, Favorite("com.example.app", "com.example.app.Other", "App", 10L).key)
        assertNotEquals(favorite.key, Favorite("com.example.app", "com.example.app.Main", "App", 0L).key)
        assertNotEquals(favorite.key, Favorite("com.example.other", "com.example.app.Main", "App", 10L).key)
        assertTrue(favorite.key == Favorite("com.example.app", "com.example.app.Main", "App", 10L).key)
    }

    @Test
    fun uninstallIsNotOfferedUntilSystemStateIsKnown() {
        val userApp = AppEntry("pkg.user", "Main", "User", 0L, isSystemApp = false)
        assertFalse(userApp.canOfferUninstall(systemStateKnown = false))
        assertTrue(userApp.canOfferUninstall(systemStateKnown = true))

        val systemApp = userApp.copy(isSystemApp = true)
        assertFalse(systemApp.canOfferUninstall(systemStateKnown = false))
        assertFalse(systemApp.canOfferUninstall(systemStateKnown = true))
    }
}
