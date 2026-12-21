package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.hostOf
import kotlinx.coroutines.delay

@Composable
fun AddressEditor(app: HoltApp) {
    val start = if (app.nav.addressFromHome) "" else app.browser.url.takeUnless { it.startsWith("about:") } ?: ""
    var field by remember { mutableStateOf(TextFieldValue(start, selection = TextRange(0, start.length))) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val version = app.library.version
    val suggestions = remember(field.text, version) { app.library.suggestions(field.text) }
    val typed = field.text.trim()
    // What's on the TV's clipboard (copied on a page, or sent by Quick Share), offered as a row.
    val clip = remember { app.page.clipboardText()?.trim()?.replace('\n', ' ')?.takeIf { it.isNotEmpty() } }

    fun go(target: String) {
        keyboard?.hide()
        app.browser.open(target)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.Bg)
            .padding(start = 46.dp, end = 46.dp, top = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(50))
                .background(C.Accent)
                .padding(start = 18.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = C.OnAccent, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(14.dp))
            BasicTextField(
                value = field,
                onValueChange = { field = it },
                singleLine = true,
                textStyle = TextStyle(color = C.OnAccent, fontSize = 17.sp, fontFamily = C.Font),
                cursorBrush = SolidColor(C.OnAccent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (typed.isNotEmpty()) go(typed) }, onSearch = { if (typed.isNotEmpty()) go(typed) }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus)
                    .onPreviewKeyEvent { e ->
                        val enter = e.key == Key.Enter || e.key == Key.NumPadEnter
                        if (enter && e.type == KeyEventType.KeyUp && typed.isNotEmpty()) go(typed)
                        enter
                    },
            )
            if (field.text.isNotEmpty()) {
                FillBox(
                    onClick = { field = TextFieldValue("") },
                    modifier = Modifier.size(32.dp),
                    color = Color.Transparent,
                    focusedColor = C.OnAccent,
                    focusScale = 1.1f,
                ) { focused ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, stringResource(R.string.common_clear), tint = if (focused) C.Accent else C.OnAccent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        if (clip != null && clip != typed) {
            SuggestionRow(HoltIcons.Paste, stringResource(R.string.address_paste_clipboard), "“" + clip.take(60) + "”") {
                field = TextFieldValue(clip, selection = TextRange(clip.length))
                runCatching { focus.requestFocus() }
            }
        }
        if (typed.isNotEmpty()) {
            val looksLikeSite = !typed.contains(' ') && typed.contains('.')
            SuggestionRow(
                if (looksLikeSite) HoltIcons.Link else Icons.Filled.Search,
                if (looksLikeSite) typed else stringResource(R.string.address_search_for, app.settings.engineName ?: stringResource(R.string.search_custom_name), typed),
                if (looksLikeSite) stringResource(R.string.address_go_to_site) else null,
            ) { go(typed) }
        }
        suggestions.forEach { e ->
            SuggestionRow(null, e.title.ifBlank { hostOf(e.url) }, e.url.substringAfter("://", e.url).removePrefix("www."), url = e.url) { go(e.url) }
        }
        Text(
            stringResource(R.string.address_hint),
            color = C.Muted,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 12.dp, top = 4.dp),
        )
    }
    LaunchedEffect(Unit) {
        repeat(4) {
            runCatching { focus.requestFocus() }
            delay(50)
        }
        keyboard?.show()
    }
}

@Composable
private fun SuggestionRow(icon: ImageVector?, title: String, sub: String?, url: String? = null, onClick: () -> Unit) {
    FillBox(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        focusScale = 1f,
    ) { focused ->
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(C.Card),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = C.Text, modifier = Modifier.size(20.dp))
                }
            } else {
                Monogram(url ?: title, 40.dp)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                title,
                color = C.content(focused),
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (sub != null) {
                Spacer(Modifier.width(13.dp))
                Text(
                    sub,
                    color = if (focused) C.OnAccent.copy(alpha = 0.7f) else C.Muted,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
