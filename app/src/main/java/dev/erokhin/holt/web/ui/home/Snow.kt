package dev.erokhin.holt.web.ui.home

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private val SnowWhite = Color(0xFFF4F6FF)
private val SnowShade = Color(0xFFCCD5EE)
private val SnowShadow = Color(0x40000000)

/** Milliseconds since the snow started; every flake's position is computed from it. */
@Composable
private fun snowClock(): () -> Long {
    val time = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (isActive) withFrameMillis { time.longValue = it - start }
    }
    // Read only while drawing, so each frame redraws without recomposing.
    return { time.longValue }
}

private class Flake(val x: Float, val y: Float, val radius: Float, val speed: Float, val sway: Float, val phase: Float, val alpha: Float)

/**
 * Snow falling over the whole home screen, and the snowman at the bottom that the lumps falling
 * off the cards roll into (see [SnowYard]). Drawn on top, doesn't take input.
 * Flake positions are pure functions of time: no state per flake to update each frame.
 */
@Composable
fun Snowfall(modifier: Modifier = Modifier, count: Int = 80) {
    val flakes = remember {
        val r = Random(7)
        List(count) {
            Flake(
                x = r.nextFloat(),
                y = r.nextFloat(),
                radius = 0.8f + r.nextFloat() * r.nextFloat() * 2.4f,
                speed = 0.035f + r.nextFloat() * 0.05f, // screen heights per second
                sway = 6f + r.nextFloat() * 14f,
                phase = r.nextFloat() * 2f * PI.toFloat(),
                alpha = 0.35f + r.nextFloat() * 0.55f,
            )
        }
    }
    val now = snowClock()
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Lumps that reached the ground go into the snowman.
    LaunchedEffect(Unit) {
        while (isActive) withFrameMillis { SnowYard.step() }
    }
    // Its own layer: redrawn every frame without redrawing the home screen under it.
    Canvas(modifier.fillMaxSize().graphicsLayer().onGloballyPositioned { origin = it.positionInRoot() }) {
        val t = now() / 1000f
        val dp = density
        flakes.forEach { f ->
            // Bigger flakes are closer: they fall a little faster.
            val fall = f.speed * (0.7f + f.radius / 3f)
            val y = ((f.y + t * fall) % 1.1f - 0.05f) * size.height
            val x = f.x * size.width + sin(t * 0.8f + f.phase) * f.sway * dp
            drawCircle(SnowWhite.copy(alpha = f.alpha), radius = f.radius * dp, center = Offset(x, y))
        }
        drawYard(origin)
    }
}

/**
 * The bottom of the home screen, where lumps breaking off full drifts land and build a snowman:
 * the bottom ball, the middle, the head, then the face, scarf and arms, and last the hat.
 * Lives as long as the app, so the snowman keeps growing over visits to the home screen.
 */
private object SnowYard {

    /** Snow it takes to finish the snowman; one lump is about 1. */
    const val NEEDED = 20f

    /**
     * A lump on its way: from where (root px), how big, when. It drops straight down to the bottom
     * edge, then rolls along it into the mound (see [fallMs] and [rollMs]).
     */
    class Lump(val from: Offset, val size: Float, val start: Long)

    val lumps = mutableStateListOf<Lump>()

    /** Snow collected so far. [shown] follows it, so the balls swell instead of jumping. */
    private var snow = 0f
    var shown by mutableFloatStateOf(0f)
        private set

    /** Where the snowman stands, as a part of the screen width: on the right, clear of the key hints. */
    val x = 0.76f + Random.nextFloat() * 0.14f

    // The yard as last drawn, in root px: the bottom edge, the snowman's spot, the mound's half-width, the size unit.
    // Plain fields, set while drawing; they don't need to trigger anything.
    var ground = 0f
    var spot = 0f
    var moundHalf = 0f
    var unit = 0f

    fun send(from: Offset, size: Float) {
        lumps += Lump(from, size, SystemClock.uptimeMillis())
    }

    fun radius(l: Lump) = unit * 1.5f * l.size

    /** How long the drop takes: longer from higher up, like a real fall. */
    fun fallMs(l: Lump) = (650f + 750f * ((ground - l.from.y) / ground).coerceIn(0f, 1f)).toLong()

    /** Where the roll ends: the near edge of the mound. */
    fun rollTo(l: Lump) = if (l.from.x < spot) spot - moundHalf * 0.6f else spot + moundHalf * 0.6f

    /** How long the roll takes, about 260 dp a second and slowing down. */
    fun rollMs(l: Lump) = (kotlin.math.abs(rollTo(l) - l.from.x) / (unit * 130f) * 1000f).toLong().coerceIn(250L, 3500L)

