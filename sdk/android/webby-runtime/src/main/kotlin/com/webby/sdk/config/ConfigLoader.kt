package com.webby.sdk.config

import com.webby.core.WebbyAction
import com.webby.core.canonicalizeHostPattern
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

sealed interface ConfigValidationResult {
    data class Success(val config: WebbyConfig) : ConfigValidationResult

    data class Failure(val errors: List<String>) : ConfigValidationResult
}

data class ConfigParseResult(
    val config: WebbyConfig,
    val usedFallback: Boolean,
    val errors: List<String>,
)

/**
 * Strict parser for local schemaVersion 1 configuration.
 *
 * Validation never throws, never echoes input values, and never grants access
 * on failure. Unknown properties, malformed host patterns, invalid enums, and
 * out-of-range values are rejected.
 */
object ConfigLoader {
    private val json = Json {
        ignoreUnknownKeys = false
        isLenient = false
        allowSpecialFloatingPointValues = false
    }

    private val ROOT_KEYS = setOf(
        "schemaVersion",
        "environment",
        "rules",
        "theme",
        "toolbar",
        "gadget",
        "timer",
        "session",
        "analytics",
        "errors",
    )
    private val RULE_KEYS = setOf(
        "defaultAction",
        "strictAllowlist",
        "allowlist",
        "blocklist",
        "routingRules",
    )
    private val ROUTING_KEYS = setOf(
        "id",
        "host",
        "includeSubdomains",
        "pathPrefix",
        "action",
    )
    private val THEME_KEYS = setOf(
        "mode",
        "preset",
        "accent",
        "cornerRadius",
        "glassIntensity",
    )
    private val TOOLBAR_KEYS = setOf(
        "back",
        "forward",
        "reload",
        "share",
        "openExternally",
        "close",
    )
    private val GADGET_KEYS = setOf(
        "preferredCorner",
        "visiblePortion",
        "draggable",
        "tiltDegrees",
    )
    private val TIMER_KEYS = setOf(
        "mode",
        "requiredSeconds",
        "pauseWhenMinimized",
        "pauseWhenLoading",
    )
    private val SESSION_KEYS = setOf(
        "mode",
        "clearOnClose",
        "retentionDays",
    )
    private val ANALYTICS_KEYS = setOf("enabled", "events")
    private val ERROR_KEYS = setOf(
        "mode",
        "showErrorCode",
        "blockedTitle",
        "blockedMessage",
        "offlineMessage",
        "genericMessage",
    )

    fun validateConfig(input: String): ConfigValidationResult {
        val element = try {
            json.parseToJsonElement(input)
        } catch (_: Exception) {
            return ConfigValidationResult.Failure(listOf("/: configuration is not valid JSON"))
        }
        return validateConfig(element)
    }

    fun validateConfig(input: JsonElement): ConfigValidationResult {
        val parser = Parser()
        return parser.parse(input)
    }

    fun parseConfigOrFallback(input: String?): ConfigParseResult {
        if (input == null) {
            return fallback(listOf("/: configuration is missing"))
        }
        return when (val result = validateConfig(input)) {
            is ConfigValidationResult.Success -> ConfigParseResult(
                config = result.config,
                usedFallback = false,
                errors = emptyList(),
            )

            is ConfigValidationResult.Failure -> fallback(result.errors)
        }
    }

    private fun fallback(errors: List<String>): ConfigParseResult {
        return ConfigParseResult(
            config = SAFE_DEFAULT_CONFIG,
            usedFallback = true,
            errors = errors,
        )
    }

    private class Parser {
        private val errors = ArrayList<String>()

