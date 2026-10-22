package com.webby.core

import java.net.IDN
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

object UrlNormalizer {
    private val ABSOLUTE_SCHEME = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")
    private val WEB_AUTHORITY = Regex("^https?://([^/?#\\\\]*)", RegexOption.IGNORE_CASE)
    private val INVALID_PERCENT = Regex("%(?![0-9A-Fa-f]{2})")
    private val FORBIDDEN_TEXT = Regex(
        "[\\u0000-\\u0020\\u007f-\\u00a0\\u1680\\u2000-\\u200f" +
            "\\u2028\\u2029\\u202f\\u205f\\u3000\\ufeff]",
    )
    private val EXTERNAL_SCHEMES = setOf("mailto", "tel", "sms")

    fun normalize(input: String): NormalizeResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return invalid()
        }
        if (FORBIDDEN_TEXT.containsMatchIn(trimmed) || INVALID_PERCENT.containsMatchIn(trimmed)) {
            return invalid()
        }

        val scheme = ABSOLUTE_SCHEME.find(trimmed)?.groupValues?.get(1)
            ?.lowercase(Locale.ROOT)
            ?: return invalid()

        return when {
            scheme == "https" || scheme == "http" -> normalizeWeb(trimmed, scheme)
            scheme in EXTERNAL_SCHEMES -> normalizeExternal(trimmed, scheme)
            else -> NormalizeResult.Failure(
                WebbyErrorCode.UNSUPPORTED_SCHEME,
                PolicyReason.UNSUPPORTED_SCHEME,
            )
        }
    }

    private fun normalizeWeb(input: String, scheme: String): NormalizeResult {
        val authority = WEB_AUTHORITY.find(input)?.groupValues?.get(1)
        if (authority.isNullOrEmpty()) {
            return invalid()
        }
        if (input.contains('\\') ||
            authority.contains('@') ||
            authority.contains("%40", ignoreCase = true)
        ) {
            return invalid()
        }

        val target = parseAuthority(authority) ?: return invalid()
        val uri = try {
            URI(input)
        } catch (_: URISyntaxException) {
            return invalid()
        }

        if (uri.scheme?.lowercase(Locale.ROOT) != scheme || uri.rawUserInfo != null) {
            return invalid()
        }
        if (scheme == "http") {
            return NormalizeResult.Failure(
                WebbyErrorCode.BLOCKED_BY_POLICY,
                PolicyReason.CLEARTEXT_HTTP,
            )
        }
        if (target.port != -1 && target.port != 443) {
            return NormalizeResult.Failure(
                WebbyErrorCode.BLOCKED_BY_POLICY,
                PolicyReason.NONSTANDARD_PORT,
            )
        }

        val path = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val url = buildString {
            append("https://")
            append(target.host)
            append(path)
            uri.rawQuery?.let {
                append('?')
                append(it)
            }
            uri.rawFragment?.let {
                append('#')
                append(it)
            }
        }

        return NormalizeResult.Success(
            NormalizedHttpsUrl(url = url, host = target.host, path = path),
        )
    }

    private fun normalizeExternal(input: String, scheme: String): NormalizeResult {
        if (input.contains('\\')) {
            return invalid()
        }
        val separator = input.indexOf(':')
        if (separator < 0) {
            return invalid()
        }
        val destination = input.substring(separator + 1)
        if (destination.isEmpty() ||
            destination.startsWith("?") ||
            destination.startsWith("#") ||
            destination.startsWith("//")
        ) {
            return invalid()
        }

        val uri = try {
            URI(input)
        } catch (_: URISyntaxException) {
            return invalid()
        }
        if (uri.scheme?.lowercase(Locale.ROOT) != scheme ||
            uri.rawAuthority != null ||
            uri.rawUserInfo != null
        ) {
            return invalid()
        }

        return NormalizeResult.Success(
            NormalizedExternalUrl(
                url = "$scheme:$destination",
                scheme = scheme,
            ),
        )
    }

    private fun parseAuthority(authority: String): Authority? {
        if (authority.startsWith("[")) {
            return null
        }
        val colon = authority.lastIndexOf(':')
        val hostPart: String
        var port = -1
        if (colon >= 0) {
            hostPart = authority.substring(0, colon)
            val portText = authority.substring(colon + 1)
            if (portText.isEmpty() ||
                portText.length > 5 ||
                portText.any { !it.isDigit() }
            ) {
                return null
            }
            port = portText.toIntOrNull() ?: return null
            if (port > 65535) {
                return null
            }
        } else {
            hostPart = authority
        }

        if (hostPart.isEmpty() || hostPart.contains(':') || hostPart.contains('%')) {
            return null
        }
        val ascii = try {
            IDN.toASCII(
                hostPart,
                IDN.ALLOW_UNASSIGNED or IDN.USE_STD3_ASCII_RULES,
            )
        } catch (_: IllegalArgumentException) {
            return null
        }
        val host = ascii.lowercase(Locale.ROOT).trimEnd('.')
        if (host.isEmpty()) {
            return null
        }
        return Authority(host, port)
    }

    private fun invalid(): NormalizeResult.Failure {
        return NormalizeResult.Failure(WebbyErrorCode.INVALID_URL, PolicyReason.INVALID_URL)
    }

    private data class Authority(val host: String, val port: Int)
}
