package com.programmesport

/**
 * Pont entre une ACTIVITÉ multisport réalisée (le journal réel du produit : `Activity` avec
 * `sets` plats) et le [MultisportContract.MultisportSession]. C'est la pièce que Work devra
 * connaître pour persister/rejouer un enchaînement sans créer une seconde vérité.
 *
 * Chaîne couverte (scénario MISSION B) :
 * prescription (`MultisportSession` prescrite, `Activity.targets` = les Step des phases)
 * → réalisation (l'utilisateur enregistre ses séries, `SetResult.step` = le phaseId)
 * → reconstruction (ce fichier : les phases et leurs résultats réels, phase par phase)
 * → **correction d'UNE phase** ([correct]) : modifie uniquement les résultats de la phase
 * visée, préserve strictement les autres phases et la prescription d'origine
 * (`Activity.targets` inchangé) ;
 * → journal ([journal]): l'`Activity` corrigée reste une activité ordinaire du moteur —
 * `Engine.replay` / `ExerciseProgress` / `GoalProgress` fonctionnent dessus sans
 * modification, aucune double vérité, aucun double comptage.
 *
 * Pur : aucune horloge, aucun réseau, aucun écrit.
 */
object MultisportJournal {
    /**
     * Reconstruit les phases réalisées d'une activité multisport à partir de sa
     * prescription d'origine (`targets`) et de ses séries réelles (`sets`).
     *
     * Règles de vérité :
     * - une phase sans aucune série réalisée reste **absente du réalisé** (jamais zéro) ;
     * - chaque série est rattachée à SA phase par `SetResult.step` (phaseId) — une série
     *   orpheline (step inconnu) est signalée, jamais silencieusement rattachée ;
     * - la discipline de chaque phase est relue depuis la prescription, jamais devinée ;
     * - les métriques réalisées sont par phase : aucune moyenne multisport.
     */
    data class RealizedPhases(
        val activityId: String,
        val at: Long,
        /** Phases avec au moins une série réalisée, dans l'ordre de prescription. */
        val phases: List<MultisportContract.Phase>,
        /** Steps prescrits sans aucune série : absents du réalisé, jamais zéro. */
        val notRealized: List<String>,
        /** Séries dont le step ne correspond à aucune phase prescrite : signalées. */
        val orphanSets: List<SetResult>,
    ) {
        init {
            require(phases.map { it.phaseId }.distinct().size == phases.size) { "phaseId dupliqué." }
        }
    }

    /** Discipline d'une phase prescrite : relue depuis la prescription (Step.exercise → sport du pack). */
    fun disciplineOf(pack: Pack, step: Step): String {
        val exercise = pack.exercises.firstOrNull { it.id == step.exercise }
            ?: return "inconnu"
        return when (exercise.type) {
            "run" -> "run"
            "walk" -> "walk"
            "cardio" -> when (step.exercise) {
                "swim_freestyle" -> "swim"
                "bike_easy" -> "bike"
                "combat_shadow" -> "combat"
                else -> "cardio"
            }
            "strength" -> "strength"
            else -> exercise.type
        }
    }

    /**
     * Reconstruit le réalisé par phase. La prescription d'origine (`targets`) est
     * **indispensable** : sans elle, la discipline ne peut pas être relue honnêtement
     * (une série libre n'appartient à aucune phase identifiable).
     */
    fun realized(pack: Pack, activity: Activity): RealizedPhases {
        require(activity.targets.isNotEmpty()) {
            "Prescription d'origine absente : sans Activity.targets, aucune phase multisport ne peut être reconstruite honnêtement."
        }
        val byPhase = activity.sets.groupBy { it.step }
        val phases = mutableListOf<MultisportContract.Phase>()
        val notRealized = mutableListOf<String>()
        val knownSteps = activity.targets.map { it.id }.toSet()
        val orphans = mutableListOf<SetResult>()
        activity.targets.filter { it.block == Block.MAIN }.forEach { step ->
            val rows = byPhase[step.id].orEmpty()
            if (rows.isEmpty() || disciplineOf(pack, step) !in MultisportContract.DISCIPLINES) {
                notRealized += step.id
                return@forEach
            }
            val metrics = MultisportContract.PhaseMetrics(
                discipline = disciplineOf(pack, step),
                seconds = rows.mapNotNull { it.seconds }.maxOrNull(),
                distanceM = rows.mapNotNull { it.distanceM }.maxOrNull(),
            )
            phases += MultisportContract.Phase(step.id, metrics.discipline, phases.size + 1, step, metrics, rows)
        }
        orphans += activity.sets.filter { it.step !in knownSteps }
        return RealizedPhases(activity.id, activity.at, phases, notRealized, orphans)
    }

    /**
     * CORRECTION D'UNE SEULE PHASE : applique [transform] aux seules séries de la phase
     * [phaseId] et rend une nouvelle `Activity` identique par ailleurs — les autres phases,
     * la prescription d'origine (`targets`), la date de réalisation et l'identité sont
     * **strictement préservées**. Une correction ne peut pas déplacer une série d'une phase
     * vers une autre : [transform] reçoit les séries de la phase visée et rend leurs
     * remplaçantes pour la même phase.
     */
    fun correct(activity: Activity, phaseId: String, transform: (List<SetResult>) -> List<SetResult>): Activity {
        val knownSteps = activity.targets.map { it.id }.toSet()
        require(phaseId in knownSteps) { "Phase inconnue dans la prescription : $phaseId" }
        val kept = mutableListOf<SetResult>()
        val target = mutableListOf<SetResult>()
        activity.sets.forEach { row ->
            if (row.step == phaseId) target += row else kept += row
        }
        val replaced = transform(target).onEach { row ->
            require(row.step == phaseId) { "Une correction de phase ne peut pas déplacer une série vers une autre phase." }
        }
        return activity.copy(sets = kept + replaced)
    }

    /**
     * L'activité reste ordinaire pour le moteur : expositions, comparaisons et reprises
     * fonctionnent dessus sans double comptage (chaque série existe une fois, rattachée à
     * une seule phase). Ce point d'entrée documente le raccord : le journal n'a PAS besoin
     * d'un type spécial.
     */
    fun journal(activity: Activity): Activity = activity
}
