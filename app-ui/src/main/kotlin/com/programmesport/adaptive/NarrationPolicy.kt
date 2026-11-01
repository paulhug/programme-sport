package com.programmesport.adaptive

import android.content.SharedPreferences
import com.programmesport.FactNarrator

/**
 * Confidentialité des récits de l'IA (réserve de réception Codex, PR #273). Trois règles :
 *  1. [NarrationPolicy] est observable : une révocation dans les Paramètres retire tout de suite les récits affichés ;
 *  2. [NarrationMemory] garde les phrases en mémoire vive seulement (40 au plus), jamais sur le disque, et oublie
 *     celles qu'une révocation n'autorise plus ;
 *  3. [NarrationLegacy] efface au démarrage les textes que les versions précédentes écrivaient en clair.
 */
internal data class NarrationPolicy(val online: Boolean, val health: Boolean) {
    fun allows(scene: FactNarrator.Scene): Boolean = online && (!scene.health || health)
    companion object {
        /** Sans hôte (tests de composant) : le narrateur fourni décide seul. L'application fournit toujours la vraie politique. */
        val UNMANAGED = NarrationPolicy(online = true, health = true)
        val NONE = NarrationPolicy(online = false, health = false)
    }
}

internal class NarrationMemory(private val capacity: Int = 40) {
    private val entries = object : LinkedHashMap<String, Pair<FactNarrator.Scene, String>>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<FactNarrator.Scene, String>>?) = size > capacity
    }
    @Synchronized fun get(key: String, policy: NarrationPolicy): String? =
        entries[key]?.takeIf { policy.allows(it.first) }?.second
    @Synchronized fun put(key: String, scene: FactNarrator.Scene, text: String) { entries[key] = scene to text }
    /** Après une révocation : ce qui n'est plus permis est oublié, pas seulement masqué. */
    @Synchronized fun forgetDisallowed(policy: NarrationPolicy) { entries.entries.removeIf { !policy.allows(it.value.first) } }
    @Synchronized fun size() = entries.size
}

internal object NarrationLegacy {
    /** Les versions du 01/11 écrivaient `k:<clé>` (texte du récit) et `order` : effacés d'un seul geste, synchrone. */
    fun purge(prefs: SharedPreferences): Int {
        val stale = prefs.all.keys.filter { it.startsWith("k:") || it == "order" }
        if (stale.isNotEmpty()) prefs.edit().apply { stale.forEach { remove(it) } }.commit()
        return stale.size
    }
}
