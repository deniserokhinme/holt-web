package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.i18n.label
import dev.erokhin.holt.web.data.SearchEngines
import dev.erokhin.holt.web.state.SettingsController
import dev.erokhin.holt.web.ui.browser.CursorPreview
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*

private class Section(val id: String, val icon: ImageVector, @StringRes val label: Int)

private val sections = listOf(
    Section("search", Icons.Filled.Search, R.string.settings_sections_search),
    Section("appearance", HoltIcons.Palette, R.string.settings_sections_appearance),
    Section("language", HoltIcons.Globe, R.string.settings_sections_language),
    Section("cursor", HoltIcons.Cursor, R.string.settings_sections_cursor),
    Section("remote", HoltIcons.Phone, R.string.settings_sections_remote),
    Section("addons", HoltIcons.Puzzle, R.string.settings_sections_addons),
    Section("sites", HoltIcons.Lines, R.string.settings_sections_sites),
    Section("holtDrop", HoltIcons.Download, R.string.settings_sections_holt_drop),
    Section("about", Icons.Filled.Info, R.string.settings_sections_about),
)

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun SettingsScreen(app: HoltApp) {
    // All of Settings is in medium weight; a focused item scrolls in clear of the screen's edges.
    ProvideTextStyle(LocalTextStyle.current.copy(fontWeight = FontWeight.Medium)) {
        val margin = with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.toPx() }
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides remember(margin) { ClearOfEdges(margin) },
        ) { SettingsLayout(app) }
    }
}

