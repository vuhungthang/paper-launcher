package app.paper.launcher.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.paper.launcher.core.CalendarStyle
import app.paper.launcher.core.ClockStyle
import app.paper.launcher.core.DefaultLauncherPolicy
import app.paper.launcher.core.FavoriteListOps
import app.paper.launcher.core.HomeMode
import app.paper.launcher.core.LetteringPolicy
import app.paper.launcher.core.LetteringRole
import app.paper.launcher.core.LetteringStyle
import app.paper.launcher.core.ListLayoutPolicy
import app.paper.launcher.core.MarginaliaQuotes
import app.paper.launcher.core.ListScreenKind
import app.paper.launcher.core.OverlayInsets
import app.paper.launcher.core.QueryScrollTracker
import app.paper.launcher.core.StyleSetting
import app.paper.launcher.model.AppEntry
import app.paper.launcher.model.Favorite

@Composable
fun ContextMenuOverlay(vm: LauncherViewModel, look: PaperLook, insets: InsetsInfo) {
    val target = vm.menuTarget ?: return
    val entry = target.entry
    val isFavorite = vm.isFavorite(entry.key)
    val favoritesFull = vm.visibleFavorites.size >= FavoriteListOps.MAX_VISIBLE
    val systemStateKnown = vm.isSystemStateKnown(entry)
    val canUninstall = vm.canOfferUninstall(entry)
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val safeBottomInset = OverlayInsets.bottomInsetDp(
        imeBottomDp = imeBottom.value,
        navigationBarsInsetDp = insets.bottom.value,
    ).dp

    var sheetTop by remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxSize()) {
        ScrimTap(onDismiss = vm::closeMenu, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                .onGloballyPositioned { coordinates ->
                    val top = coordinates.positionInRoot().y
                    if (top != sheetTop) sheetTop = top
                }
                .paperSurface(look, Offset(0f, sheetTop))
                .consumePointerEvents()
                .padding(bottom = safeBottomInset)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 28.dp + insets.start,
                    end = 28.dp + insets.end,
                    top = 20.dp,
                    bottom = 20.dp,
                ),
        ) {
            BasicText(
                text = entry.displayLabel,
                style = PaperType.app(look, 20.6f).copy(fontWeight = androidx.compose.ui.text.font.FontWeight(600)),
            )
            Spacer(Modifier.height(8.dp))
            MenuAction("App info", look) { vm.openAppInfo(entry) }
            if (canUninstall) {
                MenuAction("Uninstall", look) { vm.uninstall(entry) }
            } else if (systemStateKnown && entry.isSystemApp) {
                BasicText(
                    text = "System app — cannot be uninstalled.",
                    style = PaperType.secondary(look, 13f),
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            if (isFavorite) {
                MenuAction("Remove from favorites", look) { vm.toggleFavoriteFor(entry) }
            } else {
                MenuAction(
                    text = if (favoritesFull) "Add to favorites (full)" else "Add to favorites",
                    look = look,
                    enabled = !favoritesFull,
                ) { vm.toggleFavoriteFor(entry) }
            }
            MenuAction("Cancel", look) { vm.closeMenu() }
        }
    }
}

