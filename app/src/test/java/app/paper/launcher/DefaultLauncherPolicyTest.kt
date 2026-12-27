package app.paper.launcher

import app.paper.launcher.core.DefaultLauncherFallbackTarget
import app.paper.launcher.core.DefaultLauncherPolicy
import app.paper.launcher.core.DefaultLauncherState
import app.paper.launcher.core.OrderedQueryGate
import app.paper.launcher.core.PendingRoleRequestResult
import app.paper.launcher.core.RoleRequestOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultLauncherPolicyTest {
    @Test
    fun topSetDefaultRowShowsOnlyWhenConfirmedNotDefault() {
        assertFalse(DefaultLauncherPolicy.showSetDefaultRow(DefaultLauncherState.UNKNOWN))
        assertFalse(DefaultLauncherPolicy.showSetDefaultRow(DefaultLauncherState.DEFAULT))
        assertTrue(DefaultLauncherPolicy.showSetDefaultRow(DefaultLauncherState.NOT_DEFAULT))
        // Legacy boolean convenience remains consistent for confirmed states.
        assertTrue(DefaultLauncherPolicy.showSetDefaultRow(isDefaultHome = false))
        assertFalse(DefaultLauncherPolicy.showSetDefaultRow(isDefaultHome = true))
    }

    @Test
    fun failedQueryKeepsLastConfirmedDefaultLauncherValue() {
        assertEquals(
            DefaultLauncherState.DEFAULT,
            DefaultLauncherPolicy.applyQueryResult(
                previous = DefaultLauncherState.DEFAULT,
                queryResult = DefaultLauncherState.UNKNOWN,
            ),
        )
        assertEquals(
            DefaultLauncherState.NOT_DEFAULT,
            DefaultLauncherPolicy.applyQueryResult(
                previous = DefaultLauncherState.NOT_DEFAULT,
                queryResult = DefaultLauncherState.UNKNOWN,
            ),
        )
        assertEquals(
            DefaultLauncherState.UNKNOWN,
            DefaultLauncherPolicy.applyQueryResult(
                previous = DefaultLauncherState.UNKNOWN,
                queryResult = DefaultLauncherState.UNKNOWN,
            ),
        )
        assertEquals(
            DefaultLauncherState.NOT_DEFAULT,
            DefaultLauncherPolicy.applyQueryResult(
                previous = DefaultLauncherState.UNKNOWN,
                queryResult = DefaultLauncherState.NOT_DEFAULT,
            ),
        )
    }

    @Test
    fun roleDialogResultIsKeptForTheQueryAcceptedAfterResume() {
        val pending = PendingRoleRequestResult()
        val gate = OrderedQueryGate()
        // Activity result comes first and its query is issued.
        pending.store(resultCode = 0)
        val resultQuery = gate.issue()
        // onResume then issues a newer query, cancelling the result query.
        val resumeQuery = gate.issue()
        assertFalse(gate.accept(resultQuery))
        // The resume query is accepted and still sees the pending dialog result.
        assertTrue(gate.accept(resumeQuery))
        assertTrue(pending.hasPending())
        val resultCode = pending.take()
        assertEquals(0, resultCode)
        assertFalse(pending.hasPending())
        assertNull(pending.take())
        val outcome = DefaultLauncherPolicy.classifyRequestResult(resultCode!!, roleHeld = false)
        assertEquals(RoleRequestOutcome.CANCELLED, outcome)
        assertTrue(
            DefaultLauncherPolicy.chooseHintAfterRoleResult(
                current = false,
                roleHeld = false,
                outcome = outcome,
            ),
        )
    }

    @Test
    fun olderLauncherQueryCannotReplaceANewerAnswer() {
        val gate = OrderedQueryGate()
        val first = gate.issue()
        val second = gate.issue()
        // Latest response wins; a late older response is rejected.
        assertTrue(gate.accept(second))
        assertFalse(gate.accept(first))
        assertFalse(gate.accept(second))
        // A newer query issued during the old request invalidates the old answer.
        val third = gate.issue()
        assertFalse(gate.accept(second))
        val fourth = gate.issue()
        assertFalse(gate.accept(third))
        assertTrue(gate.accept(fourth))
    }

    @Test
    fun grantedRoleResultOrHeldRoleCountsAsDefault() {
        assertEquals(
            RoleRequestOutcome.GRANTED,
            DefaultLauncherPolicy.classifyRequestResult(
                resultCode = DefaultLauncherPolicy.RESULT_OK,
                roleHeld = false,
            ),
        )
        assertEquals(
            RoleRequestOutcome.GRANTED,
            DefaultLauncherPolicy.classifyRequestResult(
                resultCode = 0,
                roleHeld = true,
            ),
        )
        assertEquals(
            RoleRequestOutcome.CANCELLED,
            DefaultLauncherPolicy.classifyRequestResult(
                resultCode = 0,
                roleHeld = false,
            ),
        )
        assertFalse(DefaultLauncherPolicy.needsSettingsFallback(RoleRequestOutcome.GRANTED))
        assertFalse(DefaultLauncherPolicy.needsSettingsFallback(RoleRequestOutcome.CANCELLED))
    }

    @Test
    fun cancelledResultShowsChooseInHomeSettingsOnlyWhileNotDefault() {
        val cancelled = RoleRequestOutcome.CANCELLED
        assertTrue(
            DefaultLauncherPolicy.chooseHintAfterRoleResult(
                current = false,
                roleHeld = false,
                outcome = cancelled,
            ),
        )
        // Cancelled result after the role actually became held clears rather than shows it.
        assertFalse(
            DefaultLauncherPolicy.chooseHintAfterRoleResult(
                current = false,
                roleHeld = true,
                outcome = cancelled,
            ),
        )
        // State survives recreation/observed resumes until Paper becomes default.
        assertTrue(DefaultLauncherPolicy.chooseHintAfterRoleObserved(current = true, roleHeld = false))
        assertFalse(DefaultLauncherPolicy.chooseHintAfterRoleObserved(current = true, roleHeld = true))
        assertTrue(
            DefaultLauncherPolicy.showChooseInHomeSettingsRow(
                state = DefaultLauncherState.NOT_DEFAULT,
                chooseHint = true,
            ),
        )
        assertFalse(
            DefaultLauncherPolicy.showChooseInHomeSettingsRow(
                state = DefaultLauncherState.DEFAULT,
                chooseHint = true,
            ),
        )
        assertFalse(
            DefaultLauncherPolicy.showChooseInHomeSettingsRow(
                state = DefaultLauncherState.UNKNOWN,
                chooseHint = true,
            ),
        )
        assertFalse(
            DefaultLauncherPolicy.showChooseInHomeSettingsRow(
                state = DefaultLauncherState.NOT_DEFAULT,
                chooseHint = false,
            ),
        )
        assertTrue(
            DefaultLauncherPolicy.showChooseInHomeSettingsRow(
                isDefaultHome = false,
                chooseHint = true,
            ),
        )
    }

    @Test
    fun unavailableRoleFallsBackAutomaticallyInOrderWithQuietMessage() {
        assertTrue(DefaultLauncherPolicy.needsSettingsFallback(RoleRequestOutcome.ROLE_UNAVAILABLE))
        assertEquals(
            listOf(
                DefaultLauncherFallbackTarget.HOME_SETTINGS,
                DefaultLauncherFallbackTarget.APP_DETAILS,
                DefaultLauncherFallbackTarget.MESSAGE,
            ),
            DefaultLauncherPolicy.fallbackTargets(),
        )
        assertEquals(
            "package:app.paper.launcher",
            DefaultLauncherPolicy.appDetailsData("app.paper.launcher"),
        )
        assertEquals("Couldn't open settings", DefaultLauncherPolicy.MESSAGE)
    }
}
