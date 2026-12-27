package app.paper.launcher

import app.paper.launcher.core.CalendarStyle
import app.paper.launcher.core.ClockStyle
import app.paper.launcher.core.HomeCompactLayout
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.StoredChoicePolicy
import app.paper.launcher.core.StyleSetting
import app.paper.launcher.core.TimeWords
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeWordsTest {
    private fun words(hour: Int, minute: Int) = TimeWords.words(LocalTime.of(hour, minute))

    @Test
    fun noonAndMidnightHaveDedicatedWords() {
        assertEquals("noon", words(12, 0))
        assertEquals("midnight", words(0, 0))
        assertEquals("midnight", words(0, 0))
    }

    @Test
    fun quarterHalfAndPastToRules() {
        assertEquals("quarter past nine", words(9, 15))
        assertEquals("half past nine", words(9, 30))
        assertEquals("quarter to ten", words(9, 45))
        assertEquals("twenty to ten", words(9, 40))
        assertEquals("one to ten", words(9, 59))
        assertEquals("nine o'clock", words(9, 0))
        assertEquals("five past nine", words(9, 5))
        assertEquals("twenty past ten", words(10, 20))
        assertEquals("twenty-five past nine", words(9, 25))
        assertEquals("twenty-nine to eleven", words(10, 31))
        assertEquals("one past twelve", words(0, 1))
        assertEquals("five past two", words(14, 5))
        assertEquals("one o'clock", words(13, 0))
        assertEquals("twenty to twelve", words(11, 40))
        assertEquals("one to twelve", words(23, 59))
        assertEquals("half past twelve", words(12, 30))
        assertEquals("quarter past twelve", words(0, 15))
    }

    @Test
    fun widestCandidatesCoverLongPhrasesForReservedWidth() {
        val widest = TimeWords.widestCandidates()
        val maxLength = (0..23).flatMap { hour ->
            (0..59).map { minute -> words(hour, minute) }
        }.maxOf { it.length }
        assertEquals(true, widest.isNotEmpty())
        assertEquals(true, widest.all { it.length >= maxLength - 2 })
        assertEquals(
            true,
            widest.any { it == words(11, 28) || it == words(12, 23) },
        )
    }
}

class HeaderSettingTest {
    @Test
    fun storedValuesParseWithDefaultsForMissingOrUnknown() {
        assertEquals(ClockStyle.NONE, ClockStyle.DEFAULT)
        assertEquals(CalendarStyle.FULL, CalendarStyle.DEFAULT)
        assertEquals(LetteringStyle.PRINT, LetteringStyle.DEFAULT)
        assertEquals(ClockStyle.NONE, ClockStyle.fromStored(null))
        assertEquals(CalendarStyle.FULL, CalendarStyle.fromStored(null))
        assertEquals(LetteringStyle.PRINT, LetteringStyle.fromStored(null))
        assertEquals(ClockStyle.NONE, ClockStyle.fromStored(""))
        assertEquals(CalendarStyle.FULL, CalendarStyle.fromStored("  "))
        assertEquals(LetteringStyle.PRINT, LetteringStyle.fromStored("  "))
        assertEquals(ClockStyle.NONE, ClockStyle.fromStored("garbage"))
        assertEquals(CalendarStyle.FULL, CalendarStyle.fromStored("year-grid"))
        assertEquals(LetteringStyle.PRINT, LetteringStyle.fromStored("garbage"))
        assertEquals(LetteringStyle.PATRICK, LetteringStyle.fromStored("PATRICK"))
        assertEquals(LetteringStyle.DANCING, LetteringStyle.fromStored(" dancing "))
        assertEquals(LetteringStyle.CAVEAT, LetteringStyle.fromStored("Caveat"))
        assertEquals(LetteringStyle.REENIE, LetteringStyle.fromStored("reEnie"))
        assertEquals(ClockStyle.DIGITAL, ClockStyle.fromStored("DIGITAL"))
        assertEquals(ClockStyle.WORDS, ClockStyle.fromStored(" words "))
        assertEquals(ClockStyle.ANALOG, ClockStyle.fromStored("analog"))
        assertEquals(CalendarStyle.SHORT, CalendarStyle.fromStored("Short"))
        assertEquals(CalendarStyle.WEEK, CalendarStyle.fromStored("week"))
        assertEquals(CalendarStyle.MONTH, CalendarStyle.fromStored(" month "))
    }