/**
 * Scrolls a focused item in [margin] clear of the edge, instead of flush against it (where its
 * bigger focused size is cut off and the next one stays out of sight).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private class ClearOfEdges(private val margin: Float) : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        // Less room on a short screen: never so much that the item can't fit between the margins.
        val m = margin.coerceAtMost(((containerSize - size) / 2).coerceAtLeast(0f))
        val before = offset - m
        val after = offset + size + m - containerSize
        return when {
            before < 0 -> before
            after > 0 -> after
            else -> 0f
        }
    }
}

@Composable
private fun SettingsLayout(app: HoltApp) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { app.addons.refresh() }

    var listFocused by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxSize().background(SettingsBg)) {
        Column(
            Modifier
                .width(326.dp)
                .fillMaxHeight()
                .onFocusChanged { listFocused = it.hasFocus }
                .background(C.Panel)
                // Back from the open section (◀), the focus returns to its own item in the list,
                // not to whichever item happens to be nearest.
                .focusRestorer(first)
                // On a short screen the last sections scroll into view when they get focus.
                .verticalScroll(rememberScrollState())
                .padding(start = 46.dp, end = 16.dp, top = 26.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, bottom = 15.dp)) {
                IconCircle(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), onClick = { app.nav.leaveSecondary() }, size = 32.dp)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.settings_title), color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
            sections.forEach { s ->
                // The open section is filled with the accent, wherever the focus is.
                val active = s.id == app.nav.settingsSection
                AccentBox(
                    onClick = { app.nav.settingsSection = s.id },
                    modifier = (if (active) Modifier.focusRequester(first) else Modifier)
                        .fillMaxWidth()
                        .height(53.dp)
                        .onFocusChanged { if (it.isFocused) app.nav.settingsSection = s.id },
                    active = active,
                ) { lit ->
                    val tint = if (lit) C.OnAccent else C.Text
                    Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(s.icon, null, tint = tint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(s.label), color = tint, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        val scroll = rememberScrollState()
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
        // Each section opens at its top.
        LaunchedEffect(app.nav.settingsSection) { scroll.scrollTo(0) }
        // ▶ from the list: the item last focused in this section, or else its first one.
        val sectionStart = remember { FocusRequester() }
        val content = remember { FocusRequester() }
        var contentFocused by remember { mutableStateOf(false) }
        val steps = remember { BackSteps() }
        // Back: ends a slider's change; from the open section (or with the focus lost), back to
        // its item in the list; only from the list does it leave Settings.
        androidx.compose.runtime.DisposableEffect(Unit) {
            app.nav.settingsBack = {
                val endEdit = steps.endEdit
                when {
                    endEdit != null -> { endEdit(); true }
                    listFocused -> false
                    else -> runCatching { first.requestFocus() }.isSuccess
                }
            }
            onDispose { app.nav.settingsBack = null }
        }
        // The focused item went away (a panel over Settings closed, a button turned into progress):
        // the focus comes back to the section, on the item it was on or else its first one,
        // instead of being nowhere.
        // (A popup of its own, like a text field's Paste, has the window's focus: not lost then.)
        val window = androidx.compose.ui.platform.LocalWindowInfo.current
        LaunchedEffect(Unit) {
            val lost = { !listFocused && !contentFocused && !app.coversSettings() && window.isWindowFocused }
            androidx.compose.runtime.snapshotFlow { lost() }
                .collect { isLost ->
                    if (!isLost) return@collect
                    // Longer than LayerBox takes to put the focus back on what opened a dialog
                    // (up to 5 × 40ms): sooner, this would win and send it to the section's top.
                    kotlinx.coroutines.delay(400)
                    if (lost()) {
                        if (runCatching { content.requestFocus() }.isFailure) runCatching { first.requestFocus() }
                    }
                }
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .onFocusChanged { contentFocused = it.hasFocus }
                // ▲ ▼ stay inside the section (2D focus search would otherwise jump to the nearest
                // item in the list of sections on the left); only ◀ goes back to that list.
                .focusProperties {
                    onExit = {
                        when (requestedFocusDirection) {
                            FocusDirection.Up -> {
                                cancelFocusChange()
                                // Top item: show the heading above it too.
                                scope.launch { scroll.animateScrollTo(0) }
                            }
                            FocusDirection.Down -> cancelFocusChange()
                        }
                    }
                }
                // ▼ on the last item (nowhere to go): show the text below it too, like a card with
                // nothing to focus at the end of the section.
                .onKeyEvent { e ->
                    if (e.key != Key.DirectionDown || e.type != KeyEventType.KeyDown) return@onKeyEvent false
                    if (!focusManager.moveFocus(FocusDirection.Down)) scope.launch { scroll.animateScrollTo(scroll.maxValue) }
                    true
                }
                .focusRequester(content)
                .focusRestorer(sectionStart)
                .verticalScroll(scroll)
                .padding(start = ContentStart, end = ContentEnd, top = 26.dp, bottom = 30.dp),
        ) {
            // A group of its own, so that focusing it means its first item.
            Column(
                Modifier.focusRequester(sectionStart).focusGroup(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                androidx.compose.runtime.CompositionLocalProvider(LocalBackSteps provides steps) {
                    when (app.nav.settingsSection) {
                        "search" -> SearchSection(app)
                        "appearance" -> AppearanceSection(app)
                        "language" -> LanguageSection(app)
                        "cursor" -> CursorSection(app)
                        "remote" -> RemoteSection(app)
                        "addons" -> AddonsSection(app)
                        "sites" -> SitesSection(app)
                        "holtDrop" -> HoltDropSection(app)
                        else -> AboutSection(app)
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

/** What Back has to undo inside Settings first: a slider being changed. */
private class BackSteps {
    var endEdit: (() -> Unit)? = null
}

private val LocalBackSteps = androidx.compose.runtime.staticCompositionLocalOf<BackSteps?> { null }

/** Background of the open section: a little lighter than the screen's, the list of sections darker. */
internal val SettingsBg: Color get() = lerp(C.Bg, C.Surface, 0.83f)

/**
 * Option rows, tiles and cards in the open section: a see-through grey, dark enough for their
 * text to read (the lighter [ActiveColor] marks the open section in the list).
 */
internal val TileColor: Color get() = C.Muted.copy(alpha = 0.22f)

