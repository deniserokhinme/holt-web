package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*

@Composable
internal fun RemoteSection(app: HoltApp) {
    Heading("Remote buttons", "Choose which button does what. “Hold” means pressing it for half a second.")
    Text(
        "Arrows and OK are for the cursor; a short Back is always Back. Some buttons (Home, the assistant, app buttons) " +
            "are kept by the TV and never reach the browser.",
        color = C.Muted, fontSize = 10.sp, lineHeight = 14.sp,
    )
    val version = app.keys.version
    dev.erokhin.holt.web.data.RemoteAction.entries.forEach { action ->
        val keys = remember(version) { app.keys.keysFor(action).joinToString(", ") { it.label } }
        val assignFocus = remember { androidx.compose.ui.focus.FocusRequester() }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f)) {
                Text(action.label, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    keys.ifEmpty { "not assigned" } + if (action.note.isNotEmpty()) "  ·  ${action.note}" else "",
                    color = if (keys.isEmpty()) C.Muted else C.Accent, fontSize = 10.sp,
                )
            }
            PillButton("Assign", onClick = { app.keys.capturing = action }, modifier = Modifier.focusRequester(assignFocus))
            if (keys.isNotEmpty()) {
                PillButton("Clear", onClick = {
                    // Clear disappears once nothing is assigned; hand focus to Assign first so it
                    // stays on this row instead of jumping to the top of the screen.
                    runCatching { assignFocus.requestFocus() }
                    app.keys.clear(action)
                })
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    PillButton("Reset to defaults", onClick = { app.keys.reset() })
}

/** Waiting for a button press to assign (see MainActivity.dispatchKeyEvent). */
@Composable
fun KeyCaptureOverlay(app: HoltApp) {
    val action = app.keys.capturing ?: return
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(C.Panel)
                .padding(28.dp)
                .width(420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Press a button for", color = C.Text2, fontSize = 12.sp)
            Text(action.label, color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "Short press, or hold it for half a second to use the button’s “hold”. " +
                    "A short Back cancels; holding Back can be assigned.",
                color = C.Muted, fontSize = 11.sp, lineHeight = 15.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}
