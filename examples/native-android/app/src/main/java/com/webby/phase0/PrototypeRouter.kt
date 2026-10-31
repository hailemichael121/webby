package com.webby.phase0

import com.webby.core.PolicyEngine
import com.webby.core.WebbyAction
import com.webby.sdk.config.SAFE_DEFAULT_CONFIG
import com.webby.sdk.config.TimerConfig
import com.webby.sdk.config.WebbyConfig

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
    private val lock = Any()

    @Volatile
    private var engine = PolicyEngine(SAFE_DEFAULT_CONFIG.toPolicyConfig())

    @Volatile
    private var timer = SAFE_DEFAULT_CONFIG.timer

    fun configure(config: WebbyConfig) {
        synchronized(lock) {
            engine = PolicyEngine(config.toPolicyConfig())
            timer = config.timer
        }
    }

    fun timerConfig(): TimerConfig = timer

    fun evaluate(rawUrl: String): RouteDecision {
        return toRouteDecision(engine.evaluate(rawUrl), rawUrl)
    }

    fun evaluateCore(rawUrl: String) = engine.evaluate(rawUrl)

    fun policyEngine(): PolicyEngine = engine

    private fun toRouteDecision(
        decision: com.webby.core.PolicyDecision,
        rawUrl: String? = null,
    ): RouteDecision {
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
