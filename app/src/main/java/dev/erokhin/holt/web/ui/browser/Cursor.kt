package dev.erokhin.holt.web.ui.browser

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import dev.erokhin.holt.web.state.Mode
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
                cursor.x, cursor.y, cursor.pageRect.top, cursor.wheel.focused, cursor.wheel.open,
                cursor.wheel.chosen != null, video = app.engine.current.hasVideo,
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
private fun DrawScope.drawCursor(c: Offset, scale: Float, pressed: Boolean) {
    val radius = (if (pressed) 13.dp else 10.dp).toPx() * scale
    val ringColor = if (pressed) C.Accent else Color.White
    drawCircle(Color.Black.copy(alpha = 0.55f), radius + 2.5f * scale, c, style = Stroke(width = 3f * scale))
    drawCircle(ringColor.copy(alpha = 0.35f), radius, c)
    drawCircle(ringColor, radius, c, style = Stroke(width = 1.5.dp.toPx() * scale))
    drawCircle(Color.White, 1.5.dp.toPx() * scale, c)
    if (pressed) drawCircle(C.Accent.copy(alpha = 0.22f), radius + 4.dp.toPx() * scale, c)
}

/**
 * Holding OK: the modes around the cursor at ([cursorX], [cursorY]) (see input/ModeWheel). An
 * arrow points at one, [focused], which grows and takes the accent colour. [open]: OK was let go,
 * the ring stays. [chosen]: a mode is about to go on. [video]: the page has a video (or Video
 * does nothing). Near an edge, or under the top bar ([top]), the ring moves to stay whole; the
 * cursor ([cursorScale], [pressed]) is drawn in its middle, or not at all if it moved.
 */
@Composable
private fun ModeRing(
    cursorX: Float, cursorY: Float, top: Float,
    focused: Mode?, open: Boolean, chosen: Boolean, video: Boolean,
    cursorScale: Float, pressed: Boolean,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        RingContent(cursorX, cursorY, top, focused, open, chosen, video, cursorScale, pressed)
    }
}

@Composable
private fun BoxWithConstraintsScope.RingContent(
    cursorX: Float, cursorY: Float, top: Float,
    focused: Mode?, open: Boolean, chosen: Boolean, video: Boolean,
    cursorScale: Float, pressed: Boolean,
) {
    val density = LocalDensity.current
    val px = { dp: Float -> with(density) { dp.dp.toPx() } }
    // Whole on screen, with the hint under it.
    val reach = px(RING_OUTER + RING_GROW_OUT + RING_MARGIN)
    val below = px(RING_OUTER + RING_GROW_OUT + RING_HINT_ROOM)
    val width = constraints.maxWidth.toFloat()
    val height = constraints.maxHeight.toFloat()
    val x = cursorX.coerceIn(reach, (width - reach).coerceAtLeast(reach))
    val y = cursorY.coerceIn(top + reach, (height - below).coerceAtLeast(top + reach))

    val fill = ringFill()
    // ▲ ▶ ▼ ◀: the angle each mode's quarter is centred on (0 = right, 90 = down).
    val quarters = listOf(Mode.SCROLL to -90f, Mode.VIDEO to 0f, Mode.SELECT to 90f, Mode.ZOOM to 180f)
    // 0..1 per quarter: how far it has grown.
    val grow = quarters.map { (mode, _) ->
        animateFloatAsState(if (mode == focused) 1f else 0f, tween(RING_GROW_MS), label = "ring_${mode.name}").value
    }
    // One layer, so the round corners (a stroke over the fill) don't show through each other.
    Canvas(Modifier.fillMaxSize().graphicsLayer(alpha = RING_ALPHA)) {
        val corner = px(RING_CORNER)
        drawCircle(fill, px(RING_DISC), Offset(x, y))
        // Each a quarter of a ring with an even gap to the next one. Drawn a corner smaller all
        // round and stroked a corner wide with round joins: rounded corners.
        quarters.forEachIndexed { i, (_, deg) ->
            val inner = px(RING_INNER - RING_GROW_IN * grow[i])
            val outer = px(RING_OUTER + RING_GROW_OUT * grow[i])
            val s = ringSector(x, y, inner + corner, outer - corner, deg, px(RING_GAP) + 2f * corner)
            val colour = lerp(fill, C.Accent, grow[i])
            drawPath(s, colour)
            drawPath(s, colour, style = Stroke(width = 2f * corner, join = StrokeJoin.Round))
        }
    }
    if (x == cursorX && y == cursorY) {
        Canvas(Modifier.fillMaxSize()) { drawCursor(Offset(x, y), cursorScale, pressed) }
    }
    val items = mapOf(
        Mode.SCROLL to (stringResource(R.string.wheel_scroll) to HoltIcons.Scroll),
        Mode.VIDEO to (stringResource(R.string.wheel_video) to Icons.Filled.PlayArrow),
        Mode.SELECT to (stringResource(R.string.wheel_select) to HoltIcons.TextCursor),
        Mode.ZOOM to (stringResource(R.string.wheel_zoom) to HoltIcons.ZoomIn),
    )
    quarters.forEachIndexed { i, (mode, deg) ->
        // In the middle of the quarter, moving out with it as it grows.
        val r = px((RING_INNER + RING_OUTER) / 2f + (RING_GROW_OUT - RING_GROW_IN) / 2f * grow[i])
        val a = Math.toRadians(deg.toDouble())
        val (name, icon) = items.getValue(mode)
        RingItem(
            name, icon, x + r * cos(a).toFloat(), y + r * sin(a).toFloat(),
            enabled = mode != Mode.VIDEO || video, focus = grow[i],
        )
    }
    // What the next button does.
    val hintText: Int? = when {
        chosen -> null
        focused != null -> R.string.wheel_turn_on
        open -> R.string.wheel_right_click
        else -> R.string.wheel_release
    }
    if (hintText != null) {
        RingHint(stringResource(hintText), x, y + px(RING_OUTER + RING_GROW_OUT + 16f))
    }
}

