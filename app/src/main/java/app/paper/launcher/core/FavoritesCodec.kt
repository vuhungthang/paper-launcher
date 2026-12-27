package app.paper.launcher.core

import app.paper.launcher.model.AppKey
import app.paper.launcher.model.Favorite
import java.util.Base64

data class FavoritesData(
    val initialized: Boolean,
    val favorites: List<Favorite>,
)

sealed interface DecodeResult {
    data class Valid(
        val data: FavoritesData,
        val skippedMalformed: Boolean = false,
    ) : DecodeResult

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
        for (favorite in data.favorites.filter { it.userSerial >= 0 }.take(FavoriteListOps.MAX_STORED)) {
            builder.append("favorite=")
                .append(encodeField(LabelSanitizer.sanitize(favorite.packageName))).append('|')
                .append(encodeField(LabelSanitizer.sanitize(favorite.activityName))).append('|')
                .append(encodeField(LabelSanitizer.sanitize(favorite.label))).append('|')
                .append(favorite.userSerial).append('|')
                .append(if (favorite.isSystemApp) '1' else '0')
                .append('\n')
        }
        return builder.toString()
    }

    /**
     * Tolerant reader: the header must match, but individual malformed/unknown entries
     * are skipped so readable valid favorites survive; duplicates are dropped and the
     * list is capped at the stored bound (six visible plus remembered hidden entries).
     * Missing or wrong-type data is reported as [DecodeResult.Invalid].
     */
    fun decode(text: String?): DecodeResult {
        if (text.isNullOrBlank()) return DecodeResult.Invalid
        val lines = text.split('\n').map { it.trimEnd('\r') }.filter { it.isNotEmpty() }
        if (lines.firstOrNull() != HEADER) return DecodeResult.Invalid

        var initialized: Boolean? = null
        var sawFavoriteLine = false
        var skippedMalformed = false
        val favorites = ArrayList<Favorite>()
        val seenKeys = HashSet<AppKey>()

        for (line in lines.drop(1)) {
            when {
                line.startsWith("initialized=") -> {
                    when (line.removePrefix("initialized=").trim()) {
                        "1" -> initialized = true
                        "0" -> initialized = false
                        else -> skippedMalformed = true
                    }
                }

                line.startsWith("favorite=") -> {
                    sawFavoriteLine = true
                    val favorite = parseFavorite(line.removePrefix("favorite="))
                    if (favorite == null) {
                        skippedMalformed = true
                    } else if (seenKeys.add(favorite.key) && favorites.size < FavoriteListOps.MAX_STORED) {
                        favorites.add(favorite)
                    }
                }

                else -> {
                    // Unknown entries from other versions or stray data: skip, keep the rest.
                    skippedMalformed = true
                }
            }
        }

        if (initialized == null && !sawFavoriteLine) return DecodeResult.Invalid
        val resolvedInitialized = (initialized ?: true) || favorites.isNotEmpty()
        return DecodeResult.Valid(
            data = FavoritesData(initialized = resolvedInitialized, favorites = favorites),
            skippedMalformed = skippedMalformed,
        )
    }

    private fun parseFavorite(payload: String): Favorite? {
        val parts = payload.split('|')
        if (parts.size != 5) return null
        val packageName = decodeField(parts[0])?.let { LabelSanitizer.sanitize(it) } ?: return null
        val activityName = decodeField(parts[1])?.let { LabelSanitizer.sanitize(it) } ?: return null
        val label = decodeField(parts[2])?.let { LabelSanitizer.sanitize(it) } ?: return null
        val userSerial = parts[3].toLongOrNull() ?: return null
        if (userSerial < 0) return null
        if (packageName.isEmpty() || activityName.isEmpty()) return null
        val isSystem = when (parts[4]) {
            "1" -> true
            "0" -> false
            else -> return null
        }
        return Favorite(
            packageName = packageName,
            activityName = activityName,
            label = label,
            userSerial = userSerial,
            isSystemApp = isSystem,
        )
    }

    private fun encodeField(value: String): String =
        encoder.encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decodeField(value: String): String? = try {
        String(decoder.decode(value), Charsets.UTF_8)
    } catch (_: IllegalArgumentException) {
        null
    }
}
