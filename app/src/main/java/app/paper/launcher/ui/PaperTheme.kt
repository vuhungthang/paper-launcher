package app.paper.launcher.ui

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import app.paper.launcher.R
import app.paper.launcher.core.LetteringPolicy
import app.paper.launcher.core.LetteringRole
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.StyleSetting
import java.util.concurrent.ConcurrentHashMap

data class PaperLook(
    val background: Color,
    val ink: Color,
    val accent: Color,
    val dark: Boolean,
    val mono: Boolean,
    val dateWeight: Int,
    val appWeight: Int,
    val appTrackingEm: Float,
    val alphabetLetterAlpha: Float,
    val alphabetNearAlpha: Float,
    val selectedLetterWeight: Int,
    val selectedLetterSizeDp: Float,
    val letterSizeDp: Float,
    val headingAlpha: Float,
    val thumbColor: Color,
    val grain: Boolean,
)

object PaperLooks {
    private val PaperLight = PaperLook(
        background = Color(0xFFEFECE5),
        ink = Color(0xFF292824),
        accent = Color(0xFFBC593D),
        dark = false,
        mono = false,
        dateWeight = 450,
        appWeight = 500,
        appTrackingEm = -0.01f,
        alphabetLetterAlpha = 0.45f,
        alphabetNearAlpha = 0.28f,
        selectedLetterWeight = 600,
        selectedLetterSizeDp = 16.0f,
        letterSizeDp = 11.4f,
        headingAlpha = 0.72f,
        thumbColor = Color(0xFFBC593D).copy(alpha = 0.07f),
        grain = true,
    )

    private val PaperDark = PaperLook(
        background = Color(0xFF171614),
        ink = Color(0xFFEDE6DA),
        accent = Color(0xFFC9954C),
        dark = true,
        mono = false,
        dateWeight = 400,
        appWeight = 450,
        appTrackingEm = 0.002f,
        alphabetLetterAlpha = 0.5f,
        alphabetNearAlpha = 0.28f,
        selectedLetterWeight = 600,
        selectedLetterSizeDp = 16.0f,
        letterSizeDp = 11.4f,
        headingAlpha = 0.72f,
        thumbColor = Color(0xFFC9954C).copy(alpha = 0.05f),
        grain = true,
    )

    private val MonoWhite = PaperLook(
        background = Color(0xFFFFFFFF),
        ink = Color(0xFF000000),
        accent = Color(0xFF000000),
        dark = false,
        mono = true,
        dateWeight = 450,
        appWeight = 500,
        appTrackingEm = -0.01f,
        alphabetLetterAlpha = 0.5f,
        alphabetNearAlpha = 0.3f,
        selectedLetterWeight = 700,
        selectedLetterSizeDp = 16.8f,
        letterSizeDp = 11.4f,
        headingAlpha = 0.72f,
        thumbColor = Color(0x0D000000),
        grain = false,
    )

    private val MonoBlack = PaperLook(
        background = Color(0xFF000000),
        ink = Color(0xFFFFFFFF),
        accent = Color(0xFFFFFFFF),
        dark = true,
        mono = true,
        dateWeight = 400,
        appWeight = 400,
        appTrackingEm = 0.002f,
        alphabetLetterAlpha = 0.5f,
        alphabetNearAlpha = 0.3f,
        selectedLetterWeight = 700,
        selectedLetterSizeDp = 16.8f,
        letterSizeDp = 11.4f,
        headingAlpha = 0.72f,
        thumbColor = Color(0x0FFFFFFF),
        grain = false,
    )

    const val secondaryInkAlpha = 0.72f

    fun forLook(style: StyleSetting, dark: Boolean): PaperLook = when (style) {
        StyleSetting.PAPER -> if (dark) PaperDark else PaperLight
        StyleSetting.MONO -> if (dark) MonoBlack else MonoWhite
    }
}

object PaperFonts {
    val Inter: FontFamily = FontFamily(
        Font(R.font.inter_400, FontWeight(400)),
        Font(R.font.inter_450, FontWeight(450)),
        Font(R.font.inter_500, FontWeight(500)),
        Font(R.font.inter_600, FontWeight(600)),
        Font(R.font.inter_700, FontWeight(700)),
    )

    val Newsreader: FontFamily = FontFamily(
        Font(R.font.newsreader_400, FontWeight(400), FontStyle.Normal),
        Font(R.font.newsreader_450, FontWeight(450), FontStyle.Normal),
        Font(R.font.newsreader_italic_400, FontWeight(400), FontStyle.Italic),
    )

    private val PatrickHand: FontFamily by lazy {
        FontFamily(Font(R.font.patrick_hand_regular, FontWeight(400), FontStyle.Normal, FontLoadingStrategy.Blocking))
    }
    private val DancingScript: FontFamily by lazy {
        FontFamily(Font(R.font.dancing_script_wght, FontWeight(400), FontStyle.Normal, FontLoadingStrategy.Blocking))
    }
    private val Caveat: FontFamily by lazy {
        FontFamily(Font(R.font.caveat_wght, FontWeight(400), FontStyle.Normal, FontLoadingStrategy.Blocking))
    }
    private val ReenieBeanie: FontFamily by lazy {
        FontFamily(Font(R.font.reenie_beanie, FontWeight(400), FontStyle.Normal, FontLoadingStrategy.Blocking))
    }

