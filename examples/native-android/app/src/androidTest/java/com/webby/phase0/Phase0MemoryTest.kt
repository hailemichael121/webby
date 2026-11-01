package com.webby.phase0

import android.os.Debug
import android.util.Log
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase0MemoryTest {

    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var device: UiDevice

    private val measuredCycles: Int
        get() = InstrumentationRegistry.getArguments()
            .getString("webby.memoryCycles")
            ?.toIntOrNull()
            ?.coerceIn(1, 200)
            ?: 40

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
        scenario.close()
        Phase0DebugHooks.reset()
        setAnimationScales(1f)
    }

    @Test
    fun warmSessionMemoryGrowthStaysUnderTenMegabytes() {
        repeat(WARMUP_CYCLES) { cycle -> cycleSession(cycle) }

        val baselineKb = samplePssKb()
        val samples = mutableListOf(baselineKb)

        repeat(measuredCycles) { index ->
            cycleSession(WARMUP_CYCLES + index)
            if ((index + 1) % SAMPLE_INTERVAL == 0 || index == measuredCycles - 1) {
                samples += samplePssKb()
            }
        }

        val finalKb = samples.last()
        val growthKb = finalKb - baselineKb
        val report = "warmup=$WARMUP_CYCLES measured=$measuredCycles " +
            "baseline=${baselineKb}kB final=${finalKb}kB growth=${growthKb}kB samples=$samples"
        Log.i("WebbyPhase0", "memory_report $report")

        assertTrue(
            "memory budget exceeded (>10 MB after $measuredCycles cycles): $report",
            growthKb <= MAX_GROWTH_KB,
        )
    }

    private fun cycleSession(cycle: Int) {
        step("expanded", cycle) {
            onData(anything())
                .inAdapterView(withId(R.id.host_list))
                .atPosition(0)
                .perform(click())
        }
        onView(withId(WebbyR.id.browser_toolbar)).check(matches(isDisplayed()))

        step("compact", cycle) { onView(withId(WebbyR.id.browser_compact)).perform(click()) }
        step("expanded", cycle) { onView(withId(WebbyR.id.compact_pill)).perform(click()) }
        step("compact", cycle) { onView(withId(WebbyR.id.browser_compact)).perform(click()) }
        step("idle", cycle) { onView(withId(WebbyR.id.compact_close)).perform(click()) }

        onView(withId(R.id.host_list)).check(matches(isDisplayed()))
        Phase0DebugHooks.clearLog()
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

    private fun samplePssKb(): Int {
        Runtime.getRuntime().gc()
        System.runFinalization()
        Runtime.getRuntime().gc()
        val info = Debug.MemoryInfo()
        Debug.getMemoryInfo(info)
        return info.totalPss
    }

    private fun setAnimationScales(value: Float) {
        val scale = value.toString()
        device.executeShellCommand("settings put global window_animation_scale $scale")
        device.executeShellCommand("settings put global transition_animation_scale $scale")
        device.executeShellCommand("settings put global animator_duration_scale $scale")
    }

    private companion object {
        const val WARMUP_CYCLES = 10
        const val SAMPLE_INTERVAL = 25
        const val MAX_GROWTH_KB = 10 * 1024
    }
}
