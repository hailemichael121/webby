package com.webby.sdk.android

import android.net.Uri
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.webby.core.PolicyDecision
import com.webby.core.PolicyEngine
import com.webby.core.WebbyAction

/**
 * Security boundary for the Android WebView.
 *
 * Every main-frame and sub-frame request is evaluated by the shared policy
 * engine. Restricted authentication and external schemes are handed to the
 * host; they are never loaded in the embedded WebView. SSL failures always
 * fail closed. The host owns user-facing dialogs and system handoff policy.
 */
class WebbyNavigationDelegate(
    private val policy: PolicyEngine,
    private val handoff: (PolicyDecision, Boolean) -> Unit,
    private val blocked: (PolicyDecision, Boolean) -> Unit,
    private val pageError: (String, Boolean) -> Unit,
    private val pageStarted: (String) -> Unit = {},
    private val pageFinished: (String) -> Unit = {},
) : WebViewClient() {

    override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
        url?.let(pageStarted)
    }

    override fun onPageFinished(view: WebView, url: String?) {
        url?.let(pageFinished)
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: android.webkit.WebResourceError,
    ) {
        if (request.isForMainFrame) pageError(request.url.toString(), false)
    }

    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest,
    ): Boolean {
        return evaluate(request.url.toString(), request.isForMainFrame)
    }

    override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
        return evaluate(url, true)
    }

    override fun onReceivedSslError(
        view: WebView,
        handler: SslErrorHandler,
        error: android.net.http.SslError,
    ) {
        handler.cancel()
        pageError(error.url.orEmpty(), true)
    }

    override fun onRenderProcessGone(
        view: WebView,
        detail: android.webkit.RenderProcessGoneDetail,
    ): Boolean {
        pageError(view.url.orEmpty(), false)
        return true
    }

    private fun evaluate(rawUrl: String, isMainFrame: Boolean): Boolean {
        val decision = policy.evaluate(rawUrl)
        return when (decision.action) {
            WebbyAction.IN_APP -> false
            WebbyAction.EXTERNAL,
            WebbyAction.SYSTEM_AUTH,
            -> {
                handoff(decision, isMainFrame)
                true
            }
            WebbyAction.ASK -> {
                // ASK is host UI policy; stopping the navigation prevents an
                // accidental load before the host makes an explicit choice.
                blocked(decision, isMainFrame)
                true
            }
            WebbyAction.BLOCK -> {
                blocked(decision, isMainFrame)
                true
            }
        }
    }
}
