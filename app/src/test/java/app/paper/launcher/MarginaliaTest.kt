package app.paper.launcher

import app.paper.launcher.core.HomeMode
import app.paper.launcher.core.HomeModePolicy
import app.paper.launcher.core.LetteringPolicy
import app.paper.launcher.core.LetteringRole
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.MarginaliaLayoutPolicy
import app.paper.launcher.core.MarginaliaOffsetPolicy
import app.paper.launcher.core.MarginaliaPaperLettering
import app.paper.launcher.core.MarginaliaQuote
import app.paper.launcher.core.MarginaliaQuoteCodec
import app.paper.launcher.core.MarginaliaQuotes
import app.paper.launcher.core.MarginaliaSelection
import java.io.File
import java.nio.ByteBuffer
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun builtInCollectionHasEightySevenQuietQuotesIncludingGandhi() {
        val quotes = MarginaliaQuotes.BUILT_IN
        assertEquals(87, quotes.size)
        assertTrue(
            quotes.any {
                it.text == "Cowards die many times before their deaths." &&
                    it.attribution == "William Shakespeare"
            },
        )
        val vietnameseAuthors = setOf(
            "Nguyễn Nhật Ánh",
            "Xuân Quỳnh",
            "Huy Cận",
            "Xuân Diệu",
            "Bùi Giáng",
            "Lưu Quang Vũ",
            "Nguyễn Phong Việt",
        )
        assertEquals(27, quotes.count { it.attribution in vietnameseAuthors })
        assertEquals(15, quotes.count { it.attribution == "Nguyễn Nhật Ánh" })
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
        // Mono metrics: 27sp quote at 1.28 line height, 16sp attribution + 14dp gap.
        val lineHeightDp = 34.56f
        val attributionReservedDp = 18.2f + 14f
        val lines = MarginaliaLayoutPolicy.quoteMaxLines(
            availableHeightDp = maxBlockHeightDp,
            quoteLineHeightDp = lineHeightDp,
            attributionReservedDp = attributionReservedDp,
        )
        assertEquals(6, lines)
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

    @Test
    fun vietnameseQuotesStayInDancingOrFallBackToPatrickInPaper() {
        // Dancing and Patrick bundled TTFs cover every Vietnamese letter, so a
        // Vietnamese quote stays in Dancing when Dancing was chosen (and in
        // Patrick when Patrick was chosen); Caveat, Reenie and Print (via its
        // preferred Caveat) lack those glyphs and fall back to Patrick.
        val vietnameseAuthors = setOf(
            "Nguyễn Nhật Ánh",
            "Xuân Quỳnh",
            "Huy Cận",
            "Xuân Diệu",
            "Bùi Giáng",
            "Lưu Quang Vũ",
            "Nguyễn Phong Việt",
        )
        val vietnamese = MarginaliaQuotes.BUILT_IN.filter { it.attribution in vietnameseAuthors }
        assertEquals(27, vietnamese.size)
        val expected = mapOf(
            LetteringStyle.PRINT to LetteringStyle.PATRICK,
            LetteringStyle.CAVEAT to LetteringStyle.PATRICK,
            LetteringStyle.REENIE to LetteringStyle.PATRICK,
            LetteringStyle.PATRICK to LetteringStyle.PATRICK,
            LetteringStyle.DANCING to LetteringStyle.DANCING,
        )
        for (quote in vietnamese) {
            assertTrue(
                "Dancing should support: ${quote.text}",
                LetteringPolicy.supports(LetteringStyle.DANCING, quote.text),
            )
            assertTrue(
                "Patrick should support: ${quote.text}",
                LetteringPolicy.supports(LetteringStyle.PATRICK, quote.text),
            )
            for ((chosen, resolved) in expected) {
                assertEquals(
                    "chosen=$chosen quote=${quote.text}",
                    resolved,
                    MarginaliaPaperLettering.forQuote(chosen, quote.text),
                )
            }
        }
    }
}

/**
 * Minimal TTF reader (cmap format 4 + hmtx advances) so built-in fit can be checked
 * against the real bundled font glyph widths on the JVM, without Android resources.
 */
private class TtfAdvances(file: File) {
    private val buffer: ByteBuffer = ByteBuffer.wrap(file.readBytes())
    private val unitsPerEm: Int
    private val advances: IntArray
    private val segCount: Int
    private val endCodeOffset: Int
    private val startCodeOffset: Int
    private val idDeltaOffset: Int
    private val idRangeOffsetOffset: Int
    private val cmapOffset: Int

    init {
        val tables = HashMap<String, Int>()
        val numTables = u16(4)
        for (i in 0 until numTables) {
            val record = 12 + i * 16
            val tag = String(buffer.array(), record, 4, Charsets.US_ASCII)
            tables[tag] = u32(record + 8)
        }
        unitsPerEm = u16(tables.getValue("head") + 18)
        val numGlyphs = u16(tables.getValue("maxp") + 4)
        val numberOfHMetrics = u16(tables.getValue("hhea") + 34)
        val hmtxOffset = tables.getValue("hmtx")
        advances = IntArray(numGlyphs)
        var lastAdvance = 0
        for (glyph in 0 until numGlyphs) {
            if (glyph < numberOfHMetrics) {
                lastAdvance = u16(hmtxOffset + glyph * 4)
            }
            advances[glyph] = lastAdvance
        }
        val cmapTableOffset = tables.getValue("cmap")
        val numCmapTables = u16(cmapTableOffset + 2)
        var chosenOffset = -1
        var fallbackOffset = -1
        for (i in 0 until numCmapTables) {
            val record = cmapTableOffset + 4 + i * 8
            val platformId = u16(record)
            val encodingId = u16(record + 2)
            val subtableOffset = cmapTableOffset + u32(record + 4)
            if (u16(subtableOffset) != 4) continue
            if (fallbackOffset < 0) fallbackOffset = subtableOffset
            if ((platformId == 3 && encodingId == 1) || (platformId == 0 && encodingId == 3)) {
                chosenOffset = subtableOffset
                break
            }
        }
        val subtable = if (chosenOffset >= 0) chosenOffset else fallbackOffset
        require(subtable >= 0) { "No format 4 cmap subtable in ${file.name}" }
        cmapOffset = subtable
        segCount = u16(cmapOffset + 6) / 2
        endCodeOffset = cmapOffset + 14
        startCodeOffset = endCodeOffset + segCount * 2 + 2
        idDeltaOffset = startCodeOffset + segCount * 2
        idRangeOffsetOffset = idDeltaOffset + segCount * 2
    }

