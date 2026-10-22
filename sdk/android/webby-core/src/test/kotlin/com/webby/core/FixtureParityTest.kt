package com.webby.core

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FixtureParityTest {
    @Test
    fun everySharedFixtureMatchesTheReferenceDecision() {
        val fixturesPath = System.getProperty("webby.fixtures")
            ?: error("webby.fixtures system property is missing")
        val root = JSONObject(File(fixturesPath).readText())
        val defaultConfig = parseConfig(root.getJSONObject("defaultConfig"))
        val fixtures = root.getJSONArray("fixtures")

        for (index in 0 until fixtures.length()) {
            val fixture = fixtures.getJSONObject(index)
            val id = fixture.getString("id")
            val url = fixture.getString("url")
            val config = if (fixture.has("config")) {
                parseConfig(fixture.getJSONObject("config"))
            } else {
                defaultConfig
            }

            val decision = if (fixture.has("redirectTargets")) {
                evaluateRedirectChain(
                    url,
                    stringList(fixture.getJSONArray("redirectTargets")),
                    config,
                ).finalDecision
            } else {
                evaluateUrl(url, config)
            }

            assertEquals("$id action", fixture.getString("expectedAction"), decision.action.wire)
            assertEquals("$id reason", fixture.getString("expectedReason"), decision.reason.wire)

            if (fixture.has("expectedErrorCode")) {
                assertEquals(
                    "$id errorCode",
                    fixture.getString("expectedErrorCode"),
                    decision.errorCode?.wire,
                )
            }
            if (fixture.has("expectedNormalizedUrl")) {
                assertEquals(
                    "$id normalizedUrl",
                    fixture.getString("expectedNormalizedUrl"),
                    decision.normalizedUrl,
                )
            }
            if (decision.action == WebbyAction.BLOCK) {
                assertNull("$id blocked URL must be null", decision.normalizedUrl)
            }
        }

        assertEquals(62, fixtures.length())
    }

    private fun parseConfig(json: JSONObject): PolicyConfig {
        return PolicyConfig(
            defaultAction = WebbyAction.fromWire(json.optString("defaultAction", "block"))
                ?: WebbyAction.BLOCK,
            strictAllowlist = json.optBoolean("strictAllowlist", false),
            allowlist = stringList(json.optJSONArray("allowlist")),
            blocklist = stringList(json.optJSONArray("blocklist")),
            routingRules = routingRules(json.optJSONArray("routingRules")),
        )
    }

    private fun stringList(array: JSONArray?): List<String> {
        if (array == null) {
            return emptyList()
        }
        return (0 until array.length()).map { array.getString(it) }
    }

    private fun routingRules(array: JSONArray?): List<RoutingRule> {
        if (array == null) {
            return emptyList()
        }
        return (0 until array.length()).map { index ->
            val rule = array.getJSONObject(index)
            RoutingRule(
                id = if (rule.has("id") && !rule.isNull("id")) rule.getString("id") else null,
                host = rule.getString("host"),
                includeSubdomains = rule.optBoolean("includeSubdomains", false),
                pathPrefix = if (rule.has("pathPrefix") && !rule.isNull("pathPrefix")) {
                    rule.getString("pathPrefix")
                } else {
                    null
                },
                action = WebbyAction.fromWire(rule.getString("action"))
                    ?: error("Unknown fixture action at $index"),
            )
        }
    }
}
