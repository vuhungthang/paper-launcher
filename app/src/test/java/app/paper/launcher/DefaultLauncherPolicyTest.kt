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
                elapsedMs = 10L,
                roleHeld = false,
            ),
        )
        assertEquals(
            RoleRequestOutcome.GRANTED,
            DefaultLauncherPolicy.classifyRequestResult(
                resultCode = 0,
                elapsedMs = 20L,
                roleHeld = true,
            ),
        )
    }

    @Test
    fun firstBackOrOutsideCancelIsDistinctFromSuppressedDialog() {
        // A normal cancel after the dialog was shown must stay in options.
        val userCancel = DefaultLauncherPolicy.classifyRequestResult(
            resultCode = 0,
            elapsedMs = DefaultLauncherPolicy.SUPPRESSED_MAX_ELAPSED_MS,
            roleHeld = false,
        )
        assertEquals(RoleRequestOutcome.CANCELLED_BY_USER, userCancel)
        assertFalse(DefaultLauncherPolicy.needsSettingsFallback(userCancel))

        val slowCancel = DefaultLauncherPolicy.classifyRequestResult(
            resultCode = 0,
            elapsedMs = 1500L,
            roleHeld = false,
        )
        assertEquals(RoleRequestOutcome.CANCELLED_BY_USER, slowCancel)
        assertFalse(DefaultLauncherPolicy.needsSettingsFallback(slowCancel))

        // A suppressed role dialog returns canceled almost immediately.
        val suppressed = DefaultLauncherPolicy.classifyRequestResult(
            resultCode = 0,
            elapsedMs = DefaultLauncherPolicy.SUPPRESSED_MAX_ELAPSED_MS - 1L,
            roleHeld = false,
        )
        assertEquals(RoleRequestOutcome.DIALOG_NOT_SHOWN, suppressed)
        assertTrue(DefaultLauncherPolicy.needsSettingsFallback(suppressed))

        val instant = DefaultLauncherPolicy.classifyRequestResult(
            resultCode = 0,
            elapsedMs = 0L,
            roleHeld = false,
        )
        assertEquals(RoleRequestOutcome.DIALOG_NOT_SHOWN, instant)
        assertTrue(DefaultLauncherPolicy.needsSettingsFallback(instant))
    }

    @Test
    fun unavailableRoleFallsBackToSettingsAndMessage() {
        assertTrue(DefaultLauncherPolicy.needsSettingsFallback(RoleRequestOutcome.ROLE_UNAVAILABLE))
        assertFalse(DefaultLauncherPolicy.needsSettingsFallback(RoleRequestOutcome.GRANTED))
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
