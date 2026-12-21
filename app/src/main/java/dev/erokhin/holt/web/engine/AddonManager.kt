package dev.erokhin.holt.web.engine

import android.content.res.Resources
import android.util.Log
import dev.erokhin.holt.web.R
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

/** uBlock Origin: not installed until the user chooses to (welcome screen or the add-on store). */
enum class AdBlockState { CHECKING, NOT_INSTALLED, INSTALLING, ACTIVE, DISABLED, FAILED }

/**
 * Firefox add-ons through GeckoView: install from addons.mozilla.org, enable, update, remove,
 * and their toolbar buttons. uBlock Origin is offered on the welcome screen.
 */
class AddonManager(private val runtime: GeckoRuntime) {
    private val controller get() = runtime.webExtensionController

    /** Auto-approves install prompts: the user asked for the install. Call once at start. */
    fun setup() {
        controller.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<String>,
                origins: Array<String>,
                dataCollectionPermissions: Array<String>,
            ): GeckoResult<WebExtension.PermissionPromptResponse>? =
                GeckoResult.fromValue(WebExtension.PermissionPromptResponse(true, true, false))

            override fun onUpdatePrompt(
                extension: WebExtension,
                newPermissions: Array<String>,
                newOrigins: Array<String>,
                newDataCollectionPermissions: Array<String>,
            ): GeckoResult<AllowOrDeny>? = GeckoResult.allow()

            override fun onOptionalPrompt(
                extension: WebExtension,
                permissions: Array<String>,
                origins: Array<String>,
                dataCollectionPermissions: Array<String>,
            ): GeckoResult<AllowOrDeny>? = GeckoResult.allow()
        }
    }

    fun list(done: (List<WebExtension>) -> Unit) {
        controller.list().accept(
            { done(it ?: emptyList()) },
            { e -> Log.w(TAG, "list failed", e); done(emptyList()) },
        )
    }

    fun installAdBlock(onState: (AdBlockState, Throwable?) -> Unit) {
        onState(AdBlockState.INSTALLING, null)
        install(UBO_URL) { result ->
            result.fold(
                { onState(AdBlockState.ACTIVE, null) },
                { onState(AdBlockState.FAILED, it) },
            )
        }
    }

    fun install(url: String, done: (Result<WebExtension>) -> Unit) {
        controller.install(url, WebExtensionController.INSTALLATION_METHOD_MANAGER).accept(
            { ext -> done(if (ext != null) Result.success(ext) else Result.failure(IllegalStateException("empty result"))) },
            { e ->
                Log.w(TAG, "install failed: $url", e)
                done(Result.failure(e ?: IllegalStateException("unknown error")))
            },
        )
    }

    fun setEnabled(ext: WebExtension, enabled: Boolean, done: () -> Unit) {
        val result = if (enabled) controller.enable(ext, WebExtensionController.EnableSource.USER)
        else controller.disable(ext, WebExtensionController.EnableSource.USER)
        result.accept({ done() }, { e -> Log.w(TAG, "enable/disable failed", e); done() })
    }

    fun uninstall(ext: WebExtension, done: () -> Unit) {
        controller.uninstall(ext).accept({ done() }, { e -> Log.w(TAG, "uninstall failed", e); done() })
    }

    fun update(ext: WebExtension, done: () -> Unit) {
        controller.update(ext).accept({ done() }, { e -> Log.w(TAG, "update failed", e); done() })
    }

    interface ActionListener {
        /** Toolbar button of an add-on changed. [tab] is true for the current page's value. */
        fun onAction(ext: WebExtension, action: WebExtension.Action, tab: Boolean)

        /** The add-on wants to show (or toggle) its popup; return the session that shows it. */
        fun onPopup(ext: WebExtension, toggle: Boolean): GeckoResult<GeckoSession>?
    }

    /** Subscribes to an add-on's toolbar button, both its default and per-page values. */
    fun attachActions(ext: WebExtension, session: GeckoSession, listener: ActionListener) {
        val delegate = object : WebExtension.ActionDelegate {
            override fun onBrowserAction(extension: WebExtension, session: GeckoSession?, action: WebExtension.Action) {
                listener.onAction(extension, action, tab = session != null)
            }

            override fun onTogglePopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession>? =
                listener.onPopup(extension, toggle = true)

            override fun onOpenPopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession>? =
                listener.onPopup(extension, toggle = false)
        }
        ext.setActionDelegate(delegate)
        session.webExtensionController.setActionDelegate(ext, delegate)
    }

    companion object {
        private const val TAG = "HoltAddons"
        const val UBO_ID = "uBlock0@raymondhill.net"
        const val UBO_URL = "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi"
        /** Show my Password: a local password manager that works on Android; offered on the welcome screen. */
        const val PASSWORDS_ID = "jid1-ytAaKUpYnPSfGA@jetpack"
        const val PASSWORDS_URL = "https://addons.mozilla.org/firefox/downloads/latest/see-my-passwords/latest.xpi"
        const val STORE_URL = "https://addons.mozilla.org/android/"

        /** Human-readable install error, including GeckoView's error code. */
        /** Why an install failed, in the app's language ([s]); otherwise GeckoView's own message. */
        fun describe(e: Throwable, res: Resources): String {
            val code = (e as? WebExtension.InstallException)?.code
            val reason = when (code) {
                null -> null
                WebExtension.InstallException.ErrorCodes.ERROR_NETWORK_FAILURE -> res.getString(R.string.addons_error_network)
                WebExtension.InstallException.ErrorCodes.ERROR_INCORRECT_HASH -> res.getString(R.string.addons_error_hash)
                WebExtension.InstallException.ErrorCodes.ERROR_CORRUPT_FILE -> res.getString(R.string.addons_error_corrupt)
                WebExtension.InstallException.ErrorCodes.ERROR_SIGNEDSTATE_REQUIRED -> res.getString(R.string.addons_error_unsigned)
                WebExtension.InstallException.ErrorCodes.ERROR_USER_CANCELED -> res.getString(R.string.addons_error_cancelled)
                WebExtension.InstallException.ErrorCodes.ERROR_INCOMPATIBLE -> res.getString(R.string.addons_error_incompatible)
                WebExtension.InstallException.ErrorCodes.ERROR_BLOCKLISTED -> res.getString(R.string.addons_error_blocked)
                else -> res.getString(R.string.addons_error_code, code)
            }
            return reason ?: (e.message ?: e.javaClass.simpleName)
        }
    }
}
