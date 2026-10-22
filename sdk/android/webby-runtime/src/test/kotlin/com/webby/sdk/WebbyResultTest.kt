package com.webby.sdk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WebbyResultTest {

    @Test
    fun closedResultCarriesTimerAndClosureReason() {
        val timer = SessionTimerSnapshot(
            secondsSpent = 4,
            secondsRequired = 10,
            completed = false,
            running = false,
        )

        val result = WebbySessionResult.closed(
            sessionId = "session",
            url = "https://example.com/",
            timer = timer,
            reason = WebbyCloseReason.CLOSED_BY_USER,
        )

        assertEquals(4, result.secondsSpent)
        assertEquals(10, result.secondsRequired)
        assertFalse(result.completed)
        assertTrue(result.leftEarly)
        assertEquals(WebbyCloseReason.CLOSED_BY_USER, result.reason)
    }

    @Test
    fun completedResultIsNotLeftEarly() {
        val timer = SessionTimerSnapshot(
            secondsSpent = 10,
            secondsRequired = 10,
            completed = true,
            running = false,
        )

        val result = WebbySessionResult.closed(
            sessionId = "session",
            url = "https://example.com/",
            timer = timer,
            reason = WebbyCloseReason.COMPLETED,
        )

        assertTrue(result.completed)
        assertFalse(result.leftEarly)
        assertEquals(WebbyCloseReason.COMPLETED, result.reason)
    }

    @Test
    fun appAndErrorClosuresAreNotMarkedAsLeftEarly() {
        val timer = SessionTimerSnapshot(
            secondsSpent = 2,
            secondsRequired = 10,
            completed = false,
            running = false,
        )

        listOf(WebbyCloseReason.CLOSED_BY_APP, WebbyCloseReason.ERROR).forEach { reason ->
            val result = WebbySessionResult.closed(
                sessionId = "session",
                url = "https://example.com/",
                timer = timer,
                reason = reason,
            )
            assertFalse(result.leftEarly)
        }
    }

    @Test
    fun handoffResultsHaveZeroTiming() {
        listOf(
            WebbyCloseReason.HANDED_OFF_EXTERNAL,
            WebbyCloseReason.HANDED_OFF_AUTH,
        ).forEach { reason ->
            val result = WebbySessionResult.handoff(
                sessionId = "session",
                url = "mailto:hello@example.com",
                reason = reason,
            )

            assertEquals(0, result.secondsSpent)
            assertEquals(0, result.secondsRequired)
            assertFalse(result.completed)
            assertFalse(result.leftEarly)
            assertTrue(result.reason.isHandoff)
        }
    }

    @Test
    fun handoffCannotCarryTimingOrCompletion() {
        assertThrows(IllegalArgumentException::class.java) {
            WebbySessionResult(
                sessionId = "session",
                url = "mailto:hello@example.com",
                secondsSpent = 1,
                secondsRequired = 0,
                completed = false,
                leftEarly = false,
                reason = WebbyCloseReason.HANDED_OFF_EXTERNAL,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WebbySessionResult(
                sessionId = "session",
                url = "mailto:hello@example.com",
                secondsSpent = 0,
                secondsRequired = 10,
                completed = false,
                leftEarly = false,
                reason = WebbyCloseReason.HANDED_OFF_AUTH,
            )
        }
    }

    @Test
    fun nonHandoffFactoryRejectsHandoffReason() {
        assertThrows(IllegalArgumentException::class.java) {
            WebbySessionResult.closed(
                sessionId = "session",
                url = "https://example.com/",
                timer = SessionTimerSnapshot(0, 10, false, false),
                reason = WebbyCloseReason.HANDED_OFF_EXTERNAL,
            )
        }
    }

    @Test
    fun handoffFactoryRejectsBrowserReason() {
        assertThrows(IllegalArgumentException::class.java) {
            WebbySessionResult.handoff(
                sessionId = "session",
                url = "https://example.com/",
                reason = WebbyCloseReason.CLOSED_BY_USER,
            )
        }
    }
}
