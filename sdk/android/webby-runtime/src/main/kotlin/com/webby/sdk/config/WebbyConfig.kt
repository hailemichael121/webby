package com.webby.sdk.config

import com.webby.core.PolicyConfig
import com.webby.core.RoutingRule
import com.webby.core.WebbyAction

enum class WebbyEnvironment(val wire: String) {
    DEVELOPMENT("development"),
    PRODUCTION("production"),
    ;

    companion object {
        fun fromWire(value: String): WebbyEnvironment? = entries.firstOrNull { it.wire == value }
    }
}

enum class ThemeMode(val wire: String) {
    LIGHT("light"),
    DARK("dark"),
    AUTO("auto"),
    ;

    companion object {
        fun fromWire(value: String): ThemeMode? = entries.firstOrNull { it.wire == value }
    }
}

enum class ThemePreset(val wire: String) {
    WEBBY("webby"),
    CLEAR("clear"),
    MIDNIGHT("midnight"),
    EMBER("ember"),
    MONO("mono"),
    CONTRAST("contrast"),
    ;

    companion object {
        fun fromWire(value: String): ThemePreset? = entries.firstOrNull { it.wire == value }
    }
}

enum class TimerMode(val wire: String) {
    VISIBLE_TIME("visible_time"),
    ACTIVE_VISIBLE("active_visible"),
    ;

    companion object {
        fun fromWire(value: String): TimerMode? = entries.firstOrNull { it.wire == value }
    }
}

enum class SessionMode(val wire: String) {
    ISOLATED("isolated"),
    PERSISTENT("persistent"),
    PER_DOMAIN("per_domain"),
    ;

    companion object {
        fun fromWire(value: String): SessionMode? = entries.firstOrNull { it.wire == value }
    }
}

enum class ErrorDisplayMode(val wire: String) {
    INLINE("inline"),
    SYSTEM("system"),
    ;

    companion object {
        fun fromWire(value: String): ErrorDisplayMode? = entries.firstOrNull { it.wire == value }
    }
}

enum class AnalyticsEvent(val wire: String) {
    LINK_OPENED("link_opened"),
    LINK_BLOCKED("link_blocked"),
    LINK_SENT_EXTERNAL("link_sent_external"),
    PAGE_LOADED("page_loaded"),
    TIME_ON_LINK("time_on_link"),
    BOUNCE("bounce"),
    TIMER_COMPLETED("timer_completed"),
    TIMER_ABANDONED("timer_abandoned"),
    BROWSER_MINIMIZED("browser_minimized"),
    BROWSER_EXPANDED("browser_expanded"),
    BROWSER_CLOSED("browser_closed"),
    ERROR_SHOWN("error_shown"),
    ;

    companion object {
        fun fromWire(value: String): AnalyticsEvent? = entries.firstOrNull { it.wire == value }
    }
}

enum class GadgetCorner(val wire: String) {
    TOP_RIGHT("top-right"),
    BOTTOM_RIGHT("bottom-right"),
    ;

    companion object {
        fun fromWire(value: String): GadgetCorner? = entries.firstOrNull { it.wire == value }
    }
}

data class RoutingRuleConfig(
    val id: String? = null,
    val host: String,
    val includeSubdomains: Boolean = false,
    val pathPrefix: String? = null,
    val action: WebbyAction,
)

data class RulesConfig(
    val defaultAction: WebbyAction = WebbyAction.BLOCK,
    val strictAllowlist: Boolean = true,
    val allowlist: List<String> = emptyList(),
    val blocklist: List<String> = emptyList(),
    val routingRules: List<RoutingRuleConfig> = emptyList(),
)

data class ThemeConfig(
    val mode: ThemeMode = ThemeMode.AUTO,
    val preset: ThemePreset = ThemePreset.WEBBY,
    val accent: String = "#8B84FF",
    val cornerRadius: Double = 24.0,
    val glassIntensity: Double = 0.72,
)

data class ToolbarConfig(
    val back: Boolean = true,
    val forward: Boolean = true,
    val reload: Boolean = true,
    val share: Boolean = true,
    val openExternally: Boolean = true,
    val close: Boolean = true,
)

data class GadgetConfig(
    val preferredCorner: GadgetCorner = GadgetCorner.BOTTOM_RIGHT,
    val visiblePortion: Double = 0.1,
    val draggable: Boolean = true,
    val tiltDegrees: Double = 4.0,
)

data class TimerConfig(
    val mode: TimerMode = TimerMode.ACTIVE_VISIBLE,
    val requiredSeconds: Int = 10,
    val pauseWhenMinimized: Boolean = true,
    val pauseWhenLoading: Boolean = true,
)

data class SessionConfig(
    val mode: SessionMode = SessionMode.ISOLATED,
    val clearOnClose: Boolean = true,
    val retentionDays: Int = 0,
)

data class AnalyticsConfig(
    val enabled: Boolean = false,
    val events: List<AnalyticsEvent> = emptyList(),
)

data class ErrorsConfig(
    val mode: ErrorDisplayMode = ErrorDisplayMode.INLINE,
    val showErrorCode: Boolean = false,
    val blockedTitle: String = "Link blocked",
    val blockedMessage: String = "This link cannot be opened in Webby.",
    val offlineMessage: String = "You appear to be offline.",
    val genericMessage: String = "This page could not be loaded.",
)

/**
 * Fully materialized schemaVersion 1 configuration.
 *
 * Defaults deny every URL while keeping the browser surface usable. Invalid
 * local input always resolves to these defaults rather than granting access.
 */
data class WebbyConfig(
    val schemaVersion: Int = 1,
    val environment: WebbyEnvironment = WebbyEnvironment.PRODUCTION,
    val rules: RulesConfig = RulesConfig(),
    val theme: ThemeConfig = ThemeConfig(),
    val toolbar: ToolbarConfig = ToolbarConfig(),
    val gadget: GadgetConfig = GadgetConfig(),
    val timer: TimerConfig = TimerConfig(),
    val session: SessionConfig = SessionConfig(),
    val analytics: AnalyticsConfig = AnalyticsConfig(),
    val errors: ErrorsConfig = ErrorsConfig(),
) {
    fun toPolicyConfig(): PolicyConfig {
        return PolicyConfig(
            defaultAction = rules.defaultAction,
            strictAllowlist = rules.strictAllowlist,
            allowlist = rules.allowlist,
            blocklist = rules.blocklist,
            routingRules = rules.routingRules.map { rule ->
                RoutingRule(
                    id = rule.id,
                    host = rule.host,
                    includeSubdomains = rule.includeSubdomains,
                    pathPrefix = rule.pathPrefix,
                    action = rule.action,
                )
            },
        )
    }
}

val SAFE_DEFAULT_CONFIG: WebbyConfig = WebbyConfig()

/** Java-friendly access point for native framework registrations. */
object WebbyConfigDefaults {
    @JvmField
    val SAFE: WebbyConfig = SAFE_DEFAULT_CONFIG
}
