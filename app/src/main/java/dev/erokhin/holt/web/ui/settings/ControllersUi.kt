package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.data.ControllerKind
import dev.erokhin.holt.web.ui.components.FocusSoon
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.theme.C

/**
 * A device sent its first press: is it a remote or a phone app? The likely answer has the focus,
 * so OK takes it; Back asks again next start.
 */
@Composable
fun ControllerQuestion(app: HoltApp) {
    val q = app.controllers.asking ?: return
    val guessRow = remember(q.key) { FocusRequester() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup()
                .width(440.dp)
                .shadow(24.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(C.Panel)
                .border(1.dp, C.Border, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("New remote control", color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "“${q.name}” just moved the cursor. What is it? The cursor moves a bit differently for each.",
                color = C.Muted, fontSize = 11.sp, lineHeight = 15.sp,
            )
            Spacer(Modifier.height(8.dp))
            ControllerKind.entries.forEach { kind ->
                OptionRow(
                    kind.label,
                    if (kind == q.guess) "looks like it" else null,
                    selected = kind == q.guess,
                    modifier = if (kind == q.guess) Modifier.focusRequester(guessRow) else Modifier,
                ) { app.controllers.answer(kind) }
            }
            Spacer(Modifier.height(6.dp))
            Text("Back: ask next time  ·  Change it any time in Settings → Remote buttons", color = C.Muted, fontSize = 10.sp)
        }
    }
    FocusSoon(guessRow)
}

/** Settings → Remote buttons: the remotes and phone apps seen so far, and what each is. */
@Composable
internal fun ControllersList(app: HoltApp) {
    Heading("Remotes and phones", "A new one is asked about on its first press. A phone app’s quick taps and swipes speed the cursor up; on a remote, holding does.")
    val known = app.controllers.known
    if (known.isEmpty()) {
        Text("None yet.", color = C.Muted, fontSize = 11.sp)
        return
    }
    known.forEach { c ->
        Label(c.name)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ControllerKind.entries.forEach { kind ->
                OptionRow(kind.label, null, c.kind == kind, Modifier.weight(1f)) { app.controllers.set(c.key, c.name, kind) }
            }
            PillButton("Forget", onClick = { app.controllers.forget(c.key) })
        }
    }
}
