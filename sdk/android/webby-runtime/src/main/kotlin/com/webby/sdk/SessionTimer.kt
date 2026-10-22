package com.webby.sdk

import com.webby.sdk.config.TimerConfig

fun interface WebbyClock {
    fun nowMillis(): Long
}

object SystemWebbyClock : WebbyClock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

object MonotonicWebbyClock : WebbyClock {
    override fun nowMillis(): Long = System.nanoTime() / 1_000_000L
}

data class SessionTimerSnapshot(
    val secondsSpent: Int,
    val secondsRequired: Int,
    val completed: Boolean,
    val running: Boolean,
) {
    val paused: Boolean
        get() = !running
}

/**
 * Qualifying-time engine driven by an injectable monotonic clock.
 *
 * It accumulates only while running, so background, minimize, loading, and
 * error pauses are explicit state changes rather than tick arithmetic. No tick
 * callback is scheduled here; the caller decides how often to sample.
 */
class SessionTimer(
    requiredSeconds: Int,
    private val clock: WebbyClock = MonotonicWebbyClock,
) {
    init {
        require(requiredSeconds >= 0) { "requiredSeconds must be non-negative" }
    }

    private val required = requiredSeconds
    private var accumulatedMillis = 0L
    private var runningSince: Long? = null

    val isRunning: Boolean
        get() = runningSince != null

    fun start() {
        if (runningSince != null) return
        runningSince = clock.nowMillis()
    }

    fun pause() {
        val since = runningSince ?: return
        accumulatedMillis += (clock.nowMillis() - since).coerceAtLeast(0L)
        runningSince = null
    }

    fun stop() = pause()

    fun setRunning(running: Boolean) {
        if (running) start() else pause()
    }

    fun snapshot(): SessionTimerSnapshot {
        val elapsed = elapsedMillis()
        return SessionTimerSnapshot(
            secondsSpent = (elapsed / 1_000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            secondsRequired = required,
            completed = elapsed >= required * 1_000L,
            running = runningSince != null,
        )
    }

    fun elapsedMillis(): Long {
        val running = runningSince
        val current = if (running == null) {
            accumulatedMillis
        } else {
            accumulatedMillis + (clock.nowMillis() - running).coerceAtLeast(0L)
        }
        return current
    }

    companion object {
        fun fromConfig(
            config: TimerConfig,
            clock: WebbyClock = MonotonicWebbyClock,
        ): SessionTimer {
            return SessionTimer(config.requiredSeconds, clock)
        }
    }
}
