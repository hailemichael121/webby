package com.webby.phase0

/**
 * Main-source seam for debug-only test instrumentation.
 *
 * Release builds contain no implementation of [TestHookSink], so every hook is inert. The debug
 * implementation lives only in the debug source set and is loaded by name.
 */
interface TestHookSink {
    fun recordTransition(from: String, to: String, detail: String)
    fun recordEvent(name: String, fields: Map<String, String>)
    fun forcedPageFailure(url: String): String?
    fun useLocalTestPage(): Boolean
    fun nowMillis(): Long?
}

object TestHookBridge {
    private const val IMPLEMENTATION = "com.webby.phase0.debug.Phase0DebugHooks"

    private val sink: TestHookSink? by lazy {
        runCatching {
            val type = Class.forName(IMPLEMENTATION)
            type.getDeclaredField("INSTANCE").get(null) as TestHookSink
        }.getOrNull()
    }

    val isActive: Boolean
        get() = sink != null

    fun transition(from: String, to: String, detail: String) {
        sink?.recordTransition(from, to, detail)
    }

    fun event(name: String, fields: Map<String, String> = emptyMap()) {
        sink?.recordEvent(name, fields)
    }

    fun forcedPageFailure(url: String): String? = sink?.forcedPageFailure(url)

    fun useLocalTestPage(): Boolean = sink?.useLocalTestPage() == true

    fun nowMillis(): Long? = sink?.nowMillis()
}