    /** Once a frame while the home screen is shown. */
    fun step() {
        if (ground <= 0f) return // not drawn yet: the timings aren't known
        if (lumps.isEmpty() && shown >= snow) return // nothing on its way, nothing to swell
        val now = SystemClock.uptimeMillis()
        val landed = lumps.filter { now - it.start >= fallMs(it) + rollMs(it) }
        if (landed.isNotEmpty()) {
            lumps.removeAll(landed)
            // Past the finished snowman, the extra only makes the mound under it bigger (up to a point).
            snow = (snow + landed.sumOf { it.size.toDouble() }.toFloat()).coerceAtMost(NEEDED * 1.6f)
        }
        if (shown < snow) shown = (shown + max(0.015f, (snow - shown) * 0.06f)).coerceAtMost(snow)
    }
}

/** The landing spot, the mound, the snowman as far as it's built, and the lumps on their way to it. */
private fun DrawScope.drawYard(origin: Offset) {
    val s = density * 2f // size unit of the snowman
    val ground = size.height
    val baseX = SnowYard.x * size.width
    val p = SnowYard.shown / SnowYard.NEEDED

    // The mound it stands in: there from the start as a hint of where the snow goes, grows with it.
    val m = (p / 1.6f).coerceIn(0f, 1f)
    val mw = s * (9f + 9f * m)
    val mh = s * (1.6f + 2.4f * m)
    SnowYard.ground = origin.y + ground
    SnowYard.spot = origin.x + baseX
    SnowYard.moundHalf = mw
    SnowYard.unit = s
    drawOval(
        Brush.verticalGradient(listOf(Color.White, SnowWhite, SnowShade), startY = ground - mh, endY = ground),
        topLeft = Offset(baseX - mw, ground - mh),
        size = Size(mw * 2f, mh * 2f),
    )

    fun part(from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)
    drawSnowman(
        base = Offset(baseX, ground - mh * 0.55f),
        s = s,
        bottom = 6f * part(0f, 0.45f),
        middle = 4.4f * part(0.45f, 0.72f),
        head = 3.4f * part(0.72f, 0.9f),
        face = p >= 0.93f,
        dressed = p >= 0.97f,
        hat = p >= 1f,
    )

    val now = SystemClock.uptimeMillis()
    SnowYard.lumps.forEach { l ->
        val r = SnowYard.radius(l)
        val fromX = (l.from.x - origin.x).coerceIn(r, size.width - r)
        val fromY = l.from.y - origin.y
        val floor = ground - r
        val fall = SnowYard.fallMs(l)
        val roll = SnowYard.rollMs(l)
        val e = (now - l.start).toFloat()
        val x: Float
        val y: Float
        if (e < fall) {
            // Straight down, faster and faster.
            val t = e / fall
            x = fromX
            y = fromY + (floor - fromY) * t * t
        } else {
            // Along the bottom to the mound: a little hop on landing, then rolling and slowing down.
            val t = ((e - fall) / roll).coerceIn(0f, 1f)
            val toX = SnowYard.rollTo(l) - origin.x
            x = fromX + (toX - fromX) * (1f - (1f - t) * (1f - t))
            val hop = (t / 0.2f).coerceAtMost(1f)
            y = floor - if (hop < 1f) sin(hop * PI.toFloat()) * r * 0.9f else 0f
        }
        drawCircle(SnowShade, r, Offset(x, y + r * 0.25f))
        drawCircle(SnowWhite, r * 0.9f, Offset(x - r * 0.08f, y))
        // A darker patch turning with the roll, so it reads as a ball rolling, not sliding.
        val turn = (x - fromX) / r
        drawCircle(SnowShade, r * 0.28f, Offset(x + kotlin.math.cos(turn) * r * 0.5f, y + sin(turn) * r * 0.5f))
    }
}

private class Clump(val x: Float, val size: Float, val vx: Float, val vy: Float)

/**
 * A snow cap that slowly piles up on the top edge of a card. When the card gets focus it wobbles
 * and the snow falls off in clumps; a few seconds after focus leaves, it starts piling up again.
 * Lumps from a full cap and from shaking it off fall to the bottom of the screen, into the snowman.
 * Put it first in the card's modifier chain (outside any clip) so the snow can stick out.
 */