/** A line of explanation under a label or a heading: big and bright enough to read from the sofa. */
@Composable
internal fun Note(text: String, color: Color = C.Text2) {
    Text(text, color = color, fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
internal fun Heading(title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = C.Text, fontSize = 28.sp)
        if (subtitle != null) Text(subtitle, color = C.Muted, fontSize = 15.sp, lineHeight = 20.sp)
    }
}

@Composable
internal fun Label(text: String) {
    Text(text, color = C.Text, fontSize = 16.sp, modifier = Modifier.padding(top = 16.dp))
}

/**
 * The mark of a choice: a filled circle with a check when chosen, an empty ring when not; dark on
 * the accent when [lit].
 */
@Composable
internal fun ChoiceMark(selected: Boolean, lit: Boolean = false) {
    val ink = if (lit) C.OnAccent else C.Text
    Box(
        Modifier
            .size(20.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) ink else Color.Transparent)
            .border(2.dp, ink, RoundedCornerShape(50)),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Filled.Check, null, tint = if (lit) C.Accent else SettingsBg, modifier = Modifier.size(14.dp))
    }
}

/**
 * A choice as wide as what it says, so nothing is cut off: its mark, the title (in [font]) and
 * maybe a line under it. [minWidth] lines up tiles with short names.
 */
@Composable
internal fun Choice(
    title: String,
    selected: Boolean,
    subtitle: String? = null,
    font: androidx.compose.ui.text.font.FontFamily? = null,
    minWidth: androidx.compose.ui.unit.Dp = 0.dp,
    mark: @Composable (lit: Boolean) -> Unit = { ChoiceMark(selected, it) },
    onClick: () -> Unit,
) {
    // The chosen one tells its row where it is (see ChoiceRow).
    val row = LocalRowChoice.current
    val chosen = if (selected && row != null) {
        Modifier
            .focusRequester(row.requester)
            .onPlaced {
                row.x = it.positionInParent().x.toInt()
                row.width = it.size.width
                row.placed = true
            }
    } else Modifier
    // In a grid (see ChoiceGrid) it takes its whole column.
    val fill = if (InPair.current) Modifier.fillMaxWidth() else Modifier
    // In a grid it grows as little as the other wide tiles there (see OptionRow).
    AccentBox(onClick = onClick, modifier = chosen.then(fill), shape = RoundedCornerShape(12.dp), color = TileColor, focusScale = if (InPair.current) 1.02f else 1.04f) { lit ->
        Row(
            fill
                .height(if (subtitle != null) 64.dp else 48.dp)
                .widthIn(min = minWidth)
                .padding(start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            mark(lit)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, color = if (lit) C.OnAccent else C.Text, fontSize = 16.sp, fontFamily = font, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, color = if (lit) C.OnAccent else C.Text2, fontSize = 13.sp, fontFamily = font, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * A row of [Choice]s that scrolls sideways as the focus moves along it, across the whole open
 * section: cut off at the list of sections on the left and at the screen's edge on the right.
 */
@Composable
internal fun ChoiceRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val chosen = remember { RowChoice() }
    val scroll = rememberScrollState()
    // Opened with the chosen one in sight, when it is further along than the screen shows.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(chosen.placed, scroll.viewportSize) {
        if (shown || !chosen.placed || scroll.viewportSize == 0) return@LaunchedEffect
        shown = true
        // x is from the row's start, after its padding: scrolled by x, it sits where the first one did.
        if (chosen.x + chosen.width > scroll.viewportSize) scroll.scrollTo(chosen.x)
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalRowChoice provides chosen) {
        Row(
            Modifier
                .toSectionEdges()
                // ▲ ▼ into the row: the item last focused in it, or else the chosen one.
                .focusRestorer(if (chosen.placed) chosen.requester else FocusRequester.Default)
                .horizontalScroll(scroll)
                .padding(start = ContentStart, end = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** Where the chosen [Choice] of a [ChoiceRow] is, and how to focus it. */
private class RowChoice {
    val requester = FocusRequester()
    var x by mutableStateOf(0)
    var width by mutableStateOf(0)
    var placed by mutableStateOf(false)
}

private val LocalRowChoice = androidx.compose.runtime.staticCompositionLocalOf<RowChoice?> { null }

/** Width of the tiles laid out in two columns (and of themes and fonts). */
internal val TILE_WIDTH = 240.dp

/** Paddings of the open section, which a [ChoiceRow] reaches over. */
private val ContentStart = 28.dp
private val ContentEnd = 56.dp

private fun Modifier.toSectionEdges() = layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth) {
        val p = measurable.measure(constraints)
        return@layout layout(p.width, p.height) { p.place(0, 0) }
    }
    val start = ContentStart.roundToPx()
    val wider = constraints.maxWidth + start + ContentEnd.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = wider, maxWidth = wider))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-start, 0) }
}

