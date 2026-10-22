package com.webby.phase0

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StateFuzzTest {

    @Test
    fun randomActionsNeverCorruptTheStateMachine() {
        val seed = System.getProperty("webby.fuzzSeed")?.toLongOrNull() ?: 20261021L
        val random = Random(seed)
        val states = BrowserState.entries.toTypedArray()
        val state = BrowserStateMachine { _, _, _ -> }

        repeat(10_000) { index ->
            val before = state.state
            val next = states[random.nextInt(states.size)]
            val accepted = state.transition(next, "fuzz case $index")

            if (accepted) {
                assertEquals(
                    "seed=$seed case=$index accepted transition did not apply",
                    next,
                    state.state,
                )
            } else {
                assertEquals(
                    "seed=$seed case=$index rejected transition mutated state",
                    before,
                    state.state,
                )
            }
            assertTrue(
                "seed=$seed case=$index state left the enum",
                state.state in states,
            )
        }
    }

    @Test
    fun gadgetInputIsOnlyEnabledInInteractiveStates() {
        BrowserState.entries.forEach { state ->
            val expected = state == BrowserState.EXPANDED || state == BrowserState.DRAGGING
            assertEquals(
                "BUG-0002 regression: input gating wrong for $state",
                expected,
                state.allowsGadgetInput(),
            )
        }
    }

    @Test
    fun closeIsAlwaysReachableFromAnActiveSession() {
        val state = BrowserStateMachine { _, _, _ -> }
        state.transition(BrowserState.EVALUATING)
        state.transition(BrowserState.OPENING)
        state.transition(BrowserState.LOADING)
        state.transition(BrowserState.EXPANDED)

        assertTrue(state.transition(BrowserState.CLOSING))
        assertFalse(state.transition(BrowserState.CLOSING))
        assertTrue(state.transition(BrowserState.IDLE))
        assertFalse(state.transition(BrowserState.CLOSING))
        assertEquals(BrowserState.IDLE, state.state)
    }
}
