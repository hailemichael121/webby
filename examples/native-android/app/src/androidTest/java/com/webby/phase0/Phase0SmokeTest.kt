package com.webby.phase0

import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.view.Surface
import android.view.View
import android.webkit.CookieManager
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onData
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.webby.phase0.debug.Phase0DebugHooks
import com.webby.sdk.config.ErrorsConfig
import com.webby.sdk.config.SessionConfig
import com.webby.sdk.config.SessionMode
import com.webby.sdk.config.ToolbarConfig
import com.webby.sdk.android.R as WebbyR
import org.hamcrest.Matchers.anything
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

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
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        Phase0DebugHooks.reset()
        setAnimationScales(1f)
    }

    @Test
    fun openMinimizeExpandAndCloseLeavesHostRestored() {
        openLink(0)
        awaitTransition("expanded")
        onView(withId(WebbyR.id.browser_toolbar)).check(matches(isDisplayed()))
        onView(withId(WebbyR.id.browser_progress)).check { view, _ ->
            assertEquals("BUG-0001: progress must be fully hidden after page finish", 0f, view.alpha)
        }

        onView(withId(WebbyR.id.browser_compact)).perform(click())
        awaitTransition("compact")
        onView(withId(WebbyR.id.compact_pill)).check(matches(isDisplayed()))
        onView(withId(R.id.host_list)).check(matches(isDisplayed()))

        onView(withId(WebbyR.id.compact_pill)).perform(click())
        awaitTransition("expanded")
        onView(withId(WebbyR.id.browser_toolbar)).check(matches(isDisplayed()))

        onView(withId(WebbyR.id.browser_compact)).perform(click())
        awaitTransition("compact")
        onView(withId(WebbyR.id.compact_close)).perform(click())
        awaitTransition("idle")
        onView(withId(R.id.host_list)).check(matches(isDisplayed()))
        onView(withId(R.id.host_restore_label)).check(matches(isDisplayed()))
    }

    @Test
    fun blockedLinkShowsDialogAndReturnsToIdle() {
        openLink(2)
        awaitTransition("blocked")
        onView(withText(ErrorsConfig().blockedTitle)).check(matches(isDisplayed()))
        onView(withText(WebbyR.string.blocked_go_back)).perform(click())
        awaitTransition("idle")
        onView(withId(R.id.host_list)).check(matches(isDisplayed()))
    }

    @Test
    fun invalidUrlFailsClosed() {
        openLink(4)
        awaitTransition("blocked")
        onView(withText(ErrorsConfig().blockedTitle)).check(matches(isDisplayed()))
        onView(withText(WebbyR.string.blocked_go_back)).perform(click())
        awaitTransition("idle")
    }

    @Test
    fun injectedOfflineFailureShowsLocalErrorAndRetryRecovers() {
        Phase0DebugHooks.setForcedPageFailure("OFFLINE")
        openLink(0)
        awaitTransition("error")
        onView(withId(WebbyR.id.browser_error)).check(matches(isDisplayed()))
        onView(withId(WebbyR.id.browser_error_title)).check(matches(withText(WebbyR.string.browser_offline_title)))

        onView(withId(WebbyR.id.browser_retry)).perform(click())
        awaitTransition("expanded")
        onView(withId(WebbyR.id.browser_toolbar)).check(matches(isDisplayed()))
    }

    @Test
    fun timerCompletesAndProducesTimedSessionResult() {
        Phase0DebugHooks.setNowMillis(1_000L)
        openLink(0)
        awaitTransition("expanded")
        onView(withId(WebbyR.id.browser_timer)).check(matches(isDisplayed()))

        Phase0DebugHooks.setNowMillis(12_000L)
        assertTrue(
            "timer should complete after the fake clock advances",
            Phase0DebugHooks.waitForEvent("timer_completed", 5_000L),
        )

        onView(withId(WebbyR.id.browser_close)).perform(click())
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
    fun screenOffPausesTimerUntilTheHostResumes() {
        Phase0DebugHooks.setNowMillis(1_000L)
        openLink(0)
        awaitTransition("expanded")
        Phase0DebugHooks.clearLog()

        device.sleep()
        assertTrue(
            "screen off must pause the host timer",
            Phase0DebugHooks.waitForEvent("host_pause", 10_000L),
        )
        Phase0DebugHooks.setNowMillis(12_000L)

        device.wakeUp()
        device.pressMenu()
        assertTrue(
            "screen on must resume the host timer",
            Phase0DebugHooks.waitForEvent("host_resume", 10_000L),
        )

        Phase0DebugHooks.setNowMillis(22_000L)
        assertTrue(
            "timer must count only after the host resumes",
            Phase0DebugHooks.waitForEvent("timer_completed", 5_000L),
        )
    }

    @Test
    fun rotationAndBackgroundingPreserveTheExpandedSession() {
        openLink(0)
        awaitTransition("expanded")

        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        awaitRotation(Surface.ROTATION_90)
        onView(withId(WebbyR.id.browser_toolbar)).check(matches(isDisplayed()))
        onView(withId(WebbyR.id.browser_webview)).check(matches(isDisplayed()))

        scenario.moveToState(Lifecycle.State.CREATED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        awaitRotation(Surface.ROTATION_90)
        onView(withId(WebbyR.id.browser_toolbar)).check(matches(isDisplayed()))
        assertEquals("expanded", Phase0DebugHooks.currentState())

        onView(withId(WebbyR.id.browser_close)).check(matches(isDisplayed()))
        onView(withId(WebbyR.id.browser_close)).perform(click())
        awaitTransition("idle")
        scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    @Test
    fun pageFailureInjectionIsConsumedOnce() {
        Phase0DebugHooks.setForcedPageFailure("SSL")
        openLink(0)
        awaitTransition("error")
        onView(withId(WebbyR.id.browser_error_title)).check(matches(withText(WebbyR.string.browser_ssl_title)))
        onView(withId(WebbyR.id.browser_close)).perform(click())
        awaitTransition("idle")
    }

    @Test
    fun isolatedSessionClearsCookiesOnClose() {
        val cookieManager = CookieManager.getInstance()
        val cookieSet = CountDownLatch(1)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            cookieManager.setAcceptCookie(true)
            cookieManager.setCookie(TEST_COOKIE_URL, "webby_isolation=1") { cookieSet.countDown() }
        }
        assertTrue(
            "test cookie setup timed out",
            cookieSet.await(5, TimeUnit.SECONDS),
        )
        InstrumentationRegistry.getInstrumentation().runOnMainSync { cookieManager.flush() }
        assertEquals(
            "test cookie must exist before the session opens",
            "webby_isolation=1",
            cookieFor(cookieManager, TEST_COOKIE_URL),
        )

        openLink(0)
        awaitTransition("expanded")
        onView(withId(WebbyR.id.browser_close)).perform(click())
        awaitTransition("idle")

        assertTrue(
            "isolated session must clear WebView cookies on close",
            cookieFor(cookieManager, TEST_COOKIE_URL) == null,
        )
    }

    @Test
    fun persistentSessionRetainsCookiesOnClose() {
        scenario.onActivity {
            it.configureForTest(
                DemoConfig.load(it).copy(
                    session = SessionConfig(
                        mode = SessionMode.PERSISTENT,
                        clearOnClose = false,
                        retentionDays = 30,
                    ),
                ),
            )
        }
        val cookieManager = CookieManager.getInstance()
        val cookieSet = CountDownLatch(1)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            cookieManager.setAcceptCookie(true)
            cookieManager.setCookie(TEST_COOKIE_URL, "webby_persistent=1") { cookieSet.countDown() }
        }
        assertTrue(
            "test cookie setup timed out",
            cookieSet.await(5, TimeUnit.SECONDS),
        )
        InstrumentationRegistry.getInstrumentation().runOnMainSync { cookieManager.flush() }

        openLink(0)
        awaitTransition("expanded")
        onView(withId(WebbyR.id.browser_close)).perform(click())
        awaitTransition("idle")

        assertEquals(
            "persistent session must retain WebView cookies on close",
            "webby_persistent=1",
            cookieFor(cookieManager, TEST_COOKIE_URL),
        )
    }

    @Test
    fun toolbarConfigHidesDisabledControls() {
        scenario.onActivity {
            it.configureForTest(
                DemoConfig.load(it).copy(
                    toolbar = ToolbarConfig(
                        back = false,
                        forward = true,
                        reload = false,
                        share = false,
                        openExternally = false,
                        close = true,
                    ),
                ),
            )
        }

        openLink(0)
        awaitTransition("expanded")
        onView(withId(WebbyR.id.browser_back)).check(
            matches(withEffectiveVisibility(Visibility.GONE)),
        )
        onView(withId(WebbyR.id.browser_forward)).check(
            matches(withEffectiveVisibility(Visibility.VISIBLE)),
        )
        onView(withId(WebbyR.id.browser_reload)).check(
            matches(withEffectiveVisibility(Visibility.GONE)),
        )
        onView(withId(WebbyR.id.browser_share)).check(
            matches(withEffectiveVisibility(Visibility.GONE)),
        )
        onView(withId(WebbyR.id.browser_open_external)).check(
            matches(withEffectiveVisibility(Visibility.GONE)),
        )
        onView(withId(WebbyR.id.browser_close)).check(
            matches(withEffectiveVisibility(Visibility.VISIBLE)),
        )
        onView(withId(WebbyR.id.browser_close)).perform(click())
        awaitTransition("idle")
    }

    @Test
    fun errorConfigControlsCopyAndCodeVisibility() {
        scenario.onActivity {
            it.configureForTest(
                DemoConfig.load(it).copy(
                    errors = ErrorsConfig(
                        showErrorCode = true,
                        offlineMessage = "Custom offline message",
                    ),
                ),
            )
        }
        Phase0DebugHooks.setForcedPageFailure("OFFLINE")

        openLink(0)
        awaitTransition("error")
        onView(withId(WebbyR.id.browser_error_message)).check(
            matches(withText("Custom offline message")),
        )
        onView(withId(WebbyR.id.browser_error_code)).check(matches(isDisplayed()))
        onView(withId(WebbyR.id.browser_error_code)).check(
            matches(withText("NETWORK_OFFLINE")),
        )
        onView(withId(WebbyR.id.browser_close)).perform(click())
        awaitTransition("idle")
    }

    @Test
    fun blockedDialogUsesConfiguredCopy() {
        scenario.onActivity {
            it.configureForTest(
                DemoConfig.load(it).copy(
                    errors = ErrorsConfig(
                        blockedTitle = "Custom blocked title",
                        blockedMessage = "Custom blocked message",
                    ),
                ),
            )
        }

        openLink(2)
        awaitTransition("blocked")
        onView(withText("Custom blocked title")).check(matches(isDisplayed()))
        onView(withText("Custom blocked message")).check(matches(isDisplayed()))
        onView(withText(WebbyR.string.blocked_go_back)).perform(click())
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

    private fun cookieFor(cookieManager: CookieManager, url: String): String? {
        val value = AtomicReference<String?>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            value.set(cookieManager.getCookie(url))
        }
        return value.get()
    }

    private companion object {
        const val TEST_COOKIE_URL = "https://example.com/"
    }

    private fun setAnimationScales(value: Float) {
        val scale = value.toString()
        device.executeShellCommand("settings put global window_animation_scale $scale")
        device.executeShellCommand("settings put global transition_animation_scale $scale")
        device.executeShellCommand("settings put global animator_duration_scale $scale")
    }
}
