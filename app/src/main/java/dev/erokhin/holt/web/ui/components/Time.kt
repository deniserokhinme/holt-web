package dev.erokhin.holt.web.ui.components

import android.content.res.Resources
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.i18n.locale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * "14:05" (a time of day). Made once and used on the main thread only: SimpleDateFormat isn't
 * thread-safe.
 */
internal val ClockFormat = SimpleDateFormat("HH:mm", Locale.ENGLISH)

/** "12 Dec" in the app's language, kept for the last language asked for. */
private var dayFormat: Pair<Locale, SimpleDateFormat>? = null

private fun dayFormat(locale: Locale): SimpleDateFormat =
    dayFormat?.takeIf { it.first == locale }?.second
        ?: SimpleDateFormat("d MMM", locale).also { dayFormat = locale to it }

fun timeLabel(time: Long, res: Resources): String {
    val day = 24 * 60 * 60 * 1000L
    val startOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return when {
        time >= startOfToday -> ClockFormat.format(Date(time))
        time >= startOfToday - day -> res.getString(R.string.time_yesterday)
        // Month names in the app's language ("12 Dec", "12. Dez.", "12 gru").
        else -> dayFormat(res.locale).format(Date(time))
    }
}
