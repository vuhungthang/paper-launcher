package app.paper.launcher

import app.paper.launcher.core.MissingFavoritesPolicy
import app.paper.launcher.model.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MissingFavoritesPolicyTest {
    private val k1 = AppKey("pkg.one", "Main", 0L)
    private val k2 = AppKey("pkg.two", "Main", 0L)

    @Test
    fun missingFavoriteIsHiddenFirstAndDeletedOnlyAfterGraceAndSecondObservation() {
        val policy = MissingFavoritesPolicy(graceMs = 1_500L)

        val first = policy.evaluate(setOf(k1), emptySet(), now = 10_000L)
        assertTrue(first.confirmedRemoved.isEmpty())
        assertEquals(setOf(k1), first.pendingRemoval)
        assertEquals(11_500L, first.nextCheckAtMs)

        val beforeDeadline = policy.evaluate(setOf(k1), emptySet(), now = 11_000L)
        assertTrue(beforeDeadline.confirmedRemoved.isEmpty())
        assertEquals(setOf(k1), beforeDeadline.pendingRemoval)
        assertEquals(11_500L, beforeDeadline.nextCheckAtMs)

        val atDeadline = policy.evaluate(setOf(k1), emptySet(), now = 11_500L)
        assertEquals(setOf(k1), atDeadline.confirmedRemoved)
        assertTrue(atDeadline.pendingRemoval.isEmpty())
        assertEquals(null, atDeadline.nextCheckAtMs)
    }

    @Test
    fun confirmedFullRemovalBroadcastDeletesImmediately() {
        val policy = MissingFavoritesPolicy(graceMs = 1_500L)
        val decision = policy.evaluate(
            missingKeys = setOf(k1),
            confirmedRemovedPackages = setOf("pkg.one"),
            now = 10_000L,
        )
        assertEquals(setOf(k1), decision.confirmedRemoved)
        assertTrue(decision.pendingRemoval.isEmpty())
        assertEquals(null, decision.nextCheckAtMs)
    }

    @Test
    fun reappearingFavoriteResetsTheRemovalTimer() {
        val policy = MissingFavoritesPolicy(graceMs = 1_500L)
        policy.evaluate(setOf(k1), emptySet(), now = 10_000L)
        // Present again (e.g. app update finished): not missing -> timer cleared.
        val present = policy.evaluate(emptySet(), emptySet(), now = 11_000L)
        assertTrue(present.confirmedRemoved.isEmpty())
        assertTrue(present.pendingRemoval.isEmpty())

        // Missing again later starts a fresh grace window, not an immediate removal.
        val again = policy.evaluate(setOf(k1), emptySet(), now = 20_000L)
        assertTrue(again.confirmedRemoved.isEmpty())
        assertEquals(setOf(k1), again.pendingRemoval)
        assertEquals(21_500L, again.nextCheckAtMs)
    }

    @Test
    fun multipleMissingFavoritesAreTrackedIndependentlyWithEarliestDeadline() {
        val policy = MissingFavoritesPolicy(graceMs = 1_500L)
        val first = policy.evaluate(setOf(k1), emptySet(), now = 10_000L)
        assertEquals(11_500L, first.nextCheckAtMs)

        val second = policy.evaluate(setOf(k1, k2), emptySet(), now = 10_600L)
        assertEquals(setOf(k1, k2), second.pendingRemoval)
        assertEquals(11_500L, second.nextCheckAtMs)

        val atFirstDeadline = policy.evaluate(setOf(k1, k2), emptySet(), now = 11_500L)
        assertEquals(setOf(k1), atFirstDeadline.confirmedRemoved)
        assertEquals(setOf(k2), atFirstDeadline.pendingRemoval)
        assertEquals(12_100L, atFirstDeadline.nextCheckAtMs)

        val atSecondDeadline = policy.evaluate(setOf(k2), emptySet(), now = 12_100L)
        assertEquals(setOf(k2), atSecondDeadline.confirmedRemoved)
        assertTrue(atSecondDeadline.pendingRemoval.isEmpty())
    }

    @Test
    fun resetClearsPendingTimers() {
        val policy = MissingFavoritesPolicy(graceMs = 1_500L)
        policy.evaluate(setOf(k1), emptySet(), now = 10_000L)
        policy.reset()
        val decision = policy.evaluate(setOf(k1), emptySet(), now = 12_000L)
        assertTrue(decision.confirmedRemoved.isEmpty())
        assertEquals(13_500L, decision.nextCheckAtMs)
    }
}
