package dev.erokhin.holt.web.state

import android.os.SystemClock
import android.view.Choreographer
import android.view.KeyEvent
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import dev.erokhin.holt.web.engine.BrowserEngine
import dev.erokhin.holt.web.util.Timing
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/**
 * The cursor on web pages, driven by the remote's arrows and OK.
 *
 * - A short press moves 8 px (to hit small links); holding accelerates across the screen in about a second.
 * - Quick taps in a row from a phone remote app (its D-pad and swipes send only instant taps, never
 *   a hold) take bigger and bigger steps, and the cursor glides between them. A real remote's
 *   quick presses stay small steps: that's aiming, holding is for speed.
 * - At the top and bottom edge the page scrolls; ▲ at the top of a page goes to the top bar.
 * - OK is a finger tap; holding OK is a long press, and a moment later, OK still held, the app's
 *   menu opens (links, copy, paste, modes; see state/PageTools).
 * - Temporary modes (scroll, select text, zoom, video; see state/Modes) take the keys they need
 *   first. Scroll mode and selecting also change what moving does here: the arrows scroll the page,
 *   or drag the selection.
 *
 * Keys come in as [Gesture]s, each with the device it came from: each device reads its presses
 * its own way ([Remote]: a phone app's long press is two taps, its quick taps in a row a streak,
 * a speed). What devices move by themselves between presses (a phone's streak, a controller's
 * sticks: the left one moves the cursor, the right one scrolls) the frame loop adds up ([Drift]).
 *
 * Coordinates are root-screen pixels; the page (GeckoView) occupies [pageRect]. What the cursor
 * does to the page under it (press, hover, wheel) is [PagePointer]'s job; tap streaks are
 * the devices' own ([Remote]).
 */
