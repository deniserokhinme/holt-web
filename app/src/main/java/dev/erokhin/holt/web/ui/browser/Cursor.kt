package dev.erokhin.holt.web.ui.browser

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.roundToInt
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
import android.content.res.Resources
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.i18n.label
import dev.erokhin.holt.web.i18n.locale
import dev.erokhin.holt.web.i18n.resources
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.clockText
import kotlinx.coroutines.delay

@Composable
fun CursorLayer(app: HoltApp) {
    val cursor = app.cursor
    val res = resources()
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
    val zoomMode = app.page.zoomMode && !cursor.selecting
    val alpha by animateFloatAsState(if (idle || cursor.scrollMode || videoKeys || zoomMode) 0f else 1f, label = "cursor")

    Box(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val scale = app.settings.cursorSize
        // The ring draws the cursor itself: in its middle, or not at all if it had to move.
        if (cursor.wheel.shown) {
            ModeRing(
                cursor.x, cursor.y, cursor.pageRect.top, cursor.wheel.chosen, cursor.wheel.open,
                video = app.engine.current.hasVideo,
                cursorScale = scale, pressed = cursor.pressed,
            )
        } else {
            Canvas(Modifier.fillMaxSize().alpha(alpha)) {
                drawCursor(Offset(cursor.x, cursor.y), scale, cursor.pressed)
            }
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
                stringResource(R.string.cursor_selecting),
                color = C.OnAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(20.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(C.Accent)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        } else if (zoomMode) {
            // Under the top bar, so the address stays readable.
            ZoomPill(app.page.pageZoom, top = with(density) { cursor.pageRect.top.toDp() })
        } else if (cursor.scrollMode) {
            // Only shown when scroll mode was turned on with an assigned button.
            Text(
                stringResource(R.string.cursor_scroll_mode),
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
                VideoPill(stringResource(R.string.cursor_video_page), Alignment.TopCenter, strong = false)
            } else if (!app.browser.fullScreen) {
                // Only a status was left to show.
            } else if (now < video.hintUntil) {
                VideoPill(stringResource(R.string.cursor_video_full), Alignment.TopCenter, strong = false)
            } else if (video.cursorMode && !idle) {
                VideoPill(stringResource(R.string.cursor_video_cursor), Alignment.BottomCenter, strong = false)
            }
        } else if (!idle && app.watching.offerShown(now) == null) {
            if (nearLeft) {
                EdgeHandle(Alignment.CenterStart, start = true)
                EdgeHint(stringResource(R.string.cursor_edge_left, edgeHint(left, res)), Alignment.BottomStart)
            }
            if (nearRight) {
                EdgeHandle(Alignment.CenterEnd, start = false)
                EdgeHint(stringResource(R.string.cursor_edge_right, edgeHint(right, res)), Alignment.BottomEnd)
            }
        }

        // Continue watching: the video started earlier than where it stopped last time.
        val offer = app.watching.offerShown(now)
        if (offer != null && !cursor.selecting) {
            VideoPill(stringResource(R.string.cursor_continue_from, clockText(offer.position)), Alignment.BottomCenter, strong = true)
        }
    }
}

/** The cursor at [c], [scale] times its normal size (Settings → Cursor → Size). */
internal fun DrawScope.drawCursor(c: Offset, scale: Float, pressed: Boolean) {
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

/** Zoom mode: + over "90 %" over − (▲ ▼), and what the buttons do. */
@Composable
private fun BoxScope.ZoomPill(zoom: Float, top: androidx.compose.ui.unit.Dp) {
    Column(
        Modifier
            .align(Alignment.TopCenter)
            .padding(top = top + 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(HoltIcons.ZoomIn, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(
            "${(zoom * 100).roundToInt()}%",
            color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(76.dp),
        )
        Icon(HoltIcons.ZoomOut, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.zoom_mode_hint), color = C.Text2, fontSize = 10.sp)
    }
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
private fun edgeHint(action: RemoteAction, res: Resources): String = when (action) {
    RemoteAction.MENU -> res.getString(R.string.cursor_edge_menu)
    RemoteAction.QUICK_HISTORY -> res.getString(R.string.cursor_edge_quick_history)
    RemoteAction.BACK -> res.getString(R.string.cursor_edge_back)
    RemoteAction.FORWARD -> res.getString(R.string.cursor_edge_forward)
    RemoteAction.TABS -> res.getString(R.string.cursor_edge_tabs)
    RemoteAction.TOP_BAR -> res.getString(R.string.cursor_edge_top_bar)
    RemoteAction.HOME -> res.getString(R.string.cursor_edge_home)
    else -> res.getString(R.string.cursor_edge_other, res.getString(action.label).lowercase(res.locale))
}
