package dev.erokhin.holt.web.ui.browser

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.state.Mode
import dev.erokhin.holt.web.ui.theme.C
import dev.erokhin.holt.web.ui.theme.HoltIcons
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The ring of modes around the cursor at ([cursorX], [cursorY]) (see input/ModeWheel). [open]:
 * OK was let go, an arrow picks. [chosen]: the mode an arrow picked, which grows and takes the
 * accent colour before it goes on. [video]: the page has a video (or Video does nothing). Near
 * an edge, or under the top bar ([top]), the ring moves to stay whole; the cursor
 * ([cursorScale], [pressed]) is drawn in its middle, or not at all if it moved.
 */
@Composable
internal fun ModeRing(
    cursorX: Float, cursorY: Float, top: Float,
    chosen: Mode?, open: Boolean, video: Boolean,
    cursorScale: Float, pressed: Boolean,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        RingContent(cursorX, cursorY, top, chosen, open, video, cursorScale, pressed)
    }
}

@Composable
private fun BoxWithConstraintsScope.RingContent(
    cursorX: Float, cursorY: Float, top: Float,
    chosen: Mode?, open: Boolean, video: Boolean,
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
        animateFloatAsState(if (mode == chosen) 1f else 0f, tween(RING_GROW_MS), label = "ring_${mode.name}").value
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
    // What the next button does; nothing once a mode is on its way.
    val hintText: Int? = when {
        chosen != null -> null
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

/** How much the chosen quarter grows, in dp: inwards and outwards. */
private const val RING_GROW_IN = 4f
private const val RING_GROW_OUT = 14f

/** Room kept round the ring on screen, and under it for the hint, in dp. */
private const val RING_MARGIN = 8f
private const val RING_HINT_ROOM = 48f

/** How long growing takes, ms: done before a chosen mode goes on (RingKeys.CHOSEN_MS). */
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
 * it's chosen (bigger, and in the accent's text colour over the accent).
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
