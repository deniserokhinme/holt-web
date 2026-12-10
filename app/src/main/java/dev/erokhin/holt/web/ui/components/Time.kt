package dev.erokhin.holt.web.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun timeLabel(time: Long): String {
    val day = 24 * 60 * 60 * 1000L
    val startOfToday = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    return when {
        time >= startOfToday -> SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date(time))
        time >= startOfToday - day -> "yesterday"
        else -> SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(time))
    }
}