    private fun u16(offset: Int): Int = buffer.getShort(offset).toInt() and 0xFFFF

    private fun u32(offset: Int): Int = buffer.getInt(offset)

    private fun glyphId(codePoint: Int): Int {
        if (codePoint > 0xFFFF) return 0
        var segment = 0
        while (segment < segCount && u16(endCodeOffset + segment * 2) < codePoint) segment++
        if (segment >= segCount) return 0
        val startCode = u16(startCodeOffset + segment * 2)
        if (codePoint < startCode) return 0
        val delta = buffer.getShort(idDeltaOffset + segment * 2).toInt()
        val rangeOffset = u16(idRangeOffsetOffset + segment * 2)
        if (rangeOffset == 0) return (codePoint + delta) and 0xFFFF
        val glyphArrayOffset =
            idRangeOffsetOffset + segment * 2 + rangeOffset + (codePoint - startCode) * 2
        val glyphValue = u16(glyphArrayOffset)
        return if (glyphValue == 0) 0 else (glyphValue + delta) and 0xFFFF
    }

    fun hasGlyph(codePoint: Int): Boolean = glyphId(codePoint) != 0

    fun advanceDp(codePoint: Int, fontSizeSp: Float): Float =
        advances[glyphId(codePoint)] * fontSizeSp / unitsPerEm

    fun textWidthDp(text: String, fontSizeSp: Float): Float {
        var width = 0f
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            width += advanceDp(codePoint, fontSizeSp)
            index += Character.charCount(codePoint)
        }
        return width
    }

    fun wrapLines(text: String, fontSizeSp: Float, widthDp: Float): Int =
        // An explicit newline always starts a new line (poetry built-ins use them):
        // split into paragraphs first, then wrap each paragraph on its own.
        text.split("\n").sumOf { wrapParagraph(it, fontSizeSp, widthDp) }

    private fun wrapParagraph(text: String, fontSizeSp: Float, widthDp: Float): Int {
        if (textWidthDp(text, fontSizeSp) <= widthDp) return 1
        val spaceWidth = advanceDp(' '.code, fontSizeSp)
        var lines = 1
        var currentWidth = 0f
        for (word in text.split(" ")) {
            val wordWidth = textWidthDp(word, fontSizeSp)
            currentWidth = when {
                currentWidth == 0f -> wordWidth
                currentWidth + spaceWidth + wordWidth <= widthDp -> currentWidth + spaceWidth + wordWidth
                else -> {
                    lines++
                    wordWidth
                }
            }
        }
        return lines
    }
}

class MarginaliaBuiltInFitTest {
    // Mirrors marginaliaQuoteStyle in MarginaliaScreen.kt: Mono quotes are
    // Newsreader at 27sp (1.28 line height); Paper quotes use a 24sp base,
    // scaled per hand by LetteringPolicy, with the hand's line-height factor.
    // The PRINT fallback in Paper is Newsreader at 24sp (1.28 line height).
    private data class FontSpec(
        val label: String,
        val fileName: String,
        val fontSizeSp: Float,
        val lineHeightDp: Float,
    )

