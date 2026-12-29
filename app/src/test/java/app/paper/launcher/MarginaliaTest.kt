package app.paper.launcher

import app.paper.launcher.core.HomeMode
import app.paper.launcher.core.HomeModePolicy
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.MarginaliaLayoutPolicy
import app.paper.launcher.core.MarginaliaPaperLettering
import app.paper.launcher.core.MarginaliaQuote
import app.paper.launcher.core.MarginaliaQuoteCodec
import app.paper.launcher.core.MarginaliaQuotes
import app.paper.launcher.core.MarginaliaSelection
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarginaliaHomeModeTest {
    @Test
    fun defaultModeIsFavorites() {
        assertEquals(HomeMode.FAVORITES, HomeMode.DEFAULT)
        assertEquals(HomeMode.FAVORITES, HomeMode.fromStored(null))
        assertEquals(HomeMode.FAVORITES, HomeMode.fromStored(""))
        assertEquals(HomeMode.FAVORITES, HomeMode.fromStored("  "))
        assertEquals(HomeMode.FAVORITES, HomeMode.fromStored("garbage"))
        assertEquals(HomeMode.MARGINALIA, HomeMode.fromStored("marginalia"))
        assertEquals(HomeMode.MARGINALIA, HomeMode.fromStored(" MARGINALIA "))
        assertEquals(HomeMode.FAVORITES, HomeMode.fromStored("Favorites"))
    }

    @Test
    fun favoritesPreservedAcrossModeToggles() {
        val saved = listOf("Phone", "Messages", "Camera")
        assertEquals(saved, HomeModePolicy.visibleFavorites(HomeMode.FAVORITES, saved))
        assertEquals(emptyList<String>(), HomeModePolicy.visibleFavorites(HomeMode.MARGINALIA, saved))
        // The stored list is untouched by hiding, so switching back restores it intact.
        assertEquals(saved, HomeModePolicy.visibleFavorites(HomeMode.FAVORITES, saved))
        assertEquals(listOf("Phone", "Messages", "Camera"), saved)
        assertTrue(HomeModePolicy.showsFavorites(HomeMode.FAVORITES))
        assertTrue(HomeModePolicy.showsMarginalia(HomeMode.MARGINALIA))
    }
}

class MarginaliaSelectionTest {
    private val builtIn = MarginaliaQuotes.BUILT_IN

    @Test
    fun selectionIsDeterministicAndStableAllDay() {
        val first = MarginaliaSelection.forEpochDay(20_000L, emptyList())
        val again = MarginaliaSelection.forEpochDay(20_000L, emptyList())
        assertEquals(first, again)
        val morning = ZonedDateTime.of(LocalDate.of(2026, 12, 28), LocalTime.of(0, 1), ZoneId.of("UTC"))
        val night = ZonedDateTime.of(LocalDate.of(2026, 12, 28), LocalTime.of(23, 59), ZoneId.of("UTC"))
        assertEquals(
            MarginaliaSelection.forDateTime(morning, emptyList()),
            MarginaliaSelection.forDateTime(night, emptyList()),
        )
    }

    @Test
    fun selectionAdvancesAtMidnightAndWrapsByPoolSize() {
        val size = builtIn.size.toLong()
        assertEquals(builtIn[0], MarginaliaSelection.forEpochDay(0L, emptyList()))
        assertEquals(builtIn[1], MarginaliaSelection.forEpochDay(1L, emptyList()))
        assertEquals(builtIn[0], MarginaliaSelection.forEpochDay(size, emptyList()))
        assertEquals(
            MarginaliaSelection.forDate(LocalDate.of(2026, 12, 28), emptyList()),
            MarginaliaSelection.forDate(LocalDate.of(2026, 12, 28).plusDays(size), emptyList()),
        )
        assertTrue(
            MarginaliaSelection.forDate(LocalDate.of(2026, 12, 31), emptyList()) !=
                MarginaliaSelection.forDate(LocalDate.of(2027, 1, 1), emptyList()),
        )
        // Days before the epoch still resolve deterministically.
        assertEquals(builtIn.last(), MarginaliaSelection.forEpochDay(-1L, emptyList()))
        // Leap-day boundaries advance by exactly one epoch day.
        assertEquals(
            MarginaliaSelection.forEpochDay(LocalDate.of(2024, 2, 29).toEpochDay() + 1, emptyList()),
            MarginaliaSelection.forDate(LocalDate.of(2024, 3, 1), emptyList()),
        )
    }

