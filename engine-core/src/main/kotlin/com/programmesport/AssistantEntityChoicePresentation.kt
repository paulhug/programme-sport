package com.programmesport

/** Human-readable source choices. IDs remain in Option and never become presentation text. */
object AssistantEntityChoicePresentation {
    data class Label(val titleFr: String, val detailFr: String)

    /** The caller compares the pending request's exact journal heads before asking for labels. */
    fun read(option: AssistantEntityClarification.Option, world: AssistantWorld, sourceCurrent: Boolean): Label? {
        if (!sourceCurrent) return null
        val goals = AssistantModelPrivacy.modelGoals(world.goals, world.settings.assistantHealthAccess)
        val programs = AssistantModelPrivacy.modelPrograms(world.programs, world.goals, world.settings.assistantHealthAccess)
        fun date(at: Long) = GoalDates.display(at, world.zone)
        return when (option.kind) {
            AssistantEntityClarification.Kind.GOAL -> {
                val goal = goals.singleOrNull { it.id == option.id && it.name == option.name } ?: return null
                val parent = programs.singleOrNull { it.id == goal.programId }
                val ambition = goal.metric == "free" || goal.heldPath != null
                val details = mutableListOf(if (ambition) "Ambition" else "Objectif", when (goal.status) {
                    GoalStatus.ACTIVE -> "En cours"
                    GoalStatus.MAINTAIN -> "À maintenir"
                    GoalStatus.PAUSED -> "En pause"
                    GoalStatus.COMPLETE -> "Marqué atteint"
                    GoalStatus.ABANDONED -> "Abandonné"
                    GoalStatus.ARCHIVED -> "Archivé"
                })
                if (!ambition) goal.target?.takeIf { it.isFinite() && it > 0 }?.let { target ->
                    val spec = goal.exerciseTarget
                    val unit = if (spec?.measure == GoalMeasure.LOAD) when (spec.load.kind) {
                        LoadKind.PAIR -> "kg par main"
                        LoadKind.BAR_TOTAL -> "kg au total"
                        LoadKind.MACHINE -> "kg affichés"
                        else -> goal.unit
                    } else goal.unit
                    details += "Cible : ${number(target)} $unit".trimEnd() +
                        (if (spec?.measure == GoalMeasure.LOAD) spec.reps?.let { " pour $it répétitions" }.orEmpty() else "") +
                        spec?.windowSeconds?.let { " en $it s" }.orEmpty()
                }
                if (goal.inheritProgramDeadline) {
                    details += if (parent == null) "Échéance commune à relire"
                        else parent.defaultDeadline?.let { "Échéance commune : ${date(it)}" } ?: "Sans échéance commune"
                } else details += goal.deadline?.let { "Échéance : ${date(it)}" } ?: "Sans échéance"
                parent?.let { details += "Programme : ${it.title}" }
                details += "Créé le ${date(goal.created)}"
                Label(goal.name, details.joinToString(" · "))
            }
            AssistantEntityClarification.Kind.PROGRAM -> {
                val program = programs.singleOrNull { it.id == option.id && it.title == option.name } ?: return null
                val status = when (program.status) {
                    GoalProgramStatus.ACTIVE -> "En cours"
                    GoalProgramStatus.PAUSED -> "En pause"
                    GoalProgramStatus.COMPLETE -> "Terminé"
                    GoalProgramStatus.ARCHIVED -> "Archivé"
                }
                Label(program.title, listOf("Programme", status,
                    program.defaultDeadline?.let { "Échéance commune : ${date(it)}" } ?: "Sans échéance commune",
                    "Créé le ${date(program.created)}").joinToString(" · "))
            }
        }
    }
}
