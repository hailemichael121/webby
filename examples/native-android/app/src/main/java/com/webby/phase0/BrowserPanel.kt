package com.webby.phase0

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import java.util.Locale

/**
 * Phase 0 browser surface. URL policy stays in [PrototypeRouter] and session state stays in
 * [SessionController]; this class owns only the WebView and its local chrome.
 */
class BrowserPanel(
    context: Context,
    private val callbacks: Callbacks,
) : FrameLayout(context) {

    enum class PageFailure {
        GENERIC,
        OFFLINE,
        SSL,
    }

    interface Callbacks {
        fun onMinimizeRequested()
        fun onCloseRequested()
        fun onRetryRequested(url: String)
        fun onPageStarted(url: String)
        fun onPageFinished(url: String)
        fun onPageFailed(failedUrl: String, failure: PageFailure)
        fun onBlockedNavigation(decision: RouteDecision, isMainFrame: Boolean)
        fun onExternalNavigation(decision: RouteDecision)
    }

    private val toolbar: View
    private val content: View
    private val backButton: ImageButton
    private val domainView: TextView
    private val minimizeButton: ImageButton
    private val closeButton: ImageButton
    private val progressBar: ProgressBar
    private val webView: WebView
    private val errorOverlay: View
    private val errorTitle: TextView
    private val errorMessage: TextView
    private val retryButton: Button
    private val errorCloseButton: Button

    private var lastKnownUrl: String? = null
    private var failedUrl: String? = null
    private var errorVisible = false

    init {
        LayoutInflater.from(context).inflate(R.layout.view_browser, this, true)
        toolbar = findViewById(R.id.browser_toolbar)
        content = findViewById(R.id.browser_content)
        backButton = findViewById(R.id.browser_back)
        domainView = findViewById(R.id.browser_domain)
        minimizeButton = findViewById(R.id.browser_compact)
        closeButton = findViewById(R.id.browser_close)
        progressBar = findViewById(R.id.browser_progress)
        webView = findViewById(R.id.browser_webview)
        errorOverlay = findViewById(R.id.browser_error)
        errorTitle = findViewById(R.id.browser_error_title)
        errorMessage = findViewById(R.id.browser_error_message)
        retryButton = findViewById(R.id.browser_retry)
        errorCloseButton = findViewById(R.id.browser_error_close)

        configureWebView()
        wireChrome()
        updateBackState()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        webView.setBackgroundColor(context.getColor(R.color.webby_bg))
        webView.overScrollMode = OVER_SCROLL_NEVER

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.mediaPlaybackRequiresUserGesture = true
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)
        settings.setGeolocationEnabled(false)
        settings.databaseEnabled = false
        settings.setSaveFormData(false)
        settings.safeBrowsingEnabled = true
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (errorVisible) return
                progressBar.alpha = 1f
                progressBar.isIndeterminate = false
                progressBar.progress = newProgress.coerceIn(0, 100)
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean {
                return routeNavigation(request.url.toString(), request.isForMainFrame)
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                val safeUrl = url ?: return
                lastKnownUrl = safeUrl
                hideError()
                updateAddress(safeUrl)
                updateBackState()
                callbacks.onPageStarted(safeUrl)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                updateBackState()
                val safeUrl = url ?: lastKnownUrl ?: return
                lastKnownUrl = safeUrl
                updateAddress(safeUrl)
                if (!errorVisible) {
                    hideProgress()
                    callbacks.onPageFinished(safeUrl)
                }
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                lastKnownUrl = url ?: lastKnownUrl
                updateBackState()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (!request.isForMainFrame) return
                val failure = when (error.errorCode) {
                    ERROR_HOST_LOOKUP,
                    ERROR_CONNECT,
                    ERROR_TIMEOUT,
                    -> PageFailure.OFFLINE
                    else -> PageFailure.GENERIC
                }
                showPageError(failure, request.url.toString())
                callbacks.onPageFailed(request.url.toString(), failure)
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: android.net.http.SslError,
            ) {
                handler.cancel()
                val url = lastKnownUrl ?: error.url ?: ""
                showPageError(PageFailure.SSL, url)
                callbacks.onPageFailed(url, PageFailure.SSL)
            }
        }
    }

    private fun wireChrome() {
        backButton.setOnClickListener { if (webView.canGoBack()) webView.goBack() }
        minimizeButton.setOnClickListener { callbacks.onMinimizeRequested() }
        closeButton.setOnClickListener { callbacks.onCloseRequested() }
        retryButton.setOnClickListener {
            val url = failedUrl
            if (url != null) callbacks.onRetryRequested(url)
        }
        errorCloseButton.setOnClickListener { callbacks.onCloseRequested() }
    }

    fun load(url: String) {
        failedUrl = url
        lastKnownUrl = url
        showIndeterminateProgress()
        hideError()
        updateAddress(url)

        val forcedFailure = TestHookBridge.forcedPageFailure(url)
        if (forcedFailure != null) {
            val failure = runCatching { PageFailure.valueOf(forcedFailure) }
                .getOrDefault(PageFailure.GENERIC)
            showPageError(failure, url)
            callbacks.onPageFailed(url, failure)
            return
        }

        if (TestHookBridge.useLocalTestPage()) {
            webView.loadDataWithBaseURL(url, LOCAL_TEST_PAGE, "text/html", "utf-8", null)
        } else {
            webView.loadUrl(url)
        }
    }

    fun applyInsets(insets: WindowInsetsPx) {
        val start = context.dp(4f) + insets.left
        val top = context.dp(4f) + insets.top
        val end = context.dp(4f) + insets.right
        val bottom = context.dp(6f)
        toolbar.setPadding(start, top, end, bottom)
        content.setPadding(0, 0, 0, insets.obstructedBottom)
    }

    fun onResume() {
        webView.onResume()
    }

    fun onPause() {
        webView.onPause()
    }

    fun pauseTimers() {
        webView.pauseTimers()
    }

    fun resumeTimers() {
        webView.resumeTimers()
    }

    fun currentUrl(): String? = lastKnownUrl

    fun chromeBottom(): Int = toolbar.bottom

    fun canGoBack(): Boolean = webView.canGoBack()

    fun goBack(): Boolean {
        if (!webView.canGoBack()) return false
        webView.goBack()
        return true
    }

    fun destroy() {
        webView.stopLoading()
        webView.webChromeClient = null
        webView.webViewClient = WebViewClient()
        removeAllViews()
        webView.destroy()
    }

    private fun routeNavigation(url: String, isMainFrame: Boolean): Boolean {
        val decision = PrototypeRouter.evaluate(url)
        Log.i(
            Phase0Log.TAG,
            "navigation action=${decision.action} mainFrame=$isMainFrame reason=${decision.reason}",
        )
        return when (decision.action) {
            RouteAction.IN_APP -> false
            RouteAction.BLOCKED, RouteAction.ASK -> {
                callbacks.onBlockedNavigation(decision, isMainFrame)
                true
            }
            RouteAction.EXTERNAL, RouteAction.SYSTEM_AUTH -> {
                if (isMainFrame) callbacks.onExternalNavigation(decision)
                true
            }
        }
    }

    private fun showPageError(failure: PageFailure, url: String) {
        failedUrl = url
        errorVisible = true
        hideProgress()
        webView.visibility = INVISIBLE
        val titleRes = when (failure) {
            PageFailure.OFFLINE -> R.string.browser_offline_title
            PageFailure.SSL -> R.string.browser_ssl_title
            PageFailure.GENERIC -> R.string.browser_error_title
        }
        val messageRes = when (failure) {
            PageFailure.OFFLINE -> R.string.browser_offline_message
            PageFailure.SSL -> R.string.browser_ssl_message
            PageFailure.GENERIC -> R.string.browser_error_message
        }
        errorTitle.setText(titleRes)
        errorMessage.setText(messageRes)
        errorOverlay.visibility = VISIBLE
        errorOverlay.announceForAccessibility(errorTitle.text)
    }

    private fun showIndeterminateProgress() {
        progressBar.animate().cancel()
        progressBar.alpha = 1f
        progressBar.isIndeterminate = true
        progressBar.progress = 0
    }

    private fun hideProgress() {
        progressBar.animate().cancel()
        progressBar.isIndeterminate = false
        progressBar.progress = 0
        progressBar.alpha = 0f
    }

    private fun hideError() {
        errorVisible = false
        errorOverlay.visibility = GONE
        webView.visibility = VISIBLE
    }

    private fun updateAddress(url: String) {
        val host = runCatching { Uri.parse(url).host }.getOrNull()
            ?.lowercase(Locale.ROOT)
            ?.trimEnd('.')
            ?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.browser_domain_fallback)
        domainView.text = host
        domainView.contentDescription = context.getString(R.string.browser_url_description, host)
    }

    private fun updateBackState() {
        val canGoBack = webView.canGoBack()
        backButton.isEnabled = canGoBack
        backButton.alpha = if (canGoBack) 1f else 0.35f
    }

    private companion object {
        const val LOCAL_TEST_PAGE = """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>Webby test page</title>
              <style>
                html, body { height: 100%; margin: 0; background: #f7f6fe; color: #06132f; }
                body { display: grid; place-items: center; font: 600 28px/1.3 sans-serif; }
              </style>
            </head>
            <body>Webby test page</body>
            </html>
        """
    }
}
