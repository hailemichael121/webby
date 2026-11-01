package com.webby.sdk.android

import com.webby.sdk.config.SessionConfig
import com.webby.sdk.config.SessionMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebbySessionPolicyTest {
    @Test
    fun isolatedModeAlwaysClearsOnClose() {
        assertTrue(
            "isolated mode must clear WebView data on close",
            WebbySessionPolicy.shouldClearOnClose(
                SessionConfig(mode = SessionMode.ISOLATED, clearOnClose = false),
            ),
        )
    }

    @Test
    fun persistentModeRetainsDataWhenClearOnCloseIsFalse() {
        assertFalse(
            "persistent mode must retain data when clearOnClose is false",
            WebbySessionPolicy.shouldClearOnClose(
                SessionConfig(mode = SessionMode.PERSISTENT, clearOnClose = false),
            ),
        )
    }

    @Test
    fun clearOnCloseOverridesPersistentMode() {
        assertTrue(
            "clearOnClose must override persistent mode",
            WebbySessionPolicy.shouldClearOnClose(
                SessionConfig(mode = SessionMode.PERSISTENT, clearOnClose = true),
            ),
        )
    }

    @Test
    fun perDomainModeFallsBackToClearingBecauseAndroidHasNoDomainStores() {
        assertTrue(
            "per-domain mode must fall back to cleanup on Android",
            WebbySessionPolicy.shouldClearOnClose(
                SessionConfig(mode = SessionMode.PER_DOMAIN, clearOnClose = false),
            ),
        )
    }

    @Test
    fun retentionAppliesOnlyToPersistentSessionsWithoutClearOnClose() {
        assertTrue(
            "persistent sessions must enforce retention",
            WebbySessionPolicy.shouldEnforceRetention(
                SessionConfig(mode = SessionMode.PERSISTENT, clearOnClose = false),
            ),
        )
        assertFalse(
            "isolated sessions must not enforce retention",
            WebbySessionPolicy.shouldEnforceRetention(
                SessionConfig(mode = SessionMode.ISOLATED, clearOnClose = false),
            ),
        )
        assertFalse(
            "clearOnClose sessions must not enforce retention",
            WebbySessionPolicy.shouldEnforceRetention(
                SessionConfig(mode = SessionMode.PERSISTENT, clearOnClose = true),
            ),
        )
    }

    @Test
    fun retentionExpiresAtTheConfiguredBoundary() {
        val day = 24L * 60L * 60L * 1_000L
        assertFalse(
            "retention must not expire before the boundary",
            WebbySessionPolicy.isRetentionExpired(1_000L, 1_000L + day - 1L, 1),
        )
        assertTrue(
            "retention must expire at the boundary",
            WebbySessionPolicy.isRetentionExpired(1_000L, 1_000L + day, 1),
        )
    }

    @Test
    fun zeroRetentionNeverExpires() {
        assertFalse(
            "zero retention days must not trigger expiry cleanup",
            WebbySessionPolicy.isRetentionExpired(1_000L, 10_000_000_000L, 0),
        )
    }

    @Test
    fun missingTimestampNeverExpires() {
        assertFalse(
            "missing retention metadata must not trigger cleanup",
            WebbySessionPolicy.isRetentionExpired(0L, 10_000_000_000L, 30),
        )
    }
}
