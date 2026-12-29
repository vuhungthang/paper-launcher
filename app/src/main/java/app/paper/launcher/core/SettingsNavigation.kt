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

    /**
     * Forward chevron for summary rows. U+203A/U+2039 are Unicode bidi-mirrored
     * characters: Compose mirrors them automatically in RTL layouts, so this
     * always returns the LTR glyph and must NOT be swapped manually (that
     * would double-mirror and point the wrong way in RTL). [isRtl] is kept
     * for call-site symmetry with [forwardArrow].
     */
    fun chevron(isRtl: Boolean): String = "›"

    /** Back chevron (points back toward the cover); see [chevron] on bidi mirroring. */
    fun backChevron(isRtl: Boolean): String = "‹"

    /** Forward arrow for the "Next quote" pill, mirrored manually in RTL (arrows are not bidi-mirrored). */
    fun forwardArrow(isRtl: Boolean): String = if (isRtl) "←" else "→"
}

/**
 * Contrast-critical chrome for Settings cards/inputs, in plain ARGB ints so
 * the exact production colors are unit-testable against [Contrast] on the JVM.
 */
object SettingsChromePolicy {
    /** Unfocused input border: ink at this alpha over [cardSurfaceArgb] passes >= 4.5:1 on all 4 looks. */
    const val INPUT_BORDER_UNFOCUSED_ALPHA = 0.68f

    /** Focused input border: full ink. */
    const val INPUT_BORDER_FOCUSED_ALPHA = 1f

    private const val LIGHT_SURFACE_FRACTION = 0.45f
    private const val DARK_SURFACE_FRACTION = 0.07f

    /**
     * Card/input surface: lightened toward white on light looks (so ink text
     * keeps >= 4.5:1 on PaperLight) and toward ink on dark looks.
     */
    fun cardSurfaceArgb(backgroundArgb: Int, inkArgb: Int, dark: Boolean): Int {
        val target = if (dark) inkArgb else WHITE_ARGB
        val fraction = if (dark) DARK_SURFACE_FRACTION else LIGHT_SURFACE_FRACTION
        return lerpArgb(backgroundArgb, target, fraction)
    }

    /** Effective (composited) input border color for a focus state. */
    fun inputBorderArgb(inkArgb: Int, surfaceArgb: Int, focused: Boolean): Int =
        Contrast.composite(
            foreground = inkArgb,
            background = surfaceArgb,
            alpha = if (focused) INPUT_BORDER_FOCUSED_ALPHA else INPUT_BORDER_UNFOCUSED_ALPHA,
        )

    private const val WHITE_ARGB: Int = -0x1

    private fun lerpArgb(from: Int, to: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        fun channel(shift: Int): Int {
            val start = (from shr shift) and 0xFF
            val end = (to shr shift) and 0xFF
            return Math.round(start + (end - start) * f).coerceIn(0, 255)
        }
        return (channel(24) shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
}
