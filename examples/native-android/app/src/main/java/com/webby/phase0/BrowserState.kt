package com.webby.phase0

import java.util.Locale

enum class BrowserState {
    IDLE,
    EVALUATING,
    BLOCKED,
    EXTERNAL,
    OPENING,
    LOADING,
    EXPANDED,
    COMPACT,
    DRAGGING,
    ERROR,
    CLOSING,
}

/**
 * Explicit browser lifecycle. Animation callbacks never drive this machine.
 */
class BrowserStateMachine(
    private val onTransition: (from: BrowserState, to: BrowserState, detail: String) -> Unit,
) {
    var state: BrowserState = BrowserState.IDLE
        private set

    private val allowedTransitions: Map<BrowserState, Set<BrowserState>> = mapOf(
        BrowserState.IDLE to setOf(BrowserState.EVALUATING),
        BrowserState.EVALUATING to setOf(
            BrowserState.BLOCKED,
            BrowserState.EXTERNAL,
            BrowserState.OPENING,
        ),
        BrowserState.BLOCKED to setOf(BrowserState.IDLE),
        BrowserState.EXTERNAL to setOf(BrowserState.IDLE),
        BrowserState.OPENING to setOf(
            BrowserState.LOADING,
            BrowserState.EXPANDED,
            BrowserState.ERROR,
            BrowserState.CLOSING,
        ),
        BrowserState.LOADING to setOf(
            BrowserState.EXPANDED,
            BrowserState.ERROR,
            BrowserState.CLOSING,
        ),
        BrowserState.EXPANDED to setOf(
            BrowserState.COMPACT,
            BrowserState.DRAGGING,
            BrowserState.ERROR,
            BrowserState.CLOSING,
        ),
        BrowserState.COMPACT to setOf(
            BrowserState.EXPANDED,
            BrowserState.CLOSING,
        ),
        BrowserState.DRAGGING to setOf(BrowserState.EXPANDED),
        BrowserState.ERROR to setOf(
            BrowserState.LOADING,
            BrowserState.CLOSING,
        ),
        BrowserState.CLOSING to setOf(BrowserState.IDLE),
    )

    @Synchronized
    fun transition(next: BrowserState, detail: String = ""): Boolean {
        if (next == state) return false
        if (next !in allowedTransitions.getValue(state)) {
            TestHookBridge.event(
                "transition_rejected",
                mapOf(
                    "from" to state.name.lowercase(Locale.ROOT),
                    "to" to next.name.lowercase(Locale.ROOT),
                    "detail" to detail,
                ),
            )
            onTransition(state, next, "rejected: $detail".trim())
            return false
        }
        val previous = state
        state = next
        TestHookBridge.transition(
            previous.name.lowercase(Locale.ROOT),
            next.name.lowercase(Locale.ROOT),
            detail,
        )
        onTransition(previous, next, detail)
        return true
    }

    fun displayName(): String = state.name.lowercase(Locale.ROOT)
}

fun BrowserState.displayName(): String = name.lowercase(Locale.ROOT)

/**
 * Regression guard for BUG-0002: the gadget accepts input only in interactive browser states.
 */
fun BrowserState.allowsGadgetInput(): Boolean {
    return this == BrowserState.EXPANDED || this == BrowserState.DRAGGING
}
