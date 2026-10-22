package com.webby.sdk

import com.webby.sdk.config.GadgetCorner
import com.webby.sdk.config.ThemeMode
import com.webby.sdk.config.WebbyEnvironment
import kotlin.reflect.KClass

data class WebbyTimerOptions(
    val requiredSeconds: Int? = null,
    val pauseWhenMinimized: Boolean? = null,
)

data class WebbyThemeOptions(
    val mode: ThemeMode? = null,
    val accent: String? = null,
)

data class WebbyOpenOptions(
    val timer: WebbyTimerOptions? = null,
    val theme: WebbyThemeOptions? = null,
    val source: String? = null,
)

data class WebbyInitOptions(
    val appKey: String,
    val environment: WebbyEnvironment = WebbyEnvironment.PRODUCTION,
    /** Optional cached schemaVersion 1 JSON; invalid input must fail closed. */
    val configJson: String? = null,
)

/**
 * Public SDK contract. The Android presentation implementation lands with the
 * platform UI module; this interface is not yet wired into the demo app.
 */
interface Webby {
    suspend fun init(options: WebbyInitOptions)

    suspend fun open(
        url: String,
        options: WebbyOpenOptions? = null,
    ): WebbySessionResult

    suspend fun close()

    suspend fun minimize()

    suspend fun expand()

    suspend fun setGadgetPosition(corner: GadgetCorner)

    suspend fun isOpen(): Boolean

    fun <E : WebbyEvent> on(
        eventClass: KClass<E>,
        listener: (E) -> Unit,
    ): WebbyUnsubscribe

    fun onAuthReturn(listener: (WebbyAuthReturnEvent) -> Unit): WebbyUnsubscribe
}
