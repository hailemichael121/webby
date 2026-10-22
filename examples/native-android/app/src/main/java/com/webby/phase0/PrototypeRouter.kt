package com.webby.phase0

import com.webby.core.PolicyConfig
import com.webby.core.PolicyEngine
import com.webby.core.WebbyAction

enum class RouteAction {
    IN_APP,
    BLOCKED,
    EXTERNAL,
    ASK,
    SYSTEM_AUTH,
}

data class RouteDecision(
    val action: RouteAction,
    val normalizedUrl: String?,
    val reason: String,
)

object PrototypeRouter {
    private val engine = PolicyEngine(
        PolicyConfig(
            defaultAction = WebbyAction.IN_APP,
            strictAllowlist = true,
            allowlist = listOf(
                "example.com",
                "www.example.com",
                "example.org",
                "www.example.org",
            ),
            blocklist = listOf(
                "webby.test",
                "*.webby.test",
            ),
        ),
    )

    fun evaluate(rawUrl: String): RouteDecision {
        val decision = engine.evaluate(rawUrl)
        val action = when (decision.action) {
            WebbyAction.IN_APP -> RouteAction.IN_APP
            WebbyAction.BLOCK -> RouteAction.BLOCKED
            WebbyAction.EXTERNAL -> RouteAction.EXTERNAL
            WebbyAction.ASK -> RouteAction.ASK
            WebbyAction.SYSTEM_AUTH -> RouteAction.SYSTEM_AUTH
        }
        return RouteDecision(
            action = action,
            normalizedUrl = decision.normalizedUrl ?: rawUrl,
            reason = decision.reason.wire,
        )
    }
}
