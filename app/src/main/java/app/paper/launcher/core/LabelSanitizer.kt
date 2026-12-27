package app.paper.launcher.core

object LabelSanitizer {
    const val MAX_CODE_POINTS = 100
    private const val ZERO_WIDTH_NON_JOINER = 0x200C
    private const val ZERO_WIDTH_JOINER = 0x200D

    fun sanitize(raw: String): String {
        if (raw.isEmpty()) return ""
        val out = StringBuilder(raw.length)
        var pendingSpace = false
        var index = 0
        while (index < raw.length) {
            val cp = raw.codePointAt(index)
            index += Character.charCount(cp)
            val type = Character.getType(cp)
            if (type == Character.LINE_SEPARATOR.toInt() ||
                type == Character.PARAGRAPH_SEPARATOR.toInt() ||
                Character.isWhitespace(cp) ||
                Character.isSpaceChar(cp)
            ) {
                pendingSpace = out.isNotEmpty()
                continue
            }
            if (cp == ZERO_WIDTH_JOINER || cp == ZERO_WIDTH_NON_JOINER) {
                if (out.isNotEmpty()) {
                    if (pendingSpace) {
                        out.append(' ')
                        pendingSpace = false
                    }
                    out.appendCodePoint(cp)
                }
                continue
            }
            if (type == Character.CONTROL.toInt() ||
                type == Character.FORMAT.toInt() ||
                type == Character.SURROGATE.toInt()
            ) {
                continue
            }
            if (pendingSpace) {
                out.append(' ')
                pendingSpace = false
            }
            out.appendCodePoint(cp)
        }
        return capCodePoints(out.toString())
    }

    fun display(raw: String, fallback: String): String {
        val cleaned = sanitize(raw)
        if (cleaned.isNotEmpty()) return cleaned
        val cleanedFallback = sanitize(fallback)
        return cleanedFallback.ifEmpty { "App" }
    }

    private fun capCodePoints(text: String): String {
        if (text.codePointCount(0, text.length) <= MAX_CODE_POINTS) return text
        var end = text.offsetByCodePoints(0, MAX_CODE_POINTS)
        while (end > 0) {
            val cp = text.codePointBefore(end)
            if (cp == ' '.code || cp == ZERO_WIDTH_JOINER || cp == ZERO_WIDTH_NON_JOINER) {
                end -= Character.charCount(cp)
            } else {
                break
            }
        }
        return text.substring(0, end)
    }
}
