package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.programs.*
import java.util.Locale

/** Display-only effective metadata. The unchanged raw source alone travels to navigation and CAS. */
internal data class GoalListMetadata(val source: Goal, val parent: GoalProgram?, val resolved: ResolvedGoal?) {
    val missingParent: Boolean get() = source.programId != null && parent == null
    val priority: Double? get() = resolved?.priority ?: source.priority.takeIf { !source.inheritProgramPriority }
    val deadlineKnown: Boolean get() = resolved != null || !source.inheritProgramDeadline
    val deadline: Long? get() = if (resolved != null) resolved.deadline else source.deadline.takeIf { !source.inheritProgramDeadline }
    val effective: Goal? get() = priority?.takeIf { deadlineKnown }?.let { source.copy(priority = it, deadline = deadline) }
    val legacyPriority: Boolean get() = priority?.let { !it.isFinite() || it !in 0.5..1.5 } == true
    override fun toString() = "GoalListMetadata(REDACTED)"
    companion object {
        fun read(goals: List<Goal>, programs: List<GoalProgram>): List<GoalListMetadata> = goals.map { raw ->
            val parent = raw.programId?.let { id -> programs.singleOrNull { it.id == id } }
            val resolved = if (raw.programId == null) ResolvedGoal(raw, raw.priority, raw.deadline, false, false)
                else parent?.let { GoalPrograms.resolve(it, raw) }
            GoalListMetadata(raw, parent, resolved)
        }
        /** Stable by displayed label on ties. Missing context never acquires the raw inherited date or an ID rank. */
        fun sorted(rows: List<GoalListMetadata>, sort: String): List<GoalListMetadata> {
            val label = { row: GoalListMetadata -> row.source.name.lowercase(Locale.FRANCE) }
            return if (sort == "deadline") rows.sortedWith(compareBy<GoalListMetadata> { !it.deadlineKnown }.then(Comparator { a, b ->
                val left = a.deadline; val right = b.deadline
                when { left == null && right == null -> 0; left == null -> 1; right == null -> -1; else -> left.compareTo(right) }
            }).thenBy(label))
            else rows.sortedWith(compareByDescending<GoalListMetadata> { Coach.active(it.source) }
                .thenByDescending { it.priority }.thenBy(label))
        }
        fun unavailableCards(rows: List<GoalListMetadata>, now: Long): List<PlanCard> = rows.filter { it.missingParent }.map { row ->
            PlanCard(row.source.id, PlanKind.GOAL, row.source.name,
                "Le programme associé n’est plus disponible. Les valeurs propres restent conservées ; les champs hérités restent à relire et ne reprennent pas d’anciennes valeurs propres.",
                row.deadline.takeIf { row.deadlineKnown }?.let { ProgramsHub.deadline(it, now) }, "Rattachement à relire", null, null, null, emptyList(), "goal-projects", row.source.programId)
        }
    }
}
