package app.paper.launcher.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.paper.launcher.core.AccessibilityLabels
import app.paper.launcher.core.CalendarGrid
import app.paper.launcher.core.CalendarStyle
import app.paper.launcher.core.ClockStyle
import app.paper.launcher.core.DateLabels
import app.paper.launcher.core.HeaderChoice
import app.paper.launcher.core.HeaderFormatting
import app.paper.launcher.core.HeaderLayoutPolicy
import app.paper.launcher.core.HeaderMetrics
import app.paper.launcher.core.HomeCompactLayout
import app.paper.launcher.core.LetteringPolicy
import app.paper.launcher.core.LetteringRole
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.MonthGrid
import app.paper.launcher.core.PenCircleGeometry
import app.paper.launcher.core.TimeWords
import app.paper.launcher.core.WeekRow
import app.paper.launcher.platform.AndroidDatePatternProvider
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

internal data class HomeHeaderState(
    val choice: HeaderChoice,
    val lettering: LetteringStyle,
    val dayNumberFitFactor: Float,
    val cellWidthPx: Float,
    val weekCirclePlan: PenCircleGeometry.Radii?,
    val monthCirclePlan: PenCircleGeometry.Radii?,
    val digitalText: String,
    val shortDate: String,
    val weekRow: WeekRow,
    val monthGrid: MonthGrid,
    val wordsReservedHeightDp: Float,
    val digitalReservedHeightDp: Float,
)

private data class CircleFitResult(
    val fitFactor: Float,
    val weekPlan: PenCircleGeometry.Radii?,
    val monthPlan: PenCircleGeometry.Radii?,
)

private fun digitalStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.date(look, compact)
} else {
    PaperType.lettering(
        look = look,
        style = lettering,
        size = if (compact) 29.0f else 35.1f,
        weight = 400,
        role = LetteringRole.DIGIT,
    )
}

private fun wordsStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.dateItalic(look, if (compact) 24.0f else 29.0f)
} else {
    PaperType.lettering(
        look = look,
        style = lettering,
        size = if (compact) 24.0f else 29.0f,
        role = LetteringRole.WORD,
    )
}

private fun shortDateStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.dateItalic(look, if (compact) 24.0f else 29.0f)
} else {
    PaperType.lettering(
        look = look,
        style = lettering,
        size = if (compact) 24.0f else 29.0f,
        role = LetteringRole.WORD,
    )
}

private fun fullWeekdayStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.date(look, compact)
} else {
    PaperType.lettering(
        look = look,
        style = lettering,
        size = if (compact) 29.0f else 35.1f,
        weight = 400,
        role = LetteringRole.WORD,
        lineHeightSp = if (compact) {
            HeaderMetrics.HANDWRITTEN_FULL_DATE_COMPACT_LINE_HEIGHT_SP
        } else {
            HeaderMetrics.HANDWRITTEN_FULL_DATE_LINE_HEIGHT_SP
        },
    )
}

private fun fullMonthDayStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.dateItalic(look, if (compact) 29.0f else 35.1f)
} else {
    PaperType.lettering(
        look = look,
        style = lettering,
        size = if (compact) 29.0f else 35.1f,
        role = LetteringRole.WORD,
        lineHeightSp = if (compact) {
            HeaderMetrics.HANDWRITTEN_FULL_DATE_COMPACT_LINE_HEIGHT_SP
        } else {
            HeaderMetrics.HANDWRITTEN_FULL_DATE_LINE_HEIGHT_SP
        },
    )
}

private fun weekLabelStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.app(look, if (compact) 10.5f else 11.4f).copy(
        color = look.ink.copy(alpha = PaperLooks.secondaryInkAlpha),
        fontWeight = FontWeight(400),
        textAlign = TextAlign.Start,
    )
} else {
    PaperType.lettering(
        look = look,
        style = lettering,
        size = if (compact) 10.5f else 11.4f,
        alpha = LetteringPolicy.secondaryInkAlpha(lettering, PaperLooks.secondaryInkAlpha),
        role = LetteringRole.WEEKDAY,
    )
}

private fun weekDayStyle(
    look: PaperLook,
    compact: Boolean,
    today: Boolean,
    lettering: LetteringStyle,
    fitFactor: Float,
    density: Density,
): TextStyle {
    if (lettering != LetteringStyle.PRINT) {
        val metrics = LetteringPolicy.metrics(lettering)
        val baseSize = if (compact) 15.0f else 16.0f
        val baseSp = baseSize * LetteringPolicy.scale(lettering, LetteringRole.DIGIT)
        val targetSp = PaperType.fittedSp(density, baseSp, fitFactor)
        val targetLineSp = PaperType.fittedSp(
            density,
            baseSp * metrics.lineHeightFactor,
            fitFactor,
        )
        return PaperType.lettering(
            look = look,
            style = lettering,
            size = baseSize,
            alpha = if (today) {
                1f
            } else {
                LetteringPolicy.secondaryInkAlpha(lettering, PaperLooks.secondaryInkAlpha)
            },
            role = LetteringRole.DIGIT,
            lineHeightSp = targetLineSp,
            resolvedSizeSp = targetSp,
        )
    }
    val baseSize = if (compact) 15.0f else 16.0f
    val base = PaperType.app(
        look,
        PaperType.fittedSp(density, baseSize, fitFactor),
        lineHeightSp = PaperType.fittedSp(density, baseSize * 1.15f, fitFactor),
    ).copy(
        fontFeatureSettings = "tnum",
        textAlign = TextAlign.Start,
    )
    return if (today) {
        base.copy(color = look.ink, fontWeight = FontWeight(600))
    } else {
        base.copy(
            color = look.ink.copy(alpha = PaperLooks.secondaryInkAlpha),
            fontWeight = FontWeight(400),
        )
    }
}

private fun monthTitleStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.dateItalic(look, if (compact) 18.0f else 20.6f)
} else {
    PaperType.lettering(
        look = look,
        style = lettering,
        size = if (compact) 18.0f else 20.6f,
        role = LetteringRole.MONTH_TITLE,
    )
}

private fun monthWeekdayStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.app(look, if (compact) 9.9f else 10.5f).copy(
        color = look.ink.copy(alpha = PaperLooks.secondaryInkAlpha),
        fontWeight = FontWeight(400),
        textAlign = TextAlign.Start,
    )
} else {
    PaperType.lettering(
        look = look,
        style = lettering,
        size = if (compact) 9.9f else 10.5f,
        alpha = LetteringPolicy.secondaryInkAlpha(lettering, PaperLooks.secondaryInkAlpha),
        role = LetteringRole.WEEKDAY,
    )
}

