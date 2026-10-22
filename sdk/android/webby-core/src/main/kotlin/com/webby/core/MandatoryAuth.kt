package com.webby.core

import java.util.Locale

const val MANDATORY_AUTH_POLICY_VERSION: String = "1.0.0"

enum class MandatoryAuthProvider(val wire: String) {
    GOOGLE("google"),
    APPLE("apple"),
    FACEBOOK("facebook"),
}

data class MandatoryAuthEntry(
    val id: String,
    val provider: MandatoryAuthProvider,
    val host: String,
    val pathPrefix: String,
)

data class MandatoryAuthMatch(
    val id: String,
    val provider: MandatoryAuthProvider,
    val host: String,
    val pathPrefix: String,
)

private val GOOGLE_HOSTS = listOf(
    "accounts.google.com",
    "accounts.google.co.uk",
    "accounts.google.ca",
    "accounts.google.com.au",
    "accounts.google.de",
    "accounts.google.fr",
    "accounts.google.co.in",
    "accounts.google.co.jp",
    "accounts.google.com.br",
)

private val GOOGLE_PATH_PREFIXES = listOf(
    "/o/oauth2",
    "/o/saml2",
    "/signin",
    "/v3/signin",
    "/servicelogin",
    "/accountchooser",
    "/checkcookie",
    "/gsi",
)

private val YOUTUBE_AUTH_HOSTS = listOf("accounts.youtube.com")
private val YOUTUBE_AUTH_PATH_PREFIXES = listOf(
    "/accounts",
    "/signin",
    "/servicelogin",
)

private val APPLE_HOSTS = listOf(
    "appleid.apple.com",
    "idmsa.apple.com",
)

private val APPLE_PATH_PREFIXES = listOf(
    "/auth",
    "/sign-in",
    "/appleauth",
    "/idmsa",
)

private val FACEBOOK_OAUTH_VERSIONS = (1..25).map { "/v$it.0/dialog/oauth" }

private val FACEBOOK_PATH_PREFIXES = listOf(
    "/dialog/oauth",
    "/login",
    "/login.php",
    "/checkpoint/block",
) + FACEBOOK_OAUTH_VERSIONS

private val FACEBOOK_HOSTS = listOf(
    "facebook.com",
    "www.facebook.com",
    "m.facebook.com",
    "web.facebook.com",
)

private val FACEBOOK_GRAPH_HOSTS = listOf("graph.facebook.com")
private val FACEBOOK_GRAPH_PATH_PREFIXES = listOf("/oauth") + FACEBOOK_OAUTH_VERSIONS

val MANDATORY_AUTH_POLICY: List<MandatoryAuthEntry> = buildList {
    addAll(buildEntries(MandatoryAuthProvider.GOOGLE, GOOGLE_HOSTS, GOOGLE_PATH_PREFIXES))
    addAll(buildEntries(MandatoryAuthProvider.GOOGLE, YOUTUBE_AUTH_HOSTS, YOUTUBE_AUTH_PATH_PREFIXES))
    addAll(buildEntries(MandatoryAuthProvider.APPLE, APPLE_HOSTS, APPLE_PATH_PREFIXES))
    addAll(buildEntries(MandatoryAuthProvider.FACEBOOK, FACEBOOK_HOSTS, FACEBOOK_PATH_PREFIXES))
    addAll(
        buildEntries(
            MandatoryAuthProvider.FACEBOOK,
            FACEBOOK_GRAPH_HOSTS,
            FACEBOOK_GRAPH_PATH_PREFIXES,
        ),
    )
}

fun matchMandatoryAuth(host: String, pathname: String): MandatoryAuthMatch? {
    val normalizedHost = host.lowercase(Locale.ROOT).trimEnd('.')
    val normalizedPath = decodePath(pathname).lowercase(Locale.ROOT)

    for (entry in MANDATORY_AUTH_POLICY) {
        if (entry.host != normalizedHost) {
            continue
        }
        if (!matchesAuthPath(normalizedPath, entry.pathPrefix)) {
            continue
        }
        return MandatoryAuthMatch(
            id = entry.id,
            provider = entry.provider,
            host = entry.host,
            pathPrefix = entry.pathPrefix,
        )
    }
    return null
}

private fun buildEntries(
    provider: MandatoryAuthProvider,
    hosts: List<String>,
    pathPrefixes: List<String>,
): List<MandatoryAuthEntry> {
    val entries = ArrayList<MandatoryAuthEntry>(hosts.size * pathPrefixes.size)
    for (host in hosts) {
        for (pathPrefix in pathPrefixes) {
            entries.add(
                MandatoryAuthEntry(
                    id = "${provider.wire}:$host${pathPrefix.replace(Regex("[^a-z0-9]+"), "-")}",
                    provider = provider,
                    host = host,
                    pathPrefix = pathPrefix,
                ),
            )
        }
    }
    return entries
}

private fun matchesAuthPath(pathname: String, prefix: String): Boolean {
    if (!pathname.startsWith(prefix)) {
        return false
    }
    if (pathname.length == prefix.length || prefix.endsWith("/")) {
        return true
    }
    return pathname[prefix.length] == '/'
}
