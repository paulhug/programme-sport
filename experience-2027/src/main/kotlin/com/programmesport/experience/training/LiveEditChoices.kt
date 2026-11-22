package com.programmesport.experience.training

import com.programmesport.*

/** Read-only admission by the existing reducer; a structural choice is never a prescribed dose. */
data class LiveEditOptions(val replace: List<Step>, val remove: List<Step>, val canAdd: Boolean, val canReorder: Boolean) {
    val kinds: Set<PlanEditKind> get() = buildSet {
        if (replace.isNotEmpty()) add(PlanEditKind.REPLACE)
        if (canAdd) add(PlanEditKind.ADD)
        if (remove.isNotEmpty()) add(PlanEditKind.REMOVE)
        if (canReorder) add(PlanEditKind.REORDER)
    }
    fun targets(kind: PlanEditKind): List<Step> = when (kind) {
        PlanEditKind.REPLACE -> replace
        PlanEditKind.REMOVE -> remove
        else -> emptyList()
    }
}

object LiveEditChoices {
    private fun unused(prefix: String, used: Set<String>): String {
        var n = 1
        while ("$prefix-$n" in used) n++
        return "$prefix-$n"
    }
    private fun action(source: Session, edit: PlanEdit, clock: BenchmarkClock) = Action(
        unused("editor-preview", source.actions), source.id, ActionKind.EDIT_PLAN, clock.wall, clock.mono, clock.boot, edit = edit)
    private fun structural(source: Session, edit: PlanEdit, clock: BenchmarkClock): Session? =
        runCatching { SessionReducer.apply(source, action(source, edit, clock)) }.getOrNull()

    fun options(source: Session, clock: BenchmarkClock): LiveEditOptions {
        val candidates = source.plan.steps.filter { it.id !in source.retired }
        val ids = source.plan.steps.map { it.id }.toSet()
        val replace = candidates.filter { target ->
            val remaining = target.sets - source.actual.count { it.step == target.id }
            remaining > 0 && structural(source, PlanEdit(PlanEditKind.REPLACE, target.id, target.copy(
                id = unused("editor-replacement", ids), sets = remaining,
                dependsOn = SpecificWarmup.remainingPrerequisites(source, target), adjustment = null,
                suggestion = null, prepares = null)), clock) != null
        }
        val remove = candidates.filter { structural(source, PlanEdit(PlanEditKind.REMOVE, it.id), clock) != null }
        // Borrow a real source dose only for structural admission, never as an added prescription.
        val canAdd = candidates.any { step -> structural(source, PlanEdit(PlanEditKind.ADD, step = step.copy(
            id = unused("editor-addition", ids), dependsOn = emptySet(), adjustment = null, suggestion = null,
            prepares = null)), clock) != null }
        val order = source.plan.steps.map { it.id }
        val canReorder = order.indices.toList().dropLast(1).any { move(source, order, order[it], 1, clock) != null }
        return LiveEditOptions(replace, remove, canAdd, canReorder)
    }

    /** Every offered arrow already satisfies fixed positions, block order and prerequisite links. */
    fun move(source: Session, order: List<String>, id: String, delta: Int, clock: BenchmarkClock): PlanEdit? {
        if (delta !in setOf(-1, 1) || order.size != source.plan.steps.size ||
            order.toSet() != source.plan.steps.map { it.id }.toSet()) return null
        val from = order.indexOf(id)
        val to = from + delta
        if (from < 0 || to !in order.indices) return null
        val changed = order.toMutableList().also { java.util.Collections.swap(it, from, to) }
        val edit = PlanEdit(PlanEditKind.REORDER, order = changed)
        return edit.takeIf { structural(source, it, clock) != null }
    }

    /** Returning an uncommitted ordering to its source is a draft reset, not a no-op journal edit. */
    fun draftOrder(source: Session, order: List<String>, id: String, delta: Int, clock: BenchmarkClock): List<String>? {
        move(source, order, id, delta, clock)?.let { return it.order }
        if (delta !in setOf(-1, 1)) return null
        val from = order.indexOf(id)
        val to = from + delta
        if (from < 0 || to !in order.indices) return null
        val restored = order.toMutableList().also { java.util.Collections.swap(it, from, to) }
        return restored.takeIf { it == source.plan.steps.map { step -> step.id } && order != it &&
            structural(source, PlanEdit(PlanEditKind.REORDER, order = order), clock) != null }
    }

    /** Full review uses actual equipment/protocol/safety, then the same canonical action as commit. */
    fun project(pack: Pack, input: Input, source: Session, edit: PlanEdit, clock: BenchmarkClock): Session {
        LiveSessionEditing.review(pack, input, source, edit, clock.wall)
        return SessionReducer.apply(source, action(source, edit, clock))
    }
}
