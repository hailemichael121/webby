package com.webby.sdk.android

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebViewDatabase
import com.webby.core.PolicyDecision
import com.webby.core.PolicyEngine
import com.webby.sdk.config.ErrorsConfig
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import java.util.Locale

/** Failure categories surfaced by the SDK-owned browser surface. */
enum class WebbyPageFailure {
    GENERIC,
    OFFLINE,
    SSL,
}

/**
 * Debug-only seam for deterministic page failures and local test pages.
 *
 * The release SDK has no implementation. Hosts that need this for their own
 * debug builds provide it explicitly; it is never enabled by the SDK.
 */
fun interface WebbyPageLoadInterceptor {
    fun failureFor(url: String): WebbyPageFailure?

    fun localTestPage(url: String): String? = null
}

/**
 * SDK-owned browser surface: toolbar, URL pill, progress, timer, WebView, and error overlay.
 *
 * URL policy stays in [PolicyEngine]; session state stays in [WebbyAndroidController].
 */
internal class WebbyBrowserPanel(
    context: Context,
    private val policy: PolicyEngine,
    private val callbacks: Callbacks,
    private val errorsConfig: ErrorsConfig = ErrorsConfig(),
    private val pageLoadInterceptor: WebbyPageLoadInterceptor? = null,
) : FrameLayout(context) {

    interface Callbacks {
        fun onMinimizeRequested()
        fun onCloseRequested()
        fun onRetryRequested(url: String)
        fun onPageStarted(url: String)
        fun onPageFinished(url: String)
        fun onPageFailed(failedUrl: String, failure: WebbyPageFailure)
        fun onBlockedNavigation(decision: PolicyDecision, isMainFrame: Boolean)
        fun onExternalNavigation(decision: PolicyDecision)
        fun onShareRequested(url: String)
        fun onOpenExternallyRequested(url: String)
    }

    private val toolbar: View
    private val content: View
    private val backButton: ImageButton
    private val forwardButton: ImageButton
    private val domainView: TextView
    private val timerView: TextView
    private val reloadButton: ImageButton
    private val shareButton: ImageButton
    private val openExternalButton: ImageButton
    private val minimizeButton: ImageButton
    private val closeButton: ImageButton
    private val progressBar: ProgressBar
    private val webView: WebView
    private val errorOverlay: View
    private val errorTitle: TextView
    private val errorMessage: TextView
    private val errorCode: TextView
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
        forwardButton = findViewById(R.id.browser_forward)
        domainView = findViewById(R.id.browser_domain)
        timerView = findViewById(R.id.browser_timer)
        reloadButton = findViewById(R.id.browser_reload)
        shareButton = findViewById(R.id.browser_share)
        openExternalButton = findViewById(R.id.browser_open_external)
        minimizeButton = findViewById(R.id.browser_compact)
        closeButton = findViewById(R.id.browser_close)
        progressBar = findViewById(R.id.browser_progress)
        webView = findViewById(R.id.browser_webview)
        errorOverlay = findViewById(R.id.browser_error)
        errorTitle = findViewById(R.id.browser_error_title)
        errorMessage = findViewById(R.id.browser_error_message)
        errorCode = findViewById(R.id.browser_error_code)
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

        webView.webViewClient = WebbyNavigationDelegate(
            policy = policy,
            handoff = { decision, isMainFrame ->
                if (isMainFrame && decision.normalizedUrl != null) {
                    callbacks.onExternalNavigation(decision)
                }
            },
            blocked = callbacks::onBlockedNavigation,
            pageError = { url, ssl ->
                val failure = if (ssl) WebbyPageFailure.SSL else WebbyPageFailure.GENERIC
                showPageError(failure, url)
                callbacks.onPageFailed(url, failure)
            },
            pageStarted = { safeUrl ->
                lastKnownUrl = safeUrl
                hideError()
                updateAddress(safeUrl)
                updateBackState()
                callbacks.onPageStarted(safeUrl)
            },
            pageFinished = { safeUrl ->
                updateBackState()
                lastKnownUrl = safeUrl
                updateAddress(safeUrl)
                if (!errorVisible) {
                    hideProgress()
                    callbacks.onPageFinished(safeUrl)
                }
            },
        )
    }

    private fun wireChrome() {
        backButton.setOnClickListener { if (webView.canGoBack()) webView.goBack() }
        forwardButton.setOnClickListener { if (webView.canGoForward()) webView.goForward() }
        reloadButton.setOnClickListener { webView.reload() }
        shareButton.setOnClickListener {
            lastKnownUrl?.let(callbacks::onShareRequested)
        }
        openExternalButton.setOnClickListener {
            lastKnownUrl?.let(callbacks::onOpenExternallyRequested)
        }
        minimizeButton.setOnClickListener { callbacks.onMinimizeRequested() }
        closeButton.setOnClickListener { callbacks.onCloseRequested() }
        retryButton.setOnClickListener {
            val url = failedUrl
            if (url != null) callbacks.onRetryRequested(url)
        }
        errorCloseButton.setOnClickListener { callbacks.onCloseRequested() }
    }

    /** Applies the toolbar visibility requested by validated configuration. */
    fun setChromeVisibility(
        back: Boolean,
        forward: Boolean,
        reload: Boolean,
        share: Boolean,
        openExternally: Boolean,
        timer: Boolean,
        minimize: Boolean,
        close: Boolean,
    ) {
        backButton.visibility = if (back) VISIBLE else GONE
        forwardButton.visibility = if (forward) VISIBLE else GONE
        reloadButton.visibility = if (reload) VISIBLE else GONE
        shareButton.visibility = if (share) VISIBLE else GONE
        openExternalButton.visibility = if (openExternally) VISIBLE else GONE
        timerView.visibility = if (timer) VISIBLE else GONE
        minimizeButton.visibility = if (minimize) VISIBLE else GONE
        closeButton.visibility = if (close) VISIBLE else GONE
        updateBackState()
    }

    fun setTimer(label: String, description: String, completed: Boolean) {
        timerView.text = label
        timerView.contentDescription = description
        timerView.setTextColor(
            context.getColor(
                if (completed) R.color.webby_accent else R.color.webby_text_secondary,
            ),
        )
    }

    fun load(url: String) {
        failedUrl = url
        lastKnownUrl = url
        showIndeterminateProgress()
        hideError()
        updateAddress(url)

        val forcedFailure = pageLoadInterceptor?.failureFor(url)
        if (forcedFailure != null) {
            showPageError(forcedFailure, url)
            callbacks.onPageFailed(url, forcedFailure)
            return
        }

        val localPage = pageLoadInterceptor?.localTestPage(url)
        if (localPage != null) {
            webView.loadDataWithBaseURL(url, localPage, "text/html", "utf-8", null)
        } else {
            webView.loadUrl(url)
        }
    }

    fun applyInsets(insets: WebbyWindowInsets) {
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

    fun canGoForward(): Boolean = webView.canGoForward()

    fun goBack(): Boolean {
        if (!webView.canGoBack()) return false
        webView.goBack()
        return true
    }

    fun goForward(): Boolean {
        if (!webView.canGoForward()) return false
        webView.goForward()
        return true
    }

    fun reload() {
        webView.reload()
    }

    fun clearSessionData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        webView.clearCache(true)
        webView.clearHistory()
        webView.clearSslPreferences()
        WebViewDatabase.getInstance(context).clearFormData()
        WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword()
    }

    fun destroy() {
        webView.stopLoading()
        webView.webChromeClient = null
        webView.webViewClient = WebViewClient()
        removeAllViews()
        webView.destroy()
    }

    private fun showPageError(failure: WebbyPageFailure, url: String) {
        // TODO(webby): honor ErrorsConfig.mode == SYSTEM; only the inline surface is implemented.
        failedUrl = url
        errorVisible = true
        hideProgress()
        webView.visibility = INVISIBLE
        val titleRes = when (failure) {
            WebbyPageFailure.OFFLINE -> R.string.browser_offline_title
            WebbyPageFailure.SSL -> R.string.browser_ssl_title
            WebbyPageFailure.GENERIC -> R.string.browser_error_title
        }
        val message = when (failure) {
            WebbyPageFailure.OFFLINE -> errorsConfig.offlineMessage
            WebbyPageFailure.SSL -> context.getString(R.string.browser_ssl_message)
            WebbyPageFailure.GENERIC -> errorsConfig.genericMessage
        }
        val code = when (failure) {
            WebbyPageFailure.OFFLINE -> "NETWORK_OFFLINE"
            WebbyPageFailure.SSL -> "SSL_ERROR"
            WebbyPageFailure.GENERIC -> "NAVIGATION_FAILED"
        }
        errorTitle.setText(titleRes)
        errorMessage.text = message
        errorCode.text = code
        errorCode.visibility = if (errorsConfig.showErrorCode) VISIBLE else GONE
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
        val canGoForward = webView.canGoForward()
        forwardButton.isEnabled = canGoForward
        forwardButton.alpha = if (canGoForward) 1f else 0.35f
    }
}
