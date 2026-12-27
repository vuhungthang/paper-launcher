package app.paper.launcher

import app.paper.launcher.core.DefaultFavorites
import app.paper.launcher.model.AppEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultFavoritesTest {
    private fun app(
        pkg: String,
        label: String,
        activity: String = "Main",
        serial: Long = 0L,
        work: Boolean = false,
    ) = AppEntry(
        packageName = pkg,
        activityName = activity,
        label = label,
        userSerial = serial,
        isWorkProfile = work,
    )

    private val pixelApps = listOf(
        app("com.google.android.dialer", "Phone"),
        app("com.google.android.apps.messaging", "Messages"),
        app("com.google.android.GoogleCamera", "Camera"),
        app("com.google.android.apps.maps", "Maps"),
        app("com.google.android.apps.youtube.music", "YouTube Music"),
        app("com.google.android.keep", "Keep Notes"),
        app("com.android.chrome", "Chrome"),
        app("com.google.android.gm", "Gmail"),
        app("com.android.settings", "Settings"),
        app("com.google.android.youtube", "YouTube"),
        app("com.google.android.calendar", "Calendar"),
        app("com.google.android.apps.docs", "Drive"),
        app("com.google.android.apps.photos", "Photos"),
        app("com.google.android.apps.nbu.files", "Files"),
        app("com.android.vending", "Play Store"),
    )

    @Test
    fun pick_pixelLikeDevice_choosesSixSensibleDefaultsInOrder() {
        val picked = DefaultFavorites.pick(pixelApps, mainUserSerial = 0L)
        assertEquals(
            listOf("Phone", "Messages", "Camera", "Maps", "YouTube Music", "Keep Notes"),
            picked.map { it.label },
        )
        assertEquals(
            listOf(
                "com.google.android.dialer",
                "com.google.android.apps.messaging",
                "com.google.android.GoogleCamera",
                "com.google.android.apps.maps",
                "com.google.android.apps.youtube.music",
                "com.google.android.keep",
            ),
            picked.map { it.packageName },
        )
        assertEquals(picked.map { it.key }.toSet().size, picked.size)
    }

    @Test
    fun pick_usesResolvedRoleIntentOrCategoryHintsOverUnknownNames() {
        val installed = listOf(
            app("com.acme.call", "Calling"),
            app("com.acme.msg", "Inbox"),
            app("com.acme.snap", "Lens"),
            app("com.acme.atlas", "Atlas"),
            app("com.acme.tunes", "Tunes"),
            app("com.acme.memo", "Memo"),
            app("com.acme.browser", "Browser"),
        )
        val hints = mapOf(
            DefaultFavorites.SLOT_PHONE to listOf("com.acme.call"),
            DefaultFavorites.SLOT_MESSAGES to listOf("com.acme.msg"),
            DefaultFavorites.SLOT_CAMERA to listOf("com.acme.snap"),
            DefaultFavorites.SLOT_MAPS to listOf("com.acme.atlas"),
            DefaultFavorites.SLOT_MUSIC to listOf("com.acme.tunes"),
            DefaultFavorites.SLOT_NOTES to listOf("com.acme.memo"),
        )
        val picked = DefaultFavorites.pick(
            apps = installed,
            mainUserSerial = 0L,
            preferredPackages = hints,
        )
        assertEquals(
            listOf(
                "com.acme.call",
                "com.acme.msg",
                "com.acme.snap",
                "com.acme.atlas",
                "com.acme.tunes",
                "com.acme.memo",
            ),
            picked.map { it.packageName },
        )
    }

    @Test
    fun pick_resolvedHintBeatsStaticPackageAndLabelMatch() {
        val installed = listOf(
            app("com.oem.dialer", "Phone"),
            app("com.acme.call", "Calling"),
        )
        val picked = DefaultFavorites.pick(
            apps = installed,
            mainUserSerial = 0L,
            preferredPackages = mapOf(DefaultFavorites.SLOT_PHONE to listOf("com.acme.call")),
        )
        assertEquals(listOf("com.acme.call"), picked.map { it.packageName })
    }

    @Test
    fun pick_neverShowsAppsThatAreNotInstalled() {
        val installed = listOf(
            app("com.google.android.dialer", "Phone"),
            app("com.android.chrome", "Chrome"),
            app("com.android.settings", "Settings"),
        )
        val picked = DefaultFavorites.pick(
            apps = installed,
            mainUserSerial = 0L,
            // Hints for apps that are not installed must be ignored.
            preferredPackages = mapOf(
                DefaultFavorites.SLOT_MAPS to listOf("com.not.installed.maps"),
            ),
        )
        assertEquals(listOf("Phone"), picked.map { it.label })
        assertTrue(picked.all { fav -> installed.any { it.key == fav.key } })
    }

    @Test
    fun pick_zeroInstalledOrNoMatchingAppsIsValidEmpty() {
        assertTrue(DefaultFavorites.pick(emptyList(), mainUserSerial = 0L).isEmpty())
        val onlyUnrelated = listOf(
            app("com.android.chrome", "Chrome"),
            app("com.google.android.gm", "Gmail"),
            app("com.android.settings", "Settings"),
        )
        assertTrue(DefaultFavorites.pick(onlyUnrelated, mainUserSerial = 0L).isEmpty())
    }

    @Test
    fun pick_skipsMissingCategoriesAndReturnsFewerThanSix() {
        val installed = listOf(
            app("com.google.android.dialer", "Phone"),
            app("com.google.android.apps.messaging", "Messages"),
            app("com.google.android.GoogleCamera", "Camera"),
        )
        val picked = DefaultFavorites.pick(installed, mainUserSerial = 0L)
        assertEquals(listOf("Phone", "Messages", "Camera"), picked.map { it.label })
        assertEquals(3, picked.size)
    }

    @Test
    fun pick_matchesCloseEquivalentLabelsAndPackages() {
        val installed = listOf(
            app("com.oem.dialer2", "Điện thoại"),
            app("com.oem.sms", "Tin nhắn"),
            app("com.oem.cam", "Máy ảnh"),
            app("com.oem.maps", "Bản đồ"),
            app("com.oem.music", "Âm nhạc"),
            app("com.oem.notes", "Ghi chú"),
        )
        val picked = DefaultFavorites.pick(installed, mainUserSerial = 0L)
        assertEquals(
            listOf("Điện thoại", "Tin nhắn", "Máy ảnh", "Bản đồ", "Âm nhạc", "Ghi chú"),
            picked.map { it.label },
        )
    }

    @Test
    fun pick_ignoresWorkProfileAppsAndTheLauncherItself() {
        val installed = listOf(
            app("app.paper.launcher", "Phone"),
            app("com.google.android.dialer", "Phone", serial = 10L, work = true),
            app("com.android.chrome", "Chrome"),
        )
        val picked = DefaultFavorites.pick(installed, mainUserSerial = 0L)
        assertTrue(picked.isEmpty())
        assertFalse(picked.any { it.packageName == "app.paper.launcher" })
    }

    @Test
    fun pick_neverPicksTheSameAppTwice() {
        val installed = listOf(
            app("com.example.dialer", "Phone"),
            app("com.example.sms", "Phone"),
            app("com.example.camera", "Camera"),
        )
        val picked = DefaultFavorites.pick(installed, mainUserSerial = 0L)
        val keys = picked.map { it.key }
        assertEquals(keys.toSet().size, keys.size)
        assertEquals(listOf("com.example.dialer", "com.example.sms", "com.example.camera"), picked.map { it.packageName })
    }

    @Test
    fun pick_neverExceedsSixEvenWithManyHints() {
        val installed = (1..12).map { index -> app("com.acme.app$index", "App $index") }
        val hints = mapOf(
            DefaultFavorites.SLOT_PHONE to listOf("com.acme.app1"),
            DefaultFavorites.SLOT_MESSAGES to listOf("com.acme.app2"),
            DefaultFavorites.SLOT_CAMERA to listOf("com.acme.app3"),
            DefaultFavorites.SLOT_MAPS to listOf("com.acme.app4"),
            DefaultFavorites.SLOT_MUSIC to listOf("com.acme.app5"),
            DefaultFavorites.SLOT_NOTES to listOf("com.acme.app6"),
        )
        val picked = DefaultFavorites.pick(installed, mainUserSerial = 0L, preferredPackages = hints)
        assertEquals(6, picked.size)
        assertEquals((1..6).map { "com.acme.app$it" }, picked.map { it.packageName })
    }

    @Test
    fun pick_matchesAndOrdersUsingPrecomputedKeys() {
        val installed = listOf(
            app("com.b.phone", "  ĐIỆN THOẠI  "),
            app("com.a.phone", "Điện thoại"),
            app("com.google.android.apps.messaging", "Messages"),
        )
        val picked = DefaultFavorites.pick(installed, mainUserSerial = 0L)
        assertEquals(
            listOf("com.a.phone", "com.google.android.apps.messaging"),
            picked.map { it.packageName },
        )
    }
}
