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
    // Add-time limits, consistent with the decoder caps below: anything accepted here
    // always round-trips through storage without silent loss.
    const val MAX_CUSTOM_QUOTES = 500
    const val MAX_QUOTE_CHARS = 1_000
    const val MAX_ATTRIBUTION_CHARS = 200
    const val MAX_ENCODED_CHARS = 500_000

    enum class AddError(val message: String) {
        BLANK("Write a quote first."),
        TOO_MANY_QUOTES("Custom quotes are full (500). Delete one to add another."),
        TEXT_TOO_LONG("That quote is too long (1000 characters max). Shorten it and try again."),
        ATTRIBUTION_TOO_LONG("Attribution can be up to 200 characters."),
        STORE_TOO_LARGE("Your saved quotes are full. Delete one or shorten a quote to add another."),
    }

    sealed interface AddOutcome {
        data class Added(val quotes: List<MarginaliaQuote>) : AddOutcome
        data class Rejected(val error: AddError) : AddOutcome
    }

    // Invisible filler code points whose Unicode type is not FORMAT (marks, letters,
    // symbols or spacers that render as blank): combining grapheme joiner, Hangul
    // fillers/jamo fillers, halfwidth filler, and the blank Braille cell.
    private val INVISIBLE_FILLERS = intArrayOf(0x034F, 0x3164, 0x115F, 0x1160, 0xFFA0, 0x2800)

    /** True when [text] holds at least one visible character (not whitespace/format/filler only). */
    fun hasVisibleText(text: String): Boolean {
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            val type = Character.getType(codePoint)
            if (!Character.isWhitespace(codePoint) &&
                type != Character.FORMAT.toInt() &&
                type != Character.CONTROL.toInt() &&
                codePoint !in INVISIBLE_FILLERS
            ) {
                return true
            }
            index += Character.charCount(codePoint)
        }
        return false
    }

    /** Returns a trimmed quote, or null when the text has no visible characters. */
    fun normalize(text: String, attribution: String?): MarginaliaQuote? {
        val cleanText = text.trim()
        if (!hasVisibleText(cleanText)) return null
        val cleanAttribution = attribution?.trim()?.takeIf { hasVisibleText(it) }
        return MarginaliaQuote(text = cleanText, attribution = cleanAttribution)
    }

    /**
     * Validates and appends a custom quote under the storage limits above, so no
     * accepted quote can be dropped on restart. Rejections carry a quiet message.
     */
    fun addQuote(
        existing: List<MarginaliaQuote>,
        text: String,
        attribution: String?,
    ): AddOutcome {
        val quote = normalize(text, attribution)
            ?: return AddOutcome.Rejected(AddError.BLANK)
        if (existing.size >= MAX_CUSTOM_QUOTES) {
            return AddOutcome.Rejected(AddError.TOO_MANY_QUOTES)
        }
        if (quote.text.length > MAX_QUOTE_CHARS) {
            return AddOutcome.Rejected(AddError.TEXT_TOO_LONG)
        }
        if ((quote.attribution?.length ?: 0) > MAX_ATTRIBUTION_CHARS) {
            return AddOutcome.Rejected(AddError.ATTRIBUTION_TOO_LONG)
        }
        val candidate = existing + quote
        if (MarginaliaQuoteCodec.encode(candidate).length > MAX_ENCODED_CHARS) {
            return AddOutcome.Rejected(AddError.STORE_TOO_LARGE)
        }
        return AddOutcome.Added(candidate)
    }

    /** Attribution as shown on the home screen: trimmed, or null so no blank line is rendered. */
    fun attributionForDisplay(quote: MarginaliaQuote): String? =
        quote.attribution?.trim()?.takeIf { hasVisibleText(it) }

    /** Removes exactly the occurrence at [index], so duplicate texts delete one at a time. */
    fun removeAt(quotes: List<MarginaliaQuote>, index: Int): List<MarginaliaQuote> =
        if (index in quotes.indices) quotes.filterIndexed { position, _ -> position != index } else quotes

    val BUILT_IN: List<MarginaliaQuote> = listOf(
        MarginaliaQuote("There is more to life than increasing its speed.", "Mahatma Gandhi"),
        MarginaliaQuote("What stands in the way becomes the way.", "Marcus Aurelius"),
        MarginaliaQuote("We suffer more often in imagination than in reality.", "Seneca"),
        MarginaliaQuote("Nature does not hurry, yet everything is accomplished.", "Laozi"),
        MarginaliaQuote("It is not things that upset us, but our opinions about things.", "Epictetus"),
        MarginaliaQuote("He who has a why to live for can bear almost any how.", "Friedrich Nietzsche"),
        MarginaliaQuote("We are all in the gutter, but some of us are looking at the stars.", "Oscar Wilde"),
        MarginaliaQuote("The unexamined life is not worth living.", "Socrates"),
        MarginaliaQuote("Death is nothing to us.", "Epicurus"),
        MarginaliaQuote("Happiness depends upon ourselves.", "Aristotle"),
        MarginaliaQuote("All men by nature desire to know.", "Aristotle"),
        MarginaliaQuote("No man ever steps in the same river twice.", "Heraclitus"),
        MarginaliaQuote("All happy families are alike; each unhappy family is unhappy in its own way.", "Leo Tolstoy"),
        MarginaliaQuote("I am no bird; and no net ensnares me.", "Charlotte Brontë"),
        MarginaliaQuote("Simplify, simplify.", "Henry David Thoreau"),
        MarginaliaQuote("The mass of men lead lives of quiet desperation.", "Henry David Thoreau"),
        MarginaliaQuote("Trust thyself: every heart vibrates to that iron string.", "Ralph Waldo Emerson"),
        MarginaliaQuote("I celebrate myself, and sing myself.", "Walt Whitman"),
        MarginaliaQuote("Hope is the thing with feathers that perches in the soul.", "Emily Dickinson"),
        MarginaliaQuote("The soul selects her own society.", "Emily Dickinson"),
        MarginaliaQuote("Be patient toward all that is unsolved in your heart.", "Rainer Maria Rilke"),
        MarginaliaQuote("In the midst of winter, I found there was, within me, an invincible summer.", "Albert Camus"),
        MarginaliaQuote("Man is the only creature who refuses to be what he is.", "Albert Camus"),
        MarginaliaQuote("Attention is the rarest and purest form of generosity.", "Simone Weil"),
        MarginaliaQuote("Attention is the beginning of devotion.", "Mary Oliver"),
        MarginaliaQuote("I have always imagined that Paradise will be a kind of library.", "Jorge Luis Borges"),
        MarginaliaQuote("A book must be the axe for the frozen sea inside us.", "Franz Kafka"),
        MarginaliaQuote("Brevity is the soul of wit.", "William Shakespeare"),
        MarginaliaQuote("Cowards die many times before their deaths.", "William Shakespeare"),
        MarginaliaQuote("No man is an island entire of itself.", "John Donne"),
        MarginaliaQuote("A thing of beauty is a joy for ever.", "John Keats"),
        MarginaliaQuote("If winter comes, can spring be far behind?", "Percy Bysshe Shelley"),
        MarginaliaQuote("I declare after all there is no enjoyment like reading!", "Jane Austen"),
        MarginaliaQuote("What is essential is invisible to the eye.", "Antoine de Saint-Exupéry"),
        MarginaliaQuote("A sad soul can kill you quicker than a germ.", "John Steinbeck"),
        MarginaliaQuote("So we beat on, boats against the current, borne back ceaselessly into the past.", "F. Scott Fitzgerald"),
        MarginaliaQuote("If there is no struggle, there is no progress.", "Frederick Douglass"),
        MarginaliaQuote("The problem of the twentieth century is the problem of the color line.", "W. E. B. Du Bois"),
        MarginaliaQuote("Nothing can be changed until it is faced.", "James Baldwin"),
        MarginaliaQuote("Every thing would appear to man as it is, infinite.", "William Blake"),
        MarginaliaQuote("The world is too much with us.", "William Wordsworth"),
        MarginaliaQuote("Work is love made visible.", "Kahlil Gibran"),
        MarginaliaQuote("Glory be to God for dappled things.", "Gerard Manley Hopkins"),
        MarginaliaQuote("I am large, I contain multitudes.", "Walt Whitman"),
        MarginaliaQuote("Someday, perhaps, it will be pleasing to remember even these things.", "Virgil"),
        MarginaliaQuote("Difficulties strengthen the mind, as labor does the body.", "Seneca"),
        MarginaliaQuote("The soul becomes dyed with the color of its thoughts.", "Marcus Aurelius"),
        MarginaliaQuote("First say to yourself what you would be; and then do what you have to do.", "Epictetus"),
        MarginaliaQuote("My life has been full of terrible misfortunes most of which never happened.", "Michel de Montaigne"),
        MarginaliaQuote("Life can only be understood backwards; but it must be lived forwards.", "Søren Kierkegaard"),
        MarginaliaQuote("Not all those who wander are lost.", "J.R.R. Tolkien"),
        MarginaliaQuote("A classic is a book that has never finished saying what it has to say.", "Italo Calvino"),
        MarginaliaQuote("Pay attention. Be astonished. Tell about it.", "Mary Oliver"),
        MarginaliaQuote("Many are strong at the broken places.", "Ernest Hemingway"),
        MarginaliaQuote("Philosophy begins in wonder.", "Plato"),
        MarginaliaQuote("Earth's the right place for love: I don't know where it's likely to go better.", "Robert Frost"),
        MarginaliaQuote("An old pond. A frog jumps in. The sound of water.", "Matsuo Bashō"),
        MarginaliaQuote("The soil is the great connector of lives.", "Wendell Berry"),
        MarginaliaQuote("Brevity is the sister of talent.", "Anton Chekhov"),
        MarginaliaQuote("If I have seen further it is by standing on the shoulders of giants.", "Isaac Newton"),
        MarginaliaQuote("Tôi viết cuốn sách này không dành cho trẻ em. Tôi viết cho những ai từng là trẻ em.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Càng lớn tuổi, con người ta càng nói ít đi. Họ nghĩ nhiều hơn.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Khóc, đôi khi là một kiểu cười. Và ngược lại.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Nhiều người sợ nỗi buồn. Nhưng tôi không sợ, tôi chỉ sợ một cuộc sống không buồn, không vui, nói chung là nhạt nhẽo.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Thỉnh thoảng tắm mình trong dòng sông trong trẻo của tuổi thơ sẽ giúp bạn gột rửa những bụi bặm của thế giới người lớn một cách diệu kỳ.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Có hai con mèo ngồi bên cửa sổ. Một con ngồi yên, một con đổi chỗ.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Điều quan trọng nhất của tình yêu không phải là am hiểu mà là cảm nhận.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Ngồi im trong gió nghe đêm rớt.\nChợt thấy hoa vàng trên cỏ xanh.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Con người ta khóc cũng giống như trời mưa. Chỉ khi nào hết nước thì trời mới thôi mưa và chúng ta mới thôi khóc.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Hai bàn tay của ta giống như những người bạn thân, luôn chia sẻ với ta mọi vui buồn trong cuộc sống.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Tình bạn là mảnh đất phù hợp nhất để tình yêu gieo xuống hạt giống của mình.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Đi tìm tình yêu cũng phiêu lưu như tìm kho báu. Không thể biết trước cái sắp đào lên là những thỏi vàng hay chỉ là những mảnh bát vỡ.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Có những người sinh ra để ta yêu, nhưng không sinh ra để ta ở bên.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Với một trái tim tràn ngập yêu thương thì cuộc sống không bao giờ có cơ hội trở thành gánh nặng.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Có hai điều không thể bỏ lỡ trong cuộc sống: những chuyến xe cuối cùng và những người yêu ta thật lòng.", "Nguyễn Nhật Ánh"),
        MarginaliaQuote("Sông không hiểu nổi mình\nSóng tìm ra tận bể", "Xuân Quỳnh"),
        MarginaliaQuote("Chỉ có thuyền mới hiểu\nBiển mênh mông nhường nào", "Xuân Quỳnh"),
        MarginaliaQuote("Ôi con sóng nhớ bờ\nNgày đêm không ngủ được", "Xuân Quỳnh"),
        MarginaliaQuote("Lớp lớp mây cao đùn núi bạc\nChim nghiêng cánh nhỏ: bóng chiều sa", "Huy Cận"),
        MarginaliaQuote("Sóng gợn tràng giang buồn điệp điệp\nCon thuyền xuôi mái nước song song", "Huy Cận"),
        MarginaliaQuote("Mặt đất mông mênh, trời thẳm sâu\nCành tơ liễu nhỏ gợn niềm đau", "Huy Cận"),
        MarginaliaQuote("Làm sao cắt nghĩa được tình yêu\nCó nghĩa gì đâu, một buổi chiều", "Xuân Diệu"),
        MarginaliaQuote("Trái đất ba phần tư nước mắt\nĐi như giọt lệ hóa thân đi", "Xuân Diệu"),
        MarginaliaQuote("Thưa rằng: ly biệt mai sau\nLà trùng ngộ giữa hương màu Nguyên Xuân.", "Bùi Giáng"),
        MarginaliaQuote("Gió và tình yêu thổi\nTrên đất nước tôi", "Lưu Quang Vũ"),
        MarginaliaQuote("Ai biết được một mai kia thế giới\nKhông còn mình, không có những mùa hoa...", "Lưu Quang Vũ"),
        MarginaliaQuote("Sau những ngày đã đi từ sớm tinh mơ đến tối mịt mờ\nChúng ta chỉ cần một nơi để thuộc về...", "Nguyễn Phong Việt"),
    )
}

