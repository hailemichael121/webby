package com.webby.phase0

import com.webby.sdk.config.ConfigLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class PrototypeRouterTest {

    @Before
    fun configureDemoPolicy() {
        val json = File("src/main/assets/webby-config.json").readText()
        val config = ConfigLoader.parseConfigOrFallback(json)
        assertTrue(config.errors.toString(), !config.usedFallback)
        PrototypeRouter.configure(config.config)
    }

    @Test
    fun allowedHttpsDestinationsStayInApp() {
        val cases = listOf(
            "https://example.com/",
            "https://example.com/path?query=value#fragment",
            "https://www.example.com/",
            "https://example.org/",
            "https://www.example.org/",
            "HTTPS://EXAMPLE.COM./",
            "https://example.com:443/",
        )
        cases.forEach { url ->
            val decision = PrototypeRouter.evaluate(url)
            assertEquals(url, RouteAction.IN_APP, decision.action)
            assertNotNull(decision.normalizedUrl)
        }
    }

    @Test
    fun cleartextAndUnsupportedSchemesAreBlocked() {
        val cases = listOf(
            "http://example.com/",
            "file:///data/local/tmp/secret",
            "javascript:alert(1)",
            "intent://example.com/#Intent;scheme=https;end",
            "ftp://example.com/",
        )
        cases.forEach { url ->
            val decision = PrototypeRouter.evaluate(url)
            assertEquals(url, RouteAction.BLOCKED, decision.action)
            assertEquals(url, decision.normalizedUrl)
            assertTrue(decision.reason.isNotBlank())
        }
    }

    @Test
    fun externalSchemesRequireExplicitOperatorHandoff() {
        listOf(
            "mailto:hello@example.com",
            "tel:+15555550100",
            "sms:+15555550100",
        ).forEach { url ->
            assertEquals(url, RouteAction.EXTERNAL, PrototypeRouter.evaluate(url).action)
        }
    }

    @Test
    fun lookalikeAndUnlistedHostsAreBlocked() {
        val cases = listOf(
            "https://example.com.evil.test/",
            "https://sub.example.com/",
            "https://notexample.com/",
            "https://example.com%2eevil.test/",
            "https://xn--exmple-cua.com/",
            "https://[::1]/",
        )
        cases.forEach { url ->
            assertEquals(url, RouteAction.BLOCKED, PrototypeRouter.evaluate(url).action)
        }
    }

    @Test
    fun phaseZeroBlocklistIsBlockedBeforeLoad() {
        val cases = listOf(
            "https://webby.test/",
            "https://blocked.webby.test/phase0",
            "https://sub.blocked.webby.test/",
        )
        cases.forEach { url ->
            assertEquals(url, RouteAction.BLOCKED, PrototypeRouter.evaluate(url).action)
        }
    }

    @Test
    fun userinfoAndUnexpectedPortsAreBlocked() {
        assertEquals(
            RouteAction.BLOCKED,
            PrototypeRouter.evaluate("https://example.com@evil.test/").action,
        )
        assertEquals(
            RouteAction.BLOCKED,
            PrototypeRouter.evaluate("https://example.com:444/").action,
        )
    }

    @Test
    fun missingOrMalformedUrlsFailClosed() {
        val cases = listOf(
            "",
            "   ",
            "not-a-url",
            "//example.com/",
            "https://exa mple.com/",
            "https://example.com/%zz",
        )
        cases.forEach { url ->
            val decision = PrototypeRouter.evaluate(url)
            assertEquals(url, RouteAction.BLOCKED, decision.action)
            assertTrue(decision.reason.isNotBlank())
        }
    }
}
