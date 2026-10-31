package com.webby.sdk.android

import android.content.Context
import com.webby.core.PolicyDecision
import com.webby.core.WebbyAction
import com.webby.sdk.Webby
import com.webby.sdk.WebbyAuthReturnEvent
import com.webby.sdk.WebbyBlockedEvent
import com.webby.sdk.WebbyClock
import com.webby.sdk.WebbyCloseReason
import com.webby.sdk.WebbyCompletedEvent
import com.webby.sdk.WebbyClosedEvent
import com.webby.sdk.WebbyErrorEvent
import com.webby.sdk.WebbyEvent
import com.webby.sdk.WebbyEventBus
import com.webby.sdk.WebbyEventName
import com.webby.sdk.WebbyInitOptions
import com.webby.sdk.WebbyNavigatedEvent
import com.webby.sdk.WebbyOpenedEvent
import com.webby.sdk.WebbyOpenOptions
import com.webby.sdk.WebbySessionResult
import com.webby.sdk.WebbyTickEvent
import com.webby.sdk.WebbyUnsubscribe
import com.webby.sdk.config.GadgetCorner
import com.webby.sdk.config.ConfigLoader
import com.webby.sdk.config.WebbyConfig
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.KClass
import java.time.Instant
import java.util.UUID

/**
 * Android implementation of the public [Webby] contract.
 *
 * This class intentionally accepts a host and a materialized local config.
 * Initialization is local and non-blocking; remote configuration is not
 * consulted by the Android runtime.
 */
