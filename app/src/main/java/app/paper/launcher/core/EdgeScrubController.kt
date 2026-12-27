package app.paper.launcher.core

/**
 * Pure letter-selection state for one edge scrub. Down selects the initial letter,
 * move returns a new letter only when it changes (so the caller emits exactly one
 * haptic per change), and cancel/up ends the scrub so the next down starts fresh.
 */
class EdgeScrubController(
    private val canContinue: () -> Boolean = { true },
    private val letterAtY: (Float) -> Char,
) {
    var active: Boolean = false
        private set
    private var lastLetter: Char? = null

    fun down(y: Float): Char {
        active = true
        val letter = letterAtY(y)
        lastLetter = letter
        return letter
    }

    fun move(y: Float): Char? {
        if (!active) return null
        if (!canContinue()) {
            end()
            return null
        }
        val letter = letterAtY(y)
        if (letter == lastLetter) return null
        lastLetter = letter
        return letter
    }

    fun end(): Boolean {
        val wasActive = active
        active = false
        lastLetter = null
        return wasActive
    }
}