/** The ring's colour: white on a light theme, dark grey on a dark one (drawn at [RING_ALPHA]). */
private fun ringFill(): Color = if (C.flavor.isLight) Color.White else C.Surface

/**
 * A quarter of a ring between radii [inner] and [outer] around ([cx], [cy]), centred on
 * [centreDeg] (0 = right, 90 = down). Its sides keep [gap] / 2 away from the diagonals, so the
 * gap between two quarters is as wide all along.
 */
private fun ringSector(cx: Float, cy: Float, inner: Float, outer: Float, centreDeg: Float, gap: Float): Path {
    fun inset(r: Float) = Math.toDegrees(asin((gap / 2f / r).toDouble())).toFloat()
    val outerStart = centreDeg - 45f + inset(outer)
    val outerSweep = 90f - 2f * inset(outer)
    val innerEnd = centreDeg + 45f - inset(inner)
    val innerSweep = 90f - 2f * inset(inner)
    return Path().apply {
        arcTo(Rect(cx - outer, cy - outer, cx + outer, cy + outer), outerStart, outerSweep, forceMoveTo = true)
        arcTo(Rect(cx - inner, cy - inner, cx + inner, cy + inner), innerEnd, -innerSweep, forceMoveTo = false)
        close()
    }
}

/** The ring's sizes, in dp: the disc under the cursor, the quarters around it, the gaps. */
private const val RING_DISC = 44f
private const val RING_INNER = 54f
private const val RING_OUTER = 106f
private const val RING_GAP = 10f
private const val RING_CORNER = 10f

/** How much the quarter pointed at grows, in dp: inwards and outwards. */
private const val RING_GROW_IN = 4f
private const val RING_GROW_OUT = 14f

/** Room kept round the ring on screen, and under it for the hint, in dp. */
private const val RING_MARGIN = 8f
private const val RING_HINT_ROOM = 48f

/** How long growing takes, ms: done before a chosen mode goes on (CursorController.CHOSEN_MS). */
private const val RING_GROW_MS = 180

/** Nearly opaque: the page only just shows through. */
private const val RING_ALPHA = 0.94f

/** Places what it's on with its middle at ([cx], [cy]) in screen pixels, kept on screen. */
private fun Modifier.centredAt(cx: Float, cy: Float) = layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val px = (cx - p.width / 2f).roundToInt().coerceIn(0, (constraints.maxWidth - p.width).coerceAtLeast(0))
    val py = (cy - p.height / 2f).roundToInt().coerceIn(0, (constraints.maxHeight - p.height).coerceAtLeast(0))
    layout(constraints.maxWidth, constraints.maxHeight) { p.place(px, py) }
}

/**
 * One mode on the ring: its icon over its name, centred on ([cx], [cy]). [focus] 0..1: how far
 * it's pointed at (bigger, and in the accent's text colour over the accent).
 */
@Composable
private fun RingItem(name: String, icon: ImageVector, cx: Float, cy: Float, enabled: Boolean, focus: Float) {
    val colour = lerp(C.Text, C.OnAccent, focus).let { if (enabled) it else it.copy(alpha = 0.35f) }
    val scale = 1f + 0.12f * focus
    Column(
        Modifier.centredAt(cx, cy).widthIn(max = 84.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = colour, modifier = Modifier.size(22.dp * scale))
        Spacer(Modifier.height(2.dp))
        Text(
            name, color = colour, fontSize = 11.sp * scale, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, lineHeight = 13.sp * scale,
        )
    }
}

/** What the next button does, under the ring, on a backing like the ring's. */
@Composable
private fun RingHint(text: String, cx: Float, cy: Float) {
    Text(
        text, color = C.Text2, fontSize = 10.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier
            .centredAt(cx, cy)
            .clip(RoundedCornerShape(9.dp))
            .background(ringFill().copy(alpha = RING_ALPHA))
            .padding(horizontal = 11.dp, vertical = 6.dp),
    )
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
