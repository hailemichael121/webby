package com.webby.sdk.android

import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView

/**
 * Conservative WebView chrome policy for the embedded browser.
 *
 * Webby does not grant page-originated device permissions, create popup
 * windows, or expose geolocation callbacks. Hosts can provide an explicit
 * future capability after adding a reviewed contract and tests.
 */
internal class WebbyChromeClient : WebChromeClient() {
    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: android.os.Message?,
    ): Boolean = false

    override fun onPermissionRequest(request: PermissionRequest) {
        request.deny()
    }

    override fun onGeolocationPermissionsShowPrompt(
        origin: String?,
        callback: GeolocationPermissions.Callback?,
    ) {
        callback?.invoke(origin, false, false)
    }
}
