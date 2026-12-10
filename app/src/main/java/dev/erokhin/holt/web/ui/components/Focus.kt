package dev.erokhin.holt.web.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.key
import kotlinx.coroutines.delay

/** Asks for focus a few times: right after an overlay opens, the page may still hold it. */
@Composable
fun FocusSoon(requester: FocusRequester, key: Any? = Unit) {
    LaunchedEffect(key) {
        repeat(5) {
            runCatching { requester.requestFocus() }
            delay(50)
        }
    }
}