/**
 * The persisted "Next quote" offset, stored as a decimal String.
 *
 * The displayed index is `floorMod(epochDay + offset, poolSize)`, computed in
 * separately reduced parts so a hostile or huge stored offset can never overflow
 * `epochDay + offset`. [next] normalizes into `0 until poolSize`, so repeated taps
 * stay bounded forever. Bad, missing, blank or overflowing stored values fall back
 * safely to 0 (the plain daily quote).
 */
object MarginaliaOffsetPolicy {
    fun parseStored(value: String?): Long {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) return 0L
        return trimmed.toLongOrNull() ?: 0L
    }

    fun encodeStored(offset: Long, poolSize: Int): String = normalize(offset, poolSize).toString()

    /** Offset reduced into `0 until poolSize` (0 for an empty/singleton pool). */
    fun normalize(offset: Long, poolSize: Int): Long =
        if (poolSize <= 0) 0L else Math.floorMod(offset, poolSize.toLong())

    fun canAdvance(poolSize: Int): Boolean = poolSize > 1

    /** The offset after one "Next quote" tap: +1, wrapping cleanly at the pool end. */
    fun next(currentOffset: Long, poolSize: Int): Long {
        if (poolSize <= 1) return 0L
        val normalized = normalize(currentOffset, poolSize)
        return if (normalized + 1L >= poolSize.toLong()) 0L else normalized + 1L
    }

    /**
     * Index for [epochDay] plus [offset] without ever adding them raw: each part is
     * reduced mod the pool first, so even `Long.MAX_VALUE` offsets resolve safely.
     */
    fun indexFor(epochDay: Long, offset: Long, poolSize: Int): Int {
        if (poolSize <= 0) return 0
        val pool = poolSize.toLong()
        val dayPart = Math.floorMod(epochDay, pool)
        val offsetPart = Math.floorMod(offset, pool)
        return Math.floorMod(dayPart + offsetPart, pool).toInt()
    }
}

