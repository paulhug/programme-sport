package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.Goal
import com.programmesport.GoalProgram
import java.util.UUID

/** A return belongs to the programme which opened it, even when membership subsequently changes. */
internal class ProgramGoalNavigation(val programId: String) {
    enum class Destination { EDIT, ROADMAP }
    class Source(val program: GoalProgram, val goal: Goal, val destination: Destination) {
        val token = UUID.randomUUID().toString()
        var pending by mutableStateOf(false)
        var saved by mutableStateOf(false)
        override fun toString() = "ProgramGoalNavigation.Source(REDACTED)"
    }
    var source by mutableStateOf<Source?>(null)
        private set
    fun open(program: GoalProgram, goal: Goal, destination: Destination): Boolean {
        if (source != null || program.id != programId || goal.programId != programId) return false
        source = Source(program, goal, destination)
        return true
    }
    fun close(expected: Source) {
        if (source === expected && !expected.pending) source = null
    }
    fun notice(opened: Source, programs: List<GoalProgram>, goals: List<Goal>): String? {
        val parent = programs.singleOrNull { it.id == programId }
        val goal = goals.singleOrNull { it.id == opened.goal.id }
        return when {
            parent == null -> "Le programme « ${opened.program.title} » n’est plus disponible. L’objectif n’a pas été déplacé vers un autre programme par ce retour."
            goal == null -> "Cet objectif n’est plus disponible. Le retour reste lié au programme « ${parent.title} »."
            goal.programId != programId -> "Cet objectif n’est plus rattaché à « ${parent.title} ». Le retour conserve ce programme ; aucun autre objectif ne sera ouvert à sa place."
            parent != opened.program -> (if (parent.title != opened.program.title)
                "Le programme « ${opened.program.title} » s’appelle maintenant « ${parent.title} »."
                else "Les réglages du programme « ${parent.title} » ont changé.") + " L’objectif et son programme seront relus avant tout enregistrement."
            goal != opened.goal -> "Cet objectif a changé depuis l’ouverture. Les nouvelles données ne remplacent pas silencieusement les saisies en cours."
            else -> null
        }
    }
    fun roadmapGoal(opened: Source, programs: List<GoalProgram>, goals: List<Goal>): Goal? =
        goals.singleOrNull { it.id == opened.goal.id && it.programId == programId }
            ?.takeIf { programs.any { p -> p.id == programId } }
}
