package com.webby.sdk

import com.webby.sdk.config.TimerConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTimerTest {

    @Test
    fun countsOnlyWhileRunning() {
        val clock = FakeClock()
        val timer = SessionTimer(10, clock)

        timer.start()
        clock.advance(1_000)
        assertEquals(1, timer.snapshot().secondsSpent)

        timer.pause()
        clock.advance(5_000)
        assertEquals(1, timer.snapshot().secondsSpent)
        assertTrue(timer.snapshot().paused)

        timer.start()
        clock.advance(500)
        assertEquals(1, timer.snapshot().secondsSpent)
        clock.advance(500)
        assertEquals(2, timer.snapshot().secondsSpent)
    }

    @Test
    fun completesExactlyAtTheBoundaryAndOnlyThen() {
        val clock = FakeClock()
        val timer = SessionTimer(10, clock)

        timer.start()
        clock.advance(9_999)
        assertFalse(timer.snapshot().completed)
        assertEquals(9, timer.snapshot().secondsSpent)

        clock.advance(1)
        assertTrue(timer.snapshot().completed)
        assertEquals(10, timer.snapshot().secondsSpent)
    }

    @Test
    fun pausedTimeDoesNotContributeToCompletion() {
        val clock = FakeClock()
        val timer = SessionTimer(10, clock)

        timer.start()
        clock.advance(9_000)
        timer.pause()
        clock.advance(60_000)
        assertFalse(timer.snapshot().completed)

        timer.start()
        clock.advance(1_000)
        assertTrue(timer.snapshot().completed)
    }

    @Test
    fun zeroRequiredSecondsCompletesImmediately() {
        val timer = SessionTimer(0, FakeClock())

        assertEquals(0, timer.snapshot().secondsSpent)
        assertTrue(timer.snapshot().completed)
        assertEquals(0, timer.snapshot().secondsRequired)
    }

    @Test
    fun clockRegressionNeverCreatesNegativeTime() {
        val clock = FakeClock(now = 10_000)
        val timer = SessionTimer(10, clock)

        timer.start()
        clock.now = 5_000
        assertEquals(0, timer.snapshot().secondsSpent)
        assertFalse(timer.snapshot().completed)

        clock.now = 11_000
        assertEquals(1, timer.snapshot().secondsSpent)
    }

    @Test
    fun longRunDoesNotDrift() {
        val clock = FakeClock()
        val timer = SessionTimer(86_400, clock)

        timer.start()
        repeat(86_400) {
            clock.advance(1_000)
        }

        assertEquals(86_400, timer.snapshot().secondsSpent)
        assertTrue(timer.snapshot().completed)
    }

    @Test
    fun stopAndRepeatedPauseAreIdempotent() {
        val clock = FakeClock()
        val timer = SessionTimer(10, clock)

        timer.start()
        clock.advance(2_000)
        timer.stop()
        timer.pause()
        timer.stop()
        clock.advance(10_000)

        assertEquals(2, timer.snapshot().secondsSpent)
        assertFalse(timer.isRunning)

        timer.start()
        timer.start()
        clock.advance(1_000)
        assertEquals(3, timer.snapshot().secondsSpent)
    }

    @Test
    fun timerConfigDrivesTheEngine() {
        val timer = SessionTimer.fromConfig(
            TimerConfig(
                requiredSeconds = 25,
                pauseWhenMinimized = false,
                pauseWhenLoading = true,
            ),
            FakeClock(),
        )

        assertEquals(25, timer.snapshot().secondsRequired)
    }

    private class FakeClock(var now: Long = 0L) : WebbyClock {
        override fun nowMillis(): Long = now

        fun advance(millis: Long) {
            now += millis
        }
    }
}