object MarginaliaSelection {
    /** The active pool: custom quotes when any exist, otherwise the built-ins. */
    fun activePool(
        customQuotes: List<MarginaliaQuote>,
        builtIn: List<MarginaliaQuote> = MarginaliaQuotes.BUILT_IN,
    ): List<MarginaliaQuote> = customQuotes.ifEmpty { builtIn }

    fun activePoolSize(
        customQuotes: List<MarginaliaQuote>,
        builtIn: List<MarginaliaQuote> = MarginaliaQuotes.BUILT_IN,
    ): Int = activePool(customQuotes, builtIn).size

    /**
     * Deterministic daily choice: custom quotes rotate by epoch day when any exist
     * (a single custom quote therefore shows immediately), otherwise the built-ins.
     * [offset] is the persisted "Next quote" offset; the index is
     * `floorMod(epochDay + offset, poolSize)`, so the quote still advances by one at
     * local midnight with a non-zero offset.
     */
    fun forEpochDay(
        epochDay: Long,
        customQuotes: List<MarginaliaQuote>,
        builtIn: List<MarginaliaQuote> = MarginaliaQuotes.BUILT_IN,
        offset: Long = 0L,
    ): MarginaliaQuote {
        val pool = activePool(customQuotes, builtIn)
        require(pool.isNotEmpty()) { "Marginalia quote pool must not be empty" }
        val index = MarginaliaOffsetPolicy.indexFor(epochDay, offset, pool.size)
        return pool[index]
    }

