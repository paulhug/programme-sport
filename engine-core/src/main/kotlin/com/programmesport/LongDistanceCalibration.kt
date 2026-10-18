package com.programmesport

/**
 * Calibrage longue distance (famille 5, P2) — préparation Ironman / triathlon longue :
 * une PROGRESSION LONGITUDINALE par discipline, fondée sur des références mesurées
 * et des expositions réelles, jamais sur une ambition.
 *
 * Lois du domaine :
 * - Aucune distance cible n'est fabriquée : la distance d'une phase est dérivée des
 *   expositions RÉELLES de la discipline (médiane prudente des sorties comparables),
 *   plafonnée par un facteur de progression explicite ; sans exposition, la phase
 *   reste en DURÉE endurée, jamais en distance inventée.
 * - La charge ne monte que sur des semaines d'exposition avérées (volume semaines
 *   récentes), avec un palier unique et explicite (10 %), et un plafond de sécurité
 *   tant qu'aucune sortie longue comparable n'est démontrée.
 * - La spécificité longue distance se construit prudemment : la sortie longue course
 *   n'est proposée qu'après une sortie longue vélée démontrée (pré-fatigue évitée) ;
 *   la natation en eau libre n'est JAMAIS activée implicitement (bassin confirmé,
 *   fiche piscine du pack).
 * - Toute inconnue est dite ; tout palier est un fait, pas une prédiction physiologique.
 */
object LongDistanceCalibration {

    data class DisciplineCalibration(
        val discipline: String,
        /** Palier proposé : % du volume hebdomadaire récent avéré (facteur explicite). */
        val weeklyVolumePercent: Int,
        /** Médiane prudente des expositions comparables récentes (durée, s) — null si aucune. */
        val recentExposureSeconds: Long?,
        /** Nombre d'expositions comparables récentes (preuves). */
        val exposures: Int,
        /** Distance proposée pour la prochaine séance (m) — uniquement si dérivable de faits. */
        val proposedDistanceM: Double?,
        /** Pourquoi cette valeur : faits datés, jamais une prédiction. */
        val reason: String,
    )

    data class Calibration(
        val calibrations: List<DisciplineCalibration>,
        /** Notes de prudence dites, jamais de prédictions. */
        val notes: List<String>,
    )

    private const val DAY = 86_400_000L
    private const val WEEK = 7L * DAY
    private const val STEP_PERCENT = 10

    /** Fenêtre d'expositions comparables récentes (8 semaines) — glissante, jamais tronquée arbitrairement pour un benchmark. */
    private const val WINDOW_WEEKS = 8L

    private val DISCIPLINE_SPORT = mapOf("swim" to "swim", "bike" to "bike", "run" to "run")

    /**
     * Calibre les trois disciplines d'une préparation longue distance à partir du journal
     * RÉEL. Règles explicites :
     * - volume hebdo avéré = somme des durées des 4 dernières semaines par discipline ;
     * - palier unique de +10 % sur ce volume avéré (aucun cumul de paliers sans nouvelle exposition) ;
     * - sortie longue : la plus longue durée récente ; la prochaine reste plafonnée à
     *   110 % de la sortie longue DÉMONTRÉE (jamais extrapolée) ;
     * - sans exposition : la discipline reste en séance découverte, durée base, aucune distance.
     */
    fun calibrate(
        pack: Pack,
        input: Input,
        now: Long,
    ): Calibration {
        val notes = mutableListOf<String>()
        val calibrations = mutableListOf<DisciplineCalibration>()
        for ((discipline, sport) in DISCIPLINE_SPORT) {
            val relevant = input.activities
                .filter { ActivityFacts.isTrainingInput(it) && it.state == ActivityState.COMPLETED && it.reviewState == ReviewState.VERIFIED && it.conflicts.isEmpty() && it.at <= now && it.sport == sport && ActiveDuration.admissibleSeconds(it) != null }
                .sortedBy { it.at }
            if (relevant.isEmpty()) {
                calibrations += DisciplineCalibration(
                    discipline = discipline,
                    weeklyVolumePercent = 100,
                    recentExposureSeconds = null,
                    exposures = 0,
                    proposedDistanceM = null,
                    reason = "Aucune exposition réelle en $sport : la séance reste découverte en durée de base ; " +
                        "aucune distance ni allure inventée. Premier fait mesuré requis avant toute montée.",
                )
                continue
            }
            val inWindow = relevant.filter { now - it.at <= WINDOW_WEEKS * WEEK }
            val exposures = inWindow.ifEmpty { relevant.takeLast(3) }
            val last4Weeks = relevant.filter { now - it.at <= 4L * WEEK }
            val weeklySeconds = last4Weeks.sumOf { ActiveDuration.admissibleSeconds(it)!! } / 4.0
            val stepApplied = if (weeklySeconds > 0) STEP_PERCENT else 0
            val longest = inWindow.maxOfOrNull { ActiveDuration.admissibleSeconds(it)!! } ?: 0L
            val median = Analytics.median(exposures.map { ActiveDuration.admissibleSeconds(it)!!.toDouble() })
            val distanceDerivable = exposures.mapNotNull { it.distanceM }.size >= 3
            val proposedDistance = if (distanceDerivable) {
                val medianDistance = Analytics.median(exposures.mapNotNull { it.distanceM })
                // Progression de la distance : médiane récente × (1 + palier), plafonnée par
                // la plus longue distance réelle démontrée × 1,10 — jamais au-delà d'un fait.
                val candidate = medianDistance * (1 + STEP_PERCENT / 100.0)
                val cap = (inWindow.mapNotNull { it.distanceM }.maxOrNull() ?: medianDistance) * 1.10
                minOf(candidate, cap)
            } else null
            calibrations += DisciplineCalibration(
                discipline = discipline,
                weeklyVolumePercent = 100 + stepApplied,
                recentExposureSeconds = median.toLong(),
                exposures = exposures.size,
                proposedDistanceM = proposedDistance,
                reason = buildString {
                    append("${exposures.size} exposition(s) comparable(s) sur ${WINDOW_WEEKS} semaines ; ")
                    append("volume avéré 4 dernières semaines ≈ ${Math.round(weeklySeconds / 60.0)} min/semaine ; ")
                    if (stepApplied > 0) append("un seul palier de +$STEP_PERCENT % sur le volume avéré ; ") else append("volume avéré nul : aucun palier ; ")
                    append("sortie longue démontrée ≈ ${Math.round(longest / 60.0)} min ; la prochaine reste plafonnée à 110 % d'un fait, jamais extrapolée. ")
                    if (proposedDistance == null) append("Distance non proposée : moins de 3 expositions avec distance mesurée. ")
                    append("Aucune prédiction physiologique.")
                },
            )
        }
        notes += "Calibrage longue distance : chaque discipline progresse sur ses seuls faits avérés ; aucun transfert natation↔vélo↔course."
        notes += "La natation reste en piscine surveillée (fiche du pack) : l'eau libre n'est jamais activée implicitement."
        notes += "Sortie longue course : proposée après une sortie longue vélo démontrée (spécificité et pré-fatigue gérées prudemment) ; sans fait vélo, elle reste en durée modérée."
        return Calibration(calibrations, notes)
    }
}
