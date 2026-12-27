package app.paper.launcher

import app.paper.launcher.core.DecodeResult
import app.paper.launcher.core.FavoritesCodec
import app.paper.launcher.core.FavoritesData
import app.paper.launcher.model.Favorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesCodecTest {
    private val sample = FavoritesData(
        initialized = true,
        favorites = listOf(
            Favorite("com.google.android.dialer", "com.android.Dialer", "Điện thoại", 0L),
            Favorite("com.google.android.apps.messaging", ".Main", "Messages", 0L, isSystemApp = false),
            Favorite("com.work.app", "WorkActivity", "Work 🗂", 10L, isSystemApp = false),
            Favorite("com.android.camera2", "Camera", "", 0L, isSystemApp = true),
        ),
    )

    @Test
    fun roundTrip_preservesOrderFieldsAndUnicode() {
        val encoded = FavoritesCodec.encode(sample)
        val decoded = FavoritesCodec.decode(encoded) as DecodeResult.Valid
        assertEquals(sample, decoded.data)
        assertFalse(decoded.skippedMalformed)
    }

    @Test
    fun decode_emptyFavoritesWithInitializedFlagIsValid() {
        val encoded = FavoritesCodec.encode(FavoritesData(initialized = true, favorites = emptyList()))
        val decoded = FavoritesCodec.decode(encoded) as DecodeResult.Valid
        assertTrue(decoded.data.initialized)
        assertTrue(decoded.data.favorites.isEmpty())
    }

    @Test
    fun decode_missingNullAndBlankAreInvalid() {
        assertTrue(FavoritesCodec.decode(null) is DecodeResult.Invalid)
        assertTrue(FavoritesCodec.decode("") is DecodeResult.Invalid)
        assertTrue(FavoritesCodec.decode("   \n\n") is DecodeResult.Invalid)
    }

    @Test
    fun decode_wrongTypeOrTruncatedHeaderIsInvalid() {
        val invalid = listOf(
            "garbage",
            "{\"favorites\": []}",
            "[1, 2, 3]",
            "paper-favorites-v",
            "paper-favorites-v1", // header only, truncated
            "paper-favorites-v1\n",
            "paper-favorites-v1\nextra=unknown\nonly\n",
            "paper-favorites-v1\ninitialized=2\n", // no favorites and malformed initialized
        )
        for (text in invalid) {
            assertTrue("Expected invalid for: $text", FavoritesCodec.decode(text) is DecodeResult.Invalid)
        }
    }

    @Test
    fun decode_truncatedFileKeepsReadableEarlierEntries() {
        val encoded = FavoritesCodec.encode(sample)
        val lines = encoded.trimEnd('\n').split('\n')
        val truncatedMidSecondFavorite = lines.take(3).joinToString("\n") + "\nfavorite=abc"
        val decoded = FavoritesCodec.decode(truncatedMidSecondFavorite) as DecodeResult.Valid
        assertEquals(1, decoded.data.favorites.size)
        assertEquals("com.google.android.dialer", decoded.data.favorites[0].packageName)
        assertTrue(decoded.skippedMalformed)
        assertTrue(decoded.data.initialized)
    }

    @Test
    fun decode_truncatedBeforeAnyCompleteFavoriteIsStillNonCrashing() {
        val text = "${FavoritesCodec.HEADER}\ninitialized=1\nfavorite=partial"
        val decoded = FavoritesCodec.decode(text) as DecodeResult.Valid
        assertTrue(decoded.data.initialized)
        assertTrue(decoded.data.favorites.isEmpty())
        assertTrue(decoded.skippedMalformed)
    }

    @Test
    fun decode_unknownEntriesAreSkippedButReadableValidEntriesSurvive() {
        val encoded = FavoritesCodec.encode(sample)
        val withUnknown = encoded + "futureEntry=abc|def\nsomething else\n"
        val decoded = FavoritesCodec.decode(withUnknown) as DecodeResult.Valid
        assertEquals(sample.favorites, decoded.data.favorites)
        assertTrue(decoded.skippedMalformed)
    }

    @Test
    fun decode_malformedFavoriteLinesAreSkippedAndValidOnesSurvive() {
        val valid = FavoritesCodec.encode(
            FavoritesData(true, listOf(sample.favorites[0], sample.favorites[1]))
        ).trimEnd('\n')
        val mixed = valid + "\nfavorite=only|two\nfavorite=***|abc|def|0|0\nfavorite=cGtn|YWN0|bGFiZWw|notanumber|0\n"
        val decoded = FavoritesCodec.decode(mixed) as DecodeResult.Valid
        assertEquals(listOf("com.google.android.dialer", "com.google.android.apps.messaging"), decoded.data.favorites.map { it.packageName })
        assertTrue(decoded.skippedMalformed)
    }

    @Test
    fun decode_wrongInitializedTypeWithValidFavoritesPreservesThemAsInitialized() {
        val encoded = FavoritesCodec.encode(sample).replace("initialized=1", "initialized=maybe")
        val decoded = FavoritesCodec.decode(encoded) as DecodeResult.Valid
        assertTrue(decoded.data.initialized)
        assertEquals(sample.favorites, decoded.data.favorites)
        assertTrue(decoded.skippedMalformed)
    }

    @Test
    fun decode_toleratesCrLfLineEndings() {
        val encoded = FavoritesCodec.encode(sample).replace("\n", "\r\n")
        val decoded = FavoritesCodec.decode(encoded) as DecodeResult.Valid
        assertEquals(sample, decoded.data)
    }

    @Test
    fun decode_deduplicatesKeysAndCapsAtSix() {
        val favorites = (1..8).map { Favorite("pkg$it", "Main", "App $it", 0L) } +
            Favorite("pkg1", "Main", "Duplicate", 0L)
        val encoded = FavoritesCodec.encode(FavoritesData(true, favorites))
        val decoded = FavoritesCodec.decode(encoded) as DecodeResult.Valid
        assertEquals(6, decoded.data.favorites.size)
        assertEquals((1..6).map { "pkg$it" }, decoded.data.favorites.map { it.packageName })
    }

    @Test
    fun decode_preservesInitializedFalse() {
        val data = FavoritesData(initialized = false, favorites = emptyList())
        val decoded = FavoritesCodec.decode(FavoritesCodec.encode(data)) as DecodeResult.Valid
        assertEquals(data, decoded.data)
    }
}
