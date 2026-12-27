package app.paper.launcher.ui

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.paper.launcher.core.LetteringStyle

internal data class InkBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val advance: Float,
)

internal fun measureLetteringInk(paint: Paint, text: String, textSizePx: Float): InkBounds {
    paint.textSize = textSizePx
    val rect = Rect()
    paint.getTextBounds(text, 0, text.length, rect)
    return InkBounds(
        left = rect.left.toFloat(),
        top = rect.top.toFloat(),
        right = rect.right.toFloat(),
        bottom = rect.bottom.toFloat(),
        advance = paint.measureText(text),
    )
}

internal fun letteringPaint(typeface: Typeface): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface }

@Composable
internal fun rememberLetteringTypeface(style: LetteringStyle): Typeface? {
    val context = LocalContext.current
    return remember(context, style) { PaperFonts.typeface(context, style) }
}

@Composable
internal fun rememberPrintDayTypeface(enabled: Boolean): Typeface? {
    val context = LocalContext.current
    return remember(context, enabled) {
        if (enabled) PaperFonts.printDayTypeface(context) else null
    }
}
