package com.webby.phase0

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onData
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.webby.phase0.debug.Phase0DebugHooks
import com.webby.sdk.android.R as WebbyR
import org.hamcrest.Matchers.anything
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase0StressTest {

    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var device: UiDevice

    private val cycles: Int
        get() = InstrumentationRegistry.getArguments()
            .getString("webby.stressCycles")
            ?.toIntOrNull()
            ?.coerceIn(1, 500)
            ?: 25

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
    fun repeatedOpenMinimizeExpandCloseCyclesStayConsistent() {
        val total = cycles
        repeat(total) { cycle ->
            step("expanded", cycle) { openFirstLink() }
            step("compact", cycle) { onView(withId(WebbyR.id.browser_compact)).perform(click()) }
            onView(withId(WebbyR.id.compact_pill)).check(matches(isDisplayed()))
            step("expanded", cycle) { onView(withId(WebbyR.id.compact_pill)).perform(click()) }
            onView(withId(WebbyR.id.browser_toolbar)).check(matches(isDisplayed()))
            step("compact", cycle) { onView(withId(WebbyR.id.browser_compact)).perform(click()) }
            step("idle", cycle) { onView(withId(WebbyR.id.compact_close)).perform(click()) }
            onView(withId(R.id.host_list)).check(matches(isDisplayed()))
        }

        assertEquals(
            "every stress cycle must leave exactly one completed session",
            total,
            Phase0DebugHooks.eventsNamed("session_start").size,
        )
        assertEquals(
            "every stress cycle must end its session",
            total,
            Phase0DebugHooks.eventsNamed("session_end").size,
        )
        assertEquals("idle", Phase0DebugHooks.currentState())
    }

    private fun openFirstLink() {
        onData(anything())
            .inAdapterView(withId(R.id.host_list))
            .atPosition(0)
            .perform(click())
    }

    private fun step(state: String, cycle: Int, action: () -> Unit) {
        val sequence = Phase0DebugHooks.latestSequence()
        action()
        assertTrue(
            "cycle=$cycle timed out waiting for state=$state; transitions=${Phase0DebugHooks.transitions().takeLast(6)}",
            Phase0DebugHooks.waitForTransitionAfter(state, sequence, 15_000L),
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
