package app.paper.launcher

import app.paper.launcher.core.DefaultLauncherFallbackTarget
import app.paper.launcher.core.DefaultLauncherPolicy
import app.paper.launcher.core.RoleRequestOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultLauncherPolicyTest {
    @Test
    fun topSetDefaultRowShowsOnlyWhenNotDefault() {
        assertTrue(DefaultLauncherPolicy.showSetDefaultRow(isDefaultHome = false))
        assertFalse(DefaultLauncherPolicy.showSetDefaultRow(isDefaultHome = true))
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
                isDefaultHome = false,
                chooseHint = true,
            ),
        )
        assertFalse(
            DefaultLauncherPolicy.showChooseInHomeSettingsRow(
                isDefaultHome = true,
                chooseHint = true,
            ),
        )
        assertFalse(
            DefaultLauncherPolicy.showChooseInHomeSettingsRow(
                isDefaultHome = false,
                chooseHint = false,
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