        fun parse(input: JsonElement): ConfigValidationResult {
            if (input !is JsonObject) {
                return ConfigValidationResult.Failure(listOf("/: expected an object"))
            }
            rejectUnknown(input, ROOT_KEYS, "/")

            val schemaVersion = requiredInt(input, "schemaVersion", "/schemaVersion", 1, 1)
            if (schemaVersion == null) {
                error("/schemaVersion: expected integer 1")
            }

            val environment = optionalEnum(
                input["environment"],
                "/environment",
                WebbyEnvironment::fromWire,
            )
            val rules = parseRules(input["rules"])
            val theme = parseTheme(input["theme"])
            val toolbar = parseToolbar(input["toolbar"])
            val gadget = parseGadget(input["gadget"])
            val timer = parseTimer(input["timer"])
            val session = parseSession(input["session"])
            val analytics = parseAnalytics(input["analytics"])
            val errorsConfig = parseErrors(input["errors"])

            if (errors.isNotEmpty()) {
                return ConfigValidationResult.Failure(errors.toList())
            }

            val base = SAFE_DEFAULT_CONFIG
            return ConfigValidationResult.Success(
                WebbyConfig(
                    schemaVersion = 1,
                    environment = environment ?: base.environment,
                    rules = rules ?: base.rules,
                    theme = theme ?: base.theme,
                    toolbar = toolbar ?: base.toolbar,
                    gadget = gadget ?: base.gadget,
                    timer = timer ?: base.timer,
                    session = session ?: base.session,
                    analytics = analytics ?: base.analytics,
                    errors = errorsConfig ?: base.errors,
                ),
            )
        }

        private fun parseRules(element: JsonElement?): RulesConfig? {
            val value = optionalObject(element, "/rules", RULE_KEYS) ?: return null
            val base = SAFE_DEFAULT_CONFIG.rules
            return RulesConfig(
                defaultAction = optionalAction(value["defaultAction"], "/rules/defaultAction")
                    ?: base.defaultAction,
                strictAllowlist = optionalBoolean(value, "strictAllowlist", "/rules/strictAllowlist")
                    ?: base.strictAllowlist,
                allowlist = parseHostList(value["allowlist"], "/rules/allowlist") ?: base.allowlist,
                blocklist = parseHostList(value["blocklist"], "/rules/blocklist") ?: base.blocklist,
                routingRules = parseRoutingRules(value["routingRules"])
                    ?: base.routingRules,
            )
        }

        private fun parseRoutingRules(element: JsonElement?): List<RoutingRuleConfig>? {
            if (element == null) return null
            if (element !is JsonArray) {
                error("/rules/routingRules: expected array")
                return null
            }
            if (element.size > 500) {
                error("/rules/routingRules: expected at most 500 items")
                return null
            }

            val rules = ArrayList<RoutingRuleConfig>(element.size)
            element.forEachIndexed { index, item ->
                val path = "/rules/routingRules/$index"
                if (item !is JsonObject) {
                    error("$path: expected object")
                    return@forEachIndexed
                }
                rejectUnknown(item, ROUTING_KEYS, path)

                val host = requiredHost(item["host"], "$path/host")
                val action = requiredAction(item["action"], "$path/action")
                val id = optionalString(item["id"], "$path/id", 1, 64, RULE_ID_PATTERN)
                val includeSubdomains =
                    optionalBoolean(item, "includeSubdomains", "$path/includeSubdomains") ?: false
                val pathPrefix = optionalString(
                    item["pathPrefix"],
                    "$path/pathPrefix",
                    1,
                    2048,
                    PATH_PREFIX_PATTERN,
                )

                if (host != null && action != null) {
                    rules += RoutingRuleConfig(
                        id = id,
                        host = host,
                        includeSubdomains = includeSubdomains,
                        pathPrefix = pathPrefix,
                        action = action,
                    )
                }
            }
            return rules
        }

        private fun parseTheme(element: JsonElement?): ThemeConfig? {
            val value = optionalObject(element, "/theme", THEME_KEYS) ?: return null
            val base = SAFE_DEFAULT_CONFIG.theme
            return ThemeConfig(
                mode = optionalEnum(value["mode"], "/theme/mode", ThemeMode::fromWire)
                    ?: base.mode,
                preset = optionalEnum(value["preset"], "/theme/preset", ThemePreset::fromWire)
                    ?: base.preset,
                accent = optionalString(
                    value["accent"],
                    "/theme/accent",
                    7,
                    7,
                    ACCENT_PATTERN,
                ) ?: base.accent,
                cornerRadius = optionalNumber(
                    value,
                    "cornerRadius",
                    "/theme/cornerRadius",
                    0.0,
                    48.0,
                ) ?: base.cornerRadius,
                glassIntensity = optionalNumber(
                    value,
                    "glassIntensity",
                    "/theme/glassIntensity",
                    0.0,
                    1.0,
                ) ?: base.glassIntensity,
            )
        }