    private fun bundledFont(fileName: String): File {
        val candidates = listOf(
            File("src/main/res/font/$fileName"),
            File("app/src/main/res/font/$fileName"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Bundled font not found for test: $fileName (searched $candidates)")
    }

    private fun paperSpec(style: LetteringStyle): FontSpec {
        val fileName = when (style) {
            LetteringStyle.PRINT -> "newsreader_400.ttf"
            LetteringStyle.PATRICK -> "patrick_hand_regular.ttf"
            LetteringStyle.DANCING -> "dancing_script_wght.ttf"
            LetteringStyle.CAVEAT -> "caveat_wght.ttf"
            LetteringStyle.REENIE -> "reenie_beanie.ttf"
        }
        if (style == LetteringStyle.PRINT) {
            return FontSpec("NewsreaderPaper", fileName, 24f, 24f * 1.28f)
        }
        val size = 24f * LetteringPolicy.scale(style, LetteringRole.WORD)
        return FontSpec(
            style.name,
            fileName,
            size,
            size * LetteringPolicy.metrics(style).lineHeightFactor,
        )
    }

    private fun missingGlyphs(font: TtfAdvances, text: String): String {
        val missing = StringBuilder()
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            index += Character.charCount(codePoint)
            if (!Character.isWhitespace(codePoint) && !font.hasGlyph(codePoint)) {
                missing.appendCodePoint(codePoint)
            }
        }
        return missing.toString()
    }

    @Test
    fun everyBuiltInQuoteFitsItsDerivedLineBudgetInItsResolvedFont() {
        val monoSpec = FontSpec("NewsreaderMono", "newsreader_400.ttf", 27f, 27f * 1.28f)
        val paperSpecs = LetteringStyle.entries.associateWith { paperSpec(it) }
        val specs = listOf(monoSpec) + paperSpecs.values
        val fonts = HashMap<String, TtfAdvances>()
        for (spec in specs) {
            fonts.putIfAbsent(spec.label, TtfAdvances(bundledFont(spec.fileName)))
        }
        // Attributions are always set in Newsreader italic (PaperType.dateItalic).
        val italicFont = TtfAdvances(bundledFont("newsreader_italic_400.ttf"))
        // Calibration against widths measured from the same TTFs (dp at effective size),
        // so a broken cmap/hmtx parse cannot silently pass the wrap checks below.
        // The 28sp-base and 30sp sizes here are calibration points only.
        val caveat = fonts.getValue(LetteringStyle.CAVEAT.name)
        val caveatCalibrationSize = 28f * LetteringPolicy.scale(LetteringStyle.CAVEAT, LetteringRole.WORD)
        assertEquals(258.27f, caveat.textWidthDp("Death is nothing to us.", caveatCalibrationSize), 0.75f)
        val dancing = fonts.getValue(LetteringStyle.DANCING.name)
        val dancingCalibrationSize = 28f * LetteringPolicy.scale(LetteringStyle.DANCING, LetteringRole.WORD)
        assertEquals(277.59f, dancing.textWidthDp("Death is nothing to us.", dancingCalibrationSize), 0.75f)
        val mono = fonts.getValue(monoSpec.label)
        assertEquals(
            538.02f,
            mono.textWidthDp("Pay attention. Be astonished. Tell about it.", 30f),
            0.75f,
        )

        // Derived line budgets on the standard 412x915.6dp screen (see
        // standardScreenQuoteBlockStaysAboveBottomThird): the block may use
        // maxBlockHeightDp above the bottom-third ceiling, reserving one
        // 16sp attribution line (16*1.14-0.02 dp) plus the 14dp gap.
        val maxBlockHeightDp = MarginaliaLayoutPolicy.maxBlockHeightDp(
            headerBottomDp = 244.8f,
            viewportHeightDp = 915.6f,
            innerHeightDp = 646.8f,
            compact = false,
        )
        val attributionReservedDp = (16f * 1.14f - 0.02f) + 14f
        fun budget(spec: FontSpec): Int = MarginaliaLayoutPolicy.quoteMaxLines(
            availableHeightDp = maxBlockHeightDp,
            quoteLineHeightDp = spec.lineHeightDp,
            attributionReservedDp = attributionReservedDp,
        )
        assertEquals(6, budget(monoSpec))
        assertEquals(6, budget(paperSpecs.getValue(LetteringStyle.PRINT)))
        assertEquals(6, budget(paperSpecs.getValue(LetteringStyle.PATRICK)))
        assertEquals(5, budget(paperSpecs.getValue(LetteringStyle.CAVEAT)))
        assertEquals(5, budget(paperSpecs.getValue(LetteringStyle.DANCING)))
        assertEquals(6, budget(paperSpecs.getValue(LetteringStyle.REENIE)))

        // 412dp screen minus the home left margin (36.6) and end padding (60).
        // The fit criterion is this exact width: at 92% of it the two longest
        // Vietnamese built-ins would need a 6th line in Dancing, so no comfort
        // margin is claimed here (narrower screens re-derive their own budget
        // and ellipsise, like custom quotes, rather than overflowing).
        val availableWidthDp = 315.4f
        val failures = ArrayList<String>()
        for (quote in MarginaliaQuotes.BUILT_IN) {
            // Glyph coverage in the fonts that actually set this quote: Mono
            // Newsreader for the text, Newsreader italic for the attribution.
            missingGlyphs(mono, quote.text).takeIf { it.isNotEmpty() }?.let { missing ->
                failures += "NewsreaderMono missing glyphs '$missing' for \"${quote.text}\""
            }
            quote.attribution?.let { attribution ->
                missingGlyphs(mono, attribution).takeIf { it.isNotEmpty() }?.let { missing ->
                    failures += "NewsreaderMono missing glyphs '$missing' in attribution " +
                        "\"$attribution\" for \"${quote.text}\""
                }
                missingGlyphs(italicFont, attribution).takeIf { it.isNotEmpty() }?.let { missing ->
                    failures += "NewsreaderItalic missing glyphs '$missing' in attribution " +
                        "\"$attribution\" for \"${quote.text}\""
                }
                val attributionWidth = italicFont.textWidthDp(attribution, 16f)
                if (attributionWidth > availableWidthDp) {
                    failures += "Attribution \"$attribution\" is $attributionWidth dp wide " +
                        "at 16sp italic for \"${quote.text}\""
                }
            }
            // Mono context: Newsreader at 27sp with its derived budget.
            val contexts = ArrayList<Pair<String, FontSpec>>()
            contexts += "Mono" to monoSpec
            // Paper contexts: every chosen lettering resolves through
            // MarginaliaPaperLettering (Vietnamese quotes stay in Dancing or
            // Patrick and fall back to Patrick from Caveat/Reenie/Print), and
            // the quote is measured in its actually-resolved font.
            for (chosen in LetteringStyle.entries) {
                val resolved = MarginaliaPaperLettering.forQuote(chosen, quote.text)
                contexts += "Paper($chosen->$resolved)" to paperSpecs.getValue(resolved)
            }
            for ((context, spec) in contexts) {
                val font = fonts.getValue(spec.label)
                missingGlyphs(font, quote.text).takeIf { it.isNotEmpty() }?.let { missing ->
                    failures += "$context missing glyphs '$missing' for \"${quote.text}\""
                }
                val limit = budget(spec)
                val atFullWidth = font.wrapLines(quote.text, spec.fontSizeSp, availableWidthDp)
                if (atFullWidth > limit) {
                    failures += "${spec.label} [$context]: $atFullWidth lines " +
                        "(budget $limit) for \"${quote.text}\" (${quote.attribution})"
                }
            }
        }
        assertTrue(
            "Built-ins exceeding their derived line budget or missing glyphs:\n" +
                failures.joinToString("\n"),
            failures.isEmpty(),
        )
    }
}

class MarginaliaOffsetTest {
    @Test
    fun storedOffsetParsesSafelyAndBadValuesFallBackToZero() {
        assertEquals(0L, MarginaliaOffsetPolicy.parseStored(null))
        assertEquals(0L, MarginaliaOffsetPolicy.parseStored(""))
        assertEquals(0L, MarginaliaOffsetPolicy.parseStored("   "))
        assertEquals(0L, MarginaliaOffsetPolicy.parseStored("garbage"))
        assertEquals(0L, MarginaliaOffsetPolicy.parseStored("12x"))
        assertEquals(0L, MarginaliaOffsetPolicy.parseStored("1.5"))
        assertEquals(0L, MarginaliaOffsetPolicy.parseStored("99999999999999999999999"))
        assertEquals(7L, MarginaliaOffsetPolicy.parseStored(" 7 "))
        assertEquals(4L, MarginaliaOffsetPolicy.parseStored("+4"))
        assertEquals(-3L, MarginaliaOffsetPolicy.parseStored("-3"))
        // Persistence round-trip: encode normalizes, parse restores the same offset.
        assertEquals("5", MarginaliaOffsetPolicy.encodeStored(92L, 87))
        assertEquals(5L, MarginaliaOffsetPolicy.parseStored(MarginaliaOffsetPolicy.encodeStored(92L, 87)))
        assertEquals(0L, MarginaliaOffsetPolicy.normalize(0L, 0))
        assertEquals(0L, MarginaliaOffsetPolicy.normalize(5L, 1))
    }