@Composable
fun OptionsOverlay(vm: LauncherViewModel, look: PaperLook, insets: InsetsInfo) {
    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        vm.onRoleRequestFinished(result.resultCode)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .paperSurface(look)
            .consumePointerEvents()
            .imePadding()
            .padding(top = insets.top, bottom = insets.bottom)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 36.6.dp + insets.start,
                end = 28.dp + insets.end,
                top = 20.dp,
                bottom = 24.dp,
            ),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = "Home",
                style = PaperType.app(look, 24f).copy(fontWeight = androidx.compose.ui.text.font.FontWeight(600)),
                modifier = Modifier.weight(1f),
            )
            TextAction("Done", look) { vm.closeOptions() }
        }
        Spacer(Modifier.height(24.dp))
        if (DefaultLauncherPolicy.showSetDefaultRow(vm.defaultLauncherState)) {
            TextAction("Set as default launcher", look) {
                val intent = vm.createHomeRoleRequestIntent()
                if (intent == null) {
                    vm.onRoleUnavailable()
                } else {
                    try {
                        roleLauncher.launch(intent)
                    } catch (_: Throwable) {
                        vm.onRoleUnavailable()
                    }
                }
            }
            if (DefaultLauncherPolicy.showChooseInHomeSettingsRow(
                    state = vm.defaultLauncherState,
                    chooseHint = vm.showChooseHomeSettings,
                )
            ) {
                TextAction("Choose in Home settings", look) { vm.openHomeSettings() }
            }
            Spacer(Modifier.height(28.dp))
        }
        SectionLabel("Style", look)
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            StyleOption("Mono", selected = vm.style == StyleSetting.MONO, look = look) {
                vm.updateStyle(StyleSetting.MONO)
            }
            StyleOption("Paper", selected = vm.style == StyleSetting.PAPER, look = look) {
                vm.updateStyle(StyleSetting.PAPER)
            }
        }
        Spacer(Modifier.height(28.dp))
        SectionLabel("Home", look)
        OptionGroup(
            options = listOf(
                ChoiceOption("Favorites", "Favorites", vm.homeMode == HomeMode.FAVORITES),
                ChoiceOption("Marginalia", "Marginalia", vm.homeMode == HomeMode.MARGINALIA),
            ),
            look = look,
            onSelect = { index -> vm.updateHomeMode(HomeMode.entries[index]) },
        )
        if (vm.homeMode == HomeMode.MARGINALIA) {
            Spacer(Modifier.height(28.dp))
            MarginaliaQuotesEditor(vm = vm, look = look)
        }
        Spacer(Modifier.height(28.dp))
        SectionLabel("Clock", look)
        OptionGroup(
            options = listOf(
                ChoiceOption("None", "None", vm.clockStyle == ClockStyle.NONE),
                ChoiceOption("Digital", "Digital", vm.clockStyle == ClockStyle.DIGITAL),
                ChoiceOption("Words", "Words", vm.clockStyle == ClockStyle.WORDS),
                ChoiceOption("Analog", "Analog", vm.clockStyle == ClockStyle.ANALOG),
            ),
            look = look,
            onSelect = { index -> vm.updateClockStyle(ClockStyle.entries[index]) },
        )
        Spacer(Modifier.height(24.dp))
        SectionLabel("Calendar", look)
        OptionGroup(
            options = listOf(
                ChoiceOption("Full", "Full date", vm.calendarStyle == CalendarStyle.FULL),
                ChoiceOption("Short", "Short date", vm.calendarStyle == CalendarStyle.SHORT),
                ChoiceOption("Week", "Week", vm.calendarStyle == CalendarStyle.WEEK),
                ChoiceOption("Month", "Month", vm.calendarStyle == CalendarStyle.MONTH),
            ),
            look = look,
            onSelect = { index -> vm.updateCalendarStyle(CalendarStyle.entries[index]) },
        )
        Spacer(Modifier.height(24.dp))
        SectionLabel("Lettering", look)
        LetteringOptionGroup(vm = vm, look = look)
        Spacer(Modifier.height(28.dp))
        SectionLabel("Favorites", look)
        if (vm.favorites.isEmpty()) {
            BasicText(
                text = "No favorites yet. Long press any app to add it, or add one below.",
                style = PaperType.secondary(look, 15f),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        vm.favorites.forEachIndexed { index, favorite ->
            val available = !vm.appsLoaded || vm.visibleFavorites.any { it.key == favorite.key }
            FavoriteEditRow(
                index = index,
                favorite = favorite,
                available = available,
                count = vm.favorites.size,
                look = look,
                onUp = { vm.moveFavorite(index, -1) },
                onDown = { vm.moveFavorite(index, 1) },
                onReplace = { vm.openPicker(PickerRequest.Replace(favorite.key)) },
                onRemove = { vm.removeFavorite(favorite.key) },
            )
        }
        Spacer(Modifier.height(12.dp))
        if (vm.visibleFavorites.size < FavoriteListOps.MAX_VISIBLE) {
            TextAction("Add favorite", look) { vm.openPicker(PickerRequest.Add) }
        } else {
            BasicText(
                text = "Favorites are full (6). Replace or remove one to add another.",
                style = PaperType.secondary(look, 14f),
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
        SectionLabel("Default home app", look)
        TextAction("Change default home app", look) { vm.openHomeSettings() }
    }
}

@Composable
private fun MarginaliaQuotesEditor(vm: LauncherViewModel, look: PaperLook) {
    var quoteText by remember { mutableStateOf("") }
    var attributionText by remember { mutableStateOf("") }
    SectionLabel("Daily quote", look)
    BasicText(
        text = if (vm.customQuotes.isEmpty()) {
            "Add a passage of your own, or leave this empty and Marginalia will show one of its built-in quotes each day."
        } else {
            "Your quotes rotate daily on the home screen. Deleting them all returns to the built-in quotes."
        },
        style = PaperType.secondary(look, 14f),
        modifier = Modifier.padding(top = 8.dp),
    )
    TextAction(
        text = "Next quote",
        look = look,
        enabled = vm.canAdvanceMarginaliaQuote,
    ) { vm.nextMarginaliaQuote() }
    QuoteTextField(
        value = quoteText,
        onValueChange = { quoteText = it },
        placeholder = "Quote",
        look = look,
        minLines = 2,
        maxLines = 5,
        modifier = Modifier.padding(top = 12.dp),
    )
    QuoteTextField(
        value = attributionText,
        onValueChange = { attributionText = it },
        placeholder = "Attribution (optional)",
        look = look,
        minLines = 1,
        maxLines = 2,
        modifier = Modifier.padding(top = 4.dp),
    )
    Spacer(Modifier.height(4.dp))
    TextAction(
        text = "Add quote",
        look = look,
        enabled = MarginaliaQuotes.hasVisibleText(quoteText),
    ) {
        if (vm.addCustomQuote(quoteText, attributionText)) {
            quoteText = ""
            attributionText = ""
        }
    }
    vm.customQuotes.forEachIndexed { index, quote ->
        Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            BasicText(
                text = quote.text,
                style = PaperType.app(look, 16f),
                overflow = TextOverflow.Visible,
            )
            quote.attribution?.takeIf { it.isNotBlank() }?.let { attribution ->
                BasicText(
                    text = attribution,
                    style = PaperType.secondary(look, 13f),
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            SmallAction(
                text = "Delete",
                look = look,
                description = "Delete quote: ${quote.text}",
            ) { vm.removeCustomQuote(index) }
        }
    }
}

@Composable
private fun QuoteTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    look: PaperLook,
    minLines: Int,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { contentDescription = placeholder },
        textStyle = PaperType.app(look, 17f),
        cursorBrush = SolidColor(if (look.mono) look.ink else look.accent),
        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Default),
        minLines = minLines,
        maxLines = maxLines,
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    BasicText(
                        text = placeholder,
                        style = PaperType.app(look, 17f, PaperLooks.secondaryInkAlpha),
                    )
                }
                innerTextField()
            }
        },
    )
}

