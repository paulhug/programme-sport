package com.programmesport

data class ResolvedGoal(
    val goal: Goal,
    val priority: Double,
    val deadline: Long?,
    val priorityInherited: Boolean,
    val deadlineInherited: Boolean,
)

data class GoalProgramProgress(
    val total: Int,
    val active: Int,
    val complete: Int,
    val ratio: Double?,
)

data class GoalProgramRevision(val event:String,val recorded:Long,val program:GoalProgram)

/** Pure operations keep program defaults and per-goal exceptions explicit and auditable. */
object GoalPrograms {
    /** Program lifecycle filters the training view, never rewrites child goals or history. */
    fun trainingGoals(programs:List<GoalProgram>,goals:List<Goal>):List<Goal> {
        val byId=programs.associateBy {it.id}
        return goals.mapNotNull {goal ->
            val program=byId[goal.programId]
            when {
                // An attached child needs its actual parent state. Only an explicit detach
                // restores an independent goal; an absent parent never revives stale defaults.
                goal.programId==null -> goal
                program==null -> null
                program.status!=GoalProgramStatus.ACTIVE -> null
                else -> resolve(program,goal).let {goal.copy(priority=it.priority,deadline=it.deadline)}
            }
        }
    }

    fun valid(program: GoalProgram): Boolean =
        program.id.isNotBlank() &&
            program.title.isNotBlank() &&
            program.title.length <= 120 &&
            (program.description?.length ?: 0) <= 2000 &&
            program.goalOrder.distinct().size == program.goalOrder.size &&
            program.defaultPriority?.let { it.isFinite() && it in 0.5..1.5 } != false &&
            listOfNotNull(program.created, program.modified, program.defaultDeadline)
                .all { it in -62135596800000L..253402300799999L }

    fun children(program: GoalProgram, goals: List<Goal>): List<Goal> =
        goals.filter { it.programId == program.id }
            .sortedWith(compareBy<Goal> { program.goalOrder.indexOf(it.id).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE }
                .thenByDescending { resolve(program, it).priority }
                .thenBy { resolve(program, it).deadline ?: Long.MAX_VALUE }
                .thenBy { it.id })

    fun resolve(program: GoalProgram, goal: Goal): ResolvedGoal {
        require(goal.programId == program.id)
        val inheritedPriority = goal.inheritProgramPriority && program.defaultPriority != null
        val inheritedDeadline = goal.inheritProgramDeadline
        return ResolvedGoal(
            goal,
            if (inheritedPriority) program.defaultPriority!! else goal.priority,
            if (inheritedDeadline) program.defaultDeadline else goal.deadline,
            inheritedPriority,
            inheritedDeadline,
        )
    }

    fun attach(program: GoalProgram, goal: Goal, now: Long, inheritPriority: Boolean = true, inheritDeadline: Boolean = true): Goal =
        goal.copy(
            programId = program.id,
            inheritProgramPriority = inheritPriority,
            inheritProgramDeadline = inheritDeadline,
            modified = now,
        )

    fun changeDefaults(
        program: GoalProgram,
        goals: List<Goal>,
        now: Long,
        priority: Double? = program.defaultPriority,
        deadline: Long? = program.defaultDeadline,
        applyPriorityToAll: Boolean = false,
        applyDeadlineToAll: Boolean = false,
    ): Pair<GoalProgram, List<Goal>> {
        require(priority == null || priority.isFinite() && priority in 0.5..1.5)
        val changed = program.copy(defaultPriority = priority, defaultDeadline = deadline, modified = now)
        val children = goals.map { goal ->
            if (goal.programId != program.id) goal else goal.copy(
                inheritProgramPriority = if (applyPriorityToAll) priority != null else goal.inheritProgramPriority,
                inheritProgramDeadline = if (applyDeadlineToAll) true else goal.inheritProgramDeadline,
                modified = if (applyPriorityToAll || applyDeadlineToAll) now else goal.modified,
            )
        }
        return changed to children
    }

    fun bulkEdit(
        goals: List<Goal>,
        selectedIds: Set<String>,
        now: Long,
        priority: Double? = null,
        deadline: Long? = null,
        editPriority: Boolean = false,
        editDeadline: Boolean = false,
    ): List<Goal> {
        require(selectedIds.isNotEmpty())
        require(!editPriority || priority != null && priority.isFinite() && priority in 0.5..1.5)
        return goals.map { goal ->
            if (goal.id !in selectedIds) goal else goal.copy(
                priority = if (editPriority) priority!! else goal.priority,
                deadline = if (editDeadline) deadline else goal.deadline,
                inheritProgramPriority = if (editPriority) false else goal.inheritProgramPriority,
                inheritProgramDeadline = if (editDeadline) false else goal.inheritProgramDeadline,
                modified = now,
            )
        }
    }

    fun progress(program: GoalProgram, goals: List<Goal>): GoalProgramProgress {
        val children = goals.filter { it.programId == program.id }
        val complete = children.count { it.status == GoalStatus.COMPLETE }
        return GoalProgramProgress(
            children.size,
            children.count { it.status in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN) },
            complete,
            children.size.takeIf { it > 0 }?.let { complete.toDouble() / it },
        )
    }
}