    @Test
    fun nextQuoteAdvancesByOneAndWrapsAtPoolEnd() {
        assertEquals(1L, MarginaliaOffsetPolicy.next(0L, 87))
        assertEquals(2L, MarginaliaOffsetPolicy.next(1L, 87))
        assertEquals(0L, MarginaliaOffsetPolicy.next(86L, 87))
        // Un-normalized current values are reduced first, never carried upward.
        assertEquals(1L, MarginaliaOffsetPolicy.next(87L, 87))
        assertEquals(0L, MarginaliaOffsetPolicy.next(-1L, 87))
        assertEquals(2L, MarginaliaOffsetPolicy.next(MarginaliaOffsetPolicy.next(174L, 87), 87))
        // A full cycle of taps returns to the start, and 10,000 taps stay bounded.
        var offset = 0L
        repeat(87) { offset = MarginaliaOffsetPolicy.next(offset, 87) }
        assertEquals(0L, offset)
        repeat(10_000) { offset = MarginaliaOffsetPolicy.next(offset, 87) }
        assertEquals(10_000L % 87, offset)
        assertTrue(offset in 0 until 87)
    }

    @Test
    fun singleQuotePoolCannotAdvanceAndStaysClean() {
        assertFalse(MarginaliaOffsetPolicy.canAdvance(1))
        assertFalse(MarginaliaOffsetPolicy.canAdvance(0))
        assertTrue(MarginaliaOffsetPolicy.canAdvance(2))
        assertEquals(0L, MarginaliaOffsetPolicy.next(0L, 1))
        assertEquals(0L, MarginaliaOffsetPolicy.next(41L, 1))
        val only = MarginaliaQuote("The only passage.")
        for (day in listOf(0L, 1L, 20_000L, -5L)) {
            assertEquals(only, MarginaliaSelection.forEpochDay(day, listOf(only), offset = 9L))
        }
    }

    @Test
    fun offsetShiftsSelectionAndStillAdvancesAtMidnight() {
        val builtIn = MarginaliaQuotes.BUILT_IN
        assertEquals(builtIn[1], MarginaliaSelection.forEpochDay(0L, emptyList(), offset = 1L))
        assertEquals(builtIn[0], MarginaliaSelection.forEpochDay(0L, emptyList(), offset = 87L))
        assertEquals(builtIn.last(), MarginaliaSelection.forEpochDay(0L, emptyList(), offset = -1L))
        // Midnight rollover with a non-zero offset still advances by exactly one.
        val customs = listOf(
            MarginaliaQuote("First.", "A"),
            MarginaliaQuote("Second.", "B"),
            MarginaliaQuote("Third.", "C"),
        )
        val newYearsEve = LocalDate.of(2026, 12, 31)
        val newYearsDay = LocalDate.of(2027, 1, 1)
        assertEquals(
            MarginaliaSelection.forDate(newYearsEve, customs, offset = 5L),
            MarginaliaSelection.forDate(newYearsDay, customs, offset = 4L),
        )
        assertTrue(
            MarginaliaSelection.forDate(newYearsEve, customs, offset = 5L) !=
                MarginaliaSelection.forDate(newYearsDay, customs, offset = 5L),
        )
        // The same offset wraps by the active pool size (customs vs built-ins).
        assertEquals(customs[0], MarginaliaSelection.forEpochDay(0L, customs, offset = 3L))
        assertEquals(builtIn[3], MarginaliaSelection.forEpochDay(0L, emptyList(), offset = 3L))
    }

    @Test
    fun offsetArithmeticCannotOverflowOnHostileValues() {
        val builtIn = MarginaliaQuotes.BUILT_IN
        val hugeIndex = MarginaliaOffsetPolicy.indexFor(0L, Long.MAX_VALUE, 87)
        assertEquals(
            builtIn[hugeIndex],
            MarginaliaSelection.forEpochDay(0L, emptyList(), offset = Long.MAX_VALUE),
        )
        // epochDay + offset is never added raw: the sum of the reduced parts matches.
        val reducedDay = Math.floorMod(Long.MAX_VALUE, 87L)
        assertEquals(
            MarginaliaSelection.forEpochDay(reducedDay + reducedDay, emptyList()),
            MarginaliaSelection.forEpochDay(Long.MAX_VALUE, emptyList(), offset = Long.MAX_VALUE),
        )
        assertEquals(
            0L,
            MarginaliaOffsetPolicy.next(Long.MAX_VALUE, 1),
        )
        val afterHuge = MarginaliaOffsetPolicy.next(Long.MAX_VALUE, 87)
        assertTrue(afterHuge in 0 until 87)
    }

    @Test
    fun startupRaceKeepsTouchedOffsetOverStoredValue() {
        // Mirrors the ViewModel wiring: a tap before the startup read lands wins.
        assertEquals(
            5L,
            app.paper.launcher.core.StoredChoicePolicy.resolve(5L, 0L, true),
        )
        assertEquals(
            7L,
            app.paper.launcher.core.StoredChoicePolicy.resolve(0L, 7L, false),
        )
    }
}

class MarginaliaNoTruncationPolicyTest {
    @Test
    fun fontSizesStepDownInSmallStepsToReadableFloor() {
        val sizes = MarginaliaLayoutPolicy.fontSizesDownTo(27f, MarginaliaLayoutPolicy.MIN_QUOTE_FONT_SP)
        assertEquals(27f, sizes.first(), 0.001f)
        assertEquals(MarginaliaLayoutPolicy.MIN_QUOTE_FONT_SP, sizes.last(), 0.001f)
        assertEquals(13, sizes.size)
        assertTrue(sizes.zipWithNext().all { (a, b) -> a > b && a - b <= 1.001f })
        assertEquals(15f, MarginaliaLayoutPolicy.MIN_QUOTE_FONT_SP, 0.001f)
        assertEquals(
            listOf(24f, 23f, 22f),
            MarginaliaLayoutPolicy.fontSizesDownTo(24f, 22f),
        )
    }