private data class ChoiceOption(
    val label: String,
    val description: String,
    val selected: Boolean,
    val lettering: LetteringStyle? = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionGroup(
    options: List<ChoiceOption>,
    look: PaperLook,
    onSelect: (Int) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        options.forEachIndexed { index, option ->
            StyleOption(
                label = option.label,
                selected = option.selected,
                look = look,
                description = option.description,
                lettering = option.lettering,
            ) { onSelect(index) }
        }
    }
}

@Composable
private fun SectionLabel(text: String, look: PaperLook) {
    BasicText(
        text = text.uppercase(),
        style = PaperType.sectionLabel(look),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LetteringOptionGroup(vm: LauncherViewModel, look: PaperLook) {
    val options = listOf(
        ChoiceOption("Print", "Print", vm.letteringStyle == LetteringStyle.PRINT, LetteringStyle.PRINT),
        ChoiceOption("Patrick", "Patrick", vm.letteringStyle == LetteringStyle.PATRICK, LetteringStyle.PATRICK),
        ChoiceOption("Dancing", "Dancing", vm.letteringStyle == LetteringStyle.DANCING, LetteringStyle.DANCING),
        ChoiceOption("Caveat", "Caveat", vm.letteringStyle == LetteringStyle.CAVEAT, LetteringStyle.CAVEAT),
        ChoiceOption("Reenie", "Reenie", vm.letteringStyle == LetteringStyle.REENIE, LetteringStyle.REENIE),
    )
    val spacing = 14.dp
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup().padding(top = 4.dp)) {
        val density = LocalDensity.current
        val textMeasurer = rememberTextMeasurer()
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val spacingPx = with(density) { spacing.toPx() }
        val minWidthPx = with(density) { 48.dp.toPx() }
        val endPaddingPx = with(density) { 4.dp.toPx() }
        val itemWidths = options.map { option ->
            val style = letteringOptionTextStyle(look, option.lettering, selected = true)
            val textWidth = textMeasurer.measure(text = option.label, style = style).size.width.toFloat()
            maxOf(minWidthPx, textWidth + endPaddingPx)
        }
        val fitsOneLine = itemWidths.sum() + spacingPx * (options.size - 1) <= maxWidthPx + 1f
        if (fitsOneLine) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                options.forEachIndexed { index, option ->
                    StyleOption(
                        label = option.label,
                        selected = option.selected,
                        look = look,
                        description = option.description,
                        lettering = option.lettering,
                    ) { vm.updateLetteringStyle(LetteringStyle.entries[index]) }
                }
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    options.take(3).forEachIndexed { offset, option ->
                        val index = offset
                        StyleOption(
                            label = option.label,
                            selected = option.selected,
                            look = look,
                            description = option.description,
                            lettering = option.lettering,
                        ) { vm.updateLetteringStyle(LetteringStyle.entries[index]) }
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    options.drop(3).forEachIndexed { offset, option ->
                        val index = offset + 3
                        StyleOption(
                            label = option.label,
                            selected = option.selected,
                            look = look,
                            description = option.description,
                            lettering = option.lettering,
                        ) { vm.updateLetteringStyle(LetteringStyle.entries[index]) }
                    }
                }
            }
        }
    }
}

