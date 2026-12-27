package app.paper.launcher

import app.paper.launcher.core.DecodeResult
import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.FavoritesCodec
import app.paper.launcher.core.FavoritesData
import app.paper.launcher.core.FavoritesRepository
import app.paper.launcher.core.FavoritesStorage
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class FavoritesRepositoryTest {
    private class FakeStorage(
        var primary: String? = null,
        var backup: String? = null,
    ) : FavoritesStorage {
        var writes = 0
        var throwOnRead = false
        var throwOnWrite = false

        override fun readPrimary(): String? {
            if (throwOnRead) throw IOException("read failure")
            return primary
        }

        override fun readBackup(): String? {
            if (throwOnRead) throw IOException("read failure")
            return backup
        }

        override fun write(text: String) {
            if (throwOnWrite) throw IOException("disk full")
            writes++
            primary = text
            backup = text
        }
    }

    private val data = FavoritesData(
        initialized = true,
        favorites = listOf(
            Favorite("pkg.phone", "Phone", "Phone", 0L),
            Favorite("pkg.maps", "Maps", "Maps", 0L),
        ),
    )

    @Test
    fun load_whenNothingSaved_returnsUninitializedEmpty() {
        val loaded = FavoritesRepository(FakeStorage()).load()
        assertFalse(loaded.initialized)
        assertTrue(loaded.favorites.isEmpty())
    }

    @Test
    fun saveThenLoad_roundTripsAndWritesBothCopies() {
        val storage = FakeStorage()
        val repo = FavoritesRepository(storage)
        repo.save(data)
        assertEquals(1, storage.writes)
        assertEquals(FavoritesCodec.encode(data), storage.primary)
        assertEquals(FavoritesCodec.encode(data), storage.backup)
        assertEquals(data, repo.load())
    }

    @Test
    fun load_damagedWrongTypePrimary_fallsBackToBackupAndHeals() {
        val storage = FakeStorage(primary = "{\"wrong\": \"type\"}", backup = FavoritesCodec.encode(data))
        val repo = FavoritesRepository(storage)
        assertEquals(data, repo.load())
        assertEquals(FavoritesCodec.encode(data), storage.primary)
    }

    @Test
    fun load_truncatedPrimaryWithNoReadableFavorites_fallsBackToBackup() {
        val truncated = "${FavoritesCodec.HEADER}\ninitialized=1\nfavorite=partial"
        val storage = FakeStorage(primary = truncated, backup = FavoritesCodec.encode(data))
        assertEquals(data, FavoritesRepository(storage).load())
    }

    @Test
    fun load_partialPrimaryWithReadableFavorites_keepsThemEvenIfBackupHasMore() {
        val partial = FavoritesCodec.encode(FavoritesData(true, listOf(data.favorites[0]))).trimEnd('\n') +
            "\nfavorite=broken"
        val storage = FakeStorage(primary = partial, backup = FavoritesCodec.encode(data))
        val loaded = FavoritesRepository(storage).load()
        assertEquals(listOf("pkg.phone"), loaded.favorites.map { it.packageName })
    }

    @Test
    fun load_validEmptyPrimaryWithCleanBackup_doesNotResurrectOldFavorites() {
        val empty = FavoritesCodec.encode(FavoritesData(true, emptyList()))
        val storage = FakeStorage(primary = empty, backup = FavoritesCodec.encode(data))
        val loaded = FavoritesRepository(storage).load()
        assertTrue(loaded.favorites.isEmpty())
        assertTrue(loaded.initialized)
    }

    @Test
    fun load_damagedPrimaryAndDamagedBackup_returnsEmptyWithoutCrashing() {
        val storage = FakeStorage(primary = "{not valid", backup = "also broken\nlines")
        val loaded = FavoritesRepository(storage).load()
        assertFalse(loaded.initialized)
        assertTrue(loaded.favorites.isEmpty())
    }

    @Test
    fun load_missingPrimaryValidBackup_usesBackup() {
        val storage = FakeStorage(primary = null, backup = FavoritesCodec.encode(data))
        assertEquals(data, FavoritesRepository(storage).load())
    }

    @Test
    fun load_withThrowingStorage_doesNotThrow() {
        val storage = FakeStorage().apply { throwOnRead = true }
        val loaded = FavoritesRepository(storage).load()
        assertFalse(loaded.initialized)
        assertTrue(loaded.favorites.isEmpty())
    }

    @Test
    fun save_withThrowingStorage_doesNotThrow() {
        val storage = FakeStorage().apply { throwOnWrite = true }
        FavoritesRepository(storage).save(data)
        assertNull(storage.primary)
    }

    @Test
    fun save_clampsToSixFavorites() {
        val storage = FakeStorage()
        val many = FavoritesData(true, (1..8).map { Favorite("p$it", "Main", "App $it", 0L) })
        FavoritesRepository(storage).save(many)
        val decoded = FavoritesCodec.decode(storage.primary) as DecodeResult.Valid
        assertEquals(6, decoded.data.favorites.size)
    }

    @Test
    fun editsPersistAcrossRepositoryInstancesAndStayWithinSix() {
        val storage = FakeStorage()
        val first = FavoritesRepository(storage)
        var list = emptyList<Favorite>()
        for (index in 1..6) {
            list = FavoriteListOps.add(
                list,
                AppEntry("pkg.$index", "Activity$index", "App $index", 0L),
            )
        }
        assertEquals(6, list.size)
        list = FavoriteListOps.replace(list, 2, AppEntry("pkg.new", "Main", "New", 0L))
        list = FavoriteListOps.move(list, 0, 4)
        list = FavoriteListOps.remove(list, list.first().key)
        assertEquals(5, list.size)
        first.save(FavoritesData(initialized = true, favorites = list))

        val reloaded = FavoritesRepository(storage).load()
        assertEquals(list, reloaded.favorites)
        assertTrue(reloaded.initialized)
        assertTrue(reloaded.favorites.size <= FavoriteListOps.MAX)
        assertEquals(list.map { it.key }.toSet().size, reloaded.favorites.size)
    }
}