    @Test
    fun chosenSizePrefersNormalSizeThenStepsDownWithinPreferred() {
        // Height grows linearly with size here: 8dp per sp.
        val chosen = MarginaliaLayoutPolicy.chosenQuoteFontSizeSp(
            baseSp = 27f,
            preferredHeightDp = 200f,
            expandedHeightDp = 400f,
        ) { size -> size * 8f }
        // 27sp -> 216dp > 200; 25sp -> 200dp fits exactly, without expanding.
        assertEquals(25f, chosen, 0.001f)
        // A short quote keeps its normal size untouched.
        val normal = MarginaliaLayoutPolicy.chosenQuoteFontSizeSp(
            baseSp = 27f,
            preferredHeightDp = 200f,
            expandedHeightDp = 400f,
        ) { 120f }
        assertEquals(27f, normal, 0.001f)
    }

    @Test
    fun chosenSizeExpandsBelowBottomThirdBeforeGoingBelowReadableFloor() {
        // Preferred allowance impossible even at the floor (15sp -> 120dp > 100dp),
        // but the expanded allowance fits at 25sp while staying >= the floor.
        val chosen = MarginaliaLayoutPolicy.chosenQuoteFontSizeSp(
            baseSp = 27f,
            preferredHeightDp = 100f,
            expandedHeightDp = 200f,
        ) { size -> size * 8f }
        assertEquals(25f, chosen, 0.001f)
        assertTrue(chosen >= MarginaliaLayoutPolicy.MIN_QUOTE_FONT_SP)
    }

    @Test
    fun emergencyFloorOnlyWhenQuoteCannotFitExpandedAtReadableSize() {
        // At the readable floor the block is 300dp > 250dp expanded; the whole
        // quote still shows by stepping to 12sp (240dp) instead of truncating.
        val chosen = MarginaliaLayoutPolicy.chosenQuoteFontSizeSp(
            baseSp = 27f,
            preferredHeightDp = 100f,
            expandedHeightDp = 250f,
        ) { size -> size * 20f }
        assertEquals(12f, chosen, 0.001f)
        assertTrue(chosen * 20f <= 250f)
        // Nothing fits the expanded allowance: sizing continues below the
        // emergency floor in fine steps until the inner height fits (here
        // 8sp -> 960dp <= 1000dp inner; 8.5sp -> 1020dp does not).
        val floored = MarginaliaLayoutPolicy.chosenQuoteFontSizeSp(
            baseSp = 27f,
            preferredHeightDp = 100f,
            expandedHeightDp = 250f,
            heightAtSizeSp = { size -> size * 120f },
            innerHeightDp = 1000f,
        )
        assertEquals(8f, floored, 0.001f)
        assertTrue(floored < MarginaliaLayoutPolicy.EMERGENCY_MIN_QUOTE_FONT_SP)
        assertTrue(floored * 120f <= 1000f)
    }

    @Test
    fun extremeLengthKeepsScalingBelowEmergencyFloorToFitInnerHeight() {
        // DG reproducer shape: at the 10sp emergency floor the block measures
        // 871.7dp, taller than the 491.6dp inner height under a tall header at
        // 200% font scale. Height scales ~size^2 (lines x line height), so the
        // largest 0.5sp-step size fitting the inner height is 7.5sp
        // (871.7 * 0.75^2 = 490.3dp <= 491.6dp; 8sp would be 557.9dp).
        fun heightAt(sizeSp: Float): Float {
            val ratio = sizeSp / 10f
            return 871.7f * ratio * ratio
        }
        val chosen = MarginaliaLayoutPolicy.chosenQuoteFontSizeSp(
            baseSp = 27f,
            preferredHeightDp = 90f,
            expandedHeightDp = 422.9f,
            heightAtSizeSp = { size -> heightAt(size) },
            innerHeightDp = 491.6f,
        )
        assertEquals(7.5f, chosen, 0.001f)
        assertTrue(heightAt(chosen) <= 491.6f)
        assertTrue(chosen >= MarginaliaLayoutPolicy.ABSOLUTE_MIN_QUOTE_FONT_SP)
        // Even a block that cannot fit at the absolute floor returns that floor
        // (the caller then caps at the inner height; see screen doc).
        val floored = MarginaliaLayoutPolicy.chosenQuoteFontSizeSp(
            baseSp = 27f,
            preferredHeightDp = 100f,
            expandedHeightDp = 250f,
            heightAtSizeSp = { size -> size * 1000f },
            innerHeightDp = 1000f,
        )
        assertEquals(MarginaliaLayoutPolicy.ABSOLUTE_MIN_QUOTE_FONT_SP, floored, 0.001f)
    }

