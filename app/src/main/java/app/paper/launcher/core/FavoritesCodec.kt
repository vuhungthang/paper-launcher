package app.paper.launcher.core

import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite
import java.util.Base64

data class FavoritesData(
    val initialized: Boolean,
    val favorites: List<Favorite>,
)

sealed interface DecodeResult {
    data class Valid(val data: FavoritesData) : DecodeResult
    data object Invalid : DecodeResult
}

object FavoritesCodec {
    const val HEADER = "paper-favorites-v1"

    private val encoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder: Base64.Decoder = Base64.getUrlDecoder()

    fun encode(data: FavoritesData): String {
        val builder = StringBuilder()
        builder.append(HEADER).append('\n')
        builder.append("initialized=").append(if (data.initialized) '1' else '0').append('\n')
        for (favorite in data.favorites.take(FavoriteListOps.MAX)) {
            builder.append("favorite=")
                .append(encodeField(favorite.packageName)).append('|')
                .append(encodeField(favorite.activityName)).append('|')
                .append(encodeField(favorite.label)).append('|')
                .append(favorite.userSerial).append('|')
                .append(if (favorite.isSystemApp) '1' else '0')
                .append('\n')
        }
        return builder.toString()
    }

    fun decode(text: String?): DecodeResult {
        if (text.isNullOrBlank()) return DecodeResult.Invalid
        val lines = text.split('\n').map { it.trimEnd('\r') }.filter { it.isNotEmpty() }
        if (lines.firstOrNull() != HEADER) return DecodeResult.Invalid

        var initializedSeen = false
        var initialized = false
        val favorites = ArrayList<Favorite>()
        val seenKeys = HashSet<AppKey>()

        for (line in lines.drop(1)) {
            when {
                line.startsWith("initialized=") -> {
                    if (initializedSeen) return DecodeResult.Invalid
                    initializedSeen = true
                    initialized = when (line.removePrefix("initialized=")) {
                        "1" -> true
                        "0" -> false
                        else -> return DecodeResult.Invalid
                    }
                }

                line.startsWith("favorite=") -> {
                    val parts = line.removePrefix("favorite=").split('|')
                    if (parts.size != 5) return DecodeResult.Invalid
                    val packageName = decodeField(parts[0]) ?: return DecodeResult.Invalid
                    val activityName = decodeField(parts[1]) ?: return DecodeResult.Invalid
                    val label = decodeField(parts[2]) ?: return DecodeResult.Invalid
                    val userSerial = parts[3].toLongOrNull() ?: return DecodeResult.Invalid
                    if (packageName.isEmpty() || activityName.isEmpty()) return DecodeResult.Invalid
                    val isSystem = when (parts[4]) {
                        "1" -> true
                        "0" -> false
                        else -> return DecodeResult.Invalid
                    }
                    val favorite = Favorite(
                        packageName = packageName,
                        activityName = activityName,
                        label = label,
                        userSerial = userSerial,
                        isSystemApp = isSystem,
                    )
                    if (seenKeys.add(favorite.key) && favorites.size < FavoriteListOps.MAX) {
                        favorites.add(favorite)
                    }
                }

                else -> return DecodeResult.Invalid
            }
        }

        if (!initializedSeen) return DecodeResult.Invalid
        return DecodeResult.Valid(FavoritesData(initialized = initialized, favorites = favorites))
    }

    private fun encodeField(value: String): String =
        encoder.encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decodeField(value: String): String? = try {
        String(decoder.decode(value), Charsets.UTF_8)
    } catch (_: IllegalArgumentException) {
        null
    }
}
