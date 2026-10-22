package com.webby.core

val POLICY_ACTION_RANK: Map<WebbyAction, Int> = mapOf(
    WebbyAction.BLOCK to 5,
    WebbyAction.ASK to 4,
    WebbyAction.SYSTEM_AUTH to 3,
    WebbyAction.EXTERNAL to 2,
    WebbyAction.IN_APP to 1,
)

class PolicyEngine(config: PolicyConfig = PolicyConfig.DEFAULT) {
    private val policy = NormalizedPolicy.from(config)

    fun evaluate(url: String): PolicyDecision {
        val normalized = UrlNormalizer.normalize(url)
        if (normalized is NormalizeResult.Failure) {
            return PolicyDecision(
                action = WebbyAction.BLOCK,
                normalizedUrl = null,
                reason = normalized.reason,
                matchedRule = PolicyMatch("url_parser", PolicyMatchKind.PARSE),
                errorCode = normalized.errorCode,
            )
        }

        val target = (normalized as NormalizeResult.Success).value
        if (target is NormalizedExternalUrl) {
            return PolicyDecision(
                action = WebbyAction.EXTERNAL,
                normalizedUrl = target.url,
                reason = PolicyReason.SPECIAL_SCHEME_HANDOFF,
                matchedRule = PolicyMatch(
                    "scheme:${target.scheme}",
                    PolicyMatchKind.SPECIAL_SCHEME,
                ),
            )
        }

        val web = target as NormalizedHttpsUrl
        val mandatory = matchMandatoryAuth(web.host, web.path)
        if (mandatory != null) {
            return PolicyDecision(
                action = WebbyAction.SYSTEM_AUTH,
                normalizedUrl = web.url,
                reason = PolicyReason.MANDATORY_AUTH,
                matchedRule = PolicyMatch(mandatory.id, PolicyMatchKind.MANDATORY_AUTH),
            )
        }

        val blocklistMatch = policy.blocklist.firstOrNull {
            matchesHostPattern(web.host, it)
        }
        if (blocklistMatch != null) {
            return blocked(
                PolicyReason.BLOCKLIST,
                PolicyMatch("blocklist:${formatPattern(blocklistMatch)}", PolicyMatchKind.BLOCKLIST),
            )
        }

        if (policy.strictAllowlist &&
            policy.allowlist.none { matchesHostPattern(web.host, it) }
        ) {
            return blocked(
                PolicyReason.STRICT_ALLOWLIST,
                PolicyMatch("strict_allowlist", PolicyMatchKind.ALLOWLIST),
            )
        }

        val routing = findRoutingCandidate(web.host, web.path)
        if (routing != null) {
            val match = PolicyMatch(routing.rule.id, PolicyMatchKind.ROUTING)
            if (routing.rule.action == WebbyAction.BLOCK) {
                return blocked(PolicyReason.ROUTING_RULE, match)
            }
            return PolicyDecision(
                action = routing.rule.action,
                normalizedUrl = web.url,
                reason = PolicyReason.ROUTING_RULE,
                matchedRule = match,
            )
        }

        if (policy.defaultAction == WebbyAction.BLOCK) {
            return blocked(
                PolicyReason.DEFAULT_ACTION,
                PolicyMatch("default", PolicyMatchKind.DEFAULT),
            )
        }

        return PolicyDecision(
            action = policy.defaultAction,
            normalizedUrl = web.url,
            reason = PolicyReason.DEFAULT_ACTION,
            matchedRule = PolicyMatch("default", PolicyMatchKind.DEFAULT),
        )
    }

    fun evaluateRedirectChain(
        startUrl: String,
        redirectTargets: List<String>,
    ): RedirectChainResult {
        val hops = ArrayList<RedirectHop>(redirectTargets.size + 1)
        val urls = listOf(startUrl) + redirectTargets
        for (url in urls) {
            val decision = evaluate(url)
            hops.add(RedirectHop(url, decision))
            if (decision.action != WebbyAction.IN_APP) {
                break
            }
        }

        return RedirectChainResult(
            startUrl = startUrl,
            hops = hops,
            finalDecision = hops.last().decision,
        )
    }

    private fun findRoutingCandidate(host: String, path: String): RoutingCandidate? {
        var best: RoutingCandidate? = null
        for (rule in policy.routingRules) {
            if (!matchesRuleHost(host, rule)) {
                continue
            }
            if (rule.pathPrefix != null && !matchesPathPrefix(path, rule.pathPrefix)) {
                continue
            }

            val specificity = (rule.pathPrefix?.length ?: 0) * 2 +
                if (host == rule.host) 1 else 0
            val candidate = RoutingCandidate(rule, specificity)
            if (best == null) {
                best = candidate
                continue
            }

            val candidateRank = POLICY_ACTION_RANK.getValue(rule.action)
            val bestRank = POLICY_ACTION_RANK.getValue(best.rule.action)
            if (candidateRank > bestRank ||
                (candidateRank == bestRank && specificity > best.specificity)
            ) {
                best = candidate
            }
        }
        return best
    }

    private fun blocked(reason: PolicyReason, match: PolicyMatch): PolicyDecision {
        return PolicyDecision(
            action = WebbyAction.BLOCK,
            normalizedUrl = null,
            reason = reason,
            matchedRule = match,
            errorCode = WebbyErrorCode.BLOCKED_BY_POLICY,
        )
    }

    private data class RoutingCandidate(
        val rule: NormalizedRoutingRule,
        val specificity: Int,
    )
}

fun evaluateUrl(
    url: String,
    config: PolicyConfig = PolicyConfig.DEFAULT,
): PolicyDecision {
    return PolicyEngine(config).evaluate(url)
}

fun evaluateRedirectChain(
    startUrl: String,
    redirectTargets: List<String>,
    config: PolicyConfig = PolicyConfig.DEFAULT,
): RedirectChainResult {
    return PolicyEngine(config).evaluateRedirectChain(startUrl, redirectTargets)
}

private class NormalizedPolicy(
    val defaultAction: WebbyAction,
    val strictAllowlist: Boolean,
    val allowlist: List<HostPattern>,
    val blocklist: List<HostPattern>,
    val routingRules: List<NormalizedRoutingRule>,
) {
    companion object {
        fun from(config: PolicyConfig): NormalizedPolicy {
            return NormalizedPolicy(
                defaultAction = config.defaultAction,
                strictAllowlist = config.strictAllowlist,
                allowlist = config.allowlist.mapNotNull(::canonicalizeHostPattern),
                blocklist = config.blocklist.mapNotNull(::canonicalizeHostPattern),
                routingRules = config.routingRules.mapIndexedNotNull { index, rule ->
                    normalizeRoutingRule(rule, index)
                },
            )
        }
    }
}

private fun formatPattern(pattern: HostPattern): String {
    return if (pattern.wildcard) "*.${pattern.host}" else pattern.host
}