/**
 * A choice that fills its width; the [note] goes under the title and long text wraps, so nothing
 * is cut off. Side by side in an [OptionPair] both are as tall as the taller one.
 */
@Composable
internal fun OptionRow(title: String, note: String?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    AccentBox(
        onClick = onClick,
        // As tall as its neighbour only in a pair: in a dialog's column it would fill the screen.
        modifier = modifier.fillMaxWidth().then(if (InPair.current) Modifier.fillMaxHeight() else Modifier).heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        color = TileColor,
        // A wide row grows less.
        focusScale = 1.02f,
    ) { lit ->
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (InPair.current) Modifier.fillMaxHeight() else Modifier)
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChoiceMark(selected, lit)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, color = if (lit) C.OnAccent else C.Text, fontSize = 16.sp, lineHeight = 20.sp)
                if (note != null) Text(note, color = if (lit) C.OnAccent else C.Text2, fontSize = 13.sp, lineHeight = 17.sp)
            }
        }
    }
}

/** Two [OptionRow]s side by side, as tall as each other. */
@Composable
internal fun OptionPair(gap: androidx.compose.ui.unit.Dp = 16.dp, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(InPair provides true) {
        Row(
            Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(gap),
            content = content,
        )
    }
}

/** [items] two to a row, in two equal columns across the section (as wide as its sliders). */
@Composable
internal fun <T> ChoiceGrid(items: List<T>, gap: androidx.compose.ui.unit.Dp = 16.dp, item: @Composable (T) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        items.chunked(2).forEach { pair ->
            OptionPair(gap) {
                pair.forEach { Box(Modifier.weight(1f)) { item(it) } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Inside an [OptionPair]: its rows fill its height. */
private val InPair = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
internal fun TextInput(value: String, placeholder: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, onDone: () -> Unit) {
    TvTextField(
        value = value,
        onValueChange = onChange,
        placeholder = placeholder,
        onSubmit = onDone,
        // Full width unless [modifier] gives it one.
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(8.dp),
        fontSize = 16.sp,
        imeAction = ImeAction.Done,
        color = Color.Transparent,
        outline = C.Muted,
    )
}

@Composable
private fun SearchSection(app: HoltApp) {
    Heading(stringResource(R.string.settings_search_title), stringResource(R.string.settings_search_subtitle))
    // Two per row; a long name makes its tile wider instead of being cut off.
    ChoiceGrid(SearchEngines.all) { engine ->
        Choice(engine.name, app.settings.engineId == engine.id, minWidth = TILE_WIDTH) {
            app.settings.selectEngine(engine.id)
        }
    }

    var template by remember { mutableStateOf(app.settings.customTemplate) }
    Label(stringResource(R.string.settings_search_custom))
    // The field with its note right under it, then the button.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // As wide as the two columns above.
        TextInput(template, "https://search.example.org/?q=%s", { template = it }) { app.settings.setCustomEngine(template) }
        Note(stringResource(R.string.settings_search_custom_note), C.Text2)
    }
    PillButton(
        stringResource(if (app.settings.engineId == SearchEngines.CUSTOM) R.string.settings_search_in_use else R.string.settings_search_use),
        onClick = { app.settings.setCustomEngine(template) },
        primary = app.settings.engineId == SearchEngines.CUSTOM,
        enabled = template.contains("%s"),
        large = true,
    )
}

@Composable
private fun CursorSection(app: HoltApp) {
    Heading(stringResource(R.string.settings_cursor_title), stringResource(R.string.settings_cursor_subtitle))
    Label(stringResource(R.string.settings_cursor_speed))
    ValueSlider(
        app.settings.cursorSpeed, 0.3f, 3f,
        stringResource(R.string.settings_cursor_slow), stringResource(R.string.settings_cursor_fast),
    ) { app.settings.changeCursorSpeed(it) }
    Label(stringResource(R.string.settings_cursor_size))
    ValueSlider(
        app.settings.cursorSize, SettingsController.CURSOR_SIZE_MIN, SettingsController.CURSOR_SIZE_MAX,
        stringResource(R.string.settings_cursor_small), stringResource(R.string.settings_cursor_large),
        preview = { CursorPreview(it) },
    ) { app.settings.changeCursorSize(it) }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TileColor)) {
        Column(Modifier.padding(horizontal = 17.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.settings_cursor_keys_title), color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Note(stringResource(R.string.settings_cursor_keys1), C.Text2)
            Note(stringResource(R.string.settings_cursor_keys2), C.Text2)
            Note(stringResource(R.string.settings_cursor_keys3), C.Text2)
            val left = stringResource(app.keys.leftEdge?.label ?: R.string.settings_cursor_nothing)
            val right = stringResource(app.keys.rightEdge?.label ?: R.string.settings_cursor_nothing)
            Note(stringResource(R.string.settings_cursor_edges, left, right), C.Text2)
        }
    }
}

/**
 * A slider for the remote. Focused, the arrows move on as anywhere else (◀ back to the list of
 * sections); OK starts changing it: then ◀ ▶ change the value in steps of 0.1, until OK again
 * or the focus leaves.
 */
@Composable
internal fun ValueSlider(
    value: Float,
    min: Float,
    max: Float,
    lowLabel: String,
    highLabel: String,
    preview: (@Composable (Float) -> Unit)? = null,
    valueText: (Float) -> String = { "×" + String.format(java.util.Locale.ENGLISH, "%.1f", it) },
    onChange: (Float) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    var editing by remember { mutableStateOf(false) }
    // OK held: back to its size, like the other items.
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(focused) { if (!focused) { editing = false; held = false } }
    // While changing it, Back ends the change (and doesn't leave Settings).
    val steps = LocalBackSteps.current
    androidx.compose.runtime.DisposableEffect(editing, steps) {
        val end = { editing = false }
        if (editing) steps?.endEdit = end
        onDispose { if (steps?.endEdit === end) steps.endEdit = null }
    }
    val fraction = ((value - min) / (max - min)).coerceIn(0f, 1f)
    Column(
        Modifier
            .fillMaxWidth()
            // Like the other cards: focused, filled with the accent and a little bigger.
            .graphicsLayer {
                val s = if (focused && !held) 1.02f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) C.Accent else TileColor)
            .onPreviewKeyEvent { e ->
                when (e.key) {
                    // OK: both its down and up are ours; the press (not a held repeat) switches.
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) editing = !editing
                        held = e.type == KeyEventType.KeyDown
                        true
                    }
                    Key.DirectionLeft -> if (editing && e.type == KeyEventType.KeyDown) { onChange(value - 0.1f); true } else editing
                    Key.DirectionRight -> if (editing && e.type == KeyEventType.KeyDown) { onChange(value + 0.1f); true } else editing
                    // ▲ ▼ move on, and stop changing it.
                    else -> false
                }
            }
            .rememberedInLayer()
            .focusable(interactionSource = interaction)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Dark on the accent when focused.
        val ink = if (focused) C.OnAccent else C.Text
        val ink2 = if (focused) C.OnAccent else C.Text2
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(lowLabel, color = ink2, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            if (preview != null) {
                preview(value)
                Spacer(Modifier.width(10.dp))
            }
            // Focused, it says how to change it; while changing, which keys do.
            Text(
                when {
                    editing -> "◀  ${valueText(value)}  ▶"
                    focused -> stringResource(R.string.settings_slider_ok, valueText(value))
                    else -> valueText(value)
                },
                color = ink,
                fontSize = 13.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(highLabel, color = ink2, fontSize = 12.sp)
        }
        // A thin track; while changing it, it gets a knob to move with ◀ ▶.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(16.dp), contentAlignment = Alignment.CenterStart) {
            val knobX = (maxWidth - 16.dp) * fraction
            Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)).background(if (focused) C.OnAccent.copy(alpha = 0.2f) else C.Bg))
            Box(Modifier.fillMaxWidth(fraction).height(3.dp).clip(RoundedCornerShape(50)).background(ink))
            if (editing) {
                // An accent knob with a dark ring, clear against the dark track.
                Box(
                    Modifier
                        .offset(x = knobX)
                        .size(16.dp)
                        .clip(RoundedCornerShape(50))
                        .background(C.OnAccent)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(C.Accent),
                )
            }
        }
    }
}

