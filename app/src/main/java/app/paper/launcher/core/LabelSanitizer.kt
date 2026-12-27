package app.paper.launcher.core

object LabelSanitizer {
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
        return out.toString()
    }

    fun display(raw: String, fallback: String): String {
        val cleaned = sanitize(raw)
        if (cleaned.isNotEmpty()) return cleaned
        val cleanedFallback = sanitize(fallback)
        return cleanedFallback.ifEmpty { "App" }
    }
}
