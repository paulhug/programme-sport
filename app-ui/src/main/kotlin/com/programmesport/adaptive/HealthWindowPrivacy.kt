package com.programmesport.adaptive

import android.view.Window
import android.view.WindowManager
import java.util.WeakHashMap

/** Window privacy has multiple owners: application lock and nested health routes. Recomposition
 * of the app shell or disposal of one nested screen must not clear another owner's protection. */
internal object HealthWindowPrivacy {
    private data class Owners(var lock:Boolean=false,var health:Int=0,var recipeCapture:Boolean=false)
    private val owners=WeakHashMap<Window,Owners>()
    @Synchronized fun lock(window:Window,enabled:Boolean) {
        val state=owners.getOrPut(window) { Owners() };state.lock=enabled;apply(window,state)
    }
    /**
     * Capture autorisée seulement pour une APK privée, et jamais pendant le verrouillage.
     * [privateRecipe] faux ignore la demande : la version publique ne peut pas lever FLAG_SECURE.
     */
    @Synchronized fun recipeCapture(window:Window,requested:Boolean,privateRecipe:Boolean) {
        val state=owners.getOrPut(window) { Owners() }
        state.recipeCapture=privateRecipe && requested
        apply(window,state)
    }
    @Synchronized fun acquire(window:Window?):()->Unit {
        if(window==null)return {}
        val state=owners.getOrPut(window) { Owners(lock=window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0) }
        state.health++;apply(window,state)
        var released=false
        return { synchronized(this) { if(!released) { released=true;state.health--;apply(window,state) } } }
    }
    private fun apply(window:Window,state:Owners) {
        val secure=state.lock || (state.health>0 && !state.recipeCapture)
        // Chaque changement d'attributs relance la mise en page de la fenêtre (clignotement vu sur le S21+) : on ne touche
        // au drapeau que s'il change réellement.
        val now=window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0
        if(secure==now)return
        if(secure)window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
