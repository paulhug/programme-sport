package com.programmesport.adaptive

import android.content.Context
import com.programmesport.editorial.EditorialStore
import com.programmesport.editorial.Favorite
import com.programmesport.editorial.ShownEntry
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Historique et favoris de la bibliothèque éditoriale — **stockage intérimaire** de la branche
 * Claude. Seuls des identifiants d'entrée et des dates y figurent (aucune donnée de santé, aucun
 * texte libre). La cible est le journal chiffré, avec sa sauvegarde et sa compatibilité de
 * restauration entre versions : ce choix de format appartient à Work (EDITORIAL-2027 §8).
 *
 * Un fichier illisible ou corrompu se lit comme vide : la phrase du jour reste déterministe par
 * jour, seule l'anti-répétition perd sa mémoire.
 */
internal class EditorialPreferencesStore(context: Context) : EditorialStore {
    private val prefs = context.applicationContext.getSharedPreferences("editorial-2027", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val shownSerializer = ListSerializer(ShownEntry.serializer())
    private val favoriteSerializer = ListSerializer(Favorite.serializer())
    private val lock = Any()

    override fun history(): List<ShownEntry> = synchronized(lock) { read(KEY_HISTORY, shownSerializer) }

    override fun record(shown: ShownEntry) = synchronized(lock) {
        val current = read(KEY_HISTORY, shownSerializer)
        // Idempotent : rouvrir l'application le même jour ne double pas l'historique.
        if (current.none { it.day == shown.day && it.slot == shown.slot })
            prefs.edit().putString(KEY_HISTORY, json.encodeToString(shownSerializer, (current + shown).takeLast(MAX_HISTORY))).apply()
    }

    override fun favorites(): List<Favorite> = synchronized(lock) { read(KEY_FAVORITES, favoriteSerializer) }

    override fun setFavorite(entryId: String, on: Boolean, at: String) = synchronized(lock) {
        val current = read(KEY_FAVORITES, favoriteSerializer)
        val next = if (on) (if (current.any { it.entryId == entryId }) current else current + Favorite(entryId, at)) else current.filterNot { it.entryId == entryId }
        if (next != current) prefs.edit().putString(KEY_FAVORITES, json.encodeToString(favoriteSerializer, next)).apply()
    }

    private fun <T> read(key: String, serializer: kotlinx.serialization.KSerializer<List<T>>): List<T> =
        prefs.getString(key, null)?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() } ?: emptyList()

    private companion object {
        const val KEY_HISTORY = "history"
        const val KEY_FAVORITES = "favorites"
        /** Dix ans de phrases du jour et de titres de semaine. */
        const val MAX_HISTORY = 4_200
    }
}
