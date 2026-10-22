package com.webby.core

import java.io.ByteArrayOutputStream
import java.net.IDN
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.Locale

data class HostPattern(
    val host: String,
    val wildcard: Boolean,
)

data class NormalizedRoutingRule(
    val id: String,
    val host: String,
    val wildcard: Boolean,
    val includeSubdomains: Boolean,
    val pathPrefix: String?,
    val action: WebbyAction,
    val index: Int,
)

private val FORBIDDEN_HOST = Regex("[/\\\\?#@:]")
private val CONTROL_TEXT = Regex("[\\u0000-\\u001f\\u007f]")
private val IDN_FLAGS = IDN.ALLOW_UNASSIGNED or IDN.USE_STD3_ASCII_RULES

fun canonicalizeHostPattern(input: String): HostPattern? {
    var value = input.trim().lowercase(Locale.ROOT)
    if (value.isEmpty()) {
        return null
    }

    var wildcard = false
    if (value.startsWith("*.")) {
        wildcard = true
        value = value.substring(2)
    }
    if (value.isEmpty() || value.contains('*') || FORBIDDEN_HOST.containsMatchIn(value)) {
        return null
    }

    value = value.trimEnd('.')
    if (value.isEmpty() || value.contains('%')) {
        return null
    }

    val ascii = try {
        IDN.toASCII(value, IDN_FLAGS)
    } catch (_: IllegalArgumentException) {
        return null
    }
    val host = ascii.lowercase(Locale.ROOT).trimEnd('.')
    if (host.isEmpty()) {
        return null
    }
    return HostPattern(host, wildcard)
}

fun matchesHostPattern(host: String, pattern: HostPattern): Boolean {
    return if (pattern.wildcard) {
        host != pattern.host && host.endsWith(".${pattern.host}")
    } else {
        host == pattern.host
    }
}

fun normalizeRoutingRule(rule: RoutingRule, index: Int): NormalizedRoutingRule? {
    val pattern = canonicalizeHostPattern(rule.host) ?: return null
    val pathPrefix = rule.pathPrefix?.let { normalizePathPrefix(it) }
    if (rule.pathPrefix != null && pathPrefix == null) {
        return null
    }

    val id = rule.id?.trim()?.takeIf { it.isNotEmpty() } ?: "routing[$index]"
    return NormalizedRoutingRule(
        id = id,
        host = pattern.host,
        wildcard = pattern.wildcard,
        includeSubdomains = rule.includeSubdomains,
        pathPrefix = pathPrefix,
        action = rule.action,
        index = index,
    )
}

fun matchesRuleHost(
    host: String,
    rule: NormalizedRoutingRule,
): Boolean {
    return when {
        rule.wildcard -> host != rule.host && host.endsWith(".${rule.host}")
        rule.includeSubdomains -> host == rule.host || host.endsWith(".${rule.host}")
        else -> host == rule.host
    }
}

fun normalizePathPrefix(input: String): String? {
    val trimmed = input.trim()
    if (!trimmed.startsWith("/") || CONTROL_TEXT.containsMatchIn(trimmed)) {
        return null
    }
    return decodePercent(trimmed)
}

fun matchesPathPrefix(pathname: String, prefix: String): Boolean {
    val path = decodePath(pathname)
    if (prefix == "/") {
        return true
    }
    if (!path.startsWith(prefix)) {
        return false
    }
    if (path.length == prefix.length || prefix.endsWith("/")) {
        return true
    }
    return path[prefix.length] == '/'
}

fun decodePath(pathname: String): String {
    return decodePercent(pathname) ?: pathname
}

fun decodePercent(input: String): String? {
    if (!input.contains('%')) {
        return input
    }

    val bytes = ByteArrayOutputStream(input.length)
    var index = 0
    while (index < input.length) {
        val char = input[index]
        if (char == '%') {
            if (index + 2 >= input.length) {
                return null
            }
            val high = hexValue(input[index + 1]) ?: return null
            val low = hexValue(input[index + 2]) ?: return null
            bytes.write((high shl 4) or low)
            index += 3
        } else {
            val codePoint = input.codePointAt(index)
            val literal = String(Character.toChars(codePoint))
            bytes.write(literal.toByteArray(Charsets.UTF_8))
            index += Character.charCount(codePoint)
        }
    }

    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes.toByteArray()))
            .toString()
    } catch (_: Exception) {
        null
    }
}

private fun hexValue(char: Char): Int? {
    return when (char) {
        in '0'..'9' -> char - '0'
        in 'a'..'f' -> char - 'a' + 10
        in 'A'..'F' -> char - 'A' + 10
        else -> null
    }
}
