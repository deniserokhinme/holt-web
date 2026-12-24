package dev.erokhin.holt.web.state

/** What a press means for the cursor, whatever device it came from (see [Remote]). */
sealed interface Gesture {
    /** An arrow went down ([down]) or up; ([dx], [dy]) is its direction. [heldMs]: on the key-up, how long it was pressed. */
    data class Arrow(val dx: Int, val dy: Int, val down: Boolean, val repeat: Int, val heldMs: Long) : Gesture

    /** OK went down or up. [longTap]: on the key-up, this tap completes a phone app's long press. */
    data class Ok(val down: Boolean, val repeat: Int, val longTap: Boolean = false) : Gesture

    /**
     * A controller's stick moved: ([x], [y]) is the speed it asks for, -1…1 each (0, 0: let go). [scroll]: the right stick, which scrolls the page instead of moving the cursor.
     */
    data class Stick(val x: Float, val y: Float, val scroll: Boolean) : Gesture
}

/**
 * How far the devices move things on their own in one frame (px): the cursor ([x], [y]; in scroll
 * mode the page) and the page ([scrollX], [scrollY]: a controller's right stick).
 */
class Drift {
    var x = 0f
    var y = 0f
    var scrollX = 0f
    var scrollY = 0f

    fun clear() {
        x = 0f
        y = 0f
        scrollX = 0f
        scrollY = 0f
    }
}

/**
 * What the cursor needs of an input device (input/Remote is one): how its arrows move the cursor
 * and what it moves by itself between presses. A phone app's quick taps are a streak, a speed the
 * cursor glides at; a controller's sticks are a speed until let go; a remote's presses are just
 * presses (the defaults).
 */
interface CursorSource {
    /** A phone remote app: it only taps (its first ▲ tap in the top bar scrolls a small step). */
    val phone: Boolean get() = false

    /** An arrow towards ([dx], [dy]) went down at [now]. True: it goes on a streak (the cursor glides, no small step). */
    fun tap(dx: Int, dy: Int, now: Long, factor: Float): Boolean = false

    /** How big the single step of that arrow is when [tap] said no streak (1: the plain small step). */
    fun stepScale(dx: Int, dy: Int): Float = 1f

    /** That arrow went up after [heldMs]. */
    fun release(dx: Int, dy: Int, heldMs: Long) {}

    /** A streak towards ([dx], [dy]) is under way. */
    fun streaking(dx: Int, dy: Int, now: Long): Boolean = false

    /** A streak still glides the cursor. */
    val gliding: Boolean get() = false

    /** It still moves something by itself (a streak, a stick): the cursor's frame loop goes on. */
    val moving: Boolean get() = gliding

    /** Adds this frame's own movement to [into]. */
    fun advance(now: Long, dt: Float, factor: Float, into: Drift) {}

    /** A stick moved. */
    fun stick(g: Gesture.Stick) {}

    /** Stops its streaks (a stick held stays held). */
    fun stopStreaks() {}

    /** Stops everything it moves by itself: streaks and sticks. */
    fun stop() = stopStreaks()

    /** Stops what moves sideways or by a stick; a streak up or down goes on (into the top bar). */
    fun stopSideways() = stop()
}