    @Test
    fun singleCustomQuoteShowsImmediatelyAndCustomsRotateDaily() {
        val only = MarginaliaQuote("My own passage for today.")
        for (day in listOf(0L, 1L, 20_000L, -5L)) {
            assertEquals(only, MarginaliaSelection.forEpochDay(day, listOf(only)))
        }
        val first = MarginaliaQuote("First passage.", "A")
        val second = MarginaliaQuote("Second passage.", "B")
        val customs = listOf(first, second)
        assertEquals(first, MarginaliaSelection.forEpochDay(0L, customs))
        assertEquals(second, MarginaliaSelection.forEpochDay(1L, customs))
        assertEquals(first, MarginaliaSelection.forEpochDay(2L, customs))
        assertEquals(second, MarginaliaSelection.forEpochDay(-1L, customs))
    }

    @Test
    fun emptyCustomListFallsBackToBuiltInQuotes() {
        assertEquals(builtIn[3], MarginaliaSelection.forEpochDay(3L, emptyList()))
        assertEquals(builtIn[3], MarginaliaSelection.forEpochDay(3L, listOf()))
    }
}

class MarginaliaBuiltInQuotesTest {
    @Test
    fun builtInCollectionIsAboutSixtyQuietQuotesIncludingGandhi() {
        val quotes = MarginaliaQuotes.BUILT_IN
        assertEquals(60, quotes.size)
        assertTrue(
            quotes.any {
                it.text == "There is more to life than increasing its speed." &&
                    it.attribution == "Mahatma Gandhi"
            },
        )
        for (quote in quotes) {
            assertTrue(quote.text.isNotBlank())
            assertTrue(quote.text.length <= 140)
            assertTrue("quote mark in: ${quote.text}", !quote.text.contains('"'))
            assertTrue(!quote.text.startsWith("“") && !quote.text.endsWith("”"))
            assertEquals(quote.text.trim(), quote.text)
            quote.attribution?.let { assertTrue(it.isNotBlank()) }
        }
        assertEquals(quotes.size, quotes.distinct().size)
    }

    @Test
    fun builtInCorpusHasNoMotivationalMaximsOrFlaggedDoubtfulLines() {
        val banned = listOf(
            "does not kill us makes us stronger",
            "Fortune favors the bold",
            "Fall seven times",
            "What we think, we become",
            "darkest night will end",
            "you don't have to be perfect",
            "forever free",
            "The wound is the place where the Light enters you",
            "Wherever you stand, be the soul of that place",
            "house without books is like a room without a soul",
            "Wise men speak because they have something to say",
            "Whoever is happy will make others happy too",
            "soul would have no rainbow",
            "Everything has beauty, but not everyone sees it",
            "were seen dancing were thought to be insane",
            "and sings when the dawn is still dark",
            "Do not seek to follow in the footsteps of the wise",
        )
        for (quote in MarginaliaQuotes.BUILT_IN) {
            for (phrase in banned) {
                assertTrue("flagged phrase '$phrase' in: ${quote.text}", !quote.text.contains(phrase))
            }
            assertTrue("doubtful attribution in: ${quote.text}", quote.attribution != "Japanese proverb")
            assertTrue(quote.attribution != "Buddha")
            assertTrue(quote.attribution != "Virgil" || !quote.text.contains("Fortune"))
        }
    }
}

class MarginaliaQuoteEditingTest {
    @Test
    fun normalizeTrimsAndRejectsBlankText() {
        assertNull(MarginaliaQuotes.normalize("   ", "Author"))
        assertNull(MarginaliaQuotes.normalize("", null))
        assertNull(MarginaliaQuotes.normalize("\n\t ", null))
        assertEquals(
            MarginaliaQuote("A quiet sentence."),
            MarginaliaQuotes.normalize("  A quiet sentence.  ", "   "),
        )
        assertEquals(
            MarginaliaQuote("A quiet sentence.", "Some Author"),
            MarginaliaQuotes.normalize(" A quiet sentence. ", "  Some Author "),
        )
    }

    @Test
    fun blankAttributionIsOmittedFromDisplay() {
        assertNull(MarginaliaQuotes.attributionForDisplay(MarginaliaQuote("Text.")))
        assertNull(MarginaliaQuotes.attributionForDisplay(MarginaliaQuote("Text.", "   ")))
        assertEquals("Author", MarginaliaQuotes.attributionForDisplay(MarginaliaQuote("Text.", " Author ")))
    }

