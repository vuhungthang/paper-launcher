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

enum class DefaultLauncherState {
    UNKNOWN,
    DEFAULT,
    NOT_DEFAULT,
}

class OrderedQueryGate {
    private var issued: Long = 0L
    private var applied: Long = 0L

    fun issue(): Long {
        issued++
        return issued
    }

    fun accept(ticket: Long): Boolean {
        if (ticket != issued || ticket <= applied) return false
        applied = ticket
        return true
    }
}

class PendingRoleRequestResult {
    private var pending: Int? = null

    fun store(resultCode: Int) {
        pending = resultCode
    }

    fun hasPending(): Boolean = pending != null

    fun take(): Int? {
        val result = pending
        pending = null
        return result
    }
}

object DefaultLauncherPolicy {
    const val RESULT_OK = -1
    const val MESSAGE = "Couldn't open settings"

    fun applyQueryResult(
        previous: DefaultLauncherState,
        queryResult: DefaultLauncherState,
    ): DefaultLauncherState = if (queryResult == DefaultLauncherState.UNKNOWN) {
        previous
    } else {
        queryResult
    }

    fun showSetDefaultRow(state: DefaultLauncherState): Boolean =
        state == DefaultLauncherState.NOT_DEFAULT

    fun showSetDefaultRow(isDefaultHome: Boolean): Boolean = !isDefaultHome

    fun showChooseInHomeSettingsRow(
        state: DefaultLauncherState,
        chooseHint: Boolean,
    ): Boolean = state == DefaultLauncherState.NOT_DEFAULT && chooseHint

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
