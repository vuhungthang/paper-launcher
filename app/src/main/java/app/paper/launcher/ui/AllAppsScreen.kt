package app.paper.launcher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.paper.launcher.core.AccessibilityLabels
import app.paper.launcher.core.AppAlphabet
import app.paper.launcher.core.AppSearch
import app.paper.launcher.core.DateLabels
import app.paper.launcher.core.ListLayoutPolicy
import app.paper.launcher.core.ListScreenKind
import app.paper.launcher.core.QueryScrollTracker
import app.paper.launcher.model.AppEntry

@Composable
fun AllAppsScreen(
    vm: LauncherViewModel,
    look: PaperLook,
    labels: DateLabels,
    modifier: Modifier = Modifier,
) {
    val insets = rememberInsets()
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        val availableHeightDp = (maxHeight - imeBottom).coerceAtLeast(0.dp).value
        val safeBottomInset = if (imeBottom > 0.dp) 0.dp else insets.bottom
        val fontScale = density.fontScale
        val plan = remember(availableHeightDp, insets.top, safeBottomInset, fontScale) {
            ListLayoutPolicy.plan(
                kind = ListScreenKind.ALL_APPS,
                availableHeightDp = availableHeightDp,
                topInsetDp = insets.top.value,
                bottomInsetDp = safeBottomInset.value,
                fontScale = fontScale,
            )
        }
        val startPad = 36.6.dp + insets.start
        val listEndPad = 64.dp + insets.end

        val sections = vm.groupedApps.sections
        val listState = rememberLazyListState()
        val headerIndices = vm.groupedApps.headerIndices
        val peekActive by remember(sections, headerIndices) {
            derivedStateOf {
                val first = listState.firstVisibleItemIndex
                first !in headerIndices && listState.firstVisibleItemScrollOffset > 0
            }
        }
        val softPeek = peekActive

        Column(Modifier.fillMaxSize().imePadding()) {
            if (plan.showHeader) {
                DateHeader(
                    look = look,
                    labels = labels,
                    compact = true,
                    showMark = false,
                    onClick = { tapUptimeMs ->
                        if (vm.returnHomeFromHeaderTap(tapUptimeMs)) {
                            focusManager.clearFocus()
                        }
                    },
                    onClickLabel = "Back to favorites",
                    modifier = Modifier
                        .padding(
                            start = startPad,
                            end = listEndPad,
                            top = plan.headerTopPaddingDp.dp,
                        )
                        .fillMaxWidth(),
                )
            }
            SearchField(
                value = vm.query,
                onValueChange = vm::updateQuery,
                look = look,
                modifier = Modifier.padding(
                    start = startPad,
                    end = listEndPad,
                    top = plan.searchTopPaddingDp.dp,
                ),
            )
            val listGapDp = plan.listTopGapDp + plan.listTopPaddingDp
            if (listGapDp > 0f) {
                Spacer(Modifier.height(listGapDp.dp))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val listHeightDp = if (this.density > 0f) size.height / this.density else 0f
                        val topFade = plan.topFadeDp + if (softPeek) 8f else 0f
                        val stops = ListLayoutPolicy.maskStops(
                            listHeightDp = listHeightDp,
                            topFadeDp = topFade,
                            bottomFadeDp = plan.bottomFadeDp,
                            bottomInsetDp = plan.bottomSafeInsetDp,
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
                    },
            ) {
                if (sections.isEmpty()) {
                    BasicText(
                        text = when {
                            !vm.appsLoaded -> "Loading apps…"
                            vm.query.isBlank() -> "No apps found"
                            else -> "No apps match \"${vm.query}\""
                        },
                        style = PaperType.secondary(look, 18f),
                        modifier = Modifier.padding(start = startPad, end = listEndPad, top = 32.dp),
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = plan.bottomSafeInsetDp.dp + 28.dp),
                    ) {
                        sections.forEachIndexed { sectionIndex, section ->
                            item(key = "header-${section.letter}-$sectionIndex") {
                                // Letter headers only for the empty-query grouped
                                // list; search results are one flat ranked list.
                                if (plan.showSectionHeaders && AppSearch.searchKey(vm.query).isEmpty()) {
                                    BasicText(
                                        text = section.letter.uppercase(),
                                        style = PaperType.sectionLabel(look),
                                        modifier = Modifier
                                            .padding(start = startPad, end = listEndPad)
                                            .padding(
                                                top = plan.sectionHeaderTopPaddingDp.dp,
                                                bottom = plan.sectionHeaderBottomPaddingDp.dp,
                                            )
                                            .semantics { heading() },
                                    )
                                }
                            }
                            items(items = section.apps, key = { "${it.key}" }) { app ->
                                AppRow(
                                    entry = app,
                                    isWork = app.userSerial != vm.mainUserSerial,
                                    look = look,
                                    onClick = { vm.launch(app) },
                                    onLongClick = {
                                        focusManager.clearFocus(force = true)
                                        vm.openMenu(ContextTarget(app))
                                    },
                                    modifier = Modifier.padding(start = startPad, end = listEndPad),
                                )
                            }
                        }
                    }
                }
            }
        }

        // During a search sections is the single flat ranked list, so
        // targetSectionIndex resolves every A-Z strip letter to it and
        // scrubbing the strip jumps to the top (best match) rather than
        // to an unrelated letter position.
        LaunchedEffect(vm.scrollRequest, sections) {
            val request = vm.scrollRequest ?: return@LaunchedEffect
            if (sections.isEmpty()) return@LaunchedEffect
            if (request.top) {
                listState.scrollToItem(0, 0)
            } else {
                val letter = request.letter
                val target = if (letter != null) AppAlphabet.targetSectionIndex(letter, sections) else 0
                if (target != null && target in sections.indices) {
                    val headerIndex = sections.take(target).sumOf { 1 + it.apps.size }
                    if (headerIndex > 0) {
                        val peekOffset = with(density) { (54.9.dp - 38.dp).toPx() }.toInt()
                        listState.scrollToItem(headerIndex - 1, peekOffset)
                    } else {
                        listState.scrollToItem(0, 0)
                    }
                }
            }
            vm.consumeScrollRequest(request.nonce)
        }

        // After each query change the best match must be at the top. The
        // tracker also retries when results were absent (no matches or
        // still loading) and then appear, and when the query returns to
        // a value scrolled to before via an empty-results state.
        val queryScrollTracker = remember { QueryScrollTracker(vm.query) }
        LaunchedEffect(vm.query, sections) {
            if (queryScrollTracker.shouldScroll(vm.query, sections.isNotEmpty())) {
                listState.scrollToItem(0, 0)
                queryScrollTracker.markScrolled()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    entry: AppEntry,
    isWork: Boolean,
    look: PaperLook,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.9.dp)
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
            style = PaperType.app(look, 21.4f),
        )
    }
}
