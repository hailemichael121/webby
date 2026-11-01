package com.webby.sdk.android

import com.webby.sdk.config.SessionConfig
import com.webby.sdk.config.SessionMode

/**
 * Android session-storage policy.
 *
 * Android WebView has no per-instance or per-domain data store. Isolated and
 * per-domain modes therefore use app-wide WebView cleanup on close and must
 * not be described as host-app isolation.
 */
internal object WebbySessionPolicy {
    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1_000L

    fun shouldClearOnClose(config: SessionConfig): Boolean {
        return config.clearOnClose ||
            config.mode == SessionMode.ISOLATED ||
            config.mode == SessionMode.PER_DOMAIN
    }

    fun shouldEnforceRetention(config: SessionConfig): Boolean {
        return config.mode == SessionMode.PERSISTENT && !config.clearOnClose
    }

    fun isRetentionExpired(
        lastUsedMillis: Long,
        nowMillis: Long,
        retentionDays: Int,
    ): Boolean {
        if (retentionDays <= 0 || lastUsedMillis <= 0L) return false
        return nowMillis - lastUsedMillis >= retentionDays.toLong() * MILLIS_PER_DAY
    }
}
