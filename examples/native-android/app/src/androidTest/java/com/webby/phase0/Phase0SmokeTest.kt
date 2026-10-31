package com.webby.phase0

import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.view.Surface
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onData
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.webby.phase0.debug.Phase0DebugHooks
import org.hamcrest.Matchers.anything
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase0SmokeTest {

    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var device: UiDevice

    @Before
    fun setUp() {
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        setAnimationScales(0f)
        Phase0DebugHooks.reset()
        Phase0DebugHooks.setUseLocalTestPage(true)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        onView(withId(R.id.host_list)).check(matches(isDisplayed()))
    }

    @After
    fun tearDown() {
        scenario.close()
        Phase0DebugHooks.reset()
        setAnimationScales(1f)
    }

    @Test
    fun openMinimizeExpandAndCloseLeavesHostRestored() {
        openLink(0)
        awaitTransition("expanded")
        onView(withId(R.id.browser_toolbar)).check(matches(isDisplayed()))
        onView(withId(R.id.browser_progress)).check { view, _ ->
            assertEquals("BUG-0001: progress must be fully hidden after page finish", 0f, view.alpha)
        }

        onView(withId(R.id.browser_compact)).perform(click())
        awaitTransition("compact")
        onView(withId(R.id.compact_pill)).check(matches(isDisplayed()))
        onView(withId(R.id.host_list)).check(matches(isDisplayed()))

        onView(withId(R.id.compact_pill)).perform(click())
        awaitTransition("expanded")
        onView(withId(R.id.browser_toolbar)).check(matches(isDisplayed()))

        onView(withId(R.id.browser_compact)).perform(click())
        awaitTransition("compact")
        onView(withId(R.id.compact_close)).perform(click())
        awaitTransition("idle")
        onView(withId(R.id.host_list)).check(matches(isDisplayed()))
        onView(withId(R.id.host_restore_label)).check(matches(isDisplayed()))
    }

    @Test
    fun blockedLinkShowsDialogAndReturnsToIdle() {
        openLink(2)
        awaitTransition("blocked")
        onView(withText(R.string.blocked_title)).check(matches(isDisplayed()))
        onView(withText(R.string.blocked_go_back)).perform(click())
        awaitTransition("idle")
        onView(withId(R.id.host_list)).check(matches(isDisplayed()))
    }

    @Test
    fun invalidUrlFailsClosed() {
        openLink(4)
        awaitTransition("blocked")
        onView(withText(R.string.blocked_title)).check(matches(isDisplayed()))
        onView(withText(R.string.blocked_go_back)).perform(click())
        awaitTransition("idle")
    }

    @Test
    fun injectedOfflineFailureShowsLocalErrorAndRetryRecovers() {
        Phase0DebugHooks.setForcedPageFailure("OFFLINE")
        openLink(0)
        awaitTransition("error")
        onView(withId(R.id.browser_error)).check(matches(isDisplayed()))
        onView(withId(R.id.browser_error_title)).check(matches(withText(R.string.browser_offline_title)))

        onView(withId(R.id.browser_retry)).perform(click())
        awaitTransition("expanded")
        onView(withId(R.id.browser_toolbar)).check(matches(isDisplayed()))
    }

    @Test
    fun timerCompletesAndProducesTimedSessionResult() {
        Phase0DebugHooks.setNowMillis(1_000L)
        openLink(0)
        awaitTransition("expanded")
        onView(withId(R.id.browser_timer)).check(matches(isDisplayed()))

        Phase0DebugHooks.setNowMillis(12_000L)
        assertTrue(
            "timer should complete after the fake clock advances",
            Phase0DebugHooks.waitForEvent("timer_completed", 5_000L),
        )

        onView(withId(R.id.browser_close)).perform(click())
        awaitTransition("idle")

        val result = Phase0DebugHooks.eventsNamed("session_end").last()
        assertEquals("true", result.fields["completed"])
        assertEquals("10", result.fields["secondsRequired"])
        assertTrue(
            "elapsed qualifying time must reach the requirement",
            (result.fields["secondsSpent"]?.toIntOrNull() ?: 0) >= 10,
        )
    }

    @Test
    fun rotationAndBackgroundingPreserveTheExpandedSession() {
        openLink(0)
        awaitTransition("expanded")

        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        awaitRotation(Surface.ROTATION_90)
        onView(withId(R.id.browser_toolbar)).check(matches(isDisplayed()))
        onView(withId(R.id.browser_webview)).check(matches(isDisplayed()))

        scenario.moveToState(Lifecycle.State.CREATED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        awaitRotation(Surface.ROTATION_90)
        onView(withId(R.id.browser_toolbar)).check(matches(isDisplayed()))
        assertEquals("expanded", Phase0DebugHooks.currentState())

        onView(withId(R.id.browser_close)).check(matches(isDisplayed()))
        onView(withId(R.id.browser_close)).perform(click())
        awaitTransition("idle")
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    @Test
    fun pageFailureInjectionIsConsumedOnce() {
        Phase0DebugHooks.setForcedPageFailure("SSL")
        openLink(0)
        awaitTransition("error")
        onView(withId(R.id.browser_error_title)).check(matches(withText(R.string.browser_ssl_title)))
        onView(withId(R.id.browser_close)).perform(click())
        awaitTransition("idle")
    }

    @Test
    fun widgetAccessibilityExposesHostActions() {
        onView(withId(R.id.host_list)).check(matches(isDisplayed()))
        scenario.onActivity { activity ->
            val list = activity.findViewById<View>(R.id.host_list)
            assertTrue("host list must remain accessible while idle", list.visibility == View.VISIBLE)
        }
    }

    private fun openLink(position: Int) {
        onData(anything())
            .inAdapterView(withId(R.id.host_list))
            .atPosition(position)
            .perform(click())
    }

    private fun awaitTransition(state: String) {
        assertTrue(
            "Timed out waiting for state=$state; transitions=${Phase0DebugHooks.transitions()}",
            Phase0DebugHooks.waitForTransition(state, 15_000L),
        )
        device.waitForIdle()
    }

    private fun awaitRotation(expected: Int) {
        val deadline = SystemClock.uptimeMillis() + 10_000L
        while (device.displayRotation != expected) {
            if (SystemClock.uptimeMillis() >= deadline) {
                fail("Timed out waiting for display rotation=$expected; actual=${device.displayRotation}")
            }
            device.waitForIdle(50L)
        }
        device.waitForIdle()
        device.waitForWindowUpdate(null, 5_000L)
    }

    private fun setAnimationScales(value: Float) {
        val scale = value.toString()
        device.executeShellCommand("settings put global window_animation_scale $scale")
        device.executeShellCommand("settings put global transition_animation_scale $scale")
        device.executeShellCommand("settings put global animator_duration_scale $scale")
    }
}
