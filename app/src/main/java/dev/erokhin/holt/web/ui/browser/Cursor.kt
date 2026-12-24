package dev.erokhin.holt.web.ui.browser

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.layout.layout
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import dev.erokhin.holt.web.state.VideoControls
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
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
        Canvas(Modifier.fillMaxSize().alpha(alpha)) {
            drawCursor(Offset(cursor.x, cursor.y), scale, cursor.pressed)
        }

        // Settings → Remote buttons → Screen edges: near an edge that does something, a handle
        // on that edge and a hint saying what pushing on does.
        val near = with(density) { 40.dp.toPx() }
        val left = app.keys.leftEdge
        val right = app.keys.rightEdge
        // Derived, so moving the cursor recomposes this only when it crosses into or out of an edge.
        val nearLeft by remember(left, near) {
            androidx.compose.runtime.derivedStateOf { left != null && cursor.x < cursor.pageRect.left + near }
        }
        val nearRight by remember(right, near) {
            androidx.compose.runtime.derivedStateOf { right != null && cursor.x > cursor.pageRect.right - near }
        }
        val offer = app.watching.offerShown(now)

        if (cursor.selecting) {
            Text(
                stringResource(R.string.cursor_selecting),
                color = C.OnAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(20.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(C.Accent)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        } else if (zoomMode) {
            // Under the top bar, so the address stays readable; what the buttons do at the bottom.
            ZoomPill(app.page.pageZoom, top = with(density) { cursor.pageRect.top.toDp() })
            VideoPill(stringResource(R.string.zoom_mode_hint), Alignment.BottomCenter, strong = true)
        } else if (cursor.scrollMode) {
            // Only shown when scroll mode was turned on with an assigned button.
            Text(
                stringResource(R.string.cursor_scroll_mode),
                color = C.Text2, fontSize = 12.sp,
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
                // With the video's length known, all in one place at the bottom (as on YouTube):
                // the times by a bar along the video.
                val bar = video.bar
                if (bar != null) SeekPanel(bar) else VideoPill(status, Alignment.TopCenter, strong = true)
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
        } else if (!idle && offer == null) {
            if (nearLeft && left != null) {
                EdgeHandle(Alignment.CenterStart, start = true)
                EdgeHint(stringResource(R.string.cursor_edge_left, edgeHint(left, res)), Alignment.BottomStart)
            }
            if (nearRight && right != null) {
                EdgeHandle(Alignment.CenterEnd, start = false)
                EdgeHint(stringResource(R.string.cursor_edge_right, edgeHint(right, res)), Alignment.BottomEnd)
            }
        }

        // Continue watching: the video started earlier than where it stopped last time.
        // In the video's panel once its length is known (unless the panel is up for a seek).
        if (offer != null && !cursor.selecting && !(video.bar != null && now < video.statusUntil)) {
            if (offer.duration > 0) OfferPanel(offer)
            else VideoPill(stringResource(R.string.cursor_continue_from, clockText(offer.position)), Alignment.BottomCenter, strong = true)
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
        fontSize = 12.sp,
        modifier = Modifier
            .align(alignment)
            .padding(20.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(C.Bg.copy(alpha = 0.9f))
            .padding(horizontal = 11.dp, vertical = 8.dp),
    )
}

/** Zoom mode: one strip, − "90%" +. */
@Composable
private fun BoxScope.ZoomPill(zoom: Float, top: androidx.compose.ui.unit.Dp) {
    Row(
        Modifier
            .align(Alignment.TopCenter)
            .padding(top = top + 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(HoltIcons.ZoomOut, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(
            "${(zoom * 100).roundToInt()}%",
            color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(64.dp),
        )
        Icon(HoltIcons.ZoomIn, null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/**
 * As YouTube's: where the video is on the left (❚❚ / ▶ once it's let go), its end on the right,
 * and a bar between, filled up to where it goes, with that time over the knob while seeking and
 * a tick where the seeking started. Over a gradient that darkens to the bottom.
 */
@Composable
private fun BoxScope.SeekPanel(bar: VideoControls.SeekBar) {
    // As YouTube's: the knob glides to each new time, as long as a step takes, so a held button
    // moves it on smoothly (like the cursor); its time changes by steps, at once.
    val time by animateFloatAsState(
        bar.time.toFloat(),
        tween(VideoControls.SEEK_EVERY_MS.toInt(), easing = LinearEasing),
        label = "seek",
    )
    SeekPanelBody(bar, time.toDouble(), over = if (bar.seeking) clockText(bar.time) else null, overAt = time.toDouble())
}

/**
 * Continue watching, in the same panel: the bar with the knob where the video started now and a
 * tick where it stopped last time, "Continue from 21:55?" over the tick, and what OK and Back do.
 */
@Composable
private fun BoxScope.OfferPanel(offer: dev.erokhin.holt.web.state.Watching.Offer) {
    val bar = VideoControls.SeekBar(offer.time, offer.position, offer.duration, seeking = false)
    SeekPanelBody(
        bar, offer.time,
        over = stringResource(R.string.cursor_continue_question, clockText(offer.position)), overAt = offer.position,
        hint = stringResource(R.string.cursor_continue_keys),
    )
}

/** [knob]: where the knob is drawn; [over]: a note over the bar at [overAt]; [hint]: under it. */
@Composable
private fun BoxScope.SeekPanelBody(
    bar: VideoControls.SeekBar,
    knob: Double,
    over: String?,
    overAt: Double,
    hint: String? = null,
) {
    val side = SEEK_SIDE
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.45f to Color.Black.copy(alpha = 0.45f),
                    1f to Color.Black.copy(alpha = 0.85f),
                ),
            )
            .padding(start = 48.dp, end = 48.dp, top = 120.dp, bottom = 40.dp),
    ) {
        // The note over the bar where it's about (kept within the bar's width).
        Row(Modifier.fillMaxWidth().height(28.dp)) {
            Spacer(Modifier.width(side))
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (over != null) {
                    val f = (overAt / bar.duration).coerceIn(0.0, 1.0).toFloat()
                    Text(
                        over, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        modifier = Modifier.layout { m, c ->
                            val p = m.measure(c.copy(minWidth = 0))
                            layout(c.maxWidth, p.height) {
                                p.place((f * c.maxWidth - p.width / 2f).roundToInt().coerceIn(0, maxOf(0, c.maxWidth - p.width)), 0)
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.width(side))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val state = when (bar.paused) { true -> "❚❚  "; false -> "▶  "; null -> "" }
            SeekTime(state + clockText(bar.at), TextAlign.Start)
            Box(Modifier.weight(1f)) { SeekBarLine(bar, knob) }
            SeekTime(clockText(bar.duration), TextAlign.End)
        }
        if (hint != null) {
            Text(
                hint, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp),
            )
        }
    }
}

/** Room for a time on each side of the bar ("❚❚  2:47:17"). */
private val SEEK_SIDE = 120.dp

@Composable
private fun SeekTime(text: String, align: TextAlign) {
    Text(
        text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
        textAlign = align, maxLines = 1, modifier = Modifier.width(SEEK_SIDE),
    )
}

@Composable
private fun SeekBarLine(bar: VideoControls.SeekBar, time: Double) {
    Canvas(Modifier.fillMaxWidth().height(20.dp)) {
        val y = size.height / 2
        val line = 4.dp.toPx()
        fun x(t: Double) = (t / bar.duration).coerceIn(0.0, 1.0).toFloat() * size.width
        val at = x(time)
        drawLine(Color.Black.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), line + 3.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width, y), line, StrokeCap.Round)
        drawLine(C.Accent, Offset(0f, y), Offset(at, y), line, StrokeCap.Round)
        if (!bar.from.isNaN()) {
            val from = x(bar.from)
            drawLine(Color.White, Offset(from, y - 7.dp.toPx()), Offset(from, y + 7.dp.toPx()), 2.dp.toPx())
        }
        // Where it stopped last time ("Continue from …?" up): the knob stops there on its way.
        if (!bar.mark.isNaN()) {
            val mark = x(bar.mark)
            drawLine(C.Accent, Offset(mark, y - 9.dp.toPx()), Offset(mark, y + 9.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
        }
        drawCircle(Color.Black.copy(alpha = 0.5f), 9.dp.toPx(), Offset(at, y))
        drawCircle(Color.White, 7.dp.toPx(), Offset(at, y))
    }
}

/** A note over a full-screen video. */
@Composable
private fun BoxScope.VideoPill(text: String, alignment: Alignment, strong: Boolean) {
    Text(
        text,
        color = if (strong) Color.White else C.Text2,
        fontSize = if (strong) 14.sp else 12.sp,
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
