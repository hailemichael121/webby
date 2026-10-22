package com.webby.phase0

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserStateMachineTest {

    private fun machine(events: MutableList<String> = mutableListOf()): BrowserStateMachine {
        return BrowserStateMachine { from, to, detail ->
            events += "${from.name}->${to.name}:$detail"
        }
    }

    @Test
    fun fullBrowserLifecycleFollowsExplicitTransitions() {
        val events = mutableListOf<String>()
        val state = machine(events)

        assertTrue(state.transition(BrowserState.EVALUATING))
        assertTrue(state.transition(BrowserState.OPENING))
        assertTrue(state.transition(BrowserState.LOADING))
        assertTrue(state.transition(BrowserState.EXPANDED))
        assertTrue(state.transition(BrowserState.COMPACT))
        assertTrue(state.transition(BrowserState.EXPANDED))
        assertTrue(state.transition(BrowserState.DRAGGING))
        assertTrue(state.transition(BrowserState.EXPANDED))
        assertTrue(state.transition(BrowserState.CLOSING))
        assertTrue(state.transition(BrowserState.IDLE))

        assertEquals(BrowserState.IDLE, state.state)
        assertEquals(10, events.size)
    }

    @Test
    fun errorAndRetryPathIsAllowed() {
        val state = machine()
        state.transition(BrowserState.EVALUATING)
        state.transition(BrowserState.OPENING)
        state.transition(BrowserState.LOADING)
        assertTrue(state.transition(BrowserState.ERROR))
        assertTrue(state.transition(BrowserState.LOADING))
        assertTrue(state.transition(BrowserState.EXPANDED))
        assertTrue(state.transition(BrowserState.CLOSING))
        assertTrue(state.transition(BrowserState.IDLE))
    }

    @Test
    fun closeIsIdempotentAndRejectedAfterIdle() {
        val state = machine()
        state.transition(BrowserState.EVALUATING)
        state.transition(BrowserState.OPENING)
        state.transition(BrowserState.LOADING)
        state.transition(BrowserState.EXPANDED)
        assertTrue(state.transition(BrowserState.CLOSING))
        assertFalse(state.transition(BrowserState.CLOSING))
        assertTrue(state.transition(BrowserState.IDLE))
        assertFalse(state.transition(BrowserState.IDLE))
        assertFalse(state.transition(BrowserState.CLOSING))
        assertEquals(BrowserState.IDLE, state.state)
    }

    @Test
    fun invalidTransitionsDoNotMutateStateAndAreReported() {
        val events = mutableListOf<String>()
        val state = machine(events)

        assertFalse(state.transition(BrowserState.EXPANDED))
        assertEquals(BrowserState.IDLE, state.state)
        assertTrue(events.single().contains("rejected"))

        state.transition(BrowserState.EVALUATING)
        state.transition(BrowserState.BLOCKED)
        assertFalse(state.transition(BrowserState.EXPANDED))
        assertEquals(BrowserState.BLOCKED, state.state)
    }

    @Test
    fun draggingOnlyReturnsToExpanded() {
        val state = machine()
        state.transition(BrowserState.EVALUATING)
        state.transition(BrowserState.OPENING)
        state.transition(BrowserState.LOADING)
        state.transition(BrowserState.EXPANDED)
        state.transition(BrowserState.DRAGGING)

        assertFalse(state.transition(BrowserState.COMPACT))
        assertFalse(state.transition(BrowserState.CLOSING))
        assertEquals(BrowserState.DRAGGING, state.state)
        assertTrue(state.transition(BrowserState.EXPANDED))
    }
}
