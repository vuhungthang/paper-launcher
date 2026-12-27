package app.paper.launcher.ui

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
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.MonthGrid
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
    val digitalText: String,
    val shortDate: String,
    val weekRow: WeekRow,
    val monthGrid: MonthGrid,
    val wordsReservedHeightDp: Float,
    val digitalReservedHeightDp: Float,
)

private fun digitalStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.date(look, compact)
} else {
    PaperType.lettering(look, lettering, if (compact) 29.0f else 35.1f, weight = 400)
}

private fun wordsStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.dateItalic(look, if (compact) 24.0f else 29.0f)
} else {
    PaperType.lettering(look, lettering, if (compact) 24.0f else 29.0f)
}

private fun shortDateStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.dateItalic(look, if (compact) 24.0f else 29.0f)
} else {
    PaperType.lettering(look, lettering, if (compact) 24.0f else 29.0f)
}

private fun fullWeekdayStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.date(look, compact)
} else {
    PaperType.lettering(look, lettering, if (compact) 29.0f else 35.1f, weight = 400)
}

private fun fullMonthDayStyle(
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
): TextStyle = if (lettering == LetteringStyle.PRINT) {
    PaperType.dateItalic(look, if (compact) 29.0f else 35.1f)
} else {
    PaperType.lettering(look, lettering, if (compact) 29.0f else 35.1f)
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
        alpha = PaperLooks.secondaryInkAlpha,
    )
}

private fun weekDayStyle(
    look: PaperLook,
    compact: Boolean,
    today: Boolean,
    lettering: LetteringStyle,
): TextStyle {
    if (lettering != LetteringStyle.PRINT) {
        return PaperType.lettering(
            look = look,
            style = lettering,
            size = if (compact) 15.0f else 16.0f,
            alpha = if (today) 1f else PaperLooks.secondaryInkAlpha,
        )
    }
    val base = PaperType.app(look, if (compact) 15.0f else 16.0f).copy(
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
    PaperType.lettering(look, lettering, if (compact) 18.0f else 20.6f)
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
        alpha = PaperLooks.secondaryInkAlpha,
    )
}