class CursorController(
    private val engine: BrowserEngine,
    /** The input devices (input/InputManager's): their streaks and sticks move the cursor between their presses. */
    private val sources: () -> Collection<CursorSource>,
    private val callbacks: Callbacks,
) {
    interface Callbacks {
        /** OK went down (a new press: an earlier long press is over). */
        fun onPress() {}

        /** OK went up (after [onPress]). */
        fun onRelease() {}

        /** OK has been held on the page (not in an add-on's popup) long enough to count as a long press. */
        fun onLongPress() {}

        /** The cursor is at the right edge and ▶ was pressed again. Returns true if that did something. */
        fun onRightEdgePush(): Boolean = false

        /** The cursor is at the left edge and ◀ was pressed again. Returns true if that did something. */
        fun onLeftEdgePush(): Boolean = false

        /** ▲ at the top of the page: go to the top bar. False if there's none (full screen). */
        fun onTopEdgePush(): Boolean = false

        /** Text selection: the cursor moved to (x, y) on screen. */
        fun onSelectionMove(x: Float, y: Float) {}

        /** Text selection with the cursor finished (OK pressed). */
        fun onSelectionDone() {}

        /** Text selection cancelled (Back). */
        fun onSelectionCancel() {}
    }

    var x by mutableFloatStateOf(0f)
        private set
    var y by mutableFloatStateOf(0f)
        private set
    var pressed by mutableStateOf(false)
        private set
    var scrollMode by mutableStateOf(false)
        private set

    /** Selecting text: the mouse button is held down and the cursor drags the selection. */
    var selecting by mutableStateOf(false)
        private set
    private var lastTopPress = 0L

    /** When ▲ went down at the top edge (0 = not), to tell a tap from a hold. */
    private var topTap = 0L

    /** Last activity, for hiding the cursor when idle. */
    var lastActivity by mutableLongStateOf(SystemClock.uptimeMillis())
        private set

    /** Speed multiplier from settings (0.3 … 3.0). */
    var speedFactor = 1f

    /** What the devices move by themselves this frame (reused). */
    private val drift = Drift()

    private val gliding: Boolean get() = sources().any { it.gliding }
    private val moving: Boolean get() = sources().any { it.moving }

    private var screen = Rect.Zero
    var pageRect = Rect.Zero
        private set

    private var dirX = 0
    private var dirY = 0
    private var holdStart = 0L

    private var lastFrameNanos = 0L
    private var running = false
    private var initialized = false

    fun setBounds(screen: Rect, page: Rect) {
        this.screen = screen
        this.pageRect = page
        if (!initialized && screen.width > 0f) {
            x = screen.center.x
            y = page.center.y
            initialized = true
        }
        clamp()
    }

    /** A press of [from]'s, as it reads it (see [Remote.translate]); the device keeps its own streaks and sticks. */
    fun onGesture(g: Gesture, from: CursorSource) {
        if (barHold) {
            // ▲ held from the page into the top bar: its repeats may still come here until the
            // bar takes the focus; they keep scrolling the page.
            if (g is Gesture.Arrow && g.dy < 0) {
                if (!g.down) barHold = false
                return
            }
            barHold = false
        }
        when (g) {
            is Gesture.Arrow -> onArrow(g, from)
            is Gesture.Ok -> onOk(g)
            is Gesture.Stick -> onStick(g, from)
        }
    }

    /** A controller's stick: the frame loop moves (or scrolls) at its speed until it's let go. */
    private fun onStick(g: Gesture.Stick, from: CursorSource) {
        from.stick(g)
        if (g.x != 0f || g.y != 0f) {
            touch()
            startLoop()
        }
    }

    private fun onArrow(g: Gesture.Arrow, from: CursorSource) {
        val down = g.down
        when {
            // ◀ / ▶ again at the screen's edge: Settings → Remote buttons → Screen edges.
            g.dx < 0 -> {
                if (edgePush(down, g.repeat, x <= screen.left + 1f, -1, from) && callbacks.onLeftEdgePush()) return
                direction(g, from)
            }
            g.dx > 0 -> {
                if (edgePush(down, g.repeat, x >= screen.right - 2f, 1, from) && callbacks.onRightEdgePush()) return
                direction(g, from)
            }
            g.dy < 0 -> {
                if (down && g.repeat == 0 && !scrollMode && !selecting && !inPopup && y <= pageRect.top + 2f) {
                    val now = SystemClock.uptimeMillis()
                    val atTop = engine.current.scrollY <= 0
                    // At the top of the page (or ▲ twice quickly) the top bar takes over.
                    if (atTop || now - lastTopPress < 600) {
                        lastTopPress = 0L
                        topTap = 0L
                        callbacks.onTopEdgePush()
                        return
                    }
                    lastTopPress = now
                    topTap = now
                }
                // A short tap at the top edge (phone remotes send nothing else) goes to the top bar
                // on release; holding ▲ there scrolls the page up instead.
                if (!down && topTap != 0L) {
                    val quick = SystemClock.uptimeMillis() - topTap < TOP_TAP_MS
                    topTap = 0L
                    if (quick && !scrollMode && !selecting && y <= pageRect.top + 2f) {
                        direction(false, 0, 0, -1, from)
                        lastTopPress = 0L
                        callbacks.onTopEdgePush()
                        return
                    }
                }
                direction(g, from)
            }
            else -> direction(g, from)
        }
    }

    private fun onOk(g: Gesture.Ok) {
        touch()
        // The finger on the page is let go first, whatever came up meanwhile (scroll mode
        // turned on by another button while OK was held): it mustn't stay down.
        if (!g.down && pressed) {
            release(g)
            return
        }
        // Scroll mode and text selection take OK themselves (see state/CursorModes); a key that
        // still gets here in one of them does nothing.
        if (scrollMode || selecting) return
        // OK goes down → finger down on the page; up → finger up. Holding OK is a
        // long press; the menu opens while it's held (like a right click, see state/PageTools).
        if (g.down) {
            if (g.repeat == 0) {
                pressed = true
                pointer.up() // a phone long press still being held
                callbacks.onPress()
                // In an add-on's popup a long press is the popup's own: no menu for the page.
                val onPage = !inPopup
                pointer.down(LONG_PRESS_MS) { if (onPage) callbacks.onLongPress() }
            }
        }
    }

    /** OK went up after going down on the page: the finger lets go (a phone's long press later). */
    private fun release(g: Gesture.Ok) {
        pressed = false
        if (!g.longTap) {
            pointer.up()
            callbacks.onRelease()
            return
        }
        holdFinger()
    }

    /**
     * OK was let go, but it's a long press (a phone app's two taps a second apart, see
     * [PhoneRemote]): the finger on the page stays down long enough to be a long press, then
     * lets go.
     */
    private fun holdFinger() {
        val press = pointer.currentPress
        engine.view.postDelayed({
            if (pointer.currentPress !== press) return@postDelayed
            pointer.up()
            // Only now is it let go: the page's answer meanwhile belongs to the long press.
            callbacks.onRelease()
        }, LONG_PRESS_MS + 250)
    }

    /** ▲ held in the top bar: the page scrolls up smoothly (a tap scrolls a step, see [barUp]). */
    private var barHold = false

    /**
     * The page glides up on a phone's tap streak while the top bar has the focus (see [barUp]),
     * the way the cursor glides on the page: the frame loop scrolls at the streak's speed.
     */
    private var barGlide = false

    /**
     * ▲ in the top bar: a tap scrolls the page up by [fraction] of it; holding scrolls on
     * smoothly, speeding up like the cursor does. A phone app sends only quick taps: those keep
     * the streak they started on the page and the page glides up, instead of jumping a big step
     * at every tap. [from]: its device; [event]: the key, for how long it was held.
     */
    fun barUp(from: CursorSource, event: KeyEvent, fraction: Float) {
        if (event.action != KeyEvent.ACTION_DOWN) {
            barHold = false
            from.release(0, -1, event.eventTime - event.downTime)
            return
        }
        if (event.repeatCount > 0) return // holding is handled by the frame loop
        val now = SystemClock.uptimeMillis()
        touch()
        if (from.tap(0, -1, now, speedFactor)) {
            barGlide = true
            startLoop()
            return
        }
        // A phone's first tap: a small step (its next taps glide on); a remote's: the page's step.
        if (from.phone) wheel(0f, -BAR_TAP_STEP) else scrollPage(-fraction)
        holdStart = now
        barHold = true
        startLoop()
    }

    /** Down from the top bar: the cursor appears just under the button that had the focus. */
    fun placeBelowBar(barX: Float) {
        barHold = false
        barGlide = false
        sources().forEach { it.stop() }
        dirX = 0
        dirY = 0
        x = barX
        y = pageRect.top + BELOW_BAR_DP * engine.view.resources.displayMetrics.density
        clamp()
        touch()
        pointer.hover()
    }

    /** Scroll mode on or off (see state/CursorModes): arrows scroll the page instead of moving the cursor. */
    fun switchScrollMode(on: Boolean) {
        if (scrollMode == on) return
        scrollMode = on
        sources().forEach { it.stopStreaks() }
        touch()
    }

    fun touch() {
        lastActivity = SystemClock.uptimeMillis()
    }

    private fun direction(g: Gesture.Arrow, from: CursorSource) = direction(g.down, g.repeat, g.dx, g.dy, from, g.heldMs)

    /** An arrow from [from] went down or up; [heldMs]: how long it was pressed (see [Remote.release]). */
    private fun direction(down: Boolean, repeat: Int, dx: Int, dy: Int, from: CursorSource, heldMs: Long = 0L) {
        touch()
        if (down) {
            if (repeat > 0) return // holding is handled by the frame loop
            if (dx != 0) dirX = dx
            if (dy != 0) dirY = dy
            val now = SystemClock.uptimeMillis()
            holdStart = now
            if (!from.tap(dx, dy, now, speedFactor)) {
                // A single press: an immediate small step, for precision (a phone's aiming taps
                // grow it a little, see TapStreak).
                val k = from.stepScale(dx, dy)
                if (scrollMode) wheel(dx * 120f * k, dy * 160f * k) else moveBy(dx * 8f * k, dy * 8f * k)
            }
            startLoop()
        } else {
            from.release(dx, dy, heldMs)
            if (dx != 0 && dirX == dx) dirX = 0
            if (dy != 0 && dirY == dy) dirY = 0
        }
    }

    private fun startLoop() {
        if (running) return
        running = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(frame)
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (barGlide && !gliding) barGlide = false
            if (dirX == 0 && dirY == 0 && !moving && !barHold) {
                running = false
                return
            }
            val dt = if (lastFrameNanos == 0L) 0f else min((frameTimeNanos - lastFrameNanos) / 1_000_000_000f, 0.05f)
            lastFrameNanos = frameTimeNanos
            val now = SystemClock.uptimeMillis()
            if (dt > 0f) {
                // What every device moves by itself: phones' streaks, controllers' sticks.
                drift.clear()
                for (r in sources()) r.advance(now, dt, speedFactor, drift)
                if (drift.x != 0f || drift.y != 0f) {
                    touch()
                    // In scroll mode, and up in the top bar, it scrolls the page.
                    if (scrollMode || barGlide) {
                        wheel(drift.x, drift.y * 1.2f)
                    } else {
                        moveBy(drift.x, drift.y)
                        if (drift.y != 0f) edgeScroll(abs(drift.y), sign(drift.y).toInt())
                    }
                }
                if (drift.scrollX != 0f || drift.scrollY != 0f) {
                    touch()
                    wheel(drift.scrollX, drift.scrollY * 1.2f)
                }
            }
            val held = now - holdStart
            if (barHold && held > BAR_HOLD_MS && dt > 0f) {
                val ramp = min(1f, (held - BAR_HOLD_MS) / 900f)
                val speed = (600f + 2400f * ramp * ramp) * speedFactor
                touch()
                wheel(0f, -speed * dt)
            }
            if (held > 160 && dt > 0f && (dirX != 0 || dirY != 0)) {
                // Acceleration: from 300 to 2400 px/s over ~0.9 s of holding.
                val ramp = min(1f, (held - 160) / 900f)
                val speed = (300f + 2100f * ramp * ramp) * speedFactor
                val step = speed * min(dt, 0.05f)
                touch()
                if (scrollMode) {
                    wheel(dirX * step, dirY * step * 1.2f)
                } else {
                    moveBy(dirX * step, dirY * step)
                    edgeScroll(step)
                }
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** The cursor pushes against the top or bottom of the page (or of an add-on popup): scroll it. */
    private fun edgeScroll(step: Float, dy: Int = dirY) {
        if (dy > 0 && y >= screen.bottom - 2f) wheel(0f, step * 1.2f)
        // Up against the top: into the top bar (where ▲ goes on scrolling the page); only
        // without one (full screen, selecting text) the page scrolls from here. A popup covers
        // the top bar, so there the popup scrolls.
        if (dy < 0 && y <= top() + 2f && (inPopup || !intoBar())) wheel(0f, -step * 1.2f)
    }

    /** An add-on popup is open: the cursor stays inside it. */
    private val inPopup: Boolean get() = popupTarget?.invoke() != null

    /** The highest the cursor goes: the top of the page, or of an open popup. */
    private fun top(): Float {
        val popup = popupArea?.invoke()
        return when {
            popup != null && popup.height > 0f -> popup.top
            pageRect.height > 0f -> pageRect.top
            else -> screen.top
        }
    }

    /**
     * A fresh ◀ / ▶ press with the cursor already at that edge of the screen. Not while a phone
     * swipe is still gliding the cursor there, nor while scrolling or selecting text.
     */
    private fun edgePush(down: Boolean, repeat: Int, atEdge: Boolean, dx: Int, from: CursorSource): Boolean =
        down && repeat == 0 && atEdge && !scrollMode && !selecting &&
            !from.streaking(dx, 0, SystemClock.uptimeMillis())

    /** The cursor ran into the top of the page: the top bar takes over, and a held ▲ scrolls on. */
    private fun intoBar(): Boolean {
        if (selecting || scrollMode || !callbacks.onTopEdgePush()) return false
        val holding = dirY < 0
        dirX = 0
        dirY = 0
        // A phone's swipe gliding up goes on gliding: the page scrolls on under the top bar. A
        // stick pushed up stops: it goes on in the top bar as an arrow (Android makes it one there).
        if (gliding && !holding) {
            sources().forEach { it.stopSideways() }
            barGlide = true
        } else {
            sources().forEach { it.stop() }
        }
        topTap = 0L
        lastTopPress = 0L
        if (holding) {
            barHold = true
            holdStart = SystemClock.uptimeMillis() - BAR_HOLD_MS // no pause: scrolling goes straight on
        }
        return true
    }

    private fun moveBy(dx: Float, dy: Float) {
        x += dx
        y += dy
        clamp()
        if (selecting) callbacks.onSelectionMove(x, y) else pointer.hover()
    }

    private fun clamp() {
        if (screen.width <= 0f) return
        x = min(max(x, screen.left), screen.right - 1f)
        // The cursor stays on the page; the top bar is reached with ▲ at the top (D-pad focus there).
        y = min(max(y, top()), screen.bottom - 1f)
    }

    /** Presses, hover and the wheel for the web view under the cursor. */
    private val pointer = PagePointer(engine, { Offset(x, y) }, { pageRect })

    /** An add-on popup over the page: its view and where it is on screen. */
    var popupTarget: (() -> Pair<View, Rect>?)?
        get() = pointer.popupTarget
        set(value) {
            pointer.popupTarget = value
        }

    /** The part of the screen an open popup shows (its view may be taller and scroll in it). */
    var popupArea: (() -> Rect?)? = null

    /** Scrolls an open popup as a whole; returns how far it moved. */
    var popupScroller: ((Float) -> Float)?
        get() = pointer.popupScroller
        set(value) {
            pointer.popupScroller = value
        }

    /**
     * The long-press menu opened: a phone's long press, whose finger stays on the page a moment
     * after its key-up ([holdFinger]), lets go now, so the next tap goes to the menu whole.
     * A held OK (a remote) keeps its press: its key-up finishes it.
     */
    fun letGoFinger() {
        if (pressed || !pointer.pressing) return
        pointer.up()
        callbacks.onRelease()
    }

    /** OK is being held (its key-up must still reach us, even if a menu opened meanwhile). */
    val pressing: Boolean get() = pointer.pressing

    private fun wheel(dx: Float, dy: Float) = pointer.wheel(dx, dy)

    /**
     * Page buttons (channel ▲▼ & co.): scrolls by a [fraction] of the page's height whatever is
     * under the cursor (a dialog, a list), like the arrows do at the screen edge.
     */
    fun scrollPage(fraction: Float) {
        touch()
        wheel(0f, pageRect.height * fraction)
    }

    /** Starts selecting text at the cursor (Mode → Select text): move to extend, OK to finish. */
    fun beginSelection() {
        if (selecting) return
        selecting = true
        touch()
    }

    /** OK while selecting (see state/CursorModes): the selection is done. */
    fun finishSelection() {
        selecting = false
        callbacks.onSelectionDone()
    }

    /** Back while selecting. */
    fun cancelSelection() {
        if (!selecting) return
        selecting = false
        callbacks.onSelectionCancel()
    }

    /** No arrow or OK for a while: the cursor hides (and a full-screen video gets the buttons back). */
    fun idle(now: Long = SystemClock.uptimeMillis()): Boolean = now - lastActivity > IDLE_MS

    companion object {
        /**
         * OK held this long is a long press: the same as the page's own (Gecko's), so a press is
         * a long one for both or for neither (no click on a link that also opens a menu, no long
         * press of the page's without ours).
         */
        const val LONG_PRESS_MS = Timing.LONG_PRESS

        const val IDLE_MS = Timing.IDLE

        /** ▲ held this long in the top bar starts scrolling the page smoothly. */
        const val BAR_HOLD_MS = Timing.BAR_HOLD

        /** ▲ at the top edge released sooner than this is a tap (to the top bar), not a hold. */
        const val TOP_TAP_MS = Timing.TOP_TAP

        /** Where the cursor appears under the top bar when coming down from it. */
        const val BELOW_BAR_DP = 16f

        /** A phone's first ▲ tap in the top bar scrolls this far (px); its next taps glide. */
        const val BAR_TAP_STEP = 160f

    }
}
