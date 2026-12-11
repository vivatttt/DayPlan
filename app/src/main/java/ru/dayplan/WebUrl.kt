package ru.dayplan

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Returns a browser-safe HTTP(S) URL, accepting a pasted domain without a scheme. */
internal fun normalizedWebUrl(input: String): String? {
    val text = input.trim()
    if (text.isEmpty() || text.any { it.isISOControl() || it.isWhitespace() || it == '\\' }) {
        return null
    }
    val candidate = when {
        text.startsWith("https://", true) || text.startsWith("http://", true) -> text
        text.startsWith('/') || "://" in text.substringBefore('?') -> return null
        else -> "https://$text"
    }
    // Reject browsers' permissive recovery of malformed host names and embedded credentials.
    val authority = candidate.substringAfter("://").takeWhile { it !in "/?#" }
    if (authority.isEmpty() || '@' in authority || authority.endsWith(':')) return null
    val url = candidate.toHttpUrlOrNull() ?: return null
    if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
    if ('.' !in url.host && ':' !in url.host) return null
    if (url.host.startsWith('.') || ".." in url.host) return null
    return url.toString()
}
