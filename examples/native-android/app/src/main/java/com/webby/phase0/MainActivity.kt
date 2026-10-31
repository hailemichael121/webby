package com.webby.phase0

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {

    private lateinit var hostContent: View
    private lateinit var hostList: ListView
    private lateinit var restoreLabel: TextView
    private lateinit var sessionLabel: TextView
    private lateinit var controller: SessionController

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureEdgeToEdge()
        setContentView(R.layout.activity_main)

        val root = findViewById<FrameLayout>(R.id.root)
        hostContent = findViewById(R.id.host_content)
        hostList = findViewById(R.id.host_list)
        restoreLabel = findViewById(R.id.host_restore_label)
        sessionLabel = findViewById(R.id.host_session_label)
        val stateLabel = findViewById<TextView>(R.id.state_label)

        val config = DemoConfig.load(this)
        PrototypeRouter.configure(config)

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
            controller.open(links[position].url)
        }

        controller = SessionController(
            activity = this,
            root = root,
            hostContent = hostContent,
            stateLabel = stateLabel,
            sessionLabel = sessionLabel,
            hostLifecycle = hostLifecycle,
            timerConfig = PrototypeRouter.timerConfig(),
        )

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, windowInsets ->
            val insets = WindowInsetsPx.from(windowInsets)
            hostContent.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            controller.setInsets(insets)
            windowInsets
        }
        ViewCompat.requestApplyInsets(root)

        onBackPressedDispatcher.addCallback(this) {
            if (!controller.handleBackPressed()) finish()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::controller.isInitialized) controller.onActivityResumed()
    }

    override fun onPause() {
        if (::controller.isInitialized) controller.onActivityPaused()
        super.onPause()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::controller.isInitialized) controller.onConfigurationChanged()
    }

    override fun onDestroy() {
        if (::controller.isInitialized) controller.destroy()
        super.onDestroy()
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
}