private fun letteringOptionTextStyle(
    look: PaperLook,
    lettering: LetteringStyle?,
    selected: Boolean,
): TextStyle {
    val handwrittenStyle = lettering?.takeIf { LetteringPolicy.usesHandwrittenHeader(it) }
    val alpha = when {
        selected -> 1f
        handwrittenStyle != null ->
            LetteringPolicy.secondaryInkAlpha(handwrittenStyle, PaperLooks.secondaryInkAlpha)
        else -> PaperLooks.secondaryInkAlpha
    }
    return if (handwrittenStyle != null) {
        PaperType.lettering(
            look = look,
            style = handwrittenStyle,
            size = 18f,
            alpha = alpha,
            weight = 400,
            role = LetteringRole.WORD,
        )
    } else {
        PaperType.app(
            look = look,
            size = 18f,
            alpha = alpha,
        ).copy(fontWeight = androidx.compose.ui.text.font.FontWeight(if (selected) 600 else 400))
    }
}

@Composable
private fun StyleOption(
    label: String,
    selected: Boolean,
    look: PaperLook,
    description: String? = null,
    lettering: LetteringStyle? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val textStyle = letteringOptionTextStyle(look, lettering, selected)
    val handwritten = lettering != null && LetteringPolicy.usesHandwrittenHeader(lettering)
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = description ?: label }
            .padding(top = 10.dp, bottom = 10.dp, end = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = label,
            style = textStyle,
            overflow = if (handwritten) TextOverflow.Visible else TextOverflow.Clip,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavoriteEditRow(
    index: Int,
    favorite: Favorite,
    available: Boolean,
    count: Int,
    look: PaperLook,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = favorite.displayLabel,
                style = PaperType.app(look, 19f),
                modifier = Modifier.weight(1f),
            )
            if (!available) {
                BasicText(
                    text = "Not shown",
                    style = PaperType.secondary(look, 12f),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallAction(
                    text = "Up",
                    look = look,
                    enabled = index > 0,
                    description = "Move ${favorite.displayLabel} up",
                    onClick = onUp,
                )
                SmallAction(
                    text = "Down",
                    look = look,
                    enabled = index < count - 1,
                    description = "Move ${favorite.displayLabel} down",
                    onClick = onDown,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallAction(
                    text = "Replace",
                    look = look,
                    description = "Replace ${favorite.displayLabel}",
                    onClick = onReplace,
                )
                SmallAction(
                    text = "Remove",
                    look = look,
                    description = "Remove ${favorite.displayLabel}",
                    onClick = onRemove,
                )
            }
        }
    }
}

