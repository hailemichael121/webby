package com.webby.sdk.android

import android.app.Activity
import android.content.Context
import android.content.DialogInterface
import android.net.Uri
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.widget.FrameLayout
import com.webby.core.WebbyAction
import com.webby.sdk.WebbyClock
import com.webby.sdk.WebbyCloseReason
import com.webby.sdk.WebbyInitOptions
import com.webby.sdk.config.GadgetCorner
import com.webby.sdk.config.RoutingRuleConfig
import com.webby.sdk.config.RulesConfig
import com.webby.sdk.config.WebbyConfig
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidWebbyAskTest {
    private lateinit var activity: Activity
    private lateinit var host: RecordingHost
    private lateinit var webby: AndroidWebby
    private val clock = FakeClock()

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        host = RecordingHost(activity)
        webby = AndroidWebby(activity, host, askByDefaultConfig(), clock)
        runSuspend { webby.init(WebbyInitOptions(appKey = "test")) }
    }

    @After
    fun tearDown() {
        webby.onHostDestroy()
        activity.finish()
    }

    @Test
    fun `initial ask waits for approval and returns a handoff result`() {
        val pending = start { webby.open("https://example.com/") }
        assertNull(pending.result)

        val dialog = requireNotNull(ShadowAlertDialog.getLatestAlertDialog())
        assertTrue(dialog.isShowing)
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()

        val result = pending.completed()
        assertEquals(WebbyCloseReason.HANDED_OFF_EXTERNAL, result.reason)
        assertEquals(0, result.secondsSpent)
        assertEquals(0, result.secondsRequired)
        assertFalse(result.completed)
        assertEquals(listOf("https://example.com/" to false), host.handoffs)
        assertFalse(runSuspend { webby.isOpen() })
    }

    @Test
    fun `initial ask cancellation returns a blocked result without a handoff`() {
        val pending = start { webby.open("https://example.com/") }
        assertNull(pending.result)

        val dialog = requireNotNull(ShadowAlertDialog.getLatestAlertDialog())
        assertTrue(dialog.isShowing)
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()

        val result = pending.completed()
        assertEquals(WebbyCloseReason.BLOCKED, result.reason)
        assertEquals(0, result.secondsSpent)
        assertTrue(host.handoffs.isEmpty())
        assertFalse(runSuspend { webby.isOpen() })
    }

    @Test
    fun `mid session ask prompts and leaves the session open after approval`() {
        webby.configure(midSessionAskConfig())
        val pending = start { webby.open("https://example.com/") }
        val webView = findWebView(host.root)

        val overridden = webView.webViewClient.shouldOverrideUrlLoading(
            webView,
            FakeRequest("https://example.com/ask"),
        )

        assertTrue(overridden)
        assertTrue(runSuspend { webby.isOpen() })
        val dialog = requireNotNull(ShadowAlertDialog.getLatestAlertDialog())
        assertTrue(dialog.isShowing)
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(listOf("https://example.com/ask" to false), host.handoffs)
        assertTrue(runSuspend { webby.isOpen() })
        webby.onHostDestroy()
        pending.completed()
    }

    @Test
    fun `host destroy while an initial ask is pending resolves the open call`() {
        val pending = start { webby.open("https://example.com/") }
        assertNull(pending.result)

        webby.onHostDestroy()

        val result = pending.completed()
        assertEquals(WebbyCloseReason.BLOCKED, result.reason)
        assertTrue(host.handoffs.isEmpty())
    }

    private fun findWebView(view: View): WebView {
        if (view is WebView) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                runCatching { return findWebView(view.getChildAt(index)) }
            }
        }
        error("WebView not found in host hierarchy")
    }

    private fun askByDefaultConfig(): WebbyConfig {
        return WebbyConfig(
            rules = RulesConfig(
                defaultAction = WebbyAction.ASK,
                strictAllowlist = false,
            ),
        )
    }

    private fun midSessionAskConfig(): WebbyConfig {
        return WebbyConfig(
            rules = RulesConfig(
                defaultAction = WebbyAction.IN_APP,
                strictAllowlist = false,
                routingRules = listOf(
                    RoutingRuleConfig(
                        host = "example.com",
                        pathPrefix = "/ask",
                        action = WebbyAction.ASK,
                    ),
                ),
            ),
        )
    }

    private fun <T> runSuspend(block: suspend () -> T): T = start(block).completed()

    private fun <T> start(block: suspend () -> T): Pending<T> {
        val pending = Pending<T>()
        block.startCoroutine(pending)
        return pending
    }

    private class Pending<T> : Continuation<T> {
        var result: Result<T>? = null
        override val context = EmptyCoroutineContext

        override fun resumeWith(result: Result<T>) {
            this.result = result
        }

        fun completed(): T = requireNotNull(result) { "suspend call did not complete" }.getOrThrow()
    }

    private class FakeClock : WebbyClock {
        override fun nowMillis(): Long = 1_000L
    }

    private class RecordingHost(context: Context) : WebbyAndroidHost {
        override val root = FrameLayout(context)
        val handoffs = mutableListOf<Pair<String, Boolean>>()

        override fun captureHostSnapshot(): HostSnapshotHandle = HostSnapshotHandle { }
        override fun restoreHost(snapshot: HostSnapshotHandle?) = Unit
        override fun onGadgetPositionChanged(corner: GadgetCorner) = Unit
        override fun onExternalHandoff(url: String, isAuth: Boolean) {
            handoffs += url to isAuth
        }
    }

    private class FakeRequest(
        url: String,
        private val mainFrame: Boolean = true,
    ) : WebResourceRequest {
        private val uri = Uri.parse(url)

        override fun getUrl(): Uri = uri
        override fun isForMainFrame(): Boolean = mainFrame
        override fun isRedirect(): Boolean = false
        override fun hasGesture(): Boolean = true
        override fun getMethod(): String = "GET"
        override fun getRequestHeaders(): Map<String, String> = emptyMap()
    }
}
