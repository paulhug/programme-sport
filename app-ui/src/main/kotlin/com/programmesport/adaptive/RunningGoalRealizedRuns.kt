package com.programmesport.adaptive

import com.programmesport.*

/**
 * Raccord minimal « objectif de course → courses réalisées comparables » (lab #24, portage #113).
 *
 * Lecture PURE de la série existante `GoalProgress.series(...)` d'id `realized:run` et du journal
 * déjà chargé (`Snapshot.input(pack).activities`) : aucune seconde série, aucun stockage, aucune règle.
 * - comparable = ce que la série retient (course complétée, distance EXACTE de l'objectif, durée
 *   ADMISSIBLE ActiveDuration, même provenance que la dernière) ; une course ordinaire n'est jamais
 *   un test standardisé et n'entre pas dans `RunningGoals.review` ;
 * - allure min/km = durée admissible ÷ distance mesurée de l'activité, rien d'autre ;
 * - évolution affichée seulement quand le moteur l'établit (relevés récents suffisants) ;
 *   aucune projection ni prévision n'est exposée ici.
 * Libellés provisoires, à revoir par Claude.
 */
internal object RunningGoalRealizedRuns {
    const val SERIES_ID = "realized:run"

    data class Run(
        val activityId: String,
        val at: Long,
        /** Durée ADMISSIBLE (s), valeur de la série. */
        val seconds: Double,
        /** Distance mesurée de l'activité (m). */
        val distanceM: Double?,
        /** s/km, null si la distance ou la durée ne permettent pas un calcul honnête. */
        val paceSecondsPerKm: Double?,
        val provenance: String,
    )

    data class View(
        val targetSeconds: Double?,
        val distanceM: Double,
        val latest: Run?,
        /** Performances antérieures comparables, la plus récente d'abord. */
        val previous: List<Run>,
        /** Non nul seulement si le moteur établit une évolution. */
        val evolution: String?,
    )

    private val ESTABLISHED = setOf("Évolution favorable observée", "Évolution défavorable observée", "Stable sur les relevés comparables")

    fun of(pack: Pack, goal: Goal, input: Input, observations: List<Observation>, now: Long): View? {
        val protocol = RunningGoals.protocol(pack, goal) ?: return null
        val guided = protocol.guided ?: return null
        if (guided.mode != BenchmarkMode.RUN_TIME) return null
        val distance = guided.distanceM ?: return null
        val series = GoalProgress.series(pack, goal, input, emptyList(), observations, now).firstOrNull { it.id == SERIES_ID }
        val runs = series?.review?.facts.orEmpty().mapNotNull { fact ->
            val activity = input.activities.firstOrNull { "realized-" + it.id == fact.evidence } ?: return@mapNotNull null
            val seconds = fact.point.value
            val metres = activity.distanceM
            val pace = if (metres != null && metres.isFinite() && metres > 0 && seconds.isFinite() && seconds > 0) seconds / (metres / 1000.0) else null
            Run(activity.id, fact.point.at, seconds, metres, pace,
                activity.sources.firstOrNull()?.let(OutdoorPresentation::source) ?: "Journal")
        }.sortedByDescending { it.at }
        val evolution = series?.review?.trend?.takeIf { it in ESTABLISHED && runs.size >= 2 }
        return View(goal.target, distance, runs.firstOrNull(), runs.drop(1), evolution)
    }

    fun km(distanceM: Double): String = java.math.BigDecimal.valueOf(distanceM / 1000.0).stripTrailingZeros().toPlainString().replace('.', ',')

    fun duration(seconds: Double): String {
        val s = Math.round(seconds)
        return "${s / 3600}:${(s / 60 % 60).toString().padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}"
    }

    fun line(run: Run): String = buildString {
        append(duration(run.seconds))
        run.paceSecondsPerKm?.let { append(" · ").append(RunningGoals.paceLabel(it)) }
        append(" · ").append(date(run.at)).append(" · ").append(run.provenance)
    }

    fun absence(distanceM: Double): String =
        "Aucune course réalisée comparable sur exactement ${km(distanceM)} km. Aucun temps n’est prédit ; une course sur une autre distance n’est pas comparable."

    const val NOT_A_TEST = "Course réalisée, pas un test standardisé : elle suit votre progression sans débloquer d’allures spécifiques."
}