    @Test
    fun expandedAllowanceKeepsBottomClearanceAndBeatsPreferred() {
        // Standard Pixel screen (see existing bottom-third test).
        val expanded = MarginaliaLayoutPolicy.expandedMaxBlockHeightDp(
            headerBottomDp = 244.8f,
            viewportHeightDp = 915.6f,
            innerHeightDp = 646.8f,
            compact = false,
            bottomInsetDp = 24f,
        )
        val preferred = MarginaliaLayoutPolicy.maxBlockHeightDp(
            headerBottomDp = 244.8f,
            viewportHeightDp = 915.6f,
            innerHeightDp = 646.8f,
            compact = false,
        )
        assertTrue(expanded > preferred)
        assertEquals(578.23f, expanded, 0.05f)
        val expandedBottom = MarginaliaLayoutPolicy.blockBottomDp(244.8f, 646.8f, expanded)
        // Expanded ceiling: viewport - nav inset - clearance.
        assertTrue(expandedBottom <= 915.6f - 24f - MarginaliaLayoutPolicy.EXPANDED_BOTTOM_CLEARANCE_DP + 0.01f)

        // Tall header (Clock + Calendar): preferred collapses, expanded still works.
        val tallExpanded = MarginaliaLayoutPolicy.expandedMaxBlockHeightDp(
            headerBottomDp = 400f,
            viewportHeightDp = 915.6f,
            innerHeightDp = 491.6f,
            compact = false,
            bottomInsetDp = 24f,
        )
        val tallPreferred = MarginaliaLayoutPolicy.maxBlockHeightDp(
            headerBottomDp = 400f,
            viewportHeightDp = 915.6f,
            innerHeightDp = 491.6f,
            compact = false,
        )
        assertTrue(tallExpanded > tallPreferred)
        assertTrue(tallExpanded <= 491.6f)
        assertTrue(
            MarginaliaLayoutPolicy.blockBottomDp(400f, 491.6f, tallExpanded) <=
                915.6f - 24f - MarginaliaLayoutPolicy.EXPANDED_BOTTOM_CLEARANCE_DP + 0.01f,
        )
    }
}

class MarginaliaNoTruncationFitTest {
    private data class FitSpec(
        val label: String,
        val fileName: String,
        val baseSizeSp: Float,
        val lineHeightFactor: Float,
    )

