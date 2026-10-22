package com.webby.sdk.android

import com.webby.core.WebbyAction
import com.webby.sdk.Webby
import com.webby.sdk.WebbyEvent
import com.webby.sdk.WebbyEventBus
import com.webby.sdk.WebbyAuthReturnEvent
import com.webby.sdk.WebbyBlockedEvent
import com.webby.sdk.WebbyClosedEvent
import com.webby.sdk.WebbyCompletedEvent
import com.webby.sdk.WebbyErrorEvent
import com.webby.sdk.WebbyInitOptions
import com.webby.sdk.WebbyNavigatedEvent
import com.webby.sdk.WebbyOpenedEvent
import com.webby.sdk.WebbyOpenOptions
import com.webby.sdk.WebbySessionResult
import com.webby.sdk.WebbyTickEvent
import com.webby.sdk.WebbyUnsubscribe
import com.webby.sdk.config.GadgetCorner
import com.webby.sdk.config.WebbyEnvironment
import com.webby.sdk.config.ConfigLoader
import com.webby.sdk.WebbyTimerOptions
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine

/** Result sink used by framework-native bridge registrations. */
interface AndroidWebbyBridgeCallbacks {
    fun success(value: Any?)
    fun failure(code: String, message: String)
    fun event(name: String, payload: Map<String, Any?>)
}
/**
 * Framework-neutral method/event dispatcher for Android adapters.
 *
 * React Native, Capacitor, and Flutter bindings should translate their own
 * platform call envelopes into this dispatcher. No adapter is allowed to
 * evaluate URLs or instantiate a WebView independently.
 */
class AndroidWebbyBridge(
    private val webby: Webby,
) {
    private val eventSubscriptions = ArrayList<WebbyUnsubscribe>()

    fun attachEvents(callbacks: AndroidWebbyBridgeCallbacks) {
        detachEvents()
        val androidWebby = webby as? com.webby.sdk.android.AndroidWebby ?: return
        eventSubscriptions += androidWebby.onAnyForBridge { event ->
            callbacks.event(event.name.wire, event.toBridgePayload())
        }
    }

    fun detachEvents() {
        eventSubscriptions.forEach(WebbyUnsubscribe::unsubscribe)
        eventSubscriptions.clear()
    }

    fun call(
        method: String,
        arguments: Map<String, Any?>,
        callbacks: AndroidWebbyBridgeCallbacks,
    ) {
        suspendCall(callbacks) {
            when (method) {
                "init" -> {
                    val androidWebby = webby as? AndroidWebby
                    val configJson = arguments["configJson"] as? String
                    if (androidWebby != null && configJson != null) {
                        androidWebby.configure(ConfigLoader.parseConfigOrFallback(configJson).config)
                    }
                    webby.init(
                        WebbyInitOptions(
                            appKey = arguments["appKey"] as? String ?: "",
                            environment = WebbyEnvironment.fromWire(
                                arguments["environment"] as? String ?: "production",
                            ) ?: WebbyEnvironment.PRODUCTION,
                            configJson = configJson,
                        ),
                    )
                    callbacks.success(null)
                }
                "open" -> {
                    val url = arguments["url"] as? String
                        ?: return@suspendCall callbacks.failure("INVALID_URL", "A URL is required.")
                    callbacks.success(webby.open(url, parseOpenOptions(arguments["options"])).toBridgePayload())
                }
                "close" -> {
                    webby.close()
                    callbacks.success(null)
                }
                "minimize" -> {
                    webby.minimize()
                    callbacks.success(null)
                }
                "expand" -> {
                    webby.expand()
                    callbacks.success(null)
                }
                "setGadgetPosition" -> {
                    val corner = when (arguments["corner"] as? String) {
                        GadgetCorner.TOP_RIGHT.wire -> GadgetCorner.TOP_RIGHT
                        GadgetCorner.BOTTOM_RIGHT.wire -> GadgetCorner.BOTTOM_RIGHT
                        else -> return@suspendCall callbacks.failure(
                            "INVALID_ARGUMENT",
                            "The gadget corner is not supported.",
                        )
                    }
                    webby.setGadgetPosition(corner)
                    callbacks.success(null)
                }
                "isOpen" -> callbacks.success(webby.isOpen())
                else -> callbacks.failure(
                    "UNSUPPORTED_PLATFORM_FEATURE",
                    "The requested Webby method is not supported.",
                )
            }
        }
    }

    private fun <T> suspendCall(
        callbacks: AndroidWebbyBridgeCallbacks,
        block: suspend () -> T,
    ) {
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext

            override fun resumeWith(result: Result<T>) {
                result.onFailure {
                    callbacks.failure("NAVIGATION_FAILED", "The Webby operation failed.")
                }
            }
        })
    }

    private fun parseOpenOptions(value: Any?): WebbyOpenOptions? {
        val options = value as? Map<*, *> ?: return null
        val timer = options["timer"] as? Map<*, *>
        return WebbyOpenOptions(
            timer = timer?.let {
                WebbyTimerOptions(
                    requiredSeconds = (it["requiredSeconds"] as? Number)?.toInt(),
                    pauseWhenMinimized = it["pauseWhenMinimized"] as? Boolean,
                )
            },
            source = options["source"] as? String,
        )
    }
}

private fun WebbySessionResult.toBridgePayload(): Map<String, Any?> = mapOf(
    "sessionId" to sessionId,
    "url" to url,
    "secondsSpent" to secondsSpent,
    "secondsRequired" to secondsRequired,
    "completed" to completed,
    "leftEarly" to leftEarly,
    "reason" to reason.wire,
)
private fun WebbyEvent.toBridgePayload(): Map<String, Any?> = when (this) {
    is WebbyOpenedEvent -> mapOf("sessionId" to sessionId, "url" to url, "timestamp" to timestamp)
    is WebbyNavigatedEvent -> mapOf(
        "sessionId" to sessionId,
        "url" to url,
        "isMainFrame" to isMainFrame,
        "timestamp" to timestamp,
    )
    is WebbyTickEvent -> mapOf(
        "sessionId" to sessionId,
        "secondsSpent" to secondsSpent,
        "secondsRequired" to secondsRequired,
        "paused" to paused,
        "timestamp" to timestamp,
    )
    is WebbyCompletedEvent -> mapOf(
        "sessionId" to sessionId,
        "result" to result.toBridgePayload(),
        "timestamp" to timestamp,
    )
    is WebbyClosedEvent -> mapOf(
        "sessionId" to sessionId,
        "result" to result.toBridgePayload(),
        "timestamp" to timestamp,
    )
    is WebbyBlockedEvent -> mapOf(
        "sessionId" to sessionId,
        "url" to url,
        "isMainFrame" to isMainFrame,
        "reason" to reason,
        "errorCode" to errorCode.wire,
        "timestamp" to timestamp,
    )
    is WebbyErrorEvent -> mapOf(
        "sessionId" to sessionId,
        "code" to code.wire,
        "message" to message,
        "timestamp" to timestamp,
    )
    is WebbyAuthReturnEvent -> mapOf(
        "sessionId" to sessionId,
        "callbackUrl" to callbackUrl,
        "timestamp" to timestamp,
    )
}
