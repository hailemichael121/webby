package com.webby.sdk

import com.webby.core.WebbyErrorCode
import java.time.Instant
import kotlin.reflect.KClass

enum class WebbyEventName(val wire: String) {
    OPENED("opened"),
    NAVIGATED("navigated"),
    TICK("tick"),
    COMPLETED("completed"),
    CLOSED("closed"),
    BLOCKED("blocked"),
    ERROR("error"),
    AUTH_RETURN("auth_return"),
    ;

    companion object {
        fun fromWire(value: String): WebbyEventName? = entries.firstOrNull { it.wire == value }
    }
}

sealed interface WebbyEvent {
    val name: WebbyEventName
    val sessionId: String?
    val timestamp: String
}

data class WebbyOpenedEvent(
    override val sessionId: String,
    val url: String,
    override val timestamp: String,
) : WebbyEvent {
    override val name: WebbyEventName = WebbyEventName.OPENED
}

data class WebbyNavigatedEvent(
    override val sessionId: String,
    val url: String,
    val isMainFrame: Boolean,
    override val timestamp: String,
) : WebbyEvent {
    override val name: WebbyEventName = WebbyEventName.NAVIGATED
}

data class WebbyTickEvent(
    override val sessionId: String,
    val secondsSpent: Int,
    val secondsRequired: Int,
    val paused: Boolean,
    override val timestamp: String,
) : WebbyEvent {
    override val name: WebbyEventName = WebbyEventName.TICK
}

data class WebbyCompletedEvent(
    override val sessionId: String,
    val result: WebbySessionResult,
    override val timestamp: String,
) : WebbyEvent {
    override val name: WebbyEventName = WebbyEventName.COMPLETED
}

data class WebbyClosedEvent(
    override val sessionId: String,
    val result: WebbySessionResult,
    override val timestamp: String,
) : WebbyEvent {
    override val name: WebbyEventName = WebbyEventName.CLOSED
}

data class WebbyBlockedEvent(
    override val sessionId: String,
    val url: String,
    val isMainFrame: Boolean,
    val reason: String,
    val errorCode: WebbyErrorCode,
    override val timestamp: String,
) : WebbyEvent {
    override val name: WebbyEventName = WebbyEventName.BLOCKED
}

data class WebbyErrorEvent(
    override val sessionId: String?,
    val code: WebbyErrorCode,
    val message: String,
    override val timestamp: String,
) : WebbyEvent {
    override val name: WebbyEventName = WebbyEventName.ERROR
}

data class WebbyAuthReturnEvent(
    override val sessionId: String,
    val callbackUrl: String,
    override val timestamp: String,
) : WebbyEvent {
    override val name: WebbyEventName = WebbyEventName.AUTH_RETURN
}

fun interface WebbyUnsubscribe {
    fun unsubscribe()
}

/**
 * Thread-safe typed event dispatcher.
 *
 * A listener failure is isolated from other listeners and from the browser
 * session. Production hosts remain responsible for reporting their own errors.
 */
class WebbyEventBus(
    private val clock: WebbyClock = SystemWebbyClock,
) {
    private data class Subscription(
        val eventClass: Class<out WebbyEvent>,
        val listener: (WebbyEvent) -> Unit,
    )

    private val lock = Any()
    private val subscriptions = ArrayList<Subscription>()

    fun nowIso8601(): String = Instant.ofEpochMilli(clock.nowMillis()).toString()

    fun <E : WebbyEvent> on(
        eventClass: KClass<E>,
        listener: (E) -> Unit,
    ): WebbyUnsubscribe {
        val subscription = Subscription(
            eventClass = eventClass.java,
            listener = { event -> listener(eventClass.java.cast(event)) },
        )
        synchronized(lock) {
            subscriptions += subscription
        }
        return WebbyUnsubscribe {
            synchronized(lock) {
                subscriptions.remove(subscription)
            }
        }
    }

    inline fun <reified E : WebbyEvent> on(
        noinline listener: (E) -> Unit,
    ): WebbyUnsubscribe {
        return on(E::class, listener)
    }

    fun onAny(listener: (WebbyEvent) -> Unit): WebbyUnsubscribe {
        val subscription = Subscription(WebbyEvent::class.java, listener)
        synchronized(lock) {
            subscriptions += subscription
        }
        return WebbyUnsubscribe {
            synchronized(lock) {
                subscriptions.remove(subscription)
            }
        }
    }

    fun emit(event: WebbyEvent) {
        val snapshot = synchronized(lock) {
            subscriptions.filter { it.eventClass.isInstance(event) }
        }
        for (subscription in snapshot) {
            try {
                subscription.listener(event)
            } catch (_: RuntimeException) {
                continue
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            subscriptions.clear()
        }
    }
}
