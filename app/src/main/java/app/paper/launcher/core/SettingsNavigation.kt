package app.paper.launcher.core

/**
 * Book Index navigation for Settings: a calm cover page (the absence of a
 * chapter, represented by `null` in the ViewModel) whose summary rows open one
 * focused chapter each. Pure state machine so back-step behaviour and row
 * summaries are unit-testable on the JVM without Android/Compose.
 */
enum class SettingsChapter(val title: String) {
    HOME("Home"),
    QUOTES("Quotes"),
    FAVORITES("Favorites"),
    APPEARANCE("Appearance"),
    HEADER("Header"),
}

enum class SettingsBackAction {
    CLOSE_PICKER,
    RETURN_TO_INDEX,
    CLOSE_SETTINGS,
}

object SettingsNavigationPolicy {
    /** Chapter shown when Settings is (re)opened or closed: always the cover (`null`). */
    val INITIAL_CHAPTER: SettingsChapter? = null

    fun backAction(chapter: SettingsChapter?, pickerOpen: Boolean): SettingsBackAction = when {
        pickerOpen -> SettingsBackAction.CLOSE_PICKER
        chapter != null -> SettingsBackAction.RETURN_TO_INDEX
        else -> SettingsBackAction.CLOSE_SETTINGS
    }

    /** Chapter after a back step that stays inside Settings (picker close keeps the chapter). */
    fun chapterAfterBack(chapter: SettingsChapter?, pickerOpen: Boolean): SettingsChapter? =
        if (backAction(chapter, pickerOpen) == SettingsBackAction.RETURN_TO_INDEX) {
            null
        } else {
            chapter
        }

    /** Closing Settings always resets to the cover, so reopening is clean. */
    fun chapterOnClose(): SettingsChapter? = INITIAL_CHAPTER

    /** The conditional second index row depends on the active home mode. */
    fun secondRowChapter(homeMode: HomeMode): SettingsChapter =
        if (homeMode == HomeMode.MARGINALIA) SettingsChapter.QUOTES else SettingsChapter.FAVORITES

    fun indexChapters(homeMode: HomeMode): List<SettingsChapter> = listOf(
        SettingsChapter.HOME,
        secondRowChapter(homeMode),
        SettingsChapter.APPEARANCE,
        SettingsChapter.HEADER,
    )
}

object SettingsSummaries {
    fun homeMode(mode: HomeMode): String = when (mode) {
        HomeMode.FAVORITES -> "Favorites"
        HomeMode.MARGINALIA -> "Marginalia"
    }

    fun homeDescription(mode: HomeMode): String = when (mode) {
        HomeMode.FAVORITES -> "Your chosen apps on the home page."
        HomeMode.MARGINALIA -> "A quiet daily quote on the home page."
    }

    fun quotes(customCount: Int, builtInCount: Int): String {
        val builtIn = builtInCount.coerceAtLeast(0)
        val customs = customCount.coerceAtLeast(0)
        return if (customs == 0) {
            "$builtIn built-in"
        } else {
            "$builtIn built-in · $customs yours"
        }
    }

    fun favorites(count: Int): String {
        val n = count.coerceAtLeast(0)
        return when (n) {
            0 -> "Empty"
            1 -> "1 app"
            else -> "$n apps"
        }
    }

    fun styleLabel(style: StyleSetting): String = when (style) {
        StyleSetting.MONO -> "Mono"
        StyleSetting.PAPER -> "Paper"
    }

    fun letteringLabel(style: LetteringStyle): String = when (style) {
        LetteringStyle.PRINT -> "Print"
        LetteringStyle.PATRICK -> "Patrick"
        LetteringStyle.DANCING -> "Dancing"
        LetteringStyle.CAVEAT -> "Caveat"
        LetteringStyle.REENIE -> "Reenie"
    }

    fun appearance(style: StyleSetting, lettering: LetteringStyle): String =
        "${styleLabel(style)} · ${letteringLabel(lettering)}"

    fun clockLabel(style: ClockStyle): String = when (style) {
        ClockStyle.NONE -> "None"
        ClockStyle.DIGITAL -> "Digital"
        ClockStyle.WORDS -> "Words"
        ClockStyle.ANALOG -> "Analog"
    }

    fun calendarLabel(style: CalendarStyle): String = when (style) {
        CalendarStyle.FULL -> "Full"
        CalendarStyle.SHORT -> "Short"
        CalendarStyle.WEEK -> "Week"
        CalendarStyle.MONTH -> "Month"
    }

    fun header(clock: ClockStyle, calendar: CalendarStyle): String =
        "${clockLabel(clock)} · ${calendarLabel(calendar)}"

    fun defaultLauncher(state: DefaultLauncherState): String = when (state) {
        DefaultLauncherState.DEFAULT -> "Set"
        else -> "Not set"
    }

    /** Forward chevron for summary rows, mirrored in RTL. */
    fun chevron(isRtl: Boolean): String = if (isRtl) "‹" else "›"

    /** Back chevron (points back toward the cover), mirrored in RTL. */
    fun backChevron(isRtl: Boolean): String = if (isRtl) "›" else "‹"

    /** Forward arrow for the "Next quote" pill, mirrored in RTL. */
    fun forwardArrow(isRtl: Boolean): String = if (isRtl) "←" else "→"
}
