package app.paper.launcher.core

data class SettingsComponentTarget(
    val packageName: String,
    val className: String,
)

object SettingsIntentPolicy {
    fun explicitTarget(
        packageName: String?,
        className: String?,
        isSystemApp: Boolean,
    ): SettingsComponentTarget? =
        if (isSystemApp && !packageName.isNullOrBlank() && !className.isNullOrBlank()) {
            SettingsComponentTarget(packageName = packageName, className = className)
        } else {
            null
        }
}
