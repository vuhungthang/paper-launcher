package app.paper.launcher

import app.paper.launcher.core.AppAlphabet
import app.paper.launcher.core.AppSearch
import app.paper.launcher.model.AppEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppSearchTest {
    private val apps = listOf(
        AppEntry("p1", "Main", "Điện thoại", 0L),
        AppEntry("p2", "Main", "Café", 0L),
        AppEntry("p3", "Main", "École", 0L),
        AppEntry("p4", "Main", "Messages", 0L),
        AppEntry("p5", "Main", "日本語", 0L),
        AppEntry("p6", "Main", "Camera", 0L),
        AppEntry("p7", "Main", "Đào", 0L),
        AppEntry("p8", "Main", "Éclair", 0L),
        AppEntry("p9", "Main", "3M", 0L),
        AppEntry("p10", "Main", "😀 Fun", 0L),
        AppEntry("p11", "Main", "", 0L),
        AppEntry("p12", "Main", "Notes", 0L),
        AppEntry("p13", "Main", "Notes", 0L),
    )

    @Test
    fun filter_ignoresCase() {
        assertEquals(listOf("Camera"), AppSearch.filter(apps, "CAMERA").map { it.label })
        assertEquals(listOf("Messages"), AppSearch.filter(apps, "mess").map { it.label })
    }

    @Test
    fun filter_ignoresAccentsIncludingVietnameseAndCombiningForms() {
        assertEquals(listOf("Điện thoại"), AppSearch.filter(apps, "dien").map { it.label })
        assertEquals(listOf("Điện thoại"), AppSearch.filter(apps, " DIEN THOAI ").map { it.label })
        assertEquals(listOf("Café"), AppSearch.filter(apps, "cafe").map { it.label })
        assertEquals(listOf("École"), AppSearch.filter(apps, "eco").map { it.label })
        assertEquals(listOf("Đào"), AppSearch.filter(apps, "dao").map { it.label })
        assertEquals(listOf("Éclair"), AppSearch.filter(apps, "eclair").map { it.label })
        assertEquals(listOf("Éclair"), AppSearch.filter(apps, "ÉCLAIR").map { it.label })
        assertEquals(listOf("Éclair"), AppSearch.filter(apps, "E\u0301CLAIR").map { it.label })
    }

    @Test
    fun filter_matchesVietnameseQueryAgainstPrecomposedText() {
        assertEquals(listOf("Điện thoại"), AppSearch.filter(apps, "điện").map { it.label })
        assertEquals(listOf("Điện thoại"), AppSearch.filter(apps, "ĐIỆN THOẠI").map { it.label })
    }

    @Test
    fun filter_matchesNonLatinText() {
        assertEquals(listOf("日本語"), AppSearch.filter(apps, "日本").map { it.label })
    }

    @Test
    fun filter_matchesDigitsAndEmoji() {
        assertEquals(listOf("3M"), AppSearch.filter(apps, "3m").map { it.label })
        assertEquals(listOf("3M"), AppSearch.filter(apps, "3").map { it.label })
        assertEquals(listOf("😀 Fun"), AppSearch.filter(apps, "😀").map { it.label })
    }

    @Test
    fun filter_blankLabelMatchesFallbackPackageNameAndDuplicateLabelsBothReturn() {
        assertEquals(listOf("p11"), AppSearch.filter(apps, "p11").map { it.packageName })
        val notes = AppSearch.filter(apps, "notes")
        assertEquals(listOf("p12", "p13"), notes.map { it.packageName })
    }

    @Test
    fun filter_blankQueryReturnsAllInOriginalOrder() {
        assertEquals(apps, AppSearch.filter(apps, ""))
        assertEquals(apps, AppSearch.filter(apps, "   "))
        assertEquals(apps, AppSearch.filter(apps, "\t\n"))
    }

    @Test
    fun filter_collapsesExtraWhitespace() {
        val list = listOf(AppEntry("x", "Main", "Google  Maps", 0L))
        assertEquals(listOf("Google  Maps"), AppSearch.filter(list, "google maps").map { it.label })
        assertEquals(listOf("Google  Maps"), AppSearch.filter(list, "  GOOGLE   MAPS ").map { it.label })
    }

    @Test
    fun filter_exactXAppRanksFirstForQueryX() {
        val realistic = AppAlphabet.sortPrepared(
            listOf(
                AppEntry("pkg.x", "Main", "X", 0L),
                AppEntry("pkg.firefox", "Main", "Firefox", 0L),
                AppEntry("pkg.dropbox", "Main", "Dropbox", 0L),
                AppEntry("pkg.netflix", "Main", "Netflix", 0L),
                AppEntry("pkg.xbox", "Main", "Xbox", 0L),
                AppEntry("pkg.maps", "Main", "Google Maps", 0L),
            ),
        )
        assertEquals(
            listOf("X", "Xbox", "Dropbox", "Firefox", "Netflix"),
            AppSearch.filter(realistic, "x").map { it.label },
        )
        assertEquals(
            listOf("X", "Xbox", "Dropbox", "Firefox", "Netflix"),
            AppSearch.filter(realistic, "X").map { it.label },
        )
    }

    @Test
    fun filter_ranksExactPrefixLaterWordThenContainsKeepingAlphabeticalWithinTier() {
        val prepared = AppAlphabet.sortPrepared(
            listOf(
                AppEntry("p.map", "Main", "Map", 0L),
                AppEntry("p.maps", "Main", "Maps", 0L),
                AppEntry("p.maple", "Main", "Maple", 0L),
                AppEntry("p.googleMaps", "Main", "Google Maps", 0L),
                AppEntry("p.appleMap", "Main", "Apple Map", 0L),
                AppEntry("p.pomap", "Main", "Pomap", 0L),
                AppEntry("p.amap", "Main", "Amap", 0L),
            ),
        )
        assertEquals(
            listOf("Map", "Maple", "Maps", "Apple Map", "Google Maps", "Amap", "Pomap"),
            AppSearch.filter(prepared, "map").map { it.label },
        )
    }

    @Test
    fun filter_ranksIgnoringCaseAccentsTrimAndVietnameseD() {
        val prepared = AppAlphabet.sortPrepared(
            listOf(
                AppEntry("p.dienThoai", "Main", "Điện thoại", 0L),
                AppEntry("p.dien", "Main", "Điện", 0L),
                AppEntry("p.radioDien", "Main", "Radio Điện", 0L),
                AppEntry("p.camera", "Main", "Camera", 0L),
            ),
        )
        val expected = listOf("Điện", "Điện thoại", "Radio Điện")
        assertEquals(expected, AppSearch.filter(prepared, "  ĐIỆN ").map { it.label })
        assertEquals(expected, AppSearch.filter(prepared, "dien").map { it.label })
        assertEquals(expected, AppSearch.filter(prepared, "diện").map { it.label })
    }

    @Test
    fun filter_ranksNonLatinNames() {
        val prepared = AppAlphabet.sortPrepared(
            listOf(
                AppEntry("p.jpWord", "Main", "日本語", 0L),
                AppEntry("p.jpExact", "Main", "日本", 0L),
                AppEntry("p.jpLater", "Main", "アプリ 日本", 0L),
                AppEntry("p.jpContains", "Main", "語日本語", 0L),
            ),
        )
        assertEquals(
            listOf("日本", "日本語", "アプリ 日本", "語日本語"),
            AppSearch.filter(prepared, "日本").map { it.label },
        )
    }

    @Test
    fun filter_multiWordQueryRanksPhraseStartingAtLaterWordAbovePlainContains() {
        val prepared = AppAlphabet.sortPrepared(
            listOf(
                AppEntry("p.plain", "Main", "Xgoogle Mapsx", 0L),
                AppEntry("p.laterPhrase", "Main", "Apple Google Maps", 0L),
                AppEntry("p.pro", "Main", "Google Maps Pro", 0L),
                AppEntry("p.exact", "Main", "Google Maps", 0L),
            ),
        )
        val expected = listOf("Google Maps", "Google Maps Pro", "Apple Google Maps", "Xgoogle Mapsx")
        assertEquals(expected, AppSearch.filter(prepared, "google maps").map { it.label })
        assertEquals(expected, AppSearch.filter(prepared, "  GOOGLE   MAPS ").map { it.label })
    }

    @Test
    fun filter_blankLabelPackageFallbackStillMatchesAndRanks() {
        val prepared = AppAlphabet.sortPrepared(
            listOf(
                AppEntry("xapp", "Main", "", 0L),
                AppEntry("p.box", "Main", "Box", 0L),
            ),
        )
        val result = AppSearch.filter(prepared, "x")
        assertEquals(listOf("xapp", "p.box"), result.map { it.packageName })
    }

    @Test
    fun filter_withinTierOrderIsDeterministicForDuplicates() {
        val reversed = listOf(
            AppEntry("p13", "Main", "Notes", 0L),
            AppEntry("p12", "Main", "Notes", 0L),
        )
        assertEquals(
            listOf("p12", "p13"),
            AppSearch.filter(reversed, "notes").map { it.packageName },
        )
        assertEquals(
            listOf("p12", "p13"),
            AppSearch.filter(reversed.reversed(), "notes").map { it.packageName },
        )
    }

    @Test
    fun filter_keepsEveryMatchFoundBySubstringSearch() {
        val prepared = AppAlphabet.sortPrepared(
            listOf(
                AppEntry("pkg.x", "Main", "X", 0L),
                AppEntry("pkg.firefox", "Main", "Firefox", 0L),
                AppEntry("pkg.dropbox", "Main", "Dropbox", 0L),
                AppEntry("pkg.netflix", "Main", "Netflix", 0L),
                AppEntry("pkg.xbox", "Main", "Xbox", 0L),
                AppEntry("pkg.maps", "Main", "Google Maps", 0L),
                AppEntry("pkg.box", "Main", "Box", 0L),
            ),
        )
        val result = AppSearch.filter(prepared, "x")
        assertEquals(
            setOf("X", "Firefox", "Dropbox", "Netflix", "Xbox", "Box"),
            result.map { it.label }.toSet(),
        )
        assertEquals("X", result.first().label)
    }

    @Test
    fun filter_probe1XOrderAfterAlphabeticalSort() {
        val prepared = AppAlphabet.sortPrepared(
            listOf(
                "X", "X Pro", "Xender", "XX", "Xylophone", "Pro X", "Box", "Dex",
                "Firefox", "Max", "Pixel", "Text",
            ).mapIndexed { index, label -> AppEntry("p$index", "Main", label, 0L) },
        )
        assertEquals(
            listOf(
                "X", "X Pro", "Xender", "XX", "Xylophone", "Pro X", "Box", "Dex",
                "Firefox", "Max", "Pixel", "Text",
            ),
            AppSearch.filter(prepared, "x").map { it.label },
        )
    }

    @Test
    fun filter_probe2BetAndMaps() {
        val betPrepared = AppAlphabet.sortPrepared(
            listOf("Bet", "Betamax", "Alpha Bet", "Alphabet", "Zetabet")
                .mapIndexed { index, label -> AppEntry("b$index", "Main", label, 0L) },
        )
        assertEquals(
            listOf("Bet", "Betamax", "Alpha Bet", "Alphabet", "Zetabet"),
            AppSearch.filter(betPrepared, "bet").map { it.label },
        )
        val mapsPrepared = AppAlphabet.sortPrepared(
            listOf("Maps", "Maps Go", "Mapsly", "Google Maps", "Google Maps Go", "GoMaps", "MyMaps")
                .mapIndexed { index, label -> AppEntry("m$index", "Main", label, 0L) },
        )
        assertEquals(
            listOf("Maps", "Maps Go", "Mapsly", "Google Maps", "Google Maps Go", "GoMaps", "MyMaps"),
            AppSearch.filter(mapsPrepared, "maps").map { it.label },
        )
    }

    @Test
    fun filter_probe3SpacedMultiWordQuery() {
        val prepared = AppAlphabet.sortPrepared(
            listOf("Pro X", "Pro X Pro", "My Pro X", "Appro X")
                .mapIndexed { index, label -> AppEntry("p$index", "Main", label, 0L) },
        )
        assertEquals(
            listOf("Pro X", "Pro X Pro", "My Pro X", "Appro X"),
            AppSearch.filter(prepared, "  PRO    X  ").map { it.label },
        )
    }

    @Test
    fun filter_probe4DienOrder() {
        val prepared = AppAlphabet.sortPrepared(
            listOf("Dien", "Điện", "Điện thoại", "Gọi điện", "Xem Điện", "BaoDien")
                .mapIndexed { index, label -> AppEntry("d$index", "Main", label, 0L) },
        )
        assertEquals(
            listOf("Dien", "Điện", "Điện thoại", "Gọi điện", "Xem Điện", "BaoDien"),
            AppSearch.filter(prepared, "dien").map { it.label },
        )
    }

    @Test
    fun filter_probe5LengthChangingFoldingKeepsBoundaries() {
        val prepared = AppAlphabet.sortPrepared(
            listOf("X", "Xylophone", "Æon X", "Straße X", "Ox", "StraßeX")
                .mapIndexed { index, label -> AppEntry("f$index", "Main", label, 0L) },
        )
        assertEquals(
            listOf("X", "Xylophone", "Æon X", "Straße X", "Ox", "StraßeX"),
            AppSearch.filter(prepared, "x").map { it.label },
        )
        val strassePrepared = AppAlphabet.sortPrepared(
            listOf("Straße", "Straßenbahn", "Meine Straße", "Togostrasse")
                .mapIndexed { index, label -> AppEntry("s$index", "Main", label, 0L) },
        )
        assertEquals(
            listOf("Straße", "Straßenbahn", "Meine Straße", "Togostrasse"),
            AppSearch.filter(strassePrepared, "strasse").map { it.label },
        )
    }

    @Test
    fun filter_probe6TurkishLocaleIstanbulAndSingleLetterI() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val prepared = AppAlphabet.sortPrepared(
                listOf("Istanbul", "İstanbul", "Istanbul Pro", "My Istanbul")
                    .mapIndexed { index, label -> AppEntry("t$index", "Main", label, 0L) },
            )
            assertEquals(
                listOf("Istanbul", "İstanbul", "Istanbul Pro", "My Istanbul"),
                AppSearch.filter(prepared, "istanbul").map { it.label },
            )
            val lettersPrepared = AppAlphabet.sortPrepared(
                listOf("I", "İ", "ı", "Istanbul", "Istanbul Pro", "Axiom")
                    .mapIndexed { index, label -> AppEntry("l$index", "Main", label, 0L) },
            )
            assertEquals(
                listOf("I", "İ", "ı", "Istanbul", "Istanbul Pro", "Axiom"),
                AppSearch.filter(lettersPrepared, "i").map { it.label },
            )
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun filter_probe7JapaneseOrder() {
        val prepared = AppAlphabet.sortPrepared(
            listOf("日本", "日本語", "日本語 Pro", "東京日本")
                .mapIndexed { index, label -> AppEntry("j$index", "Main", label, 0L) },
        )
        assertEquals(
            listOf("日本", "日本語", "日本語 Pro", "東京日本"),
            AppSearch.filter(prepared, "日本").map { it.label },
        )
    }

    @Test
    fun filter_probe8SymbolNames() {
        val prepared = AppAlphabet.sortPrepared(
            listOf("C", "C#", "C++", "C++ Pro", "A C++", "XC++")
                .mapIndexed { index, label -> AppEntry("c$index", "Main", label, 0L) },
        )
        assertEquals(
            listOf("C", "C#", "C++", "C++ Pro", "A C++", "XC++"),
            AppSearch.filter(prepared, "c").map { it.label },
        )
        assertEquals(
            listOf("C++", "C++ Pro", "A C++", "XC++"),
            AppSearch.filter(prepared, "c++").map { it.label },
        )
    }

    @Test
    fun filter_laterWordBoundaryIsAnyNonLetterOrDigit() {
        val prepared = AppAlphabet.sortPrepared(
            listOf("Amaps", "Zebra-Maps", "Photo (Maps)", "Bob's Maps")
                .mapIndexed { index, label -> AppEntry("w$index", "Main", label, 0L) },
        )
        // Hyphen, bracket and apostrophe boundaries rank as later-word
        // starts; a match plain inside a word ("Amaps") ranks last even
        // though it is alphabetically first.
        assertEquals(
            listOf("Bob's Maps", "Photo (Maps)", "Zebra-Maps", "Amaps"),
            AppSearch.filter(prepared, "maps").map { it.label },
        )
        // A multi-word query may also start at such a boundary.
        val phrasePrepared = AppAlphabet.sortPrepared(
            listOf("NotGoogle Maps", "My Google Maps")
                .mapIndexed { index, label -> AppEntry("g$index", "Main", label, 0L) },
        )
        assertEquals(
            listOf("My Google Maps", "NotGoogle Maps"),
            AppSearch.filter(phrasePrepared, "google m").map { it.label },
        )
    }

    @Test
    fun filter_probe9DuplicateLabelsKeepTieOrder() {
        val prepared = AppAlphabet.sortPrepared(
            listOf(
                AppEntry("pkg.notes", "BActivity", "Notes", 1L),
                AppEntry("pkg.notes", "AActivity", "Notes", 0L),
                AppEntry("pkg.alpha", "Main", "Notes", 0L),
                AppEntry("pkg.notes", "AActivity", "Notes", 1L),
            ),
        )
        val result = AppSearch.filter(prepared, "notes")
        assertEquals(
            listOf("pkg.alpha", "pkg.notes", "pkg.notes", "pkg.notes"),
            result.map { it.packageName },
        )
        assertEquals(
            listOf("Main", "AActivity", "AActivity", "BActivity"),
            result.map { it.activityName },
        )
        assertEquals(listOf(0L, 0L, 1L, 1L), result.map { it.userSerial })
        assertEquals(result.size, result.map { it.key }.toSet().size)
    }

    @Test
    fun filter_noMatchReturnsEmpty() {
        assertEquals(emptyList<String>(), AppSearch.filter(apps, "zzzz").map { it.label })
    }
}
