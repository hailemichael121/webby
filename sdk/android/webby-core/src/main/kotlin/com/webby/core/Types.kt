package com.webby.core

enum class WebbyAction(val wire: String) {
    IN_APP("in_app"),
    EXTERNAL("external"),
    SYSTEM_AUTH("system_auth"),
    ASK("ask"),
    BLOCK("block"),
    ;

    companion object {
        fun fromWire(value: String): WebbyAction? = entries.firstOrNull { it.wire == value }
    }
}

enum class PolicyReason(val wire: String) {
    INVALID_URL("invalid_url"),
    CLEARTEXT_HTTP("cleartext_http"),
    NONSTANDARD_PORT("nonstandard_port"),
    UNSUPPORTED_SCHEME("unsupported_scheme"),
    SPECIAL_SCHEME_HANDOFF("special_scheme_handoff"),
    MANDATORY_AUTH("mandatory_auth"),
    BLOCKLIST("blocklist"),
    STRICT_ALLOWLIST("strict_allowlist"),
    ROUTING_RULE("routing_rule"),
    DEFAULT_ACTION("default_action"),
}

enum class WebbyErrorCode(val wire: String) {
    INVALID_URL("INVALID_URL"),
    BLOCKED_BY_POLICY("BLOCKED_BY_POLICY"),
    REQUIRES_SYSTEM_AUTH("REQUIRES_SYSTEM_AUTH"),
    UNSUPPORTED_SCHEME("UNSUPPORTED_SCHEME"),
    NAVIGATION_FAILED("NAVIGATION_FAILED"),
    SSL_ERROR("SSL_ERROR"),
    NETWORK_OFFLINE("NETWORK_OFFLINE"),
    NAVIGATION_TIMEOUT("NAVIGATION_TIMEOUT"),
    CONFIG_INVALID("CONFIG_INVALID"),
    CONFIG_SIGNATURE_INVALID("CONFIG_SIGNATURE_INVALID"),
    UNSUPPORTED_PLATFORM_FEATURE("UNSUPPORTED_PLATFORM_FEATURE"),
    SESSION_CLOSED("SESSION_CLOSED"),
    VERIFICATION_FAILED("VERIFICATION_FAILED"),
}

enum class PolicyMatchKind(val wire: String) {
    PARSE("parse"),
    MANDATORY_AUTH("mandatory_auth"),
    BLOCKLIST("blocklist"),
    ALLOWLIST("allowlist"),
    ROUTING("routing"),
    SPECIAL_SCHEME("special_scheme"),
    DEFAULT("default"),
}

data class PolicyMatch(
    val id: String,
    val kind: PolicyMatchKind,
)

data class RoutingRule(
    val id: String? = null,
    val host: String,
    val includeSubdomains: Boolean = false,
    val pathPrefix: String? = null,
    val action: WebbyAction,
)

data class PolicyConfig(
    val defaultAction: WebbyAction = WebbyAction.BLOCK,
    val strictAllowlist: Boolean = false,
    val allowlist: List<String> = emptyList(),
    val blocklist: List<String> = emptyList(),
    val routingRules: List<RoutingRule> = emptyList(),
) {
    companion object {
        val DEFAULT = PolicyConfig()
    }
}

data class PolicyDecision(
    val action: WebbyAction,
    val normalizedUrl: String?,
    val reason: PolicyReason,
    val matchedRule: PolicyMatch?,
    val errorCode: WebbyErrorCode? = null,
)

data class RedirectHop(
    val url: String,
    val decision: PolicyDecision,
)

data class RedirectChainResult(
    val startUrl: String,
    val hops: List<RedirectHop>,
    val finalDecision: PolicyDecision,
)

sealed interface NormalizedUrl {
    val url: String
}

data class NormalizedHttpsUrl(
    override val url: String,
    val host: String,
    val path: String,
) : NormalizedUrl

data class NormalizedExternalUrl(
    override val url: String,
    val scheme: String,
) : NormalizedUrl

sealed interface NormalizeResult {
    data class Success(val value: NormalizedUrl) : NormalizeResult

    data class Failure(
        val errorCode: WebbyErrorCode,
        val reason: PolicyReason,
    ) : NormalizeResult
}
