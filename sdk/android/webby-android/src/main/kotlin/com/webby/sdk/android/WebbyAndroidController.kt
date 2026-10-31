package com.webby.sdk.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.MotionEvent
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import com.webby.core.PolicyDecision
import com.webby.core.PolicyEngine
import com.webby.core.WebbyAction
import com.webby.sdk.config.GadgetCorner
import com.webby.sdk.config.GadgetConfig
import com.webby.sdk.config.TimerConfig
import com.webby.sdk.SessionTimer
import com.webby.sdk.WebbyClock
import com.webby.sdk.SystemWebbyClock
import com.webby.sdk.WebbyCloseReason
import com.webby.sdk.WebbySessionResult
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Reusable Android browser-surface owner.
 *
 * The controller owns the WebView and its lifecycle. The host owns the root
 * hierarchy and host snapshot, supplied through [WebbyAndroidHost]. No
 * system-wide overlay or arbitrary host-app resizing is performed.
 */
class WebbyAndroidController(
    private val context: Context,
    private val host: WebbyAndroidHost,
    private var policy: PolicyEngine,
    private var timerConfig: TimerConfig = TimerConfig(),
    private var gadgetConfig: GadgetConfig = GadgetConfig(),
    private val clock: WebbyClock = SystemWebbyClock,
    private val callbacks: Callbacks = Callbacks.NONE,
) {
    interface Callbacks {
        fun onStateChanged(snapshot: WebbyAndroidSessionSnapshot)
        fun onNavigationHandoff(decision: PolicyDecision, isMainFrame: Boolean)
        fun onNavigationBlocked(decision: PolicyDecision, isMainFrame: Boolean)
        fun onNavigationCompleted(url: String, isMainFrame: Boolean)
        fun onPageError(url: String, ssl: Boolean)
        fun onTimerTick(sessionId: String, snapshot: com.webby.sdk.SessionTimerSnapshot) = Unit
        fun onSessionClosed(result: WebbySessionResult) = Unit

        companion object {
            val NONE: Callbacks = object : Callbacks {
                override fun onStateChanged(snapshot: WebbyAndroidSessionSnapshot) = Unit
                override fun onNavigationHandoff(decision: PolicyDecision, isMainFrame: Boolean) = Unit
                override fun onNavigationBlocked(decision: PolicyDecision, isMainFrame: Boolean) = Unit
                override fun onNavigationCompleted(url: String, isMainFrame: Boolean) = Unit
                override fun onPageError(url: String, ssl: Boolean) = Unit
            }
        }
    }

    private var webView: WebView? = null
    private var hostSnapshot: HostSnapshotHandle? = null
    private var currentUrl: String? = null
    private var state = WebbyAndroidSessionState.IDLE
    private var corner = GadgetCorner.BOTTOM_RIGHT
    private var sessionId: String? = null
    private var timer: SessionTimer? = null
    private var activeTimerConfig: TimerConfig = timerConfig
    private var timerCompleted = false
    private val timerHandler = Handler(Looper.getMainLooper())
    private val timerTick = object : Runnable {
        override fun run() {
            val id = sessionId ?: return
            val currentTimer = timer ?: return
            val snapshot = currentTimer.snapshot()
            callbacks.onTimerTick(id, snapshot)
            if (snapshot.completed && !timerCompleted) {
                timerCompleted = true
            }
            if (state != WebbyAndroidSessionState.IDLE && state != WebbyAndroidSessionState.CLOSING) {
                timerHandler.postDelayed(this, TIMER_TICK_MILLIS)
            }
        }
    }

    /** Current immutable controller snapshot. */
    fun snapshot(): WebbyAndroidSessionSnapshot = WebbyAndroidSessionSnapshot(
        state = state,
        url = currentUrl,
        gadgetCorner = corner,
        isMainFrameLoading = state == WebbyAndroidSessionState.LOADING,
    )

    /** Returns the configured defaults for constructing a per-session override. */
    fun timerConfigSnapshot(): TimerConfig = timerConfig

    /** Replaces local configuration before the next session is opened. */
    fun configure(
        policy: PolicyEngine,
        timerConfig: TimerConfig,
        gadgetConfig: GadgetConfig = this.gadgetConfig,
    ) {
        check(state == WebbyAndroidSessionState.IDLE) {
            "Webby configuration can only change while idle"
        }
        this.policy = policy
        this.timerConfig = timerConfig
        this.gadgetConfig = gadgetConfig
    }

    /** Evaluates and opens an allowed URL inside the host hierarchy. */
    fun open(
        rawUrl: String,
        requestedSessionId: String = UUID.randomUUID().toString(),
        sessionTimerConfig: TimerConfig? = null,
    ): PolicyDecision {
        check(state == WebbyAndroidSessionState.IDLE) {
            "Webby open is only valid from idle; current state=$state"
        }
        transition(WebbyAndroidSessionState.EVALUATING)
        val decision = policy.evaluate(rawUrl)
        when (decision.action) {
            WebbyAction.IN_APP -> {
                val url = decision.normalizedUrl ?: rawUrl
                currentUrl = url
                sessionId = requestedSessionId
                activeTimerConfig = sessionTimerConfig ?: timerConfig
                timer = SessionTimer(activeTimerConfig.requiredSeconds, clock)
                timerCompleted = false
                hostSnapshot = host.captureHostSnapshot()
                attachWebView()
                transition(WebbyAndroidSessionState.LOADING)
                webView?.loadUrl(url)
            }
            WebbyAction.BLOCK -> {
                callbacks.onNavigationBlocked(decision, true)
                transition(WebbyAndroidSessionState.IDLE)
            }
            WebbyAction.EXTERNAL,
            WebbyAction.SYSTEM_AUTH,
            -> {
                callbacks.onNavigationHandoff(decision, true)
                transition(WebbyAndroidSessionState.IDLE)
            }
            WebbyAction.ASK -> {
                callbacks.onNavigationBlocked(decision, true)
                transition(WebbyAndroidSessionState.IDLE)
            }
        }
        return decision
    }

    /** Minimizes an active browser surface without changing session truth. */
    fun minimize() {
        check(state == WebbyAndroidSessionState.EXPANDED) {
            "Webby minimize is only valid from expanded; current state=$state"
        }
        webView?.visibility = View.VISIBLE
        applyCompactLayout()
        if (activeTimerConfig.pauseWhenMinimized) timer?.setRunning(false)
        transition(WebbyAndroidSessionState.COMPACT)
    }

    /** Restores a compact browser surface. */
    fun expand() {
        check(state == WebbyAndroidSessionState.COMPACT) {
            "Webby expand is only valid from compact; current state=$state"
        }
        webView?.visibility = View.VISIBLE
        applyExpandedLayout()
        if (activeTimerConfig.pauseWhenMinimized) timer?.setRunning(true)
        transition(WebbyAndroidSessionState.EXPANDED)
    }

    /** Changes the host-visible compact gadget corner. */
    fun setGadgetPosition(next: GadgetCorner) {
        corner = next
        host.onGadgetPositionChanged(next)
        if (state == WebbyAndroidSessionState.COMPACT) applyCompactLayout()
        publish()
    }

    /** Closes and fully tears down the WebView and host snapshot. */
    fun close(reason: WebbyCloseReason = WebbyCloseReason.CLOSED_BY_USER) {
        if (state == WebbyAndroidSessionState.IDLE) return
        transition(WebbyAndroidSessionState.CLOSING)
        timerHandler.removeCallbacks(timerTick)
        timer?.stop()
        val browser = webView
        webView = null
        browser?.stopLoading()
        browser?.webChromeClient = null
        browser?.webViewClient = android.webkit.WebViewClient()
        if (browser != null) {
            host.root.removeView(browser)
            browser.destroy()
        }
        val result = sessionId?.let { id ->
            val currentTimer = timer ?: SessionTimer(0, clock)
            WebbySessionResult.closed(
                sessionId = id,
                url = currentUrl.orEmpty(),
                timer = currentTimer.snapshot(),
                reason = reason,
            )
        }
        val snapshot = hostSnapshot
        hostSnapshot = null
        currentUrl = null
        try {
            host.restoreHost(snapshot)
        } finally {
            snapshot?.release()
        }
        if (result != null) callbacks.onSessionClosed(result)
        sessionId = null
        timer = null
        transition(WebbyAndroidSessionState.IDLE)
    }

    /** Forwards host lifecycle resume to the active WebView. */
    fun onResume() {
        webView?.onResume()
    }

    /** Forwards host lifecycle pause to the active WebView. */
    fun onPause() {
        webView?.onPause()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun attachWebView() {
        check(webView == null) { "Webby cannot attach a second WebView session" }
        val browser = WebView(context)
        browser.setBackgroundColor(Color.TRANSPARENT)
        browser.overScrollMode = View.OVER_SCROLL_NEVER
        browser.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            setGeolocationEnabled(false)
            allowUniversalAccessFromFileURLs = false
            allowFileAccessFromFileURLs = false
            databaseEnabled = false
            setSaveFormData(false)
            safeBrowsingEnabled = true
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(browser, false)
        browser.webChromeClient = WebbyChromeClient()
        browser.contentDescription = "Webby compact browser. Tap to expand."
        browser.webViewClient = WebbyNavigationDelegate(
            policy = policy,
            handoff = callbacks::onNavigationHandoff,
            blocked = callbacks::onNavigationBlocked,
            pageError = { url, ssl ->
                if (state != WebbyAndroidSessionState.IDLE && state != WebbyAndroidSessionState.CLOSING) {
                    timer?.stop()
                    transition(WebbyAndroidSessionState.ERROR)
                }
                callbacks.onPageError(url, ssl)
            },
            pageStarted = { url ->
                currentUrl = url
                if (state == WebbyAndroidSessionState.LOADING) publish()
            },
            pageFinished = { url ->
                currentUrl = url
                if (state == WebbyAndroidSessionState.LOADING) {
                    timer?.start()
                    timerHandler.removeCallbacks(timerTick)
                    timerHandler.post(timerTick)
                    transition(WebbyAndroidSessionState.EXPANDED)
                } else {
                    publish()
                }
                callbacks.onNavigationCompleted(url, true)
            },
        )
        webView = browser
        browser.setOnTouchListener { view, event ->
            if (state != WebbyAndroidSessionState.COMPACT || !gadgetConfig.draggable) {
                return@setOnTouchListener false
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.tag = floatArrayOf(event.rawX, event.rawY, view.translationX, view.translationY)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val origin = view.tag as? FloatArray ?: return@setOnTouchListener true
                    view.translationX = event.rawX - origin[0] + origin[2]
                    view.translationY = event.rawY - origin[1] + origin[3]
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val origin = view.tag as? FloatArray
                    val moved = origin != null && (
                        (event.rawX - origin[0]).let { kotlin.math.abs(it) } > TAP_SLOP_PX ||
                            (event.rawY - origin[1]).let { kotlin.math.abs(it) } > TAP_SLOP_PX
                        )
                    if (event.actionMasked == MotionEvent.ACTION_UP && !moved) {
                        expand()
                    } else {
                        snapCompactCorner()
                    }
                    true
                }
                else -> false
            }
        }
        host.root.addView(
            browser,
            android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    private fun applyExpandedLayout() {
        val browser = webView ?: return
        browser.layoutParams = android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
        )
        browser.translationX = 0f
        browser.translationY = 0f
        browser.requestLayout()
    }

    private fun applyCompactLayout() {
        val browser = webView ?: return
        val rootWidth = host.root.width
        val width = (rootWidth * gadgetConfig.visiblePortion)
            .roundToInt()
            .coerceIn(dp(MIN_COMPACT_WIDTH_DP), dp(MAX_COMPACT_WIDTH_DP))
        val height = dp(COMPACT_HEIGHT_DP)
        browser.layoutParams = android.view.ViewGroup.LayoutParams(width, height)
        browser.rotation = gadgetConfig.tiltDegrees.toFloat().coerceIn(0f, MAX_TILT_DEGREES)
        browser.post { snapCompactCorner() }
        browser.requestLayout()
    }

    private fun snapCompactCorner() {
        val browser = webView ?: return
        val root = host.root
        val maxX = (root.width - browser.width).coerceAtLeast(0)
        val maxY = (root.height - browser.height).coerceAtLeast(0)
        val useTop = browser.translationY < root.height / 2f
        val useRight = browser.translationX >= root.width / 2f
        corner = if (useTop && useRight) GadgetCorner.TOP_RIGHT else GadgetCorner.BOTTOM_RIGHT
        browser.translationX = maxX.toFloat()
        browser.translationY = if (useTop) 0f else maxY.toFloat()
        browser.rotation = gadgetConfig.tiltDegrees.toFloat().coerceIn(0f, MAX_TILT_DEGREES)
        host.onGadgetPositionChanged(corner)
        publish()
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    private fun transition(next: WebbyAndroidSessionState) {
        if (state == next) return
        state = next
        publish()
    }

    private fun publish() {
        callbacks.onStateChanged(snapshot())
    }

    private companion object {
        const val TIMER_TICK_MILLIS = 250L
        const val MIN_COMPACT_WIDTH_DP = 64
        const val MAX_COMPACT_WIDTH_DP = 320
        const val COMPACT_HEIGHT_DP = 96
        const val MAX_TILT_DEGREES = 12f
        const val TAP_SLOP_PX = 12f
    }
}
