package app.paper.launcher.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import app.paper.launcher.core.LetteringRole
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.MarginaliaPaperLettering
import app.paper.launcher.core.MarginaliaLayoutPolicy
import app.paper.launcher.core.MarginaliaQuote
import app.paper.launcher.core.MarginaliaQuotes

/**
 * The daily quote, left-aligned slightly below the optical centre with the bottom
 * third left empty. No quotation marks, shuffle or flourishes. Long quotes are
 * capped in height above the bottom third and ellipsised rather than overflowing.
 */
@Composable
fun MarginaliaContent(
    quote: MarginaliaQuote,
    look: PaperLook,
    lettering: LetteringStyle,
    compact: Boolean,
    viewportHeightDp: Float,
    startPad: androidx.compose.ui.unit.Dp,
    endPad: androidx.compose.ui.unit.Dp,
    bottomInset: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    // No pointer handlers here: BasicText only, so the home root keeps swipe-up,
    // edge-alphabet, header tap/long-press and Back/Home gestures everywhere.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        // This box fills the area below the header, so the header bottom is the
        // viewport height minus this box's height. The block cap is derived from
        // the bottom-third ceiling so header + spacers + block always ends above it.
        val innerHeightDp = (maxHeight.value - bottomInset.value).coerceAtLeast(0f)
        val headerBottomDp = (viewportHeightDp - maxHeight.value).coerceAtLeast(0f)
        val quoteMaxHeight = MarginaliaLayoutPolicy.maxBlockHeightDp(
            headerBottomDp = headerBottomDp,
            viewportHeightDp = viewportHeightDp,
            innerHeightDp = innerHeightDp,
            compact = compact,
        ).dp.coerceAtLeast(0.dp)
        val quoteStyle = marginaliaQuoteStyle(look, lettering, quote.text, compact)
        val attributionStyle = marginaliaAttributionStyle(look, compact)
        val attribution = MarginaliaQuotes.attributionForDisplay(quote)
        val quoteLineHeightDp = with(density) {
            val line = if (quoteStyle.lineHeight.isSpecified) quoteStyle.lineHeight
            else quoteStyle.fontSize * 1.3f
            line.toPx().toDp().value
        }
        val attributionReservedDp = if (attribution == null) {
            0f
        } else {
            with(density) {
                val line = if (attributionStyle.lineHeight.isSpecified) attributionStyle.lineHeight
                else attributionStyle.fontSize * 1.3f
                line.toPx().toDp().value
            } + 14f
        }
        val quoteMaxLines = MarginaliaLayoutPolicy.quoteMaxLines(
            availableHeightDp = quoteMaxHeight.value,
            quoteLineHeightDp = quoteLineHeightDp,
            attributionReservedDp = attributionReservedDp,
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = startPad, end = endPad, bottom = bottomInset),
        ) {
            Spacer(Modifier.weight(MarginaliaLayoutPolicy.TOP_SPACER_WEIGHT))
            Column(Modifier.heightIn(max = quoteMaxHeight)) {
                BasicText(
                    text = quote.text,
                    style = quoteStyle,
                    maxLines = quoteMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
                attribution?.let {
                    Spacer(Modifier.height(14.dp))
                    BasicText(
                        text = it,
                        style = attributionStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.weight(1f - MarginaliaLayoutPolicy.TOP_SPACER_WEIGHT))
        }
    }
}

private fun marginaliaQuoteStyle(
    look: PaperLook,
    lettering: LetteringStyle,
    quoteText: String,
    compact: Boolean,
): TextStyle {
    if (look.mono) {
        // 27sp rather than 30sp: at 30sp the longest Vietnamese built-ins wrap to
        // 6 lines but the bottom-third budget only allows 5; at 27sp the budget
        // is 6 lines and every built-in fits (see MarginaliaBuiltInFitTest).
        val size = if (compact) 25f else 27f
        return TextStyle(
            fontFamily = PaperFonts.Newsreader,
            fontWeight = FontWeight(400),
            fontSize = size.sp,
            lineHeight = (size * 1.28f).sp,
            letterSpacing = (-0.01f).sp,
            color = look.ink,
        )
    }
    val hand = MarginaliaPaperLettering.forQuote(lettering, quoteText)
    if (hand == LetteringStyle.PRINT) {
        // No handwriting font can set this text; keep it clean serif in Paper style.
        // 24sp base rather than 28sp: at 28sp the longest Vietnamese built-ins
        // overflow Dancing's derived 4-line budget; at 24sp every built-in fits
        // its resolved font's budget (see MarginaliaBuiltInFitTest).
        val size = 24f
        return TextStyle(
            fontFamily = PaperFonts.Newsreader,
            fontWeight = FontWeight(400),
            fontSize = size.sp,
            lineHeight = (size * 1.28f).sp,
            color = look.ink,
        )
    }
    return PaperType.lettering(
        look = look,
        style = hand,
        // 24sp base in both cases: see the PRINT branch above.
        size = 24f,
        weight = 400,
        role = LetteringRole.WORD,
    )
}

private fun marginaliaAttributionStyle(look: PaperLook, compact: Boolean): TextStyle =
    PaperType.dateItalic(look, if (compact) 14f else 16f).copy(
        color = look.ink.copy(alpha = PaperLooks.secondaryInkAlpha),
    )
