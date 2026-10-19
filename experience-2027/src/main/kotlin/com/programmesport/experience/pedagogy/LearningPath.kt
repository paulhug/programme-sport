package com.programmesport.experience.pedagogy

import com.programmesport.Activity
import com.programmesport.experience.journal.ActivityOutcome

/**
 * Parcours d'apprentissage d'un geste : Découverte → Apprentissage technique → Consolidation → Perfectionnement.
 * L'étape est un choix de **présentation** : elle dit sur quoi porter son attention et met en avant la partie utile
 * de la fiche. Elle ne change ni la dose, ni la charge, ni le choix des exercices : ce sont les décisions du moteur.
 *
 * Repère (contrat PEDAGOGY-2027 §10) : séances réalisées avec ce geste dans le journal (une activité terminée qui en
 * contient au moins une série). Un geste à « technique avancée » demande deux fois plus de pratique par étape. Une
 * série notée « technique non correcte » parmi les trois dernières séances ramène l'attention sur la technique ; une
 * pause de plus de 90 jours fait revoir les bases de l'étape précédente. La personne peut toujours lire une autre
 * étape : c'est une lecture, pas un verrou.
 */
enum class LearningStage(val labelFr: String, val focusFr: String) {
    DISCOVERY("Découverte", "Installez-vous, apprenez la version la plus simple et repérez quand vous arrêter."),
    TECHNIQUE("Apprentissage technique", "Le geste pas à pas et les erreurs à surveiller : la technique avant la charge ou le nombre."),
    CONSOLIDATION("Consolidation", "La même exécution à chaque série : rythme, respiration et repères identiques."),
    MASTERY("Perfectionnement", "Affiner les détails et, quand votre séance le prévoit, la variante plus difficile."),
}

/** Ce que le journal dit de votre pratique d'un geste. */
data class Practice(val sessions: Int, val lastAt: Long?, val recentTechniqueIssue: Boolean)

/** Une priorité de l'étape, tirée de la fiche elle-même (rien d'écrit pour l'occasion). */
data class StageFocus(val labelFr: String, val textFr: String)

data class LearningStageScene(
    val stage: LearningStage,
    /** L'étape calculée d'après le journal ; [stage] peut en différer si la personne a choisi d'en lire une autre. */
    val suggested: LearningStage,
    val whyFr: String,
    val focus: List<StageFocus>,
    val nextFr: String?,
)

object LearningPaths {
    private const val DAY = 86_400_000L
    private val BOUNDS = intArrayOf(1, 4, 12)

    fun practice(exerciseId: String, activities: List<Activity>): Practice {
        // Pratiquer, c'est avoir fait des séries de l'exercice : une séance partielle en contient de réelles.
        val done = activities.filter { a -> ActivityOutcome.of(a.state.name)?.setsAreFacts == true && a.sets.any { it.exercise == exerciseId } }.sortedBy { it.at }
        val recent = done.takeLast(3).flatMap { a -> a.sets.filter { it.exercise == exerciseId } }
        return Practice(done.size, done.lastOrNull()?.at, recent.any { it.techniqueOk == false })
    }

    fun stage(p: Practice, advanced: Boolean, now: Long): LearningStage {
        val factor = if (advanced) 2 else 1
        var stage = when {
            p.sessions < BOUNDS[0] * factor -> LearningStage.DISCOVERY
            p.sessions < BOUNDS[1] * factor -> LearningStage.TECHNIQUE
            p.sessions < BOUNDS[2] * factor -> LearningStage.CONSOLIDATION
            else -> LearningStage.MASTERY
        }
        val paused = p.lastAt != null && now - p.lastAt > 90 * DAY
        if (paused && stage.ordinal > 0) stage = LearningStage.entries[stage.ordinal - 1]
        if (p.recentTechniqueIssue && stage.ordinal > LearningStage.TECHNIQUE.ordinal) stage = LearningStage.TECHNIQUE
        return stage
    }

    fun scene(sheet: ExerciseSheetScene, p: Practice, advanced: Boolean, now: Long, chosen: LearningStage? = null): LearningStageScene {
        val suggested = stage(p, advanced, now)
        val stage = chosen ?: suggested
        val paused = p.lastAt != null && now - p.lastAt > 90 * DAY
        val why = buildString {
            append(when (p.sessions) { 0 -> "Aucune séance avec ce geste dans votre journal"; 1 -> "1 séance avec ce geste dans votre journal"
                else -> "${p.sessions} séances avec ce geste dans votre journal" })
            if (paused) append(", la dernière il y a plus de 3 mois : on revoit les bases")
            if (p.recentTechniqueIssue) append(" ; une série récente notée « technique non correcte » ramène l'attention sur la technique")
            if (advanced) append(" ; geste à technique avancée, chaque étape demande plus de pratique")
            append(".")
            if (stage != suggested) append(" Vous lisez l'étape « ${stage.labelFr} » ; celle qui correspond à votre journal est « ${suggested.labelFr} ».")
        }
        return LearningStageScene(stage, suggested, why, focus(stage, sheet), next(stage, advanced))
    }

    private fun focus(stage: LearningStage, s: ExerciseSheetScene): List<StageFocus> = when (stage) {
        LearningStage.DISCOVERY -> listOfNotNull(
            s.coachedFr?.let { StageFocus("D'abord", it) },
            s.setup.firstOrNull()?.let { StageFocus("S'installer", it) },
            StageFocus("Commencer plus facile", s.easierFr),
            StageFocus("S'arrêter si", s.stopFr),
        )
        LearningStage.TECHNIQUE -> listOfNotNull(
            s.execution.firstOrNull()?.let { StageFocus("Le geste", it) },
        ) + s.errors.take(2).map { e -> StageFocus("À surveiller", e.errorFr + (e.fixFr?.let { " → $it" } ?: "")) }
        LearningStage.CONSOLIDATION -> listOfNotNull(
            (s.tempoFr ?: s.countingFr)?.let { StageFocus("Le même rythme", it) },
            StageFocus("Respirer", s.breathingFr),
            s.keyPoints.firstOrNull()?.let { StageFocus("Le même repère", it) },
        )
        LearningStage.MASTERY -> listOfNotNull(
            s.keyPoints.lastOrNull()?.let { StageFocus("Affiner", it) },
            s.feelFr?.let { StageFocus("Sentir le bon travail", it) },
            s.harderFr?.let { StageFocus("Plus difficile, si votre séance le prévoit", it) },
        )
    }

    private fun next(stage: LearningStage, advanced: Boolean): String? {
        val f = if (advanced) 2 else 1
        return when (stage) {
            LearningStage.DISCOVERY -> "Après une première séance avec ce geste, l'accent passe à la technique."
            LearningStage.TECHNIQUE -> "Vers ${BOUNDS[1] * f} séances sans série notée « technique non correcte », l'accent passe à la régularité."
            LearningStage.CONSOLIDATION -> "Vers ${BOUNDS[2] * f} séances, l'accent passe aux détails et aux variantes."
            LearningStage.MASTERY -> null
        }
    }
}
