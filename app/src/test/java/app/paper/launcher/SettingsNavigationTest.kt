package app.paper.launcher

import app.paper.launcher.core.CalendarStyle
import app.paper.launcher.core.ClockStyle
import app.paper.launcher.core.Contrast
import app.paper.launcher.core.DefaultLauncherState
import app.paper.launcher.core.HomeMode
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.SettingsBackAction
import app.paper.launcher.core.SettingsChapter
import app.paper.launcher.core.SettingsChromePolicy
import app.paper.launcher.core.SettingsNavigationPolicy
import app.paper.launcher.core.SettingsSummaries
import app.paper.launcher.core.StyleSetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsNavigationPolicyTest {
    @Test
    fun backInsideSubPageReturnsToIndexCover() {
        // Every chapter is a sub-page; the cover is null.
        for (chapter in SettingsChapter.entries) {
            assertEquals(
                SettingsBackAction.RETURN_TO_INDEX,
                SettingsNavigationPolicy.backAction(chapter, pickerOpen = false),
            )
            assertNull(SettingsNavigationPolicy.chapterAfterBack(chapter, pickerOpen = false))
        }
    }

    @Test
    fun backOnIndexCoverClosesSettings() {
        // Null chapter = Book Index cover.
        assertEquals(
            SettingsBackAction.CLOSE_SETTINGS,
            SettingsNavigationPolicy.backAction(null, pickerOpen = false),
        )
        assertNull(SettingsNavigationPolicy.chapterAfterBack(null, pickerOpen = false))
    }

    @Test
    fun backWithPickerOpenClosesPickerFirstAndKeepsChapter() {
        // Picker is opened from the Favorites chapter; Back must reveal that
        // same chapter, not jump to the cover or close Settings.
        assertEquals(
            SettingsBackAction.CLOSE_PICKER,
            SettingsNavigationPolicy.backAction(SettingsChapter.FAVORITES, pickerOpen = true),
        )
        assertEquals(
            SettingsChapter.FAVORITES,
            SettingsNavigationPolicy.chapterAfterBack(SettingsChapter.FAVORITES, pickerOpen = true),
        )
        assertEquals(
            SettingsBackAction.CLOSE_PICKER,
            SettingsNavigationPolicy.backAction(null, pickerOpen = true),
        )
    }

    @Test
    fun closingSettingsResetsToCoverSoReopeningIsClean() {
        assertNull(SettingsNavigationPolicy.INITIAL_CHAPTER)
        assertNull(SettingsNavigationPolicy.chapterOnClose())
        for (chapter in SettingsChapter.entries) {
            assertNull(SettingsNavigationPolicy.chapterAfterBack(chapter, pickerOpen = false))
            assertNull(SettingsNavigationPolicy.chapterOnClose())
        }
    }

    @Test
    fun secondIndexRowFollowsHomeMode() {
        assertEquals(SettingsChapter.QUOTES, SettingsNavigationPolicy.secondRowChapter(HomeMode.MARGINALIA))
        assertEquals(SettingsChapter.FAVORITES, SettingsNavigationPolicy.secondRowChapter(HomeMode.FAVORITES))
        assertEquals(
            listOf(
                SettingsChapter.HOME,
                SettingsChapter.QUOTES,
                SettingsChapter.APPEARANCE,
                SettingsChapter.HEADER,
            ),
            SettingsNavigationPolicy.indexChapters(HomeMode.MARGINALIA),
        )
        assertEquals(
            listOf(
                SettingsChapter.HOME,
                SettingsChapter.FAVORITES,
                SettingsChapter.APPEARANCE,
                SettingsChapter.HEADER,
            ),
            SettingsNavigationPolicy.indexChapters(HomeMode.FAVORITES),
        )
    }

    @Test
    fun chapterTitlesMatchBookIndex() {
        assertEquals("Home", SettingsChapter.HOME.title)
        assertEquals("Quotes", SettingsChapter.QUOTES.title)
        assertEquals("Favorites", SettingsChapter.FAVORITES.title)
        assertEquals("Appearance", SettingsChapter.APPEARANCE.title)
        assertEquals("Header", SettingsChapter.HEADER.title)
    }
}

class SettingsSummariesTest {
    @Test
    fun homeAndDescriptions() {
        assertEquals("Favorites", SettingsSummaries.homeMode(HomeMode.FAVORITES))
        assertEquals("Marginalia", SettingsSummaries.homeMode(HomeMode.MARGINALIA))
        assertTrue(SettingsSummaries.homeDescription(HomeMode.FAVORITES).isNotBlank())
        assertTrue(SettingsSummaries.homeDescription(HomeMode.MARGINALIA).isNotBlank())
    }

    @Test
    fun quotesSummaryCountsBuiltInAndYours() {
        assertEquals("87 built-in", SettingsSummaries.quotes(0, 87))
        assertEquals("87 built-in · 1 yours", SettingsSummaries.quotes(1, 87))
        assertEquals("87 built-in · 12 yours", SettingsSummaries.quotes(12, 87))
        // Hostile counts clamp instead of printing negatives.
        assertEquals("87 built-in", SettingsSummaries.quotes(-3, 87))
        assertEquals("0 built-in · 2 yours", SettingsSummaries.quotes(2, -1))
    }

    @Test
    fun favoritesSummaryEmptySingleAndPlural() {
        assertEquals("Empty", SettingsSummaries.favorites(0))
        assertEquals("Empty", SettingsSummaries.favorites(-1))
        assertEquals("1 app", SettingsSummaries.favorites(1))
        assertEquals("2 apps", SettingsSummaries.favorites(2))
        assertEquals("5 apps", SettingsSummaries.favorites(5))
    }

