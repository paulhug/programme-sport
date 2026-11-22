package com.programmesport.adaptive

import com.programmesport.*
import java.util.UUID
import kotlinx.serialization.encodeToString

/** One private opening owns its return; an older receipt cannot dismiss a newer sheet for the same ID. */
internal class ProgramActionsSelection(program: GoalProgram) {
    val token = UUID.randomUUID().toString()
    val source = Codec.json.decodeFromString<GoalProgram>(Codec.json.encodeToString(program))
    override fun toString() = "ProgramActionsSelection(REDACTED)"
}

/** Only a volatile UI command; neither request nor intent is a journal type. */
internal sealed interface ProgramLifecycleIntent {
    data class Status(val status: GoalProgramStatus) : ProgramLifecycleIntent
    data object Delete : ProgramLifecycleIntent
}
internal data class ProgramLifecycleRequest(
    val source: GoalProgram,
    val intent: ProgramLifecycleIntent? = null,
) {
    override fun toString() = "ProgramLifecycleRequest(REDACTED)"
}

internal object ProgramLifecyclePresentation {
    fun eligibleChildren(program: GoalProgram, goals: List<Goal>): Int =
        goals.count { it.programId == program.id && Coach.active(it) }
    fun participation(program: GoalProgram, goal: Goal): String = when {
        goal.programId != program.id -> "Le rattachement de cet objectif doit être relu."
        !Coach.active(goal) -> when (goal.status) {
            GoalStatus.PAUSED -> "Objectif en pause : réactiver le programme ne le réactive pas."
            GoalStatus.COMPLETE -> "Objectif marqué atteint : ce statut reste conservé à la reprise du programme."
            GoalStatus.ARCHIVED -> "Objectif archivé : ce statut reste conservé à la reprise du programme."
            else -> "Objectif hors propositions : son statut propre reste conservé."
        }
        program.status != GoalProgramStatus.ACTIVE -> "Propositions suspendues par le programme ; le statut propre de cet objectif reste conservé."
        else -> "Objectif éligible aux propositions, selon ses repères, le matériel et la récupération."
    }
    fun programEffect(program: GoalProgram, goals: List<Goal>): String {
        val count = eligibleChildren(program, goals)
        return if (program.status != GoalProgramStatus.ACTIVE)
            "Aucune nouvelle proposition de ce programme. Réactiver rend éligibles ses $count objectif(s) encore actifs ou en entretien, sans changer les autres statuts."
        else "$count objectif(s) encore actifs ou en entretien sont éligibles aux propositions ; les objectifs en pause, atteints ou archivés restent conservés."
    }
}
