package app.paper.launcher.core

import java.time.LocalDate
import java.time.ZonedDateTime

enum class HomeMode(val stored: String) {
    FAVORITES("favorites"),
    MARGINALIA("marginalia");

    companion object {
        val DEFAULT = FAVORITES

        fun fromStored(value: String?): HomeMode =
            entries.firstOrNull { it.stored.equals(value?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

object HomeModePolicy {
    fun showsFavorites(mode: HomeMode): Boolean = mode == HomeMode.FAVORITES

    fun showsMarginalia(mode: HomeMode): Boolean = mode == HomeMode.MARGINALIA

    /**
     * Favorites stay stored untouched in Marginalia mode; this only decides what the
     * home screen renders, so switching back restores the same list.
     */
    fun <T> visibleFavorites(mode: HomeMode, favorites: List<T>): List<T> =
        if (showsFavorites(mode)) favorites else emptyList()
}

data class MarginaliaQuote(
    val text: String,
    val attribution: String? = null,
)

object MarginaliaQuotes {
    /** Returns a trimmed quote, or null when the text is blank. Blank attribution becomes null. */
    fun normalize(text: String, attribution: String?): MarginaliaQuote? {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return null
        val cleanAttribution = attribution?.trim()?.takeIf { it.isNotEmpty() }
        return MarginaliaQuote(text = cleanText, attribution = cleanAttribution)
    }

    /** Attribution as shown on the home screen: trimmed, or null so no blank line is rendered. */
    fun attributionForDisplay(quote: MarginaliaQuote): String? =
        quote.attribution?.trim()?.takeIf { it.isNotEmpty() }

    /** Removes exactly the occurrence at [index], so duplicate texts delete one at a time. */
    fun removeAt(quotes: List<MarginaliaQuote>, index: Int): List<MarginaliaQuote> =
        if (index in quotes.indices) quotes.filterIndexed { position, _ -> position != index } else quotes

    val BUILT_IN: List<MarginaliaQuote> = listOf(
        MarginaliaQuote("There is more to life than increasing its speed.", "Mahatma Gandhi"),
        MarginaliaQuote("The impediment to action advances action. What stands in the way becomes the way.", "Marcus Aurelius"),
        MarginaliaQuote("We suffer more often in imagination than in reality.", "Seneca"),
        MarginaliaQuote("Nature does not hurry, yet everything is accomplished.", "Laozi"),
        MarginaliaQuote("It is not things that upset us, but our opinions about things.", "Epictetus"),
        MarginaliaQuote("He who has a why to live can bear almost any how.", "Friedrich Nietzsche"),
        MarginaliaQuote("That which does not kill us makes us stronger.", "Friedrich Nietzsche"),
        MarginaliaQuote("The unexamined life is not worth living.", "Socrates"),
        MarginaliaQuote("The only true wisdom is in knowing you know nothing.", "Socrates"),
        MarginaliaQuote("Happiness depends upon ourselves.", "Aristotle"),
        MarginaliaQuote("Knowing yourself is the beginning of all wisdom.", "Aristotle"),
        MarginaliaQuote("No man ever steps in the same river twice.", "Heraclitus"),
        MarginaliaQuote("Everything has beauty, but not everyone sees it.", "Confucius"),
        MarginaliaQuote("What we think, we become.", "Buddha"),
        MarginaliaQuote("Simplify, simplify.", "Henry David Thoreau"),
        MarginaliaQuote("The mass of men lead lives of quiet desperation.", "Henry David Thoreau"),
        MarginaliaQuote("Trust thyself: every heart vibrates to that iron string.", "Ralph Waldo Emerson"),
        MarginaliaQuote("I celebrate myself, and sing myself.", "Walt Whitman"),
        MarginaliaQuote("Hope is the thing with feathers that perches in the soul.", "Emily Dickinson"),
        MarginaliaQuote("The soul selects her own society.", "Emily Dickinson"),
        MarginaliaQuote("Be patient toward all that is unsolved in your heart and try to love the questions themselves.", "Rainer Maria Rilke"),
        MarginaliaQuote("In the midst of winter, I found there was, within me, an invincible summer.", "Albert Camus"),
        MarginaliaQuote("Man is the only creature who refuses to be what he is.", "Albert Camus"),
        MarginaliaQuote("Attention is the rarest and purest form of generosity.", "Simone Weil"),
        MarginaliaQuote("Attention is the beginning of devotion.", "Mary Oliver"),
        MarginaliaQuote("I have always imagined that Paradise will be a kind of library.", "Jorge Luis Borges"),
        MarginaliaQuote("A book must be the axe for the frozen sea inside us.", "Franz Kafka"),
        MarginaliaQuote("Brevity is the soul of wit.", "William Shakespeare"),
        MarginaliaQuote("Cowards die many times before their death; the valiant never taste of death but once.", "William Shakespeare"),
        MarginaliaQuote("No man is an island entire of itself.", "John Donne"),
        MarginaliaQuote("A thing of beauty is a joy for ever.", "John Keats"),
        MarginaliaQuote("If winter comes, can spring be far behind?", "Percy Bysshe Shelley"),
        MarginaliaQuote("Even the darkest night will end and the sun will rise.", "Victor Hugo"),
        MarginaliaQuote("What is essential is invisible to the eye.", "Antoine de Saint-Exupéry"),
        MarginaliaQuote("And now that you don't have to be perfect, you can be good.", "John Steinbeck"),
        MarginaliaQuote("So we beat on, boats against the current, borne back ceaselessly into the past.", "F. Scott Fitzgerald"),
        MarginaliaQuote("If there is no struggle, there is no progress.", "Frederick Douglass"),
        MarginaliaQuote("Once you learn to read, you will be forever free.", "Frederick Douglass"),
        MarginaliaQuote("Not everything that is faced can be changed, but nothing can be changed until it is faced.", "James Baldwin"),
        MarginaliaQuote("The wound is the place where the Light enters you.", "Rumi"),
        MarginaliaQuote("Wherever you stand, be the soul of that place.", "Rumi"),
        MarginaliaQuote("Work is love made visible.", "Kahlil Gibran"),
        MarginaliaQuote("Faith is the bird that feels the light and sings when the dawn is still dark.", "Rabindranath Tagore"),
        MarginaliaQuote("Do not seek to follow in the footsteps of the wise. Seek what they sought.", "Matsuo Basho"),
        MarginaliaQuote("Fortune favors the bold.", "Virgil"),
        MarginaliaQuote("Difficulties strengthen the mind, as labor does the body.", "Seneca"),
        MarginaliaQuote("The soul becomes dyed with the color of its thoughts.", "Marcus Aurelius"),
        MarginaliaQuote("First say to yourself what you would be; and then do what you have to do.", "Epictetus"),
        MarginaliaQuote("My life has been full of terrible misfortunes most of which never happened.", "Michel de Montaigne"),
        MarginaliaQuote("Life can only be understood backwards; but it must be lived forwards.", "Søren Kierkegaard"),
        MarginaliaQuote("Not all those who wander are lost.", "J.R.R. Tolkien"),
        MarginaliaQuote("A classic is a book that has never finished saying what it has to say.", "Italo Calvino"),
        MarginaliaQuote("Whoever is happy will make others happy too.", "Anne Frank"),
        MarginaliaQuote("The world breaks everyone, and afterward, many are strong at the broken places.", "Ernest Hemingway"),
        MarginaliaQuote("Wise men speak because they have something to say; fools because they have to say something.", "Plato"),
        MarginaliaQuote("The soul would have no rainbow if the eyes had no tears."),
        MarginaliaQuote("Fall seven times and stand up eight.", "Japanese proverb"),
        MarginaliaQuote("The soil is the great connector of lives.", "Wendell Berry"),
        MarginaliaQuote("A house without books is like a room without a soul.", "Cicero"),
        MarginaliaQuote("If I have seen further it is by standing on the shoulders of giants.", "Isaac Newton"),
    )
}

object MarginaliaSelection {
    /**
     * Deterministic daily choice: custom quotes rotate by epoch day when any exist
     * (a single custom quote therefore shows immediately), otherwise the built-ins.
     */
    fun forEpochDay(
        epochDay: Long,
        customQuotes: List<MarginaliaQuote>,
        builtIn: List<MarginaliaQuote> = MarginaliaQuotes.BUILT_IN,
    ): MarginaliaQuote {
        val pool = customQuotes.ifEmpty { builtIn }
        require(pool.isNotEmpty()) { "Marginalia quote pool must not be empty" }
        val index = Math.floorMod(epochDay, pool.size.toLong()).toInt()
        return pool[index]
    }

    fun forDate(
        date: LocalDate,
        customQuotes: List<MarginaliaQuote>,
        builtIn: List<MarginaliaQuote> = MarginaliaQuotes.BUILT_IN,
    ): MarginaliaQuote = forEpochDay(date.toEpochDay(), customQuotes, builtIn)

    fun forDateTime(
        dateTime: ZonedDateTime,
        customQuotes: List<MarginaliaQuote>,
        builtIn: List<MarginaliaQuote> = MarginaliaQuotes.BUILT_IN,
    ): MarginaliaQuote = forDate(dateTime.toLocalDate(), customQuotes, builtIn)
}

object MarginaliaLayoutPolicy {
    const val MAX_QUOTE_LINES = 8

    /**
     * Line budget for the quote inside its capped block, reserving room for the
     * attribution so neither clips at large font scales. Always between 1 and
     * [MAX_QUOTE_LINES]; excess text ellipsises instead of overflowing.
     */
    fun quoteMaxLines(
        availableHeightDp: Float,
        quoteLineHeightDp: Float,
        attributionReservedDp: Float = 0f,
    ): Int {
        if (availableHeightDp <= 0f || quoteLineHeightDp <= 0f) return 1
        val usable = (availableHeightDp - attributionReservedDp.coerceAtLeast(0f))
            .coerceAtLeast(quoteLineHeightDp)
        return (usable / quoteLineHeightDp).toInt().coerceIn(1, MAX_QUOTE_LINES)
    }
}

object MarginaliaPaperLettering {
    /**
     * Handwriting for a Paper-style quote: the user's chosen hand where it can set the
     * text, Caveat when the user chose Print, Patrick as the next hand, else Print.
     */
    fun forQuote(chosen: LetteringStyle, quoteText: String): LetteringStyle {
        val preferred = if (chosen == LetteringStyle.PRINT) LetteringStyle.CAVEAT else chosen
        return when {
            LetteringPolicy.supports(preferred, quoteText) -> preferred
            LetteringPolicy.supports(LetteringStyle.PATRICK, quoteText) -> LetteringStyle.PATRICK
            else -> LetteringStyle.PRINT
        }
    }
}

/**
 * Tolerant one-line-per-quote storage for SharedPreferences: a `v1` header, then
 * tab-separated escaped fields. Malformed lines are skipped on decode.
 */
object MarginaliaQuoteCodec {
    private const val HEADER = "v1"
    private const val SEPARATOR = '\t'

    /** Recovery bound for corrupt/hostile stored values: beyond this, fall back to built-ins. */
    const val MAX_STORED_CHARS = 1_000_000
    const val MAX_DECODED_QUOTES = 500

    fun encode(quotes: List<MarginaliaQuote>): String = buildString {
        append(HEADER).append('\n')
        for (quote in quotes) {
            append(escape(quote.text))
            append(SEPARATOR)
            append(escape(quote.attribution.orEmpty()))
            append('\n')
        }
    }

    fun decode(stored: String?): List<MarginaliaQuote> =
        runCatching { decodeStored(stored) }.getOrDefault(emptyList())

    private fun decodeStored(stored: String?): List<MarginaliaQuote> {
        if (stored.isNullOrEmpty() || stored.length > MAX_STORED_CHARS) return emptyList()
        val lines = stored.split('\n')
        if (lines.firstOrNull() != HEADER) return emptyList()
        val quotes = ArrayList<MarginaliaQuote>()
        for (line in lines.drop(1)) {
            if (quotes.size >= MAX_DECODED_QUOTES) break
            if (line.isEmpty()) continue
            val parts = line.split(SEPARATOR)
            if (parts.size != 2) continue
            val quote = MarginaliaQuotes.normalize(
                text = unescape(parts[0]),
                attribution = unescape(parts[1]),
            ) ?: continue
            quotes.add(quote)
        }
        return quotes
    }

    private fun escape(value: String): String = buildString {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private fun unescape(value: String): String = buildString {
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            if (ch == '\\' && index + 1 < value.length) {
                when (value[index + 1]) {
                    'n' -> append('\n')
                    'r' -> append('\r')
                    't' -> append('\t')
                    '\\' -> append('\\')
                    else -> append(value[index + 1])
                }
                index += 2
            } else {
                append(ch)
                index++
            }
        }
    }
}