private fun monthDayStyle(
    look: PaperLook,
    compact: Boolean,
    today: Boolean,
    lettering: LetteringStyle,
    fitFactor: Float,
    density: Density,
): TextStyle {
    if (lettering != LetteringStyle.PRINT) {
        val baseSize = if (compact) 12.5f else 13.5f
        val baseSizeSp = baseSize * LetteringPolicy.scale(lettering, LetteringRole.DIGIT)
        val targetSp = PaperType.fittedSp(density, baseSizeSp, fitFactor)
        val targetLineSp = PaperType.fittedSp(
            density,
            if (compact) {
                HeaderMetrics.HANDWRITTEN_MONTH_DAY_COMPACT_LINE_HEIGHT_SP
            } else {
                HeaderMetrics.HANDWRITTEN_MONTH_DAY_LINE_HEIGHT_SP
            },
            fitFactor,
        )
        return PaperType.lettering(
            look = look,
            style = lettering,
            size = baseSize,
            alpha = if (today) {
                1f
            } else {
                LetteringPolicy.secondaryInkAlpha(lettering, PaperLooks.secondaryInkAlpha)
            },
            role = LetteringRole.DIGIT,
            lineHeightSp = targetLineSp,
            resolvedSizeSp = targetSp,
        )
    }
    val baseSize = if (compact) 12.5f else 13.5f
    val base = PaperType.app(
        look,
        PaperType.fittedSp(density, baseSize, fitFactor),
        lineHeightSp = PaperType.fittedSp(density, baseSize * 1.15f, fitFactor),
    ).copy(
        fontFeatureSettings = "tnum",
        textAlign = TextAlign.Start,
    )
    return if (today) {
        base.copy(color = look.ink, fontWeight = FontWeight(600))
    } else {
        base.copy(
            color = look.ink.copy(alpha = PaperLooks.secondaryInkAlpha),
            fontWeight = FontWeight(400),
        )
    }
}

private fun measureTextHeightDp(
    measurer: TextMeasurer,
    density: Density,
    text: String,
    style: TextStyle,
    maxWidthPx: Int,
): Float {
    val result = measurer.measure(
        text = text,
        style = style,
        constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1)),
    )
    return with(density) { result.size.height.toDp().value }
}

private fun weekCircleRadii(
    weekRow: WeekRow,
    paint: Paint,
    fontPx: Float,
    lineBoxPx: Float,
    cellWidthPx: Float,
    rtl: Boolean,
    strokeHalfPx: Float,
    sideGapPx: Float,
    verticalGapPx: Float,
    clearancePx: Float,
    outerMarginPx: Float,
): PenCircleGeometry.Radii? {
    val todayIndex = weekRow.days.indexOfFirst { it.isToday }
    if (todayIndex < 0) return null
    val logicalLabels = weekRow.days.map { it.dayLabel }
    val physicalLabels: List<String?> =
        if (rtl) logicalLabels.reversed() else logicalLabels
    val physicalColumn = if (rtl) weekRow.days.lastIndex - todayIndex else todayIndex
    return cellCircleRadii(
        labels = physicalLabels,
        column = physicalColumn,
        todayLabel = weekRow.days[todayIndex].dayLabel,
        paint = paint,
        fontPx = fontPx,
        lineBoxPx = lineBoxPx,
        cellWidthPx = cellWidthPx,
        rtl = rtl,
        strokeHalfPx = strokeHalfPx,
        sideGapPx = sideGapPx,
        verticalGapPx = verticalGapPx,
        clearancePx = clearancePx,
        outerMarginPx = outerMarginPx,
    )
}

private fun monthCircleRadii(
    grid: MonthGrid,
    paint: Paint,
    fontPx: Float,
    lineBoxPx: Float,
    cellWidthPx: Float,
    rtl: Boolean,
    strokeHalfPx: Float,
    sideGapPx: Float,
    verticalGapPx: Float,
    clearancePx: Float,
    outerMarginPx: Float,
): PenCircleGeometry.Radii? {
    val todayRow = grid.todayRow ?: return null
    val todayColumn = grid.todayColumn ?: return null
    val week = grid.weeks.getOrNull(todayRow) ?: return null
    val todayLabel = week.getOrNull(todayColumn)?.label ?: return null
    val logicalLabels = week.map { it.label }
    val physicalLabels: List<String?> =
        if (rtl) logicalLabels.reversed() else logicalLabels
    val physicalColumn = if (rtl) week.lastIndex - todayColumn else todayColumn
    return cellCircleRadii(
        labels = physicalLabels,
        column = physicalColumn,
        todayLabel = todayLabel,
        paint = paint,
        fontPx = fontPx,
        lineBoxPx = lineBoxPx,
        cellWidthPx = cellWidthPx,
        rtl = rtl,
        strokeHalfPx = strokeHalfPx,
        sideGapPx = sideGapPx,
        verticalGapPx = verticalGapPx,
        clearancePx = clearancePx,
        outerMarginPx = outerMarginPx,
    )
}

private fun cellCircleRadii(
    labels: List<String?>,
    column: Int,
    todayLabel: String,
    paint: Paint,
    fontPx: Float,
    lineBoxPx: Float,
    cellWidthPx: Float,
    rtl: Boolean,
    strokeHalfPx: Float,
    sideGapPx: Float,
    verticalGapPx: Float,
    clearancePx: Float,
    outerMarginPx: Float,
): PenCircleGeometry.Radii? {
    val width = cellWidthPx.coerceAtLeast(1f)
    val todayInk = measureLetteringInk(paint, todayLabel, fontPx)
    val lineLeft = if (rtl) width - todayInk.advance else 0f
    val inkLeft = lineLeft + todayInk.left
    val inkRight = lineLeft + todayInk.right
    val centerX = (inkLeft + inkRight) / 2f
    val fontMetrics = paint.fontMetrics
    val textHeight = fontMetrics.descent - fontMetrics.ascent
    val baseline = (lineBoxPx - textHeight) / 2f - fontMetrics.ascent
    val inkTop = baseline + todayInk.top
    val inkBottom = baseline + todayInk.bottom
    val centerY = (inkTop + inkBottom) / 2f

    var leftBound = -column * width - outerMarginPx
    for (index in column - 1 downTo 0) {
        val label = labels.getOrNull(index) ?: continue
        val ink = measureLetteringInk(paint, label, fontPx)
        val origin = if (rtl) width - ink.advance else 0f
        leftBound = index * width + origin + ink.right - column * width
        break
    }
    var rightBound = (labels.size - column) * width + outerMarginPx
    for (index in column + 1 until labels.size) {
        val label = labels.getOrNull(index) ?: continue
        val ink = measureLetteringInk(paint, label, fontPx)
        val origin = if (rtl) width - ink.advance else 0f
        rightBound = index * width + origin + ink.left - column * width
        break
    }
    val maxRadiusX = minOf(centerX - leftBound, rightBound - centerX) -
        clearancePx - strokeHalfPx
    val maxRadiusY = minOf(centerY, lineBoxPx - centerY) - strokeHalfPx
    return PenCircleGeometry.radiiForContainment(
        inkLeft = inkLeft,
        inkTop = inkTop,
        inkRight = inkRight,
        inkBottom = inkBottom,
        maxRadiusX = maxRadiusX,
        maxRadiusY = maxRadiusY,
        sideGapPx = sideGapPx,
        verticalGapPx = verticalGapPx,
        strokeHalfPx = strokeHalfPx,
    )
}

