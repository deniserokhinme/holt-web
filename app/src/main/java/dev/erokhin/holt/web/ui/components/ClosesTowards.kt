package dev.erokhin.holt.web.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager

/**
 * A side panel that closes when the arrow towards the page is pressed with nothing more to
 * focus that way (◀ in the panel on the right, ▶ in the one on the left). Focus stays inside.
 */
@Composable
fun Modifier.closesTowards(direction: FocusDirection, onClose: () -> Unit): Modifier {
    val focus = LocalFocusManager.current
    val key = when (direction) {
        FocusDirection.Left -> Key.DirectionLeft
        FocusDirection.Right -> Key.DirectionRight
        FocusDirection.Up -> Key.DirectionUp
        else -> Key.DirectionDown
    }
    return this
        .onPreviewKeyEvent { e ->
            if (e.key != key) return@onPreviewKeyEvent false
            if (e.type == KeyEventType.KeyDown && !focus.moveFocus(direction)) onClose()
            true
        }
        .focusProperties { onExit = { if (requestedFocusDirection == direction) cancelFocusChange() } }
        .focusGroup()
}