        private fun parseToolbar(element: JsonElement?): ToolbarConfig? {
            val value = optionalObject(element, "/toolbar", TOOLBAR_KEYS) ?: return null
            val base = SAFE_DEFAULT_CONFIG.toolbar
            return ToolbarConfig(
                back = optionalBoolean(value, "back", "/toolbar/back") ?: base.back,
                forward = optionalBoolean(value, "forward", "/toolbar/forward") ?: base.forward,
                reload = optionalBoolean(value, "reload", "/toolbar/reload") ?: base.reload,
                share = optionalBoolean(value, "share", "/toolbar/share") ?: base.share,
                openExternally = optionalBoolean(
                    value,
                    "openExternally",
                    "/toolbar/openExternally",
                ) ?: base.openExternally,
                close = optionalBoolean(value, "close", "/toolbar/close") ?: base.close,
            )
        }

        private fun parseGadget(element: JsonElement?): GadgetConfig? {
            val value = optionalObject(element, "/gadget", GADGET_KEYS) ?: return null
            val base = SAFE_DEFAULT_CONFIG.gadget
            return GadgetConfig(
                preferredCorner = optionalEnum(
                    value["preferredCorner"],
                    "/gadget/preferredCorner",
                    GadgetCorner::fromWire,
                ) ?: base.preferredCorner,
                visiblePortion = optionalNumber(
                    value,
                    "visiblePortion",
                    "/gadget/visiblePortion",
                    0.05,
                    0.3,
                ) ?: base.visiblePortion,
                draggable = optionalBoolean(value, "draggable", "/gadget/draggable")
                    ?: base.draggable,
                tiltDegrees = optionalNumber(
                    value,
                    "tiltDegrees",
                    "/gadget/tiltDegrees",
                    0.0,
                    12.0,
                ) ?: base.tiltDegrees,
            )
        }

        private fun parseTimer(element: JsonElement?): TimerConfig? {
            val value = optionalObject(element, "/timer", TIMER_KEYS) ?: return null
            val base = SAFE_DEFAULT_CONFIG.timer
            return TimerConfig(
                mode = optionalEnum(value["mode"], "/timer/mode", TimerMode::fromWire)
                    ?: base.mode,
                requiredSeconds = optionalInt(
                    value,
                    "requiredSeconds",
                    "/timer/requiredSeconds",
                    0,
                    86_400,
                ) ?: base.requiredSeconds,
                pauseWhenMinimized = optionalBoolean(
                    value,
                    "pauseWhenMinimized",
                    "/timer/pauseWhenMinimized",
                ) ?: base.pauseWhenMinimized,
                pauseWhenLoading = optionalBoolean(
                    value,
                    "pauseWhenLoading",
                    "/timer/pauseWhenLoading",
                ) ?: base.pauseWhenLoading,
            )
        }

        private fun parseSession(element: JsonElement?): SessionConfig? {
            val value = optionalObject(element, "/session", SESSION_KEYS) ?: return null
            val base = SAFE_DEFAULT_CONFIG.session
            return SessionConfig(
                mode = optionalEnum(value["mode"], "/session/mode", SessionMode::fromWire)
                    ?: base.mode,
                clearOnClose = optionalBoolean(value, "clearOnClose", "/session/clearOnClose")
                    ?: base.clearOnClose,
                retentionDays = optionalInt(
                    value,
                    "retentionDays",
                    "/session/retentionDays",
                    0,
                    3_650,
                ) ?: base.retentionDays,
            )
        }

        private fun parseAnalytics(element: JsonElement?): AnalyticsConfig? {
            val value = optionalObject(element, "/analytics", ANALYTICS_KEYS) ?: return null
            val base = SAFE_DEFAULT_CONFIG.analytics
            return AnalyticsConfig(
                enabled = optionalBoolean(value, "enabled", "/analytics/enabled")
                    ?: base.enabled,
                events = parseEnumList(
                    value["events"],
                    "/analytics/events",
                    12,
                    AnalyticsEvent::fromWire,
                ) ?: base.events,
            )
        }

