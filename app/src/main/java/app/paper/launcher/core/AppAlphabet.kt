package app.paper.launcher.core

import app.paper.launcher.model.AppEntry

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

    fun sortApps(apps: List<AppEntry>): List<AppEntry> = sortPrepared(apps)

    fun sortPrepared(apps: List<AppEntry>): List<AppEntry> = apps.sortedWith(comparePrepared())

    internal fun comparePrepared(): Comparator<AppEntry> = Comparator { left, right ->
        var result = groupRank(left.baseLetter).compareTo(groupRank(right.baseLetter))
        if (result != 0) return@Comparator result
        result = left.sortKey.compareTo(right.sortKey)
        if (result != 0) return@Comparator result
        result = left.lowerDisplayLabel.compareTo(right.lowerDisplayLabel)
        if (result != 0) return@Comparator result
        result = left.packageName.compareTo(right.packageName)
        if (result != 0) return@Comparator result
        result = left.activityName.compareTo(right.activityName)
        if (result != 0) return@Comparator result
        left.userSerial.compareTo(right.userSerial)
    }

    fun group(apps: List<AppEntry>): List<AppSection> = groupSorted(sortPrepared(apps))

    fun groupSorted(sortedApps: List<AppEntry>): List<AppSection> {
        val sections = ArrayList<AppSection>()
        var currentLetter: Char? = null
        var currentApps = ArrayList<AppEntry>()
        for (app in sortedApps) {
            val letter = app.baseLetter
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
        if (apps.any { it.baseLetter == OTHER_LETTER }) add(OTHER_LETTER)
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
    const val PAD_DP = 7.6f

    data class StripLayout(
        val baseLetterDp: Float,
        val selectedLetterDp: Float,
        val centersDp: FloatArray,
    ) {
        fun letterAt(yDp: Float, letters: List<Char>): Char {
            if (letters.isEmpty()) return 'A'
            if (letters.size == 1 || centersDp.isEmpty()) return letters[0]
            var bestIndex = 0
            var bestDistance = Float.MAX_VALUE
            val count = minOf(letters.size, centersDp.size)
            for (index in 0 until count) {
                val distance = kotlin.math.abs(yDp - centersDp[index])
                if (distance < bestDistance) {
                    bestDistance = distance
                    bestIndex = index
                }
            }
            return letters[bestIndex.coerceIn(0, letters.lastIndex)]
        }
    }

    fun layout(
        stripHeightDp: Float,
        letters: List<Char>,
        selectedIndex: Int,
        maxLetterDp: Float,
        maxSelectedDp: Float,
        padDp: Float = PAD_DP,
    ): StripLayout {
        if (letters.isEmpty()) return StripLayout(0f, 0f, FloatArray(0))
        val count = letters.size
        val selected = selectedIndex.coerceIn(0, count - 1)
        val usable = (stripHeightDp - 2f * padDp).coerceAtLeast(0f)
        val fitDp = ((stripHeightDp - 18f) / count) * 0.92f
        val rawBase = minOf(maxLetterDp, fitDp.coerceAtLeast(0f))
        val rawSelected = minOf(maxSelectedDp, (fitDp * 1.4f).coerceAtLeast(0f))
        val rawTotal = (count - 1) * rawBase + rawSelected
        val scale = if (rawTotal > usable && rawTotal > 0f) usable / rawTotal else 1f
        val base = rawBase * scale
        val selectedDp = rawSelected * scale
        val total = (count - 1) * base + selectedDp
        val gap = if (count > 1) ((usable - total).coerceAtLeast(0f)) / (count - 1) else 0f
        val centers = FloatArray(count)
        var cursor = padDp
        for (index in 0 until count) {
            val height = if (index == selected) selectedDp else base
            centers[index] = cursor + height / 2f
            cursor += height + gap
        }
        return StripLayout(base, selectedDp, centers)
    }
}
