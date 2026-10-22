package com.webby.phase0

import java.net.URI
import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouterFuzzTest {

    @Test
    fun randomUrlsNeverCrashOrImplicitlyGrantAccess() {
        val seed = System.getProperty("webby.fuzzSeed")?.toLongOrNull() ?: 20261021L
        val random = Random(seed)
        val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789:/?#[]@!$&'()*+,;=%.-_ "
        val allowedHosts = setOf(
            "example.com",
            "www.example.com",
            "example.org",
            "www.example.org",
        )

        repeat(5_000) { index ->
            val candidate = buildString {
                repeat(random.nextInt(0, 96)) {
                    append(alphabet[random.nextInt(alphabet.length)])
                }
            }

            val decision = try {
                PrototypeRouter.evaluate(candidate)
            } catch (error: Throwable) {
                throw AssertionError(
                    "seed=$seed case=$index url=\"$candidate\" threw ${error.javaClass.name}",
                    error,
                )
            }

            if (decision.action == RouteAction.IN_APP) {
                assertNotNull(
                    "seed=$seed case=$index url=\"$candidate\" in-app without normalized URL",
                    decision.normalizedUrl,
                )
                val uri = URI(decision.normalizedUrl)
                assertEquals(
                    "seed=$seed case=$index url=\"$candidate\" non-HTTPS in-app",
                    "https",
                    uri.scheme?.lowercase(Locale.ROOT),
                )
                assertTrue(
                    "seed=$seed case=$index url=\"$candidate\" userinfo in-app",
                    uri.userInfo == null,
                )
                val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.')
                assertTrue(
                    "seed=$seed case=$index url=\"$candidate\" host $host not allowlisted",
                    host in allowedHosts,
                )
                assertTrue(
                    "seed=$seed case=$index url=\"$candidate\" unexpected port ${uri.port}",
                    uri.port == -1 || uri.port == 443,
                )
            } else {
                assertTrue(
                    "seed=$seed case=$index url=\"$candidate\" missing denial reason",
                    decision.reason.isNotBlank(),
                )
            }
        }
    }

    @Test
    fun generatedLookalikesNeverMatchTheAllowlist() {
        val seed = System.getProperty("webby.fuzzSeed")?.toLongOrNull() ?: 20261021L
        val random = Random(seed xor 0x5EED)
        val suffixes = listOf(
            ".attacker.invalid",
            ".evil.test",
            ".example.com.attacker.invalid",
            "%2eattacker.invalid",
            "..attacker.invalid",
        )
        val prefixes = listOf("", "www.", "sub.", "example.com.", "xn--exmple-cua.")
        val hosts = listOf("example.com", "example.org")

        repeat(2_000) { index ->
            val host = prefixes[random.nextInt(prefixes.size)] +
                hosts[random.nextInt(hosts.size)] +
                suffixes[random.nextInt(suffixes.size)]
            val scheme = if (random.nextBoolean()) "https" else "http"
            val candidate = "$scheme://$host/${random.nextInt(0, 100)}"

            val decision = PrototypeRouter.evaluate(candidate)
            assertTrue(
                "seed=$seed case=$index lookalike $candidate was allowed",
                decision.action != RouteAction.IN_APP,
            )
        }
    }
}
