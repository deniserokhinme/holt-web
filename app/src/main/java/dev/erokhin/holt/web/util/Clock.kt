package dev.erokhin.holt.web.util

import kotlin.math.roundToInt

/** A video time: "4:05", or "1:02:09" from an hour on. */
fun clockText(seconds: Double): String {
    val s = if (seconds.isNaN()) 0 else seconds.roundToInt().coerceAtLeast(0)
    val h = s / 3600
    val m = s / 60 % 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}