    fun forDate(
        date: LocalDate,
        customQuotes: List<MarginaliaQuote>,
        builtIn: List<MarginaliaQuote> = MarginaliaQuotes.BUILT_IN,
        offset: Long = 0L,
    ): MarginaliaQuote = forEpochDay(date.toEpochDay(), customQuotes, builtIn, offset)

    fun forDateTime(
        dateTime: ZonedDateTime,
        customQuotes: List<MarginaliaQuote>,
        builtIn: List<MarginaliaQuote> = MarginaliaQuotes.BUILT_IN,
        offset: Long = 0L,
    ): MarginaliaQuote = forDate(dateTime.toLocalDate(), customQuotes, builtIn, offset)
}

object MarginaliaLayoutPolicy {
    const val MAX_QUOTE_LINES = 6

    /**
     * Readable floor for the stepped-down quote size. Real quotes (built-ins and
     * ordinary customs, even with a tall header or a 200% font scale) fit above
     * this floor once the expanded allowance below is used.
     */
    const val MIN_QUOTE_FONT_SP = 15f

    /**
     * Last-resort floor, used only when a quote cannot fit the expanded allowance
     * even at [MIN_QUOTE_FONT_SP]: showing the whole quote matters more than the
     * floor, so fitting wins over readability for pathological lengths.
     */
    const val EMERGENCY_MIN_QUOTE_FONT_SP = 10f

