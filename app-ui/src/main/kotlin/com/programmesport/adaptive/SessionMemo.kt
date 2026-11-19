package com.programmesport.adaptive

/**
 * Mémoire de session pour les outils de l'Assistant (géocodage, lieux OpenStreetMap) : une même demande dans les minutes
 * qui suivent ne repart pas sur le réseau. Seuls les succès sont gardés ; un échec est redemandé. Mémoire vive, bornée.
 */
internal class SessionMemo<V : Any>(private val ttlMillis: Long = 15 * 60_000L, private val capacity: Int = 64,
    private val now: () -> Long = System::currentTimeMillis) {
    private val entries = object : LinkedHashMap<String, Pair<Long, V>>(capacity, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, V>>?) = size > capacity
    }

    @Synchronized private fun fresh(key: String): V? = entries[key]?.takeIf { now() - it.first < ttlMillis }?.second
    @Synchronized private fun keep(key: String, value: V) { entries[key] = now() to value }

    suspend fun get(key: String, keepIf: (V) -> Boolean = { true }, load: suspend () -> V?): V? {
        fresh(key)?.let { return it }
        return load()?.also { if (keepIf(it)) keep(key, it) }
    }
}