        private fun parseErrors(element: JsonElement?): ErrorsConfig? {
            val value = optionalObject(element, "/errors", ERROR_KEYS) ?: return null
            val base = SAFE_DEFAULT_CONFIG.errors
            return ErrorsConfig(
                mode = optionalEnum(value["mode"], "/errors/mode", ErrorDisplayMode::fromWire)
                    ?: base.mode,
                showErrorCode = optionalBoolean(
                    value,
                    "showErrorCode",
                    "/errors/showErrorCode",
                ) ?: base.showErrorCode,
                blockedTitle = optionalString(
                    value["blockedTitle"],
                    "/errors/blockedTitle",
                    1,
                    80,
                ) ?: base.blockedTitle,
                blockedMessage = optionalString(
                    value["blockedMessage"],
                    "/errors/blockedMessage",
                    1,
                    280,
                ) ?: base.blockedMessage,
                offlineMessage = optionalString(
                    value["offlineMessage"],
                    "/errors/offlineMessage",
                    1,
                    280,
                ) ?: base.offlineMessage,
                genericMessage = optionalString(
                    value["genericMessage"],
                    "/errors/genericMessage",
                    1,
                    280,
                ) ?: base.genericMessage,
            )
        }

        private fun parseHostList(element: JsonElement?, path: String): List<String>? {
            if (element == null) return null
            val array = requireArray(element, path, 500) ?: return null
            val values = ArrayList<String>(array.size)
            val seen = HashSet<String>()
            array.forEachIndexed { index, item ->
                val itemPath = "$path/$index"
                val value = requireString(item, itemPath, 1, 253)
                if (value == null) {
                    return@forEachIndexed
                }
                if (!HOST_PATTERN.matches(value) || canonicalizeHostPattern(value) == null) {
                    error("$itemPath: expected an exact host or explicit *.subdomain pattern")
                    return@forEachIndexed
                }
                if (!seen.add(value)) {
                    error("$itemPath: duplicate item")
                    return@forEachIndexed
                }
                values += value
            }
            return values
        }

        private fun <T> parseEnumList(
            element: JsonElement?,
            path: String,
            maxItems: Int,
            decoder: (String) -> T?,
        ): List<T>? {
            if (element == null) return null
            val array = requireArray(element, path, maxItems) ?: return null
            val values = ArrayList<T>(array.size)
            val seen = HashSet<String>()
            array.forEachIndexed { index, item ->
                val itemPath = "$path/$index"
                val raw = requireString(item, itemPath, 1, 128)
                if (raw == null) {
                    return@forEachIndexed
                }
                if (!seen.add(raw)) {
                    error("$itemPath: duplicate item")
                    return@forEachIndexed
                }
                val decoded = decoder(raw)
                if (decoded == null) {
                    error("$itemPath: unsupported value")
                    return@forEachIndexed
                }
                values += decoded
            }
            return values
        }

        private fun optionalObject(
            element: JsonElement?,
            path: String,
            allowedKeys: Set<String>,
        ): JsonObject? {
            if (element == null) return null
            if (element !is JsonObject) {
                error("$path: expected object")
                return null
            }
            rejectUnknown(element, allowedKeys, path)
            return element
        }

        private fun rejectUnknown(
            value: JsonObject,
            allowedKeys: Set<String>,
            path: String,
        ) {
            value.keys
                .filterNot { it in allowedKeys }
                .sorted()
                .forEach { key ->
                    error("$path/$key: unknown property")
                }
        }

        private fun requiredHost(element: JsonElement?, path: String): String? {
            val value = requireString(element, path, 1, 253) ?: return null
            if (!HOST_PATTERN.matches(value) || canonicalizeHostPattern(value) == null) {
                error("$path: expected an exact host or explicit *.subdomain pattern")
                return null
            }
            return value
        }

