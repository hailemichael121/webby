package com.webby.phase0.debug

import com.webby.phase0.TestHookSink

/**
 * Debug-only instrumentation. Never packaged in release builds.
 *
 * The event log is an append-only in-memory record. Tests wait on conditions instead of sleeping.
 */
object Phase0DebugHooks : TestHookSink {
    data class Entry(
        val sequence: Long,
        val kind: String,
        val name: String,
        val detail: String,
        val fields: Map<String, String>,
        val wallTimeMillis: Long,
    )

    private val lock = Object()
    private val entries = mutableListOf<Entry>()
    private var nextSequence = 1L
    private var currentState = "idle"
    private var fakeNowMillis: Long? = null
    private var forcedFailure: String? = null
    private var localTestPage = false

    override fun recordTransition(from: String, to: String, detail: String) {
        synchronized(lock) {
            currentState = to
            appendLocked(
                kind = "transition",
                name = "state_transition",
                detail = detail,
                fields = mapOf("from" to from, "to" to to),
            )
            lock.notifyAll()
        }
    }

    override fun recordEvent(name: String, fields: Map<String, String>) {
        synchronized(lock) {
            appendLocked(kind = "event", name = name, detail = "", fields = fields)
            lock.notifyAll()
        }
    }

    override fun forcedPageFailure(url: String): String? = synchronized(lock) {
        forcedFailure.also { forcedFailure = null }
    }

    override fun useLocalTestPage(): Boolean = synchronized(lock) { localTestPage }

    override fun nowMillis(): Long? = synchronized(lock) { fakeNowMillis }

    fun reset() {
        synchronized(lock) {
            entries.clear()
            nextSequence = 1L
            currentState = "idle"
            fakeNowMillis = null
            forcedFailure = null
            localTestPage = false
            lock.notifyAll()
        }
    }

    fun clearLog() {
        synchronized(lock) {
            entries.clear()
            nextSequence = 1L
            lock.notifyAll()
        }
    }

    fun setForcedPageFailure(kind: String?) {
        synchronized(lock) {
            forcedFailure = kind
            lock.notifyAll()
        }
    }

    fun setUseLocalTestPage(enabled: Boolean) {
        synchronized(lock) {
            localTestPage = enabled
            lock.notifyAll()
        }
    }

    fun setNowMillis(value: Long?) {
        synchronized(lock) {
            fakeNowMillis = value
            lock.notifyAll()
        }
    }

    fun currentState(): String = synchronized(lock) { currentState }

    fun latestSequence(): Long = synchronized(lock) { nextSequence - 1L }

    fun entries(): List<Entry> = synchronized(lock) { entries.toList() }

    fun transitions(): List<Entry> = synchronized(lock) {
        entries.filter { it.kind == "transition" }
    }

    fun eventsNamed(name: String): List<Entry> = synchronized(lock) {
        entries.filter { it.kind == "event" && it.name == name }
    }

    fun waitForTransition(to: String, timeoutMs: Long): Boolean {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000L
        synchronized(lock) {
            while (true) {
                if (entries.any {
                        it.kind == "transition" &&
                            it.fields["to"] == to
                    }
                ) {
                    return true
                }
                val remainingNanos = deadline - System.nanoTime()
                if (remainingNanos <= 0L) return false
                lock.wait(remainingNanos / 1_000_000L, (remainingNanos % 1_000_000L).toInt())
            }
        }
    }

    fun waitForTransitionAfter(to: String, afterSequence: Long, timeoutMs: Long): Boolean {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000L
        synchronized(lock) {
            while (true) {
                if (entries.any {
                        it.sequence > afterSequence &&
                            it.kind == "transition" &&
                            it.fields["to"] == to
                    }
                ) {
                    return true
                }
                val remainingNanos = deadline - System.nanoTime()
                if (remainingNanos <= 0L) return false
                lock.wait(remainingNanos / 1_000_000L, (remainingNanos % 1_000_000L).toInt())
            }
        }
    }

    fun waitForEvent(name: String, timeoutMs: Long): Boolean {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000L
        synchronized(lock) {
            while (true) {
                if (entries.any { it.kind == "event" && it.name == name }) return true
                val remainingNanos = deadline - System.nanoTime()
                if (remainingNanos <= 0L) return false
                lock.wait(remainingNanos / 1_000_000L, (remainingNanos % 1_000_000L).toInt())
            }
        }
    }

    private fun appendLocked(
        kind: String,
        name: String,
        detail: String,
        fields: Map<String, String>,
    ) {
        entries += Entry(
            sequence = nextSequence++,
            kind = kind,
            name = name,
            detail = detail,
            fields = fields,
            wallTimeMillis = System.currentTimeMillis(),
        )
    }
}
