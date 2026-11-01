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

/** Bounded memory of whole-window refusals, keyed by the same exact receipt as successful reads.
 * A remembered refusal only replays while the archive state is bit-for-bit the one that produced
 * it: import, deletion, correction, link or producer change alters the receipt, and a different
 * window is a different key — both force a real re-attempt. Only window keys are stored, never a
 * health value; the cache dies with its store and stays bounded however dense the archive is. */
internal object HealthReadRefusals {
    private var owner = WeakReference<HealthDataStore>(null)
    private val keys = LinkedHashMap<String, Unit>(8, .75f, true)
    @Synchronized fun known(data: HealthDataStore, key: String): Boolean =
        owner.get() === data && keys.containsKey(key)
    @Synchronized fun remember(data: HealthDataStore, key: String) {
        if (owner.get() !== data) { keys.clear(); owner = WeakReference(data) }
        keys[key] = Unit
        while (keys.size > 8) keys.remove(keys.keys.first())
    }
    override fun toString() = "HealthReadRefusals(REDACTED)"
}
