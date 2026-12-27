package app.paper.launcher.ui

import android.graphics.Rect
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.paper.launcher.core.EdgeScrubController
import app.paper.launcher.core.EdgeStripGeometry
import app.paper.launcher.core.LetterStripGeometry
import kotlin.math.abs

@Composable
fun EdgeAlphabetOverlay(
    vm: LauncherViewModel,
    look: PaperLook,
    motionMs: Int,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val view = LocalView.current
    val insets = rememberInsets()
    val layoutDirection = LocalLayoutDirection.current
    val rtl = layoutDirection == LayoutDirection.Rtl
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val endInset = maxOf(cutout.calculateEndPadding(layoutDirection), insets.end)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val compactHeight = maxHeight < 600.dp
        val stripTop = if (compactHeight) insets.top + 24.dp else maxOf(90.dp, insets.top + 56.dp)
        val stripBottom = if (compactHeight) insets.bottom + 24.dp else maxOf(90.dp, insets.bottom + 56.dp)
        val stripHeight = (maxHeight - stripTop - stripBottom).coerceAtLeast(120.dp)
        val stripHeightDp = stripHeight.value
        val stripTopPx = with(density) { stripTop.toPx() }
        val stripHeightPx = with(density) { stripHeight.toPx() }
        val touchWidthPx = with(density) { EDGE_TOUCH_WIDTH.toPx() }
        val endInsetPx = with(density) { endInset.toPx() }
        val viewWidthPx = with(density) { maxWidth.roundToPx() }
        val viewHeightPx = with(density) { maxHeight.roundToPx() }
        val touchRect = remember(
            viewWidthPx,
            viewHeightPx,
            stripTopPx,
            stripHeightPx,
            touchWidthPx,
            endInsetPx,
            rtl,
        ) {
            EdgeStripGeometry.touchRect(
                viewWidth = viewWidthPx,
                viewHeight = viewHeightPx,
                stripTopPx = stripTopPx,
                stripHeightPx = stripHeightPx,
                edgeWidthPx = touchWidthPx,
                endInsetPx = endInsetPx,
                rtl = rtl,
            )
        }
        val exclusionRect = remember(touchRect) {
            EdgeStripGeometry.exclusionRect(touchRect)
        }
        val active = vm.menuTarget == null && !vm.showOptions && vm.picker == null

        DisposableEffect(view, active, exclusionRect) {
            if (active) {
                val rect = Rect(exclusionRect.left, exclusionRect.top, exclusionRect.right, exclusionRect.bottom)
                runCatching { view.systemGestureExclusionRects = listOf(rect) }
            } else {
                runCatching { view.systemGestureExclusionRects = emptyList() }
            }
            onDispose {
                runCatching { view.systemGestureExclusionRects = emptyList() }
            }
        }

        val alpha by animateFloatAsState(
            targetValue = if (vm.alphabetVisible) 1f else 0f,
            animationSpec = tween(durationMillis = motionMs, easing = FastOutSlowInEasing),
            label = "alphabetAlpha",
        )

        if (alpha > 0.001f) {
            AlphabetStrip(
                look = look,
                letters = vm.alphabetLetters,
                selected = vm.selectedLetter,
                stripHeight = stripHeight,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = stripTop, end = endInset)
                    .width(44.2.dp)
                    .height(stripHeight)
                    .graphicsLayer { this.alpha = alpha },
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = stripTop, end = endInset)
                .width(EDGE_TOUCH_WIDTH)
                .height(stripHeight)
                .pointerInput(vm, vm.scrubCancelSignal, stripHeightPx, stripHeightDp, look) {
                    val densityValue = this.density
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val scrub = EdgeScrubController(
                            canContinue = {
                                vm.screen == LauncherScreen.ALL_APPS && vm.alphabetVisible
                            },
                        ) { y ->
                            val letters = vm.alphabetLetters
                            val layout = LetterStripGeometry.layout(
                                stripHeightDp = stripHeightDp,
                                letters = letters,
                                selectedIndex = letters.indexOf(vm.selectedLetter).coerceAtLeast(0),
                                maxLetterDp = look.letterSizeDp,
                                maxSelectedDp = look.selectedLetterSizeDp,
                            )
                            layout.letterAt(y / densityValue, letters)
                        }
                        val initial = scrub.down(down.position.y)
                        vm.beginAlphabet(initial)
                        tickHaptic(view)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                // Up, system Back-gesture cancel and rotation cancellation all
                                // arrive with the pointer unpressed (or gone): end before any
                                // letter change or haptic so the cancel itself emits neither.
                                if (!change.pressed) break
                                val letter = scrub.move(change.position.y)
                                if (!scrub.active) break
                                if (letter != null && vm.selectLetter(letter)) {
                                    tickHaptic(view)
                                }
                            }
                        } finally {
                            scrub.end()
                            vm.endAlphabet()
                        }
                    }
                },
        )
    }
}

@Composable
private fun AlphabetStrip(
    look: PaperLook,
    letters: List<Char>,
    selected: Char,
    stripHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val selectedIndex = letters.indexOf(selected).coerceAtLeast(0)
    val layout = LetterStripGeometry.layout(
        stripHeightDp = stripHeight.value,
        letters = letters,
        selectedIndex = selectedIndex,
        maxLetterDp = look.letterSizeDp,
        maxSelectedDp = look.selectedLetterSizeDp,
    )
    val baseSp = with(density) { layout.baseLetterDp.dp.toSp() }
    val selectedSp = with(density) { layout.selectedLetterDp.dp.toSp() }

    Box(modifier.clearAndSetSemantics { }) {
        Canvas(Modifier.fillMaxSize()) {
            if (letters.isNotEmpty()) {
                val centerDp = layout.centersDp.getOrElse(selectedIndex) { stripHeight.value / 2f }
                drawCircle(
                    color = look.thumbColor,
                    radius = 32.dp.toPx(),
                    center = Offset(size.width, with(density) { centerDp.dp.toPx() }),
                )
            }
        }
        letters.forEachIndexed { index, ch ->
            val isSelected = ch == selected
            val distance = abs(index - selectedIndex)
            val letterAlpha = when {
                isSelected -> 1f
                distance == 1 -> look.alphabetNearAlpha
                else -> look.alphabetLetterAlpha
            }
            val color = if (isSelected && !look.mono) look.accent else look.ink
            val letterDp = if (isSelected) layout.selectedLetterDp else layout.baseLetterDp
            val centerDp = layout.centersDp.getOrElse(index) { stripHeight.value / 2f }
            BasicText(
                text = ch.toString(),
                style = TextStyle(
                    fontFamily = PaperFonts.Inter,
                    fontWeight = FontWeight(if (isSelected) look.selectedLetterWeight else 500),
                    fontSize = if (isSelected) selectedSp else baseSp,
                    lineHeight = if (isSelected) selectedSp else baseSp,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.None,
                        mode = LineHeightStyle.Mode.Fixed,
                    ),
                    textAlign = TextAlign.Center,
                    color = color.copy(alpha = letterAlpha),
                ),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(
                        x = if (isSelected) (-6.9).dp else 0.dp,
                        y = (centerDp - letterDp / 2f).dp,
                    ),
            )
        }
    }
}

private fun tickHaptic(view: View) {
    runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
}
