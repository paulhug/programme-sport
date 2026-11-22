package com.programmesport.adaptive

import android.content.SharedPreferences
import com.programmesport.FactNarrator
import com.programmesport.NarrationRequestPrivacy
import com.programmesport.NarrationReplyMemory

/**
 * Confidentialité des récits de l'IA (réserve de réception Codex, PR #273). Trois règles :
 *  1. [NarrationPolicy] est observable : une révocation dans les Paramètres retire tout de suite les récits affichés ;
 *  2. [NarrationMemory] garde les phrases en mémoire vive seulement (40 au plus), jamais sur le disque, et oublie
 *     celles qu'une révocation n'autorise plus ;
 *  3. [NarrationLegacy] efface au démarrage les textes que les versions précédentes écrivaient en clair.
 */
internal data class NarrationPolicy(val online: Boolean, val health: Boolean,
    val local:Boolean=online,val active:Boolean=true,val revision:Any?=null,
    val privateScenesSeen:Set<FactNarrator.Scene> = emptySet()) {
    fun allows(scene: FactNarrator.Scene): Boolean = active && online && (!(scene.health || scene in privateScenesSeen) || health)
    fun allows(request:NarrationRequestPrivacy.Request):Boolean=active && online && (!request.health || health)
    fun authorization()=NarrationRequestPrivacy.Authorization(active,local,health,revision)
    companion object {
        /** Sans hôte (tests de composant) : le narrateur fourni décide seul. L'application fournit toujours la vraie politique. */
        val UNMANAGED = NarrationPolicy(online = true, health = true)
        val NONE = NarrationPolicy(online = false, health = false)
    }
}

internal class NarrationMemory(private val capacity: Int = 40) {
    private val entries=NarrationReplyMemory(capacity)
    @Synchronized fun get(key:String,policy:NarrationPolicy):String?=entries.get(key,policy.authorization())
    @Synchronized fun get(request:NarrationRequestPrivacy.Request,policy:NarrationPolicy):String?=
        entries.get(request.key,policy.authorization(),request)
    @Synchronized fun put(key:String,scene:FactNarrator.Scene,text:String) {
        val request=FactNarrator.request(scene,emptyList(),"")
        entries.put(key,request,text,NarrationPolicy.UNMANAGED.authorization())
    }
    @Synchronized fun put(request:NarrationRequestPrivacy.Request,text:String,policy:NarrationPolicy) {
        entries.put(request.key,request,text,policy.authorization())
    }
    @Synchronized fun get(request:NarrationRequestPrivacy.Request,authorization:NarrationRequestPrivacy.Authorization):String?=
        entries.get(request.key,authorization,request)
    @Synchronized fun put(request:NarrationRequestPrivacy.Request,text:String,authorization:NarrationRequestPrivacy.Authorization) {
        entries.put(request.key,request,text,authorization)
    }
    /** Revoked content is forgotten, including non-HEALTH scenes containing private facts. */
    @Synchronized fun forgetDisallowed(policy:NarrationPolicy)=entries.forgetDisallowed(policy.authorization())
    @Synchronized fun size()=entries.size()
}

internal object NarrationLegacy {
    /** Les versions du 01/11 écrivaient `k:<clé>` (texte du récit) et `order` : effacés d'un seul geste, synchrone. */
    fun purge(prefs: SharedPreferences): Int {
        val stale = prefs.all.keys.filter { it.startsWith("k:") || it == "order" }
        if (stale.isNotEmpty()) prefs.edit().apply { stale.forEach { remove(it) } }.commit()
        return stale.size
    }
}
