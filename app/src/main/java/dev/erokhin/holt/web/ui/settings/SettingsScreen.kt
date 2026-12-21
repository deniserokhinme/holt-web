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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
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
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.i18n.Texts
import dev.erokhin.holt.web.i18n.texts
import dev.erokhin.holt.web.i18n.with
import dev.erokhin.holt.web.data.SearchEngines
import dev.erokhin.holt.web.state.SettingsController
import dev.erokhin.holt.web.ui.browser.CursorPreview
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*

private class Section(val id: String, val icon: ImageVector, val label: (Texts.Settings.Sections) -> String)

private val sections = listOf(
    Section("search", Icons.Filled.Search) { it.search },
    Section("appearance", HoltIcons.Palette) { it.appearance },
    Section("language", HoltIcons.Globe) { it.language },
    Section("cursor", HoltIcons.Cursor) { it.cursor },
    Section("remote", HoltIcons.Phone) { it.remote },
    Section("addons", HoltIcons.Puzzle) { it.addons },
    Section("sites", HoltIcons.Lines) { it.sites },
    Section("holtDrop", HoltIcons.Download) { it.holtDrop },
    Section("about", Icons.Filled.Info) { it.about },
)

@Composable
fun SettingsScreen(app: HoltApp) {
    val s = texts()
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { app.addons.refresh() }

    Row(Modifier.fillMaxSize().background(C.Bg)) {
        Column(
            Modifier
                .width(260.dp)
                .fillMaxHeight()
                .background(C.Panel)
                // On a short screen the last sections scroll into view when they get focus.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 30.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                IconCircle(Icons.AutoMirrored.Filled.ArrowBack, s.common.back, onClick = { app.nav.leaveSecondary() }, size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Text(s.settings.title, color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
            val texts = s
            sections.forEach { s ->
                val active = s.id == app.nav.settingsSection
                FocusBox(
                    onClick = { app.nav.settingsSection = s.id },
                    modifier = (if (active) Modifier.focusRequester(first) else Modifier)
                        .fillMaxWidth()
                        .height(36.dp)
                        .onFocusChanged { if (it.isFocused) app.nav.settingsSection = s.id },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) C.Surface2 else Color.Transparent,
                    grow = false,
                ) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(s.icon, null, tint = if (active) C.Text else C.Text2, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(9.dp))
                        Text(s.label(texts.settings.sections), color = if (active) C.Text else C.Text2, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold)
                    }
                }
            }
        }

        val scroll = rememberScrollState()
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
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
                .focusGroup()
                .verticalScroll(scroll)
                .padding(horizontal = 44.dp, vertical = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

@Composable
internal fun Heading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = C.Text, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, color = C.Muted, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
internal fun Label(text: String) {
    Text(text, color = C.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
}

@Composable
internal fun OptionRow(title: String, note: String?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusBox(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(42.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) C.Surface2 else C.Surface,
        focusedColor = C.Surface3,
        grow = false,
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) C.Accent else Color.Transparent)
                    .border(1.5.dp, if (selected) C.Accent else C.Muted, RoundedCornerShape(50)),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon(Icons.Filled.Check, null, tint = C.OnAccent, modifier = Modifier.size(10.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(title, color = C.Text, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            if (note != null) Text(note, color = C.Muted, fontSize = 9.sp)
        }
    }
}

@Composable
internal fun TextInput(value: String, placeholder: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    TvTextField(
        value = value,
        onValueChange = onChange,
        placeholder = placeholder,
        onSubmit = onDone,
        modifier = Modifier.fillMaxWidth().height(38.dp),
        shape = RoundedCornerShape(10.dp),
        imeAction = ImeAction.Done,
    )
}

@Composable
private fun SearchSection(app: HoltApp) {
    val all = texts()
    val s = all.settings.search
    Heading(s.title, s.subtitle)
    SearchEngines.all.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { engine ->
                OptionRow(engine.name, engine.note?.invoke(all.search), app.settings.engineId == engine.id, Modifier.weight(1f)) {
                    app.settings.selectEngine(engine.id)
                }
            }
        }
    }

    var template by remember { mutableStateOf(app.settings.customTemplate) }
    Label(s.custom)
    TextInput(template, "https://search.example.org/?q=%s", { template = it }) { app.settings.setCustomEngine(template) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(s.customNote, color = C.Muted, fontSize = 10.sp)
        Spacer(Modifier.weight(1f))
        PillButton(
            if (app.settings.engineId == SearchEngines.CUSTOM) s.inUse else s.use,
            onClick = { app.settings.setCustomEngine(template) },
            primary = app.settings.engineId == SearchEngines.CUSTOM,
            enabled = template.contains("%s"),
        )
    }
}