    fun resourceId(style: LetteringStyle): Int? = when (style) {
        LetteringStyle.PRINT -> null
        LetteringStyle.PATRICK -> R.font.patrick_hand_regular
        LetteringStyle.DANCING -> R.font.dancing_script_wght
        LetteringStyle.CAVEAT -> R.font.caveat_wght
        LetteringStyle.REENIE -> R.font.reenie_beanie
    }

    private val typefaces = ConcurrentHashMap<LetteringStyle, Typeface>()
    private val printDayTypeface = ConcurrentHashMap<String, Typeface>()

    fun typeface(context: Context, style: LetteringStyle): Typeface? {
        val id = resourceId(style) ?: return null
        typefaces[style]?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: return null
        typefaces[style] = loaded
        return loaded
    }

    fun printDayTypeface(context: Context): Typeface? {
        printDayTypeface["inter600"]?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context, R.font.inter_600) }.getOrNull()
            ?: return null
        printDayTypeface["inter600"] = loaded
        return loaded
    }

    fun lettering(style: LetteringStyle): FontFamily = when (style) {
        LetteringStyle.PRINT -> Inter
        LetteringStyle.PATRICK -> PatrickHand
        LetteringStyle.DANCING -> DancingScript
        LetteringStyle.CAVEAT -> Caveat
        LetteringStyle.REENIE -> ReenieBeanie
    }
}

object PaperType {
    private val dateLineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
        mode = LineHeightStyle.Mode.Fixed,
    )

    /**
     * Scales a base text size in rendered pixels, then converts the target back with the
     * active density/font-scale converter. This keeps 0.8x meaning 0.8x pixels even when
     * Android applies non-linear large-text scaling; factor 1 keeps the original exactly.
     */
    fun fittedSp(density: Density, baseSp: Float, fitFactor: Float): Float {
        if (fitFactor == 1f) return baseSp
        val basePx = with(density) { baseSp.sp.toPx() }
        return with(density) { (basePx * fitFactor).toSp().value }
    }

    // 1.14em at 35.1sp is 105.04px at 420dpi; Compose rounds line boxes up, so trim
    // 0.02sp to keep the home date at the design's 105px line box.
    private fun dateLineHeight(size: Float) = (size * 1.14f - 0.02f).sp

    fun date(look: PaperLook, compact: Boolean): TextStyle {
        val size = if (compact) 29.0f else 35.1f
        return TextStyle(
            fontFamily = PaperFonts.Newsreader,
            fontWeight = FontWeight(look.dateWeight),
            fontSize = size.sp,
            lineHeight = dateLineHeight(size),
            lineHeightStyle = dateLineHeightStyle,
            letterSpacing = (-0.01f).em,
            color = look.ink,
        )
    }

    fun dateItalic(look: PaperLook, size: Float): TextStyle = TextStyle(
        fontFamily = PaperFonts.Newsreader,
        fontWeight = FontWeight(400),
        fontStyle = FontStyle.Italic,
        fontSize = size.sp,
        lineHeight = dateLineHeight(size),
        lineHeightStyle = dateLineHeightStyle,
        letterSpacing = (-0.01f).em,
        color = look.ink,
    )

    fun app(
        look: PaperLook,
        size: Float,
        alpha: Float = 1f,
        lineHeightSp: Float? = null,
    ): TextStyle = TextStyle(
        fontFamily = PaperFonts.Inter,
        fontWeight = FontWeight(look.appWeight),
        fontSize = size.sp,
        lineHeight = (lineHeightSp ?: (size * 1.15f)).sp,
        letterSpacing = look.appTrackingEm.em,
        color = look.ink.copy(alpha = alpha),
    )

    fun secondary(look: PaperLook, size: Float = 15f, weight: Int = 400): TextStyle = TextStyle(
        fontFamily = PaperFonts.Inter,
        fontWeight = FontWeight(weight),
        fontSize = size.sp,
        lineHeight = (size * 1.3f).sp,
        color = look.ink.copy(alpha = PaperLooks.secondaryInkAlpha),
    )

    fun sectionLabel(look: PaperLook): TextStyle = TextStyle(
        fontFamily = PaperFonts.Inter,
        fontWeight = FontWeight(600),
        fontSize = 9.9.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.18f.em,
        color = look.ink.copy(alpha = look.headingAlpha),
    )

    fun lettering(
        look: PaperLook,
        style: LetteringStyle,
        size: Float,
        alpha: Float = 1f,
        weight: Int = 400,
        role: LetteringRole = LetteringRole.WORD,
        lineHeightSp: Float? = null,
        resolvedSizeSp: Float? = null,
        textAlign: TextAlign = TextAlign.Start,
    ): TextStyle {
        val metrics = LetteringPolicy.metrics(style)
        val scaledSize = resolvedSizeSp ?: (size * LetteringPolicy.scale(style, role))
        return TextStyle(
            fontFamily = PaperFonts.lettering(style),
            fontWeight = FontWeight(weight),
            fontSize = scaledSize.sp,
            lineHeight = (lineHeightSp ?: (scaledSize * metrics.lineHeightFactor)).sp,
            lineHeightStyle = dateLineHeightStyle,
            color = look.ink.copy(alpha = alpha),
            textAlign = textAlign,
        )
    }
}
