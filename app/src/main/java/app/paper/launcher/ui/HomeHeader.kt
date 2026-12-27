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
import androidx.compose.ui.graphics.StrokeCap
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
    val digitalText: String,
    val shortDate: String,
    val weekRow: WeekRow,
    val monthGrid: MonthGrid,
    val wordsReservedHeightDp: Float,
    val digitalReservedHeightDp: Float,
)

private fun digitalStyle(look: PaperLook, compact: Boolean): TextStyle =
    PaperType.date(look, compact)

private fun wordsStyle(look: PaperLook, compact: Boolean): TextStyle =
    PaperType.dateItalic(look, if (compact) 24.0f else 29.0f)

private fun shortDateStyle(look: PaperLook, compact: Boolean): TextStyle =
    PaperType.dateItalic(look, if (compact) 24.0f else 29.0f)

private fun weekLabelStyle(look: PaperLook, compact: Boolean): TextStyle =
    PaperType.app(look, if (compact) 10.5f else 11.4f).copy(
        color = look.ink.copy(alpha = PaperLooks.secondaryInkAlpha),
        fontWeight = FontWeight(400),
        textAlign = TextAlign.Start,
    )

private fun weekDayStyle(look: PaperLook, compact: Boolean, today: Boolean): TextStyle {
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

private fun monthTitleStyle(look: PaperLook, compact: Boolean): TextStyle =
    PaperType.dateItalic(look, if (compact) 18.0f else 20.6f)

private fun monthWeekdayStyle(look: PaperLook, compact: Boolean): TextStyle =
    PaperType.app(look, if (compact) 9.9f else 10.5f).copy(
        color = look.ink.copy(alpha = PaperLooks.secondaryInkAlpha),
        fontWeight = FontWeight(400),
        textAlign = TextAlign.Start,
    )

private fun monthDayStyle(look: PaperLook, compact: Boolean, today: Boolean): TextStyle {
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
        remember(headerWidthPx, density, locale, look, compact) {
            val style = wordsStyle(look, compact)
            TimeWords.widestCandidates().maxOf { phrase ->
                measureTextHeightDp(textMeasurer, density, phrase, style, headerWidthPx)
            }
        }
    } else {
        0f
    }
    val digitalHeightDp = if (needsDigital) {
        remember(headerWidthPx, density, locale, look, compact, is24Hour) {
            val style = digitalStyle(look, compact)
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
                PaperType.date(look, compact), headerWidthPx,
            ) + measureTextHeightDp(
                textMeasurer, density, labels.monthDay,
                PaperType.dateItalic(look, if (compact) 29.0f else 35.1f), headerWidthPx,
            )
        } else {
            0f
        }
        val short = if (needsShort) {
            measureTextHeightDp(
                textMeasurer, density, shortDate,
                shortDateStyle(look, compact), headerWidthPx,
            )
        } else {
            0f
        }
        val week = if (needsWeek) {
            weekRow.days.maxOf { cell ->
                measureTextHeightDp(
                    textMeasurer, density, cell.label,
                    weekLabelStyle(look, compact), cellWidthPx,
                ) + HeaderMetrics.WEEK_ROW_GAP_DP + measureTextHeightDp(
                    textMeasurer, density, cell.dayLabel,
                    weekDayStyle(look, compact, today = false), cellWidthPx,
                ) + HeaderMetrics.TODAY_MARK_GAP_DP + HeaderMetrics.TODAY_MARK_HEIGHT_DP
            }
        } else {
            0f
        }
        val month = if (needsMonth) {
            val title = measureTextHeightDp(
                textMeasurer, density, monthGrid.monthName,
                monthTitleStyle(look, compact), headerWidthPx,
            )
            val weekday = monthGrid.weekdayLabels.maxOf { label ->
                measureTextHeightDp(
                    textMeasurer, density, label,
                    monthWeekdayStyle(look, compact), cellWidthPx,
                )
            }
            val dayStyle = monthDayStyle(look, compact, today = false)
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
            style = digitalStyle(look, compact),
            modifier = Modifier.heightIn(min = state.digitalReservedHeightDp.dp),
        )
        ClockStyle.WORDS -> BasicText(
            text = TimeWords.words(time),
            style = wordsStyle(look, compact),
            modifier = Modifier.heightIn(min = state.wordsReservedHeightDp.dp),
        )
        ClockStyle.ANALOG -> AnalogClock(time = time, look = look)
    }
}

@Composable
private fun AnalogClock(time: LocalTime, look: PaperLook) {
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
                style = PaperType.date(look, compact),
            )
            BasicText(
                text = labels.monthDay,
                style = PaperType.dateItalic(look, if (compact) 29.0f else 35.1f),
            )
        }
        CalendarStyle.SHORT -> BasicText(
            text = state.shortDate,
            style = shortDateStyle(look, compact),
        )
        CalendarStyle.WEEK -> WeekRowContent(state.weekRow, look, compact)
        CalendarStyle.MONTH -> MonthGridContent(state.monthGrid, look, compact)
    }
}

@Composable
private fun WeekRowContent(row: WeekRow, look: PaperLook, compact: Boolean) {
    Row(Modifier.fillMaxWidth()) {
        row.days.forEach { cell ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start,
            ) {
                BasicText(
                    text = cell.label,
                    style = weekLabelStyle(look, compact),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(HeaderMetrics.WEEK_ROW_GAP_DP.dp))
                DayNumberText(
                    text = cell.dayLabel,
                    style = weekDayStyle(look, compact, cell.isToday),
                    today = cell.isToday,
                    look = look,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun MonthGridContent(grid: MonthGrid, look: PaperLook, compact: Boolean) {
    BasicText(
        text = grid.monthName,
        style = monthTitleStyle(look, compact),
    )
    Spacer(Modifier.height(HeaderMetrics.MONTH_TITLE_GAP_DP.dp))
    Row(Modifier.fillMaxWidth()) {
        grid.weekdayLabels.forEach { label ->
            BasicText(
                text = label,
                style = monthWeekdayStyle(look, compact),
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
                            style = monthDayStyle(look, compact, cell.isToday),
                            today = cell.isToday,
                            look = look,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayNumberText(
    text: String,
    style: TextStyle,
    today: Boolean,
    look: PaperLook,
    modifier: Modifier = Modifier,
) {
    var baseline by remember { mutableStateOf(0f) }
    val layoutDirection = LocalLayoutDirection.current
    Box(
        modifier = modifier
            .drawBehind {
                if (!today) return@drawBehind
                val stroke = HeaderMetrics.TODAY_MARK_HEIGHT_DP.dp.toPx()
                val y = baseline +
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
            }
            .padding(
                bottom = (HeaderMetrics.TODAY_MARK_GAP_DP + HeaderMetrics.TODAY_MARK_HEIGHT_DP).dp,
            ),
    ) {
        BasicText(
            text = text,
            style = style,
            onTextLayout = { baseline = it.firstBaseline },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
