package app.paper.launcher.core

import app.paper.launcher.model.AppEntry
import java.util.Locale

data class AppSection(
    val letter: Char,
    val apps: List<AppEntry>,
)

object AppAlphabet {
    const val OTHER_LETTER = '#'

    fun baseLetter(label: String): Char {
        val normalized = TextNormalizer.normalize(label).trimStart()
        if (normalized.isEmpty()) return OTHER_LETTER
        val first = normalized[0]
        return if (first in 'a'..'z') first.uppercaseChar() else OTHER_LETTER
    }

    fun groupRank(letter: Char): Int {
        val upper = letter.uppercaseChar()
        return if (upper in 'A'..'Z') (upper - 'A') + 1 else 0
    }

    fun sortKey(label: String): String = TextNormalizer.normalize(label).trim()

    fun sortApps(apps: List<AppEntry>): List<AppEntry> = apps.sortedWith(
        compareBy<AppEntry>(
            { groupRank(baseLetter(it.label)) },
            { sortKey(it.label) },
            { it.label.lowercase(Locale.ROOT) },
            { it.packageName },
            { it.activityName },
            { it.userSerial },
        )
    )

    fun group(apps: List<AppEntry>): List<AppSection> {
        val sorted = sortApps(apps)
        val sections = ArrayList<AppSection>()
        var currentLetter: Char? = null
        var currentApps = ArrayList<AppEntry>()
        for (app in sorted) {
            val letter = baseLetter(app.label)
            if (letter != currentLetter) {
                if (currentLetter != null) sections.add(AppSection(currentLetter, currentApps))
                currentLetter = letter
                currentApps = ArrayList()
            }
            currentApps.add(app)
        }
        if (currentLetter != null) sections.add(AppSection(currentLetter, currentApps))
        return sections
    }

    fun stripLetters(apps: List<AppEntry>): List<Char> = buildList {
        if (apps.any { baseLetter(it.label) == OTHER_LETTER }) add(OTHER_LETTER)
        for (ch in 'A'..'Z') add(ch)
    }

    fun targetSectionIndex(letter: Char, sections: List<AppSection>): Int? {
        if (sections.isEmpty()) return null
        val exact = sections.indexOfFirst { it.letter == letter.uppercaseChar() || (letter == OTHER_LETTER && it.letter == OTHER_LETTER) }
        if (exact >= 0) return exact
        val rank = groupRank(letter)
        val next = sections.indexOfFirst { groupRank(it.letter) > rank }
        if (next >= 0) return next
        val previous = sections.indexOfLast { groupRank(it.letter) < rank }
        return if (previous >= 0) previous else sections.lastIndex
    }
}

object LetterStripGeometry {
    fun letterAt(y: Float, top: Float, height: Float, letters: List<Char>): Char {
        if (letters.isEmpty()) return 'A'
        if (letters.size == 1) return letters[0]
        if (height <= 0f) return letters.first()
        val t = ((y - top) / height).coerceIn(0f, 1f)
        val index = kotlin.math.round(t * (letters.size - 1)).toInt().coerceIn(0, letters.size - 1)
        return letters[index]
    }
}
