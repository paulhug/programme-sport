package com.programmesport

/**
 * Estimation de la VMA depuis un Cooper — SÉPARÉE de la mesure et de la prescription.
 *
 * Trois choses distinctes :
 * - MESURE : le Cooper enregistré (distance en 12 min) est un vrai résultat de test ; il reste
 *   utilisé tel quel par le reste du produit (objectifs, records, comparaisons).
 * - ESTIMATION (ce fichier) : VMA estimée par des formules publiées, toujours dite comme
 *   estimation, avec son domaine de validité.
 * - POLITIQUE DE PRESCRIPTION : [RunTrainingZones.applicable] ne dérive AUCUNE zone d'un Cooper
 *   (décision produit : conversion non qualifiée pour prescrire). Rien ici n'est branché sur la
 *   prescription.
 *
 * Formules :
 * - Cooper K.H., « A means of assessing maximal oxygen intake. Correlation between field and
 *   treadmill testing », JAMA 203(3):201–204, 1968 : VO2max (ml/kg/min) = (d − 504,9) / 44,73.
 * - Léger L., Mercier D., « Gross energy cost of horizontal treadmill and track running »,
 *   Sports Medicine 1:270–277, 1984 (doi:10.2165/00007256-198401040-00003) : sur piste, entre
 *   8 et 25 km/h, VO2 ≈ 3,5 × vitesse (km/h).
 */
object CooperEstimate {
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
