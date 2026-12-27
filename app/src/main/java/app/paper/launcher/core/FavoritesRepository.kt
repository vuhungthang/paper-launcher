package app.paper.launcher.core

interface FavoritesStorage {
    fun readPrimary(): String?
    fun readBackup(): String?
    fun write(text: String)
}

class FavoritesRepository(private val storage: FavoritesStorage) {
    fun load(): FavoritesData {
        val primary = runCatching { storage.readPrimary() }.getOrNull()
        when (val decoded = FavoritesCodec.decode(primary)) {
            is DecodeResult.Valid -> return decoded.data
            DecodeResult.Invalid -> Unit
        }

        val backup = runCatching { storage.readBackup() }.getOrNull()
        when (val decoded = FavoritesCodec.decode(backup)) {
            is DecodeResult.Valid -> {
                runCatching { storage.write(FavoritesCodec.encode(decoded.data)) }
                return decoded.data
            }

            DecodeResult.Invalid -> Unit
        }

        return FavoritesData(initialized = false, favorites = emptyList())
    }

    fun save(data: FavoritesData) {
        val clean = FavoritesData(
            initialized = data.initialized,
            favorites = data.favorites.take(FavoriteListOps.MAX),
        )
        runCatching { storage.write(FavoritesCodec.encode(clean)) }
    }
}
