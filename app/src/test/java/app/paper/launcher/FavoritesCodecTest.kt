package app.paper.launcher

import app.paper.launcher.core.DecodeResult
import app.paper.launcher.core.FavoritesCodec
import app.paper.launcher.core.FavoritesData
import app.paper.launcher.model.Favorite
import org.junit.Assert.assertEquals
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
        val decoded = FavoritesCodec.decode(encoded)
        assertTrue(decoded is DecodeResult.Valid)
        assertEquals(sample, (decoded as DecodeResult.Valid).data)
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
    fun decode_damagedDataNeverThrowsAndIsInvalid() {
        val damaged = listOf(
            "garbage",
            "{\"favorites\": [",
            "paper-favorites-v1",
            "paper-favorites-v1\n",
            "paper-favorites-v1\ninitialized=2\n",
            "paper-favorites-v1\ninitialized=1\nfavorite=only|two\n",
            "paper-favorites-v1\ninitialized=1\nfavorite=***|abc|def|0|0\n",
            "paper-favorites-v1\ninitialized=1\nfavorite=cGtn|YWN0|bGFiZWw|notanumber|0\n",
            "paper-favorites-v1\ninitialized=1\nfavorite=cGtn|YWN0|bGFiZWw|0|maybe\n",
            "paper-favorites-v1\ninitialized=1\nfavorite=|YWN0|bGFiZWw|0|0\n",
            "paper-favorites-v1\ninitialized=1\nfavorite=cGtn||bGFiZWw|0|0\n",
            "paper-favorites-v1\ninitialized=1\nunknown=field\n",
            "paper-favorites-v1\ninitialized=1\ninitialized=1\n",
        )
        for (text in damaged) {
            val result = FavoritesCodec.decode(text)
            assertTrue("Expected invalid for: $text", result is DecodeResult.Invalid)
        }
    }

    @Test
    fun decode_truncatedFileIsInvalid() {
        val encoded = FavoritesCodec.encode(sample)
        val truncated = encoded.substring(0, encoded.length / 2)
        val result = FavoritesCodec.decode(truncated)
        assertTrue(result is DecodeResult.Invalid)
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
