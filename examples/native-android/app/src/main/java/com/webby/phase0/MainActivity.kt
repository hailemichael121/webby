package com.webby.phase0

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.webby.sdk.WebbyClock
import com.webby.sdk.WebbyCompletedEvent
import com.webby.sdk.WebbyInitOptions
import com.webby.sdk.WebbySessionResult
import com.webby.sdk.WebbyTickEvent
import com.webby.sdk.config.WebbyEnvironment
import com.webby.sdk.android.AndroidWebby
import com.webby.sdk.android.HostSnapshotHandle
import com.webby.sdk.android.WebbyAndroidHost
import com.webby.sdk.android.WebbyAndroidSessionSnapshot
import com.webby.sdk.android.WebbyPageFailure
import com.webby.sdk.android.WebbyPageLoadInterceptor
import com.webby.sdk.android.WebbyWindowInsets
import com.webby.sdk.config.GadgetCorner
import com.webby.sdk.config.WebbyConfig
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity(), WebbyAndroidHost {

    private lateinit var rootView: FrameLayout
    private lateinit var hostContentView: View
    private lateinit var hostList: ListView
    private lateinit var restoreLabel: TextView
    private lateinit var sessionLabel: TextView
    private lateinit var stateLabel: TextView
    private lateinit var webby: AndroidWebby
    private lateinit var currentConfig: WebbyConfig
    private var savedHostState: HostState? = null
    private var lastState = "idle"
    private var sessionStartedAt = 0L

    private val hostLifecycle = object : HostLifecycle {
        override fun beforeBrowserOpen(): HostState {
            val firstChild = hostList.getChildAt(0)
            return HostState(
                firstVisiblePosition = hostList.firstVisiblePosition,
                firstVisibleOffset = firstChild?.top ?: 0,
            )
        }

        override fun afterBrowserClosed(state: HostState) {
            hostList.setSelectionFromTop(state.firstVisiblePosition, state.firstVisibleOffset)
            restoreLabel.text = getString(
                R.string.host_restore_format,
                state.firstVisiblePosition,
                state.firstVisibleOffset,
            )
            restoreLabel.visibility = View.VISIBLE
        }
    }

    private val pageLoadInterceptor = object : WebbyPageLoadInterceptor {
        override fun failureFor(url: String): WebbyPageFailure? {
            val forced = TestHookBridge.forcedPageFailure(url) ?: return null
            return runCatching { WebbyPageFailure.valueOf(forced) }
                .getOrDefault(WebbyPageFailure.GENERIC)
        }

        override fun localTestPage(url: String): String? {
            return if (TestHookBridge.useLocalTestPage()) LOCAL_TEST_PAGE else null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureEdgeToEdge()
        setContentView(R.layout.activity_main)

        rootView = findViewById(R.id.root)
        hostContentView = findViewById(R.id.host_content)
        hostList = findViewById(R.id.host_list)
        restoreLabel = findViewById(R.id.host_restore_label)
        sessionLabel = findViewById(R.id.host_session_label)
        stateLabel = findViewById(R.id.state_label)

        val config = DemoConfig.load(this)
        currentConfig = config
        val clock = WebbyClock {
            TestHookBridge.nowMillis() ?: SystemClock.elapsedRealtime()
        }
        webby = AndroidWebby(this, this, config, clock, pageLoadInterceptor)
        lifecycleScope.launch {
            webby.init(
                WebbyInitOptions(
                    appKey = "phase0",
                    environment = WebbyEnvironment.DEVELOPMENT,
                ),
            )
        }
        webby.on(WebbyCompletedEvent::class) { event ->
            TestHookBridge.event(
                "timer_completed",
                mapOf(
                    "secondsSpent" to event.result.secondsSpent.toString(),
                    "secondsRequired" to event.result.secondsRequired.toString(),
                ),
            )
        }
        webby.on(WebbyTickEvent::class) { event ->
            TestHookBridge.event(
                "timer_tick",
                mapOf(
                    "secondsSpent" to event.secondsSpent.toString(),
                    "secondsRequired" to event.secondsRequired.toString(),
                    "paused" to event.paused.toString(),
                ),
            )
        }

        val links = listOf(
            HostLink(
                getString(R.string.link_allowed_title),
                getString(R.string.link_allowed_subtitle),
                "https://example.com/",
            ),
            HostLink(
                getString(R.string.link_article_title),
                getString(R.string.link_article_subtitle),
                "https://www.example.org/",
            ),
            HostLink(
                getString(R.string.link_blocked_title),
                getString(R.string.link_blocked_subtitle),
                "https://blocked.webby.test/phase0",
            ),
            HostLink(
                getString(R.string.link_external_title),
                getString(R.string.link_external_subtitle),
                "mailto:hello@example.com",
            ),
            HostLink(
                getString(R.string.link_invalid_title),
                getString(R.string.link_invalid_subtitle),
                "not-a-url",
            ),
        )
        hostList.adapter = HostLinkAdapter(this, links)
        hostList.setOnItemClickListener { _, _, position, _ ->
            lifecycleScope.launch {
                webby.open(links[position].url)
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, windowInsets ->
            val insets = WindowInsetsPx.from(windowInsets)
            hostContentView.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            webby.setHostInsets(
                WebbyWindowInsets(
                    left = insets.left,
                    top = insets.top,
                    right = insets.right,
                    bottom = insets.bottom,
                    imeBottom = insets.imeBottom,
                ),
            )
            windowInsets
        }
        ViewCompat.requestApplyInsets(rootView)

        onBackPressedDispatcher.addCallback(this) {
            if (!webby.onBackPressed()) finish()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::webby.isInitialized) webby.onHostResume()
        TestHookBridge.event("host_resume")
    }

    override fun onPause() {
        if (::webby.isInitialized) webby.onHostPause()
        TestHookBridge.event("host_pause")
        super.onPause()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::webby.isInitialized) webby.onHostConfigurationChanged()
    }

    override fun onDestroy() {
        if (::webby.isInitialized) webby.onHostDestroy()
        super.onDestroy()
    }

    override val root: ViewGroup
        get() = rootView

    override val hostContent: View?
        get() = hostContentView

    override fun captureHostSnapshot(): HostSnapshotHandle? {
        savedHostState = hostLifecycle.beforeBrowserOpen()
        val bitmap = HostSnapshot.capture(hostContentView)
        return object : HostSnapshotHandle {
            override val bitmap: Bitmap? = bitmap
            override fun release() = Unit
        }
    }

    override fun restoreHost(snapshot: HostSnapshotHandle?) {
        val state = savedHostState ?: return
        savedHostState = null
        hostLifecycle.afterBrowserClosed(state)
    }

    override fun onGadgetPositionChanged(corner: GadgetCorner) = Unit

    override fun onStateChanged(snapshot: WebbyAndroidSessionSnapshot) {
        val next = snapshot.state.name.lowercase(Locale.ROOT)
        if (next != lastState) {
            TestHookBridge.transition(lastState, next, "")
            lastState = next
        }
        stateLabel.text = getString(R.string.state_format, next)
    }

    override fun onSessionStarted(sessionId: String, url: String) {
        sessionStartedAt = SystemClock.elapsedRealtime()
        TestHookBridge.event(
            "session_start",
            mapOf(
                "sessionId" to sessionId,
                "host" to displayDomain(url),
            ),
        )
    }

    override fun onSessionClosed(result: WebbySessionResult) {
        val elapsed = if (sessionStartedAt == 0L) 0L else SystemClock.elapsedRealtime() - sessionStartedAt
        TestHookBridge.event(
            "session_end",
            mapOf(
                "sessionId" to result.sessionId,
                "host" to displayDomain(result.url),
                "reason" to result.reason.wire,
                "durationMs" to elapsed.toString(),
                "secondsSpent" to result.secondsSpent.toString(),
                "secondsRequired" to result.secondsRequired.toString(),
                "completed" to result.completed.toString(),
            ),
        )
        sessionLabel.text = getString(
            R.string.host_session_format,
            result.reason.wire,
            result.secondsSpent,
            result.secondsRequired,
        )
        sessionLabel.visibility = View.VISIBLE
        sessionStartedAt = 0L
    }

    override fun onExternalHandoff(url: String, isAuth: Boolean) {
        TestHookBridge.event(
            "external_handoff",
            mapOf("scheme" to (runCatching { Uri.parse(url).scheme }.getOrNull() ?: "")),
        )
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            startActivity(intent)
            Toast.makeText(this, R.string.external_handoff, Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, R.string.external_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onShareRequested(url: String) {
        TestHookBridge.event("share_requested", mapOf("host" to displayDomain(url)))
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        startActivity(Intent.createChooser(send, getString(R.string.host_share_chooser)))
    }

    override fun onOpenExternallyRequested(url: String) {
        TestHookBridge.event("open_external_requested", mapOf("host" to displayDomain(url)))
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    internal fun configureForTest(config: WebbyConfig) {
        currentConfig = config
        webby.configure(config)
    }

    private fun displayDomain(url: String?): String {
        return runCatching { Uri.parse(url).host }.getOrNull()
            ?.lowercase(Locale.ROOT)
            ?.trimEnd('.')
            ?.takeIf { it.isNotBlank() }
            ?: getString(R.string.browser_domain_fallback)
    }

    private fun configureEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }

    private data class HostLink(
        val title: String,
        val subtitle: String,
        val url: String,
    )

    private class HostLinkAdapter(
        private val context: Context,
        private val links: List<HostLink>,
    ) : BaseAdapter() {
        override fun getCount(): Int = links.size

        override fun getItem(position: Int): HostLink = links[position]

        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView
                ?: LayoutInflater.from(context).inflate(R.layout.item_host, parent, false)
            val link = getItem(position)
            view.findViewById<TextView>(R.id.row_title).text = link.title
            view.findViewById<TextView>(R.id.row_subtitle).text = link.subtitle
            return view
        }
    }

    private companion object {
        const val LOCAL_TEST_PAGE = """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>Webby test page</title>
              <style>
                html, body { height: 100%; margin: 0; background: #f7f6fe; color: #06132f; }
                body { display: grid; place-items: center; font: 600 28px/1.3 sans-serif; }
              </style>
            </head>
            <body>Webby test page</body>
            </html>
        """
    }
}
