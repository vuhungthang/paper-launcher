package app.paper.launcher

import app.paper.launcher.core.DecodeResult
import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.FavoritesCodec
import app.paper.launcher.core.FavoritesData
import app.paper.launcher.core.FavoritesLoadOutcome
import app.paper.launcher.core.FavoritesRepository
import app.paper.launcher.core.FavoritesStorage
import app.paper.launcher.core.LabelSanitizer
import app.paper.launcher.core.StorageRead
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.Favorite
import app.paper.launcher.platform.FileFavoriteStorage
import java.io.File
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesRepositoryTest {
    private class FakeStorage(
        var primary: String? = null,
        var backup: String? = null,
        var unreadablePrimary: Boolean = false,
        var unreadableBackup: Boolean = false,
    ) : FavoritesStorage {
        var writes = 0
        var throwOnRead = false
        var throwOnWrite = false
        var failBackupWrite = false

        override fun readPrimary(): StorageRead {
            if (throwOnRead || unreadablePrimary) return StorageRead.Unreadable
            return primary?.let { StorageRead.Content(it) } ?: StorageRead.Missing
        }

        override fun readBackup(): StorageRead {
            if (throwOnRead || unreadableBackup) return StorageRead.Unreadable
            return backup?.let { StorageRead.Content(it) } ?: StorageRead.Missing
        }

        override fun write(text: String): Boolean {
            if (throwOnWrite) return false
            writes++
            primary = text
            if (!failBackupWrite) backup = text
            return true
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
    fun load_partialPrimaryWithFewerFavorites_prefersMoreCompleteBackupAndHealsBoth() {
        val partial = FavoritesCodec.encode(FavoritesData(true, listOf(data.favorites[0]))).trimEnd('\n') +
            "\nfavorite=broken"
        val fullText = FavoritesCodec.encode(data)
        val storage = FakeStorage(primary = partial, backup = fullText)
        val loaded = FavoritesRepository(storage).load()
        assertEquals(data.favorites, loaded.favorites)
        assertEquals(fullText, storage.primary)
        assertEquals(fullText, storage.backup)
    }

    @Test
    fun load_partialPrimaryWithMoreFavoritesThanBackup_keepsPrimaryAndHealsBackup() {
        val partial = FavoritesCodec.encode(data).trimEnd('\n') + "\nfavorite=broken"
        val backupOnlyOne = FavoritesCodec.encode(FavoritesData(true, listOf(data.favorites[0])))
        val storage = FakeStorage(primary = partial, backup = backupOnlyOne)
        val loaded = FavoritesRepository(storage).load()
        assertEquals(data.favorites, loaded.favorites)
        val healed = FavoritesCodec.encode(data)
        assertEquals(healed, storage.primary)
        assertEquals(healed, storage.backup)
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
    fun load_withThrowingStorage_doesNotThrowAndLaterLoadStillWorks() {
        val storage = FakeStorage().apply { throwOnRead = true }
        val repo = FavoritesRepository(storage)
        val failed = repo.load()
        assertFalse(failed.initialized)
        assertTrue(failed.favorites.isEmpty())

        storage.throwOnRead = false
        repo.save(data)
        assertEquals(data, repo.load())
    }

    @Test
    fun loadOutcome_bothReadsUnreadableThenRecoverWithoutWriting() {
        val storage = FakeStorage(
            primary = FavoritesCodec.encode(data),
            backup = FavoritesCodec.encode(data),
            unreadablePrimary = true,
            unreadableBackup = true,
        )
        val repo = FavoritesRepository(storage)
        assertEquals(FavoritesLoadOutcome.Unreadable, repo.loadOutcome())
        assertEquals(0, storage.writes)

        val fallback = repo.load()
        assertFalse(fallback.initialized)
        assertTrue(fallback.favorites.isEmpty())

        storage.unreadablePrimary = false
        storage.unreadableBackup = false
        val retried = repo.loadOutcome()
        assertTrue(retried is FavoritesLoadOutcome.Loaded)
        retried as FavoritesLoadOutcome.Loaded
        assertTrue(retried.storageReadable)
        assertEquals(data, retried.data)
        assertEquals(0, storage.writes)
    }

    @Test
    fun loadOutcome_primaryUnreadableGoodBackupReadsBackupReadOnlyWithoutHealing() {
        val backupText = FavoritesCodec.encode(data)
        val storage = FakeStorage(
            primary = "unreadable primary text",
            backup = backupText,
            unreadablePrimary = true,
        )
        val repo = FavoritesRepository(storage)
        val outcome = repo.loadOutcome() as FavoritesLoadOutcome.Loaded
        assertEquals(data, outcome.data)
        assertFalse(outcome.storageReadable)
        assertEquals(0, storage.writes)
        assertEquals("unreadable primary text", storage.primary)
        assertEquals(backupText, storage.backup)
    }

    @Test
    fun loadOutcome_primaryValidBackupUnreadableUsesPrimaryReadOnly() {
        val primaryText = FavoritesCodec.encode(data)
        val storage = FakeStorage(primary = primaryText, backup = null, unreadableBackup = true)
        val outcome = FavoritesRepository(storage).loadOutcome() as FavoritesLoadOutcome.Loaded
        assertEquals(data, outcome.data)
        assertFalse(outcome.storageReadable)
        assertEquals(0, storage.writes)
    }

    @Test
    fun loadOutcome_firstStartBothMissingIsHealthyUninitialized() {
        val storage = FakeStorage()
        val outcome = FavoritesRepository(storage).loadOutcome() as FavoritesLoadOutcome.Loaded
        assertFalse(outcome.data.initialized)
        assertTrue(outcome.data.favorites.isEmpty())
        assertTrue(outcome.storageReadable)
        assertEquals(0, storage.writes)
    }

    @Test
    fun loadOutcome_corruptPrimaryGoodBackupHealsBoth() {
        val encoded = FavoritesCodec.encode(data)
        val storage = FakeStorage(primary = "{not valid", backup = encoded)
        val outcome = FavoritesRepository(storage).loadOutcome() as FavoritesLoadOutcome.Loaded
        assertEquals(data, outcome.data)
        assertTrue(outcome.storageReadable)
        assertEquals(1, storage.writes)
        assertEquals(encoded, storage.primary)
        assertEquals(encoded, storage.backup)
    }

    @Test
    fun load_cleanPrimaryMissingBackupRewritesBackupOnce() {
        val encoded = FavoritesCodec.encode(data)
        val storage = FakeStorage(primary = encoded, backup = null)
        val repo = FavoritesRepository(storage)
        assertEquals(data, repo.load())
        assertEquals(1, storage.writes)
        assertEquals(encoded, storage.primary)
        assertEquals(encoded, storage.backup)

        assertEquals(data, repo.load())
        assertEquals(1, storage.writes)
    }

    @Test
    fun load_cleanPrimaryCorruptBackupRewritesBackupOnce() {
        val encoded = FavoritesCodec.encode(data)
        val storage = FakeStorage(primary = encoded, backup = "{broken")
        val repo = FavoritesRepository(storage)
        assertEquals(data, repo.load())
        assertEquals(1, storage.writes)
        assertEquals(encoded, storage.primary)
        assertEquals(encoded, storage.backup)

        assertEquals(data, repo.load())
        assertEquals(1, storage.writes)
    }

    @Test
    fun load_validEmptyPrimaryWithCleanBackup_doesNotResurrectOldFavorites() {
        val empty = FavoritesCodec.encode(FavoritesData(true, emptyList()))
        val storage = FakeStorage(primary = empty, backup = FavoritesCodec.encode(data))
        val loaded = FavoritesRepository(storage).load()
        assertTrue(loaded.favorites.isEmpty())
        assertTrue(loaded.initialized)
        assertEquals(0, storage.writes)
    }

    @Test
    fun save_exceptionDoesNotStopLaterSaves() {
        val storage = FakeStorage().apply { throwOnWrite = true }
        val repo = FavoritesRepository(storage)
        assertFalse(repo.save(data))
        assertNull(storage.primary)

        storage.throwOnWrite = false
        val later = FavoritesData(true, listOf(Favorite("pkg.later", "Main", "Later", 0L)))
        assertTrue(repo.save(later))
        assertEquals(later, repo.load())
    }

    @Test
    fun save_primaryWriteFailureReturnsFalseWithoutChangingCopies() {
        val storage = FakeStorage(primary = "old-primary", backup = "old-backup").apply {
            throwOnWrite = true
        }
        val repo = FavoritesRepository(storage)
        assertFalse(repo.save(data))
        assertEquals("old-primary", storage.primary)
        assertEquals("old-backup", storage.backup)
        assertEquals(0, storage.writes)
    }

    @Test
    fun save_backupWriteFailureAfterGoodPrimaryStillSucceeds() {
        val storage = FakeStorage(primary = "old-primary", backup = "old-backup").apply {
            failBackupWrite = true
        }
        val repo = FavoritesRepository(storage)
        assertTrue(repo.save(data))
        assertEquals(FavoritesCodec.encode(data), storage.primary)
        assertEquals("old-backup", storage.backup)
        assertEquals(1, storage.writes)
    }

    @Test
    fun save_failureFollowedByGoodSaveTriesAgainWithoutEndlessRetry() {
        val storage = FakeStorage().apply { throwOnWrite = true }
        val repo = FavoritesRepository(storage)
        assertFalse(repo.save(data))
        assertEquals(0, storage.writes)
        assertNull(storage.primary)

        storage.throwOnWrite = false
        assertTrue(repo.save(data))
        assertEquals(1, storage.writes)
        assertEquals(data, repo.load())
    }

    @Test
    fun save_clampsToStoredBoundAndKeepsHiddenEntries() {
        val storage = FakeStorage()
        val many = FavoritesData(true, (1..(FavoriteListOps.MAX_STORED + 4)).map { Favorite("p$it", "Main", "App $it", 0L) })
        FavoritesRepository(storage).save(many)
        val decoded = FavoritesCodec.decode(storage.primary) as DecodeResult.Valid
        assertEquals(FavoriteListOps.MAX_STORED, decoded.data.favorites.size)

        val eight = FavoritesData(true, (1..8).map { Favorite("h$it", "Main", "App $it", 0L) })
        FavoritesRepository(storage).save(eight)
        assertEquals(eight, FavoritesRepository(storage).load())
    }

    @Test
    fun save_dropsNegativeUserIds() {
        val storage = FakeStorage()
        val mixed = FavoritesData(
            true,
            listOf(
                Favorite("pkg.good", "Main", "Good", 0L),
                Favorite("pkg.neg", "Main", "Neg", -1L),
            ),
        )
        FavoritesRepository(storage).save(mixed)
        val loaded = FavoritesRepository(storage).load()
        assertEquals(listOf("pkg.good"), loaded.favorites.map { it.packageName })
    }

    @Test
    fun editsPersistAcrossRepositoryInstancesAndStayWithinSixVisible() {
        val storage = FakeStorage()
        val first = FavoritesRepository(storage)
        var list = emptyList<Favorite>()
        val visibleKeys = HashSet<app.paper.launcher.model.AppKey>()
        for (index in 1..6) {
            val entry = AppEntry("pkg.$index", "Activity$index", "App $index", 0L)
            list = FavoriteListOps.add(list, entry, visibleKeys)
            visibleKeys.add(entry.key)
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
        assertTrue(reloaded.favorites.size <= FavoriteListOps.MAX_STORED)
        assertEquals(list.map { it.key }.toSet().size, reloaded.favorites.size)
    }
}

class FileFavoriteStorageTest {
    @Test
    fun readCapped_readsBoundedFileAndRejectsOversizedFile() {
        val dir = Files.createTempDirectory("paper-favorites-test").toFile()
        try {
            val small = File(dir, "favorites.v1")
            val content = "paper-favorites-v1\ninitialized=1\n"
            small.writeBytes(content.toByteArray(Charsets.UTF_8))
            assertEquals(content, FileFavoriteStorage.readCapped(small))

            val atCap = File(dir, "at-cap")
            atCap.writeBytes(ByteArray(FileFavoriteStorage.MAX_SAVED_FILE_BYTES) { 'a'.code.toByte() })
            assertEquals(
                FileFavoriteStorage.MAX_SAVED_FILE_BYTES,
                FileFavoriteStorage.readCapped(atCap)?.length,
            )

            val overCap = File(dir, "over-cap")
            overCap.writeBytes(ByteArray(FileFavoriteStorage.MAX_SAVED_FILE_BYTES + 1) { 'a'.code.toByte() })
            assertNull(FileFavoriteStorage.readCapped(overCap))

            overCap.writeBytes(ByteArray(1025) { 'a'.code.toByte() })
            assertNull(FileFavoriteStorage.readCapped(overCap, maxBytes = 1024))
            assertEquals(1025, FileFavoriteStorage.readCapped(overCap, maxBytes = 1025)?.length)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun readStorage_distinguishesMissingContentAndUnreadable() {
        val dir = Files.createTempDirectory("paper-storage-test").toFile()
        try {
            val missing = File(dir, "missing")
            assertEquals(StorageRead.Missing, FileFavoriteStorage.readStorage(missing))

            val content = File(dir, "content")
            content.writeText("paper-favorites-v1\ninitialized=1\n")
            assertEquals(
                StorageRead.Content("paper-favorites-v1\ninitialized=1\n"),
                FileFavoriteStorage.readStorage(content),
            )

            val oversized = File(dir, "oversized")
            oversized.writeBytes(ByteArray(FileFavoriteStorage.MAX_SAVED_FILE_BYTES + 1) { 'a'.code.toByte() })
            assertEquals(StorageRead.Unreadable, FileFavoriteStorage.readStorage(oversized))
            assertEquals(StorageRead.Unreadable, FileFavoriteStorage.readStorage(dir))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun readStorage_onlyNoSuchFileIsMissingWhilePermissionAndIoFailuresAreUnreadable() {
        val dir = Files.createTempDirectory("paper-storage-attrs-fail").toFile()
        try {
            val file = File(dir, "favorites.v1")
            assertEquals(
                StorageRead.Missing,
                FileFavoriteStorage.readStorage(file, attributes = { throw NoSuchFileException(file.path) }),
            )
            assertEquals(
                StorageRead.Unreadable,
                FileFavoriteStorage.readStorage(file, attributes = { throw AccessDeniedException(file.path) }),
            )
            assertEquals(
                StorageRead.Unreadable,
                FileFavoriteStorage.readStorage(file, attributes = { throw IOException("io failure") }),
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun maximumEncodedFavoritesListIsReadableThroughFileStorage() {
        val dir = Files.createTempDirectory("paper-max-favorites").toFile()
        try {
            val favorites = (0 until FavoriteListOps.MAX_STORED).map { index ->
                val packageEmoji = String(Character.toChars(0x1F600 + index))
                val activityEmoji = String(Character.toChars(0x1F700 + index))
                Favorite(
                    packageName = packageEmoji.repeat(FavoritesCodec.MAX_IDENTIFIER_CODE_POINTS),
                    activityName = activityEmoji.repeat(FavoritesCodec.MAX_IDENTIFIER_CODE_POINTS),
                    label = packageEmoji.repeat(LabelSanitizer.MAX_CODE_POINTS),
                    userSerial = Long.MAX_VALUE,
                    isSystemApp = true,
                )
            }
            val encoded = FavoritesCodec.encode(FavoritesData(initialized = true, favorites = favorites))
            assertTrue("worst case should exceed the old 64 KiB cap", encoded.length > 64 * 1024)
            assertTrue(
                "encoded=${encoded.length} limit=${FileFavoriteStorage.MAX_SAVED_FILE_BYTES}",
                encoded.length <= FileFavoriteStorage.MAX_SAVED_FILE_BYTES,
            )

            val primary = File(dir, "favorites.v1")
            val backup = File(dir, "favorites.v1.bak")
            assertTrue(FileFavoriteStorage.writeFiles(primary, backup, encoded))
            val primaryRead = FileFavoriteStorage.readStorage(primary) as StorageRead.Content
            val backupRead = FileFavoriteStorage.readStorage(backup) as StorageRead.Content
            assertEquals(encoded, primaryRead.text)
            assertEquals(encoded, backupRead.text)
            val decoded = FavoritesCodec.decode(primaryRead.text) as DecodeResult.Valid
            assertEquals(FavoriteListOps.MAX_STORED, decoded.data.favorites.size)
            assertEquals(favorites.map { it.key }, decoded.data.favorites.map { it.key })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun writeFiles_primaryFailureReturnsFalseAndLeavesBackupUntouched() {
        val dir = Files.createTempDirectory("paper-write-primary-fail").toFile()
        try {
            val primary = File(dir, "favorites.v1")
            val backup = File(dir, "favorites.v1.bak")
            backup.writeText("old-backup")
            val primaryTempBlocker = File(dir, "favorites.v1.tmp").apply { mkdirs() }

            assertFalse(FileFavoriteStorage.writeFiles(primary, backup, "new-primary"))
            assertFalse(primary.exists())
            assertEquals("old-backup", backup.readText())
            assertTrue(primaryTempBlocker.isDirectory)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun writeFiles_backupFailureReturnsTrueAfterPrimaryWrite() {
        val dir = Files.createTempDirectory("paper-write-backup-fail").toFile()
        try {
            val primary = File(dir, "favorites.v1")
            val backup = File(dir, "favorites.v1.bak")
            val backupTempBlocker = File(dir, "favorites.v1.bak.tmp").apply { mkdirs() }

            assertTrue(FileFavoriteStorage.writeFiles(primary, backup, "new-primary"))
            assertEquals("new-primary", primary.readText())
            assertFalse(backup.exists())
            assertTrue(backupTempBlocker.isDirectory)
        } finally {
            dir.deleteRecursively()
        }
    }
}
