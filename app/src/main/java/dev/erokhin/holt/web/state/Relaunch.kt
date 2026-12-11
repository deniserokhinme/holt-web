package dev.erokhin.holt.web.state

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.erokhin.holt.web.MainActivity

/**
 * Holt Web was just updated (the update closes the running app): open it again. Android may not
 * allow this from the background; then the user simply starts it as usual.
 */
class Relaunch : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        runCatching {
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
