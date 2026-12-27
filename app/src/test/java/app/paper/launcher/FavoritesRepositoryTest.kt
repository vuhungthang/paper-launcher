package app.paper.launcher

import app.paper.launcher.core.FavoritesCodec
import app.paper.launcher.core.FavoritesData
import app.paper.launcher.core.FavoritesRepository
import app.paper.launcher.core.FavoritesStorage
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
    fun load_damagedPrimary_fallsBackToBackupAndHeals() {
        val storage = FakeStorage(primary = "corrupted!!!", backup = FavoritesCodec.encode(data))
        val repo = FavoritesRepository(storage)
        val loaded = repo.load()
        assertEquals(data, loaded)
        assertEquals(FavoritesCodec.encode(data), storage.primary)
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
        val decoded = FavoritesCodec.decode(storage.primary) as app.paper.launcher.core.DecodeResult.Valid
        assertEquals(6, decoded.data.favorites.size)
    }
}
