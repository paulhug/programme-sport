package com.programmesport.adaptive

import com.programmesport.healtharchive.HealthDataStore
import java.lang.ref.WeakReference

/** Three small, complete reads from one open archive only. Keys include the current-head AND
 * personal-correction receipt. Callers validate that receipt again before returning a hit.
 * No schema, persistence, source copy, partial read or cross-store reuse. */
internal object HealthReadCache {
    private var owner = WeakReference<HealthDataStore>(null)
    private val entries = LinkedHashMap<String, Any>(4, .75f, true)
    @Synchronized fun get(data: HealthDataStore, key: String): Any? {
        if (owner.get() !== data) { entries.clear(); owner = WeakReference(data) }
        return entries[key]
    }
    @Synchronized fun put(data: HealthDataStore, key: String, result: Any) {
        if (owner.get() !== data) { entries.clear(); owner = WeakReference(data) }
        entries[key] = result
        // Retain one compact summary while year → month → day uses the other two slots.
        // The total bound stays three; a newer summary replaces the older summary first.
        if (key.startsWith("summary:")) entries.keys.filter { it != key && it.startsWith("summary:") }.forEach(entries::remove)
        while (entries.size > 3) entries.remove(entries.keys.firstOrNull { !it.startsWith("summary:") } ?: entries.keys.first())
    }
    override fun toString() = "HealthReadCache(REDACTED)"
}