    @Test
    fun codecRoundTripsAddAndDeletePersistence() {
        val quotes = listOf(
            MarginaliaQuote("First\nwith\ttabs\\and slash.", "Auth\\or"),
            MarginaliaQuote("Second passage, no attribution."),
            MarginaliaQuote("Wiener — a passage with unicode ✓.", "Æthel"),
        )
        assertEquals(quotes, MarginaliaQuoteCodec.decode(MarginaliaQuoteCodec.encode(quotes)))
        val afterDelete = quotes.drop(1)
        assertEquals(afterDelete, MarginaliaQuoteCodec.decode(MarginaliaQuoteCodec.encode(afterDelete)))
        assertEquals(emptyList<MarginaliaQuote>(), MarginaliaQuoteCodec.decode(MarginaliaQuoteCodec.encode(emptyList())))
    }

    @Test
    fun codecPreservesSeparatorsQuotesEmojiRtlCjkAndVietnamese() {
        val quotes = listOf(
            MarginaliaQuote("a | b = c, \"quoted\" and 'single'", "x|y=z"),
            MarginaliaQuote("Emoji 😀 and مرحبا بالعالم", "مؤلف"),
            MarginaliaQuote("中文引言与 cuộc sống tốt đẹp hơn mỗi ngày.", "Nguyễn Khải"),
        )
        assertEquals(quotes, MarginaliaQuoteCodec.decode(MarginaliaQuoteCodec.encode(quotes)))
    }

    @Test
    fun deletingDisplayedQuoteByIndexFallsBackCleanly() {
        val shown = MarginaliaQuote("Currently displayed.", "Me")
        val customs = listOf(shown)
        val date = LocalDate.of(2026, 12, 28)
        assertEquals(shown, MarginaliaSelection.forDate(date, customs))
        val empty = MarginaliaQuotes.removeAt(customs, 0)
        assertEquals(emptyList<MarginaliaQuote>(), empty)
        assertEquals(
            MarginaliaSelection.forDate(date, emptyList()),
            MarginaliaSelection.forDate(date, empty),
        )
        // Out-of-range removal is a no-op, and duplicates delete one occurrence only.
        assertEquals(customs, MarginaliaQuotes.removeAt(customs, 5))
        val duplicates = listOf(shown, shown)
        assertEquals(listOf(shown), MarginaliaQuotes.removeAt(duplicates, 1))
        assertEquals(listOf(shown), MarginaliaQuotes.removeAt(duplicates, 0))
    }

    @Test
    fun codecRejectsOversizedHostileStoredData() {
        val hostile = "v1\n" + "x".repeat(MarginaliaQuoteCodec.MAX_STORED_CHARS + 1)
        assertEquals(emptyList<MarginaliaQuote>(), MarginaliaQuoteCodec.decode(hostile))
    }

    @Test
    fun quoteLineBudgetShrinksAtLargeFontScaleAndReservesAttribution() {
        // ~38dp lines in a 330dp capped block: capped at MAX_QUOTE_LINES without attribution.
        assertEquals(
            MarginaliaLayoutPolicy.MAX_QUOTE_LINES,
            MarginaliaLayoutPolicy.quoteMaxLines(
                availableHeightDp = 330f,
                quoteLineHeightDp = 38f,
            ),
        )
        assertEquals(6, MarginaliaLayoutPolicy.MAX_QUOTE_LINES)
        assertEquals(0.40f, MarginaliaLayoutPolicy.QUOTE_HEIGHT_FRACTION, 0.001f)
        assertEquals(
            4,
            MarginaliaLayoutPolicy.quoteMaxLines(
                availableHeightDp = 330f,
                quoteLineHeightDp = 38f,
                attributionReservedDp = 150f,
            ),
        )
        assertEquals(
            1,
            MarginaliaLayoutPolicy.quoteMaxLines(
                availableHeightDp = 40f,
                quoteLineHeightDp = 38f,
                attributionReservedDp = 140f,
            ),
        )
        assertEquals(
            1,
            MarginaliaLayoutPolicy.quoteMaxLines(availableHeightDp = 0f, quoteLineHeightDp = 38f),
        )
    }

