package dev.erokhin.holt.web.ui.components

import android.content.res.Resources
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.i18n.locale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun timeLabel(time: Long, res: Resources): String {
    val day = 24 * 60 * 60 * 1000L
    val startOfToday = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    return when {
        time >= startOfToday -> SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date(time))
        time >= startOfToday - day -> res.getString(R.string.time_yesterday)
        // Month names in the app's language ("12 Dec", "12. Dez.", "12 gru").
        else -> SimpleDateFormat("d MMM", res.locale).format(Date(time))
    }
}
