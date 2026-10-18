package com.programmesport

/**
 * Progression multisport PAR DISCIPLINE (objectif triathlon/duathlon/swimrun et, plus
 * largement, tout objectif dont la qualité est couverte par plusieurs disciplines).
 *
 * Manque démontré avant ce module : un objectif « triathlon » (qualité hybride) ne
 * recevait AUCUNE progression — `GoalProgress.series` ne construit des séries que pour
 * un `exerciseTarget`, un protocole de course ou des observations ; les phases réalisées
 * d'entraînements enchaînés n'alimentaient rien.
 *
 * Règles de vérité :
 * - la progression est construite **par discipline** (natation, vélo, course) depuis les
 *   activités multisport réalisées (reconstruites par phase via [MultisportJournal]) et les
 *   activités mono-discipline ; **aucune conversion entre disciplines** ;
 * - une discipline sans réalisation reste **absente** (jamais zéro, jamais inventée) ;
 * - les faits sont datés de la RÉALISATION ; une correction de phase modifie uniquement
 *   la discipline corrigée ;
 * - l'absence de distance n'est pas zéro ;
 * - l'absence totale de réalisé rend les séries vides avec la raison exacte — le module
 *   ne fabrique rien depuis l'objectif.
 *
 * Pur : aucune horloge, aucun réseau, aucun écrit.
 */
object MultisportProgress {

    /** Un fait de discipline, daté de la réalisation, jamais converti. */
    data class DisciplineFact(
        val discipline: String,
        val at: Long,
        /** Durée réalisée (s) — toujours présente quand la phase est réalisée. */
        val seconds: Long,
        /** Distance mesurée (m) si réellement mesurée ; null sinon — jamais zéro. */
        val distanceM: Double?,
        val activityId: String,
        val phaseId: String,
    )

    /** Une progression par discipline : des faits datés, jamais convertis. */
    data class DisciplineSeries(
        val discipline: String,
        val facts: List<DisciplineFact>,
        /** Tendance honnête : seulement si des faits comparables existent ; sinon dite absente. */
        val trend: String,
        val explanation: String,
    )

    /**
     * Progression par discipline d'un objectif multisport (triathlon, duathlon, swimrun,
     * hybride). Les phases réalisées des activités multisport (par phaseId via
     * [MultisportJournal]) ET les activités mono-discipline participent, chacune pour sa
     * discipline — jamais converties. Une activité sans prescription d'origine
     * (`targets`) est ignorée honnêtement : ses phases ne peuvent pas être reconstituées.
     */
    fun byDiscipline(pack: Pack, goal: Goal, activities: List<Activity>, now: Long): List<DisciplineSeries> {
        require(goal.exerciseTarget == null) { "La progression par discipline s'applique aux objectifs multisport, pas aux objectifs d'exercice." }
        require(goal.quality in setOf("hybrid", "aerobic", "run")) {
            "La progression par discipline s'applique aux objectifs multisport (qualité hybride/aerobic)."
        }
        val facts = mutableListOf<DisciplineFact>()
        activities.filter { it.at <= now && it.state == ActivityState.COMPLETED && ActivityFacts.isTrainingInput(it) && it.reviewState == ReviewState.VERIFIED && it.conflicts.isEmpty() }.forEach { activity ->
            if (activity.targets.size >= 2) {
                // Activité multisport : chaque phase réalisée alimente SA discipline.
                val realized = try {
                    MultisportJournal.realized(pack, activity)
                } catch (e: IllegalArgumentException) {
                    null
                }
                realized?.phases?.forEach { phase ->
                    val seconds = phase.realized.mapNotNull { it.seconds?.toLong() }.maxOrNull()
                    if (seconds != null && seconds > 0) {
                        facts += DisciplineFact(
                            discipline = phase.discipline,
                            at = activity.at,
                            seconds = seconds,
                            distanceM = phase.realized.mapNotNull { it.distanceM }.maxOrNull(),
                            activityId = activity.id,
                            phaseId = phase.phaseId,
                        )
                    }
                }
            } else {
                // Activité mono-discipline : participe pour sa discipline, jamais convertie.
                val discipline = when (activity.sport) {
                    "run" -> "run"
                    "bike" -> "bike"
                    "swim" -> "swim"
                    else -> null
                }
                // SPORT 51 — durée ADMISSIBLE (règles Sport 50) : la durée d'effort
                // mesurée prime sur le temps écoulé (une sortie vélo de 60 min dont
                // 20 de pauses avec 40 min mesurées ne compte QUE 40 min) ; une
                // sortie REJETÉE (périodes sans données, donnée incohérente) reste
                // consultable dans le journal mais ne fabrique ni tendance ni
                // progression non démontrée. Rétrocompatible : PAR_DEFAULT sans
                // durée active retombe sur le temps écoulé, comme toujours.
                val seconds = if (discipline != null) ActiveDuration.admissibleSeconds(activity) else null
                if (discipline != null && seconds != null && seconds > 0) {
                    facts += DisciplineFact(
                        discipline = discipline,
                        at = activity.at,
                        seconds = seconds,
                        distanceM = activity.distanceM?.takeIf { it > 0 },
                        activityId = activity.id,
                        phaseId = "",
                    )
                }
            }
        }
        // Regroupement par discipline, faits triés par date de réalisation.
        return facts
            .groupBy { it.discipline }
            .map { (discipline, rows) ->
                val sorted = rows.sortedBy { it.at }
                val trend = when {
                    sorted.size < 2 -> "Tendance non établie : au moins deux expositions sont nécessaires."
                    sorted.last().at - sorted.first().at < 7L * 86_400_000L -> "Tendance non établie : historique trop court."
                    else -> {
                        val ratio = sorted.last().seconds.toDouble() / sorted.first().seconds.toDouble()
                        when {
                            ratio > 1.05 -> "Durée réalisée en hausse sur les expositions comparables (durées, même discipline)."
                            ratio < 0.95 -> "Durée réalisée en baisse sur les expositions comparables (durées, même discipline)."
                            else -> "Durée réalisée stable sur les expositions comparables (durées, même discipline)."
                        }
                    }
                }
                DisciplineSeries(
                    discipline = discipline,
                    facts = sorted,
                    trend = trend,
                    explanation = "Expositions réalisées de la discipline $discipline uniquement, datées de la réalisation ; " +
                        "aucune conversion vers une autre discipline, aucune extrapolation.",
                )
            }
            .sortedBy { it.discipline }
    }
}
