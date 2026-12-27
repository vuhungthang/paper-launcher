package app.paper.launcher.core

import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.Favorite
import app.paper.launcher.model.toFavorite
import java.util.Locale

object DefaultFavorites {
    const val SLOT_PHONE = "phone"
    const val SLOT_MESSAGES = "messages"
    const val SLOT_CAMERA = "camera"
    const val SLOT_MAPS = "maps"
    const val SLOT_MUSIC = "music"
    const val SLOT_NOTES = "notes"

    private data class Slot(
        val id: String,
        val exactPackages: List<String>,
        val packageHints: List<String>,
        val labelHints: List<String>,
    ) {
        val normalizedLabelHints: List<String> = labelHints.map { TextNormalizer.normalize(it) }
    }

    val slotIds: List<String> = listOf(
        SLOT_PHONE, SLOT_MESSAGES, SLOT_CAMERA, SLOT_MAPS, SLOT_MUSIC, SLOT_NOTES,
    )

    private val slots = listOf(
        Slot(
            id = SLOT_PHONE,
            exactPackages = listOf(
                "com.google.android.dialer",
                "com.android.dialer",
                "com.android.phone",
                "com.samsung.android.dialer",
            ),
            packageHints = listOf("dialer", "phone"),
            labelHints = listOf("phone", "dialer", "dien thoai", "telefon", "telefono", "telephone"),
        ),
        Slot(
            id = SLOT_MESSAGES,
            exactPackages = listOf(
                "com.google.android.apps.messaging",
                "com.android.messaging",
                "com.samsung.android.messaging",
                "com.textra",
            ),
            packageHints = listOf("messaging", "mms", "sms"),
            labelHints = listOf("messages", "messaging", "sms", "tin nhan", "mensajes", "nachrichten"),
        ),
        Slot(
            id = SLOT_CAMERA,
            exactPackages = listOf(
                "com.google.android.googlecamera",
                "com.android.camera2",
                "com.sec.android.app.camera",
            ),
            packageHints = listOf("camera", "gcamera"),
            labelHints = listOf("camera", "may anh", "kamera"),
        ),
        Slot(
            id = SLOT_MAPS,
            exactPackages = listOf("com.google.android.apps.maps"),
            packageHints = listOf("maps", "mapsgo"),
            labelHints = listOf("maps", "ban do", "karten"),
        ),
        Slot(
            id = SLOT_MUSIC,
            exactPackages = listOf(
                "com.google.android.apps.youtube.music",
                "com.spotify.music",
                "com.google.android.music",
            ),
            packageHints = listOf("music", "spotify"),
            labelHints = listOf("music", "nhac", "musik", "musique"),
        ),
        Slot(
            id = SLOT_NOTES,
            exactPackages = listOf(
                "com.google.android.keep",
                "com.android.notes",
                "com.samsung.android.app.notes",
            ),
            packageHints = listOf("keep", "notes"),
            labelHints = listOf("notes", "keep notes", "ghi chu", "notizen"),
        ),
    )

    /**
     * Picks up to six default favorites that exist in [apps] for the main user.
     *
     * [preferredPackages] holds packages resolved on the device by role, intent or
     * launcher category (slot id -> packages in preference order). Those always win
     * over the static package/label hints below, which remain as a broad fallback.
     */
    fun pick(
        apps: List<AppEntry>,
        mainUserSerial: Long,
        ownPackage: String = "app.paper.launcher",
        preferredPackages: Map<String, List<String>> = emptyMap(),
    ): List<Favorite> {
        val candidates = apps.filter { it.userSerial == mainUserSerial && it.packageName != ownPackage }
        val chosenKeys = HashSet<app.paper.launcher.model.AppKey>()
        val chosenPackages = HashSet<String>()
        val result = ArrayList<Favorite>()

        for (slot in slots) {
            val preferred = preferredPackages[slot.id].orEmpty()
            val best = candidates
                .asSequence()
                .filter { it.key !in chosenKeys && it.packageName !in chosenPackages }
                .mapNotNull { app ->
                    val score = score(app, slot, preferred) ?: return@mapNotNull null
                    score to app
                }
                .sortedWith(
                    compareBy<Pair<Int, AppEntry>>(
                        { it.first },
                        { it.second.sortKey },
                        { it.second.packageName },
                        { it.second.activityName },
                    )
                )
                .firstOrNull()
                ?.second
                ?: continue

            chosenKeys.add(best.key)
            chosenPackages.add(best.packageName)
            result.add(best.toFavorite())
            if (result.size >= FavoriteListOps.MAX_VISIBLE) break
        }
        return result
    }

    private fun score(app: AppEntry, slot: Slot, preferredPackages: List<String>): Int? {
        val pkg = app.packageName.lowercase(Locale.ROOT)
        val preferredIndex = preferredPackages.indexOfFirst { it.equals(pkg, ignoreCase = true) }
        if (preferredIndex >= 0) return -1000 + preferredIndex
        if (slot.exactPackages.any { it.equals(pkg, ignoreCase = true) }) return 0
        val packageHint = slot.packageHints.firstOrNull { pkg.contains(it) }
        val label = app.sortKey
        val labelHints = slot.normalizedLabelHints
        val exactLabel = labelHints.any { it == label }
        val containsLabel = labelHints.any { it.isNotEmpty() && label.contains(it) }
        return when {
            packageHint != null && exactLabel -> 0
            packageHint != null -> 1
            exactLabel -> 2
            containsLabel -> 3
            else -> null
        }
    }
}

object FavoritesDefaultsPolicy {
    fun shouldCreateDefaults(
        initialized: Boolean,
        storageReadable: Boolean,
        appsLoaded: Boolean,
    ): Boolean = !initialized && storageReadable && appsLoaded
}