fun Modifier.snowCap(
    enabled: Boolean,
    corner: Dp = 12.dp,
    fullAfterMs: Long = 45_000L,
): Modifier =
    if (!enabled) this else composed {
        val seed = remember { Random.nextInt() }
        val random = remember { Random(seed) }
        val drift = remember { Drift(seed) }
        // The home screen opens with a light layer that grows from there.
        var depth by remember { mutableFloatStateOf(0.08f + random.nextFloat() * 0.17f) }
        var focused by remember { mutableStateOf(false) }
        var shaken by remember { mutableStateOf(false) }
        val shake = remember { Animatable(1f) }
        var clumps by remember { mutableStateOf<List<Clump>>(emptyList()) }
        var fallenDepth by remember { mutableFloatStateOf(0f) }
        // The card's top-left corner in the root and its width, for sending lumps down from it.
        val where = remember { FloatArray(3) }
        val edge = with(LocalDensity.current) { 4.dp.toPx() }
        // The fall runs here, not in the focus effect: moving on mid-shake must not freeze it.
        val scope = rememberCoroutineScope()

        fun sendLump(x: Float, size: Float) =
            SnowYard.send(Offset(where[0] + x * where[2], where[1] + edge), size)

        // Piles up while the card isn't selected (after a pause if it was just shaken off).
        LaunchedEffect(focused) {
            if (focused) return@LaunchedEffect
            if (shaken) delay(4_000)
            while (isActive) {
                if (depth < 1f) {
                    // Small steps twice a second: smooth enough for snow, cheap for a TV.
                    delay(500)
                    depth = (depth + 500f / fullAfterMs).coerceAtMost(1f)
                    continue
                }
                // Full: now and then a lump breaks off the front and falls to the snowman.
                delay(5_000L + random.nextLong(6_000L))
                sendLump(0.12f + random.nextFloat() * 0.76f, 0.8f + random.nextFloat() * 0.5f)
                depth = 0.85f
            }
        }

        // Selected: shake off whatever is there, however little.
        LaunchedEffect(focused) {
            if (!focused) return@LaunchedEffect
            shaken = true
            if (depth < 0.03f) {
                depth = 0f
                return@LaunchedEffect
            }
            fallenDepth = depth
            clumps = List((6 + depth * 16).toInt()) {
                Clump(
                    x = 0.06f + random.nextFloat() * 0.88f,
                    size = 0.6f + random.nextFloat() * 0.8f,
                    vx = (random.nextFloat() - 0.5f) * 2f,
                    vy = -0.1f - random.nextFloat() * 0.25f,
                )
            }
            // The bigger part of it goes down to the snowman.
            repeat(if (depth > 0.6f) 2 else if (depth > 0.25f) 1 else 0) {
                sendLump(0.15f + random.nextFloat() * 0.7f, 0.7f + depth * 0.5f)
            }
            depth = 0f
            scope.launch {
                shake.snapTo(0f)
                shake.animateTo(1f, tween(1000, easing = LinearEasing))
                clumps = emptyList()
            }
        }

        val maxDepth = 14.dp
        this
            .onGloballyPositioned {
                val p = it.positionInRoot()
                where[0] = p.x
                where[1] = p.y
                where[2] = it.size.width.toFloat()
            }
            .onFocusChanged { focused = it.hasFocus || it.isFocused }
            .graphicsLayer {
                // A quick wobble at the start of the shake.
                val p = (shake.value / 0.35f).coerceAtMost(1f)
                rotationZ = if (p < 1f) sin(p * 3f * PI.toFloat()) * 2.2f * (1f - p) else 0f
            }
            .drawWithContent {
                drawContent()
                if (depth > 0.01f) drawCap(drift, depth, maxDepth.toPx(), corner.toPx())
                if (clumps.isNotEmpty()) drawClumps(clumps, shake.value, fallenDepth * maxDepth.toPx())
            }
    }

/**
 * The outline of one card's drift: a smooth, gently wavy top that thins out towards the corners,
 * and an underside that hangs a little over the front of the card with a couple of soft drips.
 * Fixed per card ([seed]), so it grows in place instead of changing shape.
 */
private class Drift(seed: Int) {
    private val r = Random(seed)
    private val f1 = 1.1f + r.nextFloat() * 1.0f
    private val f2 = 2.4f + r.nextFloat() * 1.6f
    private val f3 = 3.0f + r.nextFloat() * 2.0f
    private val p1 = r.nextFloat() * TWO_PI
    private val p2 = r.nextFloat() * TWO_PI
    private val p3 = r.nextFloat() * TWO_PI
    private val drips = List(2) { 0.2f + r.nextFloat() * 0.6f }

    /** Height above the card's edge at [u] (0..1 along the edge), as a part of the full pile. */
    fun top(u: Float): Float {
        val taper = arch(u).pow(0.45f)
        val wave = 0.8f + 0.12f * sin(TWO_PI * f1 * u + p1) + 0.08f * sin(TWO_PI * f2 * u + p2)
        return taper * wave
    }

