package dev.erokhin.holt.web.engine

import android.content.Context
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import java.io.File

/** GeckoRuntime can be created only once per process; everything shares this one. */
object GeckoRuntimes {
    private var shared: GeckoRuntime? = null

    fun obtain(context: Context): GeckoRuntime =
        shared ?: GeckoRuntime.create(
            context.applicationContext,
            GeckoRuntimeSettings.Builder()
                .consoleOutput(false)
                // Lets "Add to Firefox" on addons.mozilla.org install directly (mozAddonManager),
                // like Firefox for Android.
                .extensionsWebAPIEnabled(true)
                .extensionsProcessEnabled(true)
                // Text size comes from Settings → Appearance (setFontSizeFactor), not from the system.
                .automaticFontSizeAdjustment(false)
                .configFilePath(writeConfig(context))
                .build(),
        ).also { shared = it }

    /**
     * Gecko prefs that have no setting of their own, in GeckoView's config file. OK on a page is a
     * tap: two or three quick ones zoomed the page in (double-tap zoom), so that's off; page zoom
     * is our own (menu, remote buttons).
     */
    private fun writeConfig(context: Context): String {
        val file = File(context.applicationContext.filesDir, "geckoview-config.yaml")
        val text = "prefs:\n  apz.allow_double_tap_zooming: false\n"
        runCatching { if (!file.exists() || file.readText() != text) file.writeText(text) }
        return file.absolutePath
    }
}
