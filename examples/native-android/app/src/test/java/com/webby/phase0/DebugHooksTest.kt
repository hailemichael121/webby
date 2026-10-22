package com.webby.phase0

import com.webby.phase0.debug.Phase0DebugHooks
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DebugHooksTest {

    @Before
    fun setUp() {
        Phase0DebugHooks.reset()
    }

    @After
    fun tearDown() {
        Phase0DebugHooks.reset()
    }

    @Test
    fun acceptedAndRejectedTransitionsAreRecorded() {
        val machine = BrowserStateMachine { _, _, _ -> }
        assertTrue(machine.transition(BrowserState.EVALUATING, "test open"))
        assertFalse(machine.transition(BrowserState.EXPANDED, "illegal"))

        val transitions = Phase0DebugHooks.transitions()
        assertEquals(1, transitions.size)
        assertEquals("evaluating", transitions.single().fields["to"])
        assertEquals("evaluating", Phase0DebugHooks.currentState())

        val rejected = Phase0DebugHooks.eventsNamed("transition_rejected")
        assertEquals(1, rejected.size)
        assertEquals("illegal", rejected.single().fields["detail"])
    }

    @Test
    fun failureInjectionIsSingleUse() {
        Phase0DebugHooks.setForcedPageFailure("OFFLINE")
        assertEquals("OFFLINE", Phase0DebugHooks.forcedPageFailure("https://example.com/"))
        assertNull(Phase0DebugHooks.forcedPageFailure("https://example.com/"))
    }

    @Test
    fun fakeClockIsOptIn() {
        assertNull(Phase0DebugHooks.nowMillis())
        Phase0DebugHooks.setNowMillis(1_234L)
        assertEquals(1_234L, Phase0DebugHooks.nowMillis())
    }
}
