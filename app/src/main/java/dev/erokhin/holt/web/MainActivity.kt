package dev.erokhin.holt.web

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dev.erokhin.holt.web.input.Gamepad
import dev.erokhin.holt.web.input.RemoteKeys
import dev.erokhin.holt.web.ui.HoltUi

/** The only activity: hosts the UI, forwards remote buttons and links opened from other apps. */
class MainActivity : ComponentActivity() {

    private lateinit var app: HoltApp
    private lateinit var keys: RemoteKeys

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = HoltApp(this)
        keys = RemoteKeys(app, onExit = { moveTaskToBack(true) })
        app.start()
        setContent { HoltUi(app) }
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** A link or a picture opened from another app (e.g. Holt Drop). */
    private fun handleIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        app.openFromOutside(intent.data ?: return, intent.type)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val remote = Gamepad.remoteKey(event.keyCode) ?: return keys.dispatch(event) || super.dispatchKeyEvent(event)
        // A controller's A or B: it is OK or Back, for the page and the UI alike. Always used, or
        // Android would send its own stand-in for it next.
        val e = KeyEvent(
            event.downTime, event.eventTime, event.action, remote, event.repeatCount, event.metaState,
            event.deviceId, event.scanCode, event.flags, event.source,
        )
        if (!keys.dispatch(e)) super.dispatchKeyEvent(e)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        keys.onMotion(event, ::dispatchKeyEvent) || super.dispatchGenericMotionEvent(event)

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        keys.onWindowFocus(hasFocus)
    }

    override fun onResume() {
        super.onResume()
        app.engine.onHostResume()
    }

    override fun onPause() {
        app.engine.onHostPause()
        app.saveSession()
        super.onPause()
    }

    override fun onDestroy() {
        if (isFinishing) app.close()
        super.onDestroy()
    }
}
