package com.programmesport

/**
 * Une recherche sans index et sans réponse ne propose aucun lieu.
 * N'appelle aucun géocodeur et n'invente pas de coordonnée.
 */
object PlaceGate {
    const val NO_SOURCE = "NO_SOURCE"
    const val NO_HIT = "NO_HIT"
    const val BLANK = "BLANK"

    data class Decision<T>(val places: List<T>, val code: String?, val noticeFr: String?)

    fun <T> admit(
        query: String,
        offlineIndexPresent: Boolean,
        onlineResponseReceived: Boolean,
        received: List<T>,
        acceptable: (T) -> Boolean,
    ): Decision<T> {
        if (query.isBlank()) {
            return Decision(emptyList(), BLANK, "Requête vide : aucun lieu n'est proposé.")
        }
        if (!offlineIndexPresent && !onlineResponseReceived) {
            return Decision(
                emptyList(),
                NO_SOURCE,
                "Aucune source de lieux : ni index hors ligne, ni réponse reçue. Aucun lieu n'est proposé.",
            )
        }
        val kept = received.filter(acceptable)
        if (kept.isEmpty()) {
            val shown = query.trim().take(80)
            return Decision(
                emptyList(),
                NO_HIT,
                "Aucun lieu reçu pour « $shown ». Aucune ville ni aucune route n'est inventée.",
            )
        }
        return Decision(kept, null, null)
    }
}
