package app.paper.launcher.core

enum class RoleRequestOutcome {
    GRANTED,
    CANCELLED_BY_USER,
    DIALOG_NOT_SHOWN,
    ROLE_UNAVAILABLE,
}

enum class DefaultLauncherFallbackTarget {
    HOME_SETTINGS,
    APP_DETAILS,
    MESSAGE,
}

object DefaultLauncherPolicy {
    const val RESULT_OK = -1
    const val SUPPRESSED_MAX_ELAPSED_MS = 300L
    const val MESSAGE = "Couldn't open settings"

    fun showSetDefaultRow(isDefaultHome: Boolean): Boolean = !isDefaultHome

    fun classifyRequestResult(
        resultCode: Int,
        elapsedMs: Long,
        roleHeld: Boolean,
    ): RoleRequestOutcome = when {
        roleHeld || resultCode == RESULT_OK -> RoleRequestOutcome.GRANTED
        elapsedMs in 0 until SUPPRESSED_MAX_ELAPSED_MS -> RoleRequestOutcome.DIALOG_NOT_SHOWN
        else -> RoleRequestOutcome.CANCELLED_BY_USER
    }

    fun needsSettingsFallback(outcome: RoleRequestOutcome): Boolean = when (outcome) {
        RoleRequestOutcome.DIALOG_NOT_SHOWN,
        RoleRequestOutcome.ROLE_UNAVAILABLE,
        -> true
        RoleRequestOutcome.GRANTED,
        RoleRequestOutcome.CANCELLED_BY_USER,
        -> false
    }

    fun fallbackTargets(): List<DefaultLauncherFallbackTarget> = listOf(
        DefaultLauncherFallbackTarget.HOME_SETTINGS,
        DefaultLauncherFallbackTarget.APP_DETAILS,
        DefaultLauncherFallbackTarget.MESSAGE,
    )

    fun appDetailsData(packageName: String): String = "package:$packageName"
}
