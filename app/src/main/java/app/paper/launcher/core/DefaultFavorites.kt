package app.paper.launcher.core

import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.Favorite
import app.paper.launcher.model.toFavorite
import java.util.Locale

object DefaultFavorites {
    private data class Slot(
        val id: String,
        val exactPackages: List<String>,
        val packageHints: List<String>,
        val labelHints: List<String>,
    )

    private val slots = listOf(
        Slot(
            id = "phone",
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
            id = "messages",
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
            id = "camera",
            exactPackages = listOf(
                "com.google.android.googlecamera",
                "com.android.camera2",
                "com.sec.android.app.camera",
            ),
            packageHints = listOf("camera", "gcamera"),
            labelHints = listOf("camera", "may anh", "kamera"),
        ),
        Slot(
            id = "maps",
            exactPackages = listOf("com.google.android.apps.maps"),
            packageHints = listOf("maps", "mapsgo"),
            labelHints = listOf("maps", "ban do", "karten"),
        ),
        Slot(
            id = "music",
            exactPackages = listOf(
                "com.google.android.apps.youtube.music",
                "com.spotify.music",
                "com.google.android.music",
            ),
            packageHints = listOf("music", "spotify"),
            labelHints = listOf("music", "nhac", "musik", "musique"),
        ),
        Slot(
            id = "notes",
            exactPackages = listOf(
                "com.google.android.keep",
                "com.android.notes",
                "com.samsung.android.app.notes",
            ),
            packageHints = listOf("keep", "notes"),
            labelHints = listOf("notes", "keep notes", "ghi chu", "notizen"),
        ),
    )

    fun pick(
        apps: List<AppEntry>,
        mainUserSerial: Long,
        ownPackage: String = "app.paper.launcher",
    ): List<Favorite> {
        val candidates = apps.filter { it.userSerial == mainUserSerial && it.packageName != ownPackage }
        val chosenKeys = HashSet<app.paper.launcher.model.AppKey>()
        val chosenPackages = HashSet<String>()
        val result = ArrayList<Favorite>()

        for (slot in slots) {
            val best = candidates
                .asSequence()
                .filter { it.key !in chosenKeys && it.packageName !in chosenPackages }
                .mapNotNull { app ->
                    val score = score(app, slot) ?: return@mapNotNull null
                    score to app
                }
                .sortedWith(
                    compareBy<Pair<Int, AppEntry>>(
                        { it.first },
                        { AppAlphabet.sortKey(it.second.label) },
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
            if (result.size >= FavoriteListOps.MAX) break
        }
        return result
    }

    private fun score(app: AppEntry, slot: Slot): Int? {
        val pkg = app.packageName.lowercase(Locale.ROOT)
        if (slot.exactPackages.any { it.equals(pkg, ignoreCase = true) }) return 0
        val packageHint = slot.packageHints.firstOrNull { pkg.contains(it) }
        val label = TextNormalizer.normalize(app.label).trim()
        val exactLabel = slot.labelHints
            .map { TextNormalizer.normalize(it) }
            .any { it == label }
        val containsLabel = slot.labelHints
            .map { TextNormalizer.normalize(it) }
            .any { it.isNotEmpty() && label.contains(it) }
        return when {
            packageHint != null && exactLabel -> 0
            packageHint != null -> 1
            exactLabel -> 2
            containsLabel -> 3
            else -> null
        }
    }
}
