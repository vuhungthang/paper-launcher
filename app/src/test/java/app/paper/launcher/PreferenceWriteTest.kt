package app.paper.launcher

import app.paper.launcher.core.PreferenceWriteBuffer
import app.paper.launcher.core.PreferenceWriteRetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferenceWriteBufferTest {
    @Test
    fun waitingSettingsCoalesceLatestValuePerKeyIntoOneBatch() {
        val buffer = PreferenceWriteBuffer()
        buffer.put("clock", "DIGITAL")
        buffer.put("style", "PAPER")
        buffer.put("clock", "WORDS")
        buffer.put("calendar", "WEEK")
        assertTrue(buffer.hasPending())
        val batch = buffer.takeBatch()
        assertEquals(
            mapOf("clock" to "WORDS", "style" to "PAPER", "calendar" to "WEEK"),
            batch,
        )
        assertFalse(buffer.hasPending())
        assertEquals(emptyMap<String, Any>(), buffer.takeBatch())
    }

    @Test
    fun orderedBatchesKeepInFlightWriteSeparateFromNewerWaitingEdits() {
        val buffer = PreferenceWriteBuffer()
        buffer.put("clock", "DIGITAL")
        val first = buffer.takeBatch()
        buffer.put("clock", "WORDS")
        buffer.put("style", "MONO")
        buffer.put("clock", "ANALOG")
        val second = buffer.takeBatch()
        assertEquals(mapOf("clock" to "DIGITAL"), first)
        assertEquals(mapOf("clock" to "ANALOG", "style" to "MONO"), second)
        assertFalse(buffer.hasPending())
    }

    @Test
    fun failedBatchIsRetainedWithoutOverwritingNewerPendingValues() {
        val buffer = PreferenceWriteBuffer()
        buffer.put("clock", "DIGITAL")
        buffer.put("lettering", "PATRICK")
        val failed = buffer.takeBatch()
        buffer.put("clock", "WORDS")
        buffer.restoreAfterFailure(failed)
        assertEquals(
            mapOf("clock" to "WORDS", "lettering" to "PATRICK"),
            buffer.takeBatch(),
        )
    }

    @Test
    fun successfulWaitingBatchSupersedesFailedKeysWhileKeepingFailedOnlyKeys() {
        val buffer = PreferenceWriteBuffer()
        buffer.put("clock", "DIGITAL")
        buffer.put("style", "PAPER")
        val failed = buffer.takeBatch()
        buffer.put("clock", "WORDS")
        val waiting = buffer.takeBatch()
        // Waiting batch succeeds; restore only failed keys it did not supersede.
        buffer.restoreAfterFailure(failed.filterKeys { it !in waiting.keys })
        assertEquals(mapOf("style" to "PAPER"), buffer.takeBatch())
    }

    @Test
    fun failedWaitingBatchRestoresBothWithWaitingValuesWinning() {
        val buffer = PreferenceWriteBuffer()
        buffer.put("clock", "DIGITAL")
        buffer.put("style", "PAPER")
        val failed = buffer.takeBatch()
        buffer.put("clock", "WORDS")
        buffer.put("lettering", "CAVEAT")
        val waiting = buffer.takeBatch()
        // Both fail: waiting was newer and must win for the overlapping key.
        buffer.restoreAfterFailure(waiting)
        buffer.restoreAfterFailure(failed)
        assertEquals(
            mapOf("clock" to "WORDS", "lettering" to "CAVEAT", "style" to "PAPER"),
            buffer.takeBatch(),
        )
    }

    @Test
    fun commitResultIsCheckedAndRetriedLimitedTimesWithDelay() {
        var calls = 0
        val sleeps = ArrayList<Long>()
        val recovered = PreferenceWriteRetry.write(sleep = { sleeps.add(it) }) {
            calls++
            calls == 3
        }
        assertTrue(recovered)
        assertEquals(3, calls)
        assertEquals(listOf(PreferenceWriteRetry.RETRY_DELAY_MS, PreferenceWriteRetry.RETRY_DELAY_MS), sleeps)

        var failures = 0
        val retrySleeps = ArrayList<Long>()
        val alwaysFailed = PreferenceWriteRetry.write(sleep = { retrySleeps.add(it) }) {
            failures++
            false
        }
        assertFalse(alwaysFailed)
        assertEquals(PreferenceWriteRetry.MAX_ATTEMPTS, failures)
        assertEquals(PreferenceWriteRetry.MAX_ATTEMPTS - 1, retrySleeps.size)

        var thrown = 0
        val thrownRecovered = PreferenceWriteRetry.write(sleep = {}) {
            thrown++
            if (thrown == 1) error("transient")
            true
        }
        assertTrue(thrownRecovered)
        assertEquals(2, thrown)
    }
}