@Composable
private fun CursorSection(app: HoltApp) {
    val s = texts().settings.cursor
    Heading(s.title, s.subtitle)
    Label(s.speed)
    ValueSlider(app.settings.cursorSpeed, 0.3f, 3f, s.slow, s.fast) { app.settings.changeCursorSpeed(it) }
    Label(s.size)
    ValueSlider(
        app.settings.cursorSize, SettingsController.CURSOR_SIZE_MIN, SettingsController.CURSOR_SIZE_MAX, s.small, s.large,
        preview = { CursorPreview(it) },
    ) { app.settings.changeCursorSize(it) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.Surface).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(s.keysTitle, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(s.keys1, color = C.Text2, fontSize = 10.sp)
        Text(s.keys2, color = C.Text2, fontSize = 10.sp)
        Text(s.keys3, color = C.Text2, fontSize = 10.sp)
        val actions = texts().remoteActions
        val left = app.keys.leftEdge?.let { actions.label(it) } ?: s.nothing
        val right = app.keys.rightEdge?.let { actions.label(it) } ?: s.nothing
        Text(s.edges.with("left" to left, "right" to right), color = C.Text2, fontSize = 10.sp)
    }
}

/** A slider for the remote: focus it, then ◀ ▶ change the value in steps of 0.1. */
@Composable
private fun ValueSlider(
    value: Float,
    min: Float,
    max: Float,
    lowLabel: String,
    highLabel: String,
    preview: (@Composable (Float) -> Unit)? = null,
    onChange: (Float) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val fraction = ((value - min) / (max - min)).coerceIn(0f, 1f)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) C.Surface2 else C.Surface)
            .border(if (focused) 2.dp else 0.dp, if (focused) C.Accent else Color.Transparent, RoundedCornerShape(12.dp))
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionLeft -> { onChange(value - 0.1f); true }
                    Key.DirectionRight -> { onChange(value + 0.1f); true }
                    else -> false
                }
            }
            .focusable(interactionSource = interaction)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(lowLabel, color = C.Muted, fontSize = 10.sp)
            Spacer(Modifier.weight(1f))
            if (preview != null) {
                preview(value)
                Spacer(Modifier.width(10.dp))
            }
            Text("×" + String.format(java.util.Locale.ENGLISH, "%.1f", value), color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(highLabel, color = C.Muted, fontSize = 10.sp)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(C.Surface3)) {
            Box(Modifier.fillMaxWidth(fraction).height(6.dp).clip(RoundedCornerShape(50)).background(C.Accent))
        }
        Text(if (focused) texts().settings.slider.focused else texts().settings.slider.idle, color = C.Muted, fontSize = 9.sp)
    }
}

