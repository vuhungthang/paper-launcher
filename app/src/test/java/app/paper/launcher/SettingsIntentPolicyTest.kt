package app.paper.launcher

import app.paper.launcher.core.SettingsComponentTarget
import app.paper.launcher.core.SettingsIntentPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsIntentPolicyTest {
    @Test
    fun onlyResolvedSystemSettingsTargetsAreStartedExplicitly() {
        assertEquals(
            SettingsComponentTarget("com.android.settings", "com.android.settings.HomeSettingsActivity"),
            SettingsIntentPolicy.explicitTarget(
                packageName = "com.android.settings",
                className = "com.android.settings.HomeSettingsActivity",
                isSystemApp = true,
            ),
        )
        assertNull(
            SettingsIntentPolicy.explicitTarget(
                packageName = "com.example.impostor",
                className = "com.example.impostor.HomeSettingsActivity",
                isSystemApp = false,
            ),
        )
        assertNull(SettingsIntentPolicy.explicitTarget(null, null, isSystemApp = true))
        assertNull(
            SettingsIntentPolicy.explicitTarget(
                packageName = " ",
                className = "com.android.settings.HomeSettingsActivity",
                isSystemApp = true,
            ),
        )
        assertNull(
            SettingsIntentPolicy.explicitTarget(
                packageName = "com.android.settings",
                className = "",
                isSystemApp = true,
            ),
        )
    }
}
