package com.webby.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PolicyEngineTest {
    @Test
    fun defaultPolicyFailsClosedForHttps() {
        val decision = evaluateUrl("https://example.com/")
        assertEquals(WebbyAction.BLOCK, decision.action)
        assertEquals(PolicyReason.DEFAULT_ACTION, decision.reason)
        assertEquals(WebbyErrorCode.BLOCKED_BY_POLICY, decision.errorCode)
        assertNull(decision.normalizedUrl)
    }

    @Test
    fun normalizationCanonicalizesHostAndDefaultPort() {
        val decision = evaluateUrl(
            "HTTPS://EXAMPLE.COM./Path?x=1",
            PolicyConfig(defaultAction = WebbyAction.IN_APP),
        )
        assertEquals("https://example.com/Path?x=1", decision.normalizedUrl)

        val defaultPort = evaluateUrl(
            "https://example.com:443/",
            PolicyConfig(defaultAction = WebbyAction.IN_APP),
        )
        assertEquals("https://example.com/", defaultPort.normalizedUrl)
    }

    @Test
    fun exactAllowlistHostsStayInApp() {
        val config = PolicyConfig(
            defaultAction = WebbyAction.IN_APP,
            strictAllowlist = true,
            allowlist = listOf(
                "example.com",
                "www.example.com",
                "example.org",
                "www.example.org",
            ),
            blocklist = listOf("webby.test", "*.webby.test"),
        )
        listOf(
            "https://example.com/",
            "https://www.example.com/",
            "https://example.org/",
            "https://www.example.org/",
        ).forEach { url ->
            val decision = evaluateUrl(url, config)
            assertEquals("$url ${decision.reason}", WebbyAction.IN_APP, decision.action)
        }
    }

    @Test
    fun idnLookalikesNeverMatchAnAsciiAllowlist() {
        val config = PolicyConfig(
            strictAllowlist = true,
            allowlist = listOf("apple.com"),
        )
        val decision = evaluateUrl("https://\u0430pple.com/", config)
        assertEquals(WebbyAction.BLOCK, decision.action)
        assertEquals(PolicyReason.STRICT_ALLOWLIST, decision.reason)
    }

    @Test
    fun wildcardMatchesOnlyStrictSubdomains() {
        val pattern = canonicalizeHostPattern("*.example.com")
        assertNotNull(pattern)
        assertTrue(matchesHostPattern("api.example.com", pattern!!))
        assertFalse(matchesHostPattern("example.com", pattern))
        assertFalse(matchesHostPattern("evilexample.com", pattern))
    }

    @Test
    fun includeSubdomainsPatternIncludesApex() {
        val rule = normalizeRoutingRule(
            RoutingRule(
                host = "example.com",
                includeSubdomains = true,
                action = WebbyAction.BLOCK,
            ),
            0,
        )
        assertNotNull(rule)
        assertTrue(matchesRuleHost("example.com", rule!!))
        assertTrue(matchesRuleHost("www.example.com", rule))
        assertFalse(matchesRuleHost("evilexample.com", rule))
    }

    @Test
    fun pathPrefixesUseDecodedSegmentBoundaries() {
        assertTrue(matchesPathPrefix("/news/42", "/news"))
        assertTrue(matchesPathPrefix("/news", "/news"))
        assertTrue(matchesPathPrefix("/n%65ws/42", "/news"))
        assertFalse(matchesPathPrefix("/newsletter", "/news"))
        assertEquals("/news/42", normalizePathPrefix("/n%65ws/42"))
    }

    @Test
    fun mandatoryAuthCannotBeOverriddenByApplicationConfig() {
        val config = PolicyConfig(
            defaultAction = WebbyAction.IN_APP,
            blocklist = listOf("accounts.google.com"),
        )
        val decision = evaluateUrl(
            "https://accounts.google.com/o/oauth2/v2/auth?client_id=demo",
            config,
        )
        assertEquals(WebbyAction.SYSTEM_AUTH, decision.action)
        assertEquals(PolicyReason.MANDATORY_AUTH, decision.reason)
        assertEquals(PolicyMatchKind.MANDATORY_AUTH, decision.matchedRule?.kind)
        assertEquals("1.0.0", MANDATORY_AUTH_POLICY_VERSION)
    }

    @Test
    fun moreRestrictiveRoutingRuleWins() {
        val config = PolicyConfig(
            defaultAction = WebbyAction.IN_APP,
            routingRules = listOf(
                RoutingRule(host = "example.com", action = WebbyAction.IN_APP),
                RoutingRule(host = "example.com", pathPrefix = "/private", action = WebbyAction.BLOCK),
            ),
        )
        assertEquals(WebbyAction.IN_APP, evaluateUrl("https://example.com/news", config).action)
        assertEquals(WebbyAction.BLOCK, evaluateUrl("https://example.com/private", config).action)
    }

    @Test
    fun redirectChainStopsAtFirstNonInAppDecision() {
        val config = PolicyConfig(
            defaultAction = WebbyAction.IN_APP,
            blocklist = listOf("attacker.invalid"),
        )
        val result = evaluateRedirectChain(
            "https://example.com/start",
            listOf("https://attacker.invalid/final", "https://example.com/end"),
            config,
        )
        assertEquals(2, result.hops.size)
        assertEquals(WebbyAction.BLOCK, result.finalDecision.action)
        assertEquals(PolicyReason.BLOCKLIST, result.finalDecision.reason)
    }

    @Test
    fun unsupportedAndMalformedUrlsFailClosed() {
        listOf(
            "",
            "not-a-url",
            "http://example.com/",
            "file:///tmp/secret",
            "javascript:alert(1)",
            "https://example.com@evil.test/",
            "https://example.com:444/",
            "https://example.com/%zz",
            "https://[::1]/",
        ).forEach { url ->
            val decision = evaluateUrl(url, PolicyConfig(defaultAction = WebbyAction.IN_APP))
            assertEquals(url, WebbyAction.BLOCK, decision.action)
            assertNull(url, decision.normalizedUrl)
        }
    }

    @Test
    fun externalSchemesAreHandoffOnlyAndHostless() {
        val handoff = evaluateUrl(
            "tel:+15551234567",
            PolicyConfig(defaultAction = WebbyAction.IN_APP),
        )
        assertEquals(WebbyAction.EXTERNAL, handoff.action)
        assertEquals("tel:+15551234567", handoff.normalizedUrl)

        val malformed = evaluateUrl(
            "mailto://attacker.invalid",
            PolicyConfig(defaultAction = WebbyAction.IN_APP),
        )
        assertEquals(WebbyAction.BLOCK, malformed.action)
    }

    @Test
    fun invalidPatternsNeverGrantAccess() {
        val config = PolicyConfig(
            strictAllowlist = true,
            allowlist = listOf("https://example.com", "*.", "exa mple.com", "*example.com"),
        )
        assertEquals(
            WebbyAction.BLOCK,
            evaluateUrl("https://example.com/", config).action,
        )
    }

    @Test
    fun blocklistRunsBeforeStrictAllowlist() {
        val config = PolicyConfig(
            strictAllowlist = true,
            allowlist = listOf("example.com"),
            blocklist = listOf("example.com"),
        )
        val decision = evaluateUrl("https://example.com/", config)
        assertEquals(WebbyAction.BLOCK, decision.action)
        assertEquals(PolicyReason.BLOCKLIST, decision.reason)
        assertEquals("blocklist:example.com", decision.matchedRule?.id)
    }
}
