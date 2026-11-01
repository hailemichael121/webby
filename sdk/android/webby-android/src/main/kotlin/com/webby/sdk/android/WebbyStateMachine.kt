package com.webby.sdk.android

import java.util.Locale

/**
 * Explicit browser lifecycle. Animation callbacks never drive this machine.
 */
internal class WebbyStateMachine(
    private val onTransition: (from: WebbyAndroidSessionState, to: WebbyAndroidSessionState, detail: String) -> Unit,
) {
    var state: WebbyAndroidSessionState = WebbyAndroidSessionState.IDLE
        private set

    private val allowedTransitions: Map<WebbyAndroidSessionState, Set<WebbyAndroidSessionState>> = mapOf(
        WebbyAndroidSessionState.IDLE to setOf(WebbyAndroidSessionState.EVALUATING),
        WebbyAndroidSessionState.EVALUATING to setOf(
            WebbyAndroidSessionState.BLOCKED,
            WebbyAndroidSessionState.EXTERNAL,
            WebbyAndroidSessionState.OPENING,
            WebbyAndroidSessionState.IDLE,
            WebbyAndroidSessionState.CLOSING,
        ),
        WebbyAndroidSessionState.BLOCKED to setOf(WebbyAndroidSessionState.IDLE),
        WebbyAndroidSessionState.EXTERNAL to setOf(WebbyAndroidSessionState.IDLE),
        WebbyAndroidSessionState.OPENING to setOf(
            WebbyAndroidSessionState.LOADING,
            WebbyAndroidSessionState.EXPANDED,
            WebbyAndroidSessionState.ERROR,
            WebbyAndroidSessionState.CLOSING,
        ),
        WebbyAndroidSessionState.LOADING to setOf(
            WebbyAndroidSessionState.EXPANDED,
            WebbyAndroidSessionState.ERROR,
            WebbyAndroidSessionState.CLOSING,
        ),
        WebbyAndroidSessionState.EXPANDED to setOf(
            WebbyAndroidSessionState.COMPACT,
            WebbyAndroidSessionState.DRAGGING,
            WebbyAndroidSessionState.ERROR,
            WebbyAndroidSessionState.CLOSING,
        ),
        WebbyAndroidSessionState.COMPACT to setOf(
            WebbyAndroidSessionState.EXPANDED,
            WebbyAndroidSessionState.CLOSING,
        ),
        WebbyAndroidSessionState.DRAGGING to setOf(WebbyAndroidSessionState.EXPANDED),
        WebbyAndroidSessionState.ERROR to setOf(
            WebbyAndroidSessionState.LOADING,
            WebbyAndroidSessionState.CLOSING,
        ),
        WebbyAndroidSessionState.CLOSING to setOf(WebbyAndroidSessionState.IDLE),
    )

    @Synchronized
    fun transition(next: WebbyAndroidSessionState, detail: String = ""): Boolean {
        if (next == state) return false
        if (next !in allowedTransitions.getValue(state)) {
            onTransition(state, next, "rejected: $detail".trim())
            return false
        }
        val previous = state
        state = next
        onTransition(previous, next, detail)
        return true
    }

    fun displayName(): String = state.name.lowercase(Locale.ROOT)
}
