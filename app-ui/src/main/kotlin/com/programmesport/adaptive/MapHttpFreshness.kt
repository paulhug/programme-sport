package com.programmesport.adaptive

import okhttp3.Response

/** RFC 9111 explicit freshness only. The SDK responder cannot carry Date or Age,
 * so normalize their age at the HTTP boundary and deliver only a remaining lifetime.
 * No heuristic lifetime and no permission to serve a stale representation are introduced. */
internal object MapHttpFreshness {
    fun unsafeValidator(value: String?): Boolean = value != null &&
        (value.length > 1024 || '\r' in value || '\n' in value)

    fun validator(value: String?): String = if (unsafeValidator(value)) "" else value.orEmpty()

    /** Headers precede body decoding. Conservatively consume the whole monotonic request
     * interval again at callback delivery so even a slow body cannot renew their lifetime.
     * This may shorten freshness (network delay is partly counted twice), never extend it. */
    fun completedDeliveryPolicy(policy: String?, startedNanos: Long, completedNanos: Long): String {
        // Never truncate a policy: a restriction beyond the cap would silently disappear.
        if (policy == null) return ""
        if (policy.length > 1024 || '\r' in policy || '\n' in policy) return "no-store"
        val elapsed = completedNanos - startedNanos
        val seconds = if (elapsed < 0L) Long.MAX_VALUE else
            elapsed / 1_000_000_000L + if (elapsed % 1_000_000_000L == 0L) 0L else 1L
        return deliveryPolicy(policy, null, null, listOf(seconds.toString()), 0L, 0L, 0L)
    }

    fun deliveryPolicy(response: Response, nowMillis: Long): String {
        val policy = response.headers.values("Cache-Control").joinToString(",")
        // Missing Date is a valid receipt-time fallback. A present but invalid/ambiguous
        // date is unknown age, not zero age; never grant freshness by dropping it.
        for (name in listOf("Date", "Expires")) {
            val values = response.headers.values(name)
            if (values.isNotEmpty() && (values.size != 1 || response.headers.getDate(name) == null))
                return revalidate(policy)
        }
        return deliveryPolicy(
            policy, response.headers.getDate("Expires")?.time, response.headers.getDate("Date")?.time,
            response.headers.values("Age"), response.sentRequestAtMillis,
            response.receivedResponseAtMillis, nowMillis,
        )
    }

    fun deliveryPolicy(
        policy: String,
        expiresAtMillis: Long?,
        serverDateMillis: Long?,
        ageHeaders: List<String>,
        sentAtMillis: Long,
        receivedAtMillis: Long,
        nowMillis: Long,
    ): String {
        val directives = policy.split(',')
        fun name(d: String) = d.substringBefore('=').trim().lowercase(java.util.Locale.ROOT)
        if (directives.any { name(it) in setOf("no-store", "no-cache") }) return policy
        val maxima = directives.filter { name(it) == "max-age" }
        // An invalid/ambiguous max-age must never fall back to a more generous Expires.
        if (maxima.size > 1) return revalidate(policy)
        val explicitMaximum = maxima.singleOrNull()?.substringAfter('=', "")?.trim()?.removeSurrounding("\"")
        val maximum = if (explicitMaximum != null) {
            if (explicitMaximum.isEmpty() || explicitMaximum.any { it !in '0'..'9' }) return revalidate(policy)
            explicitMaximum.toLongOrNull() ?: return revalidate(policy)
        } else {
            if (expiresAtMillis == null) return policy
            val base = serverDateMillis ?: receivedAtMillis
            if (expiresAtMillis < 0 || base < 0) return revalidate(policy)
            if (expiresAtMillis <= base) 0L else (expiresAtMillis - base) / 1000L
        }
        if (sentAtMillis < 0 || receivedAtMillis < sentAtMillis || nowMillis < receivedAtMillis)
            return revalidate(policy)
        val age = when {
            ageHeaders.isEmpty() -> 0L
            ageHeaders.size != 1 -> return revalidate(policy)
            else -> {
                val raw = ageHeaders.single().trim()
                if (raw.isEmpty() || raw.any { it !in '0'..'9' }) return revalidate(policy)
                raw.toLongOrNull() ?: return revalidate(policy)
            }
        }
        // Saturating operations keep malicious/extreme headers from wrapping into freshness.
        fun plus(a: Long, b: Long) = if (a > Long.MAX_VALUE - b) Long.MAX_VALUE else a + b
        val ageMillis = if (age > Long.MAX_VALUE / 1000L) Long.MAX_VALUE else age * 1000L
        val apparentAge = serverDateMillis?.let { if (it < 0) Long.MAX_VALUE else (receivedAtMillis - it).coerceAtLeast(0L) } ?: 0L
        val correctedAge = maxOf(apparentAge, plus(ageMillis, receivedAtMillis - sentAtMillis))
        val currentAge = plus(correctedAge, nowMillis - receivedAtMillis)
        // Round age up, never offer the SDK an extra fractional second of validity.
        val ageSeconds = currentAge / 1000L + if (currentAge % 1000L == 0L) 0L else 1L
        val remaining = if (ageSeconds >= maximum) 0L else maximum - ageSeconds
        return if (maxima.isEmpty()) {
            listOf(policy.takeIf { it.isNotBlank() }, "max-age=$remaining").filterNotNull().joinToString(", ")
        } else directives.joinToString(",") { if (name(it) == "max-age") "max-age=$remaining" else it }
    }

    private fun revalidate(policy: String) = listOf(policy.takeIf { it.isNotBlank() }, "no-cache")
        .filterNotNull().joinToString(", ")
}
