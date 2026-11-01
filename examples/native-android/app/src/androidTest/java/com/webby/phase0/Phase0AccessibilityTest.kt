package com.webby.phase0

import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onData
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.accessibility.AccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.webby.phase0.debug.Phase0DebugHooks
import com.webby.sdk.android.R as WebbyR
import org.hamcrest.Matchers.anything
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase0AccessibilityTest {

    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var device: UiDevice

    @Before
    fun setUp() {
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        setAnimationScales(0f)
        Phase0DebugHooks.reset()
        Phase0DebugHooks.setUseLocalTestPage(true)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        AccessibilityChecks.disable()
        scenario.close()
        Phase0DebugHooks.reset()
        setAnimationScales(1f)
    }

    @Test
    fun hostBrowserAndCompactSurfacesPassAccessibilityChecks() {
        AccessibilityChecks.enable().setRunChecksFromRootView(true)

        onView(withId(R.id.host_list)).check(matches(isDisplayed()))
        onData(anything())
            .inAdapterView(withId(R.id.host_list))
            .atPosition(0)
            .perform(click())
        awaitTransition("expanded")

        onView(withId(WebbyR.id.browser_back)).check(matches(withContentDescription(WebbyR.string.browser_back)))
        onView(withId(WebbyR.id.browser_share)).check(matches(isDisplayed()))
        onView(withId(WebbyR.id.browser_share)).check(matches(withContentDescription(WebbyR.string.browser_share)))
        onView(withId(WebbyR.id.browser_open_external)).check(matches(isDisplayed()))
        onView(withId(WebbyR.id.browser_open_external)).check(matches(withContentDescription(WebbyR.string.browser_open_external)))
        onView(withId(WebbyR.id.browser_compact)).check(matches(withContentDescription(WebbyR.string.browser_minimize)))
        onView(withId(WebbyR.id.browser_close)).check(matches(withContentDescription(WebbyR.string.browser_close)))
        assertTouchTargets(
            WebbyR.id.browser_back,
            WebbyR.id.browser_share,
            WebbyR.id.browser_open_external,
            WebbyR.id.browser_compact,
            WebbyR.id.browser_close,
        )

        onView(withId(WebbyR.id.browser_compact)).perform(click())
        awaitTransition("compact")
        onView(withId(WebbyR.id.compact_expand)).check(matches(withContentDescription(WebbyR.string.compact_expand)))
        onView(withId(WebbyR.id.compact_close)).check(matches(withContentDescription(WebbyR.string.compact_close)))
        assertTouchTargets(WebbyR.id.compact_expand, WebbyR.id.compact_close)

        onView(withId(WebbyR.id.compact_close)).perform(click())
        awaitTransition("idle")
    }

    @Test
    fun errorStatePassesAccessibilityChecks() {
        AccessibilityChecks.enable().setRunChecksFromRootView(true)
        Phase0DebugHooks.setForcedPageFailure("OFFLINE")

        onData(anything())
            .inAdapterView(withId(R.id.host_list))
            .atPosition(0)
            .perform(click())
        awaitTransition("error")
        onView(withId(WebbyR.id.browser_error)).check(matches(isDisplayed()))
        assertTouchTargets(WebbyR.id.browser_retry, WebbyR.id.browser_error_close)

        onView(withId(WebbyR.id.browser_error_close)).perform(click())
        awaitTransition("idle")
    }

    private fun assertTouchTargets(vararg ids: Int) {
        scenario.onActivity { activity ->
            val density = activity.resources.displayMetrics.density
            val minimum = (48 * density).toInt()
            ids.forEach { id ->
                val view = activity.findViewById<View>(id)
                val widthDp = (view.width / density).toInt()
                val heightDp = (view.height / density).toInt()
                assertTrue(
                    "touch target ${activity.resources.getResourceEntryName(id)} width ${widthDp}dp < 48dp",
                    view.width >= minimum,
                )
                assertTrue(
                    "touch target ${activity.resources.getResourceEntryName(id)} height ${heightDp}dp < 48dp",
                    view.height >= minimum,
                )
            }
        }
    }

    private fun awaitTransition(state: String) {
        assertTrue(
            "Timed out waiting for state=$state; transitions=${Phase0DebugHooks.transitions()}",
            Phase0DebugHooks.waitForTransition(state, 15_000L),
        )
        device.waitForIdle()
    }

    private fun setAnimationScales(value: Float) {
        val scale = value.toString()
        device.executeShellCommand("settings put global window_animation_scale $scale")
        device.executeShellCommand("settings put global transition_animation_scale $scale")
        device.executeShellCommand("settings put global animator_duration_scale $scale")
    }
}
