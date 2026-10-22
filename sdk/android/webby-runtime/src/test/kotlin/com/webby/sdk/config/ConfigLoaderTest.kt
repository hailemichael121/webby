package com.webby.sdk.config

import com.webby.core.WebbyAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigLoaderTest {

    @Test
    fun completeConfigurationValidates() {
        val config = success(VALID_CONFIG)

        assertEquals(1, config.schemaVersion)
        assertEquals(WebbyEnvironment.DEVELOPMENT, config.environment)
        assertEquals(WebbyAction.IN_APP, config.rules.defaultAction)
        assertTrue(config.rules.strictAllowlist)
        assertEquals(listOf("example.com", "*.news.example"), config.rules.allowlist)
        assertEquals("news", config.rules.routingRules.single().id)
        assertEquals("#8B84FF", config.theme.accent)
        assertFalse(config.analytics.enabled)
        assertEquals(10, config.timer.requiredSeconds)
    }

    @Test
    fun safeDefaultConfigurationValidates() {
        val result = ConfigLoader.validateConfig(
            """
            {
              "schemaVersion": 1,
              "rules": {
                "defaultAction": "block",
                "strictAllowlist": true,
                "allowlist": [],
                "blocklist": [],
                "routingRules": []
              },
              "theme": {
                "mode": "auto",
                "preset": "webby",
                "accent": "#8B84FF",
                "cornerRadius": 24,
                "glassIntensity": 0.72
              },
              "toolbar": {
                "back": true,
                "forward": true,
                "reload": true,
                "share": true,
                "openExternally": true,
                "close": true
              },
              "gadget": {
                "preferredCorner": "bottom-right",
                "visiblePortion": 0.1,
                "draggable": true,
                "tiltDegrees": 4
              },
              "timer": {
                "mode": "active_visible",
                "requiredSeconds": 10,
                "pauseWhenMinimized": true,
                "pauseWhenLoading": true
              },
              "session": {
                "mode": "isolated",
                "clearOnClose": true,
                "retentionDays": 0
              },
              "analytics": {
                "enabled": false,
                "events": []
              },
              "errors": {
                "mode": "inline",
                "showErrorCode": false,
                "blockedTitle": "Link blocked",
                "blockedMessage": "This link cannot be opened in Webby.",
                "offlineMessage": "You appear to be offline.",
                "genericMessage": "This page could not be loaded."
              }
            }
            """.trimIndent(),
        )

        assertTrue(result is ConfigValidationResult.Success)
        assertEquals(SAFE_DEFAULT_CONFIG, (result as ConfigValidationResult.Success).config)
    }

    @Test
    fun partialConfigurationFillsSafeDefaults() {
        val config = success("""{"schemaVersion":1}""")

        assertEquals(WebbyAction.BLOCK, config.rules.defaultAction)
        assertTrue(config.rules.strictAllowlist)
        assertEquals(emptyList<String>(), config.rules.allowlist)
        assertEquals(ThemePreset.WEBBY, config.theme.preset)
        assertTrue(config.toolbar.close)
        assertFalse(config.analytics.enabled)
        assertEquals(10, config.timer.requiredSeconds)
    }

    @Test
    fun missingSchemaVersionFails() {
        failure("""{}""")
        failure("""{"schemaVersion":2}""")
        failure("""{"schemaVersion":"1"}""")
    }

    @Test
    fun unknownPropertiesAreRejectedAtEveryLevel() {
        val cases = listOf(
            """{"schemaVersion":1,"backdoor":true}""",
            """{"schemaVersion":1,"rules":{"allowlist":["example.com"],"backdoor":true}}""",
            """{"schemaVersion":1,"rules":{"routingRules":[{"host":"example.com","action":"in_app","bypass":true}]}}""",
            """{"schemaVersion":1,"theme":{"accent":"#8B84FF","hidden":true}}""",
            """{"schemaVersion":1,"timer":{"requiredSeconds":5,"turbo":true}}""",
        )

        cases.forEach(::failure)
    }

    @Test
    fun malformedHostPatternsAreRejected() {
        val entries = listOf(
            "https://example.com",
            "javascript:alert(1)",
            "example.com/path",
            "user@example.com",
            "example.com:443",
            "*.example.com/path",
            "example..com",
            "-example.com",
            "*.example..com",
            "例え.テスト",
        )

        entries.forEach { entry ->
            failure(
                """{"schemaVersion":1,"rules":{"allowlist":["$entry"]}}""",
            )
        }
    }

    @Test
    fun duplicateAndUnboundedListsAreRejected() {
        failure(
            """{"schemaVersion":1,"rules":{"allowlist":["example.com","example.com"]}}""",
        )
        failure(
            """{"schemaVersion":1,"analytics":{"events":["page_loaded","page_loaded"]}}""",
        )
    }

    @Test
    fun enumsAndNumericRangesAreEnforced() {
        val cases = listOf(
            """{"schemaVersion":1,"theme":{"mode":"sepia"}}""",
            """{"schemaVersion":1,"theme":{"preset":"unknown"}}""",
            """{"schemaVersion":1,"theme":{"accent":"red"}}""",
            """{"schemaVersion":1,"theme":{"cornerRadius":49}}""",
            """{"schemaVersion":1,"theme":{"glassIntensity":1.5}}""",
            """{"schemaVersion":1,"gadget":{"visiblePortion":0.01}}""",
            """{"schemaVersion":1,"gadget":{"tiltDegrees":13}}""",
            """{"schemaVersion":1,"timer":{"requiredSeconds":-1}}""",
            """{"schemaVersion":1,"timer":{"requiredSeconds":1.5}}""",
            """{"schemaVersion":1,"timer":{"mode":"attention"}}""",
            """{"schemaVersion":1,"session":{"mode":"shared"}}""",
            """{"schemaVersion":1,"analytics":{"events":["page_content"]}}""",
            """{"schemaVersion":1,"errors":{"mode":"remote"}}""",
            """{"schemaVersion":1,"rules":{"defaultAction":"allow"}}""",
        )

        cases.forEach(::failure)
    }

    @Test
    fun invalidRoutingRulesAreRejected() {
        failure(
            """{"schemaVersion":1,"rules":{"routingRules":[{"host":"example.com","action":"in_app","id":"bad id"}]}}""",
        )
        failure(
            """{"schemaVersion":1,"rules":{"routingRules":[{"host":"example.com","action":"in_app","pathPrefix":"news"}]}}""",
        )
        failure(
            """{"schemaVersion":1,"rules":{"routingRules":[{"host":"example.com","action":"in_app","pathPrefix":"/bad\u0000path"}]}}""",
        )
        failure(
            """{"schemaVersion":1,"rules":{"routingRules":[{"host":"example.com"}]}}""",
        )
    }

    @Test
    fun missingOrInvalidInputFallsBackFailClosed() {
        val inputs = listOf(
            null,
            "",
            "not json",
            "[]",
            "{}",
            """{"schemaVersion":2}""",
        )

        inputs.forEach { input ->
            val result = ConfigLoader.parseConfigOrFallback(input)
            assertTrue(input, result.usedFallback)
            assertTrue(input, result.errors.isNotEmpty())
            assertEquals(WebbyAction.BLOCK, result.config.rules.defaultAction)
            assertTrue(result.config.rules.strictAllowlist)
            assertEquals(emptyList<String>(), result.config.rules.allowlist)
            assertEquals("#8B84FF", result.config.theme.accent)
            assertFalse(result.config.analytics.enabled)
        }
    }

    @Test
    fun validInputDoesNotUseFallback() {
        val result = ConfigLoader.parseConfigOrFallback(VALID_CONFIG)

        assertFalse(result.usedFallback)
        assertTrue(result.errors.isEmpty())
        assertEquals(WebbyEnvironment.DEVELOPMENT, result.config.environment)
    }

    @Test
    fun explicitPermissivePolicyIsAcceptedWhenSchemaValid() {
        val result = ConfigLoader.parseConfigOrFallback(
            """{"schemaVersion":1,"rules":{"defaultAction":"in_app","strictAllowlist":false,"allowlist":["example.com"]}}""",
        )

        assertFalse(result.usedFallback)
        assertEquals(WebbyAction.IN_APP, result.config.rules.defaultAction)
        assertFalse(result.config.rules.strictAllowlist)
    }

    @Test
    fun policyConversionPreservesAllowBlockAndRoutingRules() {
        val config = success(VALID_CONFIG)
        val policy = config.toPolicyConfig()

        assertEquals(WebbyAction.IN_APP, policy.defaultAction)
        assertTrue(policy.strictAllowlist)
        assertEquals(listOf("example.com", "*.news.example"), policy.allowlist)
        assertEquals(listOf("malware.example", "*.tracking.example"), policy.blocklist)
        val rule = policy.routingRules.single()
        assertEquals("news", rule.id)
        assertEquals("news.example", rule.host)
        assertTrue(rule.includeSubdomains)
        assertEquals("/article", rule.pathPrefix)
        assertEquals(WebbyAction.IN_APP, rule.action)
    }

    private fun success(json: String): WebbyConfig {
        val result = ConfigLoader.validateConfig(json)
        assertTrue("expected success but got $result", result is ConfigValidationResult.Success)
        return (result as ConfigValidationResult.Success).config
    }

    private fun failure(json: String): List<String> {
        val result = ConfigLoader.validateConfig(json)
        assertTrue("expected failure but got $result", result is ConfigValidationResult.Failure)
        val errors = (result as ConfigValidationResult.Failure).errors
        assertTrue(errors.isNotEmpty())
        return errors
    }

    private companion object {
        val VALID_CONFIG = """
            {
              "schemaVersion": 1,
              "environment": "development",
              "rules": {
                "defaultAction": "in_app",
                "strictAllowlist": true,
                "allowlist": ["example.com", "*.news.example"],
                "blocklist": ["malware.example", "*.tracking.example"],
                "routingRules": [
                  {
                    "id": "news",
                    "host": "news.example",
                    "includeSubdomains": true,
                    "pathPrefix": "/article",
                    "action": "in_app"
                  }
                ]
              },
              "theme": {
                "mode": "dark",
                "preset": "clear",
                "accent": "#8B84FF",
                "cornerRadius": 20,
                "glassIntensity": 0.7
              },
              "toolbar": {
                "back": true,
                "forward": false,
                "reload": true,
                "share": true,
                "openExternally": true,
                "close": true
              },
              "gadget": {
                "preferredCorner": "top-right",
                "visiblePortion": 0.12,
                "draggable": true,
                "tiltDegrees": 4
              },
              "timer": {
                "mode": "active_visible",
                "requiredSeconds": 10,
                "pauseWhenMinimized": true,
                "pauseWhenLoading": true
              },
              "session": {
                "mode": "isolated",
                "clearOnClose": true,
                "retentionDays": 0
              },
              "analytics": {
                "enabled": false,
                "events": ["link_opened", "page_loaded"]
              },
              "errors": {
                "mode": "inline",
                "showErrorCode": false,
                "blockedTitle": "Link blocked",
                "blockedMessage": "This link cannot be opened in Webby.",
                "offlineMessage": "You appear to be offline.",
                "genericMessage": "This page could not be loaded."
              }
            }
        """.trimIndent()
    }
}