@Composable
private fun SitesSection(app: HoltApp) {
    val all = texts()
    val s = all.settings.sites
    Heading(s.title, s.subtitle)
    // Each choice is a pair side by side, like the search engines.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OptionRow(s.desktop, s.recommended, app.settings.desktopMode, Modifier.weight(1f)) { app.settings.changeDesktopMode(true) }
        OptionRow(s.mobile, null, !app.settings.desktopMode, Modifier.weight(1f)) { app.settings.changeDesktopMode(false) }
    }
    Label(s.onStart)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OptionRow(s.startHome, null, !app.settings.restoreSession, Modifier.weight(1f)) { app.settings.changeRestoreSession(false) }
        OptionRow(s.startLast, s.startLastNote, app.settings.restoreSession, Modifier.weight(1f)) { app.settings.changeRestoreSession(true) }
    }
    Label(s.outsideLinks)
    dev.erokhin.holt.web.state.SettingsController.LinkOpening.entries.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { how ->
                OptionRow(how.label(s), null, app.settings.outsideLinks == how, Modifier.weight(1f)) { app.settings.changeOutsideLinks(how) }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Label(s.history)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OptionRow(s.saveHistory, s.saveHistoryNote, app.settings.saveHistory, Modifier.weight(1f)) { app.settings.changeSaveHistory(true) }
        OptionRow(s.noHistory, s.deletesSaved, !app.settings.saveHistory, Modifier.weight(1f)) {
            if (app.settings.saveHistory) {
                app.settings.changeSaveHistory(false)
                app.library.clearHistory()
                // Where videos stopped is history too.
                app.watching.clear()
                app.toasts.show(s.historyOffToast)
            }
        }
    }
    // Nothing is saved, so there is nothing to clear by itself.
    if (app.settings.saveHistory) {
        Label(all.history.autoClear)
        dev.erokhin.holt.web.ui.history.AutoClearChoice(app)
    }
    Spacer(Modifier.height(6.dp))
    dev.erokhin.holt.web.ui.history.ClearHistoryButton(app, all.history.clearButton)
    // Where videos stopped is part of the history: without it, nothing to choose.
    if (app.settings.saveHistory) ContinueWatchingChoice(app)
}

@Composable
private fun ContinueWatchingChoice(app: HoltApp) {
    val s = texts().settings.watching
    Label(s.title)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OptionRow(s.on, s.onNote, app.settings.rememberVideos, Modifier.weight(1f)) {
            app.settings.changeRememberVideos(true)
        }
        OptionRow(s.off, s.offNote, !app.settings.rememberVideos, Modifier.weight(1f)) {
            if (app.settings.rememberVideos) {
                app.settings.changeRememberVideos(false)
                app.watching.clear()
                app.toasts.show(s.offToast)
            }
        }
    }
    if (app.settings.rememberVideos) {
        Spacer(Modifier.height(6.dp))
        dev.erokhin.holt.web.ui.components.PillButton(s.forget, onClick = {
            val n = app.watching.clear()
            app.toasts.show(if (n > 0) s.forgot.count(n) else s.nothing)
        })
    }
}

/** A section's title that opens its project on GitHub (About, Holt Drop). */
@Composable
internal fun GitHubTitle(title: String, description: String, onClick: () -> Unit) {
    FocusBox(
        onClick = onClick,
        modifier = Modifier.offset(x = (-8).dp),
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        focusedColor = C.Surface3,
        grow = false,
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = C.Text, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.width(8.dp))
            Icon(HoltIcons.Link, description, tint = C.Accent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("GitHub", color = C.Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AboutSection(app: HoltApp) {
    val s = texts().settings.about
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    // Back from the intro, focus returns to the button that opened it.
    val introButton = remember { FocusRequester() }
    var introOpened by remember { mutableStateOf(false) }
    LaunchedEffect(app.nav.tour) {
        if (app.nav.tour) {
            introOpened = true
        } else if (introOpened) {
            introOpened = false
            repeat(5) {
                runCatching { introButton.requestFocus() }
                kotlinx.coroutines.delay(50)
            }
        }
    }
    // Header: the name opens the source code on GitHub, the intro sits on the right.
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GitHubTitle("Holt Web $version", s.source) { app.browser.open("https://github.com/deniserokhinme/holt-web") }
        Spacer(Modifier.weight(1f))
        PillButton(
            s.intro,
            onClick = { app.showIntro() },
            modifier = Modifier.focusRequester(introButton),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.offset(y = (-6).dp)) {
        // The engine's own version (e.g. 162.0), so it follows GeckoView updates by itself.
        Text(s.engine.with("version" to org.mozilla.geckoview.BuildConfig.MOZ_APP_VERSION), color = C.Muted, fontSize = 11.sp)
        Text(s.local, color = C.Muted, fontSize = 11.sp)
    }
    // Updates: the button and what it found, then whether to check by itself.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CheckForUpdatesButton(app)
        UpdateStatus(app)
    }
    AutoCheckOption(app)
    Label(s.licenses)
    Text(s.licensesNote, color = C.Muted, fontSize = 10.sp)
    LicenseCards(app)
}