@Composable
internal fun rememberHomeHeaderState(
    clockStyle: ClockStyle,
    calendarStyle: CalendarStyle,
    lettering: LetteringStyle,
    look: PaperLook,
    labels: DateLabels,
    now: ZonedDateTime,
    locale: Locale,
    is24Hour: Boolean,
    compact: Boolean,
    headerWidthPx: Int,
    availableHeightDp: Float,
    bottomInsetDp: Float,
    visibleFavorites: Int,
    emptyFavoritesHint: Boolean,
    topPadDp: Float,
): HomeHeaderState {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val rtl = layoutDirection == LayoutDirection.Rtl
    val patterns = AndroidDatePatternProvider
    val date = now.toLocalDate()
    val time = now.toLocalTime()

    val preferredClock = remember(clockStyle, locale) {
        HeaderFormatting.effectiveClock(clockStyle, locale)
    }
    val preferredCandidates = remember(preferredClock, calendarStyle) {
        HeaderLayoutPolicy.fallbackCandidates(preferredClock, calendarStyle)
    }
    val compactFallback = HeaderLayoutPolicy.compactFallback()
    val candidates = remember(preferredCandidates, compactFallback) {
        (preferredCandidates + compactFallback).distinct()
    }
    val needsWords = HeaderLayoutPolicy.needsClock(candidates, ClockStyle.WORDS)
    val needsDigital = HeaderLayoutPolicy.needsClock(candidates, ClockStyle.DIGITAL)
    val needsFull = HeaderLayoutPolicy.needsCalendar(candidates, CalendarStyle.FULL)
    val needsShort = HeaderLayoutPolicy.needsCalendar(candidates, CalendarStyle.SHORT)
    val needsWeek = HeaderLayoutPolicy.needsCalendar(candidates, CalendarStyle.WEEK)
    val needsMonth = HeaderLayoutPolicy.needsCalendar(candidates, CalendarStyle.MONTH)
    val digitalText = if (needsDigital) {
        remember(time.hour, time.minute, locale, is24Hour) {
            HeaderFormatting.digitalTime(time, locale, is24Hour, patterns)
        }
    } else {
        ""
    }
    val shortDate = remember(date, locale) {
        HeaderFormatting.shortDate(date, locale, patterns)
    }
    val weekRow = if (needsWeek) {
        remember(date, locale) { CalendarGrid.week(date, locale) }
    } else {
        remember { WeekRow(days = emptyList()) }
    }
    val monthGrid = if (needsMonth) {
        val yearMonth = remember(date) { YearMonth.from(date) }
        remember(yearMonth, date, locale) { CalendarGrid.month(yearMonth, date, locale) }
    } else {
        remember {
            MonthGrid(
                yearMonth = YearMonth.of(1970, 1),
                monthName = "",
                weekdayLabels = emptyList(),
                weeks = emptyList(),
                todayRow = null,
                todayColumn = null,
            )
        }
    }
    val cellWidthPx = (headerWidthPx / 7f).coerceAtLeast(1f)
    val letteringTypeface = rememberLetteringTypeface(lettering)
    val printDayTypeface = rememberPrintDayTypeface(
        lettering == LetteringStyle.PRINT && (needsWeek || needsMonth),
    )
    val initialDayNumberFitFactor = remember(
        headerWidthPx,
        density,
        compact,
        lettering,
        locale,
        letteringTypeface,
        printDayTypeface,
        weekRow,
        monthGrid,
        needsWeek,
        needsMonth,
    ) {
        if (!needsWeek && !needsMonth) {
            1f
        } else if (lettering == LetteringStyle.PRINT) {
            val paint = printDayTypeface?.let {
                letteringPaint(it).apply { fontFeatureSettings = "tnum" }
            }
            if (paint == null) {
                1f
            } else {
                fun printFactor(labels: List<String>, baseSizeSp: Float): Float {
                    val twoDigit = labels.filter(LetteringPolicy::isTwoDigitDayLabel)
                    if (twoDigit.isEmpty()) return 1f
                    val sizePx = with(density) { baseSizeSp.sp.toPx() }
                    val maxAdvance = twoDigit.maxOf { label ->
                        measureLetteringInk(paint, label, sizePx).advance
                    }
                    return LetteringPolicy.printDayNumberFitFactor(
                        cellWidthPx = cellWidthPx,
                        maxTwoDigitAdvancePx = maxAdvance,
                    )
                }
                var factor = 1f
                if (needsWeek) {
                    factor = minOf(
                        factor,
                        printFactor(
                            weekRow.days.map { it.dayLabel },
                            if (compact) 15.0f else 16.0f,
                        ),
                    )
                }
                if (needsMonth) {
                    factor = minOf(
                        factor,
                        printFactor(
                            monthGrid.weeks.flatMap { it }.mapNotNull { it.label },
                            if (compact) 12.5f else 13.5f,
                        ),
                    )
                }
                factor
            }
        } else if (letteringTypeface == null) {
            1f
        } else {
            val paint = letteringPaint(letteringTypeface)
            val metrics = LetteringPolicy.metrics(lettering)
            val strokePx = with(density) { HeaderMetrics.TODAY_PEN_STROKE_DP.dp.toPx() }
            val clearancePx = with(density) {
                HeaderMetrics.TODAY_PEN_NEIGHBOR_CLEARANCE_DP.dp.toPx()
            }
            fun factorFor(labels: List<String>, baseSizeSp: Float): Float {
                if (labels.isEmpty()) return 1f
                val sizePx = with(density) { (baseSizeSp * metrics.digitScale).sp.toPx() }
                var minInkLeft = Float.MAX_VALUE
                var maxInkRight = -Float.MAX_VALUE
                var maxAdvance = 0f
                for (label in labels) {
                    val ink = measureLetteringInk(paint, label, sizePx)
                    if (ink.left < minInkLeft) minInkLeft = ink.left
                    if (ink.right > maxInkRight) maxInkRight = ink.right
                    if (ink.advance > maxAdvance) maxAdvance = ink.advance
                }
                return LetteringPolicy.dayNumberFitFactor(
                    cellWidthPx = cellWidthPx,
                    maxAdvancePx = maxAdvance,
                    maxInkSpanPx = maxInkRight - minInkLeft,
                    strokePx = strokePx,
                    neighborClearancePx = clearancePx,
                )
            }
            var factor = 1f
            if (needsWeek) {
                factor = minOf(
                    factor,
                    factorFor(
                        weekRow.days.map { it.dayLabel },
                        if (compact) 15.0f else 16.0f,
                    ),
                )
            }
            if (needsMonth) {
                factor = minOf(
                    factor,
                    factorFor(
                        monthGrid.weeks.flatMap { it }.mapNotNull { it.label },
                        if (compact) 12.5f else 13.5f,
                    ),
                )
            }
            factor
        }
    }

    val circleFit = remember(
        initialDayNumberFitFactor,
        headerWidthPx,
        density,
        compact,
        lettering,
        letteringTypeface,
        weekRow,
        monthGrid,
        needsWeek,
        needsMonth,
        rtl,
    ) {
        if (lettering == LetteringStyle.PRINT ||
            letteringTypeface == null ||
            (!needsWeek && !needsMonth)
        ) {
            CircleFitResult(initialDayNumberFitFactor, weekPlan = null, monthPlan = null)
        } else {
            val paint = letteringPaint(letteringTypeface)
            val metrics = LetteringPolicy.metrics(lettering)
            val weekBaseFontSp = (if (compact) 15.0f else 16.0f) *
                LetteringPolicy.scale(lettering, LetteringRole.DIGIT)
            val monthBaseFontSp = (if (compact) 12.5f else 13.5f) *
                LetteringPolicy.scale(lettering, LetteringRole.DIGIT)
            val weekBasePx = with(density) { weekBaseFontSp.sp.toPx() }
            val weekLineBasePx = with(density) {
                (weekBaseFontSp * metrics.lineHeightFactor).sp.toPx()
            }
            val monthBasePx = with(density) { monthBaseFontSp.sp.toPx() }
            val monthLineBasePx = with(density) {
                (if (compact) {
                    HeaderMetrics.HANDWRITTEN_MONTH_DAY_COMPACT_LINE_HEIGHT_SP
                } else {
                    HeaderMetrics.HANDWRITTEN_MONTH_DAY_LINE_HEIGHT_SP
                }).sp.toPx()
            }
            val strokeHalfPx = with(density) {
                HeaderMetrics.TODAY_PEN_STROKE_DP.dp.toPx() / 2f
            }
            val sideGapPx = with(density) { HeaderMetrics.TODAY_PEN_SIDE_GAP_DP.dp.toPx() }
            val verticalGapPx = with(density) {
                HeaderMetrics.TODAY_PEN_VERTICAL_GAP_DP.dp.toPx()
            }
            val clearancePx = with(density) {
                HeaderMetrics.TODAY_PEN_NEIGHBOR_CLEARANCE_DP.dp.toPx()
            }
            val outerMarginPx = with(density) {
                HeaderMetrics.TODAY_PEN_OUTER_MARGIN_DP.dp.toPx()
            }
            var factor = initialDayNumberFitFactor
            var weekPlan: PenCircleGeometry.Radii? = null
            var monthPlan: PenCircleGeometry.Radii? = null
            var attempts = 0
            while (attempts < 60) {
                weekPlan = if (needsWeek) {
                    weekCircleRadii(
                        weekRow = weekRow,
                        paint = paint,
                        fontPx = weekBasePx * factor,
                        lineBoxPx = weekLineBasePx * factor,
                        cellWidthPx = cellWidthPx,
                        rtl = rtl,
                        strokeHalfPx = strokeHalfPx,
                        sideGapPx = sideGapPx,
                        verticalGapPx = verticalGapPx,
                        clearancePx = clearancePx,
                        outerMarginPx = outerMarginPx,
                    )
                } else {
                    null
                }
                monthPlan = if (needsMonth) {
                    monthCircleRadii(
                        grid = monthGrid,
                        paint = paint,
                        fontPx = monthBasePx * factor,
                        lineBoxPx = monthLineBasePx * factor,
                        cellWidthPx = cellWidthPx,
                        rtl = rtl,
                        strokeHalfPx = strokeHalfPx,
                        sideGapPx = sideGapPx,
                        verticalGapPx = verticalGapPx,
                        clearancePx = clearancePx,
                        outerMarginPx = outerMarginPx,
                    )
                } else {
                    null
                }
                val weekOk = !needsWeek || weekPlan != null
                val monthOk = !needsMonth || monthPlan != null
                if (weekOk && monthOk) break
                val next = PenCircleGeometry.shrinkFitFactor(factor)
                if (next >= factor) break
                factor = next
                attempts++
            }
            CircleFitResult(
                fitFactor = factor,
                weekPlan = if (needsWeek) weekPlan else null,
                monthPlan = if (needsMonth) monthPlan else null,
            )
        }
    }
    val dayNumberFitFactor = circleFit.fitFactor
    val weekCirclePlan = circleFit.weekPlan
    val monthCirclePlan = circleFit.monthPlan

    val wordsHeightDp = if (needsWords) {
        remember(headerWidthPx, density, locale, look, compact, lettering) {
            val style = wordsStyle(look, compact, lettering)
            TimeWords.widestCandidates().maxOf { phrase ->
                measureTextHeightDp(textMeasurer, density, phrase, style, headerWidthPx)
            }
        }
    } else {
        0f
    }
    val digitalHeightDp = if (needsDigital) {
        remember(headerWidthPx, density, locale, look, compact, is24Hour, lettering) {
            val style = digitalStyle(look, compact, lettering)
            HeaderFormatting.digitalReserveTimes(locale, is24Hour, patterns).maxOf { text ->
                measureTextHeightDp(
                    measurer = textMeasurer,
                    density = density,
                    text = text,
                    style = style,
                    maxWidthPx = headerWidthPx,
                )
            }
        }
    } else {
        0f
    }
    val calendarHeightsDp = remember(
        headerWidthPx,
        density,
        locale,
        look,
        compact,
        lettering,
        dayNumberFitFactor,
        labels,
        shortDate,
        weekRow,
        monthGrid,
        needsFull,
        needsShort,
        needsWeek,
        needsMonth,
    ) {
        val cellWidthPx = (headerWidthPx / 7).coerceAtLeast(1)
        val full = if (needsFull) {
            measureTextHeightDp(
                textMeasurer, density, labels.weekday,
                fullWeekdayStyle(look, compact, lettering), headerWidthPx,
            ) + measureTextHeightDp(
                textMeasurer, density, labels.monthDay,
                fullMonthDayStyle(look, compact, lettering), headerWidthPx,
            )
        } else {
            0f
        }
        val short = if (needsShort) {
            measureTextHeightDp(
                textMeasurer, density, shortDate,
                shortDateStyle(look, compact, lettering), headerWidthPx,
            )
        } else {
            0f
        }
        val week = if (needsWeek) {
            weekRow.days.maxOf { cell ->
                measureTextHeightDp(
                    textMeasurer, density, cell.label,
                    weekLabelStyle(look, compact, lettering), cellWidthPx,
                ) + HeaderMetrics.WEEK_ROW_GAP_DP + measureTextHeightDp(
                    textMeasurer, density, cell.dayLabel,
                    weekDayStyle(
                        look, compact, today = false, lettering = lettering,
                        fitFactor = dayNumberFitFactor, density = density,
                    ),
                    cellWidthPx,
                ) + HeaderMetrics.TODAY_MARK_GAP_DP + HeaderMetrics.TODAY_MARK_HEIGHT_DP
            }
        } else {
            0f
        }
        val month = if (needsMonth) {
            val title = measureTextHeightDp(
                textMeasurer, density, monthGrid.monthName,
                monthTitleStyle(look, compact, lettering), headerWidthPx,
            )
            val weekday = monthGrid.weekdayLabels.maxOf { label ->
                measureTextHeightDp(
                    textMeasurer, density, label,
                    monthWeekdayStyle(look, compact, lettering), cellWidthPx,
                )
            }
            val dayStyle = monthDayStyle(
                look, compact, today = false, lettering = lettering,
                fitFactor = dayNumberFitFactor, density = density,
            )
            val weekHeights = monthGrid.weeks.map { week ->
                val maxDay = week.mapNotNull { it.label }.maxOfOrNull { label ->
                    measureTextHeightDp(textMeasurer, density, label, dayStyle, cellWidthPx)
                } ?: 0f
                maxDay + HeaderMetrics.TODAY_MARK_GAP_DP + HeaderMetrics.TODAY_MARK_HEIGHT_DP +
                    2f * HeaderMetrics.MONTH_ROW_VERTICAL_PADDING_DP
            }
            title + HeaderMetrics.MONTH_TITLE_GAP_DP +
                weekday + HeaderMetrics.MONTH_WEEKDAY_GAP_DP +
                weekHeights.sum() +
                (weekHeights.size - 1).coerceAtLeast(0) * HeaderMetrics.MONTH_ROW_GAP_DP
        } else {
            0f
        }
        mapOf(
            CalendarStyle.FULL to full,
            CalendarStyle.SHORT to short,
            CalendarStyle.WEEK to week,
            CalendarStyle.MONTH to month,
        )
    }

    val headerHeightsDp = candidates.associateWith { choice ->
        val clockHeight = HeaderLayoutPolicy.clockHeightDp(
            clock = choice.clock,
            digitalHeightDp = digitalHeightDp,
            wordsHeightDp = wordsHeightDp,
        )
        val calendarHeight = calendarHeightsDp[choice.calendar] ?: 0f
        topPadDp + HeaderLayoutPolicy.contentHeightDp(
            clock = choice.clock,
            calendar = choice.calendar,
            clockHeightDp = clockHeight,
            calendarHeightDp = calendarHeight,
            showMark = true,
        )
    }
    val emptyHintHeightDp = if (emptyFavoritesHint) {
        remember(headerWidthPx, density, look) {
            measureTextHeightDp(
                measurer = textMeasurer,
                density = density,
                text = HomeCompactLayout.EMPTY_FAVORITES_HINT,
                style = PaperType.secondary(look, 16f),
                maxWidthPx = headerWidthPx,
            )
        }
    } else {
        0f
    }
    val favoritesHeightDp = HomeCompactLayout.requiredFavoritesHeightDp(
        visibleCount = visibleFavorites,
        compact = compact,
        bottomInsetDp = bottomInsetDp,
        emptyHintHeightDp = if (visibleFavorites == 0) emptyHintHeightDp else 0f,
    )
    val minimumFavoritesHeightDp = HomeCompactLayout.headerSelectionMinimumFavoritesHeightDp(
        visibleCount = visibleFavorites,
        compact = compact,
        bottomInsetDp = bottomInsetDp,
        emptyHintHeightDp = emptyHintHeightDp,
    )
    val choice = HeaderLayoutPolicy.selectHeader(
        candidates = preferredCandidates,
        headerHeightsDp = headerHeightsDp,
        availableHeightDp = availableHeightDp,
        favoritesHeightDp = favoritesHeightDp,
        minimumFavoritesHeightDp = minimumFavoritesHeightDp,
        compactFallback = compactFallback,
    )
    return HomeHeaderState(
        choice = choice,
        lettering = lettering,
        dayNumberFitFactor = dayNumberFitFactor,
        cellWidthPx = cellWidthPx,
        weekCirclePlan = weekCirclePlan,
        monthCirclePlan = monthCirclePlan,
        digitalText = digitalText,
        shortDate = shortDate,
        weekRow = weekRow,
        monthGrid = monthGrid,
        wordsReservedHeightDp = wordsHeightDp,
        digitalReservedHeightDp = digitalHeightDp,
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun HomeHeader(
    look: PaperLook,
    labels: DateLabels,
    state: HomeHeaderState,
    now: ZonedDateTime,
    locale: Locale,
    is24Hour: Boolean,
    compact: Boolean,
    showMark: Boolean,
    modifier: Modifier = Modifier,
    onClick: ((Long) -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String = AccessibilityLabels.HEADER_OPTIONS_ACTION,
) {
    val interaction = remember { MutableInteractionSource() }
    val typeface = rememberLetteringTypeface(state.lettering)
    val time = now.toLocalTime()
    val clockDescription = HeaderFormatting.spokenTime(
        time = time,
        clock = state.choice.clock,
        locale = locale,
        is24Hour = is24Hour,
        patterns = AndroidDatePatternProvider,
    )
    val description = AccessibilityLabels.header(
        clockDescription = clockDescription,
        dateDescription = AccessibilityLabels.date(labels.weekday, labels.monthDay),
    )
    val baseModifier = if (onClick != null) {
        val clickModifier = if (onLongClick != null) {
            modifier.combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "Open all apps",
                onLongClickLabel = onLongClickLabel,
                onLongClick = onLongClick,
                onClick = { onClick(SystemClock.uptimeMillis()) },
            )
        } else {
            modifier.clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = "Open all apps",
                role = Role.Button,
                onClick = { onClick(SystemClock.uptimeMillis()) },
            )
        }
        clickModifier
            .headerTapGestures(onClick = onClick, onLongClick = onLongClick)
            .semantics {
                contentDescription = description
            }
    } else {
        modifier
    }
    Column(baseModifier) {
        Column(Modifier.clearAndSetSemantics { }) {
            if (state.choice.clock != ClockStyle.NONE) {
                HomeClock(
                    clock = state.choice.clock,
                    time = time,
                    state = state,
                    look = look,
                    compact = compact,
                    typeface = typeface,
                )
                val clockCalendarGap = if (state.choice.clock == ClockStyle.ANALOG) {
                    HeaderMetrics.ANALOG_CALENDAR_GAP_DP
                } else {
                    HeaderMetrics.CLOCK_CALENDAR_GAP_DP
                }
                Spacer(Modifier.height(clockCalendarGap.dp))
            }
            HomeCalendar(
                calendar = state.choice.calendar,
                labels = labels,
                state = state,
                look = look,
                compact = compact,
                typeface = typeface,
            )
            if (showMark) {
                Spacer(Modifier.height(HeaderMetrics.MARK_TOP_GAP_DP.dp))
                val handwritten = LetteringPolicy.usesHandwrittenHeader(state.lettering)
                HandwrittenMark(
                    color = if (handwritten) {
                        look.ink.copy(alpha = LetteringPolicy.HANDWRITTEN_MARK_ALPHA)
                    } else {
                        look.ink
                    },
                    strokeWidth = if (handwritten) {
                        LetteringPolicy.HANDWRITTEN_MARK_STROKE_DP.dp
                    } else {
                        1.3.dp
                    },
                    modifier = Modifier.size(width = 42.7.dp, height = HeaderMetrics.MARK_HEIGHT_DP.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeClock(
    clock: ClockStyle,
    time: LocalTime,
    state: HomeHeaderState,
    look: PaperLook,
    compact: Boolean,
    typeface: Typeface?,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    when (clock) {
        ClockStyle.NONE -> Unit
        ClockStyle.DIGITAL -> {
            val digitalStyle = digitalStyle(look, compact, state.lettering)
            val opticalInset = remember(
                state.lettering,
                state.digitalText,
                compact,
                look,
                typeface,
                density,
                layoutDirection,
            ) {
                if (state.lettering == LetteringStyle.PRINT ||
                    typeface == null ||
                    state.digitalText.isEmpty() ||
                    layoutDirection != LayoutDirection.Ltr
                ) {
                    0.dp
                } else {
                    val paint = letteringPaint(typeface)
                    val sizePx = with(density) { digitalStyle.fontSize.toPx() }
                    val firstCodePoint = state.digitalText.codePointAt(0)
                    val firstChar = String(Character.toChars(firstCodePoint))
                    val ink = measureLetteringInk(paint, firstChar, sizePx)
                    with(density) { (-ink.left).toDp() }
                }
            }
            val baseModifier = Modifier.heightIn(min = state.digitalReservedHeightDp.dp)
            BasicText(
                text = state.digitalText,
                style = digitalStyle,
                overflow = if (LetteringPolicy.usesHandwrittenHeader(state.lettering)) {
                    TextOverflow.Visible
                } else {
                    TextOverflow.Clip
                },
                modifier = if (opticalInset == 0.dp) {
                    baseModifier
                } else {
                    baseModifier.offset(x = opticalInset)
                },
            )
        }
        ClockStyle.WORDS -> BasicText(
            text = TimeWords.words(time),
            style = wordsStyle(look, compact, state.lettering),
            overflow = if (LetteringPolicy.usesHandwrittenHeader(state.lettering)) {
                TextOverflow.Visible
            } else {
                TextOverflow.Clip
            },
            modifier = Modifier.heightIn(min = state.wordsReservedHeightDp.dp),
        )
        ClockStyle.ANALOG -> AnalogClock(time = time, look = look, lettering = state.lettering)
    }
}

@Composable
private fun AnalogClock(time: LocalTime, look: PaperLook, lettering: LetteringStyle) {
    if (LetteringPolicy.usesHandwrittenHeader(lettering)) {
        HandwrittenAnalogClock(time = time, look = look)
    } else {
        PrintedAnalogClock(time = time, look = look)
    }
}

@Composable
private fun PrintedAnalogClock(time: LocalTime, look: PaperLook) {
    Canvas(Modifier.size(HeaderMetrics.ANALOG_SIZE_DP.dp)) {
        val ringWidth = 1.1.dp.toPx()
        val handWidth = 1.5.dp.toPx()
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f - ringWidth / 2f
        drawCircle(
            color = look.ink,
            radius = radius,
            center = center,
            style = Stroke(width = ringWidth, cap = StrokeCap.Round),
        )
        val hourAngle = Math.toRadians((((time.hour % 12) * 30f) + time.minute * 0.5f - 90f).toDouble())
        val minuteAngle = Math.toRadians((time.minute * 6f - 90f).toDouble())
        fun hand(angle: Double, fraction: Float): Offset = Offset(
            center.x + cos(angle).toFloat() * radius * fraction,
            center.y + sin(angle).toFloat() * radius * fraction,
        )
        drawLine(
            color = look.ink,
            start = center,
            end = hand(hourAngle, 0.55f),
            strokeWidth = handWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = look.ink,
            start = center,
            end = hand(minuteAngle, 0.80f),
            strokeWidth = handWidth,
            cap = StrokeCap.Round,
        )
        drawCircle(color = look.ink, radius = 1.6.dp.toPx(), center = center)
    }
}

private val PEN_TICK_ANGLES_DEG = floatArrayOf(
    1.4f, -0.9f, 1.1f, -1.3f, 0.8f, -1.0f, 1.2f, -0.7f, 1.0f, -1.2f, 0.9f, -1.1f,
)
private val PEN_TICK_INNER = floatArrayOf(
    0.83f, 0.81f, 0.84f, 0.82f, 0.80f, 0.83f, 0.81f, 0.84f, 0.82f, 0.80f, 0.83f, 0.81f,
)
private val PEN_TICK_OUTER = floatArrayOf(
    0.93f, 0.91f, 0.94f, 0.92f, 0.90f, 0.93f, 0.91f, 0.94f, 0.92f, 0.90f, 0.93f, 0.91f,
)

@Composable
private fun HandwrittenAnalogClock(time: LocalTime, look: PaperLook) {
    Canvas(Modifier.size(HeaderMetrics.ANALOG_SIZE_DP.dp)) {
        val faceStroke = 1.0.dp.toPx()
        val center = Offset(size.width / 2f, size.height / 2f)
        val faceRadius = (size.minDimension / 2f - faceStroke / 2f) / 1.025f
        drawPath(
            path = penFacePath(center, faceRadius),
            color = look.ink,
            style = Stroke(width = faceStroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        for (index in 0 until 12) {
            val angle = Math.toRadians((index * 30f - 90f + PEN_TICK_ANGLES_DEG[index]).toDouble())
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            val inner = faceRadius * PEN_TICK_INNER[index]
            val outer = faceRadius * PEN_TICK_OUTER[index]
            drawLine(
                color = look.ink,
                start = Offset(center.x + dx * inner, center.y + dy * inner),
                end = Offset(center.x + dx * outer, center.y + dy * outer),
                strokeWidth = if (index % 3 == 0) 1.3.dp.toPx() else 1.05.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        val hourAngle = Math.toRadians((((time.hour % 12) * 30f) + time.minute * 0.5f - 90f).toDouble())
        val minuteAngle = Math.toRadians((time.minute * 6f - 90f).toDouble())
        drawPath(
            path = penHandPath(center, hourAngle, faceRadius, fraction = 0.55f, bend = faceRadius * 0.028f),
            color = look.ink,
            style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
            path = penHandPath(center, minuteAngle, faceRadius, fraction = 0.80f, bend = -faceRadius * 0.024f),
            color = look.ink,
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(color = look.ink, radius = 1.5.dp.toPx(), center = center)
    }
}

private fun penFacePath(center: Offset, radius: Float): Path {
    val cx = center.x
    val cy = center.y
    val r = radius
    return Path().apply {
        moveTo(cx + r * 1.01f, cy + r * 0.04f)
        cubicTo(
            cx + r * 0.99f, cy - r * 0.55f,
            cx + r * 0.58f, cy - r * 1.015f,
            cx + r * 0.02f, cy - r * 1.0f,
        )
        cubicTo(
            cx - r * 0.54f, cy - r * 0.985f,
            cx - r * 1.005f, cy - r * 0.57f,
            cx - r * 1.0f, cy + r * 0.01f,
        )
        cubicTo(
            cx - r * 0.985f, cy + r * 0.54f,
            cx - r * 0.58f, cy + r * 0.995f,
            cx + r * 0.01f, cy + r * 1.01f,
        )
        cubicTo(
            cx + r * 0.55f, cy + r * 1.0f,
            cx + r * 1.02f, cy + r * 0.57f,
            cx + r * 0.99f, cy - r * 0.06f,
        )
    }
}

private fun penHandPath(
    center: Offset,
    angle: Double,
    radius: Float,
    fraction: Float,
    bend: Float,
): Path {
    val dx = cos(angle).toFloat()
    val dy = sin(angle).toFloat()
    val end = Offset(
        center.x + dx * radius * fraction,
        center.y + dy * radius * fraction,
    )
    val control = Offset(
        center.x + dx * radius * fraction * 0.52f - dy * bend,
        center.y + dy * radius * fraction * 0.52f + dx * bend,
    )
    return Path().apply {
        moveTo(center.x, center.y)
        quadraticTo(control.x, control.y, end.x, end.y)
    }
}

@Composable
private fun HomeCalendar(
    calendar: CalendarStyle,
    labels: DateLabels,
    state: HomeHeaderState,
    look: PaperLook,
    compact: Boolean,
    typeface: Typeface?,
) {
    when (calendar) {
        CalendarStyle.FULL -> {
            BasicText(
                text = labels.weekday,
                style = fullWeekdayStyle(look, compact, state.lettering),
                overflow = if (LetteringPolicy.usesHandwrittenHeader(state.lettering)) {
                    TextOverflow.Visible
                } else {
                    TextOverflow.Clip
                },
            )
            BasicText(
                text = labels.monthDay,
                style = fullMonthDayStyle(look, compact, state.lettering),
                overflow = if (LetteringPolicy.usesHandwrittenHeader(state.lettering)) {
                    TextOverflow.Visible
                } else {
                    TextOverflow.Clip
                },
            )
        }
        CalendarStyle.SHORT -> BasicText(
            text = state.shortDate,
            style = shortDateStyle(look, compact, state.lettering),
            overflow = if (LetteringPolicy.usesHandwrittenHeader(state.lettering)) {
                TextOverflow.Visible
            } else {
                TextOverflow.Clip
            },
        )
        CalendarStyle.WEEK -> WeekRowContent(
            row = state.weekRow,
            look = look,
            compact = compact,
            lettering = state.lettering,
            fitFactor = state.dayNumberFitFactor,
            typeface = typeface,
            circlePlan = state.weekCirclePlan,
        )
        CalendarStyle.MONTH -> MonthGridContent(
            grid = state.monthGrid,
            look = look,
            compact = compact,
            lettering = state.lettering,
            fitFactor = state.dayNumberFitFactor,
            typeface = typeface,
            circlePlan = state.monthCirclePlan,
        )
    }
}

@Composable
private fun WeekRowContent(
    row: WeekRow,
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
    fitFactor: Float,
    typeface: Typeface?,
    circlePlan: PenCircleGeometry.Radii?,
) {
    val density = LocalDensity.current
    Row(Modifier.fillMaxWidth()) {
        row.days.forEachIndexed { _, cell ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start,
            ) {
                BasicText(
                    text = cell.label,
                    style = weekLabelStyle(look, compact, lettering),
                    overflow = if (LetteringPolicy.usesHandwrittenHeader(lettering)) {
                        TextOverflow.Visible
                    } else {
                        TextOverflow.Clip
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(HeaderMetrics.WEEK_ROW_GAP_DP.dp))
                DayNumberText(
                    text = cell.dayLabel,
                    style = weekDayStyle(
                        look, compact, cell.isToday, lettering, fitFactor, density,
                    ),
                    today = cell.isToday,
                    look = look,
                    lettering = lettering,
                    typeface = typeface,
                    circlePlan = circlePlan,
                    fitFactor = fitFactor,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun MonthGridContent(
    grid: MonthGrid,
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
    fitFactor: Float,
    typeface: Typeface?,
    circlePlan: PenCircleGeometry.Radii?,
) {
    val density = LocalDensity.current
    BasicText(
        text = grid.monthName,
        style = monthTitleStyle(look, compact, lettering),
        overflow = if (LetteringPolicy.usesHandwrittenHeader(lettering)) {
            TextOverflow.Visible
        } else {
            TextOverflow.Clip
        },
    )
    Spacer(Modifier.height(HeaderMetrics.MONTH_TITLE_GAP_DP.dp))
    Row(Modifier.fillMaxWidth()) {
        grid.weekdayLabels.forEach { label ->
            BasicText(
                text = label,
                style = monthWeekdayStyle(look, compact, lettering),
                overflow = if (LetteringPolicy.usesHandwrittenHeader(lettering)) {
                    TextOverflow.Visible
                } else {
                    TextOverflow.Clip
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
    Spacer(Modifier.height(HeaderMetrics.MONTH_WEEKDAY_GAP_DP.dp))
    grid.weeks.forEachIndexed { weekIndex, week ->
        if (weekIndex > 0) {
            Spacer(Modifier.height(HeaderMetrics.MONTH_ROW_GAP_DP.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = HeaderMetrics.MONTH_ROW_VERTICAL_PADDING_DP.dp),
        ) {
            week.forEach { cell ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start,
                ) {
                    if (cell.label != null) {
                        DayNumberText(
                            text = cell.label,
                            style = monthDayStyle(
                                look, compact, cell.isToday, lettering, fitFactor, density,
                            ),
                            today = cell.isToday,
                            look = look,
                            lettering = lettering,
                            typeface = typeface,
                            circlePlan = circlePlan,
                            fitFactor = fitFactor,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

private data class DayTextBounds(
    val baseline: Float = 0f,
    val lineLeft: Float = 0f,
    val lineRight: Float = 0f,
    val lineTop: Float = 0f,
    val lineBottom: Float = 0f,
)

@Composable
private fun DayNumberText(
    text: String,
    style: TextStyle,
    today: Boolean,
    look: PaperLook,
    lettering: LetteringStyle,
    typeface: Typeface?,
    circlePlan: PenCircleGeometry.Radii?,
    fitFactor: Float,
    modifier: Modifier = Modifier,
) {
    var bounds by remember { mutableStateOf(DayTextBounds()) }
    val layoutDirection = LocalLayoutDirection.current
    val inkPaint = remember(typeface) { typeface?.let(::letteringPaint) }
    val handwritten = LetteringPolicy.usesHandwrittenHeader(lettering)
    val singleLine = handwritten || (lettering == LetteringStyle.PRINT && fitFactor < 1f)
    Box(
        modifier = modifier
            .drawBehind {
                if (!today) return@drawBehind
                if (!handwritten) {
                    val stroke = HeaderMetrics.TODAY_MARK_HEIGHT_DP.dp.toPx()
                    val y = bounds.baseline +
                        HeaderMetrics.TODAY_MARK_GAP_DP.dp.toPx() +
                        stroke / 2f
                    val lineWidth = size.width * HeaderMetrics.TODAY_MARK_WIDTH_FRACTION
                    val startX = if (layoutDirection == LayoutDirection.Rtl) size.width - lineWidth else 0f
                    val inset = stroke / 2f
                    drawLine(
                        color = look.accent,
                        start = Offset(startX + inset, y),
                        end = Offset(startX + lineWidth - inset, y),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                } else {
                    drawPenCircle(
                        color = look.accent,
                        bounds = bounds,
                        text = text,
                        paint = inkPaint,
                        fontSizePx = with(this) { style.fontSize.toPx() },
                        plan = circlePlan,
                    )
                }
            }
            .padding(
                bottom = (HeaderMetrics.TODAY_MARK_GAP_DP + HeaderMetrics.TODAY_MARK_HEIGHT_DP).dp,
            ),
    ) {
        BasicText(
            text = text,
            style = style,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            softWrap = !singleLine,
            overflow = if (handwritten) TextOverflow.Visible else TextOverflow.Clip,
            onTextLayout = { result ->
                bounds = DayTextBounds(
                    baseline = result.firstBaseline,
                    lineLeft = result.getLineLeft(0),
                    lineRight = result.getLineRight(0),
                    lineTop = result.getLineTop(0),
                    lineBottom = result.getLineBottom(0),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun DrawScope.drawPenCircle(
    color: androidx.compose.ui.graphics.Color,
    bounds: DayTextBounds,
    text: String,
    paint: Paint?,
    fontSizePx: Float,
    plan: PenCircleGeometry.Radii?,
) {
    if (paint == null || plan == null || fontSizePx <= 0f || bounds.lineBottom <= bounds.lineTop) return
    val stroke = HeaderMetrics.TODAY_PEN_STROKE_DP.dp.toPx()
    val todayInk = measureLetteringInk(paint, text, fontSizePx)
    val inkLeft = bounds.lineLeft + todayInk.left
    val inkRight = bounds.lineLeft + todayInk.right
    val inkTop = bounds.baseline + todayInk.top
    val inkBottom = bounds.baseline + todayInk.bottom
    val centerX = (inkLeft + inkRight) / 2f
    val centerY = (inkTop + inkBottom) / 2f
    drawPath(
        path = penCirclePath(centerX, centerY, plan.radiusX, plan.radiusY),
        color = color,
        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun penCirclePath(cx: Float, cy: Float, rx: Float, ry: Float): Path =
    Path().apply {
        val segments = PenCircleGeometry.pathSegments(cx, cy, rx, ry)
        if (segments.isEmpty()) return@apply
        moveTo(segments[0].p0.x, segments[0].p0.y)
        for (segment in segments) {
            cubicTo(
                segment.c1.x, segment.c1.y,
                segment.c2.x, segment.c2.y,
                segment.p3.x, segment.p3.y,
            )
        }
    }
