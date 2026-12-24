package dev.erokhin.holt.web.state

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.data.Store
import dev.erokhin.holt.web.data.WatchEntry
import dev.erokhin.holt.web.engine.PageHelper.VideoProgress
import dev.erokhin.holt.web.input.Press
import dev.erokhin.holt.web.util.isOkKey

/**
 * Continue watching: where a long video stopped, per page address (a series' episode has its own),
 * so it can go on from there after a restart. The page's video says how far it got
 * (assets/helper/video.js); when it starts again from earlier, a note offers to jump back, and
 * OK does it. Nothing jumps by itself. The home screen lists the unfinished ones.
 */
class Watching(private val store: Store) {
    /** Bumped when the list changes. */
    var version by mutableIntStateOf(0)
        private set

    /** Settings → Sites & data → Continue watching. */
    var enabled: () -> Boolean = { true }

    /** Moves the page's video to a time (the helper's "resume"). */
    var seek: (seconds: Double) -> Unit = {}

    /** "Continue from …?" for the page on screen, until [Offer.until] (uptime ms). */
    var offer by mutableStateOf<Offer?>(null)
        private set

    /**
     * [position]: where it stopped last time; [time] and [duration]: where the video started now and
     * how long it is, to show both along it (s).
     */
    data class Offer(val url: String, val position: Double, val until: Long, val time: Double = 0.0, val duration: Double = 0.0)

    /** The page the offer was made for already (once per visit). */
    private var offeredFor: String? = null

    /** Opened from a Continue watching card: that page's video jumps back without asking. */
    private var resumeOn: String? = null

    /** OK accepted the offer: its key-up is ours too. */
    private var swallowUp = false

    fun list(limit: Int = 12): List<WatchEntry> {
        version
        return store.watchingList(limit)
    }

    fun offerShown(now: Long = SystemClock.uptimeMillis()): Offer? = offer?.takeIf { now < it.until }

    /** A Continue watching card opens [url]: its video goes on from where it stopped. */
    fun continueOn(url: String) {
        resumeOn = url
    }

    /** A new page or another tab: the offer was for the old one. */
    fun onPageChanged() {
        offer = null
        offeredFor = null
    }

    /**
     * The video on [url] got to [p]. [current]: its tab is on screen (only there is something offered).
     */
    fun onProgress(url: String, title: String, incognito: Boolean, current: Boolean, p: VideoProgress, now: Long = SystemClock.uptimeMillis()) {
        if (incognito || !enabled() || url.isBlank() || url.startsWith("about:")) return
        if (p.duration <= 0 || p.duration.isNaN() || p.duration.isInfinite()) return
        val saved = store.watching(url)
        val pending = offerShown(now)?.takeIf { it.url == url }
        if (current && pending == null && offeredFor != url && saved != null && p.playing &&
            saved.position - p.time > AHEAD_S
        ) {
            offeredFor = url
            if (resumeOn == url) {
                resumeOn = null
                seek(saved.position)
            } else {
                offer = Offer(url, saved.position, now + OFFER_MS, p.time, p.duration)
            }
            return
        }
        if (current && p.playing) resumeOn = null
        // While the question is up, the start of the video doesn't overwrite where it stopped.
        if (pending != null) return
        when {
            p.duration - p.time <= FINISHED_S -> if (saved != null) {
                store.deleteWatching(url)
                version++
            }
            // Written every [SAVE_STEP_S] of the video, not on every report.
            p.time >= MIN_POSITION_S && (saved == null || kotlin.math.abs(p.time - saved.position) >= SAVE_STEP_S) -> {
                store.saveWatching(url, title, p.time, p.duration)
                version++
            }
        }
    }

    /** OK while the offer is up jumps back. Returns true if the key was taken. */
    fun onKey(press: Press, now: Long = SystemClock.uptimeMillis()): Boolean {
        if (!isOkKey(press.code)) return false
        if (!press.down) {
            if (!swallowUp) return false
            swallowUp = false
            return true
        }
        if (press.repeat > 0) return swallowUp
        if (offerShown(now) == null) return false
        accept()
        swallowUp = true
        return true
    }

    fun accept() {
        val o = offer ?: return
        offer = null
        seek(o.position)
    }

    /** Back: start from here, as the page does. */
    fun dismiss(): Boolean {
        if (offerShown() == null) return false
        offer = null
        return true
    }

    fun clear(): Int {
        val n = store.clearWatching()
        version++
        return n
    }

    companion object {
        /** Less than this was watched: not worth remembering (s). */
        const val MIN_POSITION_S = 60.0

        /** This close to the end counts as watched: it leaves the list (s). */
        const val FINISHED_S = 120.0

        /** The video starts at least this much earlier than where it stopped: offer to jump (s). */
        const val AHEAD_S = 30.0

        const val OFFER_MS = 12_000L

        /** How far the video moves before where it is gets written again (s). */
        const val SAVE_STEP_S = 10.0
    }
}
