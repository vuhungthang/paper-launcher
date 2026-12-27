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

    fun sortApps(apps: List<AppEntry>): List<AppEntry> = apps.sortedWith(compareBySafe())

    private fun compareBySafe(): Comparator<AppEntry> = Comparator { left, right ->
        val leftLabel = left.displayLabel
        val rightLabel = right.displayLabel
        var result = groupRank(baseLetter(leftLabel)).compareTo(groupRank(baseLetter(rightLabel)))
        if (result != 0) return@Comparator result
        result = sortKey(leftLabel).compareTo(sortKey(rightLabel))
        if (result != 0) return@Comparator result
        result = leftLabel.lowercase(Locale.ROOT).compareTo(rightLabel.lowercase(Locale.ROOT))
        if (result != 0) return@Comparator result
        result = left.packageName.compareTo(right.packageName)
        if (result != 0) return@Comparator result
        result = left.activityName.compareTo(right.activityName)
        if (result != 0) return@Comparator result
        left.userSerial.compareTo(right.userSerial)
    }

    fun group(apps: List<AppEntry>): List<AppSection> {
        val sorted = sortApps(apps)
        val sections = ArrayList<AppSection>()
        var currentLetter: Char? = null
        var currentApps = ArrayList<AppEntry>()
        for (app in sorted) {
            val letter = baseLetter(app.displayLabel)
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
        if (apps.any { baseLetter(it.displayLabel) == OTHER_LETTER }) add(OTHER_LETTER)
        for (ch in 'A'..'Z') add(ch)
    }

    fun targetSectionIndex(letter: Char, sections: List<AppSection>): Int? {
        if (sections.isEmpty()) return null
        val normalized = letter.uppercaseChar()
        val exact = sections.indexOfFirst { section ->
            if (normalized == OTHER_LETTER) section.letter == OTHER_LETTER else section.letter == normalized
        }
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
