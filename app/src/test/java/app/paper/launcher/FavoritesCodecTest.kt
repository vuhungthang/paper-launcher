package app.paper.launcher

import app.paper.launcher.core.DecodeResult
import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.FavoritesCodec
import app.paper.launcher.core.FavoritesData
import app.paper.launcher.model.Favorite
import java.util.Base64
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

    private fun b64(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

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
            "paper-favorites-v1",
            "paper-favorites-v1\n",
            "paper-favorites-v1\nextra=unknown\nonly\n",
            "paper-favorites-v1\ninitialized=2\n",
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
        assertEquals(
            listOf("com.google.android.dialer", "com.google.android.apps.messaging"),
            decoded.data.favorites.map { it.packageName },
        )
        assertTrue(decoded.skippedMalformed)
    }

    @Test
    fun decode_rejectsNegativeUserIdsButKeepsValidEntries() {
        val validLine = "favorite=${b64("pkg.ok")}|${b64("Main")}|${b64("Ok")}|0|0"
        val negativeLine = "favorite=${b64("pkg.neg")}|${b64("Main")}|${b64("Neg")}|-1|0"
        val text = "${FavoritesCodec.HEADER}\ninitialized=1\n$validLine\n$negativeLine\n"
        val decoded = FavoritesCodec.decode(text) as DecodeResult.Valid
        assertEquals(listOf("pkg.ok"), decoded.data.favorites.map { it.packageName })
        assertTrue(decoded.skippedMalformed)

        val encoded = FavoritesCodec.encode(
            FavoritesData(true, listOf(Favorite("pkg.neg", "Main", "Neg", -5L)))
        )
        val onlyNegative = FavoritesCodec.decode(encoded) as DecodeResult.Valid
        assertTrue(onlyNegative.data.favorites.isEmpty())
    }

    @Test
    fun encodeAndDecode_cleanLabelsWithLineBreaksControlsAndBidiCharacters() {
        val dirty = Favorite("pkg.notes", "Main", "Notes\n\t\u202Eevil\u0007", 0L)
        val encoded = FavoritesCodec.encode(FavoritesData(true, listOf(dirty)))
        // No raw injected lines: header + initialized + one favorite line.
        assertEquals(3, encoded.trimEnd('\n').split('\n').size)
        val decoded = FavoritesCodec.decode(encoded) as DecodeResult.Valid
        assertEquals("Notes evil", decoded.data.favorites.single().label)

        // Decoding a hand-crafted dirty label also cleans it.
        val raw = "${FavoritesCodec.HEADER}\ninitialized=1\nfavorite=${b64("pkg.x")}|${b64("Main")}|${b64("A\nB \u202E\u0000 C")}|0|0\n"
        val fromRaw = FavoritesCodec.decode(raw) as DecodeResult.Valid
        assertEquals("A B C", fromRaw.data.favorites.single().label)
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
    fun decode_deduplicatesKeysAndCapsAtStoredBound() {
        val duplicateFav = Favorite("pkg1", "Main", "App 1", 0L)
        val dupEncoded = FavoritesCodec.encode(
            FavoritesData(true, listOf(duplicateFav, duplicateFav.copy(label = "App 1 again"), Favorite("pkg2", "Main", "App 2", 0L)))
        )
        val dupDecoded = FavoritesCodec.decode(dupEncoded) as DecodeResult.Valid
        assertEquals(listOf("pkg1", "pkg2"), dupDecoded.data.favorites.map { it.packageName })

        val many = (1..(FavoriteListOps.MAX_STORED + 5)).map { Favorite("pkg$it", "Main", "App $it", 0L) }
        val decoded = FavoritesCodec.decode(FavoritesCodec.encode(FavoritesData(true, many))) as DecodeResult.Valid
        assertEquals(FavoriteListOps.MAX_STORED, decoded.data.favorites.size)
        assertEquals((1..FavoriteListOps.MAX_STORED).map { "pkg$it" }, decoded.data.favorites.map { it.packageName })
    }

    @Test
    fun decode_overSixKeepsAllValidEntriesUpToStoredBound() {
        val eight = (1..8).map { Favorite("pkg$it", "Main", "App $it", 0L) }
        val decoded = FavoritesCodec.decode(FavoritesCodec.encode(FavoritesData(true, eight))) as DecodeResult.Valid
        assertEquals(8, decoded.data.favorites.size)
        assertEquals((1..8).map { "pkg$it" }, decoded.data.favorites.map { it.packageName })
    }

    @Test
    fun decode_preservesInitializedFalse() {
        val data = FavoritesData(initialized = false, favorites = emptyList())
        val decoded = FavoritesCodec.decode(FavoritesCodec.encode(data)) as DecodeResult.Valid
        assertEquals(data, decoded.data)
    }

    @Test
    fun roundTrip_preservesLongComponentIdentifiersVerbatimAndSanitizesLabel() {
        val longPackage = "com.example.package." + "p".repeat(90)
        val longActivity = "com.example." + "A".repeat(140)
        val favorite = Favorite(longPackage, longActivity, "\u202E Phone \n", 0L)
        val encoded = FavoritesCodec.encode(FavoritesData(true, listOf(favorite)))
        val decoded = FavoritesCodec.decode(encoded) as DecodeResult.Valid
        val restored = decoded.data.favorites.single()
        assertEquals(longPackage, restored.packageName)
        assertEquals(longActivity, restored.activityName)
        assertEquals("Phone", restored.label)
        assertEquals(favorite.key, restored.key)
        assertFalse(decoded.skippedMalformed)
    }

    @Test
    fun decode_rejectsHostileOversizedAndMalformedIdentifiersWithoutTruncating() {
        val validLine = "favorite=${b64("pkg.ok")}|${b64("Main")}|${b64("Ok")}|0|0"
        val nextLine = "favorite=${b64("pkg.next")}|${b64("Main")}|${b64("Next")}|0|0"
        val oversizedActivity = "A".repeat(FavoritesCodec.MAX_IDENTIFIER_CODE_POINTS + 1)
        val oversizedLine = "favorite=${b64("pkg.big")}|${b64(oversizedActivity)}|${b64("Big")}|0|0"
        val badPackageLine = "favorite=${b64("pkg\nbad")}|${b64("Main")}|${b64("Bad")}|0|0"
        val badUtf8 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(byteArrayOf(0xC3.toByte(), 0x28))
        val badUtf8Line = "favorite=${b64("pkg.utf")}|$badUtf8|${b64("Utf")}|0|0"
        val text = "${FavoritesCodec.HEADER}\ninitialized=1\n$validLine\n$oversizedLine\n" +
            "$badPackageLine\n$badUtf8Line\n$nextLine\n"
        val decoded = FavoritesCodec.decode(text) as DecodeResult.Valid
        assertEquals(listOf("pkg.ok", "pkg.next"), decoded.data.favorites.map { it.packageName })
        assertTrue(decoded.skippedMalformed)

        val encoded = FavoritesCodec.encode(
            FavoritesData(
                true,
                listOf(
                    Favorite("pkg.big", oversizedActivity, "Big", 0L),
                    Favorite("pkg.bad", "Bad\nActivity", "Bad", 0L),
                    Favorite("pkg.ok", "Main", "a".repeat(120), 0L),
                ),
            )
        )
        val fromEncode = FavoritesCodec.decode(encoded) as DecodeResult.Valid
        assertEquals(listOf("pkg.ok"), fromEncode.data.favorites.map { it.packageName })
        assertEquals(100, fromEncode.data.favorites.single().label.length)
    }
}
