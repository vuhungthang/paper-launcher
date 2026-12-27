package app.paper.launcher

import app.paper.launcher.core.FavoritesData
import app.paper.launcher.core.FavoritesDefaultsPolicy
import app.paper.launcher.core.FavoritesFeedback
import app.paper.launcher.core.FavoritesLoadOutcome
import app.paper.launcher.core.FavoritesLoadRetry
import app.paper.launcher.core.FavoritesRepository
import app.paper.launcher.core.FavoritesStorage
import app.paper.launcher.core.StorageRead
import app.paper.launcher.core.FavoritesCodec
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

class FavoritesLoadRetryTest {
    private val data = FavoritesData(initialized = true, favorites = emptyList())

    @Test
    fun retriesSingleCopyReadOnlyOnceThenUsesHealthyOutcome() {
        val outcomes = ArrayDeque(
            listOf(
                FavoritesLoadOutcome.Loaded(data, storageReadable = false),
                FavoritesLoadOutcome.Loaded(data, storageReadable = true),
            ),
        )
        val sleeps = ArrayList<Long>()
        val result = FavoritesLoadRetry.load(sleep = { sleeps.add(it) }) { outcomes.removeFirst() }
        assertTrue((result as FavoritesLoadOutcome.Loaded).storageReadable)
        assertEquals(listOf(FavoritesLoadRetry.RETRY_DELAY_MS), sleeps)
    }

    @Test
    fun retriesReadOnlyThenFallsBackToReadOnlyAfterMaxAttempts() {
        var calls = 0
        val sleeps = ArrayList<Long>()
        val result = FavoritesLoadRetry.load(sleep = { sleeps.add(it) }) {
            calls++
            FavoritesLoadOutcome.Loaded(data, storageReadable = false)
        }
        assertFalse((result as FavoritesLoadOutcome.Loaded).storageReadable)
        assertEquals(FavoritesLoadRetry.MAX_ATTEMPTS, calls)
        assertEquals(FavoritesLoadRetry.MAX_ATTEMPTS - 1, sleeps.size)
    }

    @Test
    fun completeFailureStillReturnsUnreadableAfterMaxAttempts() {
        var calls = 0
        val result = FavoritesLoadRetry.load(sleep = {}) {
            calls++
            FavoritesLoadOutcome.Unreadable
        }
        assertEquals(FavoritesLoadOutcome.Unreadable, result)
        assertEquals(FavoritesLoadRetry.MAX_ATTEMPTS, calls)
    }

    @Test
    fun singleCopyReadFailureRecoveryRetriesThroughRepository() {
        val encoded = FavoritesCodec.encode(data)
        var primaryUnreadable = true
        val storage = object : FavoritesStorage {
            override fun readPrimary(): StorageRead =
                if (primaryUnreadable) StorageRead.Unreadable else StorageRead.Content(encoded)

            override fun readBackup(): StorageRead = StorageRead.Content(encoded)
            override fun write(text: String): Boolean = true
        }
        val repository = FavoritesRepository(storage)
        var calls = 0
        val result = FavoritesLoadRetry.load(sleep = {}) {
            calls++
            if (calls == 2) primaryUnreadable = false
            repository.loadOutcome()
        }
        result as FavoritesLoadOutcome.Loaded
        assertTrue(result.storageReadable)
        assertEquals(2, calls)
        assertEquals(data, result.data)
    }
}
