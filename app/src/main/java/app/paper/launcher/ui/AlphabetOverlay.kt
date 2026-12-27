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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val endInset = maxOf(cutout.calculateEndPadding(layoutDirection), insets.end)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val compactHeight = maxHeight < 600.dp
        val stripTop = if (compactHeight) insets.top + 24.dp else maxOf(90.dp, insets.top + 56.dp)
        val stripBottom = if (compactHeight) insets.bottom + 24.dp else maxOf(90.dp, insets.bottom + 56.dp)
        val stripHeight = (maxHeight - stripTop - stripBottom).coerceAtLeast(120.dp)
        val stripTopPx = with(density) { stripTop.toPx() }
        val stripHeightPx = with(density) { stripHeight.toPx() }
        val touchWidthPx = with(density) { EDGE_TOUCH_WIDTH.toPx() }
        val endInsetPx = with(density) { endInset.toPx() }
        val exclusionHeightPx = with(density) { EXCLUSION_HEIGHT.toPx() }
        val active = vm.menuTarget == null && !vm.showOptions && vm.picker == null

        DisposableEffect(view, active, stripTopPx, stripHeightPx, touchWidthPx, endInsetPx, exclusionHeightPx) {
            if (active) {
                // The system caps gesture exclusion to 200dp vertically per edge. Request
                // exactly the bottom 200dp of the alphabet strip (aosp keeps the bottom
                // portion when a taller rect is clamped), so behaviour is deterministic.
                val right = (view.width - endInsetPx).toInt().coerceIn(0, view.width)
                val left = (right - touchWidthPx).toInt().coerceAtLeast(0)
                val bottom = (stripTopPx + stripHeightPx).toInt().coerceIn(0, view.height)
                val top = (bottom - exclusionHeightPx).toInt().coerceAtLeast(stripTopPx.toInt()).coerceIn(0, view.height)
                runCatching {
                    view.systemGestureExclusionRects = listOf(Rect(left, top, right, bottom))
                }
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
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(end = endInset),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(EDGE_TOUCH_WIDTH)
                    .pointerInput(vm, stripTopPx, stripHeightPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val initial = LetterStripGeometry.letterAt(
                                y = down.position.y,
                                top = stripTopPx,
                                height = stripHeightPx,
                                letters = vm.alphabetLetters,
                            )
                            vm.beginAlphabet(initial)
                            tickHaptic(view)
                            var last = initial
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    change.consume()
                                    if (!change.pressed) break
                                    val letter = LetterStripGeometry.letterAt(
                                        y = change.position.y,
                                        top = stripTopPx,
                                        height = stripHeightPx,
                                        letters = vm.alphabetLetters,
                                    )
                                    if (letter != last) {
                                        last = letter
                                        vm.selectLetter(letter)
                                        tickHaptic(view)
                                    }
                                }
                            } finally {
                                vm.endAlphabet()
                            }
                        }
                    },
            )
        }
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
    val fitDp = ((stripHeight.value - 18f) / letters.size.coerceAtLeast(1)) * 0.92f
    val baseDp = minOf(look.letterSizeDp, fitDp.coerceAtLeast(4f))
    val selectedDp = minOf(look.selectedLetterSizeDp, (fitDp * 1.4f).coerceAtLeast(5f))
    val baseSp = with(density) { baseDp.dp.toSp() }
    val selectedSp = with(density) { selectedDp.dp.toSp() }
    val selectedIndex = letters.indexOf(selected).coerceAtLeast(0)

    Box(modifier.clearAndSetSemantics { }) {
        Canvas(Modifier.fillMaxSize()) {
            if (letters.isNotEmpty()) {
                val pad = 7.6.dp.toPx()
                val usable = (size.height - pad * 2).coerceAtLeast(1f)
                val y = if (letters.size <= 1) size.height / 2f else pad + usable * (selectedIndex.toFloat() / (letters.size - 1))
                drawCircle(
                    color = look.thumbColor,
                    radius = 32.dp.toPx(),
                    center = Offset(size.width, y),
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 7.6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEachIndexed { index, ch ->
                val isSelected = ch == selected
                val distance = abs(index - selectedIndex)
                val letterAlpha = when {
                    isSelected -> 1f
                    distance == 1 -> look.alphabetNearAlpha
                    else -> look.alphabetLetterAlpha
                }
                val color = if (isSelected && !look.mono) look.accent else look.ink
                BasicText(
                    text = ch.toString(),
                    style = TextStyle(
                        fontFamily = PaperFonts.Inter,
                        fontWeight = FontWeight(if (isSelected) look.selectedLetterWeight else 500),
                        fontSize = if (isSelected) selectedSp else baseSp,
                        lineHeight = if (isSelected) selectedSp else baseSp,
                        textAlign = TextAlign.Center,
                        color = color.copy(alpha = letterAlpha),
                    ),
                    modifier = Modifier.offset(x = if (isSelected) (-6.9).dp else 0.dp),
                )
            }
        }
    }
}

private fun tickHaptic(view: View) {
    runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
}

private val EXCLUSION_HEIGHT = 200.dp
