package app.paper.launcher

import app.paper.launcher.core.Contrast
import app.paper.launcher.core.DateFormatting
import app.paper.launcher.core.Motion
import app.paper.launcher.core.StyleSetting
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DateFormattingTest {
    private val instant = Instant.parse("2026-12-26T23:30:00Z")

    @Test
    fun formatsWeekdayAndMonthDayInEnglish() {
        val labels = DateFormatting.format(instant, ZoneId.of("UTC"), Locale.US)
        assertEquals("Saturday", labels.weekday)
        assertEquals("December 26", labels.monthDay)
    }

    @Test
    fun followsTimeZoneAcrossMidnight() {
        val utc = DateFormatting.format(instant, ZoneId.of("UTC"), Locale.US)
        val vietnam = DateFormatting.format(instant, ZoneId.of("Asia/Ho_Chi_Minh"), Locale.US)
        assertEquals("Saturday", utc.weekday)
        assertEquals("December 26", utc.monthDay)
        assertEquals("Sunday", vietnam.weekday)
        assertEquals("December 27", vietnam.monthDay)
    }

    @Test
    fun dateChangesAtMidnightBoundary() {
        val before = DateFormatting.format(
            Instant.parse("2026-12-26T23:59:59.999Z"),
            ZoneId.of("UTC"),
            Locale.US,
        )
        val after = DateFormatting.format(
            Instant.parse("2026-12-27T00:00:00.000Z"),
            ZoneId.of("UTC"),
            Locale.US,
        )
        assertEquals("Saturday", before.weekday)
        assertEquals("December 26", before.monthDay)
        assertEquals("Sunday", after.weekday)
        assertEquals("December 27", after.monthDay)
    }

    @Test
    fun millisUntilNextMidnightIsExactAndOneShot() {
        val utc = ZoneId.of("UTC")
        assertEquals(
            60_000L,
            DateFormatting.millisUntilNextMidnight(ZonedDateTime.of(2026, 12, 26, 23, 59, 0, 0, utc)),
        )
        assertEquals(
            500L,
            DateFormatting.millisUntilNextMidnight(ZonedDateTime.of(2026, 12, 26, 23, 59, 59, 500_000_000, utc)),
        )
        assertEquals(
            43_200_000L,
            DateFormatting.millisUntilNextMidnight(ZonedDateTime.of(2026, 12, 26, 12, 0, 0, 0, utc)),
        )
        assertEquals(
            86_400_000L,
            DateFormatting.millisUntilNextMidnight(ZonedDateTime.of(2026, 12, 27, 0, 0, 0, 0, utc)),
        )
        // Sub-millisecond remainder rounds up rather than to 0 (never wake before midnight).
        assertEquals(
            1L,
            DateFormatting.millisUntilNextMidnight(ZonedDateTime.of(2026, 12, 26, 23, 59, 59, 999_500_000, utc)),
        )
        assertEquals(
            1L,
            DateFormatting.millisUntilNextMidnight(ZonedDateTime.of(2026, 12, 26, 23, 59, 59, 999_999_999, utc)),
        )
    }

    @Test
    fun followsLocale() {
        val english = DateFormatting.format(instant, ZoneId.of("UTC"), Locale.US)
        val french = DateFormatting.format(instant, ZoneId.of("UTC"), Locale.FRENCH)
        assertNotEquals(english.weekday, french.weekday)
        assertNotEquals(english.monthDay, french.monthDay)
        assertTrue(french.monthDay.endsWith("26"))
    }

    @Test
    fun leapDayFormatsCorrectly() {
        val leap = Instant.parse("2028-02-29T12:00:00Z")
        val labels = DateFormatting.format(leap, ZoneId.of("UTC"), Locale.US)
        assertEquals("Tuesday", labels.weekday)
        assertEquals("February 29", labels.monthDay)
    }
}

class StyleSettingTest {
    @Test
    fun defaultsToMonoAndParsesStoredValues() {
        assertEquals(StyleSetting.MONO, StyleSetting.DEFAULT)
        assertEquals(StyleSetting.MONO, StyleSetting.fromStored(null))
        assertEquals(StyleSetting.MONO, StyleSetting.fromStored(""))
        assertEquals(StyleSetting.MONO, StyleSetting.fromStored("garbage"))
        assertEquals(StyleSetting.MONO, StyleSetting.fromStored("mono"))
        assertEquals(StyleSetting.MONO, StyleSetting.fromStored(" MONO "))
        assertEquals(StyleSetting.PAPER, StyleSetting.fromStored("paper"))
        assertEquals(StyleSetting.PAPER, StyleSetting.fromStored("Paper"))
        assertNotEquals(StyleSetting.MONO.stored, StyleSetting.PAPER.stored)
    }
}

class MotionTest {
    @Test
    fun uses160msAndRespectsRemoveAnimations() {
        assertEquals(160, Motion.DURATION_MS)
        assertEquals(160, Motion.effectiveDuration(1f))
        assertEquals(160, Motion.effectiveDuration(0.5f))
        assertEquals(0, Motion.effectiveDuration(0f))
        assertEquals(0, Motion.effectiveDuration(-1f))
    }
}

class ContrastTest {
    private val paperLightBg = 0xFFEFECE5.toInt()
    private val paperLightInk = 0xFF292824.toInt()
    private val paperDarkBg = 0xFF171614.toInt()
    private val paperDarkInk = 0xFFEDE6DA.toInt()
    private val paperDarkAccent = 0xFFC9954C.toInt()
    private val monoWhite = 0xFFFFFFFF.toInt()
    private val monoBlack = 0xFF000000.toInt()

    @Test
    fun bodyTextMeets45InAllFourLooks() {
        assertTrue(Contrast.ratio(paperLightInk, paperLightBg) >= 4.5)
        assertTrue(Contrast.ratio(paperDarkInk, paperDarkBg) >= 4.5)
        assertTrue(Contrast.ratio(monoBlack, monoWhite) >= 4.5)
        assertTrue(Contrast.ratio(monoWhite, monoBlack) >= 4.5)
        assertEquals(21.0, Contrast.ratio(monoBlack, monoWhite), 0.05)
        assertEquals(12.51, Contrast.ratio(paperLightInk, paperLightBg), 0.05)
        assertEquals(14.58, Contrast.ratio(paperDarkInk, paperDarkBg), 0.05)
    }

    @Test
    fun secondaryTextAt72PercentStillMeets45() {
        val secondary = 0.72f
        val paperLightRatio = Contrast.ratio(Contrast.composite(paperLightInk, paperLightBg, secondary), paperLightBg)
        val paperDarkRatio = Contrast.ratio(Contrast.composite(paperDarkInk, paperDarkBg, secondary), paperDarkBg)
        val monoWhiteRatio = Contrast.ratio(Contrast.composite(monoBlack, monoWhite, secondary), monoWhite)
        val monoBlackRatio = Contrast.ratio(Contrast.composite(monoWhite, monoBlack, secondary), monoBlack)
        assertTrue(paperLightRatio >= 4.5)
        assertTrue(paperDarkRatio >= 4.5)
        assertTrue(monoWhiteRatio >= 4.5)
        assertTrue(monoBlackRatio >= 4.5)
        assertEquals(5.42, paperLightRatio, 0.02)
        assertEquals(8.01, paperDarkRatio, 0.02)
        assertEquals(9.29, monoWhiteRatio, 0.02)
        assertEquals(10.59, monoBlackRatio, 0.02)
    }

    @Test
    fun darkAmberAccentMeets45() {
        assertTrue(Contrast.ratio(paperDarkAccent, paperDarkBg) >= 4.5)
    }
}