    @Test
    fun appearanceSummaryShowsStyleAndLettering() {
        assertEquals(
            "Paper · Caveat",
            SettingsSummaries.appearance(StyleSetting.PAPER, LetteringStyle.CAVEAT),
        )
        assertEquals(
            "Mono · Print",
            SettingsSummaries.appearance(StyleSetting.MONO, LetteringStyle.PRINT),
        )
        assertEquals(
            "Mono · Patrick",
            SettingsSummaries.appearance(StyleSetting.MONO, LetteringStyle.PATRICK),
        )
        assertEquals(
            "Paper · Dancing",
            SettingsSummaries.appearance(StyleSetting.PAPER, LetteringStyle.DANCING),
        )
        assertEquals(
            "Paper · Reenie",
            SettingsSummaries.appearance(StyleSetting.PAPER, LetteringStyle.REENIE),
        )
    }

    @Test
    fun headerSummaryShowsClockAndCalendar() {
        assertEquals(
            "Digital · Month",
            SettingsSummaries.header(ClockStyle.DIGITAL, CalendarStyle.MONTH),
        )
        assertEquals(
            "None · Full",
            SettingsSummaries.header(ClockStyle.NONE, CalendarStyle.FULL),
        )
        assertEquals(
            "Words · Short",
            SettingsSummaries.header(ClockStyle.WORDS, CalendarStyle.SHORT),
        )
        assertEquals(
            "Analog · Week",
            SettingsSummaries.header(ClockStyle.ANALOG, CalendarStyle.WEEK),
        )
    }

    @Test
    fun defaultLauncherSummary() {
        assertEquals("Set", SettingsSummaries.defaultLauncher(DefaultLauncherState.DEFAULT))
        assertEquals("Not set", SettingsSummaries.defaultLauncher(DefaultLauncherState.NOT_DEFAULT))
        assertEquals("Not set", SettingsSummaries.defaultLauncher(DefaultLauncherState.UNKNOWN))
    }

    @Test
    fun chevronsAreBidiMirroredByComposeNotManuallySwapped() {
        // U+203A/U+2039 are Unicode bidi-mirrored: Compose flips them in RTL
        // automatically, so manually swapping here would double-mirror them
        // and point the wrong way. Both layouts must get the same glyph.
        assertEquals("›", SettingsSummaries.chevron(isRtl = false))
        assertEquals("›", SettingsSummaries.chevron(isRtl = true))
        assertEquals("‹", SettingsSummaries.backChevron(isRtl = false))
        assertEquals("‹", SettingsSummaries.backChevron(isRtl = true))
        // Arrows are not bidi-mirrored, so the pill arrow still swaps manually.
        assertEquals("→", SettingsSummaries.forwardArrow(isRtl = false))
        assertEquals("←", SettingsSummaries.forwardArrow(isRtl = true))
    }
}

class SettingsInputBorderContrastTest {
    // Exact PaperLooks colors (background, ink, dark) for all 4 looks.
    private data class LookArgb(val name: String, val background: Int, val ink: Int, val dark: Boolean)

    private val looks = listOf(
        LookArgb("PaperLight", 0xFFEFECE5.toInt(), 0xFF292824.toInt(), dark = false),
        LookArgb("PaperDark", 0xFF171614.toInt(), 0xFFEDE6DA.toInt(), dark = true),
        LookArgb("MonoWhite", 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), dark = false),
        LookArgb("MonoBlack", 0xFF000000.toInt(), 0xFFFFFFFF.toInt(), dark = true),
    )

    @Test
    fun unfocusedAndFocusedInputBordersPass45AgainstCardSurfaceOnAllLooks() {
        for (look in looks) {
            val surface = SettingsChromePolicy.cardSurfaceArgb(
                backgroundArgb = look.background,
                inkArgb = look.ink,
                dark = look.dark,
            )
            for (focused in listOf(false, true)) {
                val border = SettingsChromePolicy.inputBorderArgb(
                    inkArgb = look.ink,
                    surfaceArgb = surface,
                    focused = focused,
                )
                val ratio = Contrast.ratio(border, surface)
                assertTrue(
                    "${look.name} focused=$focused border vs card surface = $ratio (< 4.5)",
                    ratio >= 4.5,
                )
                // The border's outer edge sits against the page background too.
                val ratioVsPage = Contrast.ratio(border, look.background)
                assertTrue(
                    "${look.name} focused=$focused border vs page background = $ratioVsPage (< 4.5)",
                    ratioVsPage >= 4.5,
                )
            }
        }
    }

    @Test
    fun borderAlphasAreTheTestedConstants() {
        // Guards the documented DG values against a silent alpha regression:
        // 0.4f unfocused computed to 2.31:1-3.67:1 and failed; 0.68f passes.
        assertEquals(0.68f, SettingsChromePolicy.INPUT_BORDER_UNFOCUSED_ALPHA, 0f)
        assertEquals(1f, SettingsChromePolicy.INPUT_BORDER_FOCUSED_ALPHA, 0f)
    }

    @Test
    fun cardSurfaceLightensLightLooksAndDarkLooksTowardInk() {
        val paperLightSurface = SettingsChromePolicy.cardSurfaceArgb(
            backgroundArgb = 0xFFEFECE5.toInt(),
            inkArgb = 0xFF292824.toInt(),
            dark = false,
        )
        // PaperLight #EFECE5 lightened 45% toward white is #F6F5F1-ish.
        assertEquals(0xFFF6F5F1.toInt(), paperLightSurface)
        val monoBlackSurface = SettingsChromePolicy.cardSurfaceArgb(
            backgroundArgb = 0xFF000000.toInt(),
            inkArgb = 0xFFFFFFFF.toInt(),
            dark = true,
        )
        assertEquals(0xFF121212.toInt(), monoBlackSurface)
    }
}
