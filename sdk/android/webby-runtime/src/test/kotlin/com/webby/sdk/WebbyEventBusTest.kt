package com.webby.sdk

import com.webby.core.WebbyErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebbyEventBusTest {

    @Test
    fun typedSubscriptionsReceiveOnlyTheirEventType() {
        val bus = WebbyEventBus(FakeClock())
        val ticks = ArrayList<WebbyTickEvent>()
        val errors = ArrayList<WebbyErrorEvent>()

        bus.on<WebbyTickEvent> { ticks += it }
        bus.on<WebbyErrorEvent> { errors += it }

        bus.emit(tick())
        bus.emit(error())

        assertEquals(1, ticks.size)
        assertEquals(1, errors.size)
        assertEquals(WebbyEventName.TICK, ticks.single().name)
        assertEquals(WebbyEventName.ERROR, errors.single().name)
    }

    @Test
    fun unsubscribeStopsDelivery() {
        val bus = WebbyEventBus(FakeClock())
        var calls = 0
        val unsubscribe = bus.on<WebbyTickEvent> { calls++ }

        bus.emit(tick())
        unsubscribe.unsubscribe()
        bus.emit(tick())

        assertEquals(1, calls)
    }

    @Test
    fun onAnyReceivesEveryEvent() {
        val bus = WebbyEventBus(FakeClock())
        val names = ArrayList<WebbyEventName>()
        bus.onAny { names += it.name }

        bus.emit(tick())
        bus.emit(error())

        assertEquals(listOf(WebbyEventName.TICK, WebbyEventName.ERROR), names)
    }

    @Test
    fun oneFailingListenerDoesNotBlockOthers() {
        val bus = WebbyEventBus(FakeClock())
        var delivered = false

        bus.on<WebbyTickEvent> { error("host listener failure") }
        bus.on<WebbyTickEvent> { delivered = true }

        bus.emit(tick())
        assertTrue(delivered)
    }

    @Test
    fun clearRemovesEverySubscription() {
        val bus = WebbyEventBus(FakeClock())
        var calls = 0
        bus.onAny { calls++ }
        bus.on<WebbyTickEvent> { calls++ }

        bus.clear()
        bus.emit(tick())

        assertEquals(0, calls)
    }

    @Test
    fun timestampsUseTheInjectedClock() {
        val bus = WebbyEventBus(FakeClock(1_700_000_000_000))

        assertEquals("2023-11-14T22:13:20Z", bus.nowIso8601())
    }

    @Test
    fun eventNamesHaveStableWireValues() {
        assertEquals(
            "auth_return",
            WebbyEventName.fromWire("auth_return")?.wire,
        )
        assertEquals(null, WebbyEventName.fromWire("unknown"))
    }

    private fun tick(): WebbyTickEvent {
        return WebbyTickEvent(
            sessionId = "session",
            secondsSpent = 1,
            secondsRequired = 10,
            paused = false,
            timestamp = "2026-10-22T00:00:00Z",
        )
    }

    private fun error(): WebbyErrorEvent {
        return WebbyErrorEvent(
            sessionId = null,
            code = WebbyErrorCode.CONFIG_INVALID,
            message = "Configuration is invalid.",
            timestamp = "2026-10-22T00:00:00Z",
        )
    }

    private class FakeClock(private val now: Long = 0L) : WebbyClock {
        override fun nowMillis(): Long = now
    }
}