    private fun bundledFont(fileName: String): File {
        val candidates = listOf(
            File("src/main/res/font/$fileName"),
            File("app/src/main/res/font/$fileName"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Bundled font not found for test: $fileName (searched $candidates)")
    }

    private fun paperSpec(style: LetteringStyle): FitSpec {
        val fileName = when (style) {
            LetteringStyle.PRINT -> "newsreader_400.ttf"
            LetteringStyle.PATRICK -> "patrick_hand_regular.ttf"
            LetteringStyle.DANCING -> "dancing_script_wght.ttf"
            LetteringStyle.CAVEAT -> "caveat_wght.ttf"
            LetteringStyle.REENIE -> "reenie_beanie.ttf"
        }
        if (style == LetteringStyle.PRINT) {
            return FitSpec("NewsreaderPaper", fileName, 24f, 1.28f)
        }
        return FitSpec(
            style.name,
            fileName,
            24f * LetteringPolicy.scale(style, LetteringRole.WORD),
            LetteringPolicy.metrics(style).lineHeightFactor,
        )
    }

    private data class Scenario(
        val label: String,
        val headerBottomDp: Float,
        val viewportHeightDp: Float,
        val innerHeightDp: Float,
        val bottomInsetDp: Float,
        val fontScale: Float,
    )

    @Test
    fun everyBuiltInFitsWholeAtReadableSizeOnStandardAndTall200PercentScreens() {
        val monoSpec = FitSpec("NewsreaderMono", "newsreader_400.ttf", 27f, 1.28f)
        val paperSpecs = LetteringStyle.entries.associateWith { paperSpec(it) }
        val fonts = HashMap<String, TtfAdvances>()
        for (spec in listOf(monoSpec) + paperSpecs.values) {
            fonts.putIfAbsent(spec.label, TtfAdvances(bundledFont(spec.fileName)))
        }
        val italicFont = TtfAdvances(bundledFont("newsreader_italic_400.ttf"))
        val availableWidthDp = 315.4f
        val scenarios = listOf(
            Scenario("standard-100%", 244.8f, 915.6f, 646.8f, 24f, 1f),
            Scenario("tall-header-200%", 400f, 915.6f, 491.6f, 24f, 2f),
        )
        val failures = ArrayList<String>()
        for (scenario in scenarios) {
            val preferred = MarginaliaLayoutPolicy.maxBlockHeightDp(
                headerBottomDp = scenario.headerBottomDp,
                viewportHeightDp = scenario.viewportHeightDp,
                innerHeightDp = scenario.innerHeightDp,
                compact = false,
            )
            val expanded = MarginaliaLayoutPolicy.expandedMaxBlockHeightDp(
                headerBottomDp = scenario.headerBottomDp,
                viewportHeightDp = scenario.viewportHeightDp,
                innerHeightDp = scenario.innerHeightDp,
                compact = false,
                bottomInsetDp = scenario.bottomInsetDp,
            )
            fun heightAt(
                font: TtfAdvances,
                spec: FitSpec,
                quote: MarginaliaQuote,
                sizeSp: Float,
            ): Float {
                val effective = sizeSp * scenario.fontScale
                val lines = font.wrapLines(quote.text, effective, availableWidthDp)
                var height = lines * effective * spec.lineHeightFactor
                quote.attribution?.let { attribution ->
                    val attributionLines = italicFont.wrapLines(
                        attribution,
                        16f * scenario.fontScale,
                        availableWidthDp,
                    )
                    height += attributionLines *
                        (16f * 1.14f - 0.02f) * scenario.fontScale + 14f
                }
                return height
            }
            val quotes = MarginaliaQuotes.BUILT_IN +
                MarginaliaQuote(
                    "Thỉnh thoảng tắm mình trong dòng sông trong trẻo của tuổi thơ sẽ giúp bạn gột rửa " +
                        "những bụi bặm của thế giới người lớn một cách diệu kỳ. " +
                        "Có hai con mèo ngồi bên cửa sổ. Một con ngồi yên, một con đổi chỗ.",
                    "Nguyễn Nhật Ánh",
                ) +
                MarginaliaQuote(
                    "A considerably longer custom passage that a person might save for themselves, " +
                        "written over several lines of thought about attention, patience and the " +
                        "quiet work of paying attention to one thing at a time until it is done.",
                    "A Custom Author With A Fairly Long Name",
                ) +
                // ~500-character custom quote: may need the emergency step-down,
                // but must still fit whole inside the expanded allowance.
                MarginaliaQuote(
                    "Attention is the rarest and purest form of generosity. ".repeat(9).trim(),
                    "Long Custom",
                )
            for (quote in quotes) {
                val contexts = ArrayList<Pair<String, FitSpec>>()
                contexts += "Mono" to monoSpec
                for (chosen in LetteringStyle.entries) {
                    val resolved = MarginaliaPaperLettering.forQuote(chosen, quote.text)
                    contexts += "Paper($chosen->$resolved)" to paperSpecs.getValue(resolved)
                }
                for ((context, spec) in contexts) {
                    val font = fonts.getValue(spec.label)
                    val chosenSize = MarginaliaLayoutPolicy.chosenQuoteFontSizeSp(
                        baseSp = spec.baseSizeSp,
                        preferredHeightDp = preferred,
                        expandedHeightDp = expanded,
                    ) { size -> heightAt(font, spec, quote, size) }
                    val fittedHeight = heightAt(font, spec, quote, chosenSize)
                    // Built-ins (<=140 chars) must stay at/above the readable floor;
                    // longer customs may use the emergency step-down, provided the
                    // fitted-height check below still proves nothing is truncated.
                    val allowEmergency = quote.text.length > 170
                    if (!allowEmergency && chosenSize < MarginaliaLayoutPolicy.MIN_QUOTE_FONT_SP) {
                        failures += "${spec.label} [${scenario.label}/$context]: stepped to " +
                            "${chosenSize}sp below readable floor for \"${quote.text}\""
                    }
                    if (fittedHeight > expanded + 0.01f) {
                        failures += "${spec.label} [${scenario.label}/$context]: height " +
                            "${fittedHeight}dp exceeds expanded ${expanded}dp " +
                            "at ${chosenSize}sp for \"${quote.text}\""
                    }
                }
            }
        }
        assertTrue(
            "Quotes that cannot fit whole at a readable size:\n" + failures.joinToString("\n"),
            failures.isEmpty(),
        )
    }
}

class MarginaliaExtremeFitTest {
    private data class ExtremeSpec(
        val label: String,
        val fileName: String,
        val baseSizeSp: Float,
        val lineHeightFactor: Float,
    )

    private fun bundledFont(fileName: String): File {
        val candidates = listOf(
            File("src/main/res/font/$fileName"),
            File("app/src/main/res/font/$fileName"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Bundled font not found for test: $fileName (searched $candidates)")
    }

    @Test
    fun extremeLongQuotesFitInnerHeightAt200PercentWithTallHeader() {
        // DG reproducer: 200% font scale + tall Digital/Month header leaving a
        // 491.6dp inner height (915.6 viewport - 400 header - 24 inset).
        val viewportHeightDp = 915.6f
        val headerBottomDp = 400f
        val innerHeightDp = 491.6f
        val bottomInsetDp = 24f
        val fontScale = 2f
        val availableWidthDp = 315.4f
        val preferred = MarginaliaLayoutPolicy.maxBlockHeightDp(
            headerBottomDp = headerBottomDp,
            viewportHeightDp = viewportHeightDp,
            innerHeightDp = innerHeightDp,
            compact = false,
        )
        val expanded = MarginaliaLayoutPolicy.expandedMaxBlockHeightDp(
            headerBottomDp = headerBottomDp,
            viewportHeightDp = viewportHeightDp,
            innerHeightDp = innerHeightDp,
            compact = false,
            bottomInsetDp = bottomInsetDp,
        )
        val attribution200 =
            "A very long attribution for a saved passage. ".repeat(5).trim().take(200)
        assertEquals(200, attribution200.length)
        val vietnamese500 = (
            "Thỉnh thoảng tắm mình trong dòng sông trong trẻo của tuổi thơ sẽ giúp bạn " +
                "gột rửa những bụi bặm của thế giới người lớn một cách diệu kỳ. "
            ).repeat(4).trim().take(500)
        assertEquals(500, vietnamese500.length)
        val maxQuote1000 =
            "Attention is the rarest and purest form of generosity. ".repeat(19).trim().take(1000)
        assertEquals(1000, maxQuote1000.length)
        val quotes = listOf(
            MarginaliaQuote(vietnamese500, attribution200),
            MarginaliaQuote(maxQuote1000, attribution200),
        )
        val monoSpec = ExtremeSpec("NewsreaderMono", "newsreader_400.ttf", 27f, 1.28f)
        val dancingSpec = ExtremeSpec(
            LetteringStyle.DANCING.name,
            "dancing_script_wght.ttf",
            24f * LetteringPolicy.scale(LetteringStyle.DANCING, LetteringRole.WORD),
            LetteringPolicy.metrics(LetteringStyle.DANCING).lineHeightFactor,
        )
        val patrickSpec = ExtremeSpec(
            LetteringStyle.PATRICK.name,
            "patrick_hand_regular.ttf",
            24f * LetteringPolicy.scale(LetteringStyle.PATRICK, LetteringRole.WORD),
            LetteringPolicy.metrics(LetteringStyle.PATRICK).lineHeightFactor,
        )
        val specs = listOf(monoSpec, dancingSpec, patrickSpec)
        val fonts = specs.associate { it.label to TtfAdvances(bundledFont(it.fileName)) }
        val italicFont = TtfAdvances(bundledFont("newsreader_italic_400.ttf"))
        fun heightAt(font: TtfAdvances, spec: ExtremeSpec, quote: MarginaliaQuote, sizeSp: Float): Float {
            val effective = sizeSp * fontScale
            val lines = font.wrapLines(quote.text, effective, availableWidthDp)
            var height = lines * effective * spec.lineHeightFactor
            val attribution = quote.attribution
            if (attribution != null) {
                // Mirrors MarginaliaScreen: below the 10sp emergency floor the
                // attribution scales down in proportion to the quote size.
                val attributionSizeSp = if (sizeSp >= MarginaliaLayoutPolicy.EMERGENCY_MIN_QUOTE_FONT_SP) {
                    16f
                } else {
                    16f * sizeSp / MarginaliaLayoutPolicy.EMERGENCY_MIN_QUOTE_FONT_SP
                }
                val attributionLines = italicFont.wrapLines(
                    attribution,
                    attributionSizeSp * fontScale,
                    availableWidthDp,
                )
                height += attributionLines *
                    (attributionSizeSp * 1.14f - 0.02f) * fontScale + 14f
            }
            return height
        }
        val failures = ArrayList<String>()
        for (quote in quotes) {
            val contexts = ArrayList<Pair<String, ExtremeSpec>>()
            contexts += "Mono" to monoSpec
            for (chosen in listOf(LetteringStyle.DANCING, LetteringStyle.PATRICK)) {
                val resolved = MarginaliaPaperLettering.forQuote(chosen, quote.text)
                contexts += "Paper($chosen->$resolved)" to specs.first { it.label == resolved.name }
            }
            for ((context, spec) in contexts) {
                val font = fonts.getValue(spec.label)
                val atEmergency = heightAt(font, spec, quote, MarginaliaLayoutPolicy.EMERGENCY_MIN_QUOTE_FONT_SP)
                val chosenSize = MarginaliaLayoutPolicy.chosenQuoteFontSizeSp(
                    baseSp = spec.baseSizeSp,
                    preferredHeightDp = preferred,
                    expandedHeightDp = expanded,
                    heightAtSizeSp = { size -> heightAt(font, spec, quote, size) },
                    innerHeightDp = innerHeightDp,
                )
                val fittedHeight = heightAt(font, spec, quote, chosenSize)
                if (fittedHeight > innerHeightDp + 0.01f) {
                    failures += "${spec.label} [$context]: fitted height ${fittedHeight}dp " +
                        "exceeds inner ${innerHeightDp}dp at ${chosenSize}sp " +
                        "(at 10sp emergency floor: ${atEmergency}dp) " +
                        "for ${quote.text.length}-char quote"
                }
                if (chosenSize < MarginaliaLayoutPolicy.ABSOLUTE_MIN_QUOTE_FONT_SP) {
                    failures += "${spec.label} [$context]: chosen ${chosenSize}sp below " +
                        "absolute floor for ${quote.text.length}-char quote"
                }
                if (chosenSize >= MarginaliaLayoutPolicy.MIN_QUOTE_FONT_SP) {
                    failures += "${spec.label} [$context]: expected below-readable sizing " +
                        "for ${quote.text.length}-char quote, got ${chosenSize}sp"
                }
            }
        }
        // The reproducer must really be extreme at the emergency floor (Mono,
        // 1000-char quote + 200-char attribution), i.e. this test cannot pass
        // vacuously through the ordinary readable/emergency paths.
        val monoFont = fonts.getValue(monoSpec.label)
        val emergencyHeight = heightAt(
            monoFont,
            monoSpec,
            quotes[1],
            MarginaliaLayoutPolicy.EMERGENCY_MIN_QUOTE_FONT_SP,
        )
        assertTrue(
            "Expected 1000-char case to exceed inner height at 10sp, was ${emergencyHeight}dp",
            emergencyHeight > innerHeightDp,
        )
        assertTrue(
            "Extreme quotes clipped at inner height:\n" + failures.joinToString("\n"),
            failures.isEmpty(),
        )
    }
}

class MarginaliaSourcePolicyTest {
    private fun projectFile(relative: String): File {
        val candidates = listOf(
            File(relative),
            File("app/$relative"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Project file not found: $relative (searched $candidates)")
    }

    private fun sourceOf(simpleName: String): String = projectFile(
        "src/main/java/app/paper/launcher/ui/$simpleName"
    ).readText()

    @Test
    fun homeQuoteNeverEllipsisesOrCapsLines() {
        val screen = sourceOf("MarginaliaScreen.kt")
        assertFalse(screen.contains("TextOverflow.Ellipsis"))
        assertFalse(screen.contains("maxLines"))
        assertTrue(screen.contains("TextOverflow.Visible"))
        assertTrue(screen.contains("chosenQuoteFontSizeSp"))
        assertTrue(screen.contains("rememberTextMeasurer"))
        assertTrue(screen.contains("expandedMaxBlockHeightDp"))
        assertTrue(screen.contains("innerHeightDp = innerHeightDp"))
        assertTrue(screen.contains("attributionStyleAt"))
    }

    @Test
    fun settingsListShowsFullCustomQuotesAndNextQuoteAction() {
        val overlays = sourceOf("Overlays.kt")
        val editorStart = overlays.indexOf("private fun MarginaliaQuotesEditor")
        val editorEnd = overlays.indexOf("private fun QuoteTextField")
        assertTrue(editorStart >= 0 && editorEnd > editorStart)
        val editor = overlays.substring(editorStart, editorEnd)
        assertFalse(editor.contains("TextOverflow.Ellipsis"))
        assertFalse(editor.contains("maxLines = 3"))
        assertTrue(editor.contains("\"Next quote\""))
        assertTrue(editor.contains("canAdvanceMarginaliaQuote"))
        assertTrue(editor.contains("nextMarginaliaQuote"))
        // The home screen itself stays completely clean of the button, but keys
        // its remembered quote on the offset so a tap updates it immediately.
        assertFalse(sourceOf("HomeScreen.kt").contains("Next quote"))
        assertTrue(sourceOf("HomeScreen.kt").contains("vm.quoteOffset"))
        assertFalse(sourceOf("MarginaliaScreen.kt").contains("Next quote"))
    }

    @Test
    fun offsetIsPersistedAsStringWithStartupRaceProtection() {
        val viewModel = sourceOf("LauncherViewModel.kt")
        assertTrue(viewModel.contains("KEY_MARGINALIA_OFFSET = \"marginalia_quote_offset\""))
        assertTrue(viewModel.contains("persistSetting(KEY_MARGINALIA_OFFSET, nextOffset.toString())"))
        assertTrue(
            viewModel.contains(
                "StoredChoicePolicy.resolve(quoteOffset, startup.quoteOffset, quoteOffsetChosen)"
            )
        )
        assertTrue(viewModel.contains("MarginaliaOffsetPolicy.parseStored"))
        assertTrue(viewModel.contains("catch (_: ClassCastException)"))
        assertTrue(viewModel.contains("const val PREFS_NAME = \"paper\""))
    }
}
