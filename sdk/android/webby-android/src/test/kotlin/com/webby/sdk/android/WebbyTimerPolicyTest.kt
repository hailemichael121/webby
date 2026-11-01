package com.webby.sdk.android

import com.webby.sdk.config.TimerMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebbyTimerPolicyTest {

    @Test
    fun `background pauses even when the page is expanded`() {
        assertFalse(
            "timer must pause while the host app is backgrounded",
            qualifies(appResumed = false, state = WebbyAndroidSessionState.EXPANDED),
        )
    }

    @Test
    fun `device lock pauses even when the host is resumed`() {
        assertFalse(
            "timer must pause while the device is locked or the screen is off",
            qualifies(deviceInteractive = false, state = WebbyAndroidSessionState.EXPANDED),
        )
    }

    @Test
    fun `expanded and dragging are qualifying states`() {
        assertTrue(qualifies(state = WebbyAndroidSessionState.EXPANDED))
        assertTrue(qualifies(state = WebbyAndroidSessionState.DRAGGING))
    }

    @Test
    fun `compact honors pauseWhenMinimized`() {
        assertFalse(
            "compact state must pause when pauseWhenMinimized is enabled",
            qualifies(state = WebbyAndroidSessionState.COMPACT, pauseWhenMinimized = true),
        )
        assertTrue(
            "compact state may count when pauseWhenMinimized is disabled",
            qualifies(state = WebbyAndroidSessionState.COMPACT, pauseWhenMinimized = false),
        )
    }

    @Test
    fun `visible time can count during loading when configured`() {
        assertTrue(
            "VISIBLE_TIME with pauseWhenLoading=false must count during a load",
            qualifies(
                mode = TimerMode.VISIBLE_TIME,
                state = WebbyAndroidSessionState.LOADING,
                pauseWhenLoading = false,
            ),
        )
        assertFalse(
            "VISIBLE_TIME with pauseWhenLoading=true must pause during a load",
            qualifies(
                mode = TimerMode.VISIBLE_TIME,
                state = WebbyAndroidSessionState.LOADING,
                pauseWhenLoading = true,
            ),
        )
    }

    @Test
    fun `subsequent page load pauses expanded and dragging sessions`() {
        assertFalse(
            "ACTIVE_VISIBLE must pause during a subsequent load",
            qualifies(
                state = WebbyAndroidSessionState.EXPANDED,
                pageLoading = true,
                pauseWhenLoading = true,
            ),
        )
        assertFalse(
            "VISIBLE_TIME must pause during a subsequent load when configured",
            qualifies(
                mode = TimerMode.VISIBLE_TIME,
                state = WebbyAndroidSessionState.DRAGGING,
                pageLoading = true,
                pauseWhenLoading = true,
            ),
        )
        assertTrue(
            "VISIBLE_TIME may continue through a subsequent load when configured",
            qualifies(
                mode = TimerMode.VISIBLE_TIME,
                state = WebbyAndroidSessionState.EXPANDED,
                pageLoading = true,
                pauseWhenLoading = false,
            ),
        )
        assertFalse(
            "ACTIVE_VISIBLE must not continue through a subsequent load",
            qualifies(
                mode = TimerMode.ACTIVE_VISIBLE,
                state = WebbyAndroidSessionState.EXPANDED,
                pageLoading = true,
                pauseWhenLoading = false,
            ),
        )
    }

    @Test
    fun `compact honors both minimized and loading pause`() {
        assertFalse(
            "compact must pause during a load when pauseWhenLoading is enabled",
            qualifies(
                mode = TimerMode.VISIBLE_TIME,
                state = WebbyAndroidSessionState.COMPACT,
                pageLoading = true,
                pauseWhenMinimized = false,
                pauseWhenLoading = true,
            ),
        )
        assertTrue(
            "compact may count during a load when both pause flags are disabled",
            qualifies(
                mode = TimerMode.VISIBLE_TIME,
                state = WebbyAndroidSessionState.COMPACT,
                pageLoading = true,
                pauseWhenMinimized = false,
                pauseWhenLoading = false,
            ),
        )
    }

    @Test
    fun `active visible time never counts before the page is loaded`() {
        assertFalse(
            "ACTIVE_VISIBLE must not count while opening even when pauseWhenLoading=false",
            qualifies(
                mode = TimerMode.ACTIVE_VISIBLE,
                state = WebbyAndroidSessionState.OPENING,
                pauseWhenLoading = false,
            ),
        )
        assertFalse(
            "ACTIVE_VISIBLE must not count while loading even when pauseWhenLoading=false",
            qualifies(
                mode = TimerMode.ACTIVE_VISIBLE,
                state = WebbyAndroidSessionState.LOADING,
                pauseWhenLoading = false,
            ),
        )
    }

    @Test
    fun `non-browsing states never count`() {
        val states = listOf(
            WebbyAndroidSessionState.IDLE,
            WebbyAndroidSessionState.EVALUATING,
            WebbyAndroidSessionState.BLOCKED,
            WebbyAndroidSessionState.EXTERNAL,
            WebbyAndroidSessionState.ERROR,
            WebbyAndroidSessionState.CLOSING,
        )
        states.forEach { state ->
            assertFalse("state $state must never count", qualifies(state = state))
        }
    }

    private fun qualifies(
        mode: TimerMode = TimerMode.ACTIVE_VISIBLE,
        appResumed: Boolean = true,
        deviceInteractive: Boolean = true,
        state: WebbyAndroidSessionState,
        pageLoading: Boolean = false,
        pauseWhenMinimized: Boolean = true,
        pauseWhenLoading: Boolean = true,
    ): Boolean = WebbyTimerPolicy.qualifies(
        mode = mode,
        appResumed = appResumed,
        deviceInteractive = deviceInteractive,
        state = state,
        pageLoading = pageLoading,
        pauseWhenMinimized = pauseWhenMinimized,
        pauseWhenLoading = pauseWhenLoading,
    )
}