    @Test
    fun standardScreenQuoteBlockStaysAboveBottomThird() {
        // DG end-to-end repro: 412x915.6dp Mono screen, 24dp bottom inset,
        // headerBottom 244.8, inner height 646.8 (915.6 - 244.8 - 24). The quote
        // block bottom must finish at or above the 610.4dp bottom-third ceiling
        // even for a max-line custom quote with attribution.
        val viewportHeightDp = 915.6f
        val headerBottomDp = 244.8f
        val innerHeightDp = 646.8f
        val ceilingDp = MarginaliaLayoutPolicy.bottomThirdCeilingDp(viewportHeightDp)
        assertEquals(610.4f, ceilingDp, 0.01f)
        val maxBlockHeightDp = MarginaliaLayoutPolicy.maxBlockHeightDp(
            headerBottomDp = headerBottomDp,
            viewportHeightDp = viewportHeightDp,
            innerHeightDp = innerHeightDp,
            compact = false,
        )
        // A block using the full allowance lands exactly on the ceiling.
        assertEquals(
            ceilingDp,
            MarginaliaLayoutPolicy.blockBottomDp(headerBottomDp, innerHeightDp, maxBlockHeightDp),
            0.01f,
        )
        // Mono metrics: 30sp quote at 1.28 line height, 16sp attribution + 14dp gap.
        val lineHeightDp = 38.4f
        val attributionReservedDp = 18.2f + 14f
        val lines = MarginaliaLayoutPolicy.quoteMaxLines(
            availableHeightDp = maxBlockHeightDp,
            quoteLineHeightDp = lineHeightDp,
            attributionReservedDp = attributionReservedDp,
        )
        assertEquals(5, lines)
        val blockHeightDp = lines * lineHeightDp + attributionReservedDp
        assertTrue(blockHeightDp <= maxBlockHeightDp)
        val blockBottomDp = MarginaliaLayoutPolicy.blockBottomDp(
            headerBottomDp = headerBottomDp,
            innerHeightDp = innerHeightDp,
            blockHeightDp = blockHeightDp,
        )
        assertEquals(
            headerBottomDp + 0.30f * (innerHeightDp - blockHeightDp) + blockHeightDp,
            blockBottomDp,
            0.01f,
        )
        assertTrue("block bottom $blockBottomDp must be <= ceiling $ceilingDp", blockBottomDp <= ceilingDp)
        // At 200% font scale the line budget shrinks instead of overflowing.
        assertTrue(
            MarginaliaLayoutPolicy.quoteMaxLines(
                availableHeightDp = maxBlockHeightDp,
                quoteLineHeightDp = lineHeightDp * 2f,
                attributionReservedDp = attributionReservedDp * 2f,
            ) < lines,
        )
        // Compact screens keep the plain fraction cap (no ceiling guarantee needed there).
        assertEquals(
            innerHeightDp * MarginaliaLayoutPolicy.QUOTE_HEIGHT_FRACTION,
            MarginaliaLayoutPolicy.maxBlockHeightDp(
                headerBottomDp = headerBottomDp,
                viewportHeightDp = viewportHeightDp,
                innerHeightDp = innerHeightDp,
                compact = true,
            ),
            0.01f,
        )
    }

    @Test
    fun zeroWidthAndFormatOnlyInputIsRejected() {
        assertNull(MarginaliaQuotes.normalize("\u200B", null))
        assertNull(MarginaliaQuotes.normalize("\uFEFF", null))
        assertNull(MarginaliaQuotes.normalize(" \u200B\u200D\u2060 ", "Author"))
        assertEquals(
            MarginaliaQuote("A quiet sentence."),
            MarginaliaQuotes.normalize("A quiet sentence.", "\u200B"),
        )
        assertNull(MarginaliaQuotes.attributionForDisplay(MarginaliaQuote("Text.", "\uFEFF")))
        assertTrue(!MarginaliaQuotes.hasVisibleText("\u200B\uFEFF"))
        // Invisible fillers whose Unicode type is not FORMAT are also rejected.
        assertTrue(!MarginaliaQuotes.hasVisibleText("\u034F"))
        assertTrue(!MarginaliaQuotes.hasVisibleText("\u3164"))
        assertTrue(!MarginaliaQuotes.hasVisibleText("\u115F\u1160\uFFA0\u2800"))
        assertNull(MarginaliaQuotes.normalize("\u034F\u3164", null))
        assertEquals(
            MarginaliaQuote("A quiet sentence."),
            MarginaliaQuotes.normalize("A quiet sentence.", "\u3164"),
        )
        assertTrue(MarginaliaQuotes.hasVisibleText("x\u034F"))
        assertTrue(MarginaliaQuotes.hasVisibleText("x"))
        // An emoji joined by zero-width joiners is still visible text.
        assertTrue(MarginaliaQuotes.hasVisibleText("👨‍👩‍👧"))
        assertEquals(
            MarginaliaQuotes.AddOutcome.Rejected(MarginaliaQuotes.AddError.BLANK),
            MarginaliaQuotes.addQuote(emptyList(), "\u200B", null),
        )
    }