    /** How far the snow hangs down over the front of the card at [u], as a part of the full pile. */
    fun hang(u: Float): Float {
        val taper = arch(u).pow(0.9f)
        var h = 0.16f + 0.06f * sin(TWO_PI * f3 * u + p3)
        drips.forEach { d ->
            val k = (u - d) / 0.035f
            h += 0.22f * exp(-k * k)
        }
        return taper * h
    }

    private companion object {
        const val TWO_PI = (2 * PI).toFloat()

        /** 0 at both ends, 1 in the middle. Never negative: sin(π) in floats is a hair below 0, and pow() of that is NaN. */
        fun arch(u: Float) = sin(PI.toFloat() * u.coerceIn(0f, 1f)).coerceAtLeast(0f)
    }
}

/** Where the snow starts and ends along the top edge: inside the rounded corners. */
private fun edgeSpan(width: Float, corner: Float) = corner * 0.3f to width - corner * 0.3f

/**
 * One continuous drift along the top edge, shaded from white on top to blue-grey underneath, with
 * a soft shadow on the card. A thin layer is a light dusting; a full one, a rounded wavy drift.
 * [depth] is 0..1, [height] the full pile in px.
 */
private fun DrawScope.drawCap(drift: Drift, depth: Float, height: Float, corner: Float) {
    val (left, right) = edgeSpan(size.width, corner)
    val span = right - left
    val up = height * depth
    // The overhang grows slower than the pile: a thin layer barely covers the edge.
    val down = height * depth * depth
    val steps = 64
    val path = Path()
    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val x = left + span * u
        val y = -up * drift.top(u)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    for (i in steps downTo 0) {
        val u = i / steps.toFloat()
        path.lineTo(left + span * u, down * drift.hang(u))
    }
    path.close()
    translate(top = 1.5f + height * 0.1f * depth) { drawPath(path, SnowShadow) }
    drawPath(
        path,
        Brush.verticalGradient(
            0f to Color.White,
            0.55f to SnowWhite,
            1f to SnowShade,
            startY = -up,
            endY = down * 0.3f,
        ),
    )
}

/**
 * A snowman standing at [base] (bottom centre); [s] is the size unit in px. Ball radii are in
 * units (full: 6, 4.4, 3.4); a ball of 0 isn't there yet. The rest is drawn only when asked for.
 */
private fun DrawScope.drawSnowman(
    base: Offset,
    s: Float,
    bottom: Float,
    middle: Float,
    head: Float,
    face: Boolean,
    dressed: Boolean,
    hat: Boolean,
) {
    if (bottom <= 0f) return
    fun at(x: Float, y: Float) = Offset(base.x + x * s, base.y + y * s)
    fun ball(cy: Float, radius: Float) {
        val c = at(0f, cy)
        val r = radius * s
        drawCircle(
            Brush.radialGradient(
                0f to Color.White, 0.6f to SnowWhite, 1f to SnowShade,
                center = Offset(c.x - r * 0.35f, c.y - r * 0.35f),
                radius = r * 1.5f,
            ),
            r, c,
        )
    }
    val dark = Color(0xFF2A2A33)
    val wood = Color(0xFF6B4A32)
    val red = Color(0xFFE0313B)
    val redDark = Color(0xFFB0202A)

    // Each ball rests on the one below, sunk into it a little.
    val bottomY = -bottom * 0.92f
    val middleY = bottomY - bottom * 0.85f - middle * 0.85f
    val headY = middleY - middle * 0.85f - head * 0.85f

    // Stick arms, behind the body: raised a little, each with a twig.
    if (dressed) {
        val arm = 0.55f * s
        drawLine(wood, at(-3.2f, middleY), at(-9.2f, middleY - 3.4f), arm, StrokeCap.Round)
        drawLine(wood, at(-7.4f, middleY - 2.4f), at(-8.2f, middleY - 5.2f), arm * 0.8f, StrokeCap.Round)
        drawLine(wood, at(3.2f, middleY), at(9.0f, middleY - 2.2f), arm, StrokeCap.Round)
        drawLine(wood, at(7.4f, middleY - 1.6f), at(8.6f, middleY - 4.2f), arm * 0.8f, StrokeCap.Round)
    }

    ball(bottomY, bottom)
    if (middle > 0f) ball(middleY, middle)
    if (head > 0f) ball(headY, head)

    if (dressed) {
        // Coal buttons.
        drawCircle(dark, 0.55f * s, at(0f, middleY - 1.2f))
        drawCircle(dark, 0.55f * s, at(0f, middleY + 1.4f))
        drawCircle(dark, 0.6f * s, at(0f, bottomY - 2.2f))
        // Scarf round the neck, its end hanging down one side.
        val neck = middleY - middle * 0.85f
        drawRoundRect(red, topLeft = at(-3.6f, neck - 0.7f), size = Size(7.2f * s, 1.7f * s), cornerRadius = CornerRadius(0.85f * s))
        drawRoundRect(redDark, topLeft = at(1.3f, neck - 0.1f), size = Size(1.7f * s, 4.6f * s), cornerRadius = CornerRadius(0.7f * s))
    }

    if (face) {
        // Coal eyes, a smile of little dots, a carrot nose pointing to the side.
        drawCircle(dark, 0.5f * s, at(-1.2f, headY - 1f))
        drawCircle(dark, 0.5f * s, at(1.2f, headY - 1f))
        listOf(-1.4f to 1.2f, -0.5f to 1.7f, 0.5f to 1.7f, 1.4f to 1.2f).forEach { (x, y) ->
            drawCircle(dark, 0.28f * s, at(x, headY + y))
        }
        val nose = Path().apply {
            val top = at(0f, headY - 0.3f)
            val tip = at(4.6f, headY + 0.6f)
            val low = at(0f, headY + 0.9f)
            moveTo(top.x, top.y)
            lineTo(tip.x, tip.y)
            lineTo(low.x, low.y)
            close()
        }
        drawPath(nose, Color(0xFFF28C28))
    }

    if (hat) {
        // Top hat on the head: brim, crown, a red band.
        val hatBase = headY - head * 0.76f
        drawRoundRect(dark, topLeft = at(-3.8f, hatBase - 0.9f), size = Size(7.6f * s, 1.1f * s), cornerRadius = CornerRadius(0.5f * s))
        drawRect(dark, topLeft = at(-2.5f, hatBase - 5.2f), size = Size(5f * s, 4.5f * s))
        drawRect(red, topLeft = at(-2.5f, hatBase - 1.9f), size = Size(5f * s, 0.9f * s))
    }
}

