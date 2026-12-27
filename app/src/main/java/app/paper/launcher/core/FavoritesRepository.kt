package app.paper.launcher.core

sealed interface StorageRead {
    data object Missing : StorageRead
    data object Unreadable : StorageRead
    data class Content(val text: String) : StorageRead
}

interface FavoritesStorage {
    fun readPrimary(): StorageRead
    fun readBackup(): StorageRead
    fun write(text: String): Boolean
}

sealed interface FavoritesLoadOutcome {
    data class Loaded(
        val data: FavoritesData,
        val storageReadable: Boolean = true,
    ) : FavoritesLoadOutcome

    data object Unreadable : FavoritesLoadOutcome
}

class FavoritesRepository(private val storage: FavoritesStorage) {
    fun loadOutcome(): FavoritesLoadOutcome {
        val primaryRead = safeRead { storage.readPrimary() }
        val backupRead = safeRead { storage.readBackup() }

        if (primaryRead is StorageRead.Missing && backupRead is StorageRead.Missing) {
            return FavoritesLoadOutcome.Loaded(
                data = FavoritesData(initialized = false, favorites = emptyList()),
                storageReadable = true,
            )
        }
        if (primaryRead is StorageRead.Unreadable && backupRead is StorageRead.Unreadable) {
            return FavoritesLoadOutcome.Unreadable
        }

        val primary = FavoritesCodec.decode((primaryRead as? StorageRead.Content)?.text)
        val backup = FavoritesCodec.decode((backupRead as? StorageRead.Content)?.text)

        val unreadable = primaryRead is StorageRead.Unreadable || backupRead is StorageRead.Unreadable
        if (unreadable) {
            val readableData = when {
                primary is DecodeResult.Valid -> primary.data
                backup is DecodeResult.Valid -> backup.data
                else -> null
            }
            return if (readableData != null) {
                FavoritesLoadOutcome.Loaded(data = readableData, storageReadable = false)
            } else {
                FavoritesLoadOutcome.Unreadable
            }
        }

        if (primary is DecodeResult.Valid) {
            if (primary.skippedMalformed) {
                val backupValid = backup as? DecodeResult.Valid
                if (backupValid != null &&
                    (backupValid.data.favorites.size > primary.data.favorites.size ||
                        primary.data.favorites.isEmpty())
                ) {
                    heal(backupValid.data)
                    return FavoritesLoadOutcome.Loaded(backupValid.data)
                }
                heal(primary.data)
            }
            return FavoritesLoadOutcome.Loaded(primary.data)
        }

        if (backup is DecodeResult.Valid) {
            heal(backup.data)
            return FavoritesLoadOutcome.Loaded(backup.data)
        }

        return FavoritesLoadOutcome.Loaded(
            data = FavoritesData(initialized = false, favorites = emptyList()),
            storageReadable = true,
        )
    }

    private fun safeRead(block: () -> StorageRead): StorageRead = try {
        block()
    } catch (_: Throwable) {
        StorageRead.Unreadable
    }

    fun load(): FavoritesData = when (val outcome = loadOutcome()) {
        is FavoritesLoadOutcome.Loaded -> outcome.data
        FavoritesLoadOutcome.Unreadable -> FavoritesData(initialized = false, favorites = emptyList())
    }

    private fun heal(data: FavoritesData) {
        runCatching { storage.write(FavoritesCodec.encode(data)) }
    }

    fun save(data: FavoritesData): Boolean {
        val clean = FavoritesData(
            initialized = data.initialized,
            favorites = data.favorites.filter { it.userSerial >= 0 }.take(FavoriteListOps.MAX_STORED),
        )
        return runCatching { storage.write(FavoritesCodec.encode(clean)) }.getOrDefault(false)
    }
}
