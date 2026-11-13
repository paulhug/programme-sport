package com.programmesport

/**
 * Estimation de la VMA depuis un Cooper — SÉPARÉE de la mesure et de la prescription.
 *
 * Trois choses distinctes :
 * - MESURE : le Cooper enregistré (distance en 12 min) est un vrai résultat de test ; il reste
 *   utilisé tel quel par le reste du produit (objectifs, records, comparaisons).
 * - ESTIMATION (ce fichier) : VMA estimée par des formules publiées, toujours dite comme
 *   estimation, avec son domaine de validité.
 * - PRESCRIPTION D-44 : [trainingVmaKmh] est la conversion prudente distance ÷ 200,
 *   indépendante de l'estimation VO2 historique ci-dessous. Ses gardes de protocole,
 *   ancienneté, source prioritaire et douleur restent au vrai appelant.
 *
 * Formules :
 * - Cooper K.H., « A means of assessing maximal oxygen intake. Correlation between field and
 *   treadmill testing », JAMA 203(3):201–204, 1968 : VO2max (ml/kg/min) = (d − 504,9) / 44,73.
 * - Léger L., Mercier D., « Gross energy cost of horizontal treadmill and track running »,
 *   Sports Medicine 1:270–277, 1984 (doi:10.2165/00007256-198401040-00003) : sur piste, entre
 *   8 et 25 km/h, VO2 ≈ 3,5 × vitesse (km/h).
 */
object CooperEstimate {
    /** D-44 : distance réellement parcourue en douze minutes sur terrain plat. */
    val TRAINING_DISTANCE_M = 1_200.0..4_000.0

    /** Approximation D-44 uniquement ; les demi-unités positives sont arrondies vers le haut. */
    fun trainingVmaKmh(distanceM: Double): Double? =
        if (!distanceM.isFinite() || distanceM !in TRAINING_DISTANCE_M) null
        else kotlin.math.floor(distanceM / 100.0 + 0.5) / 2.0

    const val INTERCEPT_M = 504.9
    const val SLOPE_M_PER_ML = 44.73
    const val TRACK_VO2_PER_KMH = 3.5
    const val KMH_PER_MS = 3.6
    /** Domaine de validité de VO2 ≈ 3,5 × km/h (Léger & Mercier 1984). */
    val VALID_KMH = 8.0..25.0

    data class Estimate(val distanceM: Double, val vo2max: Double, val vmaKmh: Double) {
        val vmaMs: Double get() = vmaKmh / KMH_PER_MS
        /** Hors 8–25 km/h, la relation linéaire n'est plus établie : l'estimation est dite hors domaine. */
        val withinValidity: Boolean get() = vmaKmh in VALID_KMH
    }

    /** Null si la distance n'est pas exploitable (non finie, ou VO2max non positive). */
    fun estimate(distanceM: Double): Estimate? {
        if (!distanceM.isFinite() || distanceM <= INTERCEPT_M) return null
        val vo2max = (distanceM - INTERCEPT_M) / SLOPE_M_PER_ML
        return Estimate(distanceM, vo2max, vo2max / TRACK_VO2_PER_KMH)
    }
}
