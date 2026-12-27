package app.paper.launcher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.paper.launcher.R
import app.paper.launcher.core.StyleSetting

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

@OptIn(ExperimentalTextApi::class)
object PaperFonts {
    private fun interFont(weight: Int): Font = Font(
        resId = R.font.inter_vf,
        weight = FontWeight(weight),
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.Setting("opsz", 27f),
        ),
    )

    private fun newsreaderFont(weight: Int, style: FontStyle): Font = Font(
        resId = if (style == FontStyle.Italic) R.font.newsreader_italic_vf else R.font.newsreader_vf,
        weight = FontWeight(weight),
        style = style,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.Setting("opsz", 44f),
        ),
    )

    val Inter: FontFamily = FontFamily(
        interFont(400),
        interFont(450),
        interFont(500),
        interFont(600),
        interFont(700),
    )

    val Newsreader: FontFamily = FontFamily(
        newsreaderFont(400, FontStyle.Normal),
        newsreaderFont(450, FontStyle.Normal),
        newsreaderFont(500, FontStyle.Normal),
        newsreaderFont(400, FontStyle.Italic),
        newsreaderFont(450, FontStyle.Italic),
    )
}

object PaperType {
    fun date(look: PaperLook, compact: Boolean): TextStyle {
        val size = if (compact) 29.0f else 35.1f
        return TextStyle(
            fontFamily = PaperFonts.Newsreader,
            fontWeight = FontWeight(look.dateWeight),
            fontSize = size.sp,
            lineHeight = (size * 1.14f).sp,
            letterSpacing = (-0.01f).em,
            color = look.ink,
        )
    }

    fun dateItalic(look: PaperLook, size: Float): TextStyle = TextStyle(
        fontFamily = PaperFonts.Newsreader,
        fontWeight = FontWeight(400),
        fontStyle = FontStyle.Italic,
        fontSize = size.sp,
        lineHeight = (size * 1.14f).sp,
        letterSpacing = (-0.01f).em,
        color = look.ink,
    )

    fun app(look: PaperLook, size: Float, alpha: Float = 1f): TextStyle = TextStyle(
        fontFamily = PaperFonts.Inter,
        fontWeight = FontWeight(look.appWeight),
        fontSize = size.sp,
        lineHeight = (size * 1.15f).sp,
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
}
