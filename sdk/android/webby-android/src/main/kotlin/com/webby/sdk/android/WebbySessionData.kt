package com.webby.sdk.android

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebViewDatabase

/**
 * App-wide WebView data cleanup and retention metadata.
 *
 * Android WebView does not expose a per-instance or per-domain store. These
 * operations clear the app's WebView data, including data used by host
 * WebViews, and must not be described as host-app isolation.
 */
internal class WebbySessionData(
    context: Context,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun clearIfExpired(retentionDays: Int) {
        val lastUsed = preferences.getLong(KEY_LAST_USED, 0L)
        if (!WebbySessionPolicy.isRetentionExpired(lastUsed, nowMillis(), retentionDays)) return
        clearPersistentData()
    }

    fun markUsed() {
        preferences.edit().putLong(KEY_LAST_USED, nowMillis()).apply()
    }

    fun clearMetadata() {
        preferences.edit().remove(KEY_LAST_USED).apply()
    }

    fun clearPersistentData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        WebViewDatabase.getInstance(appContext).clearFormData()
        WebViewDatabase.getInstance(appContext).clearHttpAuthUsernamePassword()
        clearMetadata()
    }

    private companion object {
        const val PREFERENCES_NAME = "webby_session"
        const val KEY_LAST_USED = "last_used_millis"
    }
}
