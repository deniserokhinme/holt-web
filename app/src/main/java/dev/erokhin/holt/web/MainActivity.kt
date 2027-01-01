package dev.erokhin.holt.web

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dev.erokhin.holt.web.ui.HoltUi

/** The only activity: hosts the UI, forwards remote buttons and links opened from other apps. */
class MainActivity : ComponentActivity() {

    private lateinit var app: HoltApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = HoltApp(this)
        app.exit = { moveTaskToBack(true) }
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

    // Lint takes ComponentActivity's super.dispatchKeyEvent for androidx-internal; it's Activity's own.
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean = app.input.onKey(event) { super.dispatchKeyEvent(it) }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        app.input.onMotion(event, ::dispatchKeyEvent) || super.dispatchGenericMotionEvent(event)

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        app.input.onWindowFocus(hasFocus)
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

    // onStop, not onPause: a small window over the app (Holt Drop's "Receive from …?") leaves the film playing.
    override fun onStop() {
        app.leftScreen()
        super.onStop()
    }

    override fun onDestroy() {
        app.detach()
        if (isFinishing) app.close()
        super.onDestroy()
    }
}