    @Test
    fun addQuoteEnforcesLimitsAndAcceptedQuotesAlwaysRoundTrip() {
        // Per-field limits.
        assertEquals(
            MarginaliaQuotes.AddOutcome.Rejected(MarginaliaQuotes.AddError.TEXT_TOO_LONG),
            MarginaliaQuotes.addQuote(emptyList(), "x".repeat(1_001), null),
        )
        assertEquals(
            MarginaliaQuotes.AddOutcome.Rejected(MarginaliaQuotes.AddError.ATTRIBUTION_TOO_LONG),
            MarginaliaQuotes.addQuote(emptyList(), "Short.", "a".repeat(201)),
        )
        // Count limit: 500 accepted, the 501st rejected (previously silently dropped on restart).
        var customs = emptyList<MarginaliaQuote>()
        repeat(MarginaliaQuotes.MAX_CUSTOM_QUOTES) { index ->
            val outcome = MarginaliaQuotes.addQuote(customs, "Passage $index.", null)
            assertTrue(outcome is MarginaliaQuotes.AddOutcome.Added)
            customs = (outcome as MarginaliaQuotes.AddOutcome.Added).quotes
        }
        assertEquals(500, customs.size)
        assertEquals(customs, MarginaliaQuoteCodec.decode(MarginaliaQuoteCodec.encode(customs)))
        assertEquals(
            MarginaliaQuotes.AddOutcome.Rejected(MarginaliaQuotes.AddError.TOO_MANY_QUOTES),
            MarginaliaQuotes.addQuote(customs, "One too many.", null),
        )
        // Total encoded-size limit: fill with maximum-length quotes until rejected, and
        // every accepted list must round-trip whole (never exceed the decoder cap).
        var longCustoms = emptyList<MarginaliaQuote>()
        val longText = "y".repeat(MarginaliaQuotes.MAX_QUOTE_CHARS)
        var rejection: MarginaliaQuotes.AddOutcome? = null
        while (rejection == null) {
            when (val outcome = MarginaliaQuotes.addQuote(longCustoms, longText, null)) {
                is MarginaliaQuotes.AddOutcome.Added -> longCustoms = outcome.quotes
                is MarginaliaQuotes.AddOutcome.Rejected -> rejection = outcome
            }
        }
        assertTrue(longCustoms.isNotEmpty())
        assertTrue(MarginaliaQuoteCodec.encode(longCustoms).length <= MarginaliaQuoteCodec.MAX_STORED_CHARS)
        assertEquals(longCustoms, MarginaliaQuoteCodec.decode(MarginaliaQuoteCodec.encode(longCustoms)))
    }

    @Test
    fun codecToleratesMissingAndDamagedData() {
        assertEquals(emptyList<MarginaliaQuote>(), MarginaliaQuoteCodec.decode(null))
        assertEquals(emptyList<MarginaliaQuote>(), MarginaliaQuoteCodec.decode(""))
        assertEquals(emptyList<MarginaliaQuote>(), MarginaliaQuoteCodec.decode("not a marginalia store"))
        assertEquals(emptyList<MarginaliaQuote>(), MarginaliaQuoteCodec.decode("v1\n"))
        assertEquals(
            listOf(MarginaliaQuote("Kept passage.", "Author")),
            MarginaliaQuoteCodec.decode("v1\nbrokenlinewithouttab\nKept passage.\tAuthor\n\tNoText\n"),
        )
    }
}

class MarginaliaPaperLetteringTest {
    @Test
    fun paperQuoteUsesChosenHandOrCaveatForPrint() {
        assertEquals(
            LetteringStyle.CAVEAT,
            MarginaliaPaperLettering.forQuote(LetteringStyle.PRINT, "A quiet sentence."),
        )
        assertEquals(
            LetteringStyle.DANCING,
            MarginaliaPaperLettering.forQuote(LetteringStyle.DANCING, "A quiet sentence."),
        )
        assertEquals(
            LetteringStyle.PATRICK,
            MarginaliaPaperLettering.forQuote(LetteringStyle.DANCING, "Ωmega"),
        )
        assertEquals(
            LetteringStyle.PRINT,
            MarginaliaPaperLettering.forQuote(LetteringStyle.CAVEAT, "中文"),
        )
    }
}