/** Clumps flying off: up and out first, then gravity; fading as they go. */
private fun DrawScope.drawClumps(clumps: List<Clump>, progress: Float, depth: Float) {
    val t = progress
    // Short fall: the clumps slide down the face of the card and melt away before its bottom.
    val g = size.height * 1.2f
    clumps.forEach { c ->
        val x = c.x * size.width + c.vx * size.width * 0.18f * t
        val y = -depth * 0.4f + c.vy * size.height * 0.5f * t + g * t * t * 0.5f
        val rad = (2.4f + depth * 0.4f) * c.size * (1f - t * 0.4f)
        val a = (1f - t).coerceIn(0f, 1f)
        drawCircle(SnowShade, rad, Offset(x, y + rad * 0.25f), alpha = a)
        drawCircle(SnowWhite, rad * 0.92f, Offset(x - rad * 0.08f, y), alpha = a)
    }
}

/** A Christmas hat, drawn to fit [size]; meant to sit tilted on the logo's corner. */
@Composable
fun ChristmasHat(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val red = Color(0xFFE0313B)
        val shadow = Color(0xFFB0202A)
        // Body: a soft cone flopping to the right.
        val body = Path().apply {
            moveTo(w * 0.08f, h * 0.78f)
            cubicTo(w * 0.18f, h * 0.35f, w * 0.45f, h * 0.05f, w * 0.78f, h * 0.12f)
            cubicTo(w * 0.9f, h * 0.16f, w * 0.92f, h * 0.32f, w * 0.86f, h * 0.42f)
            cubicTo(w * 0.8f, h * 0.36f, w * 0.68f, h * 0.36f, w * 0.66f, h * 0.48f)
            lineTo(w * 0.9f, h * 0.78f)
            close()
        }
        drawPath(body, red)
        val fold = Path().apply {
            moveTo(w * 0.55f, h * 0.78f)
            cubicTo(w * 0.6f, h * 0.55f, w * 0.64f, h * 0.45f, w * 0.66f, h * 0.48f)
            lineTo(w * 0.9f, h * 0.78f)
            close()
        }
        drawPath(fold, shadow)
        // Fur band.
        drawRoundRect(
            SnowWhite,
            topLeft = Offset(0f, h * 0.7f),
            size = Size(w * 0.98f, h * 0.26f),
            cornerRadius = CornerRadius(h * 0.13f),
        )
        // Pompom.
        drawCircle(SnowWhite, radius = w * 0.13f, center = Offset(w * 0.86f, h * 0.46f))
    }
}
