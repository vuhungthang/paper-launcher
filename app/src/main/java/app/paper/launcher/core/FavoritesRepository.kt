package app.paper.launcher.core

interface FavoritesStorage {
    fun readPrimary(): String?
    fun readBackup(): String?
    fun write(text: String)
}

class FavoritesRepository(private val storage: FavoritesStorage) {
    fun load(): FavoritesData {
        val primaryText = runCatching { storage.readPrimary() }.getOrNull()
        val primary = FavoritesCodec.decode(primaryText)
        val backupText = runCatching { storage.readBackup() }.getOrNull()
        val backup = FavoritesCodec.decode(backupText)

        if (primary is DecodeResult.Valid) {
            val lostEverything = primary.skippedMalformed && primary.data.favorites.isEmpty()
            if (lostEverything && backup is DecodeResult.Valid) {
                heal(backup.data)
                return backup.data
            }
            if (primary.skippedMalformed) {
                heal(primary.data)
            }
            return primary.data
        }

        if (backup is DecodeResult.Valid) {
            heal(backup.data)
            return backup.data
        }

        return FavoritesData(initialized = false, favorites = emptyList())
    }

    private fun heal(data: FavoritesData) {
        runCatching { storage.write(FavoritesCodec.encode(data)) }
    }

    fun save(data: FavoritesData) {
        val clean = FavoritesData(
            initialized = data.initialized,
            favorites = data.favorites.take(FavoriteListOps.MAX),
        )
        runCatching { storage.write(FavoritesCodec.encode(clean)) }
    }
}