@Composable
fun PickerOverlay(vm: LauncherViewModel, look: PaperLook, insets: InsetsInfo) {
    val request = vm.picker ?: return
    val title = when (request) {
        PickerRequest.Add -> "Add favorite"
        is PickerRequest.Replace -> {
            val label = vm.favorites.firstOrNull { it.key == request.key }?.displayLabel
            if (label != null) "Replace $label" else "Replace favorite"
        }
    }
    val filtered = vm.pickerApps
    val pickerListState = rememberLazyListState()
    // Keep the best match visible at the top after each query change,
    // mirroring AllAppsScreen (including retrying when results were
    // absent and then appear).
    val pickerScrollTracker = remember { QueryScrollTracker(vm.pickerQuery) }
    LaunchedEffect(vm.pickerQuery, filtered) {
        if (pickerScrollTracker.shouldScroll(vm.pickerQuery, filtered.isNotEmpty())) {
            pickerListState.scrollToItem(0, 0)
            pickerScrollTracker.markScrolled()
        }
    }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .paperSurface(look)
            .consumePointerEvents(),
    ) {
        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        val availableHeightDp = (maxHeight - imeBottom).coerceAtLeast(0.dp).value
        val safeBottomInset = if (imeBottom > 0.dp) 0.dp else insets.bottom
        val fontScale = density.fontScale
        val plan = remember(availableHeightDp, insets.top, safeBottomInset, fontScale) {
            ListLayoutPolicy.plan(
                kind = ListScreenKind.PICKER,
                availableHeightDp = availableHeightDp,
                topInsetDp = insets.top.value,
                bottomInsetDp = safeBottomInset.value,
                fontScale = fontScale,
            )
        }
        Column(Modifier.fillMaxSize().imePadding()) {
            if (plan.showHeader) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 36.6.dp + insets.start,
                            end = 24.dp + insets.end,
                            top = plan.headerTopPaddingDp.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = title,
                        style = PaperType.app(look, 22f).copy(fontWeight = androidx.compose.ui.text.font.FontWeight(600)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clearAndSetSemantics { contentDescription = title },
                    )
                    TextAction("Cancel", look) { vm.closePicker() }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 36.6.dp + insets.start,
                        end = 24.dp + insets.end,
                        top = plan.searchTopPaddingDp.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchField(
                    value = vm.pickerQuery,
                    onValueChange = vm::updatePickerQuery,
                    look = look,
                    modifier = Modifier.weight(1f),
                )
                if (plan.showCompactCancel) {
                    SmallAction(
                        text = "Cancel",
                        look = look,
                        onClick = vm::closePicker,
                    )
                }
            }
            val listTopPaddingDp = plan.listTopGapDp + plan.listTopPaddingDp
            if (listTopPaddingDp > 0f) {
                Spacer(Modifier.height(listTopPaddingDp.dp))
            }
            LazyColumn(
                state = pickerListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = plan.bottomSafeInsetDp.dp),
                contentPadding = PaddingValues(
                    top = plan.listContentTopPaddingDp.dp,
                    bottom = 24.dp,
                ),
            ) {
                if (filtered.isEmpty()) {
                    item {
                        BasicText(
                            text = when {
                                !vm.appsLoaded -> "Loading apps…"
                                !vm.pickerHasCandidates -> "No more apps to add"
                                else -> "No apps found"
                            },
                            style = PaperType.secondary(look, 16f),
                            modifier = Modifier.padding(
                                start = 36.6.dp + insets.start,
                                end = 24.dp + insets.end,
                                top = 24.dp,
                            ),
                        )
                    }
                } else {
                    items(items = filtered, key = { "${it.key}" }) { app ->
                        PickerRow(
                            entry = app,
                            look = look,
                            onClick = { vm.chooseForPicker(app) },
                            modifier = Modifier.padding(start = 36.6.dp + insets.start, end = 24.dp + insets.end),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerRow(
    entry: AppEntry,
    look: PaperLook,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "Choose ${entry.displayLabel}",
                onClick = onClick,
            )
            .semantics { contentDescription = entry.displayLabel }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = entry.displayLabel,
            style = PaperType.app(look, 19.5f),
        )
    }
}
