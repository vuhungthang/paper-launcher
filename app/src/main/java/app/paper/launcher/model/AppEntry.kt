package app.paper.launcher.model

import app.paper.launcher.core.AppAlphabet
import app.paper.launcher.core.LabelSanitizer
import app.paper.launcher.core.TextNormalizer
import java.util.Locale

data class AppKey(
    val packageName: String,
    val activityName: String,
    val userSerial: Long,
)

data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val userSerial: Long,
    val isSystemApp: Boolean = false,
    val isWorkProfile: Boolean = false,
    val isSuspended: Boolean = false,
) {
    val key: AppKey
        get() = AppKey(packageName, activityName, userSerial)

    val displayLabel: String = LabelSanitizer.display(label, packageName)
    private val normalizedLabel: String = TextNormalizer.normalize(displayLabel)
    val searchKey: String = TextNormalizer.collapseSpaces(normalizedLabel)
    val sortKey: String = normalizedLabel.trim()
    val lowerDisplayLabel: String = displayLabel.lowercase(Locale.ROOT)
    val baseLetter: Char = normalizedLabel.trimStart().firstOrNull()?.let { first ->
        if (first in 'a'..'z') first.uppercaseChar() else AppAlphabet.OTHER_LETTER
    } ?: AppAlphabet.OTHER_LETTER

    fun canOfferUninstall(systemStateKnown: Boolean): Boolean = systemStateKnown && !isSystemApp
}

data class Favorite(
    val packageName: String,
    val activityName: String,
    val label: String,
    val userSerial: Long,
    val isSystemApp: Boolean = false,
) {
    val key: AppKey
        get() = AppKey(packageName, activityName, userSerial)

    val displayLabel: String
        get() = LabelSanitizer.display(label, packageName)

    fun toAppEntry(isWork: Boolean = false): AppEntry = AppEntry(
        packageName = packageName,
        activityName = activityName,
        label = displayLabel,
        userSerial = userSerial,
        isSystemApp = isSystemApp,
        isWorkProfile = isWork,
    )
}

fun AppEntry.toFavorite(): Favorite = Favorite(
    packageName = packageName,
    activityName = activityName,
    label = displayLabel,
    userSerial = userSerial,
    isSystemApp = isSystemApp,
)
