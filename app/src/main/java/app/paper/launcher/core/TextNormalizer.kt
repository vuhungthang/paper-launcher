package app.paper.launcher.core

import java.text.Normalizer
import java.util.Locale

object TextNormalizer {
    private val specialLatin = mapOf(
        'đ' to "d",
        'ð' to "d",
        'ø' to "o",
        'ł' to "l",
        'æ' to "ae",
        'œ' to "oe",
        'ß' to "ss",
        'þ' to "th",
        'ı' to "i",
    )

    fun normalize(text: String): String {
        if (text.isEmpty()) return ""
        val lower = text.lowercase(Locale.ROOT)
        val special = buildString(lower.length) {
            for (ch in lower) {
                val mapped = specialLatin[ch]
                if (mapped != null) append(mapped) else append(ch)
            }
        }
        val decomposed = Normalizer.normalize(special, Normalizer.Form.NFD)
        val out = StringBuilder(decomposed.length)
        for (ch in decomposed) {
            when (Character.getType(ch)) {
                Character.NON_SPACING_MARK.toInt(),
                Character.COMBINING_SPACING_MARK.toInt(),
                Character.ENCLOSING_MARK.toInt(),
                -> continue
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    fun collapseSpaces(text: String): String {
        val out = StringBuilder(text.length)
        var lastWasSpace = false
        for (ch in text) {
            if (ch.isWhitespace()) {
                if (!lastWasSpace && out.isNotEmpty()) out.append(' ')
                lastWasSpace = true
            } else {
                out.append(ch)
                lastWasSpace = false
            }
        }
        if (out.isNotEmpty() && out[out.length - 1] == ' ') out.setLength(out.length - 1)
        return out.toString()
    }
}
