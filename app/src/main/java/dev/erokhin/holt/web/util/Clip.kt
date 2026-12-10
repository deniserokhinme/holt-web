package dev.erokhin.holt.web.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/** The TV's clipboard: shared by the page, our text fields and Holt Drop (text sent from a phone). */
object Clip {
    private fun manager(context: Context) =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    fun copy(context: Context, text: String, label: String = "Holt Web") {
        manager(context).setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun text(context: Context): String? {
        val clip = manager(context).primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotEmpty() }
    }
}