@Composable
private fun SitesSection(app: HoltApp) {
    Heading(stringResource(R.string.settings_sites_title), stringResource(R.string.settings_sites_subtitle))
    // Each choice is a pair side by side, like the search engines.
    OptionPair {
        OptionRow(stringResource(R.string.settings_sites_desktop), stringResource(R.string.settings_sites_recommended), app.settings.desktopMode, Modifier.weight(1f)) { app.settings.changeDesktopMode(true) }
        OptionRow(stringResource(R.string.settings_sites_mobile), null, !app.settings.desktopMode, Modifier.weight(1f)) { app.settings.changeDesktopMode(false) }
    }
    Label(stringResource(R.string.settings_sites_on_start))
    OptionPair {
        OptionRow(stringResource(R.string.settings_sites_start_home), null, !app.settings.restoreSession, Modifier.weight(1f)) { app.settings.changeRestoreSession(false) }
        OptionRow(stringResource(R.string.settings_sites_start_last), stringResource(R.string.settings_sites_start_last_note), app.settings.restoreSession, Modifier.weight(1f)) { app.settings.changeRestoreSession(true) }
    }
    Label(stringResource(R.string.settings_sites_outside_links))
    ChoiceGrid(dev.erokhin.holt.web.state.SettingsController.LinkOpening.entries) { how ->
        OptionRow(stringResource(how.label), null, app.settings.outsideLinks == how) { app.settings.changeOutsideLinks(how) }
    }
    Label(stringResource(R.string.settings_sites_history))
    OptionPair {
        OptionRow(stringResource(R.string.settings_sites_save_history), stringResource(R.string.settings_sites_save_history_note), app.settings.saveHistory, Modifier.weight(1f)) { app.settings.changeSaveHistory(true) }
        OptionRow(stringResource(R.string.settings_sites_no_history), stringResource(R.string.settings_sites_deletes_saved), !app.settings.saveHistory, Modifier.weight(1f)) {
            if (app.settings.saveHistory) {
                app.settings.changeSaveHistory(false)
                app.library.clearHistory()
                // Where videos stopped is history too.
                app.watching.clear()
                app.toasts.show(R.string.settings_sites_history_off_toast)
            }
        }
    }
    // Nothing is saved, so there is nothing to clear by itself.
    if (app.settings.saveHistory) {
        Label(stringResource(R.string.history_auto_clear))
        dev.erokhin.holt.web.ui.history.AutoClearChoice(app, gap = 16.dp)
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        dev.erokhin.holt.web.ui.history.ClearHistoryButton(app, stringResource(R.string.history_clear_button), large = true)
        ClearAllCookiesButton(app)
    }
    // Where videos stopped is part of the history: without it, nothing to choose.
    if (app.settings.saveHistory) ContinueWatchingChoice(app)
}

