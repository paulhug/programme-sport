package com.programmesport.adaptive

/** Private ambient cache only: RFC 9111 §4.2.4 permits stale reuse when disconnected,
 * unless a response directive prohibits it. An explicit stale-if-error window is an
 * additional upper bound here (RFC 5861 §4); it never overrides a prohibition.
 * Call only for an already validated, expired candidate and the CURRENT owner/OS state.
 * A true result is stale permission, never freshness, a new expiry, or a network grant. */
internal object MapOfflineReusePolicy {
    fun allowStale(cacheControl: String, expiredBySeconds: Long, ownerLive: Boolean, osDisconnected: Boolean): Boolean {
        if (!ownerLive || !osDisconnected || expiredBySeconds < 0L) return false
        val directives = parse(cacheControl) ?: return false
        if (directives.keys.any { it in setOf("no-store", "no-cache", "must-revalidate") }) return false
        if ("public" in directives && "private" in directives) return false
        if (listOf("public", "no-transform", "immutable").any { it in directives && directives[it] != null }) return false
        val numeric = mutableMapOf<String, Long>()
        for (name in listOf("max-age", "s-maxage", "stale-if-error", "stale-while-revalidate")) {
            if (name !in directives) continue
            val raw = directives[name] ?: return false
            if (raw.isEmpty() || raw.any { it !in '0'..'9' }) return false
            numeric[name] = raw.toLongOrNull() ?: return false
        }
        val permittedStaleAge = numeric["stale-if-error"]
        return permittedStaleAge == null || expiredBySeconds <= permittedStaleAge
    }

    // A real quoted-string parser keeps commas in field-name lists/extensions distinct
    // from directive separators. Invalid/duplicate fields cannot become missing restrictions.
    private fun parse(header: String): Map<String, String?>? {
        if (header.any { (it < ' ' && it != '\t') || it == '\u007f' || it.code > 255 }) return null
        if (header.all { it == ' ' || it == '\t' }) return emptyMap()
        val parts = mutableListOf<String>()
        var quoted = false
        var escaped = false
        var start = 0
        for ((index, char) in header.withIndex()) {
            if (escaped) { escaped = false; continue }
            if (quoted && char == '\\') { escaped = true; continue }
            if (char == '"') quoted = !quoted
            if (char == ',' && !quoted) { parts += header.substring(start, index); start = index + 1 }
        }
        if (quoted || escaped) return null
        parts += header.substring(start)
        val result = mutableMapOf<String, String?>()
        for (part in parts) {
            val directive = part.trim(' ', '\t')
            val name = directive.substringBefore('=').trim(' ', '\t')
            if (!token(name)) return null
            val key = name.lowercase(java.util.Locale.ROOT)
            if (key in result) return null
            val value = if ('=' !in directive) null else {
                val raw = directive.substringAfter('=').trim(' ', '\t')
                if (token(raw)) raw else {
                    if (raw.length < 2 || raw.first() != '"' || raw.last() != '"') return null
                    val inner = raw.substring(1, raw.length - 1)
                    var escape = false
                    for (char in inner) {
                        if (escape) { escape = false; continue }
                        if (char == '\\') { escape = true; continue }
                        if (char == '"') return null
                    }
                    if (escape) return null
                    inner
                }
            }
            result[key] = value
        }
        return result
    }

    private fun token(value: String): Boolean = value.isNotEmpty() && value.all {
        it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "!#\$%&'*+-.^_`|~"
    }
}
