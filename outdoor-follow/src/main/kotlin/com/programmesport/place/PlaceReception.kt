package com.programmesport.place

/**
 * Admission d'une recherche de lieux déjà faite.
 * N'appelle aucun géocodeur. Une absence de source ou de réponse ne devient ni une ville ni une route.
 * Le regroupement reste [PlaceSearch.group] : ce type ne le remplace pas.
 */
object PlaceReception {
    const val NO_SOURCE = "NO_SOURCE"
    const val NO_HIT = "NO_HIT"
    const val BLANK = "BLANK"

    data class Admission(
        val places: List<PlaceSearch.Candidate>,
        val code: String?,
        val noticeFr: String?,
    )

    /**
     * @param offlineIndexPresent un index hors ligne a réellement été ouvert pour cette recherche
     * @param onlineResponseReceived une réponse en ligne a réellement été reçue (même vide)
     * @param received uniquement les candidats de cette réponse ou de cet index
     */
    fun admit(
        query: String,
        offlineIndexPresent: Boolean,
        onlineResponseReceived: Boolean,
        received: List<PlaceSearch.Candidate> = emptyList(),
    ): Admission {
        if (query.isBlank()) {
            return Admission(emptyList(), BLANK, "Requête vide : aucun lieu n'est proposé.")
        }
        if (!offlineIndexPresent && !onlineResponseReceived) {
            return Admission(
                emptyList(),
                NO_SOURCE,
                "Aucune source de lieux : ni index hors ligne, ni réponse reçue. Aucun lieu n'est proposé.",
            )
        }
        val kept = received.filter { it.name.isNotBlank() && it.point.valid() }
        if (kept.isEmpty()) {
            val shown = query.trim().take(80)
            return Admission(
                emptyList(),
                NO_HIT,
                "Aucun lieu reçu pour « $shown ». Aucune ville ni aucune route n'est inventée.",
            )
        }
        return Admission(kept, null, PlaceSearch.providerCoverageFr(kept.first().source))
    }
}