/**
 * Signs out of every site: a second press does it. Leaving the button takes the question back, so a
 * stray OK later can't.
 */
@Composable
private fun ClearAllCookiesButton(app: HoltApp) {
    var confirm by remember { mutableStateOf(false) }
    PillButton(
        stringResource(if (confirm) R.string.history_confirm_cookies else R.string.history_clear_cookies),
        onClick = {
            if (confirm) {
                app.browser.clearAllCookies(); confirm = false
            } else {
                confirm = true
            }
        },
        modifier = Modifier.onFocusChanged { if (!it.hasFocus) confirm = false },
        icon = HoltIcons.Cookie,
        primary = confirm,
        large = true,
    )
}

@Composable
private fun ContinueWatchingChoice(app: HoltApp) {
    Label(stringResource(R.string.settings_watching_title))
    OptionPair {
        OptionRow(stringResource(R.string.settings_watching_on), stringResource(R.string.settings_watching_on_note), app.settings.rememberVideos, Modifier.weight(1f)) {
            app.settings.changeRememberVideos(true)
        }
        OptionRow(stringResource(R.string.settings_watching_off), stringResource(R.string.settings_watching_off_note), !app.settings.rememberVideos, Modifier.weight(1f)) {
            if (app.settings.rememberVideos) {
                app.settings.changeRememberVideos(false)
                app.watching.clear()
                app.toasts.show(R.string.settings_watching_off_toast)
            }
        }
    }
    if (app.settings.rememberVideos) {
        Spacer(Modifier.height(6.dp))
        PillButton(stringResource(R.string.settings_watching_forget), large = true, onClick = {
            val n = app.watching.clear()
            app.toasts.show {
                if (n > 0) getQuantityString(R.plurals.settings_watching_forgot, n, n) else getString(R.string.settings_watching_nothing)
            }
        })
    }
}

