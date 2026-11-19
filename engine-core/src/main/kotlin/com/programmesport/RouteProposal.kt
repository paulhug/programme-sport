package com.programmesport

/**
 * Un itinéraire proposé par un outil de l'Assistant, affiché en carte dans le fil (mini-tracé, chiffres)
 * et ouvrable sur la carte. Calculé par l'application, jamais rédigé par le modèle : le modèle ne reçoit
 * que le texte de l'outil, sans ces coordonnées.
 *
 * Mémoire de session uniquement : rien de ceci n'est écrit dans le journal.
 */
data class RouteProposal(
    /** Stable pendant la session : relie la carte du fil au parcours ouvert sur la carte. */
    val id: String,
    val titleFr: String,
    val distanceM: Double,
    val ascentM: Double? = null,
    val durationMin: Int? = null,
    /** Pratique en clair : « Course », « Vélo », « Randonnée »… */
    val practiceFr: String? = null,
    /** Tracé réduit (≤ [MAX_POINTS]), latitude/longitude, pour le dessin. */
    val points: List<GeoPoint> = emptyList(),
    /** Étape d'un trek (1, 2…), null pour un parcours simple. */
    val stage: Int? = null,
    /** Lieu d'arrivée de l'étape (refuge, camping…), si connu. */
    val endFr: String? = null,
    /** Vigilance factuelle calculée par l'outil (pas d'hébergement, long tronçon sans eau, arrivée de nuit…). */
    val warningsFr: List<String> = emptyList(),
) {
    companion object {
        const val MAX_POINTS = 200

        /** Réduit un tracé à au plus [MAX_POINTS] points en gardant le premier et le dernier. */
        fun reduce(points: List<GeoPoint>, max: Int = MAX_POINTS): List<GeoPoint> {
            if (points.size <= max || max < 2) return points
            val step = (points.size - 1).toDouble() / (max - 1)
            return List(max) { i -> points[(i * step).toInt().coerceAtMost(points.size - 1)] }.let { it.dropLast(1) + points.last() }
        }
    }
}