        private fun optionalAction(element: JsonElement?, path: String): WebbyAction? {
            val value = optionalString(element, path, 1, 32) ?: return null
            val action = WebbyAction.fromWire(value)
            if (action == null) {
                error("$path: unsupported action")
            }
            return action
        }

        private fun requiredAction(element: JsonElement?, path: String): WebbyAction? {
            val value = optionalAction(element, path)
            if (element == null) {
                error("$path: expected action")
            }
            return value
        }

        private fun <T> optionalEnum(
            element: JsonElement?,
            path: String,
            decoder: (String) -> T?,
        ): T? {
            if (element == null) return null
            val raw = requireString(element, path, 1, 64) ?: return null
            val value = decoder(raw)
            if (value == null) {
                error("$path: unsupported value")
            }
            return value
        }

        private fun optionalString(
            element: JsonElement?,
            path: String,
            minLength: Int,
            maxLength: Int,
            pattern: Regex? = null,
        ): String? {
            if (element == null) return null
            val value = requireString(element, path, minLength, maxLength) ?: return null
            if (pattern != null && !pattern.matches(value)) {
                error("$path: expected a valid value")
                return null
            }
            return value
        }

        private fun requireString(
            element: JsonElement?,
            path: String,
            minLength: Int,
            maxLength: Int,
        ): String? {
            if (element !is JsonPrimitive || !element.isString) {
                error("$path: expected string")
                return null
            }
            val value = element.content
            if (value.length !in minLength..maxLength) {
                error("$path: expected string length $minLength..$maxLength")
                return null
            }
            return value
        }

        private fun optionalBoolean(
            value: JsonObject,
            key: String,
            path: String,
        ): Boolean? {
            val element = value[key] ?: return null
            if (element !is JsonPrimitive || element.isString) {
                error("$path: expected boolean")
                return null
            }
            val decoded = element.booleanOrNull
            if (decoded == null) {
                error("$path: expected boolean")
            }
            return decoded
        }

        private fun optionalNumber(
            value: JsonObject,
            key: String,
            path: String,
            minimum: Double,
            maximum: Double,
        ): Double? {
            val element = value[key] ?: return null
            if (element !is JsonPrimitive || element.isString) {
                error("$path: expected number")
                return null
            }
            val decoded = element.doubleOrNull
            if (decoded == null || !decoded.isFinite() || decoded < minimum || decoded > maximum) {
                error("$path: expected number $minimum..$maximum")
                return null
            }
            return decoded
        }

        private fun optionalInt(
            value: JsonObject,
            key: String,
            path: String,
            minimum: Int,
            maximum: Int,
        ): Int? {
            val element = value[key] ?: return null
            if (element !is JsonPrimitive || element.isString) {
                error("$path: expected integer")
                return null
            }
            val decoded = element.intOrNull
            if (decoded == null) {
                error("$path: expected integer")
                return null
            }
            val number = element.doubleOrNull
            if (number == null || number % 1.0 != 0.0 || decoded !in minimum..maximum) {
                error("$path: expected integer $minimum..$maximum")
                return null
            }
            return decoded
        }

        private fun requiredInt(
            value: JsonObject,
            key: String,
            path: String,
            minimum: Int,
            maximum: Int,
        ): Int? {
            if (value[key] == null) {
                error("$path: expected integer $minimum..$maximum")
                return null
            }
            return optionalInt(value, key, path, minimum, maximum)
        }

        private fun requireArray(
            element: JsonElement,
            path: String,
            maxItems: Int,
        ): JsonArray? {
            if (element !is JsonArray) {
                error("$path: expected array")
                return null
            }
            if (element.size > maxItems) {
                error("$path: expected at most $maxItems items")
                return null
            }
            return element
        }

        private fun error(message: String) {
            errors += message
        }
    }

    private val HOST_PATTERN = Regex(
        "^(?:\\*\\.)?[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?" +
            "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*\\.?$",
    )
    private val PATH_PREFIX_PATTERN = Regex("^/[^\\u0000-\\u001f\\u007f]*$")
    private val ACCENT_PATTERN = Regex("^#[0-9A-Fa-f]{6}$")
    private val RULE_ID_PATTERN = Regex("^[A-Za-z0-9._-]+$")
}