    @Test
    fun startupStoredChoiceNeverOverwritesAUserChoice() {
        assertEquals(
            StyleSetting.PAPER,
            StoredChoicePolicy.resolve(
                current = StyleSetting.MONO,
                stored = StyleSetting.PAPER,
                touched = false,
            ),
        )
        assertEquals(
            StyleSetting.MONO,
            StoredChoicePolicy.resolve(
                current = StyleSetting.MONO,
                stored = StyleSetting.PAPER,
                touched = true,
            ),
        )
        assertEquals(
            ClockStyle.DIGITAL,
            StoredChoicePolicy.resolve(
                current = ClockStyle.WORDS,
                stored = ClockStyle.DIGITAL,
                touched = false,
            ),
        )
        assertEquals(
            ClockStyle.WORDS,
            StoredChoicePolicy.resolve(
                current = ClockStyle.WORDS,
                stored = ClockStyle.DIGITAL,
                touched = true,
            ),
        )
        assertEquals(
            CalendarStyle.MONTH,
            StoredChoicePolicy.resolve(
                current = CalendarStyle.WEEK,
                stored = CalendarStyle.MONTH,
                touched = false,
            ),
        )
        assertEquals(
            CalendarStyle.WEEK,
            StoredChoicePolicy.resolve(
                current = CalendarStyle.WEEK,
                stored = CalendarStyle.MONTH,
                touched = true,
            ),
        )
        assertEquals(
            LetteringStyle.DANCING,
            StoredChoicePolicy.resolve(
                current = LetteringStyle.CAVEAT,
                stored = LetteringStyle.DANCING,
                touched = false,
            ),
        )
        assertEquals(
            LetteringStyle.CAVEAT,
            StoredChoicePolicy.resolve(
                current = LetteringStyle.CAVEAT,
                stored = LetteringStyle.DANCING,
                touched = true,
            ),
        )
    }
}

class HomeCompactHeaderHeightTest {
    @Test
    fun requiredFavoritesHeightUsesCompactAndNormalMetrics() {
        assertEquals(
            8f + 6 * 48f + 24f,
            HomeCompactLayout.requiredFavoritesHeightDp(
                visibleCount = 6,
                compact = true,
                bottomInsetDp = 24f,
            ),
            0.001f,
        )
        assertEquals(
            12f + 6 * 50.3f + 28f + 24f,
            HomeCompactLayout.requiredFavoritesHeightDp(
                visibleCount = 6,
                compact = false,
                bottomInsetDp = 24f,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            HomeCompactLayout.requiredFavoritesHeightDp(
                visibleCount = 0,
                compact = true,
                bottomInsetDp = 24f,
            ),
            0.001f,
        )
    }

    @Test
    fun emptyHintHeightIsIncludedWhenThereAreNoFavorites() {
        assertEquals(
            8f + 20f + 24f,
            HomeCompactLayout.requiredFavoritesHeightDp(
                visibleCount = 0,
                compact = true,
                bottomInsetDp = 24f,
                emptyHintHeightDp = 20f,
            ),
            0.001f,
        )
        assertEquals(
            12f + 20f + 28f + 24f,
            HomeCompactLayout.requiredFavoritesHeightDp(
                visibleCount = 0,
                compact = false,
                bottomInsetDp = 24f,
                emptyHintHeightDp = 20f,
            ),
            0.001f,
        )
    }

    @Test
    fun minimumFavoritesHeightReservesOneFullScrollableRow() {
        assertEquals(
            8f + 48f + 24f,
            HomeCompactLayout.minimumFavoritesHeightDp(
                compact = true,
                bottomInsetDp = 24f,
            ),
            0.001f,
        )
        assertEquals(
            12f + 50.3f + 28f + 24f,
            HomeCompactLayout.minimumFavoritesHeightDp(
                compact = false,
                bottomInsetDp = 24f,
            ),
            0.001f,
        )
    }

    @Test
    fun headerSelectionMinimumUsesEmptyHintHeightWhenNoFavorites() {
        assertEquals(
            8f + 20f + 24f,
            HomeCompactLayout.headerSelectionMinimumFavoritesHeightDp(
                visibleCount = 0,
                compact = true,
                bottomInsetDp = 24f,
                emptyHintHeightDp = 20f,
            ),
            0.001f,
        )
        assertEquals(
            12f + 20f + 28f + 24f,
            HomeCompactLayout.headerSelectionMinimumFavoritesHeightDp(
                visibleCount = 0,
                compact = false,
                bottomInsetDp = 24f,
                emptyHintHeightDp = 20f,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            HomeCompactLayout.headerSelectionMinimumFavoritesHeightDp(
                visibleCount = 0,
                compact = true,
                bottomInsetDp = 24f,
                emptyHintHeightDp = 0f,
            ),
            0.001f,
        )
        assertEquals(
            8f + 48f + 24f,
            HomeCompactLayout.headerSelectionMinimumFavoritesHeightDp(
                visibleCount = 3,
                compact = true,
                bottomInsetDp = 24f,
                emptyHintHeightDp = 20f,
            ),
            0.001f,
        )
    }
}
