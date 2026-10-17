package com.programmesport.adaptive

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Autorisation de capture, réservée aux APK privées de développement et de recette.
 *
 * Le drapeau n'entre pas au journal, aux sauvegardes ni aux exports. Une version
 * publique ignore la préférence même si un fichier local traîne encore sur l'appareil.
 * Le verrouillage de l'application reste prioritaire : voir [HealthWindowPrivacy].
 */
internal object RecipeCapture {
    private const val FILE = "recipe_window_capture"
    private const val KEY = "allowed"
    val allowed = MutableStateFlow(false)

    fun load(context: Context) {
        if (!BuildConfig.PRIVATE_RECIPE) {
            allowed.value = false
            return
        }
        allowed.value = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun set(context: Context, value: Boolean) {
        if (!BuildConfig.PRIVATE_RECIPE) {
            allowed.value = false
            return
        }
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
        allowed.value = value
    }
}
