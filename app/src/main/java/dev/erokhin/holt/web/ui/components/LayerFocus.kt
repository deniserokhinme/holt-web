package dev.erokhin.holt.web.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import dev.erokhin.holt.web.state.Layer
import dev.erokhin.holt.web.state.Navigator
import kotlinx.coroutines.delay

/**
 * One layer of the stack (see Navigator.stack; null: the screen under them all) on screen. While
 * another layer is on top, the arrows can't move the focus into this one; when it's on top again,
 * the focus comes back to where it was in it (Back from a dialog lands on the button that opened it).
 */
private val ARROWS = setOf(
    FocusDirection.Up, FocusDirection.Down, FocusDirection.Left, FocusDirection.Right,
    FocusDirection.Next, FocusDirection.Previous,
)

/** The item last focused in a layer (see [rememberedInLayer]). */
private class LayerMemory {
    var last: FocusRequester? = null
}

private val LocalLayerMemory = staticCompositionLocalOf<LayerMemory?> { null }

/**
 * A focusable item that the focus comes back to when its layer is on top again. Goes before the
 * item's focus target (clickable, focusable). FillBox and FocusBox have it, and so the buttons,
 * rows and cards made of them.
 * (Compose's focusRestorer() can't do it: it keeps the item only when the arrows take the focus
 * out, not another layer, and only one group deep: back in, it lands on the first item of a list.)
 */
@Composable
fun Modifier.rememberedInLayer(): Modifier {
    val memory = LocalLayerMemory.current ?: return this
    val self = remember { FocusRequester() }
    DisposableEffect(memory) {
        onDispose { if (memory.last === self) memory.last = null }
    }
    return this
        .onFocusChanged { if (it.isFocused) memory.last = self }
        .focusRequester(self)
}

@Composable
fun LayerBox(nav: Navigator, layer: Layer?, content: @Composable () -> Unit) {
    val requester = remember { FocusRequester() }
    val memory = remember { LayerMemory() }
    val onTop = nav.top == layer
    var covered by remember { mutableStateOf(false) }
    var hasFocus by remember { mutableStateOf(false) }
    // The item it was on when another layer came over it: kept apart, because when that layer
    // goes, Compose puts the focus on the first item of this one for a moment (that's "last" then).
    val was = remember { object { var onTop = onTop; var item: FocusRequester? = null } }
    SideEffect {
        if (was.onTop && !onTop) was.item = memory.last
        was.onTop = onTop
    }
    LaunchedEffect(onTop) {
        if (!onTop) {
            covered = true
            return@LaunchedEffect
        }
        if (!covered) return@LaunchedEffect
        covered = false
        // The layer that was over it leaves the screen first, and this one's items may not be
        // there yet: until the focus is really in it. The item it was on, or else its first one.
        // Really on that item: a group on the way in may hand the focus to one of its own
        // (Settings' section, with its focusRestorer); once the focus is inside, it doesn't.
        val item = was.item
        repeat(5) {
            val back = item?.let { runCatching { it.requestFocus() }.getOrDefault(false) } ?: false
            if (!back) runCatching { requester.requestFocus() }
            delay(40)
            if (hasFocus && (!back || memory.last === item)) return@LaunchedEffect
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .focusProperties {
                // Covered by another layer: the arrows don't come in here.
                onEnter = { if (nav.top != layer) cancelFocusChange() }
                // A panel or a dialog: the arrows don't go out of it either (into the top bar under
                // a panel opened from it, which keeps its button focusable for coming back).
                if (layer != null) onExit = { if (requestedFocusDirection in ARROWS) cancelFocusChange() }
            }
            .onFocusChanged { hasFocus = it.hasFocus }
            // Before focusGroup(): acts on the layer's group, not on the first item in it.
            .focusRequester(requester)
            .focusGroup(),
    ) {
        CompositionLocalProvider(LocalLayerMemory provides memory) { content() }
    }
}
