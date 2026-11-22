package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class LiveEditChoicesTest {
    private val pack = ContentPack.load()
    private val base = pack.templates.single { it.id == "foundation" }
    private val warm = base.steps.first { it.block == Block.WARMUP }
    private val work = base.steps.single { it.exercise == "wall_pushup" }.copy(rest = 90, dependsOn = setOf(warm.id))
    private val future = base.steps.single { it.exercise == "squat" }.copy(id = "SYNTHETIC-squat", sets = 4, reps = 20, rest = 120, dependsOn = setOf(warm.id))
    private val other = base.steps.single { it.exercise == "bridge" }.copy(id = "SYNTHETIC-bridge", sets = 4, reps = 20, rest = 120, dependsOn = setOf(warm.id))
    private val cool = base.steps.last { it.block == Block.COOLDOWN }
    private val clock = BenchmarkClock(1_800_000_000_000, 1000, "SYNTHETIC-editor-boot")
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings())
    private fun source(): Session {
        val plan = base.copy(steps = listOf(warm, work, future, other, cool))
        val s = SessionReducer.start("SYNTHETIC-editor", plan, clock.wall, clock).copy(current = work.id, stage = Stage.WORK, done = setOf(warm.id))
        val actual = SetResult("SYNTHETIC-fact", work.id, work.exercise, work.block, 1, clock.wall, work.load, reps = 5, rpe = 8.0)
        return SessionReducer.apply(s, Action("SYNTHETIC-record", s.id, ActionKind.VALIDATE, clock.wall, clock.mono, clock.boot, actual))
    }
    private fun replacement(s: Session, target: Step, id: String) = PlanEdit(PlanEditKind.REPLACE, target.id,
        target.copy(id = id, sets = target.sets - s.actual.count { it.step == target.id },
            dependsOn = SpecificWarmup.remainingPrerequisites(s, target), adjustment = null, suggestion = null))

    @Test fun partialReplacementKeepsItsHistoricFactButNeverOffersItsRetiredTargetAgain() {
        val source = source()
        val edit = replacement(source, work, "SYNTHETIC-current-rest")
        val projected = LiveEditChoices.project(pack, input, source, edit, clock)
        assertEquals(source.actual, projected.actual); assertEquals(source.timer, projected.timer)
        assertEquals(work, projected.plan.steps.single { it.id == work.id })
        assertTrue(work.id in projected.retired)
        assertEquals(1, projected.plan.steps.single { it.id == edit.step!!.id }.sets)
        val options = LiveEditChoices.options(projected, clock)
        assertFalse(options.replace.any { it.id == work.id }); assertFalse(options.remove.any { it.id == work.id })
        assertTrue(options.replace.any { it.id == edit.step!!.id }); assertTrue(options.remove.any { it.id == edit.step!!.id })
        assertEquals(source.actual.single().id, projected.actual.single().id)
        assertNull(projected.finished)
    }

    @Test fun multiEditBudgetLeavesOnlyItsActualFutureReplacementsAsEditorTargets() {
        val source = source()
        val proposal = LiveBudgetAdaptation.propose(pack, input, source, 12, LiveBudgetBasis.REMAINING, clock)
        assertEquals(2, proposal.edits.size)
        val review = LiveBudgetAdaptation.review(pack, input, source, proposal, 12, LiveBudgetBasis.REMAINING, clock, clock)
        val adapted = LiveBudgetAdaptation.replay(pack, input, review, clock, listOf("SYNTHETIC-budget-one", "SYNTHETIC-budget-two"))
        val options = LiveEditChoices.options(adapted, clock)
        assertTrue(options.replace.none { it.id in adapted.retired })
        assertTrue(options.remove.none { it.id in adapted.retired })
        assertTrue(options.replace.map { it.id }.containsAll(proposal.edits.map { it.step!!.id }))
        assertEquals(options.replace.size, options.replace.map { it.id }.distinct().size)
        assertEquals(source.actual, adapted.actual); assertEquals(source.timer, adapted.timer)
        assertEquals(source.plan.steps.size + 2, adapted.plan.steps.size)
    }

    @Test fun targetsAndArrowsRespectPrerequisitesWarmupCooldownAndAlreadyMeasuredPositions() {
        val source = source()
        val dependent = source.copy(plan = source.plan.copy(steps = source.plan.steps.map { if (it.id == other.id) it.copy(dependsOn = setOf(future.id)) else it }))
        val options = LiveEditChoices.options(dependent, clock)
        assertTrue(options.replace.none { it.id == future.id }); assertTrue(options.remove.none { it.id == future.id })
        assertTrue(options.replace.any { it.id == other.id })
        assertTrue(options.replace.none { it.block in setOf(Block.WARMUP, Block.COOLDOWN) })
        val order = dependent.plan.steps.map { it.id }
        assertNull(LiveEditChoices.move(dependent, order, future.id, 1, clock))
        assertNull(LiveEditChoices.move(dependent, order, work.id, 1, clock))
        assertNull(LiveEditChoices.move(dependent, order, other.id, 1, clock))
        assertNull(LiveEditChoices.move(dependent, order, warm.id, 1, clock))
        val legal = requireNotNull(LiveEditChoices.move(source, source.plan.steps.map { it.id }, future.id, 1, clock))
        val projected = LiveEditChoices.project(pack, input, source, legal, clock)
        assertEquals(legal.order, projected.plan.steps.map { it.id })
        assertEquals(source.actual, projected.actual); assertEquals(source.timer, projected.timer)
        assertEquals(source.current, projected.current)
        assertNull(LiveEditChoices.move(source, legal.order + "SYNTHETIC-duplicate", future.id, 1, clock))
        val closed = source.copy(finished = clock.wall, stage = Stage.COMPLETE)
        assertTrue(LiveEditChoices.options(closed, clock).kinds.isEmpty())
    }

    @Test fun specificPreparationCannotBeMovedAfterItsMainExerciseAndNoProbeIdentifierCollisionAdmitsAnIllegalEdit() {
        val source = source()
        val main = future.copy(reps = 6, sets = 2, rir = 4, hard = false)
        val preparation = SpecificWarmup.create(pack, main, main.load, "SYNTHETIC-specific", input.equipment)
        val linked = main.copy(dependsOn = main.dependsOn + preparation.id)
        val prepared = source.copy(plan = source.plan.copy(steps = listOf(warm, work, preparation, linked, other, cool)),
            actions = source.actions + setOf("editor-preview-1", "editor-preview-2"))
        val order = prepared.plan.steps.map { it.id }
        assertTrue(SpecificWarmup.validLinks(prepared.plan.steps))
        assertNull(LiveEditChoices.move(prepared, order, preparation.id, 1, clock))
        assertNull(LiveEditChoices.move(prepared, order, linked.id, -1, clock))
        val options = LiveEditChoices.options(prepared, clock)
        assertFalse(options.replace.any { it.id == preparation.id })
        assertFalse(options.remove.any { it.id == preparation.id })
        assertEquals(source.actual, prepared.actual)
        assertEquals(source.timer, prepared.timer)
    }

    @Test fun finalProjectionRejectsUnconfirmedOrChangedEquipmentInsteadOfInventingABodyweightConvention() {
        val source = source()
        val loaded = future.copy(id = "SYNTHETIC-loaded", exercise = "bench", reps = 6, sets = 1, rir = 4,
            tempo = "2 / 1 / 2", hard = false, perSide = false, load = Load(LoadKind.BAR_TOTAL, 40.0, "bar20", 20.0))
        val edit = PlanEdit(PlanEditKind.REPLACE, future.id, loaded.copy(dependsOn = SpecificWarmup.remainingPrerequisites(source, future)))
        assertThrows(IllegalArgumentException::class.java) { LiveEditChoices.project(pack, input, source, edit, clock) }
        val confirmed = input.copy(equipment = input.equipment.map { if (it.id == "bar20") it.copy(confirmed = true, values = listOf(40.0)) else it.copy(confirmed = true) })
        val good = LiveEditChoices.project(pack, confirmed, source.copy(plan = source.plan.copy(calibration = true)), edit, clock)
        assertEquals(loaded.load, good.plan.steps.single { it.id == loaded.id }.load)
        assertEquals(source.actual, good.actual)
        val changed = confirmed.copy(equipment = confirmed.equipment.map { if (it.id == "bar20") it.copy(tare = 25.0) else it })
        assertThrows(IllegalArgumentException::class.java) {
            LiveEditChoices.project(pack, changed, source.copy(plan = source.plan.copy(calibration = true)), edit, clock)
        }
        assertEquals(LoadKind.BAR_TOTAL, loaded.load.kind); assertEquals(20.0, loaded.load.tare!!, 0.0)
        assertEquals(source.plan, source().plan)
    }

    @Test fun anUncommittedReorderCanBeRevertedLocallyWithoutInventingANoopJournalAction() {
        val source = source()
        val initial = source.plan.steps.map { it.id }
        val changed = requireNotNull(LiveEditChoices.move(source, initial, future.id, 1, clock)).order
        assertNull(LiveEditChoices.move(source, changed, future.id, -1, clock))
        assertEquals(initial, LiveEditChoices.draftOrder(source, changed, future.id, -1, clock))
        assertNull(LiveEditChoices.draftOrder(source, initial, work.id, 1, clock))
        assertEquals(initial, source.plan.steps.map { it.id }); assertEquals(1, source.actual.size)
    }

}
