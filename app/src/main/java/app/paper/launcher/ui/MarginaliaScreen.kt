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
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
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
 * third left empty. No quotation marks, shuffle or flourishes. The whole quote
 * always shows: it is measured at descending sizes and only stepped down (and,
 * if needed, allowed into the space below the bottom third) until it fits —
 * never ellipsised or cut off.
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
        val preferredMaxHeightDp = MarginaliaLayoutPolicy.maxBlockHeightDp(
            headerBottomDp = headerBottomDp,
            viewportHeightDp = viewportHeightDp,
            innerHeightDp = innerHeightDp,
            compact = compact,
        )
        val expandedMaxHeightDp = MarginaliaLayoutPolicy.expandedMaxBlockHeightDp(
            headerBottomDp = headerBottomDp,
            viewportHeightDp = viewportHeightDp,
            innerHeightDp = innerHeightDp,
            compact = compact,
            bottomInsetDp = bottomInset.value,
        )
        val baseQuoteStyle = marginaliaQuoteStyle(look, lettering, quote.text, compact)
        val attributionStyle = marginaliaAttributionStyle(look, compact)
        val attribution = MarginaliaQuotes.attributionForDisplay(quote)
        val availableWidthDp = (maxWidth - startPad - endPad).value.coerceAtLeast(0f)
        val widthPx = with(density) { availableWidthDp.dp.roundToPx() }.coerceAtLeast(1)
        val textMeasurer = rememberTextMeasurer()
        val baseSizeSp = if (baseQuoteStyle.fontSize.isSpecified) {
            baseQuoteStyle.fontSize.value
        } else {
            24f
        }
        val lineHeightFactor = if (
            baseQuoteStyle.fontSize.isSpecified &&
            baseQuoteStyle.lineHeight.isSpecified &&
            baseQuoteStyle.fontSize.value > 0f
        ) {
            (baseQuoteStyle.lineHeight.value / baseQuoteStyle.fontSize.value).coerceAtLeast(0.1f)
        } else {
            1.28f
        }
        fun quoteStyleAt(sizeSp: Float): TextStyle = baseQuoteStyle.copy(
            fontSize = sizeSp.sp,
            lineHeight = (sizeSp * lineHeightFactor).sp,
        )
        val attributionBaseSizeSp = if (attributionStyle.fontSize.isSpecified) {
            attributionStyle.fontSize.value
        } else {
            16f
        }
        val attributionLineHeightFactor = if (
            attributionStyle.fontSize.isSpecified &&
            attributionStyle.lineHeight.isSpecified &&
            attributionStyle.fontSize.value > 0f
        ) {
            (attributionStyle.lineHeight.value / attributionStyle.fontSize.value)
                .coerceAtLeast(0.1f)
        } else {
            1.14f
        }
        // Below the emergency floor, scale the attribution down in proportion to
        // the quote size (both are in sp, so system fontScale applies to both and
        // cancels in the ratio): extreme blocks then keep shrinking as a whole
        // until they fit the inner height instead of clipping off-screen.
        fun attributionStyleAt(quoteSizeSp: Float): TextStyle {
            if (quoteSizeSp >= MarginaliaLayoutPolicy.EMERGENCY_MIN_QUOTE_FONT_SP) {
                return attributionStyle
            }
            val scaledSizeSp = attributionBaseSizeSp *
                (quoteSizeSp / MarginaliaLayoutPolicy.EMERGENCY_MIN_QUOTE_FONT_SP)
            return attributionStyle.copy(
                fontSize = scaledSizeSp.sp,
                lineHeight = (scaledSizeSp * attributionLineHeightFactor).sp,
            )
        }
        fun blockHeightAt(sizeSp: Float): Float {
            val measured = textMeasurer.measure(
                text = quote.text,
                style = quoteStyleAt(sizeSp),
                constraints = Constraints(maxWidth = widthPx),
            )
            var heightDp = with(density) { measured.size.height.toDp().value }
            if (attribution != null) {
                val attributionMeasured = textMeasurer.measure(
                    text = attribution,
                    style = attributionStyleAt(sizeSp),
                    constraints = Constraints(maxWidth = widthPx),
                )
                heightDp += with(density) { attributionMeasured.size.height.toDp().value } + 14f
            }
            return heightDp
        }
        // Step down (then expand below the bottom third) until the measured block
        // fits; the chosen size is the largest that fits, so ordinary quotes keep
        // their normal quiet size and placement. Pathological lengths keep
        // stepping below the emergency floor until they fit the inner height.
        val chosenSizeSp = MarginaliaLayoutPolicy.chosenQuoteFontSizeSp(
            baseSp = baseSizeSp,
            preferredHeightDp = preferredMaxHeightDp,
            expandedHeightDp = expandedMaxHeightDp,
            heightAtSizeSp = { sizeSp -> blockHeightAt(sizeSp) },
            innerHeightDp = innerHeightDp,
        )
        val chosenHeightDp = blockHeightAt(chosenSizeSp)
        val blockMaxHeight = (
            if (chosenHeightDp <= expandedMaxHeightDp) expandedMaxHeightDp else innerHeightDp
            ).dp.coerceAtLeast(0.dp)
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = startPad, end = endPad, bottom = bottomInset),
        ) {
            Spacer(Modifier.weight(MarginaliaLayoutPolicy.TOP_SPACER_WEIGHT))
            Column(Modifier.heightIn(max = blockMaxHeight)) {
                BasicText(
                    text = quote.text,
                    style = quoteStyleAt(chosenSizeSp),
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.fillMaxWidth(),
                )
                attribution?.let {
                    Spacer(Modifier.height(14.dp))
                    BasicText(
                        text = it,
                        style = attributionStyleAt(chosenSizeSp),
                        overflow = TextOverflow.Visible,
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
