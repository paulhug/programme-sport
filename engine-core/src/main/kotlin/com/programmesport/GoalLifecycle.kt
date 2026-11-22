package com.programmesport

/**
 * Ce qu'il faut réécrire autour d'un objectif ou d'un programme qu'on supprime ou archive.
 *
 * ## Le défaut corrigé
 *
 * Supprimer posait une pierre tombale sur la seule entrée visée. Les références, elles,
 * restaient : l'identifiant de l'objectif demeurait dans le `goalOrder` de son programme et
 * dans les objectifs suivis du coach ; supprimer un programme laissait ses objectifs avec un
 * `programId` pointant sur un programme qui n'existe plus — donc invisibles dans la vue
 * d'entraînement, puisque [GoalPrograms.trainingGoals] masque les objectifs d'un programme
 * dont il ne retrouve pas l'état actif. C'est exactement l'« élément fantôme ailleurs dans
 * l'app » signalé à la recette.
 *
 * Le calcul est ici, pur, pour être testé sur des cas nommés plutôt que vérifié à la main
 * dans une transaction Room.
 *
 * ## Ce que supprimer ne touche pas
 *
 * Rien du journal factuel : séances, mesures, douleurs et résultats de test sont conservés.
 * Un objectif décrit une intention ; les faits enregistrés sous son règne ne lui
 * appartiennent pas. L'interface le dit à l'utilisateur avant qu'il confirme.
 */
object GoalLifecycle {

    /**
     * Écritures à appliquer en plus de la pierre tombale : les entités dont le contenu change
     * parce que la cible disparaît.
     *
     * @param goals objectifs à réécrire (jamais supprimés par cette opération)
     * @param programs programmes à réécrire
     * @param focusedGoalIds nouvelle sélection d'objectifs suivis, ou `null` si inchangée
     */
    data class Cleanup(
        val goals: List<Goal> = emptyList(),
        val programs: List<GoalProgram> = emptyList(),
        val focusedGoalIds: Set<String>? = null,
    ) {
        val isEmpty: Boolean get() = goals.isEmpty() && programs.isEmpty() && focusedGoalIds == null
    }

    /** Références à réécrire quand l'objectif [goalId] disparaît. */
    fun deletingGoal(
        goalId: String,
        programs: List<GoalProgram>,
        focusedGoalIds: Set<String>?,
        now: Long,
    ): Cleanup = Cleanup(
        programs = programs.filter { goalId in it.goalOrder }
            .map { it.copy(goalOrder = it.goalOrder - goalId, modified = now) },
        // `null` signifie « suivre tous les objectifs actifs » : ne pas le matérialiser en un
        // ensemble explicite, sans quoi supprimer un objectif figerait la sélection.
        focusedGoalIds = focusedGoalIds?.takeIf { goalId in it }?.minus(goalId),
    )

    /**
     * Références à réécrire quand le programme [programId] disparaît.
     *
     * Ses objectifs sont détachés, pas supprimés : ils redeviennent des objectifs libres,
     * visibles et modifiables. Supprimer un classeur ne supprime pas ce qu'il contient, et
     * l'utilisateur qui voudrait le contraire peut supprimer chaque objectif ensuite.
     */
    fun deletingProgram(programId: String, goals: List<Goal>, now: Long): Cleanup = Cleanup(
        goals = goals.filter { it.programId == programId }.map {
            it.copy(
                programId = null,
                // L'héritage n'a plus de parent : le figer sur la valeur propre de l'objectif
                // évite qu'il reprenne la priorité d'un futur programme homonyme.
                inheritProgramPriority = false,
                inheritProgramDeadline = false,
                modified = now,
            )
        },
    )

    /**
     * Archiver un objectif : il quitte les propositions et les objectifs suivis, mais reste
     * consultable et réactivable. C'est le geste que la recette réclamait depuis plusieurs
     * cycles entre « mettre en pause » (temporaire) et « supprimer » (définitif).
     */
    fun archivingGoal(goal: Goal, focusedGoalIds: Set<String>?, now: Long): Pair<Goal, Cleanup> =
        goal.copy(status = GoalStatus.ARCHIVED, modified = now) to
            Cleanup(focusedGoalIds = focusedGoalIds?.takeIf { goal.id in it }?.minus(goal.id))

    /** Réactiver ce qui a été archivé ou mis en pause. */
    fun reactivating(goal: Goal, now: Long): Goal =
        goal.copy(status = GoalStatus.ACTIVE, modified = now)

    fun archivingProgram(program: GoalProgram, now: Long): GoalProgram =
        program.copy(status = GoalProgramStatus.ARCHIVED, modified = now)

    fun reactivating(program: GoalProgram, now: Long): GoalProgram =
        program.copy(status = GoalProgramStatus.ACTIVE, modified = now)

    /**
     * Phrase montrée avant de confirmer une suppression : ce qui part, ce qui reste.
     *
     * La recette demande que l'action « explique les conséquences ». Les écrire ici plutôt
     * que dans chaque écran évite que deux listes jumelles finissent par dire deux choses
     * différentes du même geste — ce qui était déjà arrivé entre CoachScreen et
     * RunningGoalsScreen.
     */
    fun deletionConsequences(goal: Goal, programs: List<GoalProgram>): String {
        val program = programs.firstOrNull { it.id == goal.programId }
        return buildString {
            append("« ${goal.name} » disparaît de tes objectifs et des propositions à venir.")
            if (program != null) append(" Il est aussi retiré du programme « ${program.title} », qui reste.")
            append(" Les séances, mesures et résultats déjà enregistrés sont conservés :")
            append(" ils appartiennent à ton journal, pas à cet objectif.")
            append(" Cette action ne peut pas être annulée depuis l'application.")
        }
    }

    fun deletionConsequences(program: GoalProgram, goals: List<Goal>): String {
        val children = goals.count { it.programId == program.id }
        return buildString {
            append("« ${program.title} » disparaît.")
            append(
                when (children) {
                    0 -> " Il ne contient aucun objectif."
                    1 -> " Son objectif redevient un objectif libre : il n'est pas supprimé."
                    else -> " Ses $children objectifs redeviennent des objectifs libres : ils ne sont pas supprimés."
                }
            )
            append(" Les séances, mesures et résultats déjà enregistrés sont conservés.")
            // Recette S21+ (G2) : la suppression d'un programme propose « Annuler » dans le bandeau ; ne pas dire l'inverse.
            append(" Juste après, « Annuler » dans le bandeau le rétablit pendant quelques secondes ; ensuite, ce n'est plus possible depuis l'application.")
        }
    }
}
