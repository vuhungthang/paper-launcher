package app.paper.launcher.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.paper.launcher.core.AccessibilityLabels
import app.paper.launcher.core.DateLabels
import app.paper.launcher.core.HomeGestures
import kotlin.math.roundToInt

data class InsetsInfo(
    val top: Dp,
    val bottom: Dp,
    val start: Dp,
    val end: Dp,
)

@Composable
fun rememberInsets(): InsetsInfo {
    val status = WindowInsets.statusBars.asPaddingValues()
    val nav = WindowInsets.navigationBars.asPaddingValues()
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current
    return InsetsInfo(
        top = maxOf(status.calculateTopPadding(), cutout.calculateTopPadding()),
        bottom = maxOf(nav.calculateBottomPadding(), cutout.calculateBottomPadding()),
        start = maxOf(nav.calculateStartPadding(layoutDirection), cutout.calculateStartPadding(layoutDirection)),
        end = maxOf(nav.calculateEndPadding(layoutDirection), cutout.calculateEndPadding(layoutDirection)),
    )
}

fun Modifier.consumePointerEvents(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { change ->
                if (!change.isConsumed) change.consume()
            }
        }
    }
}

/**
 * Pointer-only tap/long-press handler placed inside clickable/combinedClickable so it
 * receives the touch down first, consumes it (the clickable's pointer detector ignores
 * consumed downs), and reports the finger-down uptimeMillis. The outer clickable keeps
 * semantics, TalkBack actions and keyboard activation, which use callback-time uptime.
 */
