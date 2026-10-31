package com.webby.phase0

import android.content.Context
import android.util.Log
import com.webby.sdk.config.ConfigLoader
import com.webby.sdk.config.WebbyConfig

object DemoConfig {
    private const val ASSET = "webby-config.json"

    fun load(context: Context): WebbyConfig {
        val raw = runCatching {
            context.assets.open(ASSET).bufferedReader().use { it.readText() }
        }.getOrNull()
        val parsed = ConfigLoader.parseConfigOrFallback(raw)
        if (parsed.usedFallback) {
            Log.e(
                Phase0Log.TAG,
                "config_fallback errors=${parsed.errors.joinToString("; ")}",
            )
        } else {
            Log.i(Phase0Log.TAG, "config_loaded asset=$ASSET schema=${parsed.config.schemaVersion}")
        }
        return parsed.config
    }
}
