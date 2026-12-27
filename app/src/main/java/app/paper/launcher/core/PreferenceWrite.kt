package app.paper.launcher.core

/**
 * Coalesces preference writes waiting for the ordered background writer: repeated edits
 * to the same key keep only the latest value, while different waiting keys share one
 * batch/commit.
 */
class PreferenceWriteBuffer {
    private val pending = LinkedHashMap<String, Any>()

    fun put(key: String, value: Any) {
        pending[key] = value
    }

    fun hasPending(): Boolean = pending.isNotEmpty()

    fun takeBatch(): Map<String, Any> {
        if (pending.isEmpty()) return emptyMap()
        val batch = LinkedHashMap(pending)
        pending.clear()
        return batch
    }

    /**
     * Keeps a failed batch for a future attempt without overwriting any newer waiting
     * value for the same key.
     */
    fun restoreAfterFailure(failed: Map<String, Any>) {
        val merged = LinkedHashMap<String, Any>()
        for ((key, value) in failed) {
            merged[key] = pending[key] ?: value
        }
        for ((key, value) in pending) {
            if (!merged.containsKey(key)) merged[key] = value
        }
        pending.clear()
        pending.putAll(merged)
    }
}

object PreferenceWriteRetry {
    const val MAX_ATTEMPTS = 3
    const val RETRY_DELAY_MS = 50L

    fun write(
        sleep: (Long) -> Unit = { Thread.sleep(it) },
        attempt: () -> Boolean,
    ): Boolean {
        var attempts = 0
        while (attempts < MAX_ATTEMPTS) {
            attempts++
            if (runCatching(attempt).getOrDefault(false)) return true
            if (attempts < MAX_ATTEMPTS) sleep(RETRY_DELAY_MS)
        }
        return false
    }
}
