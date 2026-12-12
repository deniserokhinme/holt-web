package dev.erokhin.holt.web.ui.browser

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxScope
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun CursorLayer(app: HoltApp) {
    val cursor = app.cursor
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            now = SystemClock.uptimeMillis()
        }
    }
    val idle = now - cursor.lastActivity > 4000
    val alpha by animateFloatAsState(if (idle || cursor.scrollMode) 0f else 1f, label = "cursor")

    Box(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val radius = with(density) { (if (cursor.pressed) 13.dp else 10.dp).toPx() }
        val ringColor = if (cursor.pressed) C.Accent else Color.White
        Canvas(Modifier.fillMaxSize().alpha(alpha)) {
            val c = Offset(cursor.x, cursor.y)
            drawCircle(Color.Black.copy(alpha = 0.55f), radius + 2.5f, c, style = Stroke(width = 3f))
            drawCircle(ringColor.copy(alpha = 0.35f), radius, c)
            drawCircle(ringColor, radius, c, style = Stroke(width = with(density) { 1.5.dp.toPx() }))
            drawCircle(Color.White, with(density) { 1.5.dp.toPx() }, c)
            if (cursor.pressed) drawCircle(C.Accent.copy(alpha = 0.22f), radius + with(density) { 4.dp.toPx() }, c)
        }

        // Settings → Remote buttons → Screen edges: near an edge that does something, a handle
        // on that edge and a hint saying what pushing on does.
        val near = with(density) { 40.dp.toPx() }
        val left = app.keys.leftEdge
        val right = app.keys.rightEdge
        val nearLeft = left != null && cursor.x < cursor.pageRect.left + near
        val nearRight = right != null && cursor.x > cursor.pageRect.right - near

        if (cursor.selecting) {
            Text(
                "Selecting text \u00B7 move the cursor to extend \u00B7 OK when done \u00B7 Back cancels",
                color = C.OnAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(20.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(C.Accent)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        } else if (cursor.scrollMode) {
            // Only shown when scroll mode was turned on with an assigned button.
            Text(
                "Scroll mode \u00B7 arrows scroll \u00B7 OK returns to the cursor",
                color = C.Text2, fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(20.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(C.Bg.copy(alpha = 0.9f))
                    .padding(horizontal = 11.dp, vertical = 8.dp),
            )
        } else if (!app.browser.fullScreen && !idle) {
            if (nearLeft) {
                EdgeHandle(Alignment.CenterStart, start = true)
                EdgeHint("Press ◀ again ${edgeHint(left)}", Alignment.BottomStart)
            }
            if (nearRight) {
                EdgeHandle(Alignment.CenterEnd, start = false)
                EdgeHint("Press ▶ again ${edgeHint(right)}", Alignment.BottomEnd)
            }
        }
    }
}

/** The strip on an edge of the screen that does something when the cursor pushes against it. */
@Composable
private fun BoxScope.EdgeHandle(alignment: Alignment, start: Boolean) {
    val shape = if (start) RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)
    else RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)
    Box(
        Modifier
            .align(alignment)
            .size(width = 9.dp, height = 120.dp)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.7f)),
    )
}

@Composable
private fun BoxScope.EdgeHint(text: String, alignment: Alignment) {
    Text(
        text,
        color = C.Text2,
        fontSize = 10.sp,
        modifier = Modifier
            .align(alignment)
            .padding(20.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(C.Bg.copy(alpha = 0.9f))
            .padding(horizontal = 11.dp, vertical = 8.dp),
    )
}

/** "Press ◀ again …" — what the edge does. */
private fun edgeHint(action: RemoteAction): String = when (action) {
    RemoteAction.MENU -> "for the menu"
    RemoteAction.QUICK_HISTORY -> "for history & likes"
    RemoteAction.BACK -> "to go back"
    RemoteAction.FORWARD -> "to go forward"
    RemoteAction.TABS -> "for the tabs"
    RemoteAction.TOP_BAR -> "for the top bar"
    RemoteAction.HOME -> "for the home screen"
    else -> "· ${action.label.lowercase()}"
}
