package dev.erokhin.holt.web.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.components.qrBitmap
import dev.erokhin.holt.web.ui.theme.C
import dev.erokhin.holt.web.ui.theme.HoltIcons

private const val PAGES = 6
private const val HOLT_DROP = "https://github.com/deniserokhinme/holt-drop"

/**
 * The intro: a few cards on what Holt Web is and how to use it, shown on the first launch (and
 * from Settings → About). Next / Back flip through them, Skip closes; Back on the remote goes to
 * the previous card. The add-ons card offers uBlock Origin and a password manager; nothing is
 * installed without asking.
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
                        0 -> EnginePage()
                        1 -> AddonsPage(app)
                        2 -> DropPage()
                        3 -> HistoryPage()
                        4 -> ControlsPage()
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
                    PillButton("Skip", onClick = { app.answerWelcome(installAdBlock = false) })
                    Spacer(Modifier.width(8.dp))
                }
                if (page > 0) {
                    PillButton("Back", onClick = { app.nav.tourPage = page - 1 })
                    Spacer(Modifier.width(8.dp))
                }
                PillButton(
                    if (page < PAGES - 1) "Next" else "Start browsing",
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

@Composable
private fun ColumnScope.EnginePage() {
    Title("Welcome to Holt Web")
    Body("A browser for the TV and its remote, built on Firefox's engine (GeckoView).")
    Body("Sites open in their desktop versions by default, the way they look on a computer; video plays in full screen.")
    Note("A few cards on what it can do. Skip them if you like.")
    Spacer(Modifier.weight(1f))
    // How to get back here later.
    Callout {
        Text(
            "To see these cards again: Settings → About → Show the intro again.",
            color = C.Text2, fontSize = 11.sp, lineHeight = 15.sp,
        )
    }
}

@Composable
private fun AddonsPage(app: HoltApp) {
    Title("Firefox add-ons", HoltIcons.Puzzle)
    Body("Add-ons from addons.mozilla.org work here, just like in Firefox.")
    Note("Settings → Add-ons → Open addons.mozilla.org, pick one and click “Add to Firefox”. Pinned add-ons get a button in the top bar.")
    Offer(HoltIcons.Shield, "uBlock Origin", "Blocks ads and trackers — pages load faster and videos start without ads.") {
        when (app.addons.adBlock) {
            AdBlockState.NOT_INSTALLED, AdBlockState.FAILED ->
                PillButton("Install", onClick = { app.addons.installAdBlock() }, icon = HoltIcons.Shield)
            AdBlockState.INSTALLING, AdBlockState.CHECKING -> Text("Installing…", color = C.Muted, fontSize = 11.sp)
            AdBlockState.ACTIVE -> Installed()
            AdBlockState.DISABLED -> Text("Installed, off", color = C.Muted, fontSize = 11.sp)
        }
    }
    Offer(HoltIcons.Key, "Show my Password", "Remembers and fills in your logins. Kept encrypted on this TV, no account.") {
        val id = AddonManager.PASSWORDS_ID
        when {
            app.addons.isInstalled(id) -> Installed()
            id in app.addons.installing -> Text("Installing…", color = C.Muted, fontSize = 11.sp)
            else -> PillButton("Install", onClick = { app.addons.installOffered(id, AddonManager.PASSWORDS_URL) }, icon = HoltIcons.Key)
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
private fun Installed() {
    Text("Installed ✓", color = C.Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun DropPage() {
    val qr = remember { qrBitmap(HOLT_DROP) }
    Title("Send from your phone", HoltIcons.Phone)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Body("Holt Drop turns the TV into a Quick Share receiver. On an Android phone: Share → Quick Share → the TV, with nothing to install on the phone.")
            Note("A link opens here in Holt Web, text lands on the TV's clipboard, a photo opens in a tab (hold OK to make it the home background).")
            Note("Holt Drop is a separate app; it works on its own too.")
        }
        Spacer(Modifier.width(18.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Image(qr, null, Modifier.size(104.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).padding(7.dp))
            Text("github.com/deniserokhinme/holt-drop", color = C.Muted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun HistoryPage() {
    Title("Your history stays here", HoltIcons.History)
    Body("History and likes are kept only on this TV; nothing is sent anywhere.")
    Note("Don't want it at all? Settings → Sites & data → Don't save history (this also deletes what's saved).")
    Note("Holt Web can also reopen your last tabs when it starts: Settings → Sites & data → When Holt Web starts.")
}

@Composable
private fun ControlsPage() {
    Title("The remote", HoltIcons.Cursor)
    val rows = listOf(
        "Arrows" to "move the cursor; hold to go faster",
        "OK" to "click · hold for the link menu, text selection, paste",
        "CH + / CH −" to "scroll the page",
        "▲ at the top" to "the top bar: address, tabs, add-ons",
        "◀ at the left edge" to "the browser menu",
        "▶ at the right edge" to "history and likes",
        "Menu or hold Back" to "the browser menu",
        "Back" to "the previous page; on the first one, home",
    )
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        rows.forEach { (key, action) ->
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
    Title("Make the buttons yours", HoltIcons.Phone)
    Body("Any button on the remote can do something else: open the menu, a new tab, tabs, history, reload, like the page, page up or down…")
    Note("Settings → Remote buttons: pick an action, press Assign, then press the button. A button can have one action for a short press and another for a hold.")
    Note("Arrows, OK and a short Back always stay as they are.")
}
