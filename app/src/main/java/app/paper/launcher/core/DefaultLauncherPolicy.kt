package app.paper.launcher.core

enum class RoleRequestOutcome {
    GRANTED,
    CANCELLED,
    ROLE_UNAVAILABLE,
}

enum class DefaultLauncherFallbackTarget {
    HOME_SETTINGS,
    APP_DETAILS,
    MESSAGE,
}

object DefaultLauncherPolicy {
    const val RESULT_OK = -1
    const val MESSAGE = "Couldn't open settings"

    fun showSetDefaultRow(isDefaultHome: Boolean): Boolean = !isDefaultHome

    fun showChooseInHomeSettingsRow(isDefaultHome: Boolean, chooseHint: Boolean): Boolean =
        !isDefaultHome && chooseHint

    fun classifyRequestResult(resultCode: Int, roleHeld: Boolean): RoleRequestOutcome = when {
        roleHeld || resultCode == RESULT_OK -> RoleRequestOutcome.GRANTED
        else -> RoleRequestOutcome.CANCELLED
    }

    fun needsSettingsFallback(outcome: RoleRequestOutcome): Boolean =
        outcome == RoleRequestOutcome.ROLE_UNAVAILABLE

    fun chooseHintAfterRoleObserved(current: Boolean, roleHeld: Boolean): Boolean =
        if (roleHeld) false else current

    fun chooseHintAfterRoleResult(
        current: Boolean,
        roleHeld: Boolean,
        outcome: RoleRequestOutcome,
    ): Boolean = when {
        roleHeld -> false
        outcome == RoleRequestOutcome.CANCELLED -> true
        else -> current
    }

    fun fallbackTargets(): List<DefaultLauncherFallbackTarget> = listOf(
        DefaultLauncherFallbackTarget.HOME_SETTINGS,
        DefaultLauncherFallbackTarget.APP_DETAILS,
        DefaultLauncherFallbackTarget.MESSAGE,
    )

    fun appDetailsData(packageName: String): String = "package:$packageName"
}
