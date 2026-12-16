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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxScope
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.clockText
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
    val idle = cursor.idle(now)
    // A full-screen video the buttons drive: no cursor (▲ ▼ bring it back).
    val video = app.video
    val videoKeys = video.active(now) && !cursor.selecting
    val alpha by animateFloatAsState(if (idle || cursor.scrollMode || videoKeys) 0f else 1f, label = "cursor")

    Box(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val scale = app.settings.cursorSize
        Canvas(Modifier.fillMaxSize().alpha(alpha)) {
            drawCursor(Offset(cursor.x, cursor.y), scale, cursor.pressed)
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
        } else if (app.browser.fullScreen || video.pageMode || now < video.statusUntil) {
            val status = video.status
            if (status != null && now < video.statusUntil) {
                VideoPill(status, Alignment.TopCenter, strong = true)
            } else if (video.pageMode && !app.browser.fullScreen) {
                // Video controls on a normal page: stays up while they're on.
                VideoPill("Video controls  ·  OK play / pause  ·  ◀ ▶ 10 s  ·  ▲ ▼ or Back: the cursor", Alignment.TopCenter, strong = false)
            } else if (!app.browser.fullScreen) {
                // Only a status was left to show.
            } else if (now < video.hintUntil) {
                VideoPill("OK play / pause  ·  ◀ ▶ 10 s  ·  ▲ ▼ cursor, for the player’s settings  ·  Back exits full screen", Alignment.TopCenter, strong = false)
            } else if (video.cursorMode && !idle) {
                VideoPill("Cursor · leave it for a few seconds and OK, ◀ ▶ control the video again", Alignment.BottomCenter, strong = false)
            }
        } else if (!idle && app.watching.offerShown(now) == null) {
            if (nearLeft) {
                EdgeHandle(Alignment.CenterStart, start = true)
                EdgeHint("Press ◀ again ${edgeHint(left)}", Alignment.BottomStart)
            }
            if (nearRight) {
                EdgeHandle(Alignment.CenterEnd, start = false)
                EdgeHint("Press ▶ again ${edgeHint(right)}", Alignment.BottomEnd)
            }
        }

        // Continue watching: the video started earlier than where it stopped last time.
        val offer = app.watching.offerShown(now)
        if (offer != null && !cursor.selecting) {
            VideoPill("Continue from ${clockText(offer.position)}?  ·  OK: yes  ·  Back: no", Alignment.BottomCenter, strong = true)
        }
    }
}

/** The cursor at [c], [scale] times its normal size (Settings → Cursor → Size). */
private fun DrawScope.drawCursor(c: Offset, scale: Float, pressed: Boolean) {
    val radius = (if (pressed) 13.dp else 10.dp).toPx() * scale
    val ringColor = if (pressed) C.Accent else Color.White
    drawCircle(Color.Black.copy(alpha = 0.55f), radius + 2.5f * scale, c, style = Stroke(width = 3f * scale))
    drawCircle(ringColor.copy(alpha = 0.35f), radius, c)
    drawCircle(ringColor, radius, c, style = Stroke(width = 1.5.dp.toPx() * scale))
    drawCircle(Color.White, 1.5.dp.toPx() * scale, c)
    if (pressed) drawCircle(C.Accent.copy(alpha = 0.22f), radius + 4.dp.toPx() * scale, c)
}

/** The cursor at a given size, for the setting that changes it. */
@Composable
fun CursorPreview(scale: Float) {
    Canvas(Modifier.size(56.dp)) { drawCursor(center, scale, pressed = false) }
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

/** A note over a full-screen video. */
@Composable
private fun BoxScope.VideoPill(text: String, alignment: Alignment, strong: Boolean) {
    Text(
        text,
        color = if (strong) Color.White else C.Text2,
        fontSize = if (strong) 13.sp else 11.sp,
        fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Medium,
        modifier = Modifier
            .align(alignment)
            .padding(24.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = 14.dp, vertical = 9.dp),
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
