package dev.erokhin.holt.web.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.delay
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.engine.AdBlockState
import dev.erokhin.holt.web.engine.AddonManager
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.settings.HoltDropButton
import dev.erokhin.holt.web.ui.settings.HoltDropProblem
import dev.erokhin.holt.web.ui.settings.LanguageChoice
import dev.erokhin.holt.web.ui.theme.C
import dev.erokhin.holt.web.ui.theme.HoltIcons

private const val PAGES = 7

/**
 * The intro: the language first, then a few cards on what Holt Web is and how to use it, shown
 * on the first launch (and from Settings → About). Next / Back flip through them, Skip closes;
 * Back on the remote goes to the previous card. The add-ons card offers uBlock Origin and a
 * password manager; nothing is installed without asking.
 */
@Composable
fun Welcome(app: HoltApp) {
    val page = app.nav.tourPage
    val next = remember { FocusRequester() }
    val holder = remember { FocusRequester() }
    var holderFocused by remember { mutableStateOf(false) }
    // A pop-up over the screen: the home screen stays visible around it.
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            // Taps don't reach the screen under it.
            .pointerInput(Unit) { detectTapGestures { } }
            // Opened by a tap (touch mode), the buttons can't take focus yet, so the pop-up itself
            // holds it: the remote's keys never reach the screen behind. The first key moves it to Next.
            .focusRequester(holder)
            .onFocusChanged { holderFocused = it.isFocused }
            .focusable()
            .onKeyEvent { e ->
                if (!holderFocused || e.key == Key.Back || e.key == Key.Escape) return@onKeyEvent false
                if (e.type == KeyEventType.KeyDown) runCatching { next.requestFocus() }
                true
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                // The remote stays inside the pop-up: the arrows can't move focus to what's behind it.
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup()
                .width(520.dp)
                .height(340.dp)
                .shadow(24.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(C.Panel)
                .border(1.dp, C.Border, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally { it / 6 * dir } + fadeIn()) togetherWith (slideOutHorizontally { -it / 6 * dir } + fadeOut())
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "intro",
            ) { p ->
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    when (p) {
                        0 -> LanguagePage(app)
                        1 -> EnginePage()
                        2 -> AddonsPage(app)
                        3 -> DropPage(app)
                        4 -> HistoryPage()
                        5 -> ControlsPage()
                        else -> ButtonsPage()
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Where we are.
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(PAGES) { i ->
                        Box(
                            Modifier
                                .size(width = if (i == page) 18.dp else 7.dp, height = 7.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (i == page) C.Accent else C.Surface3),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (page < PAGES - 1) {
                    PillButton(stringResource(R.string.intro_skip), onClick = { app.answerWelcome(installAdBlock = false) })
                    Spacer(Modifier.width(8.dp))
                }
                if (page > 0) {
                    PillButton(stringResource(R.string.common_back), onClick = { app.nav.tourPage = page - 1 })
                    Spacer(Modifier.width(8.dp))
                }
                PillButton(
                    stringResource(if (page < PAGES - 1) R.string.intro_next else R.string.intro_start),
                    onClick = { if (page < PAGES - 1) app.nav.tourPage = page + 1 else app.answerWelcome(installAdBlock = false) },
                    modifier = Modifier.focusRequester(next),
                    primary = true,
                )
            }
        }
    }
    LaunchedEffect(Unit) {
        repeat(5) {
            runCatching { holder.requestFocus() }
            runCatching { next.requestFocus() }
            delay(50)
        }
    }
}

@Composable
private fun Title(text: String, icon: ImageVector? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(C.Accent),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) Icon(icon, null, tint = C.OnAccent, modifier = Modifier.size(16.dp))
            else Icon(painterResource(R.drawable.ic_holt_mark), null, tint = C.OnAccent, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(text, color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun Body(text: String) {
    Text(text, color = C.Text2, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
private fun Note(text: String) {
    Text(text, color = C.Muted, fontSize = 10.5.sp, lineHeight = 14.sp)
}

/** A rounded box for the main point of a card. */
@Composable
private fun Callout(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Surface).padding(horizontal = 14.dp, vertical = 11.dp)) { content() }
}

/** The first card: the app's language (the TV's own by default). Picking one switches at once. */
@Composable
private fun ColumnScope.LanguagePage(app: HoltApp) {
    Title(stringResource(R.string.intro_language_title))
    Body(stringResource(R.string.intro_language_body))
    Spacer(Modifier.height(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LanguageChoice(app)
    }
    Spacer(Modifier.weight(1f))
    Note(stringResource(R.string.intro_language_note))
}

@Composable
private fun ColumnScope.EnginePage() {
    Title(stringResource(R.string.intro_engine_title))
    Body(stringResource(R.string.intro_engine_body1))
    Body(stringResource(R.string.intro_engine_body2))
    Note(stringResource(R.string.intro_engine_note))
    Spacer(Modifier.weight(1f))
    // How to get back here later.
    Callout {
        Text(stringResource(R.string.intro_engine_again), color = C.Text2, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun AddonsPage(app: HoltApp) {
    val install = stringResource(R.string.intro_addons_install)
    val installing = stringResource(R.string.intro_addons_installing)
    val installed = stringResource(R.string.intro_addons_installed)
    Title(stringResource(R.string.intro_addons_title), HoltIcons.Puzzle)
    Body(stringResource(R.string.intro_addons_body))
    Note(stringResource(R.string.intro_addons_note))
    Offer(HoltIcons.Shield, "uBlock Origin", stringResource(R.string.intro_addons_ublock)) {
        when (app.addons.adBlock) {
            AdBlockState.NOT_INSTALLED, AdBlockState.FAILED ->
                PillButton(install, onClick = { app.addons.installAdBlock() }, icon = HoltIcons.Shield)
            AdBlockState.INSTALLING, AdBlockState.CHECKING -> Text(installing, color = C.Muted, fontSize = 11.sp)
            AdBlockState.ACTIVE -> Installed(installed)
            AdBlockState.DISABLED -> Text(stringResource(R.string.intro_addons_installed_off), color = C.Muted, fontSize = 11.sp)
        }
    }
    Offer(HoltIcons.Key, "Show my Password", stringResource(R.string.intro_addons_passwords)) {
        val id = AddonManager.PASSWORDS_ID
        when {
            app.addons.isInstalled(id) -> Installed(installed)
            id in app.addons.installing -> Text(installing, color = C.Muted, fontSize = 11.sp)
            else -> PillButton(install, onClick = { app.addons.installOffered(id, AddonManager.PASSWORDS_URL) }, icon = HoltIcons.Key)
        }
    }
}

/** An add-on Holt Web suggests: icon, name, what it does, and its install button or state. */
@Composable
private fun Offer(icon: ImageVector, name: String, about: String, action: @Composable () -> Unit) {
    Callout {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = C.Green, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(about, color = C.Muted, fontSize = 11.sp, lineHeight = 15.sp)
            }
            Spacer(Modifier.width(12.dp))
            action()
        }
    }
}

@Composable
private fun Installed(text: String) {
    Text(text, color = C.Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
}

/** Holt Drop: what it does, and installing it right here (Android asks to confirm). */
@Composable
private fun DropPage(app: HoltApp) {
    LaunchedEffect(Unit) { app.holtDrop.checkLatest() }
    Title(stringResource(R.string.intro_drop_title), HoltIcons.Phone)
    Body(stringResource(R.string.intro_drop_body))
    Note(stringResource(R.string.intro_drop_note1))
    Offer(HoltIcons.Download, "Holt Drop", "${stringResource(R.string.holt_drop_quick_share)} · ${stringResource(R.string.holt_drop_local_send)}") {
        if (app.holtDrop.installed != null && !app.holtDrop.busy && !app.holtDrop.updatable) Installed(stringResource(R.string.intro_addons_installed))
        else HoltDropButton(app)
    }
    HoltDropProblem(app)
    Note(stringResource(R.string.intro_drop_note2))
}

@Composable
private fun HistoryPage() {
    Title(stringResource(R.string.intro_history_title), HoltIcons.History)
    Body(stringResource(R.string.intro_history_body))
    Note(stringResource(R.string.intro_history_note1))
    Note(stringResource(R.string.intro_history_note2))
}

@Composable
private fun ControlsPage() {
    Title(stringResource(R.string.intro_controls_title), HoltIcons.Cursor)
    val rows = listOf(
        R.string.intro_controls_arrows to R.string.intro_controls_arrows_note,
        R.string.intro_controls_ok to R.string.intro_controls_ok_note,
        R.string.intro_controls_channel to R.string.intro_controls_channel_note,
        R.string.intro_controls_top to R.string.intro_controls_top_note,
        R.string.intro_controls_left to R.string.intro_controls_left_note,
        R.string.intro_controls_right to R.string.intro_controls_right_note,
        R.string.intro_controls_menu to R.string.intro_controls_menu_note,
        R.string.intro_controls_back to R.string.intro_controls_back_note,
    )
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        rows.forEach { (keyId, actionId) ->
            val key = stringResource(keyId)
            val action = stringResource(actionId)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    key, color = C.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .width(140.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(C.Surface2)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(action, color = C.Text2, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ButtonsPage() {
    Title(stringResource(R.string.intro_buttons_title), HoltIcons.Phone)
    Body(stringResource(R.string.intro_buttons_body))
    Note(stringResource(R.string.intro_buttons_note1))
    Note(stringResource(R.string.intro_buttons_note2))
}