    /**
     * Absolute floor for pathological lengths (e.g. a maximal 1000-char quote plus
     * a 200-char attribution at 200% font scale under a tall header, where even
     * 10sp measures taller than the whole inner area): sizing continues below
     * [EMERGENCY_MIN_QUOTE_FONT_SP] in fine steps — with the attribution scaled
     * proportionally by the caller — until the measured block fits the full inner
     * height, so the full text still shows instead of clipping off-screen.
     */
    const val ABSOLUTE_MIN_QUOTE_FONT_SP = 4f

    /** Step between candidate quote sizes while stepping down. */
    const val QUOTE_FONT_STEP_SP = 1f

    /**
     * Clear space kept below an expanded quote block (above the navigation inset),
     * so an expanded quote never crowds the gesture/navigation area.
     */
    const val EXPANDED_BOTTOM_CLEARANCE_DP = 48f

    /** Fraction of the below-header area the quote+attribution block may occupy. */
    const val QUOTE_HEIGHT_FRACTION = 0.40f

    /** Share of the leftover height given to the spacer above the quote block. */
    const val TOP_SPACER_WEIGHT = 0.30f

    /** The bottom-third ceiling: the quote block must finish at or above this height. */
    fun bottomThirdCeilingDp(viewportHeightDp: Float): Float = viewportHeightDp * 2f / 3f

