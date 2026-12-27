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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.paper.launcher.core.AccessibilityLabels
import app.paper.launcher.core.DateLabels
import app.paper.launcher.core.HomeGestures
import app.paper.launcher.core.HomeMetrics
import app.paper.launcher.model.AppEntry
import kotlin.math.abs

@Composable
fun HomeScreen(
    vm: LauncherViewModel,
    look: PaperLook,
    labels: DateLabels,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val insets = rememberInsets()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val compactHeight = maxHeight < 600.dp
        val topPad = if (compactHeight) insets.top + 8.dp else maxOf(128.2.dp, insets.top + 48.dp)
        val startPad = HomeMetrics.LEFT_MARGIN_DP.dp + insets.start
        val endPad = 60.dp + insets.end
        val edgeZonePx = with(density) { EDGE_TOUCH_WIDTH.toPx() }
        val swipeThresholdPx = with(density) { 46.dp.toPx() }
        val favoritesScroll = rememberScrollState()
        val favoritesScrollEnabled = HomeGestures.favoritesScrollEnabled(favoritesScroll.maxValue)
        val favoritesPadding = HomeGestures.favoritesPadding(
            scrollEnabled = favoritesScrollEnabled,
            bottomInsetDp = insets.bottom.value,
            bottomGapDp = HomeMetrics.BOTTOM_GAP_DP,
        )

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
                .pointerInput(vm, edgeZonePx, swipeThresholdPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (HomeGestures.isInEdgeZone(down.position.x, size.width, edgeZonePx)) {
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
                                        vm.openOptions()
                                        continue
                                    }
                                    val awaited = withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                    if (awaited == null) {
                                        longPressEligible = false
                                        longPressFired = true
                                        vm.openOptions()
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
                DateHeader(
                    look = look,
                    labels = labels,
                    compact = compactHeight,
                    showMark = true,
                    onClick = vm::openAllApps,
                    actions = listOf(
                        CustomAccessibilityAction("Home options") {
                            vm.openOptions()
                            true
                        }
                    ),
                    modifier = Modifier.padding(start = startPad, end = endPad, top = topPad),
                )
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
                        val visible = vm.visibleFavorites
                        if (visible.isEmpty()) {
                            if (vm.appsLoaded && vm.favorites.isEmpty()) {
                                BasicText(
                                    text = "Long press empty space to add favorites",
                                    style = PaperType.secondary(look, 16f),
                                )
                            }
                        } else {
                            visible.forEach { favorite ->
                                val entry = favorite.toAppEntry(isWork = favorite.userSerial != vm.mainUserSerial)
                                FavoriteRow(
                                    entry = entry,
                                    isWork = entry.isWorkProfile,
                                    look = look,
                                    onClick = { vm.launch(entry) },
                                    onLongClick = { vm.openMenu(ContextTarget(entry)) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteRow(
    entry: AppEntry,
    isWork: Boolean,
    look: PaperLook,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HomeMetrics.ROW_HEIGHT_DP.dp)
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