class AndroidWebby(
    context: Context,
    host: WebbyAndroidHost,
    config: WebbyConfig,
    clock: WebbyClock,
) : Webby {
    private val eventBus = WebbyEventBus(clock)
    private val authListeners = mutableListOf<(WebbyAuthReturnEvent) -> Unit>()
    private val completedSessions = mutableSetOf<String>()
    private val lock = Any()
    private val controller = WebbyAndroidController(
        context = context.applicationContext,
        host = host,
        policy = com.webby.core.PolicyEngine(config.toPolicyConfig()),
        timerConfig = config.timer,
        clock = clock,
        callbacks = ControllerCallbacks(),
    )

    private var initialized = false
    private var pendingOpen: Continuation<WebbySessionResult>? = null
    private var pendingSessionId: String? = null

    override suspend fun init(options: WebbyInitOptions) {
        require(options.appKey.isNotBlank()) { "appKey must not be blank" }
        options.configJson?.let { json ->
            configure(ConfigLoader.parseConfigOrFallback(json).config)
        }
        synchronized(lock) {
            initialized = true
        }
    }

    /** Applies a validated local configuration without performing network I/O. */
    fun configure(config: WebbyConfig) {
        controller.configure(
            policy = com.webby.core.PolicyEngine(config.toPolicyConfig()),
            timerConfig = config.timer,
            gadgetConfig = config.gadget,
        )
    }

    override suspend fun open(
        url: String,
        options: WebbyOpenOptions?,
    ): WebbySessionResult {
        check(initialized) { "Webby.init() must complete before open()" }
        return suspendCoroutine { continuation ->
            val sessionId = UUID.randomUUID().toString()
            val decision = controller.open(
                rawUrl = url,
                requestedSessionId = sessionId,
                sessionTimerConfig = options?.timer?.let { timerOptions ->
                    val base = controller.timerConfigSnapshot()
                    base.copy(
                        requiredSeconds = timerOptions.requiredSeconds ?: base.requiredSeconds,
                        pauseWhenMinimized = timerOptions.pauseWhenMinimized
                            ?: base.pauseWhenMinimized,
                    )
                },
            )
            val normalized = decision.normalizedUrl ?: url
            when (decision.action) {
                WebbyAction.IN_APP -> {
                    synchronized(lock) {
                        check(pendingOpen == null) { "only one Webby session may be open" }
                        pendingOpen = continuation
                        pendingSessionId = sessionId
                    }
                    emitOpened(sessionId, normalized)
                }
                WebbyAction.EXTERNAL -> continuation.resume(
                    WebbySessionResult.handoff(
                        sessionId,
                        normalized,
                        WebbyCloseReason.HANDED_OFF_EXTERNAL,
                    ),
                )
                WebbyAction.SYSTEM_AUTH -> continuation.resume(
                    WebbySessionResult.handoff(
                        sessionId,
                        normalized,
                        WebbyCloseReason.HANDED_OFF_AUTH,
                    ),
                )
                WebbyAction.BLOCK,
                WebbyAction.ASK,
                -> continuation.resume(
                    WebbySessionResult(
                        sessionId = sessionId,
                        url = normalized,
                        secondsSpent = 0,
                        secondsRequired = 0,
                        completed = false,
                        leftEarly = false,
                        reason = WebbyCloseReason.BLOCKED,
                    ),
                )
            }
        }
    }

    override suspend fun close() {
        controller.close()
    }

    override suspend fun minimize() {
        controller.minimize()
    }

    override suspend fun expand() {
        controller.expand()
    }

    override suspend fun setGadgetPosition(corner: GadgetCorner) {
        controller.setGadgetPosition(corner)
    }

    override suspend fun isOpen(): Boolean {
        return controller.snapshot().state != WebbyAndroidSessionState.IDLE
    }

    /** Forwards the host activity entering the foreground to the WebView. */
    fun onHostResume() = controller.onResume()

    /** Forwards the host activity leaving the foreground to the WebView. */
    fun onHostPause() = controller.onPause()

    /** Synchronously tears down the browser when the host is permanently destroyed. */
    fun onHostDestroy() = controller.close()

    override fun <E : WebbyEvent> on(
        eventClass: KClass<E>,
        listener: (E) -> Unit,
    ): WebbyUnsubscribe = eventBus.on(eventClass, listener)

    override fun onAuthReturn(listener: (WebbyAuthReturnEvent) -> Unit): WebbyUnsubscribe {
        synchronized(lock) {
            authListeners += listener
        }
        return WebbyUnsubscribe {
            synchronized(lock) {
                authListeners.remove(listener)
            }
        }
    }

    /** Internal bridge subscription used by framework-native adapters. */
    internal fun onAnyForBridge(listener: (WebbyEvent) -> Unit): WebbyUnsubscribe =
        eventBus.onAny(listener)

    private inner class ControllerCallbacks : WebbyAndroidController.Callbacks {
        override fun onStateChanged(snapshot: WebbyAndroidSessionSnapshot) = Unit

        override fun onNavigationHandoff(decision: PolicyDecision, isMainFrame: Boolean) {
            if (isMainFrame && decision.action == WebbyAction.SYSTEM_AUTH) {
                emitError(null, "AUTH_HANDOFF_PENDING", "Authentication was handed off to the system.")
            }
        }

        override fun onNavigationBlocked(decision: PolicyDecision, isMainFrame: Boolean) {
            if (!isMainFrame) return
            val id = pendingSessionId ?: return
            eventBus.emit(
                WebbyBlockedEvent(
                    sessionId = id,
                    url = decision.normalizedUrl.orEmpty(),
                    isMainFrame = true,
                    reason = decision.reason.wire,
                    errorCode = decision.errorCode ?: com.webby.core.WebbyErrorCode.BLOCKED_BY_POLICY,
                    timestamp = now(),
                ),
            )
        }

        override fun onNavigationCompleted(url: String, isMainFrame: Boolean) {
            if (!isMainFrame) return
            val id = pendingSessionId ?: return
            eventBus.emit(WebbyNavigatedEvent(id, url, true, now()))
        }

        override fun onPageError(url: String, ssl: Boolean) {
            emitError(pendingSessionId, if (ssl) "SSL_ERROR" else "PAGE_ERROR", "The page could not be loaded.")
            controller.close(WebbyCloseReason.ERROR)
        }

        override fun onTimerTick(sessionId: String, snapshot: com.webby.sdk.SessionTimerSnapshot) {
            eventBus.emit(
                WebbyTickEvent(
                    sessionId = sessionId,
                    secondsSpent = snapshot.secondsSpent,
                    secondsRequired = snapshot.secondsRequired,
                    paused = snapshot.paused,
                    timestamp = now(),
                ),
            )
            if (snapshot.completed) {
                synchronized(lock) {
                    if (!completedSessions.add(sessionId)) return
                }
                val result = WebbySessionResult(
                    sessionId = sessionId,
                    url = controller.snapshot().url.orEmpty(),
                    secondsSpent = snapshot.secondsSpent,
                    secondsRequired = snapshot.secondsRequired,
                    completed = true,
                    leftEarly = false,
                    reason = WebbyCloseReason.COMPLETED,
                )
                eventBus.emit(WebbyCompletedEvent(sessionId, result, now()))
            }
        }

        override fun onSessionClosed(result: WebbySessionResult) {
            eventBus.emit(WebbyClosedEvent(result.sessionId, result, now()))
            synchronized(lock) {
                pendingOpen?.resume(result)
                pendingOpen = null
                pendingSessionId = null
                completedSessions.remove(result.sessionId)
            }
        }
    }

    private fun emitOpened(sessionId: String, url: String) {
        eventBus.emit(WebbyOpenedEvent(sessionId, url, now()))
    }

    private fun emitError(sessionId: String?, code: String, message: String) {
        // The shared error enum is intentionally stable; unknown platform
        // failures use the generic navigation error code.
        eventBus.emit(
            WebbyErrorEvent(
                sessionId = sessionId,
                code = com.webby.core.WebbyErrorCode.NAVIGATION_FAILED,
                message = message,
                timestamp = now(),
            ),
        )
    }

    private fun now(): String = eventBus.nowIso8601()

}
