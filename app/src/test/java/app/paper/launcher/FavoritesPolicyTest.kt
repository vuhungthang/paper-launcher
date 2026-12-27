package app.paper.launcher

import app.paper.launcher.core.FavoritesDefaultsPolicy
import app.paper.launcher.core.FavoritesFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesFeedbackTest {
    @Test
    fun blockedToggleNeverEmitsSuccessMessage() {
        assertNull(FavoritesFeedback.toggleSuccess(added = true, acceptedForSaving = false))
        assertNull(FavoritesFeedback.toggleSuccess(added = false, acceptedForSaving = false))
        assertEquals(
            "Favorites storage unavailable — changes not saved",
            FavoritesFeedback.STORAGE_UNAVAILABLE,
        )
    }

    @Test
    fun acceptedToggleEmitsAddedOrRemoved() {
        assertEquals("Added to favorites", FavoritesFeedback.toggleSuccess(added = true, acceptedForSaving = true))
        assertEquals("Removed from favorites", FavoritesFeedback.toggleSuccess(added = false, acceptedForSaving = true))
    }
}

class FavoritesDefaultsPolicyTest {
    @Test
    fun defaultsOnlySeedUninitializedReadableStoreWithApps() {
        assertTrue(
            FavoritesDefaultsPolicy.shouldCreateDefaults(
                initialized = false,
                storageReadable = true,
                appsLoaded = true,
            ),
        )
        assertFalse(
            FavoritesDefaultsPolicy.shouldCreateDefaults(
                initialized = true,
                storageReadable = true,
                appsLoaded = true,
            ),
        )
        assertFalse(
            FavoritesDefaultsPolicy.shouldCreateDefaults(
                initialized = false,
                storageReadable = false,
                appsLoaded = true,
            ),
        )
        assertFalse(
            FavoritesDefaultsPolicy.shouldCreateDefaults(
                initialized = false,
                storageReadable = true,
                appsLoaded = false,
            ),
        )
    }
}
