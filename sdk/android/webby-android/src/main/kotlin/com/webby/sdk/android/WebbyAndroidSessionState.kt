package com.webby.sdk.android

import com.webby.sdk.config.GadgetCorner

/** Explicit presentation state; animation completion never changes this state. */
enum class WebbyAndroidSessionState {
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

/** Immutable state exposed to Android UI and adapter bridges. */
data class WebbyAndroidSessionSnapshot(
    val state: WebbyAndroidSessionState,
    val url: String? = null,
    val gadgetCorner: GadgetCorner = GadgetCorner.BOTTOM_RIGHT,
    val isMainFrameLoading: Boolean = false,
)
