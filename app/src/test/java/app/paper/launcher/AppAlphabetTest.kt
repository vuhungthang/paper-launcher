package app.paper.launcher

import app.paper.launcher.core.AppAlphabet
import app.paper.launcher.core.AppSearch
import app.paper.launcher.core.AppSection
import app.paper.launcher.core.LabelSanitizer
import app.paper.launcher.core.LetterStripGeometry
import app.paper.launcher.core.TextNormalizer
import app.paper.launcher.model.AppEntry
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppAlphabetTest {
    private fun app(
        label: String,
        pkg: String = "pkg.$label",
        activity: String = "Main",
        serial: Long = 0L,
    ) = AppEntry(pkg, activity, label, serial)

    @Test
    fun baseLetter_mapsAccentsVietnameseDigitsSymbolsAndNonLatin() {
        assertEquals('D', AppAlphabet.baseLetter("Đèn"))
        assertEquals('D', AppAlphabet.baseLetter("đường"))
        assertEquals('E', AppAlphabet.baseLetter("Éclair"))
        assertEquals('E', AppAlphabet.baseLetter("E\u0301clair"))
        assertEquals('A', AppAlphabet.baseLetter("Ångström"))
        assertEquals('O', AppAlphabet.baseLetter("Øresund"))
        assertEquals('S', AppAlphabet.baseLetter("Straße"))
        assertEquals('#', AppAlphabet.baseLetter("3M"))
        assertEquals('#', AppAlphabet.baseLetter("#tag"))
        assertEquals('#', AppAlphabet.baseLetter("😀 Fun"))
        assertEquals('#', AppAlphabet.baseLetter("Греция"))
        assertEquals('#', AppAlphabet.baseLetter("日本語"))
        assertEquals('#', AppAlphabet.baseLetter(""))
        assertEquals('#', AppAlphabet.baseLetter("   "))
    }

    @Test
    fun normalize_stripsDiacriticsAndSpecialLatin() {
        assertEquals("dien thoai", TextNormalizer.normalize("Điện thoại"))
        assertEquals("cafe", TextNormalizer.normalize("Café"))
        assertEquals("ecole", TextNormalizer.normalize("ÉCOLE"))
        assertEquals("eclair", TextNormalizer.normalize("Éclair"))
        assertEquals("eclair", TextNormalizer.normalize("E\u0301clair"))
        assertEquals("strasse", TextNormalizer.normalize("Straße"))
        assertEquals("oresund", TextNormalizer.normalize("Øresund"))
        assertEquals("d", TextNormalizer.normalize("Đ"))
    }

    @Test
    fun group_examSetKeepsEverythingAndSortsIntoBaseLettersAndOtherGroup() {
        val apps = listOf(
            app("Apple", "com.a.apple"),
            app("Éclair", "com.a.eclair.pre"),
            app("E\u0301clair", "com.b.eclair.combining"),
            app("Đào", "com.a.dao"),
            app("Đèn", "com.a.den"),
            app("Äpfel", "com.a.apfel"),
            app("3M", "com.a.3m"),
            app("#tag", "com.a.tag"),
            app("😀 Fun", "com.a.emoji"),
            app("Греция", "com.a.greece"),
            app("日本語", "com.a.jp"),
            app("", "com.blank.notes"),
            app("Notes", "com.z.notes"),
            app("Notes", "com.a.notes"),
        )

        val sections = AppAlphabet.group(apps)

        assertEquals(
            listOf('#', 'A', 'C', 'D', 'E', 'N'),
            sections.map { it.letter },
        )
        assertEquals(
            listOf("#tag", "3M", "Греция", "日本語", "😀 Fun"),
            sections.first { it.letter == '#' }.apps.map { it.label },
        )
        assertEquals(
            listOf("Äpfel", "Apple"),
            sections.first { it.letter == 'A' }.apps.map { it.label },
        )
        // Blank label falls back to the package name, which starts with 'c'.
        assertEquals(
            listOf("com.blank.notes"),
            sections.first { it.letter == 'C' }.apps.map { it.displayLabel },
        )
        assertEquals(
            listOf("Đào", "Đèn"),
            sections.first { it.letter == 'D' }.apps.map { it.label },
        )
        assertEquals(
            listOf("com.b.eclair.combining", "com.a.eclair.pre"),
            sections.first { it.letter == 'E' }.apps.map { it.packageName },
        )
        assertEquals(
            listOf("com.a.notes", "com.z.notes"),
            sections.first { it.letter == 'N' }.apps.map { it.packageName },
        )

        val flattened = sections.flatMap { it.apps }
        assertEquals(apps.size, flattened.size)
        assertEquals(apps.toSet(), flattened.toSet())
    }

    @Test
    fun group_sortIsStableAcrossInputOrder() {
        val apps = listOf(
            app("Notes", "com.z.notes"),
            app("Notes", "com.a.notes"),
            app("Éclair", "com.a.eclair.pre"),
            app("E\u0301clair", "com.b.eclair.combining"),
            app("Apple", "com.a.apple"),
            app("Äpfel", "com.a.apfel"),
        )
        val forward = AppAlphabet.group(apps).flatMap { section -> section.apps.map { it.key } }
        val backward = AppAlphabet.group(apps.reversed()).flatMap { section -> section.apps.map { it.key } }
        assertEquals(forward, backward)
        assertEquals(apps.size, forward.size)
    }

    @Test
    fun group_sortsAllAppsIntoOrderedSectionsWithoutLosingAny() {
        val apps = listOf(
            app("Đèn"),
            app("Dừa"),
            app("Dao"),
            app("Éclair"),
            app("Ångström"),
            app("3D"),
            app("!Now"),
            app("日本語"),
            app("apple"),
            app("Banana"),
            app("Øresund"),
            app("Straße"),
            app("Zeta"),
            app("café"),
            app("Chocolate"),
        )

        val sections = AppAlphabet.group(apps)

        assertEquals(
            listOf('#', 'A', 'B', 'C', 'D', 'E', 'O', 'S', 'Z'),
            sections.map { it.letter },
        )
        assertEquals(
            listOf("!Now", "3D", "日本語"),
            sections.first { it.letter == '#' }.apps.map { it.label },
        )
        assertEquals(
            listOf("Ångström", "apple"),
            sections.first { it.letter == 'A' }.apps.map { it.label },
        )
        assertEquals(
            listOf("Dao", "Đèn", "Dừa"),
            sections.first { it.letter == 'D' }.apps.map { it.label },
        )
        assertEquals(
            listOf("café", "Chocolate"),
            sections.first { it.letter == 'C' }.apps.map { it.label },
        )
        assertEquals(
            listOf("Øresund"),
            sections.first { it.letter == 'O' }.apps.map { it.label },
        )
        assertEquals(
            listOf("Straße"),
            sections.first { it.letter == 'S' }.apps.map { it.label },
        )

        val flattened = sections.flatMap { it.apps }
        assertEquals(apps.size, flattened.size)
        assertEquals(apps.toSet(), flattened.toSet())
    }

    @Test
    fun group_emptyInputProducesNoSections() {
        assertTrue(AppAlphabet.group(emptyList()).isEmpty())
    }

    @Test
    fun group_placesVietnameseUnderBaseLetterInOrder() {
        val sections = AppAlphabet.group(
            listOf(app("Ếch"), app("Em"), app("Đào"), app("Dê"), app("Đàn")),
        )
        assertEquals(listOf('D', 'E'), sections.map { it.letter })
        assertEquals(listOf("Đàn", "Đào", "Dê"), sections[0].apps.map { it.label })
        assertEquals(listOf("Ếch", "Em"), sections[1].apps.map { it.label })
    }

    @Test
    fun stripLetters_alwaysHasAZAndAddsOtherGroupOnlyWhenNeeded() {
        val letterOnly = AppAlphabet.stripLetters(listOf(app("Alpha")))
        assertEquals(('A'..'Z').toList(), letterOnly)

        val withOther = AppAlphabet.stripLetters(listOf(app("Alpha"), app("3M")))
        assertEquals(27, withOther.size)
        assertEquals('#', withOther.first())
        assertTrue(withOther.drop(1) == ('A'..'Z').toList())
    }

    @Test
    fun targetSectionIndex_exactNextPreviousFallbackAndEmpty() {
        val sections = listOf("D", "E", "O").map { letter ->
            AppSection(letter.first(), listOf(app("$letter app")))
        }
        assertEquals(1, AppAlphabet.targetSectionIndex('E', sections))
        assertEquals(0, AppAlphabet.targetSectionIndex('C', sections))
        assertEquals(2, AppAlphabet.targetSectionIndex('F', sections))
        assertEquals(2, AppAlphabet.targetSectionIndex('P', sections))
        assertEquals(2, AppAlphabet.targetSectionIndex('Z', sections))
        assertEquals(0, AppAlphabet.targetSectionIndex('#', sections))
        assertNull(AppAlphabet.targetSectionIndex('A', emptyList()))
    }

    @Test
    fun group_largeCatalogueKeepsEveryEntry() {
        val apps = (1..350).map { index ->
            val label = when (index % 5) {
                0 -> "App ${index}"
                1 -> "Điện ${index}"
                2 -> "$index App"
                3 -> "Éclair ${index}"
                else -> "应用 ${index}"
            }
            app(label, pkg = "pkg.$index")
        }
        val sections = AppAlphabet.group(apps)
        val flattened = sections.flatMap { it.apps }
        assertEquals(350, flattened.size)
        assertEquals(350, flattened.map { it.key }.toSet().size)
        assertTrue(sections.any { it.letter == '#' })
        assertTrue(sections.any { it.letter == 'D' })
        assertTrue(sections.any { it.letter == 'E' })
    }

    @Test
    fun letterStripGeometry_mapsByDrawnCentersAndClamps() {
        val letters = ('A'..'Z').toList()
        val layout = LetterStripGeometry.layout(
            stripHeightDp = 735.6f,
            letters = letters,
            selectedIndex = 12,
            maxLetterDp = 11.4f,
            maxSelectedDp = 16f,
        )
        assertEquals('A', layout.letterAt(-100f, letters))
        assertEquals('Z', layout.letterAt(1000f, letters))
        letters.indices.forEach { index ->
            assertEquals(letters[index], layout.letterAt(layout.centersDp[index], letters))
        }
        val midpoint = (layout.centersDp[12] + layout.centersDp[13]) / 2f
        assertEquals('M', layout.letterAt(midpoint - 0.1f, letters))
        assertEquals('N', layout.letterAt(midpoint + 0.1f, letters))
        assertEquals('A', layout.letterAt(0f, emptyList()))
        assertEquals('X', layout.letterAt(0f, listOf('X')))
    }

    @Test
    fun letterStripLayout_fitsLandscapeAndShort320dpScreens() {
        val letters = ('A'..'Z').toList()
        val withOther = listOf('#') + letters
        val landscapeStripDp = 411f - 2f * (24f + 24f)
        val short320StripDp = 457f - 2f * (24f + 24f)

        val landscape = LetterStripGeometry.layout(
            stripHeightDp = landscapeStripDp,
            letters = letters,
            selectedIndex = 12,
            maxLetterDp = 11.4f,
            maxSelectedDp = 16f,
        )
        val short320 = LetterStripGeometry.layout(
            stripHeightDp = short320StripDp,
            letters = letters,
            selectedIndex = 12,
            maxLetterDp = 11.4f,
            maxSelectedDp = 16f,
        )
        assertTrue("landscape should shrink letters", landscape.baseLetterDp < 11.4f)
        assertStripFits(landscape, landscapeStripDp, letters, 12)
        assertStripFits(short320, short320StripDp, letters, 12)

        for ((height, list) in listOf(
            landscapeStripDp to letters,
            landscapeStripDp to withOther,
            short320StripDp to letters,
            short320StripDp to withOther,
        )) {
            val layout = LetterStripGeometry.layout(
                stripHeightDp = height,
                letters = list,
                selectedIndex = 12,
                maxLetterDp = 11.4f,
                maxSelectedDp = 16f,
            )
            assertStripFits(layout, height, list, 12)
        }
    }

    private fun assertStripFits(
        layout: LetterStripGeometry.StripLayout,
        stripHeightDp: Float,
        letters: List<Char>,
        selectedIndex: Int,
    ) {
        val usable = stripHeightDp - 2f * LetterStripGeometry.PAD_DP
        val total = (letters.size - 1) * layout.baseLetterDp + layout.selectedLetterDp
        assertTrue("letters overflow strip: $total > $usable", total <= usable + 0.001f)
        assertEquals(letters.size, layout.centersDp.size)
        var previous = -Float.MAX_VALUE
        letters.indices.forEach { index ->
            val height = if (index == selectedIndex) layout.selectedLetterDp else layout.baseLetterDp
            val center = layout.centersDp[index]
            assertTrue(center - height / 2f >= LetterStripGeometry.PAD_DP - 0.01f)
            assertTrue(center + height / 2f <= stripHeightDp - LetterStripGeometry.PAD_DP + 0.01f)
            assertTrue(center > previous)
            previous = center
            assertEquals(letters[index], layout.letterAt(center, letters))
        }
    }

    @Test
    fun precomputedKeysSingleSortAndSearchMatchLegacyBehavior() {
        val apps = listOf(
            AppEntry("pkg.3m", "Main", "3M", 0L),
            AppEntry("pkg.dao", "Main", "Đào", 0L),
            AppEntry("pkg.dien", "Main", "Điện thoại", 0L),
            AppEntry("pkg.cafe", "Main", "Café", 0L),
            AppEntry("pkg.eclair", "Main", "Éclair", 0L),
            AppEntry("pkg.notes1", "Main", "Notes", 0L),
            AppEntry("pkg.notes2", "Main", "Notes", 0L),
            AppEntry("pkg.hash", "Main", "#tag", 0L),
            AppEntry("pkg.emoji", "Main", "😀 Fun", 0L),
            AppEntry("pkg.jp", "Main", "日本語", 0L),
            AppEntry("pkg.dirty", "Main", "\u202ENotes\nPro", 0L),
            AppEntry("pkg.blank", "Main", "", 0L),
            AppEntry("pkg.dupe", "A", "Notes", 1L),
            AppEntry("pkg.dupe", "B", "Notes", 1L),
        )

        fun legacyLabel(app: AppEntry): String = LabelSanitizer.display(app.label, app.packageName)

        fun legacyBase(label: String): Char {
            val normalized = TextNormalizer.normalize(label).trimStart()
            if (normalized.isEmpty()) return '#'
            val first = normalized[0]
            return if (first in 'a'..'z') first.uppercaseChar() else '#'
        }

        fun legacySortKey(label: String): String = TextNormalizer.normalize(label).trim()

        fun legacySort(input: List<AppEntry>): List<AppEntry> = input.sortedWith(Comparator { left, right ->
            val leftLabel = legacyLabel(left)
            val rightLabel = legacyLabel(right)
            var result = AppAlphabet.groupRank(legacyBase(leftLabel))
                .compareTo(AppAlphabet.groupRank(legacyBase(rightLabel)))
            if (result != 0) return@Comparator result
            result = legacySortKey(leftLabel).compareTo(legacySortKey(rightLabel))
            if (result != 0) return@Comparator result
            result = leftLabel.lowercase(Locale.ROOT).compareTo(rightLabel.lowercase(Locale.ROOT))
            if (result != 0) return@Comparator result
            result = left.packageName.compareTo(right.packageName)
            if (result != 0) return@Comparator result
            result = left.activityName.compareTo(right.activityName)
            if (result != 0) return@Comparator result
            left.userSerial.compareTo(right.userSerial)
        })

        fun legacyMatches(label: String, query: String): Boolean {
            val normalizedQuery = TextNormalizer.collapseSpaces(TextNormalizer.normalize(query))
            if (normalizedQuery.isEmpty()) return true
            return TextNormalizer.collapseSpaces(TextNormalizer.normalize(label)).contains(normalizedQuery)
        }

        val legacySorted = legacySort(apps)
        val preparedSorted = AppAlphabet.sortPrepared(apps)
        assertEquals(legacySorted, preparedSorted)

        val legacySections = ArrayList<Pair<Char, List<AppEntry>>>()
        for (app in legacySorted) {
            val letter = legacyBase(legacyLabel(app))
            if (legacySections.isEmpty() || legacySections.last().first != letter) {
                legacySections.add(letter to ArrayList())
            }
            (legacySections.last().second as ArrayList).add(app)
        }
        val preparedSections = AppAlphabet.groupSorted(preparedSorted)
        assertEquals(
            legacySections.map { it.first to it.second },
            preparedSections.map { it.letter to it.apps },
        )

        val queries = listOf("", " ", "dien", "Đ", "dao", "cafe", "eclair", "notes", "#", "fun", "😀", "3", "pro", "日本", "none")
        for (query in queries) {
            val oldFiltered = if (query.isBlank()) legacySorted else legacySorted.filter {
                legacyMatches(legacyLabel(it), query)
            }
            assertEquals("query=$query", oldFiltered, AppSearch.filter(preparedSorted, query))
        }

        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val changed = apps.map { app ->
                if (app.packageName == "pkg.cafe") app.copy(label = "Zeta Işık") else app
            }
            assertEquals(legacySort(changed), AppAlphabet.sortPrepared(changed))
            assertEquals(
                changed.filter { it.packageName == "pkg.cafe" },
                AppSearch.filter(AppAlphabet.sortPrepared(changed), "zeta"),
            )
        } finally {
            Locale.setDefault(originalLocale)
        }
    }
}
