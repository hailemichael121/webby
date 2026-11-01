package com.webby.sdk.android

import com.webby.sdk.config.TimerMode

/**
 * Pure qualifying-time rule for the Android controller.
 *
 * VISIBLE_TIME counts while the browser surface is visible and the app is
 * interactive, including a configured loading period. ACTIVE_VISIBLE requires
 * a loaded page, so it never counts during OPENING or LOADING.
 */
internal object WebbyTimerPolicy {
    fun qualifies(
        mode: TimerMode,
        appResumed: Boolean,
        deviceInteractive: Boolean,
        state: WebbyAndroidSessionState,
        pageLoading: Boolean,
        pauseWhenMinimized: Boolean,
        pauseWhenLoading: Boolean,
    ): Boolean {
        if (!appResumed || !deviceInteractive) return false
        if (pageLoading && (mode == TimerMode.ACTIVE_VISIBLE || pauseWhenLoading)) {
            return false
        }
        return when (state) {
            WebbyAndroidSessionState.EXPANDED,
            WebbyAndroidSessionState.DRAGGING,
            -> true
            WebbyAndroidSessionState.COMPACT -> !pauseWhenMinimized
            WebbyAndroidSessionState.OPENING,
            WebbyAndroidSessionState.LOADING,
            -> mode == TimerMode.VISIBLE_TIME && !pauseWhenLoading
            WebbyAndroidSessionState.IDLE,
            WebbyAndroidSessionState.EVALUATING,
            WebbyAndroidSessionState.BLOCKED,
            WebbyAndroidSessionState.EXTERNAL,
            WebbyAndroidSessionState.ERROR,
            WebbyAndroidSessionState.CLOSING,
            -> false
        }
    }
}
