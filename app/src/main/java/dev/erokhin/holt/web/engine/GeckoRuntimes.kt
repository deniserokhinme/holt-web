package dev.erokhin.holt.web.engine

import android.content.Context
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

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
                .build(),
        ).also { shared = it }
}