    /**
     * Absolute bottom of a quote block of [blockHeightDp] placed with the weighted
     * spacers in an inner area of [innerHeightDp] starting at [headerBottomDp].
     */
    fun blockBottomDp(
        headerBottomDp: Float,
        innerHeightDp: Float,
        blockHeightDp: Float,
    ): Float {
        val leftover = (innerHeightDp - blockHeightDp).coerceAtLeast(0f)
        return headerBottomDp + TOP_SPACER_WEIGHT * leftover + blockHeightDp
    }

    /**
     * Largest quote-block height whose bottom stays at or above the bottom-third
     * ceiling on non-compact screens: with the weighted spacers, the block bottom is
     * `headerBottom + TOP_SPACER_WEIGHT * (inner - block) + block`, which reaches the
     * ceiling exactly at this height. Falls back to the plain fraction cap on compact
     * screens, or when the ceiling leaves no room below the header.
     */
    fun maxBlockHeightDp(
        headerBottomDp: Float,
        viewportHeightDp: Float,
        innerHeightDp: Float,
        compact: Boolean,
    ): Float {
        val fractionCap = innerHeightDp * QUOTE_HEIGHT_FRACTION
        if (compact || innerHeightDp <= 0f || viewportHeightDp <= 0f) return fractionCap
        val ceilingCap = (
            bottomThirdCeilingDp(viewportHeightDp) - headerBottomDp -
                TOP_SPACER_WEIGHT * innerHeightDp
            ) / (1f - TOP_SPACER_WEIGHT)
        return if (ceilingCap > 0f) minOf(fractionCap, ceilingCap) else fractionCap
    }

    /**
     * Expanded allowance used only when a quote does not fit at its normal size
     * within [maxBlockHeightDp]: the block may grow into the space below the
     * bottom-third ceiling, but its bottom (with the weighted spacers) still stays
     * at least [EXPANDED_BOTTOM_CLEARANCE_DP] above the navigation inset. Never
     * smaller than the preferred cap, never larger than the inner area.
     */
    fun expandedMaxBlockHeightDp(
        headerBottomDp: Float,
        viewportHeightDp: Float,
        innerHeightDp: Float,
        compact: Boolean,
        bottomInsetDp: Float,
    ): Float {
        val preferred = maxBlockHeightDp(headerBottomDp, viewportHeightDp, innerHeightDp, compact)
        if (innerHeightDp <= 0f || viewportHeightDp <= 0f) return preferred
        val expandedCeilingDp =
            viewportHeightDp - bottomInsetDp.coerceAtLeast(0f) - EXPANDED_BOTTOM_CLEARANCE_DP
        val ceilingCap = (
            expandedCeilingDp - headerBottomDp - TOP_SPACER_WEIGHT * innerHeightDp
            ) / (1f - TOP_SPACER_WEIGHT)
        val expanded = if (ceilingCap > 0f) minOf(innerHeightDp, ceilingCap) else preferred
        return maxOf(preferred, expanded).coerceAtMost(innerHeightDp)
    }

    /** Candidate sizes from [baseSp] down to [minSp] inclusive, in [stepSp] steps. */
    fun fontSizesDownTo(
        baseSp: Float,
        minSp: Float,
        stepSp: Float = QUOTE_FONT_STEP_SP,
    ): List<Float> {
        if (baseSp <= 0f) return listOf(minSp)
        if (stepSp <= 0f) return listOf(baseSp)
        if (baseSp <= minSp) return listOf(baseSp)
        val sizes = ArrayList<Float>()
        var current = baseSp
        while (current > minSp + 0.001f) {
            sizes += current
            current -= stepSp
        }
        sizes += minSp
        return sizes
    }