@Composable
internal fun Modifier.headerTapGestures(
    onClick: ((Long) -> Unit)?,
    onLongClick: (() -> Unit)?,
): Modifier {
    if (onClick == null) return this
    val haptics = LocalHapticFeedback.current
    val currentOnClick = rememberUpdatedState(onClick)
    val currentOnLongClick = rememberUpdatedState(onLongClick)
    val currentHaptics = rememberUpdatedState(haptics)
    return pointerInput(Unit) {
        val pointerScope = this
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            val pointerId = down.id
            down.consume()
            val touchSlop = viewConfiguration.touchSlop
            val longPressEnabled = currentOnLongClick.value != null
            val longPressDeadline = SystemClock.uptimeMillis() + viewConfiguration.longPressTimeoutMillis
            var longPressFired = false
            try {
                while (true) {
                    val event = if (longPressEnabled && !longPressFired) {
                        val remaining = longPressDeadline - SystemClock.uptimeMillis()
                        if (remaining <= 0L) {
                            longPressFired = true
                            currentHaptics.value.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnLongClick.value?.invoke()
                            continue
                        }
                        val awaited = withTimeoutOrNull(remaining) { awaitPointerEvent() }
                        if (awaited == null) {
                            longPressFired = true
                            currentHaptics.value.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnLongClick.value?.invoke()
                            continue
                        }
                        awaited
                    } else {
                        awaitPointerEvent()
                    }
                    val otherPointerPressed = event.changes.any { it.id != pointerId && it.pressed }
                    if (otherPointerPressed) break
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (!change.pressed) {
                        val currentSize = pointerScope.size
                        val allowed = HomeGestures.headerTapReleaseAllowed(
                            longPressFired = longPressFired,
                            consumed = change.isConsumed,
                            movedBeyondSlop = HomeGestures.movedBeyondSlop(
                                down.position.x,
                                down.position.y,
                                change.position.x,
                                change.position.y,
                                touchSlop,
                            ),
                            inBounds = HomeGestures.pointInBounds(
                                x = change.position.x,
                                y = change.position.y,
                                width = currentSize.width,
                                height = currentSize.height,
                            ),
                            otherPointerPressed = otherPointerPressed,
                        )
                        if (allowed) {
                            change.consume()
                            currentOnClick.value?.invoke(down.uptimeMillis)
                        } else if (longPressFired) {
                            change.consume()
                        }
                        break
                    }
                    if (longPressFired) {
                        change.consume()
                        continue
                    }
                    if (change.isConsumed) break
                    if (HomeGestures.movedBeyondSlop(
                            down.position.x,
                            down.position.y,
                            change.position.x,
                            change.position.y,
                            touchSlop,
                        )
                    ) {
                        break
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }
}

fun Modifier.hideAccessibilityWhen(hidden: Boolean): Modifier =
    if (hidden) clearAndSetSemantics { } else this

@Composable
fun HandwrittenMark(
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 1.3.dp,
) {
    Canvas(modifier) {
        val sx = size.width / 56f
        val sy = size.height / 22f
        val path = Path().apply {
            moveTo(2f * sx, 15f * sy)
            cubicTo(7f * sx, 6f * sy, 12f * sx, 5f * sy, 13f * sx, 10f * sy)
            cubicTo(14f * sx, 15f * sy, 8f * sx, 16f * sy, 10f * sx, 11f * sy)
            cubicTo(13f * sx, 3f * sy, 20f * sx, 4f * sy, 22f * sx, 10f * sy)
            cubicTo(24f * sx, 16f * sy, 30f * sx, 15f * sy, 33f * sx, 9f * sy)
            cubicTo(36f * sx, 4f * sy, 41f * sx, 6f * sy, 42f * sx, 11f * sy)
            cubicTo(43f * sx, 15f * sy, 48f * sx, 13f * sy, 54f * sx, 7f * sy)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = strokeWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

private const val GRAIN_ALPHA = 6f / 255f

private fun createPaperGrainBrush(dark: Boolean): ShaderBrush {
    val tile = 72
    val pixels = IntArray(tile * tile)
    val random = java.util.Random(if (dark) 11L else 23L)
    val mean = if (dark) 189.0 else 187.0
    val stdDev = if (dark) 33.0 else 28.0
    for (index in pixels.indices) {
        val gray = (mean + random.nextGaussian() * stdDev).roundToInt().coerceIn(0, 255)
        pixels[index] = (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
    }
    val bitmap = Bitmap.createBitmap(pixels, tile, tile, Bitmap.Config.ARGB_8888)
    return ShaderBrush(BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT))
}

private object PaperGrain {
    private val lightBrush: ShaderBrush by lazy { createPaperGrainBrush(dark = false) }
    private val darkBrush: ShaderBrush by lazy { createPaperGrainBrush(dark = true) }

    fun brush(dark: Boolean): ShaderBrush = if (dark) darkBrush else lightBrush
}

@Composable
fun Modifier.paperSurface(look: PaperLook, offset: Offset = Offset.Zero): Modifier {
    val brush = remember(look.dark, look.grain) {
        if (look.grain) PaperGrain.brush(look.dark) else null
    }
    return drawBehind {
        drawRect(look.background)
        if (brush != null) {
            if (offset.x == 0f && offset.y == 0f) {
                drawRect(brush = brush, alpha = GRAIN_ALPHA)
            } else {
                translate(left = -offset.x, top = -offset.y) {
                    drawRect(
                        brush = brush,
                        topLeft = offset,
                        size = size,
                        alpha = GRAIN_ALPHA,
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DateHeader(
    look: PaperLook,
    labels: DateLabels,
    compact: Boolean,
    showMark: Boolean,
    modifier: Modifier = Modifier,
    onClick: ((Long) -> Unit)? = null,
    onClickLabel: String = "Open all apps",
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String = AccessibilityLabels.HEADER_OPTIONS_ACTION,
) {
    val dateSize = if (compact) 29.0f else 35.1f
    val interaction = remember { MutableInteractionSource() }
    val baseModifier = if (onClick != null) {
        val clickModifier = if (onLongClick != null) {
            modifier.combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = onClickLabel,
                onLongClickLabel = onLongClickLabel,
                onLongClick = onLongClick,
                onClick = { onClick(SystemClock.uptimeMillis()) },
            )
        } else {
            modifier.clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = { onClick(SystemClock.uptimeMillis()) },
            )
        }
        clickModifier
            .headerTapGestures(onClick = onClick, onLongClick = onLongClick)
            .semantics {
                contentDescription = AccessibilityLabels.date(labels.weekday, labels.monthDay)
            }
    } else {
        modifier
    }
    Column(baseModifier) {
        BasicText(
            text = labels.weekday,
            style = PaperType.date(look, compact),
        )
        BasicText(
            text = labels.monthDay,
            style = PaperType.dateItalic(look, dateSize),
        )
        if (showMark) {
            Spacer(Modifier.height(19.8.dp))
            HandwrittenMark(
                color = look.ink,
                modifier = Modifier.size(width = 42.7.dp, height = 16.8.dp),
            )
        }
    }
}

@Composable
fun TextAction(
    text: String,
    look: PaperLook,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = text }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = text,
            style = PaperType.app(look, 18f, if (enabled) 1f else 0.4f).copy(
                fontWeight = FontWeight(500),
            ),
        )
    }
}

@Composable
fun SmallAction(
    text: String,
    look: PaperLook,
    enabled: Boolean = true,
    description: String? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description ?: text }
            .padding(top = 12.dp, bottom = 12.dp, end = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = text,
            style = PaperType.secondary(look, 14f, 500).copy(
                color = look.ink.copy(alpha = if (enabled) 1f else 0.4f),
            ),
        )
    }
}

@Composable
fun MenuAction(
    text: String,
    look: PaperLook,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = text }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = text,
            style = PaperType.app(look, 18f, if (enabled) 1f else 0.4f),
        )
    }
}

@Composable
fun QuietMessage(text: String, look: PaperLook, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = PaperType.secondary(look, 15f, 500).copy(color = look.ink),
            modifier = Modifier
                .background(look.background)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    look: PaperLook,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .semantics(mergeDescendants = true) { contentDescription = "Search apps" },
            singleLine = true,
            textStyle = PaperType.app(look, 20.6f),
            cursorBrush = SolidColor(if (look.mono) look.ink else look.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        BasicText(
                            text = "Search",
                            style = PaperType.app(look, 20.6f, PaperLooks.secondaryInkAlpha),
                        )
                    }
                    innerTextField()
                }
            },
        )
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 48.dp)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = { onValueChange("") },
                    )
                    .semantics { contentDescription = "Clear search" }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "Clear",
                    style = PaperType.secondary(look, 15f, 500).copy(color = look.ink),
                )
            }
        }
    }
}

@Composable
fun ScrimTap(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Dismiss",
                role = Role.Button,
                onClick = onDismiss,
            )
            .semantics { contentDescription = "Dismiss" }
    )
}
