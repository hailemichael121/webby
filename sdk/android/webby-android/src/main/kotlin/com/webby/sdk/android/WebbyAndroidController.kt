package com.webby.sdk.android

import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import com.webby.core.PolicyDecision
import com.webby.core.PolicyEngine
import com.webby.core.WebbyAction
import com.webby.sdk.SessionTimer
import com.webby.sdk.SessionTimerSnapshot
import com.webby.sdk.SystemWebbyClock
import com.webby.sdk.WebbyClock
import com.webby.sdk.WebbyCloseReason
import com.webby.sdk.WebbySessionResult
import com.webby.sdk.config.ErrorsConfig
import com.webby.sdk.config.GadgetConfig
import com.webby.sdk.config.GadgetCorner
import com.webby.sdk.config.SessionConfig
import com.webby.sdk.config.TimerConfig
import com.webby.sdk.config.ToolbarConfig
import java.util.Locale
import java.util.UUID
import kotlin.math.max

/**
 * Reusable Android browser-surface owner.
 *
 * The controller owns the browser panel, host snapshot gadget, compact pill,
 * timer, and WebView lifecycle. The host owns its root hierarchy, the content
 * hidden while Webby is expanded, and snapshot capture/restore.
 */
class WebbyAndroidController(
    context: Context,
    private val host: WebbyAndroidHost,
    private var policy: PolicyEngine,
    private var timerConfig: TimerConfig = TimerConfig(),
    private var toolbarConfig: ToolbarConfig = ToolbarConfig(),
    private var gadgetConfig: GadgetConfig = GadgetConfig(),
    private var errorsConfig: ErrorsConfig = ErrorsConfig(),
    private var sessionConfig: SessionConfig = SessionConfig(),
    private val clock: WebbyClock = SystemWebbyClock,
    private val callbacks: Callbacks = Callbacks.NONE,
    private val pageLoadInterceptor: WebbyPageLoadInterceptor? = null,
) {
    interface Callbacks {
        fun onStateChanged(snapshot: WebbyAndroidSessionSnapshot)
        fun onNavigationHandoff(decision: PolicyDecision, isMainFrame: Boolean)
        fun onNavigationBlocked(decision: PolicyDecision, isMainFrame: Boolean)
        fun onNavigationCompleted(url: String, isMainFrame: Boolean)
        fun onPageError(url: String, ssl: Boolean)

        /** Called when an ASK decision is approved or declined by the user. */
        fun onAskResolved(decision: PolicyDecision, approved: Boolean) = Unit
        fun onTimerTick(sessionId: String, snapshot: SessionTimerSnapshot) = Unit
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

    private val activity = context as? Activity
    private val panelContext: Context = activity ?: context
    private val hostContent: View = host.hostContent ?: host.root
    private val powerManager = panelContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val keyguardManager = panelContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    private val displayManager = panelContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    private val sessionData = WebbySessionData(panelContext)
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit

        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) refreshTimer()
        }
    }
    private val stateMachine = WebbyStateMachine { _, next, _ -> publish() }

    private val gadget = WebbyGadgetView(panelContext)
    private val compactPill: View
    private val compactDomain: TextView
    private val compactTimer: TextView

    private var panel: WebbyBrowserPanel? = null
    private var insets = WebbyWindowInsets()
    private var sessionId: String? = null
    private var currentUrl: String? = null
    private var pageLoading = false
    private var hostSnapshot: HostSnapshotHandle? = null
    private var pendingCloseReason: WebbyCloseReason? = null
    private var activityResumed = true
    private var timerCompleted = false
    private var lastTimerSecond = -1
    private var uiGeneration = 0
    private var isDestroyed = false
    private var blockedDialog: AlertDialog? = null
    private var askDialog: AlertDialog? = null
    private var pendingInitialAsk: PolicyDecision? = null
    private var corner = gadgetConfig.preferredCorner
    private var activeTimerConfig: TimerConfig = timerConfig
    private var timer: SessionTimer? = null

    private val timerHandler = Handler(Looper.getMainLooper())
    private val timerTickRunnable = object : Runnable {
        override fun run() {
            if (isDestroyed) return
            publishTimerTick()
            if (sessionId != null) {
                timerHandler.postDelayed(this, TIMER_TICK_MILLIS)
            }
        }
    }

    private val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        if (!isDestroyed) updateAnchoredViews()
    }

    init {
        gadget.id = R.id.webby_gadget
        gadget.configure(gadgetConfig)
        gadget.listener = object : WebbyGadgetView.Listener {
            override fun onDragStarted() {
                if (stateMachine.state == WebbyAndroidSessionState.EXPANDED) {
                    stateMachine.transition(WebbyAndroidSessionState.DRAGGING, "host gadget drag")
                }
            }

            override fun onDragEnded(corner: WebbyGadgetView.Corner) {
                if (stateMachine.state == WebbyAndroidSessionState.DRAGGING) {
                    stateMachine.transition(
                        WebbyAndroidSessionState.EXPANDED,
                        "gadget snapped to ${corner.name.lowercase(Locale.ROOT)}",
                    )
                }
                this@WebbyAndroidController.corner = corner.toConfigCorner()
                host.onGadgetPositionChanged(this@WebbyAndroidController.corner)
                gadget.park(corner, animate = true)
            }

            override fun onShowHostRequested() {
                minimize()
            }
        }
        host.root.addView(
            gadget,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        gadget.visibility = View.GONE
        gadget.isEnabled = false

        compactPill = LayoutInflater.from(panelContext)
            .inflate(R.layout.view_compact_pill, host.root, false)
        compactDomain = compactPill.findViewById(R.id.compact_domain)
        compactTimer = compactPill.findViewById(R.id.compact_timer)
        host.root.addView(
            compactPill,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                panelContext.dp(56f),
                Gravity.BOTTOM or Gravity.END,
            ),
        )
        compactPill.visibility = View.GONE
        compactPill.setOnClickListener { expand() }
        compactPill.findViewById<View>(R.id.compact_expand).setOnClickListener { expand() }
        compactPill.findViewById<View>(R.id.compact_close).setOnClickListener {
            close(WebbyCloseReason.CLOSED_BY_USER)
        }

        host.root.addOnLayoutChangeListener(layoutListener)
        runCatching {
            displayManager?.registerDisplayListener(displayListener, timerHandler)
        }
    }

    /** Current immutable controller snapshot. */
    fun snapshot(): WebbyAndroidSessionSnapshot = WebbyAndroidSessionSnapshot(
        state = stateMachine.state,
        url = currentUrl,
        gadgetCorner = corner,
        isMainFrameLoading = pageLoading,
    )

    /** Returns the configured defaults for constructing a per-session override. */
    fun timerConfigSnapshot(): TimerConfig = timerConfig

    /** Replaces local configuration before the next session is opened. */
    fun configure(
        policy: PolicyEngine,
        timerConfig: TimerConfig,
        gadgetConfig: GadgetConfig = this.gadgetConfig,
        sessionConfig: SessionConfig = this.sessionConfig,
        toolbarConfig: ToolbarConfig = this.toolbarConfig,
        errorsConfig: ErrorsConfig = this.errorsConfig,
    ) {
        check(stateMachine.state == WebbyAndroidSessionState.IDLE) {
            "Webby configuration can only change while idle"
        }
        this.policy = policy
        this.timerConfig = timerConfig
        this.toolbarConfig = toolbarConfig
        this.gadgetConfig = gadgetConfig
        this.errorsConfig = errorsConfig
        this.sessionConfig = sessionConfig
        this.corner = gadgetConfig.preferredCorner
        gadget.configure(gadgetConfig)
    }

    /** Applies host window insets to the browser surface and compact gadget. */
    fun setInsets(newInsets: WebbyWindowInsets) {
        insets = newInsets
        panel?.applyInsets(newInsets)
        gadget.updateInsets(newInsets)
        applyCompactMargins()
        updateAnchoredViews()
    }

    /**
     * Evaluates and opens an allowed URL inside the host hierarchy.
     *
     * Returns null when a session is already active. The caller must not treat
     * that as a policy decision; it is a lifecycle rejection, not a block.
     */
    fun open(
        rawUrl: String,
        requestedSessionId: String = UUID.randomUUID().toString(),
        sessionTimerConfig: TimerConfig? = null,
    ): PolicyDecision? {
        if (isDestroyed || stateMachine.state != WebbyAndroidSessionState.IDLE) return null
        if (!stateMachine.transition(WebbyAndroidSessionState.EVALUATING, "open requested")) return null

        val decision = policy.evaluate(rawUrl)
        val normalized = decision.normalizedUrl ?: rawUrl
        when (decision.action) {
            WebbyAction.IN_APP -> {
                beginSession(normalized, requestedSessionId, sessionTimerConfig)
            }
            WebbyAction.BLOCK -> {
                currentUrl = rawUrl
                callbacks.onNavigationBlocked(decision, true)
                if (stateMachine.transition(WebbyAndroidSessionState.BLOCKED, decision.reason.wire)) {
                    showBlockedDialog(decision, initialRequest = true)
                }
            }
            WebbyAction.EXTERNAL,
            WebbyAction.SYSTEM_AUTH,
            -> {
                val isAuth = decision.action == WebbyAction.SYSTEM_AUTH
                if (stateMachine.transition(WebbyAndroidSessionState.EXTERNAL, decision.reason.wire)) {
                    handOffExternal(normalized, isAuth)
                    callbacks.onNavigationHandoff(decision, true)
                    stateMachine.transition(WebbyAndroidSessionState.IDLE, "handoff complete")
                }
            }
            WebbyAction.ASK -> {
                currentUrl = rawUrl
                showAskDialog(decision, rawUrl, initialRequest = true)
            }
        }
        return decision
    }

    /** Minimizes an active browser surface without changing session truth. */
    fun minimize() {
        if (isDestroyed) return
        if (stateMachine.state != WebbyAndroidSessionState.EXPANDED) {
            Log.i(TAG, "minimize ignored; state=${stateMachine.state.name.lowercase(Locale.ROOT)}")
            return
        }
        if (!stateMachine.transition(WebbyAndroidSessionState.COMPACT, "browser minimized")) return
        val browser = panel ?: return
        val generation = ++uiGeneration
        val animate = animationsEnabled() && browser.isAttachedToWindow

        browser.onPause()
        browser.animate().cancel()
        hostContent.visibility = View.VISIBLE
        setHostAccessible(true)
        gadget.cancelMotion()
        hideGadget(animate, generation)

        if (animate) {
            browser.alpha = 1f
            browser.translationY = 0f
            browser.animate()
                .alpha(0f)
                .translationY(-panelContext.dpf(20f))
                .setDuration(220L)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    if (generation == uiGeneration) {
                        browser.visibility = View.INVISIBLE
                        browser.alpha = 1f
                        browser.translationY = 0f
                    }
                }
                .start()
        } else {
            browser.visibility = View.INVISIBLE
            browser.alpha = 1f
            browser.translationY = 0f
        }

        compactDomain.text = displayDomain(currentUrl)
        showCompactPill(animate)
        refreshTimer()
        Log.i(TAG, "compact host visible; browser paused")
    }

    /** Restores a compact browser surface. */
    fun expand() {
        if (isDestroyed) return
        if (stateMachine.state != WebbyAndroidSessionState.COMPACT) {
            Log.i(TAG, "expand ignored; state=${stateMachine.state.name.lowercase(Locale.ROOT)}")
            return
        }
        val browser = panel ?: return
        if (!stateMachine.transition(WebbyAndroidSessionState.EXPANDED, "browser expanded")) return
        val generation = ++uiGeneration
        val animate = animationsEnabled() && browser.isAttachedToWindow

        hideCompactPill(animate, generation)
        browser.onResume()
        browser.visibility = View.VISIBLE
        browser.alpha = 1f
        setHostAccessible(false)

        val refreshed = host.captureHostSnapshot()
        val previous = hostSnapshot
        hostSnapshot = refreshed
        gadget.presentSnapshot(refreshed?.bitmap, gadget.corner, animate)
        previous?.release()
        Log.i(TAG, "snapshot refreshed for re-expand")

        if (animate) {
            browser.translationY = -max(host.root.height, 1).toFloat()
            browser.animate()
                .translationY(0f)
                .setDuration(280L)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    if (generation == uiGeneration) {
                        hostContent.visibility = View.INVISIBLE
                        setHostAccessible(false)
                    }
                }
                .start()
        } else {
            browser.translationY = 0f
            hostContent.visibility = View.INVISIBLE
        }
        refreshTimer()
    }

    /** Changes the host-visible compact gadget corner. */
    fun setGadgetPosition(next: GadgetCorner) {
        corner = next
        host.onGadgetPositionChanged(next)
        val target = next.toGadgetCorner()
        gadget.park(target, animate = true)
        publish()
    }

    /** Closes and fully tears down the browser surface and host snapshot. */
    fun close(reason: WebbyCloseReason = WebbyCloseReason.CLOSED_BY_USER) {
        if (isDestroyed) return
        val current = stateMachine.state
        if (current == WebbyAndroidSessionState.IDLE || current == WebbyAndroidSessionState.CLOSING) return

        val effectiveReason = if (
            current == WebbyAndroidSessionState.ERROR &&
            reason == WebbyCloseReason.CLOSED_BY_USER
        ) {
            WebbyCloseReason.ERROR
        } else {
            reason
        }
        if (!stateMachine.transition(
                WebbyAndroidSessionState.CLOSING,
                effectiveReason.wire,
            )
        ) {
            return
        }
        pendingCloseReason = effectiveReason
        val generation = ++uiGeneration
        val animate = animationsEnabled() && panel?.isAttachedToWindow == true
        val browser = panel

        hostContent.visibility = View.VISIBLE
        setHostAccessible(true)
        restoreHostSnapshot()
        compactPill.animate().cancel()
        compactPill.visibility = View.GONE
        compactPill.alpha = 1f
        compactPill.scaleX = 1f
        compactPill.scaleY = 1f
        hideGadget(animate, generation)

        if (browser == null || browser.visibility != View.VISIBLE) {
            finishClose()
            return
        }

        browser.animate().cancel()
        if (animate) {
            browser.alpha = 1f
            browser.animate()
                .translationY(-max(host.root.height, 1).toFloat())
                .setDuration(220L)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    if (generation == uiGeneration) finishClose()
                }
                .start()
        } else {
            finishClose()
        }
    }

    /** Handles the host back gesture without closing an idle Webby. */
    fun handleBackPressed(): Boolean {
        return when (stateMachine.state) {
            WebbyAndroidSessionState.IDLE -> false
            WebbyAndroidSessionState.EXPANDED -> {
                if (panel?.goBack() == true) {
                    true
                } else {
                    close(WebbyCloseReason.CLOSED_BY_USER)
                    true
                }
            }
            WebbyAndroidSessionState.COMPACT -> {
                close(WebbyCloseReason.CLOSED_BY_USER)
                true
            }
            WebbyAndroidSessionState.ERROR -> {
                close(WebbyCloseReason.ERROR)
                true
            }
            WebbyAndroidSessionState.OPENING,
            WebbyAndroidSessionState.LOADING,
            -> {
                close(WebbyCloseReason.CLOSED_BY_USER)
                true
            }
            else -> true
        }
    }

    /** Forwards host lifecycle resume to the active WebView and timer. */
    fun onResume() {
        activityResumed = true
        if (stateMachine.state == WebbyAndroidSessionState.EXPANDED ||
            stateMachine.state == WebbyAndroidSessionState.LOADING ||
            stateMachine.state == WebbyAndroidSessionState.ERROR ||
            stateMachine.state == WebbyAndroidSessionState.OPENING
        ) {
            panel?.onResume()
        }
        refreshTimer()
    }

    /** Forwards host lifecycle pause to the active WebView and timer. */
    fun onPause() {
        activityResumed = false
        if (stateMachine.state != WebbyAndroidSessionState.COMPACT) {
            panel?.onPause()
        }
        refreshTimer()
    }

    /** Re-applies anchored positions after a host configuration change. */
    fun onConfigurationChanged() {
        if (isDestroyed) return
        host.root.post {
            if (isDestroyed) return@post
            gadget.park(gadget.corner, animate = false)
            panel?.applyInsets(insets)
            applyCompactMargins()
            if (panel != null && stateMachine.state != WebbyAndroidSessionState.COMPACT) {
                val refreshed = host.captureHostSnapshot()
                val previous = hostSnapshot
                hostSnapshot = refreshed
                if (refreshed != null) {
                    gadget.presentSnapshot(refreshed.bitmap, gadget.corner, animate = false)
                }
                previous?.release()
            }
        }
    }

    /** Tears down the controller when the host is permanently destroyed. */
    fun destroy() {
        if (isDestroyed) return
        if (stateMachine.state != WebbyAndroidSessionState.IDLE) {
            pendingCloseReason = WebbyCloseReason.CLOSED_BY_APP
            if (stateMachine.transition(WebbyAndroidSessionState.CLOSING, "host destroyed")) {
                restoreHostSnapshot()
                finishClose()
            }
        }
        isDestroyed = true
        uiGeneration++
        timerHandler.removeCallbacks(timerTickRunnable)
        timer?.stop()
        blockedDialog?.dismiss()
        blockedDialog = null
        askDialog?.dismiss()
        askDialog = null
        host.root.removeOnLayoutChangeListener(layoutListener)
        runCatching {
            displayManager?.unregisterDisplayListener(displayListener)
        }
        gadget.listener = null
        gadget.cancelMotion()
        gadget.hideImmediately()
        gadget.clearSnapshot()
        if (gadget.parent === host.root) host.root.removeView(gadget)
        compactPill.animate().cancel()
        if (compactPill.parent === host.root) host.root.removeView(compactPill)
        val browser = panel
        panel = null
        if (browser != null) {
            if (browser.parent === host.root) host.root.removeView(browser)
            browser.destroy()
        }
        sessionId = null
        currentUrl = null
        pageLoading = false
    }

    private fun beginSession(
        url: String,
        requestedSessionId: String,
        sessionTimerConfig: TimerConfig?,
    ) {
        if (!stateMachine.transition(WebbyAndroidSessionState.OPENING, "approved in-app route")) {
            return
        }
        if (WebbySessionPolicy.shouldEnforceRetention(sessionConfig)) {
            sessionData.clearIfExpired(sessionConfig.retentionDays)
            sessionData.markUsed()
        }
        sessionId = requestedSessionId
        currentUrl = url
        pageLoading = true
        activeTimerConfig = sessionTimerConfig ?: timerConfig
        timer = SessionTimer(activeTimerConfig.requiredSeconds, clock)
        timerCompleted = false
        lastTimerSecond = -1
        hostSnapshot = host.captureHostSnapshot()
        host.onSessionStarted(requestedSessionId, url)

        val browser = WebbyBrowserPanel(
            panelContext,
            policy,
            browserCallbacks,
            errorsConfig,
            pageLoadInterceptor,
        )
        browser.applyInsets(insets)
        browser.setChromeVisibility(
            back = toolbarConfig.back,
            forward = toolbarConfig.forward,
            reload = toolbarConfig.reload,
            share = toolbarConfig.share,
            openExternally = toolbarConfig.openExternally,
            timer = true,
            minimize = true,
            close = toolbarConfig.close,
        )
        panel = browser
        host.root.addView(
            browser,
            host.root.indexOfChild(gadget),
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        compactPill.visibility = View.GONE
        setHostAccessible(false)
        gadget.presentSnapshot(hostSnapshot?.bitmap, corner.toGadgetCorner(), animationsEnabled())

        val generation = ++uiGeneration
        val animate = animationsEnabled()
        if (animate) {
            browser.translationY = -max(host.root.height, 1).toFloat()
            browser.animate()
                .translationY(0f)
                .setDuration(300L)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    if (generation == uiGeneration) {
                        hostContent.visibility = View.INVISIBLE
                        setHostAccessible(false)
                    }
                }
                .start()
        } else {
            browser.translationY = 0f
            hostContent.visibility = View.INVISIBLE
        }

        if (stateMachine.transition(WebbyAndroidSessionState.LOADING, "webview load started")) {
            browser.load(url)
        } else {
            Log.e(TAG, "failed to enter LOADING from ${stateMachine.state}")
        }
        timerHandler.removeCallbacks(timerTickRunnable)
        timerHandler.post(timerTickRunnable)
        refreshTimer()
    }

    private val browserCallbacks = object : WebbyBrowserPanel.Callbacks {
        override fun onMinimizeRequested() = minimize()

        override fun onCloseRequested() = close(WebbyCloseReason.CLOSED_BY_USER)

        override fun onRetryRequested(url: String) {
            if (stateMachine.state != WebbyAndroidSessionState.ERROR) return
            currentUrl = url
            if (stateMachine.transition(WebbyAndroidSessionState.LOADING, "retry requested")) {
                pageLoading = true
                panel?.load(url)
                refreshTimer()
            }
        }

        override fun onPageStarted(url: String) {
            currentUrl = url
            pageLoading = true
            refreshTimer()
            publish()
        }

        override fun onPageFinished(url: String) {
            currentUrl = url
            pageLoading = false
            if (stateMachine.state == WebbyAndroidSessionState.LOADING ||
                stateMachine.state == WebbyAndroidSessionState.OPENING
            ) {
                stateMachine.transition(WebbyAndroidSessionState.EXPANDED, "page finished")
            }
            refreshTimer()
            callbacks.onNavigationCompleted(url, true)
        }

        override fun onPageFailed(failedUrl: String, failure: WebbyPageFailure) {
            currentUrl = failedUrl
            pageLoading = false
            if (stateMachine.state == WebbyAndroidSessionState.LOADING ||
                stateMachine.state == WebbyAndroidSessionState.OPENING ||
                stateMachine.state == WebbyAndroidSessionState.EXPANDED
            ) {
                stateMachine.transition(
                    WebbyAndroidSessionState.ERROR,
                    "page failed: ${failure.name.lowercase(Locale.ROOT)}",
                )
            }
            refreshTimer()
            callbacks.onPageError(failedUrl, failure == WebbyPageFailure.SSL)
        }

        override fun onBlockedNavigation(decision: PolicyDecision, isMainFrame: Boolean) {
            if (stateMachine.state == WebbyAndroidSessionState.IDLE ||
                stateMachine.state == WebbyAndroidSessionState.CLOSING
            ) {
                return
            }
            if (isMainFrame && decision.action == WebbyAction.ASK) {
                showAskDialog(decision, decision.normalizedUrl.orEmpty(), initialRequest = false)
                return
            }
            callbacks.onNavigationBlocked(decision, isMainFrame)
            if (isMainFrame) {
                showBlockedDialog(decision, initialRequest = false)
            } else {
                Log.i(TAG, "subframe navigation blocked: ${decision.reason.wire}")
            }
        }

        override fun onExternalNavigation(decision: PolicyDecision) {
            val url = decision.normalizedUrl ?: return
            handOffExternal(url, decision.action == WebbyAction.SYSTEM_AUTH)
            callbacks.onNavigationHandoff(decision, true)
        }

        override fun onShareRequested(url: String) {
            host.onShareRequested(url)
        }

        override fun onOpenExternallyRequested(url: String) {
            host.onOpenExternallyRequested(url)
        }
    }

    private fun finishClose() {
        if (isDestroyed) return
        val browser = panel
        panel = null
        val shouldClearSessionData = WebbySessionPolicy.shouldClearOnClose(sessionConfig)
        if (browser != null) {
            if (browser.parent === host.root) host.root.removeView(browser)
            browser.onPause()
            if (shouldClearSessionData) {
                browser.clearSessionData()
            } else {
                sessionData.markUsed()
            }
            browser.destroy()
        } else if (shouldClearSessionData) {
            sessionData.clearPersistentData()
        } else {
            sessionData.markUsed()
        }
        if (shouldClearSessionData) sessionData.clearMetadata()
        gadget.hideImmediately()
        gadget.clearSnapshot()
        compactPill.visibility = View.GONE
        hostContent.visibility = View.VISIBLE
        setHostAccessible(true)

        timer?.stop()
        val snapshot = timer?.snapshot() ?: SessionTimerSnapshot(0, 0, false, false)
        val reason = pendingCloseReason ?: WebbyCloseReason.CLOSED_BY_USER
        val resultReason = if (snapshot.completed && reason == WebbyCloseReason.CLOSED_BY_USER) {
            WebbyCloseReason.COMPLETED
        } else {
            reason
        }
        val id = sessionId
        if (id != null) {
            val result = WebbySessionResult.closed(
                sessionId = id,
                url = currentUrl.orEmpty(),
                timer = snapshot,
                reason = resultReason,
            )
            host.onSessionClosed(result)
            callbacks.onSessionClosed(result)
        }

        sessionId = null
        currentUrl = null
        pageLoading = false
        pendingCloseReason = null
        timer = null
        hostSnapshot?.release()
        hostSnapshot = null
        timerHandler.removeCallbacks(timerTickRunnable)
        stateMachine.transition(WebbyAndroidSessionState.IDLE, "close completed")
        askDialog?.dismiss()
        askDialog = null
        blockedDialog?.dismiss()
        blockedDialog = null
        resolvePendingInitialAsk(false)
    }

    private fun restoreHostSnapshot() {
        val snapshot = hostSnapshot
        hostSnapshot = null
        try {
            host.restoreHost(snapshot)
        } finally {
            snapshot?.release()
        }
    }

    private fun handOffExternal(url: String, isAuth: Boolean) {
        Log.i(TAG, "external_handoff scheme=${runCatching { Uri.parse(url).scheme }.getOrNull()}")
        host.onExternalHandoff(url, isAuth)
    }

    private fun showBlockedDialog(decision: PolicyDecision, initialRequest: Boolean) {
        val currentActivity = activity
        if (currentActivity == null) {
            if (initialRequest && stateMachine.state == WebbyAndroidSessionState.BLOCKED) {
                stateMachine.transition(WebbyAndroidSessionState.IDLE, "blocked without host dialog")
            }
            return
        }
        if (blockedDialog?.isShowing == true) return
        val message = errorsConfig.blockedMessage +
            if (errorsConfig.showErrorCode) "\n\n" + decision.reason.wire else ""
        val dialog = AlertDialog.Builder(currentActivity)
            .setTitle(errorsConfig.blockedTitle)
            .setMessage(message)
            .setPositiveButton(R.string.blocked_go_back, null)
            .setCancelable(true)
            .create()
        dialog.setOnDismissListener {
            if (blockedDialog === dialog) blockedDialog = null
            if (initialRequest && !isDestroyed && stateMachine.state == WebbyAndroidSessionState.BLOCKED) {
                stateMachine.transition(WebbyAndroidSessionState.IDLE, "blocked dialog dismissed")
            }
        }
        blockedDialog = dialog
        dialog.show()
    }

    private fun showAskDialog(
        decision: PolicyDecision,
        rawUrl: String,
        initialRequest: Boolean,
    ) {
        val currentActivity = activity
        if (currentActivity == null) {
            if (initialRequest) {
                stateMachine.transition(WebbyAndroidSessionState.IDLE, "ask without host dialog")
                callbacks.onAskResolved(decision, false)
            }
            return
        }
        if (askDialog?.isShowing == true) return
        if (initialRequest) pendingInitialAsk = decision
        val target = decision.normalizedUrl ?: rawUrl
        var resolved = false
        val dialog = AlertDialog.Builder(currentActivity)
            .setTitle(R.string.ask_title)
            .setMessage(currentActivity.getString(R.string.ask_message, displayDomain(target)))
            .setPositiveButton(R.string.ask_open) { _, _ ->
                if (resolved) return@setPositiveButton
                resolved = true
                if (isDestroyed) return@setPositiveButton
                if (initialRequest) {
                    if (stateMachine.state == WebbyAndroidSessionState.EVALUATING &&
                        stateMachine.transition(WebbyAndroidSessionState.EXTERNAL, "ask approved")
                    ) {
                        handOffExternal(target, false)
                        callbacks.onNavigationHandoff(decision, true)
                        stateMachine.transition(WebbyAndroidSessionState.IDLE, "external handoff complete")
                        resolvePendingInitialAsk(true)
                    }
                } else {
                    handOffExternal(target, false)
                    callbacks.onNavigationHandoff(decision, true)
                    callbacks.onAskResolved(decision, true)
                }
            }
            .setNegativeButton(R.string.ask_cancel, null)
            .setCancelable(true)
            .create()
        dialog.setOnDismissListener {
            if (askDialog === dialog) askDialog = null
            if (resolved) return@setOnDismissListener
            resolved = true
            if (initialRequest && !isDestroyed &&
                stateMachine.state == WebbyAndroidSessionState.EVALUATING
            ) {
                stateMachine.transition(WebbyAndroidSessionState.IDLE, "ask dismissed")
            }
            if (!isDestroyed) resolvePendingInitialAsk(false)
        }
        askDialog = dialog
        dialog.show()
    }

    private fun resolvePendingInitialAsk(approved: Boolean) {
        val decision = pendingInitialAsk ?: return
        pendingInitialAsk = null
        callbacks.onAskResolved(decision, approved)
    }

    private fun hideGadget(animate: Boolean, generation: Int) {
        if (gadget.visibility != View.VISIBLE) return
        gadget.cancelMotion()
        if (!animate || !animationsEnabled()) {
            gadget.hideImmediately()
            return
        }
        gadget.animate()
            .alpha(0f)
            .setDuration(160L)
            .withEndAction {
                if (generation == uiGeneration) gadget.hideImmediately()
            }
            .start()
    }

    private fun showCompactPill(animate: Boolean) {
        compactPill.animate().cancel()
        compactPill.visibility = View.VISIBLE
        applyCompactMargins()
        if (!animate || !animationsEnabled()) {
            compactPill.alpha = 1f
            compactPill.scaleX = 1f
            compactPill.scaleY = 1f
            return
        }
        compactPill.alpha = 0f
        compactPill.scaleX = 0.92f
        compactPill.scaleY = 0.92f
        compactPill.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(200L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun hideCompactPill(animate: Boolean, generation: Int) {
        if (compactPill.visibility != View.VISIBLE) return
        compactPill.animate().cancel()
        if (!animate || !animationsEnabled()) {
            compactPill.visibility = View.GONE
            compactPill.alpha = 1f
            compactPill.scaleX = 1f
            compactPill.scaleY = 1f
            return
        }
        compactPill.animate()
            .alpha(0f)
            .scaleX(0.92f)
            .scaleY(0.92f)
            .setDuration(160L)
            .withEndAction {
                if (generation == uiGeneration) {
                    compactPill.visibility = View.GONE
                    compactPill.alpha = 1f
                    compactPill.scaleX = 1f
                    compactPill.scaleY = 1f
                }
            }
            .start()
    }

    private fun applyCompactMargins() {
        val params = compactPill.layoutParams as? FrameLayout.LayoutParams ?: return
        params.leftMargin = panelContext.dp(12f) + insets.left
        params.rightMargin = panelContext.dp(12f) + insets.right
        params.bottomMargin = panelContext.dp(56f) + insets.bottom
        compactPill.layoutParams = params
    }

    private fun updateAnchoredViews() {
        if (isDestroyed) return
        val browser = panel
        if (browser != null && browser.chromeBottom() > 0) {
            gadget.setTopClearance(browser.chromeBottom() + panelContext.dp(12f))
        }
        if (gadget.visibility == View.VISIBLE && !gadget.isDragging) {
            gadget.park(gadget.corner, animate = false)
        }
    }

    private fun setHostAccessible(accessible: Boolean) {
        hostContent.importantForAccessibility = if (accessible) {
            View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        } else {
            View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
    }

    private fun displayDomain(url: String?): String {
        return runCatching { Uri.parse(url).host }.getOrNull()
            ?.lowercase(Locale.ROOT)
            ?.trimEnd('.')
            ?.takeIf { it.isNotBlank() }
            ?: panelContext.getString(R.string.browser_domain_fallback)
    }

    private fun refreshTimer() {
        val currentTimer = timer
        if (sessionId == null || currentTimer == null) {
            currentTimer?.stop()
            return
        }
        val qualifies = WebbyTimerPolicy.qualifies(
            mode = activeTimerConfig.mode,
            appResumed = activityResumed,
            deviceInteractive = deviceIsInteractive(),
            state = stateMachine.state,
            pageLoading = pageLoading,
            pauseWhenMinimized = activeTimerConfig.pauseWhenMinimized,
            pauseWhenLoading = activeTimerConfig.pauseWhenLoading,
        )
        currentTimer.setRunning(qualifies)
    }

    private fun deviceIsInteractive(): Boolean {
        val interactive = powerManager?.isInteractive ?: true
        val locked = keyguardManager?.isKeyguardLocked ?: false
        return interactive && !locked
    }

    private fun publishTimerTick() {
        if (sessionId == null) return
        val currentTimer = timer ?: return
        val snapshot = currentTimer.snapshot()
        updateTimerViews(snapshot)
        if (snapshot.completed && !timerCompleted) {
            timerCompleted = true
            callbacks.onTimerTick(sessionId ?: return, snapshot)
            return
        }
        if (snapshot.secondsSpent != lastTimerSecond) {
            lastTimerSecond = snapshot.secondsSpent
            callbacks.onTimerTick(sessionId ?: return, snapshot)
        }
    }

    private fun updateTimerViews(snapshot: SessionTimerSnapshot) {
        val label = formatTimer(snapshot)
        val description = panelContext.getString(
            R.string.timer_description,
            snapshot.secondsSpent,
            snapshot.secondsRequired,
        )
        panel?.setTimer(label, description, snapshot.completed)
        compactTimer.text = label
        compactTimer.contentDescription = description
    }

    private fun formatTimer(snapshot: SessionTimerSnapshot): String {
        val minutes = snapshot.secondsSpent / 60
        val seconds = snapshot.secondsSpent % 60
        return panelContext.getString(R.string.timer_format, minutes, seconds)
    }

    private fun publish() {
        val snapshot = snapshot()
        callbacks.onStateChanged(snapshot)
        host.onStateChanged(snapshot)
    }

    private fun GadgetCorner.toGadgetCorner(): WebbyGadgetView.Corner {
        return when (this) {
            GadgetCorner.TOP_RIGHT -> WebbyGadgetView.Corner.TOP_RIGHT
            GadgetCorner.BOTTOM_RIGHT -> WebbyGadgetView.Corner.BOTTOM_RIGHT
        }
    }

    private fun WebbyGadgetView.Corner.toConfigCorner(): GadgetCorner {
        return when (this) {
            WebbyGadgetView.Corner.TOP_RIGHT -> GadgetCorner.TOP_RIGHT
            WebbyGadgetView.Corner.BOTTOM_RIGHT -> GadgetCorner.BOTTOM_RIGHT
        }
    }

    private companion object {
        const val TAG = "WebbyAndroid"
        const val TIMER_TICK_MILLIS = 500L
    }
}
