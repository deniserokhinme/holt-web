package dev.erokhin.holt.web.input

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
import dev.erokhin.holt.web.data.ControllerKind
import dev.erokhin.holt.web.engine.BrowserEngine
import dev.erokhin.holt.web.state.Controllers
import dev.erokhin.holt.web.state.Mode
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
 * - OK is a finger tap. Holding OK brings up a ring of modes around the cursor ([ModeWheel]),
 *   and letting go without picking one is a long press (Gecko's context menu, text selection);
 *   with the ring off, holding OK is that long press right away.
 * - Scroll mode (assignable button): arrows scroll the page, the cursor is hidden.
 *
 * Keys come in as [Gesture]s: each device's presses are read by its own [GestureSource] (a phone
 * app's long press is two taps, see [PhoneGestures]). A game controller's sticks set a speed
 * ([Gesture.Stick], see [Gamepad]): the left one moves the cursor, the right one scrolls.
 *
 * Coordinates are root-screen pixels; the page (GeckoView) occupies [pageRect]. What the cursor
 * does to the page under it (press, hover, wheel) is [PagePointer]'s job; tap streaks are
 * [TapStreak]'s.
 */
class CursorController(
    private val engine: BrowserEngine,
    private val callbacks: Callbacks,
) {
    interface Callbacks {
        /** OK has been held on the page long enough to count as a long press. */
        fun onLongPress() {}

        /**
         * A phone's long press (see [onKey]) was let go a moment after its key-up. Returns true if
         * that started selecting text.
         */
        fun onLongPressReleased(): Boolean = false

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

        /** A mode was picked on the ring that holding OK brings up. */
        fun onWheelPick(mode: Mode) {}
    }

    /** The ring of modes that holding OK brings up (its delay: Settings → Cursor). */
    val wheel = ModeWheel()

    private val showWheel = Runnable {
        if (wheel.due(SystemClock.uptimeMillis())) touch()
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

    /** What a device is (by its key, see state/Controllers): a remote, a phone app, or not known (null). */
    var kindOf: (deviceKey: String) -> ControllerKind? = { null }

    private val gestures = Gestures { kindOf(it) }

    private var screen = Rect.Zero
    var pageRect = Rect.Zero
        private set

    private var dirX = 0
    private var dirY = 0
    private var holdStart = 0L

    /** Tap streaks, one per axis (see [TapStreak]). */
    private val axisX = TapStreak()
    private val axisY = TapStreak()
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

    /** Handles the key if it's a cursor key (arrows, OK). Returns true if it was used. */
    fun onKey(event: KeyEvent): Boolean {
        val g = gestures.translate(Controllers.keyOf(event), Press.of(event), x, y) ?: return false
        onGesture(g)
        return true
    }

    fun onGesture(g: Gesture) {
        if (barHold) {
            // ▲ held from the page into the top bar: its repeats may still come here until the
            // bar takes the focus; they keep scrolling the page.
            if (g is Gesture.Arrow && g.dy < 0) {
                if (!g.down) barHold = false
                return
            }
            barHold = false
        }
        // The arrow that chose from the ring: held on, it's still that choice, not the mode's.
        if (choosingArrow && g is Gesture.Arrow) {
            if (!g.down) choosingArrow = false
            return
        }
        // The ring open: an arrow turns its mode on, once the ring has shown which one.
        if (wheel.open && g is Gesture.Arrow && g.down && g.repeat == 0) {
            val mode = wheel.choose(g.dx, g.dy) ?: return
            choosingArrow = true
            pressed = false
            touch()
            engine.view.postDelayed({
                // Back may have closed the ring meanwhile.
                if (wheel.chosen != mode) return@postDelayed
                wheel.cancel()
                callbacks.onWheelPick(mode)
            }, CHOSEN_MS)
            return
        }
        // OK held, or the ring up: an arrow points at a mode on the ring once it's up, and does
        // nothing before. Key-ups go on (an arrow pressed before OK must still stop the cursor).
        if ((wheel.holding || wheel.shown) && g !is Gesture.Ok) {
            if (g is Gesture.Arrow && g.down) {
                if (g.repeat == 0) wheel.point(g.dx, g.dy)
                return
            }
            if (g is Gesture.Stick) return
        }
        when (g) {
            is Gesture.Arrow -> onArrow(g)
            is Gesture.Ok -> onOk(g)
            is Gesture.Stick -> onStick(g)
        }
    }

    /** A controller's stick: the frame loop moves (or scrolls) at its speed until it's let go. */
    private fun onStick(g: Gesture.Stick) {
        if (g.scroll) {
            scrollStickX = g.x
            scrollStickY = g.y
        } else {
            stickX = g.x
            stickY = g.y
        }
        if (g.x != 0f || g.y != 0f) {
            touch()
            startLoop()
        }
    }

    /** The sticks' speeds (-1…1, see [Gamepad.curve]). */
    private var stickX = 0f
    private var stickY = 0f
    private var scrollStickX = 0f
    private var scrollStickY = 0f
    private val sticking: Boolean get() = stickX != 0f || stickY != 0f || scrollStickX != 0f || scrollStickY != 0f

    private fun stopSticks() {
        stickX = 0f
        stickY = 0f
        scrollStickX = 0f
        scrollStickY = 0f
    }

    private fun onArrow(g: Gesture.Arrow) {
        val down = g.down
        when {
            // ◀ / ▶ again at the screen's edge: Settings → Remote buttons → Screen edges.
            g.dx < 0 -> {
                if (edgePush(down, g.repeat, x <= screen.left + 1f, -1) && callbacks.onLeftEdgePush()) return
                direction(g)
            }
            g.dx > 0 -> {
                if (edgePush(down, g.repeat, x >= screen.right - 2f, 1) && callbacks.onRightEdgePush()) return
                direction(g)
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
                        direction(false, 0, 0, -1)
                        lastTopPress = 0L
                        callbacks.onTopEdgePush()
                        return
                    }
                }
                direction(g)
            }
            else -> direction(g)
        }
    }

    private fun onOk(g: Gesture.Ok) {
        touch()
        // Before the modes: letting go of the OK that picked one mustn't also leave it.
        if ((wheel.on || wheel.shown) && onWheelOk(g)) return
        if (scrollMode) {
            // In scroll mode OK brings the cursor back.
            if (!g.down) scrollMode = false
            return
        }
        if (selecting) {
            if (g.down && g.repeat == 0) finishSelection()
            return
        }
        // OK goes down → finger down on the page; up → finger up. Holding OK is a
        // long press, which Gecko turns into a context menu (like a right click).
        if (g.down) {
            if (g.repeat == 0) {
                pressed = true
                pointer.up() // a phone long press still being held
                pointer.down(LONG_PRESS_MS, callbacks::onLongPress)
            }
            return
        }
        pressed = false
        if (!g.longTap) {
            pointer.up()
            return
        }
        holdFinger()
    }

    /**
     * OK with the ring of modes on: the page is only pressed once OK is let go, as a click or a
     * long press, so the ring has the time to come up first. Returns false if OK isn't the ring's.
     */
    private fun onWheelOk(g: Gesture.Ok): Boolean {
        // A mode is chosen and about to go on: OK waits for it.
        if (wheel.chosen != null) return true
        if (g.down) {
            if (!wheel.shown && (scrollMode || selecting)) return false
            if (g.repeat == 0) {
                pressed = true
                pointer.up() // a phone long press still being held
                val open = wheel.open
                wheel.down(SystemClock.uptimeMillis())
                engine.view.removeCallbacks(showWheel)
                if (!open) engine.view.postDelayed(showWheel, wheel.delayMs)
            }
            return true
        }
        if (!wheel.holding) return false
        engine.view.removeCallbacks(showWheel)
        pressed = false
        // A phone app's long press (see PhoneGestures) is a long press, whatever the ring.
        val release = if (g.longTap) ModeWheel.Release.RightClick.also { wheel.cancel() } else wheel.up(SystemClock.uptimeMillis())
        when (release) {
            ModeWheel.Release.Click -> {
                pointer.down(LONG_PRESS_MS) {}
                pointer.up()
            }
            ModeWheel.Release.RightClick -> {
                pointer.down(LONG_PRESS_MS, callbacks::onLongPress)
                holdFinger()
            }
            ModeWheel.Release.Open -> Unit
            is ModeWheel.Release.Picked -> callbacks.onWheelPick(release.mode)
        }
        return true
    }

    /** An arrow chose from the ring and isn't let go yet (see [onGesture]). */
    private var choosingArrow = false

    /** Closes the ring of modes if it's up (Back). Returns false if it wasn't. */
    fun closeWheel(): Boolean {
        if (!wheel.shown) return false
        engine.view.removeCallbacks(showWheel)
        wheel.cancel()
        pressed = false
        touch()
        return true
    }

    /**
     * OK was let go, but it's a long press (a phone app's two taps a second apart, see
     * PhoneGestures, or OK let go with the ring up): the finger on the page stays down long
     * enough to be a long press, then lets go.
     */
    private fun holdFinger() {
        val press = pointer.currentPress
        engine.view.postDelayed({
            if (pointer.currentPress !== press) return@postDelayed
            pointer.up()
            // The page's selection may come a little later on a slow TV.
            if (!callbacks.onLongPressReleased()) {
                engine.view.postDelayed({ if (!pointer.pressing) callbacks.onLongPressReleased() }, 400)
            }
        }, LONG_PRESS_MS + 250)
    }

    /** ▲ held in the top bar: the page scrolls up smoothly (a tap scrolls a step, see [barUp]). */
    private var barHold = false

    /**
     * ▲ in the top bar: a tap scrolls the page up by [fraction] of it; holding scrolls on
     * smoothly, speeding up like the cursor does.
     */
    fun barUp(down: Boolean, repeat: Int, fraction: Float) {
        if (!down) {
            barHold = false
            return
        }
        if (repeat > 0) return // holding is handled by the frame loop
        scrollPage(-fraction)
        holdStart = SystemClock.uptimeMillis()
        barHold = true
        startLoop()
    }

    /** Down from the top bar: the cursor appears just under the button that had the focus. */
    fun placeBelowBar(barX: Float) {
        barHold = false
        closeWheel()
        axisX.stop()
        axisY.stop()
        stopSticks()
        dirX = 0
        dirY = 0
        x = barX
        y = pageRect.top + BELOW_BAR_DP * engine.view.resources.displayMetrics.density
        clamp()
        touch()
        pointer.hover()
    }

    /** ▶❚❚ (or whatever button is assigned): arrows scroll the page instead of moving the cursor. */
    fun toggleScrollMode() {
        scrollMode = !scrollMode
        axisX.stop()
        axisY.stop()
        touch()
    }

    fun touch() {
        lastActivity = SystemClock.uptimeMillis()
    }

    private fun direction(g: Gesture.Arrow) = direction(g.down, g.repeat, g.dx, g.dy, g.heldMs, g.phone)

    /** An arrow went down or up; [heldMs]: how long it was pressed (see [TapStreak.release]). */
    private fun direction(down: Boolean, repeat: Int, dx: Int, dy: Int, heldMs: Long = 0L, phone: Boolean? = null) {
        touch()
        if (down) {
            if (repeat > 0) return // holding is handled by the frame loop
            if (dx != 0) dirX = dx
            if (dy != 0) dirY = dy
            val now = SystemClock.uptimeMillis()
            holdStart = now
            val axis = if (dx != 0) axisX else axisY
            if (!axis.tap(dx + dy, now, speedFactor, phone)) {
                // A first press: an immediate small step, for precision.
                if (scrollMode) wheel(dx * 120f, dy * 160f) else moveBy(dx * 8f, dy * 8f)
            }
            startLoop()
        } else {
            (if (dx != 0) axisX else axisY).release(heldMs)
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
            if (dirX == 0 && dirY == 0 && axisX.speed == 0f && axisY.speed == 0f && !barHold && !sticking) {
                running = false
                return
            }
            val dt = if (lastFrameNanos == 0L) 0f else min((frameTimeNanos - lastFrameNanos) / 1_000_000_000f, 0.05f)
            lastFrameNanos = frameTimeNanos
            val now = SystemClock.uptimeMillis()
            if (dt > 0f) {
                val sx = axisX.advance(now, dt)
                val sy = axisY.advance(now, dt)
                if (sx != 0f || sy != 0f) {
                    touch()
                    if (scrollMode) {
                        wheel(sx, sy * 1.2f)
                    } else {
                        moveBy(sx, sy)
                        edgeScroll(abs(sy), sign(sy).toInt())
                    }
                }
            }
            if (sticking && dt > 0f) {
                touch()
                val s = STICK_SPEED * speedFactor * dt
                if (stickX != 0f || stickY != 0f) {
                    if (scrollMode) {
                        wheel(stickX * s, stickY * s * 1.2f)
                    } else {
                        moveBy(stickX * s, stickY * s)
                        if (stickY != 0f) edgeScroll(abs(stickY) * s, sign(stickY).toInt())
                    }
                }
                if (scrollStickX != 0f || scrollStickY != 0f) wheel(scrollStickX * s, scrollStickY * s * 1.2f)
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
    private fun edgePush(down: Boolean, repeat: Int, atEdge: Boolean, dx: Int): Boolean =
        down && repeat == 0 && atEdge && !scrollMode && !selecting &&
            !axisX.streaking(dx, SystemClock.uptimeMillis())

    /** The cursor ran into the top of the page: the top bar takes over, and a held ▲ scrolls on. */
    private fun intoBar(): Boolean {
        if (selecting || scrollMode || !callbacks.onTopEdgePush()) return false
        val holding = dirY < 0
        dirX = 0
        dirY = 0
        // A stick pushed up goes on in the top bar as an arrow (Android makes it one there).
        stopSticks()
        closeWheel()
        axisX.stop()
        axisY.stop()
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

    /** OK is being held (its key-up must still reach us, even if a menu opened meanwhile). */
    val pressing: Boolean get() = pointer.pressing || wheel.holding

    private fun wheel(dx: Float, dy: Float) = pointer.wheel(dx, dy)

    /**
     * Page buttons (channel ▲▼ & co.): scrolls by a [fraction] of the page's height whatever is
     * under the cursor (a dialog, a list), like the arrows do at the screen edge.
     */
    fun scrollPage(fraction: Float) {
        touch()
        wheel(0f, pageRect.height * fraction)
    }

    /** Starts selecting text from the word that the long press selected: move to extend, OK to finish. */
    fun beginSelection() {
        if (selecting) return
        selecting = true
        touch()
    }

    private fun finishSelection() {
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
    fun idle(now: Long = SystemClock.uptimeMillis()): Boolean = !wheel.shown && now - lastActivity > IDLE_MS

    private companion object {
        const val LONG_PRESS_MS = 450L

        /** The chosen section grows on the ring this long before its mode goes on. */
        const val CHOSEN_MS = 300L

        const val IDLE_MS = 4000L

        /** ▲ held this long in the top bar starts scrolling the page smoothly. */
        const val BAR_HOLD_MS = 300L

        /** ▲ at the top edge released sooner than this is a tap (to the top bar), not a hold. */
        const val TOP_TAP_MS = 200L

        /** Where the cursor appears under the top bar when coming down from it. */
        const val BELOW_BAR_DP = 16f

        /** A stick pushed all the way: px per second, as fast as a held arrow gets. */
        const val STICK_SPEED = 2400f
    }
}