private fun monthDayStyle(
    look: PaperLook,
    compact: Boolean,
    today: Boolean,
    lettering: LetteringStyle,
): TextStyle {
    if (lettering != LetteringStyle.PRINT) {
        return PaperType.lettering(
            look = look,
            style = lettering,
            size = if (compact) 12.5f else 13.5f,
            alpha = if (today) 1f else PaperLooks.secondaryInkAlpha,
        )
    }
    val base = PaperType.app(look, if (compact) 12.5f else 13.5f).copy(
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
    val patterns = AndroidDatePatternProvider
    val date = now.toLocalDate()
    val time = now.toLocalTime()

    val preferredClock = remember(clockStyle, locale) {
        HeaderFormatting.effectiveClock(clockStyle, locale)
    }
    val candidates = remember(preferredClock, calendarStyle) {
        HeaderLayoutPolicy.fallbackCandidates(preferredClock, calendarStyle)
    }
    val needsWords = candidates.any { it.clock == ClockStyle.WORDS }
    val needsDigital = candidates.any { it.clock == ClockStyle.DIGITAL }
    val needsFull = candidates.any { it.calendar == CalendarStyle.FULL }
    val needsShort = candidates.any { it.calendar == CalendarStyle.SHORT }
    val needsWeek = candidates.any { it.calendar == CalendarStyle.WEEK }
    val needsMonth = candidates.any { it.calendar == CalendarStyle.MONTH }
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
    val weekRow = remember(date, locale) {
        CalendarGrid.week(date, locale)
    }
    val yearMonth = remember(date) { YearMonth.from(date) }
    val monthGrid = remember(yearMonth, date, locale) {
        CalendarGrid.month(yearMonth, date, locale)
    }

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
            HeaderFormatting.digitalReserveSamples().maxOf { sample ->
                measureTextHeightDp(
                    measurer = textMeasurer,
                    density = density,
                    text = HeaderFormatting.digitalTime(sample, locale, is24Hour, patterns),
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
                    weekDayStyle(look, compact, today = false, lettering = lettering), cellWidthPx,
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
            val dayStyle = monthDayStyle(look, compact, today = false, lettering = lettering)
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
    val choice = HeaderLayoutPolicy.selectHeader(
        candidates = candidates,
        headerHeightsDp = headerHeightsDp,
        availableHeightDp = availableHeightDp,
        favoritesHeightDp = favoritesHeightDp,
    )
    return HomeHeaderState(
        choice = choice,
        lettering = lettering,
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
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String = AccessibilityLabels.HEADER_OPTIONS_ACTION,
) {
    val interaction = remember { MutableInteractionSource() }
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
                onClick = onClick,
            )
        } else {
            modifier.clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = "Open all apps",
                role = Role.Button,
                onClick = onClick,
            )
        }
        clickModifier.semantics {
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
            )
            if (showMark) {
                Spacer(Modifier.height(HeaderMetrics.MARK_TOP_GAP_DP.dp))
                HandwrittenMark(
                    color = look.ink,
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
) {
    when (clock) {
        ClockStyle.NONE -> Unit
        ClockStyle.DIGITAL -> BasicText(
            text = state.digitalText,
            style = digitalStyle(look, compact, state.lettering),
            overflow = if (LetteringPolicy.usesHandwrittenHeader(state.lettering)) {
                TextOverflow.Visible
            } else {
                TextOverflow.Clip
            },
            modifier = Modifier.heightIn(min = state.digitalReservedHeightDp.dp),
        )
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
        val faceStroke = 1.2.dp.toPx()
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
        CalendarStyle.WEEK -> WeekRowContent(state.weekRow, look, compact, state.lettering)
        CalendarStyle.MONTH -> MonthGridContent(state.monthGrid, look, compact, state.lettering)
    }
}

@Composable
private fun WeekRowContent(
    row: WeekRow,
    look: PaperLook,
    compact: Boolean,
    lettering: LetteringStyle,
) {
    Row(Modifier.fillMaxWidth()) {
        row.days.forEach { cell ->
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
                    style = weekDayStyle(look, compact, cell.isToday, lettering),
                    today = cell.isToday,
                    look = look,
                    lettering = lettering,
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
) {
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
                            style = monthDayStyle(look, compact, cell.isToday, lettering),
                            today = cell.isToday,
                            look = look,
                            lettering = lettering,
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
    modifier: Modifier = Modifier,
) {
    var bounds by remember { mutableStateOf(DayTextBounds()) }
    val layoutDirection = LocalLayoutDirection.current
    Box(
        modifier = modifier
            .drawBehind {
                if (!today) return@drawBehind
                if (lettering == LetteringStyle.PRINT) {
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
                        fontSizePx = with(this) { style.fontSize.toPx() },
                        boxWidth = size.width,
                        boxHeight = size.height,
                        rtl = layoutDirection == LayoutDirection.Rtl,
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
            overflow = if (LetteringPolicy.usesHandwrittenHeader(lettering)) {
                TextOverflow.Visible
            } else {
                TextOverflow.Clip
            },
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
    fontSizePx: Float,
    boxWidth: Float,
    boxHeight: Float,
    rtl: Boolean,
) {
    if (bounds.lineRight <= bounds.lineLeft || fontSizePx <= 0f) return
    val stroke = 1.15.dp.toPx()
    val textWidth = (bounds.lineRight - bounds.lineLeft).coerceAtLeast(fontSizePx * 0.30f)
    val centerX = (bounds.lineLeft + bounds.lineRight) / 2f
    val desiredRx = textWidth / 2f + fontSizePx * 0.16f
    val maxRx = if (rtl) {
        centerX
    } else {
        boxWidth - centerX
    }
    val rx = minOf(desiredRx, maxRx.coerceAtLeast(textWidth / 2f))
    val lineHeight = (bounds.lineBottom - bounds.lineTop).coerceAtLeast(fontSizePx)
    val maxRy = (lineHeight / 2f - stroke * 0.5f).coerceAtLeast(fontSizePx * 0.30f)
    val ry = minOf(fontSizePx * 0.47f, maxRy)
    val desiredCenterY = bounds.baseline - fontSizePx * 0.34f
    val centerY = desiredCenterY.coerceIn(
        bounds.lineTop + ry + stroke * 0.5f,
        (bounds.lineBottom - ry - stroke * 0.5f).coerceAtLeast(bounds.lineTop + ry + stroke * 0.5f),
    )
    drawPath(
        path = penCirclePath(centerX, centerY, rx, ry),
        color = color,
        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun penCirclePath(cx: Float, cy: Float, rx: Float, ry: Float): Path =
    Path().apply {
        moveTo(cx + rx * 1.00f, cy + ry * 0.06f)
        cubicTo(
            cx + rx * 0.97f, cy - ry * 0.62f,
            cx + rx * 0.53f, cy - ry * 1.03f,
            cx + rx * 0.04f, cy - ry * 0.99f,
        )
        cubicTo(
            cx - rx * 0.50f, cy - ry * 0.96f,
            cx - rx * 1.03f, cy - ry * 0.48f,
            cx - rx * 1.00f, cy + ry * 0.03f,
        )
        cubicTo(
            cx - rx * 0.96f, cy + ry * 0.56f,
            cx - rx * 0.48f, cy + ry * 1.00f,
            cx + rx * 0.06f, cy + ry * 0.99f,
        )
        cubicTo(
            cx + rx * 0.57f, cy + ry * 0.99f,
            cx + rx * 1.01f, cy + ry * 0.62f,
            cx + rx * 0.94f, cy - ry * 0.08f,
        )
    }
