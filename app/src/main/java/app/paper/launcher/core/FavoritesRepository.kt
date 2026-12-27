package app.paper.launcher.core

interface FavoritesStorage {
    fun readPrimary(): String?
    fun readBackup(): String?
    fun write(text: String)
}

sealed interface FavoritesLoadOutcome {
    data class Loaded(val data: FavoritesData) : FavoritesLoadOutcome
    data object ReadFailed : FavoritesLoadOutcome
}

class FavoritesRepository(private val storage: FavoritesStorage) {
    fun loadOutcome(): FavoritesLoadOutcome {
        var readFailed = false
        val primaryText = try {
            storage.readPrimary()
        } catch (_: Throwable) {
            readFailed = true
            null
        }
        val backupText = try {
            storage.readBackup()
        } catch (_: Throwable) {
            readFailed = true
            null
        }
        val primary = FavoritesCodec.decode(primaryText)
        val backup = FavoritesCodec.decode(backupText)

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

        if (readFailed) return FavoritesLoadOutcome.ReadFailed
        return FavoritesLoadOutcome.Loaded(FavoritesData(initialized = false, favorites = emptyList()))
    }

    fun load(): FavoritesData = when (val outcome = loadOutcome()) {
        is FavoritesLoadOutcome.Loaded -> outcome.data
        FavoritesLoadOutcome.ReadFailed -> FavoritesData(initialized = false, favorites = emptyList())
    }

    private fun heal(data: FavoritesData) {
        runCatching { storage.write(FavoritesCodec.encode(data)) }
    }

    fun save(data: FavoritesData) {
        val clean = FavoritesData(
            initialized = data.initialized,
            favorites = data.favorites.filter { it.userSerial >= 0 }.take(FavoriteListOps.MAX_STORED),
        )
        runCatching { storage.write(FavoritesCodec.encode(clean)) }
    }
}
