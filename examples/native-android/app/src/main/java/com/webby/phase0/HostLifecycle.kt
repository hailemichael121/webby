package com.webby.phase0

/**
 * Phase 0 host cooperation. The host owns its state; Webby never serializes the host UI.
 */
data class HostState(
    val firstVisiblePosition: Int,
    val firstVisibleOffset: Int,
)

interface HostLifecycle {
    fun beforeBrowserOpen(): HostState
    fun afterBrowserClosed(state: HostState)

    companion object {
        val NO_OP: HostLifecycle = object : HostLifecycle {
            override fun beforeBrowserOpen(): HostState = HostState(0, 0)
            override fun afterBrowserClosed(state: HostState) = Unit
        }
    }
}

enum class SessionCloseReason {
    CLOSED_BY_USER,
    CLOSED_BY_APP,
    ERROR,
    BLOCKED,
    HANDED_OFF_EXTERNAL,
    HANDED_OFF_AUTH,
}

data class Phase0SessionResult(
    val sessionId: String,
    val url: String,
    val reason: SessionCloseReason,
)
