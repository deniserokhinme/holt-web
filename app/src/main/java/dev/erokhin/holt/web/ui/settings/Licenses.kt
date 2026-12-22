package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Something built into the app, with the notice its license asks for. [files] are full license
 * texts in assets/licenses, shown one after another.
 */
internal class Notice(
    val id: String,
    val name: String,
    val what: String,
    val license: String,
    val copyright: String?,
    val files: List<String>,
    val source: String? = null,
)

internal val notices = listOf(
    Notice(
        "holt", "Holt Web", "This browser", "MIT", null,
        listOf("mit-holt-web.txt"),
        source = "https://github.com/deniserokhinme/holt-web",
    ),
    Notice(
        "geckoview", "GeckoView", "The browser engine, from Firefox", "MPL 2.0",
        "Copyright Mozilla Foundation and contributors",
        listOf("mpl-2.0.txt"),
        source = "https://github.com/mozilla-firefox/firefox",
    ),
    Notice(
        "androidx", "AndroidX and Compose", "The interface: Compose, Material 3, Material icons", "Apache 2.0",
        "Copyright The Android Open Source Project",
        listOf("apache-2.0.txt"),
    ),
    Notice(
        "kotlin", "Kotlin", "The language's standard library and coroutines", "Apache 2.0",
        "Copyright JetBrains s.r.o. and Kotlin Programming Language contributors",
        listOf("apache-2.0.txt"),
    ),
    Notice(
        "zxing", "ZXing", "QR codes for opening a page on the phone", "Apache 2.0",
        "Copyright ZXing authors",
        listOf("notice-zxing.txt", "apache-2.0.txt"),
    ),
    Notice("catppuccin", "Catppuccin", "Color themes", "MIT", null, listOf("mit-catppuccin.txt")),
    Notice("geist", "Geist and Geist Mono", "Fonts, by Vercel", "SIL OFL 1.1", null, listOf("ofl-geist.txt")),
    Notice("instrument", "Instrument Sans", "Font, by Instrument", "SIL OFL 1.1", null, listOf("ofl-instrument-sans.txt")),
)

/** The cards in About; OK on one opens its license. */
@Composable
internal fun LicenseCards(app: HoltApp) {
    notices.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            row.forEach { n ->
                AccentBox(
                    onClick = { app.nav.license = n.id },
                    modifier = Modifier.weight(1f).height(70.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = TileColor,
                ) { lit ->
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 17.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(n.name, color = if (lit) C.OnAccent else C.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                n.license, color = if (lit) C.OnAccent else C.Text2, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (lit) C.OnAccent.copy(alpha = 0.15f) else C.Surface2).padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Text(n.what, color = if (lit) C.OnAccent.copy(alpha = 0.75f) else C.Text2, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
            // An odd count: keep the last card half-width.
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** The full text of one license, over the settings. ▲ ▼ scroll it, Back closes it. */
@Composable
fun LicensePanel(app: HoltApp) {
    val notice = notices.firstOrNull { it.id == app.nav.license } ?: return
    val context = LocalContext.current
    val text = remember(notice.id) {
        notice.files.joinToString("\n\n\n") { file ->
            runCatching { context.assets.open("licenses/$file").bufferedReader().use { it.readText() } }
                .getOrDefault("($file is missing)")
        }.trimEnd()
    }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { 120.dp.toPx() }
    val textFocus = remember { FocusRequester() }
    val textInteraction = remember { MutableInteractionSource() }
    val textFocused by textInteraction.collectIsFocusedAsState()

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 80.dp, vertical = 28.dp)
                // ◀ ▶ ▲ ▼ stay in the panel, not on the settings behind it.
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup()
                .clip(RoundedCornerShape(18.dp))
                .background(C.Panel)
                .padding(horizontal = 26.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${notice.name} · ${notice.license}", color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                notice.copyright?.let { Text(it, color = C.Text2, fontSize = 13.sp) }
                notice.source?.let { Text(stringResource(R.string.settings_about_source_code, it), color = C.Text2, fontSize = 13.sp) }
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(C.Bg)
                    .border(if (textFocused) 2.dp else 0.dp, if (textFocused) C.Accent else Color.Transparent, RoundedCornerShape(12.dp))
                    .focusRequester(textFocus)
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            // At the end, ▼ goes on to the buttons below.
                            Key.DirectionDown -> if (scroll.value < scroll.maxValue) {
                                scope.launch { scroll.animateScrollBy(step) }
                                true
                            } else false
                            Key.DirectionUp -> {
                                scope.launch { scroll.animateScrollBy(-step) }
                                true
                            }
                            else -> false
                        }
                    }
                    .focusable(interactionSource = textInteraction)
                    .verticalScroll(scroll)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text(text, color = C.Text2, fontSize = 13.sp, lineHeight = 19.sp, fontFamily = Fonts.byId("geist_mono").family)
            }
            // The hint, and the buttons under the text.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_about_license_hint), color = C.Text2, fontSize = 12.sp, modifier = Modifier.weight(1f))
                if (notice.id == "geckoview") {
                    // Everything inside the engine, with its own licenses, as Firefox lists it.
                    PillButton(stringResource(R.string.settings_about_engine_components), onClick = {
                        app.nav.license = null
                        app.browser.open("about:license")
                    })
                    Spacer(Modifier.width(8.dp))
                }
                PillButton(stringResource(R.string.common_close), onClick = { app.nav.license = null })
            }
        }
    }
    FocusSoon(textFocus, notice.id)
}
