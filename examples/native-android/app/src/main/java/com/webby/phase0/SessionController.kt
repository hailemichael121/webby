package com.webby.phase0

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.webby.sdk.SessionTimer
import com.webby.sdk.SessionTimerSnapshot
import com.webby.sdk.WebbyClock
import com.webby.sdk.WebbyCloseReason
import com.webby.sdk.WebbySessionResult
import com.webby.sdk.config.TimerConfig
import java.util.Locale
import java.util.UUID
import kotlin.math.max

/**
 * Phase 0 session owner. Host-state preservation is delegated to [HostLifecycle]; the browser
 * state machine is the only source of session truth, not animation callbacks.
 */
class SessionController(
    private val activity: Activity,
    private val root: FrameLayout,
    private val hostContent: View,
    private val stateLabel: TextView,
    private val sessionLabel: TextView,
    private val hostLifecycle: HostLifecycle,
    private val timerConfig: TimerConfig,
) {
    private val stateMachine = BrowserStateMachine(::handleTransition)
    private val gadget = GadgetView(activity)
    private val compactPill: View
    private val compactDomain: TextView
    private val compactTimer: TextView

    private var panel: BrowserPanel? = null
    private var insets = WindowInsetsPx()
    private var sessionId: String? = null
    private var browserUrl: String? = null
    private var savedHostState: HostState? = null
    private var pendingCloseReason: SessionCloseReason? = null
    private var sessionStartedAt = 0L
    private var hostRestoreDone = true
    private var activityResumed = true
    private var timerCompleted = false
    private var lastTimerSecond = -1
    private var uiGeneration = 0
    private var isDestroyed = false
    private var blockedDialog: AlertDialog? = null
    private var askDialog: AlertDialog? = null
    private val timerClock = WebbyClock {
        TestHookBridge.nowMillis() ?: SystemClock.elapsedRealtime()
    }
    private var timer = SessionTimer(timerConfig.requiredSeconds, timerClock)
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
        stateLabel.text = activity.getString(R.string.state_format, stateMachine.state.displayName())

        gadget.id = R.id.webby_gadget
        gadget.listener = object : GadgetView.Listener {
            override fun onDragStarted() {
                if (stateMachine.state == BrowserState.EXPANDED) {
                    stateMachine.transition(BrowserState.DRAGGING, "host gadget drag")
                }
            }

            override fun onDragEnded(corner: GadgetView.Corner) {
                if (stateMachine.state == BrowserState.DRAGGING) {
                    stateMachine.transition(BrowserState.EXPANDED, "gadget snapped to ${corner.name.lowercase(Locale.ROOT)}")
                }
            }

            override fun onShowHostRequested() {
                minimize()
            }
        }
        root.addView(
            gadget,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        gadget.visibility = View.GONE
        gadget.isEnabled = false

        compactPill = LayoutInflater.from(activity).inflate(R.layout.view_compact_pill, root, false)
        compactDomain = compactPill.findViewById(R.id.compact_domain)
        compactTimer = compactPill.findViewById(R.id.compact_timer)
        root.addView(
            compactPill,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                activity.dp(56f),
                Gravity.BOTTOM or Gravity.END,
            ),
        )
        compactPill.visibility = View.GONE
        compactPill.setOnClickListener { expand() }
        compactPill.findViewById<View>(R.id.compact_expand).setOnClickListener { expand() }
        compactPill.findViewById<View>(R.id.compact_close).setOnClickListener {
            close(SessionCloseReason.CLOSED_BY_USER)
        }

        root.addOnLayoutChangeListener(layoutListener)
    }

    fun setInsets(newInsets: WindowInsetsPx) {
        insets = newInsets
        panel?.applyInsets(newInsets)
        gadget.updateInsets(newInsets)
        applyCompactMargins()
        updateAnchoredViews()
    }

    fun open(rawUrl: String) {
        if (isDestroyed) return
        if (stateMachine.state != BrowserState.IDLE) {
            Log.i(Phase0Log.TAG, "open ignored; state=${stateMachine.state.displayName()}")
            return
        }
        if (!stateMachine.transition(BrowserState.EVALUATING, "open requested")) return

        val decision = PrototypeRouter.evaluate(rawUrl)
        TestHookBridge.event(
            "route_decision",
            mapOf(
                "action" to decision.action.name.lowercase(Locale.ROOT),
                "reason" to decision.reason,
            ),
        )
        Log.i(
            Phase0Log.TAG,
            "route action=${decision.action} reason=${decision.reason}",
        )
        when (decision.action) {
            RouteAction.BLOCKED -> {
                browserUrl = rawUrl
                if (stateMachine.transition(BrowserState.BLOCKED, decision.reason)) {
                    showBlockedDialog(decision, initialRequest = true)
                }
            }

            RouteAction.EXTERNAL -> {
                if (stateMachine.transition(BrowserState.EXTERNAL, decision.reason)) {
                    handOffExternal(decision.normalizedUrl ?: rawUrl)
                    stateMachine.transition(BrowserState.IDLE, "external handoff complete")
                }
            }

            RouteAction.IN_APP -> {
                val url = decision.normalizedUrl ?: rawUrl
                if (stateMachine.transition(BrowserState.OPENING, "approved in-app route")) {
                    beginSession(url)
                }
            }

            RouteAction.ASK -> showAskDialog(decision, rawUrl)

            RouteAction.SYSTEM_AUTH -> {
                if (stateMachine.transition(BrowserState.EXTERNAL, decision.reason)) {
                    handOffExternal(decision.normalizedUrl ?: rawUrl)
                    stateMachine.transition(BrowserState.IDLE, "auth handoff complete")
                }
            }
        }
    }

    fun minimize() {
        if (isDestroyed) return
        if (stateMachine.state != BrowserState.EXPANDED) {
            Log.i(Phase0Log.TAG, "minimize ignored; state=${stateMachine.state.displayName()}")
            return
        }
        if (!stateMachine.transition(BrowserState.COMPACT, "browser minimized")) return
        val browser = panel ?: return
        val generation = ++uiGeneration
        val animate = animationsEnabled()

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
                .translationY(-activity.dpf(20f))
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

        compactDomain.text = displayDomain(browserUrl)
        showCompactPill(animate)
        Log.i(Phase0Log.TAG, "compact host visible; browser paused")
    }

    fun expand() {
        if (isDestroyed) return
        if (stateMachine.state != BrowserState.COMPACT) {
            Log.i(Phase0Log.TAG, "expand ignored; state=${stateMachine.state.displayName()}")
            return
        }
        val browser = panel ?: return
        if (!stateMachine.transition(BrowserState.EXPANDED, "browser expanded")) return
        val generation = ++uiGeneration
        val animate = animationsEnabled()

        hideCompactPill(animate, generation)
        browser.onResume()
        browser.visibility = View.VISIBLE
        browser.alpha = 1f
        setHostAccessible(false)

        val refreshedSnapshot = HostSnapshot.capture(hostContent)
        gadget.presentSnapshot(refreshedSnapshot, gadget.corner, animate)
        Log.i(Phase0Log.TAG, "snapshot refreshed for re-expand")

        if (animate) {
            browser.translationY = -max(root.height, 1).toFloat()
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
    }

    fun close(reason: SessionCloseReason) {
        if (isDestroyed) return
        val current = stateMachine.state
        if (current == BrowserState.IDLE || current == BrowserState.CLOSING) return

        val effectiveReason = if (current == BrowserState.ERROR && reason == SessionCloseReason.CLOSED_BY_USER) {
            SessionCloseReason.ERROR
        } else {
            reason
        }
        if (!stateMachine.transition(BrowserState.CLOSING, effectiveReason.name.lowercase(Locale.ROOT))) {
            return
        }
        pendingCloseReason = effectiveReason
        val generation = ++uiGeneration
        val animate = animationsEnabled()
        val browser = panel

        hostContent.visibility = View.VISIBLE
        setHostAccessible(true)
        restoreHostState()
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
                .translationY(-max(root.height, 1).toFloat())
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

    fun handleBackPressed(): Boolean {
        return when (stateMachine.state) {
            BrowserState.IDLE -> false
            BrowserState.EXPANDED -> {
                if (panel?.goBack() == true) {
                    true
                } else {
                    close(SessionCloseReason.CLOSED_BY_USER)
                    true
                }
            }
            BrowserState.COMPACT -> {
                close(SessionCloseReason.CLOSED_BY_USER)
                true
            }
            BrowserState.ERROR -> {
                close(SessionCloseReason.ERROR)
                true
            }
            BrowserState.OPENING,
            BrowserState.LOADING,
            -> {
                close(SessionCloseReason.CLOSED_BY_USER)
                true
            }
            else -> true
        }
    }

    fun onActivityPaused() {
        activityResumed = false
        if (stateMachine.state != BrowserState.COMPACT) {
            panel?.onPause()
        }
        refreshTimer()
    }

    fun onActivityResumed() {
        activityResumed = true
        if (stateMachine.state == BrowserState.EXPANDED ||
            stateMachine.state == BrowserState.LOADING ||
            stateMachine.state == BrowserState.ERROR ||
            stateMachine.state == BrowserState.OPENING
        ) {
            panel?.onResume()
        }
        refreshTimer()
    }

    fun onConfigurationChanged() {
        if (isDestroyed) return
        root.post {
            if (isDestroyed) return@post
            gadget.park(gadget.corner, animate = false)
            panel?.applyInsets(insets)
            applyCompactMargins()
            if (panel != null && stateMachine.state != BrowserState.COMPACT) {
                val refreshed = HostSnapshot.capture(hostContent)
                if (refreshed != null) {
                    gadget.presentSnapshot(refreshed, gadget.corner, animate = false)
                }
            }
        }
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        uiGeneration++
        timerHandler.removeCallbacks(timerTickRunnable)
        timer.stop()
        blockedDialog?.dismiss()
        blockedDialog = null
        root.removeOnLayoutChangeListener(layoutListener)
        gadget.listener = null
        gadget.cancelMotion()
        gadget.hideImmediately()
        gadget.clearSnapshot()

        val browser = panel
        panel = null
        if (browser != null) {
            if (browser.parent === root) root.removeView(browser)
            browser.destroy()
        }

        val id = sessionId
        if (id != null) {
            TestHookBridge.event(
                "session_end",
                mapOf(
                    "sessionId" to id,
                    "host" to displayDomain(browserUrl),
                    "reason" to SessionCloseReason.CLOSED_BY_APP.name.lowercase(Locale.ROOT),
                    "durationMs" to elapsed().toString(),
                ),
            )
            Log.i(
                Phase0Log.TAG,
                "session_end id=$id host=${displayDomain(browserUrl)} reason=${SessionCloseReason.CLOSED_BY_APP.name.lowercase(Locale.ROOT)} durationMs=${elapsed()}",
            )
        }
        sessionId = null
        browserUrl = null
    }

    private fun beginSession(url: String) {
        val hostState = hostLifecycle.beforeBrowserOpen()
        savedHostState = hostState
        hostRestoreDone = false
        sessionId = UUID.randomUUID().toString()
        browserUrl = url
        sessionStartedAt = clockMillis()
        resetTimer()
        val snapshot = HostSnapshot.capture(hostContent)
        TestHookBridge.event(
            "session_start",
            mapOf(
                "sessionId" to (sessionId ?: ""),
                "host" to displayDomain(url),
            ),
        )
        Log.i(
            Phase0Log.TAG,
            "session_start id=$sessionId host=${displayDomain(url)} snapshot=${snapshot?.width ?: 0}x${snapshot?.height ?: 0}",
        )

        val browser = BrowserPanel(activity, browserCallbacks)
        browser.applyInsets(insets)
        panel = browser
        root.addView(
            browser,
            root.indexOfChild(gadget),
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        compactPill.visibility = View.GONE
        setHostAccessible(false)
        gadget.presentSnapshot(snapshot, GadgetView.Corner.BOTTOM_RIGHT, animationsEnabled())

        val generation = ++uiGeneration
        val animate = animationsEnabled()
        if (animate) {
            browser.translationY = -max(root.height, 1).toFloat()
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

        if (stateMachine.transition(BrowserState.LOADING, "webview load started")) {
            browser.load(url)
        } else {
            Log.e(Phase0Log.TAG, "failed to enter LOADING from ${stateMachine.state}")
        }
        timerHandler.removeCallbacks(timerTickRunnable)
        timerHandler.post(timerTickRunnable)
    }

    private val browserCallbacks = object : BrowserPanel.Callbacks {
        override fun onMinimizeRequested() = minimize()

        override fun onCloseRequested() = close(SessionCloseReason.CLOSED_BY_USER)

        override fun onRetryRequested(url: String) {
            if (stateMachine.state != BrowserState.ERROR) return
            browserUrl = url
            if (stateMachine.transition(BrowserState.LOADING, "retry requested")) {
                panel?.load(url)
            }
        }

        override fun onPageStarted(url: String) {
            browserUrl = url
            TestHookBridge.event("page_started", mapOf("host" to displayDomain(url)))
            Log.i(Phase0Log.TAG, "page_started host=${displayDomain(url)}")
        }

        override fun onPageFinished(url: String) {
            browserUrl = url
            TestHookBridge.event("page_finished", mapOf("host" to displayDomain(url)))
            Log.i(Phase0Log.TAG, "page_finished host=${displayDomain(url)}")
            if (stateMachine.state == BrowserState.LOADING || stateMachine.state == BrowserState.OPENING) {
                stateMachine.transition(BrowserState.EXPANDED, "page finished")
            }
        }

        override fun onPageFailed(failedUrl: String, failure: BrowserPanel.PageFailure) {
            browserUrl = failedUrl
            TestHookBridge.event(
                "page_failed",
                mapOf(
                    "type" to failure.name.lowercase(Locale.ROOT),
                    "host" to displayDomain(failedUrl),
                ),
            )
            Log.i(Phase0Log.TAG, "page_failed type=${failure.name.lowercase(Locale.ROOT)} host=${displayDomain(failedUrl)}")
            if (stateMachine.state == BrowserState.LOADING ||
                stateMachine.state == BrowserState.OPENING ||
                stateMachine.state == BrowserState.EXPANDED
            ) {
                stateMachine.transition(BrowserState.ERROR, "page failed: ${failure.name.lowercase(Locale.ROOT)}")
            }
        }

        override fun onBlockedNavigation(decision: RouteDecision, isMainFrame: Boolean) {
            if (stateMachine.state == BrowserState.IDLE || stateMachine.state == BrowserState.CLOSING) return
            if (isMainFrame) {
                showBlockedDialog(decision, initialRequest = false)
            } else {
                Log.i(Phase0Log.TAG, "subframe navigation blocked: ${decision.reason}")
            }
        }

        override fun onExternalNavigation(decision: RouteDecision) {
            handOffExternal(decision.normalizedUrl ?: return)
        }
    }

    private fun finishClose() {
        if (isDestroyed) return
        val browser = panel
        panel = null
        if (browser != null) {
            if (browser.parent === root) root.removeView(browser)
            browser.onPause()
            browser.destroy()
        }
        gadget.hideImmediately()
        gadget.clearSnapshot()
        compactPill.visibility = View.GONE
        hostContent.visibility = View.VISIBLE
        setHostAccessible(true)

        val id = sessionId ?: "unknown"
        timer.stop()
        val snapshot = timer.snapshot()
        val reason = (pendingCloseReason ?: SessionCloseReason.CLOSED_BY_USER).toWebbyCloseReason()
        val resultReason = if (snapshot.completed && reason == WebbyCloseReason.CLOSED_BY_USER) {
            WebbyCloseReason.COMPLETED
        } else {
            reason
        }
        val result = WebbySessionResult.closed(
            sessionId = id,
            url = browserUrl ?: "",
            timer = snapshot,
            reason = resultReason,
        )
        TestHookBridge.event(
            "session_end",
            mapOf(
                "sessionId" to result.sessionId,
                "host" to displayDomain(result.url),
                "reason" to result.reason.wire,
                "durationMs" to elapsed().toString(),
                "secondsSpent" to result.secondsSpent.toString(),
                "secondsRequired" to result.secondsRequired.toString(),
                "completed" to result.completed.toString(),
            ),
        )
        Log.i(
            Phase0Log.TAG,
            "session_end id=${result.sessionId} host=${displayDomain(result.url)} reason=${result.reason.wire} durationMs=${elapsed()} seconds=${result.secondsSpent}/${result.secondsRequired} completed=${result.completed}",
        )
        sessionLabel.text = activity.getString(
            R.string.host_session_format,
            result.reason.wire,
            result.secondsSpent,
            result.secondsRequired,
        )
        sessionLabel.visibility = View.VISIBLE

        sessionId = null
        browserUrl = null
        savedHostState = null
        pendingCloseReason = null
        sessionStartedAt = 0L
        stateMachine.transition(BrowserState.IDLE, "close completed")
    }

    private fun restoreHostState() {
        if (hostRestoreDone) return
        val saved = savedHostState
        if (saved != null) {
            hostLifecycle.afterBrowserClosed(saved)
        }
        hostRestoreDone = true
    }

    private fun handOffExternal(url: String) {
        TestHookBridge.event(
            "external_handoff",
            mapOf("scheme" to (runCatching { Uri.parse(url).scheme }.getOrNull() ?: "")),
        )
        Log.i(Phase0Log.TAG, "external_handoff scheme=${runCatching { Uri.parse(url).scheme }.getOrNull()}")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            activity.startActivity(intent)
            Toast.makeText(activity, R.string.external_handoff, Toast.LENGTH_SHORT).show()
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.external_unavailable, Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(activity, R.string.external_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showBlockedDialog(decision: RouteDecision, initialRequest: Boolean) {
        if (blockedDialog?.isShowing == true) return
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.blocked_title)
            .setMessage(
                activity.getString(R.string.blocked_message) +
                    "\n\n" + decision.reason,
            )
            .setPositiveButton(R.string.blocked_go_back, null)
            .setCancelable(true)
            .create()
        dialog.setOnDismissListener {
            if (blockedDialog === dialog) blockedDialog = null
            if (initialRequest && !isDestroyed && stateMachine.state == BrowserState.BLOCKED) {
                stateMachine.transition(BrowserState.IDLE, "blocked dialog dismissed")
            }
        }
        blockedDialog = dialog
        dialog.show()
    }

    private fun showAskDialog(decision: RouteDecision, rawUrl: String) {
        if (askDialog?.isShowing == true) return
        val target = decision.normalizedUrl ?: rawUrl
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.ask_title)
            .setMessage(activity.getString(R.string.ask_message, displayDomain(target)))
            .setPositiveButton(R.string.ask_open) { _, _ ->
                if (!isDestroyed && stateMachine.state == BrowserState.EVALUATING) {
                    if (stateMachine.transition(BrowserState.EXTERNAL, "ask approved")) {
                        handOffExternal(target)
                        stateMachine.transition(BrowserState.IDLE, "external handoff complete")
                    }
                }
            }
            .setNegativeButton(R.string.ask_cancel, null)
            .setCancelable(true)
            .create()
        dialog.setOnDismissListener {
            if (askDialog === dialog) askDialog = null
            if (!isDestroyed && stateMachine.state == BrowserState.EVALUATING) {
                stateMachine.transition(BrowserState.IDLE, "ask dismissed")
            }
        }
        askDialog = dialog
        dialog.show()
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
        params.leftMargin = activity.dp(12f) + insets.left
        params.rightMargin = activity.dp(12f) + insets.right
        params.bottomMargin = activity.dp(56f) + insets.bottom
        compactPill.layoutParams = params
    }

    private fun updateAnchoredViews() {
        if (isDestroyed) return
        val browser = panel
        if (browser != null && browser.chromeBottom() > 0) {
            gadget.setTopClearance(browser.chromeBottom() + activity.dp(12f))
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
            ?: activity.getString(R.string.browser_domain_fallback)
    }

    private fun clockMillis(): Long = TestHookBridge.nowMillis() ?: SystemClock.elapsedRealtime()

    private fun elapsed(): Long {
        return if (sessionStartedAt == 0L) 0L else clockMillis() - sessionStartedAt
    }

    private fun handleTransition(from: BrowserState, to: BrowserState, detail: String) {
        val suffix = if (detail.isBlank()) "" else " detail=$detail"
        Log.i(
            Phase0Log.TAG,
            "state ${from.name.lowercase(Locale.ROOT)} -> ${to.name.lowercase(Locale.ROOT)}$suffix",
        )
        gadget.isEnabled = to.allowsGadgetInput()
        stateLabel.text = activity.getString(R.string.state_format, stateMachine.state.displayName())
        refreshTimer()
        publishTimerTick()
    }

    private fun resetTimer() {
        timer.stop()
        timer = SessionTimer(timerConfig.requiredSeconds, timerClock)
        timerCompleted = false
        lastTimerSecond = -1
    }

    private fun refreshTimer() {
        if (sessionId == null) {
            timer.stop()
            return
        }
        val qualifies = activityResumed && when (stateMachine.state) {
            BrowserState.EXPANDED,
            BrowserState.DRAGGING,
            -> true
            BrowserState.OPENING,
            BrowserState.LOADING,
            -> !timerConfig.pauseWhenLoading
            BrowserState.COMPACT -> !timerConfig.pauseWhenMinimized
            BrowserState.IDLE,
            BrowserState.EVALUATING,
            BrowserState.BLOCKED,
            BrowserState.EXTERNAL,
            BrowserState.ERROR,
            BrowserState.CLOSING,
            -> false
        }
        timer.setRunning(qualifies)
    }

    private fun publishTimerTick() {
        if (sessionId == null) return
        val snapshot = timer.snapshot()
        updateTimerViews(snapshot)
        if (snapshot.completed && !timerCompleted) {
            timerCompleted = true
            TestHookBridge.event(
                "timer_completed",
                mapOf(
                    "secondsSpent" to snapshot.secondsSpent.toString(),
                    "secondsRequired" to snapshot.secondsRequired.toString(),
                ),
            )
            Log.i(Phase0Log.TAG, "timer_completed seconds=${snapshot.secondsSpent}")
            return
        }
        if (snapshot.secondsSpent != lastTimerSecond) {
            lastTimerSecond = snapshot.secondsSpent
            TestHookBridge.event(
                "timer_tick",
                mapOf(
                    "secondsSpent" to snapshot.secondsSpent.toString(),
                    "secondsRequired" to snapshot.secondsRequired.toString(),
                    "paused" to snapshot.paused.toString(),
                ),
            )
        }
    }

    private fun updateTimerViews(snapshot: SessionTimerSnapshot) {
        val label = formatTimer(snapshot)
        val description = activity.getString(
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
        return activity.getString(R.string.timer_format, minutes, seconds)
    }

    private fun SessionCloseReason.toWebbyCloseReason(): WebbyCloseReason {
        return when (this) {
            SessionCloseReason.CLOSED_BY_USER -> WebbyCloseReason.CLOSED_BY_USER
            SessionCloseReason.CLOSED_BY_APP -> WebbyCloseReason.CLOSED_BY_APP
            SessionCloseReason.ERROR -> WebbyCloseReason.ERROR
            SessionCloseReason.BLOCKED -> WebbyCloseReason.BLOCKED
            SessionCloseReason.HANDED_OFF_EXTERNAL -> WebbyCloseReason.HANDED_OFF_EXTERNAL
            SessionCloseReason.HANDED_OFF_AUTH -> WebbyCloseReason.HANDED_OFF_AUTH
        }
    }

    private companion object {
        const val TIMER_TICK_MILLIS = 500L
    }
}