    /**
     * Picks the quote font size (in sp, before system font scaling) that shows the
     * whole quote with no truncation: the largest size, stepping down in small
     * steps, whose measured block height fits [preferredHeightDp] first, then the
     * [expandedHeightDp] allowance, never below [MIN_QUOTE_FONT_SP] unless a quote
     * cannot fit expanded even there — then down to
     * [EMERGENCY_MIN_QUOTE_FONT_SP], and finally, for pathological lengths that
     * still exceed the full inner height ([innerHeightDp], defaulting to the
     * expanded allowance) at that floor, in 0.5sp steps down to
     * [ABSOLUTE_MIN_QUOTE_FONT_SP] so the full text still shows. Callers scale the
     * attribution proportionally below the emergency floor (see
     * [heightAtSizeSp]). [heightAtSizeSp] measures the whole block (quote plus
     * attribution) at a candidate size; it is called at most once per distinct size.
     */
    fun chosenQuoteFontSizeSp(
        baseSp: Float,
        preferredHeightDp: Float,
        expandedHeightDp: Float,
        innerHeightDp: Float? = null,
        heightAtSizeSp: (Float) -> Float,
    ): Float {
        val base = if (baseSp > 0f) baseSp else MIN_QUOTE_FONT_SP
        val cache = HashMap<Float, Float>()
        fun heightAt(sizeSp: Float): Float =
            cache.getOrPut(sizeSp) { heightAtSizeSp(sizeSp) }
        fun firstFitting(sizes: List<Float>, allowedDp: Float): Float? =
            sizes.firstOrNull { heightAt(it) <= allowedDp }

        val readableFloor = minOf(MIN_QUOTE_FONT_SP, base)
        val readableSizes = fontSizesDownTo(base, readableFloor)
        firstFitting(readableSizes, preferredHeightDp)?.let { return it }
        val expandedAllowance = maxOf(expandedHeightDp, preferredHeightDp)
        firstFitting(readableSizes, expandedAllowance)?.let { return it }
        val emergencyFloor = minOf(EMERGENCY_MIN_QUOTE_FONT_SP, readableFloor)
        if (emergencyFloor < readableFloor) {
            val emergencySizes = fontSizesDownTo(readableFloor, emergencyFloor)
                .filter { it < readableFloor }
            firstFitting(emergencySizes, expandedAllowance)?.let { return it }
        }
        // Extreme lengths: keep stepping below the emergency floor (in finer
        // steps, with the attribution scaled by the caller) until the measured
        // block fits the full inner height — anything else would clip off-screen.
        val innerAllowance = maxOf(innerHeightDp ?: expandedAllowance, expandedAllowance)
        val absoluteFloor = minOf(ABSOLUTE_MIN_QUOTE_FONT_SP, emergencyFloor)
        val extremeSizes = fontSizesDownTo(emergencyFloor, absoluteFloor, stepSp = 0.5f)
            .filter { it < emergencyFloor }
        firstFitting(extremeSizes, innerAllowance)?.let { return it }
        return absoluteFloor
    }

    /**
     * Diagnostic line budget for the quote inside its preferred block, reserving
     * room for the attribution. The home screen itself never truncates to this
     * budget (see [chosenQuoteFontSizeSp]); it only documents the quiet layout.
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
     * Vietnamese quotes therefore stay in Dancing or Patrick (both bundled TTFs cover
     * every Vietnamese code point in the corpus) and fall back to Patrick from
     * Caveat, Reenie and Print, whose preferred hand lacks those glyphs.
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
    const val MAX_DECODED_QUOTES = MarginaliaQuotes.MAX_CUSTOM_QUOTES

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