/**
 * A section's header (About, Holt Drop): its title, then on the right its main [action] (first
 * for the focus) and a button that opens its project on GitHub. The title itself is not a button,
 * so ▶ OK from the list doesn't leave Settings for a web page.
 */
@Composable
internal fun GitHubHeader(title: String, description: String, onGitHub: () -> Unit, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = C.Text, fontSize = 28.sp, maxLines = 1)
        Spacer(Modifier.weight(1f).widthIn(min = 16.dp))
        action()
        Spacer(Modifier.width(12.dp))
        PillButton(
            "GitHub", onClick = onGitHub, icon = HoltIcons.Link, large = true,
            modifier = Modifier.semantics { this.contentDescription = description },
        )
    }
}

@Composable
private fun AboutSection(app: HoltApp) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    // Back from the intro, focus returns to the button that opened it (see ui/components/LayerFocus).
    // Header: the name, then the intro (first for the focus) and the source code on GitHub.
    GitHubHeader("Holt Web $version", stringResource(R.string.settings_about_source), { app.browser.open("https://github.com/deniserokhinme/holt-web") }) {
        PillButton(
            stringResource(R.string.settings_about_intro),
            onClick = { app.showIntro() },
            large = true,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.offset(y = (-8).dp)) {
        // The engine's own version (e.g. 162.0), so it follows GeckoView updates by itself.
        Text(stringResource(R.string.settings_about_engine, org.mozilla.geckoview.BuildConfig.MOZ_APP_VERSION), color = C.Muted, fontSize = 15.sp, lineHeight = 20.sp)
        Text(stringResource(R.string.settings_about_local), color = C.Muted, fontSize = 15.sp, lineHeight = 20.sp)
    }
    // Updates: the button and what it found, then whether to check by itself (not in the Play
    // build: Google Play updates it).
    if (app.updates.enabled) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            CheckForUpdatesButton(app)
            UpdateStatus(app)
        }
        AutoCheckOption(app)
    }
    Label(stringResource(R.string.settings_about_licenses))
    Note(stringResource(R.string.settings_about_licenses_note))
    LicenseCards(app)
}
