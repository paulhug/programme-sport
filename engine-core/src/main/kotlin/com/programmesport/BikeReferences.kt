package com.programmesport

/**
 * Références vélo fondées (lacune n°2 du HANDOFF) : le moteur ne prescrit une vitesse
 * (km/h) ou une puissance (watts) sur la phase vélo d'un enchaînement QUE depuis une
 * mesure déclarée par la personne — jamais depuis un objectif, jamais extrapolée d'une
 * autre discipline.
 *
 * Règles de vérité :
 * - une référence vélo est une **sortie mesurée déclarée** : durée ET distance, toutes deux
 *   strictement positives, datées (moins de 28 jours pour prescrire, comme le test course) ;
 * - la vitesse prescrite est **la vitesse de la sortie mesurée elle-même**, bornée
 *   raisonnablement (3–60 km/h) — le moteur ne fabrique ni progression ni plage : une
 *   référence honnête pour une séance d'endurance est la vitesse mesurée, dite comme telle ;
 * - les **watts** ne sont prescrits QUE si la personne déclare une puissance mesurée
 *   (capteur) : aucune conversion vitesse→watts n'est inventée ;
 * - une référence périmée ou invalide est **ignorée avec raison dite**, la phase vélo
 *   reste en durée (comme aujourd'hui) — jamais de vitesse fantôme.
 *
 * Pur : aucune horloge, aucun réseau, aucun écrit.
 */
object BikeReferences {
    private const val DAY = 86_400_000L

    /** Fenêtre de validité d'une référence vélo (jours) — même règle que le test course (28 j). */
    const val WINDOW_DAYS = 28

    /** Bornes de plausibilité d'une vitesse de sortie (km/h) — hors de ces bornes : donnée invalide, pas prescrite. */
    const val MIN_SPEED_KMH = 3.0
    const val MAX_SPEED_KMH = 60.0

    data class DeclaredRide(
        /** Date de la sortie mesurée (réalisation, pas import). */
        val at: Long,
        /** Durée de la sortie (secondes), strictement positive. */
        val seconds: Long,
        /** Distance de la sortie (mètres), strictement positive. */
        val distanceM: Double,
        /** Puissance moyenne mesurée (watts), uniquement si capteur — sinon null. */
        val averageWatts: Int? = null,
    ) {
        init {
            require(seconds > 0 && distanceM > 0 && distanceM.isFinite()) {
                "Une référence vélo exige une durée et une distance mesurées, strictement positives."
            }
            averageWatts?.let { require(it > 0) { "Une puissance déclarée doit être positive." } }
        }

        /** Vitesse de la sortie (km/h), calculée de la mesure — jamais extrapolée. */
        val speedKmh: Double = distanceM / 1000.0 / (seconds / 3600.0)
    }

    data class Reference(
        val speedKmh: Double,
        val watts: Int?,
        val at: Long,
        val basis: String,
    )

    /**
     * Référence applicable pour prescrire, ou null avec raison : la sortie déclarée la plus
     * récente dans la fenêtre, dont la vitesse est plausible. Aucune fabrication.
     */
    fun applicable(rides: List<DeclaredRide>, now: Long): Pair<Reference?, String?> {
        val valid = rides
            .filter { it.at in (now - WINDOW_DAYS * DAY)..now }
            .filter { it.speedKmh in MIN_SPEED_KMH..MAX_SPEED_KMH }
            .sortedWith(compareBy<DeclaredRide> { it.at }.thenBy { it.seconds })
        if (valid.isEmpty()) {
            return null to "Aucune sortie vélo mesurée dans les $WINDOW_DAYS derniers jours : la phase vélo reste prescrite en durée, aucune vitesse n'est inventée."
        }
        val latest = valid.last()
        val basis = buildString {
            append("sortie vélo mesurée du ")
            append(java.time.Instant.ofEpochMilli(latest.at).atZone(java.time.ZoneOffset.UTC).toLocalDate())
            append(" (")
            append(number(latest.distanceM / 1000.0))
            append(" km en ")
            append(HumanDuration.seconds(latest.seconds))
            append(")")
        }
        return Reference(latest.speedKmh, latest.averageWatts, latest.at, basis) to null
    }

    /**
     * Métriques de la phase vélo : vitesse prescrite UNIQUEMENT si la référence existe ;
     * sinon durée seule, et la raison est rendue pour être dite dans la séance.
     */
    fun metricsOrReason(rides: List<DeclaredRide>, now: Long): Pair<MultisportContract.PhaseMetrics?, String?> {
        val (reference, reason) = applicable(rides, now)
        if (reference == null) return null to reason
        return MultisportContract.PhaseMetrics(
            discipline = "bike",
            speedKmh = reference.speedKmh,
            watts = reference.watts,
        ) to null
    }
}
