package dev.erokhin.holt.web.engine

import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.StorageController

/** Cookies and stored data of sites (signing out). */
class SiteData(private val runtime: GeckoRuntime) {
    private val flags =
        StorageController.ClearFlags.COOKIES or StorageController.ClearFlags.DOM_STORAGES or
            StorageController.ClearFlags.AUTH_SESSIONS

    /** One site, whole domain (e.g. all of google.com). */
    fun clear(host: String, done: () -> Unit) {
        val base = host.removePrefix("www.").split('.').takeLast(2).joinToString(".")
        runtime.storageController.clearDataFromBaseDomain(base, flags).accept({ done() }, { done() })
    }

    /** Every site. */
    fun clearAll(done: () -> Unit) {
        runtime.storageController.clearData(flags).accept({ done() }, { done() })
    }
}
