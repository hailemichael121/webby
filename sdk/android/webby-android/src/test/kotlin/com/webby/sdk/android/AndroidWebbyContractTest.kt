package com.webby.sdk.android

import android.content.Context
import android.net.Uri
import android.net.http.SslCertificate
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import com.webby.core.WebbyAction
import com.webby.core.WebbyErrorCode
import com.webby.sdk.WebbyBlockedEvent
import com.webby.sdk.WebbyClock
import com.webby.sdk.WebbyCloseReason
import com.webby.sdk.WebbyClosedEvent
import com.webby.sdk.WebbyErrorEvent
import com.webby.sdk.WebbyInitOptions
import com.webby.sdk.config.GadgetCorner
import com.webby.sdk.config.RulesConfig
import com.webby.sdk.config.WebbyConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidWebbyContractTest {
    private lateinit var context: Context
    private lateinit var host: RecordingHost
    private lateinit var webby: AndroidWebby
    private val clock = FakeClock()

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        host = RecordingHost(context)
        webby = AndroidWebby(context, host, allowAllConfig(), clock)
        runSuspend { webby.init(WebbyInitOptions(appKey = "test")) }
    }

    @Test
    fun `blocked initial open emits a blocked event with the pending session id`() {
        webby.configure(WebbyConfig())
        val blocked = mutableListOf<WebbyBlockedEvent>()
        webby.on(WebbyBlockedEvent::class) { blocked += it }

        val result = start { webby.open("https://example.com/") }.completed()

        assertEquals(WebbyCloseReason.BLOCKED, result.reason)
        assertEquals(0, result.secondsSpent)
        assertEquals(1, blocked.size)
        assertEquals(result.sessionId, blocked.single().sessionId)
        assertEquals(WebbyErrorCode.BLOCKED_BY_POLICY, blocked.single().errorCode)
    }

    @Test
    fun `ssl failure emits SSL_ERROR instead of NAVIGATION_FAILED`() {
        val errors = mutableListOf<WebbyErrorEvent>()
        webby.on(WebbyErrorEvent::class) { errors += it }
        val pending = start { webby.open("https://example.com/") }
        val webView = findWebView(host.root)
        val handler = mock(SslErrorHandler::class.java)
        val certificate = SslCertificate(
            "webby",
            "webby",
            "01 Jan 2026 00:00:00 GMT",
            "01 Jan 2027 00:00:00 GMT",
        )
        val sslError = SslError(SslError.SSL_UNTRUSTED, certificate)

        webView.webViewClient.onReceivedSslError(webView, handler, sslError)
        runSuspend { webby.close() }

        val result = pending.completed()
        assertEquals(WebbyErrorCode.SSL_ERROR, errors.single().code)
        assertEquals(WebbyCloseReason.ERROR, result.reason)
    }

    @Test
    fun `host destroy closes the session as closed by app`() {
        val closed = mutableListOf<WebbyClosedEvent>()
        webby.on(WebbyClosedEvent::class) { closed += it }
        val pending = start { webby.open("https://example.com/") }

        webby.onHostDestroy()

        val result = pending.completed()
        assertEquals(WebbyCloseReason.CLOSED_BY_APP, result.reason)
        assertEquals(WebbyCloseReason.CLOSED_BY_APP, closed.single().result.reason)
    }

    @Test
    fun `initial external open notifies the host and returns a handoff result`() {
        val result = start { webby.open("mailto:hello@example.com") }.completed()

        assertEquals(WebbyCloseReason.HANDED_OFF_EXTERNAL, result.reason)
        assertEquals(0, result.secondsSpent)
        assertEquals(0, result.secondsRequired)
        assertFalse(result.completed)
        assertEquals(listOf("mailto:hello@example.com" to false), host.handoffs)
        assertFalse(runSuspend { webby.isOpen() })
    }

    @Test
    fun `mid session external navigation notifies the host and cancels the load`() {
        val pending = start { webby.open("https://example.com/") }
        val webView = findWebView(host.root)

        val overridden = webView.webViewClient.shouldOverrideUrlLoading(
            webView,
            FakeRequest("mailto:hello@example.com"),
        )

        assertTrue(overridden)
        assertEquals(listOf("mailto:hello@example.com" to false), host.handoffs)
        webby.onHostDestroy()
        pending.completed()
    }

    @Test
    fun `mid session auth navigation notifies the host and emits REQUIRES_SYSTEM_AUTH`() {
        val errors = mutableListOf<WebbyErrorEvent>()
        webby.on(WebbyErrorEvent::class) { errors += it }
        val pending = start { webby.open("https://example.com/") }
        val webView = findWebView(host.root)

        val overridden = webView.webViewClient.shouldOverrideUrlLoading(
            webView,
            FakeRequest("https://accounts.google.com/signin/oauth"),
        )

        assertTrue(overridden)
        assertEquals(listOf("https://accounts.google.com/signin/oauth" to true), host.handoffs)
        assertEquals(WebbyErrorCode.REQUIRES_SYSTEM_AUTH, errors.single().code)
        webby.onHostDestroy()
        pending.completed()
    }

    @Test
    fun `minimize and expand outside a session are safe no-ops`() {
        assertTrue(start { webby.minimize() }.completedResult().isSuccess)
        assertTrue(start { webby.expand() }.completedResult().isSuccess)
        assertFalse(runSuspend { webby.isOpen() })
    }

    @Test
    fun `open while a session is active returns an error result without throwing`() {
        val errors = mutableListOf<WebbyErrorEvent>()
        webby.on(WebbyErrorEvent::class) { errors += it }
        val first = start { webby.open("https://example.com/") }

        val second = start { webby.open("https://example.com/") }.completed()

        assertEquals(WebbyCloseReason.ERROR, second.reason)
        assertEquals(WebbyErrorCode.SESSION_CLOSED, errors.single().code)
        webby.onHostDestroy()
        first.completed()
    }

    @Test
    fun `open before init returns an error result without throwing`() {
        val freshHost = RecordingHost(context)
        val fresh = AndroidWebby(context, freshHost, allowAllConfig(), clock)
        val errors = mutableListOf<WebbyErrorEvent>()
        fresh.on(WebbyErrorEvent::class) { errors += it }

        val result = start { fresh.open("https://example.com/") }.completed()

        assertEquals(WebbyCloseReason.ERROR, result.reason)
        assertEquals(WebbyErrorCode.NAVIGATION_FAILED, errors.single().code)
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

    private fun allowAllConfig(): WebbyConfig {
        return WebbyConfig(
            rules = RulesConfig(
                defaultAction = WebbyAction.IN_APP,
                strictAllowlist = false,
            ),
        )
    }

    private fun <T> runSuspend(block: suspend () -> T): T {
        return start(block).completed()
    }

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

        fun completedResult(): Result<T> = result ?: error("suspend call did not complete")

        fun completed(): T = completedResult().getOrThrow()
    }

    private class FakeClock(var nowMillis: Long = 1_000L) : WebbyClock {
        override fun nowMillis(): Long = nowMillis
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
