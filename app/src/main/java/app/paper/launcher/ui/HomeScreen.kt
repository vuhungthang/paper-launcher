package app.paper.launcher.ui

import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.paper.launcher.core.AccessibilityLabels
import app.paper.launcher.core.DateLabels
import app.paper.launcher.core.HomeCompactLayout
import app.paper.launcher.core.HomeGestures
import app.paper.launcher.core.HomeMetrics
import app.paper.launcher.core.HomeModePolicy
import app.paper.launcher.core.LetteringPolicy
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.ListLayoutPolicy
import app.paper.launcher.core.MarginaliaSelection
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.Favorite
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.abs

@Composable
fun HomeScreen(
    vm: LauncherViewModel,
    look: PaperLook,
    labels: DateLabels,
    lettering: LetteringStyle,
    now: ZonedDateTime,
    locale: Locale,
    is24Hour: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val insets = rememberInsets()
    val layoutDirection = LocalLayoutDirection.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val viewportHeightDp = maxHeight.value
        val compactHeight = maxHeight < 600.dp
        val topPad = if (compactHeight) insets.top + 3.dp else maxOf(128.2.dp, insets.top + 48.dp)
        val startPad = HomeMetrics.LEFT_MARGIN_DP.dp + insets.start
        val endPad = 60.dp + insets.end
        val edgeZonePx = with(density) { EDGE_TOUCH_WIDTH.toPx() }
        val endInsetPx = with(density) { insets.end.toPx() }
        val rtl = layoutDirection == LayoutDirection.Rtl
        val swipeThresholdPx = with(density) { 46.dp.toPx() }
        val favoritesScroll = rememberScrollState()
        val favoritesScrollEnabled = HomeGestures.favoritesScrollEnabled(favoritesScroll.maxValue)
        val favoritesPadding = HomeGestures.favoritesPadding(
            scrollEnabled = favoritesScrollEnabled,
            bottomInsetDp = insets.bottom.value,
            bottomGapDp = HomeMetrics.BOTTOM_GAP_DP,
        )
        val marginalia = HomeModePolicy.showsMarginalia(vm.homeMode)
        val visibleFavorites = HomeModePolicy.visibleFavorites(vm.homeMode, vm.visibleFavorites)
        val marginaliaQuote = remember(now.toLocalDate(), vm.customQuotes, vm.quoteOffset) {
            MarginaliaSelection.forDate(now.toLocalDate(), vm.customQuotes, offset = vm.quoteOffset)
        }
        val defaultHeader = LetteringPolicy.usesDefaultHeader(vm.clockStyle, vm.calendarStyle, lettering)
        val dispatchHeaderAction: (Boolean, Long) -> Unit = remember(vm) {
            { longPress, tapUptimeMs ->
                when (HomeGestures.headerAction(longPress)) {
                    HomeGestures.HeaderAction.OPEN_ALL_APPS -> vm.openAllAppsFromHeaderTap(tapUptimeMs)
                    HomeGestures.HeaderAction.OPEN_OPTIONS -> vm.openOptions()
                }
            }
        }
        val emptyFavoritesHint = !marginalia && vm.appsLoaded && vm.favorites.isEmpty()
        val headerWidthPx = with(density) {
            maxWidth.roundToPx() - startPad.roundToPx() - endPad.roundToPx()
        }.coerceAtLeast(1)
        val headerState = if (defaultHeader) {
            null
        } else {
            rememberHomeHeaderState(
                clockStyle = vm.clockStyle,
                calendarStyle = vm.calendarStyle,
                lettering = lettering,
                look = look,
                labels = labels,
                now = now,
                locale = locale,
                is24Hour = is24Hour,
                compact = compactHeight,
                headerWidthPx = headerWidthPx,
                availableHeightDp = maxHeight.value,
                bottomInsetDp = insets.bottom.value,
                visibleFavorites = visibleFavorites.size,
                emptyFavoritesHint = emptyFavoritesHint,
                topPadDp = topPad.value,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = "Home screen"
                    customActions = listOf(
                        CustomAccessibilityAction("Open all apps") {
                            vm.openAllApps()
                            true
                        },
                        CustomAccessibilityAction("Home options") {
                            vm.openOptions()
                            true
                        },
                    )
                }
                .pointerInput(vm, haptics, dispatchHeaderAction, edgeZonePx, endInsetPx, rtl, swipeThresholdPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (HomeGestures.isInEdgeZone(
                                x = down.position.x,
                                width = size.width,
                                edgeZonePx = edgeZonePx,
                                endInsetPx = endInsetPx,
                                rtl = rtl,
                            )
                        ) {
                            return@awaitEachGesture
                        }
                        val touchSlop = viewConfiguration.touchSlop
                        val longPressDeadline = SystemClock.uptimeMillis() + viewConfiguration.longPressTimeoutMillis
                        var totalDy = 0f
                        var passedSlop = false
                        var longPressEligible = !down.isConsumed
                        var longPressFired = false
                        try {
                            while (true) {
                                val event = if (longPressEligible && !longPressFired) {
                                    val remaining = longPressDeadline - SystemClock.uptimeMillis()
                                    if (remaining <= 0L) {
                                        longPressEligible = false
                                        longPressFired = true
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        dispatchHeaderAction(true, SystemClock.uptimeMillis())
                                        continue
                                    }
                                    val awaited = withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                    if (awaited == null) {
                                        longPressEligible = false
                                        longPressFired = true
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        dispatchHeaderAction(true, SystemClock.uptimeMillis())
                                        continue
                                    }
                                    awaited
                                } else {
                                    awaitPointerEvent()
                                }
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                if (longPressEligible &&
                                    HomeGestures.movedBeyondSlop(
                                        down.position.x,
                                        down.position.y,
                                        change.position.x,
                                        change.position.y,
                                        touchSlop,
                                    )
                                ) {
                                    longPressEligible = false
                                }
                                if (longPressFired) {
                                    change.consume()
                                    continue
                                }
                                if (change.isConsumed) break
                                totalDy += change.position.y - change.previousPosition.y
                                if (!passedSlop && abs(totalDy) > touchSlop) {
                                    passedSlop = true
                                }
                                if (passedSlop && totalDy < 0f) change.consume()
                                if (HomeGestures.isSwipeUp(totalDy, swipeThresholdPx)) {
                                    vm.openAllApps()
                                    break
                                }
                            }
                        } catch (_: Throwable) {
                        }
                    }
                }
        ) {
            Column(Modifier.fillMaxSize()) {
                if (headerState == null) {
                    DateHeader(
                        look = look,
                        labels = labels,
                        compact = compactHeight,
                        showMark = true,
                        onClick = { tapUptimeMs -> dispatchHeaderAction(false, tapUptimeMs) },
                        onLongClick = { dispatchHeaderAction(true, SystemClock.uptimeMillis()) },
                        modifier = Modifier.padding(start = startPad, end = endPad, top = topPad),
                    )
                } else {
                    HomeHeader(
                        look = look,
                        labels = labels,
                        state = headerState,
                        now = now,
                        locale = locale,
                        is24Hour = is24Hour,
                        compact = compactHeight,
                        showMark = true,
                        onClick = { tapUptimeMs -> dispatchHeaderAction(false, tapUptimeMs) },
                        onLongClick = { dispatchHeaderAction(true, SystemClock.uptimeMillis()) },
                        modifier = Modifier.padding(start = startPad, end = endPad, top = topPad),
                    )
                }
                if (marginalia) {
                    MarginaliaContent(
                        quote = marginaliaQuote,
                        look = look,
                        lettering = lettering,
                        compact = compactHeight,
                        viewportHeightDp = viewportHeightDp,
                        startPad = startPad,
                        endPad = endPad,
                        bottomInset = insets.bottom,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                } else if (!compactHeight) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    top = favoritesPadding.outerTopDp.dp,
                                    bottom = favoritesPadding.outerBottomDp.dp,
                                )
                                .verticalScroll(favoritesScroll, enabled = favoritesScrollEnabled)
                                .padding(
                                    start = startPad,
                                    end = endPad,
                                    top = 12.dp,
                                    bottom = favoritesPadding.innerBottomDp.dp,
                                ),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            FavoritesContent(
                                vm = vm,
                                look = look,
                                visible = visibleFavorites,
                                compactRows = false,
                            )
                        }
                    }
                } else if (visibleFavorites.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = insets.bottom)) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = startPad, end = endPad, top = HomeCompactLayout.TOP_GAP_DP.dp),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            if (emptyFavoritesHint) {
                                BasicText(
                                    text = HomeCompactLayout.EMPTY_FAVORITES_HINT,
                                    style = PaperType.secondary(look, 16f),
                                )
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        val plan = HomeCompactLayout.plan(
                            availableHeightDp = maxHeight.value,
                            bottomInsetDp = insets.bottom.value,
                            visibleCount = visibleFavorites.size,
                        )
                        var measuredViewportPx by remember { mutableIntStateOf(0) }
                        var measuredContentPx by remember { mutableIntStateOf(0) }
                        val measuredOverflow = HomeCompactLayout.hasOverflow(
                            contentHeightPx = measuredContentPx,
                            viewportHeightPx = measuredViewportPx,
                        )
                        val hintFade = if (measuredOverflow) {
                            Modifier
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithCache {
                                    val heightDp = if (this.density > 0f) size.height / this.density else 0f
                                    val stops = ListLayoutPolicy.maskStops(
                                        listHeightDp = heightDp,
                                        topFadeDp = 0f,
                                        bottomFadeDp = 20f,
                                        bottomInsetDp = 0f,
                                    )
                                    val mask = if (stops.size >= 2) {
                                        Brush.verticalGradient(
                                            *stops.map { stop ->
                                                stop.position to Color.Black.copy(alpha = stop.alpha)
                                            }.toTypedArray(),
                                        )
                                    } else {
                                        null
                                    }
                                    onDrawWithContent {
                                        drawContent()
                                        if (mask != null) {
                                            drawRect(brush = mask, blendMode = BlendMode.DstIn)
                                        }
                                    }
                                }
                        } else {
                            Modifier
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(bottom = insets.bottom)
                                .height(plan.viewportHeightDp.dp)
                                .onSizeChanged { measuredViewportPx = it.height }
                                .then(hintFade)
                                .verticalScroll(favoritesScroll, enabled = measuredOverflow),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { measuredContentPx = it.height }
                                    .padding(
                                        start = startPad,
                                        end = endPad,
                                        bottom = if (measuredOverflow) 12.dp else 0.dp,
                                    ),
                            ) {
                                FavoritesContent(
                                    vm = vm,
                                    look = look,
                                    visible = visibleFavorites,
                                    compactRows = true,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoritesContent(
    vm: LauncherViewModel,
    look: PaperLook,
    visible: List<Favorite>,
    compactRows: Boolean,
) {
    if (visible.isEmpty()) {
        if (vm.appsLoaded && vm.favorites.isEmpty()) {
            BasicText(
                text = HomeCompactLayout.EMPTY_FAVORITES_HINT,
                style = PaperType.secondary(look, 16f),
            )
        }
        return
    }
    visible.forEach { favorite ->
        val entry = favorite.toAppEntry(isWork = favorite.userSerial != vm.mainUserSerial)
        FavoriteRow(
            entry = entry,
            isWork = entry.isWorkProfile,
            look = look,
            minHeightDp = if (compactRows) HomeCompactLayout.ROW_HEIGHT_DP else HomeMetrics.ROW_HEIGHT_DP,
            onClick = { vm.launch(entry) },
            onLongClick = { vm.openMenu(ContextTarget(entry)) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteRow(
    entry: AppEntry,
    isWork: Boolean,
    look: PaperLook,
    minHeightDp: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeightDp.dp)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "Open ${entry.displayLabel}",
                onLongClickLabel = "Options for ${entry.displayLabel}",
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics {
                contentDescription = AccessibilityLabels.app(entry.displayLabel, isWork)
                customActions = listOf(
                    CustomAccessibilityAction("Options for ${entry.displayLabel}") {
                        onLongClick()
                        true
                    }
                )
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = entry.displayLabel,
            style = PaperType.app(look, 20.6f),
        )
    }
}

val EDGE_TOUCH_WIDTH = 52.dp
