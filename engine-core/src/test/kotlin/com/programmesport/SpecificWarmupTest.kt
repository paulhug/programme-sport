package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class SpecificWarmupTest {
    private val pack = ContentPack.load()
    private val plan: Plan = pack.templates.first { it.id == "foundation" }
    private val first: Step = plan.steps.first { it.block == Block.MAIN }

    private fun session() =
        SessionReducer.start("s", plan, 1000)
            .copy(
                current = first.id,
                stage = Stage.WORK,
                done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet(),
            )

    private fun request(s: Session, target: Step = first, id: String = "new"): PlanEdit {
        val main =
            first.copy(
                id = id,
                reps = 6,
                rir = 4,
                hard = false,
                dependsOn = SpecificWarmup.remainingPrerequisites(s, target),
            )
        val warm = SpecificWarmup.create(pack, main, main.load, "$id-warm", pack.equipment)
        return PlanEdit(
            PlanEditKind.REPLACE,
            target.id,
            main.copy(dependsOn = main.dependsOn + warm.id),
            preparation = warm,
        )
    }

    private fun apply(s: Session, edit: PlanEdit, id: String = "edit") =
        SessionReducer.apply(
            s,
            Action(id, s.id, ActionKind.EDIT_PLAN, 2000, 2000, "boot", edit = edit),
        )

    @Test
    fun PreparationComesFirstAndRestSurvivesWithNoWorkCredit() {
        val original = session().copy(stage = Stage.REST, timer = Timer(1000, 1000, "boot", 90))
        val e = request(original)
        val result = apply(original, e)
        assertEquals(e.preparation!!.id, result.current)
        assertEquals(original.timer, result.timer)
        assertEquals(Stage.REST, result.stage)
        assertTrue(result.actual.isEmpty())
        assertEquals(
            original.plan.steps,
            result.plan.steps.filter { it.id !in setOf("new", "new-warm") },
        )
        assertEquals(
            result,
            Codec.json.decodeFromString<Session>(Codec.json.encodeToString(result)),
        )
        assertTrue(LiveSessionEditing.validUndo(result))
        val reverted =
            SessionReducer.apply(
                result,
                Action("undo", "s", ActionKind.UNDO_PLAN_EDIT, 3000, 3000, "boot"),
            )
        assertEquals(original.plan, reverted.plan)
        assertEquals(original.timer, reverted.timer)
        val warmActual =
            SetResult(
                "r",
                "new-warm",
                first.exercise,
                Block.WARMUP,
                1,
                3000,
                first.load,
                reps = 4,
                rir = 4,
                techniqueOk = true,
            )
        val activity =
            SessionReducer.activity(
                result.copy(actual = listOf(warmActual), finished = 4000),
                "UTC",
            )
        assertTrue(ExerciseProgress.exposures(listOf(activity), first.exercise, 5000).isEmpty())
    }

    @Test
    fun ReplacingAgainRetiresOnlyUnperformedPreparationAndPreservesActual() {
        val once = apply(session(), request(session()))
        val work = once.plan.steps.first { it.id == "new" }
        val twice = apply(once, request(once, work, "third"), "edit2")
        assertEquals("third-warm", twice.current)
        assertTrue(twice.retired.containsAll(listOf(first.id, "new", "new-warm")))
        assertFalse("new-warm" in twice.plan.steps.first { it.id == "third" }.dependsOn)
        val removed = apply(twice, PlanEdit(PlanEditKind.REMOVE, "third"), "remove")
        assertTrue(removed.retired.containsAll(listOf("third", "third-warm")))
    }

    @Test
    fun CompletedPreparationKeepsItsResultButDoesNotBreakTheNextPlan() {
        val once = apply(session(), request(session()))
        val result =
            SetResult("r", "new-warm", first.exercise, Block.WARMUP, 1, 2100, first.load, reps = 4)
        val completed =
            once.copy(done = once.done + "new-warm", current = "new", actual = listOf(result))
        val twice =
            apply(
                completed,
                request(completed, completed.plan.steps.first { it.id == "new" }, "third"),
                "edit2",
            )
        assertEquals(listOf(result), twice.actual)
        assertFalse("new-warm" in twice.retired)
        val activity = SessionReducer.activity(twice.copy(finished = 4000), "UTC")
        val repeated = PrescriptionPlanning(pack, 5000).repeat(twice, activity)
        assertFalse(repeated.steps.any { it.id == "new-warm" })
        val reset =
            SessionReducer.apply(
                twice,
                Action("reset", "s", ActionKind.RESET_SESSION, 5000, 5000, "boot"),
            )
        assertFalse(reset.plan.steps.any { it.id == "new-warm" })
        assertTrue(SpecificWarmup.validLinks(reset.plan.steps))
        assertTrue(Validator(pack).errors(repeated, pack.equipment).isEmpty())
    }

    @Test
    fun InvalidLinksOrMovingWorkAheadOfItsPreparationAreRejected() {
        val once = apply(session(), request(session()))
        val order = once.plan.steps.map { it.id }.toMutableList()
        val a = order.indexOf("new")
        val b = order.indexOf("new-warm")
        order[a] = "new-warm"
        order[b] = "new"
        assertThrows(IllegalArgumentException::class.java) {
            apply(once, PlanEdit(PlanEditKind.REORDER, order = order), "bad")
        }
        assertFalse(
            SpecificWarmup.validLinks(
                once.plan.steps.map {
                    if (it.id == "new-warm") it.copy(prepares = first.id) else it
                }
            )
        )
        assertFalse(
            SpecificWarmup.validLinks(
                once.plan.steps.map { if (it.id == "new-warm") it.copy(block = Block.MAIN) else it }
            )
        )
    }

    @Test
    fun ExactMachineWarmupNeedsItsOwnChosenLoadWithinRangeAndBelowWork() {
        val ex = pack.exercises.first { it.id == "lat_pulldown" }
        val equipment =
            pack.equipment
                .first { it.id in ex.equipment && it.kind == LoadKind.MACHINE }
                .copy(values = emptyList(), minKg = 10.0, maxKg = 70.0, confirmed = true)
        val main =
            first.copy(
                id = "machine-work",
                exercise = ex.id,
                load = Load(LoadKind.MACHINE, 52.5, equipment.id),
                reps = 6,
                rir = 4,
                hard = false,
            )
        val warm =
            SpecificWarmup.create(
                pack,
                main,
                main.load.copy(kg = 20.5),
                "warm",
                pack.equipment.filterNot { it.id == equipment.id } + equipment,
            )
        assertEquals(20.5, warm.load.kg!!, 0.0)
        assertThrows(IllegalArgumentException::class.java) {
            SpecificWarmup.create(pack, main, main.load.copy(kg = 55.0), "warm", listOf(equipment))
        }
        assertThrows(IllegalArgumentException::class.java) {
            SpecificWarmup.create(
                pack,
                main.copy(rir = 1, hard = true),
                main.load,
                "warm",
                listOf(equipment),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            SpecificWarmup.create(
                pack,
                main.copy(exercise = "snatch"),
                main.load,
                "warm",
                listOf(equipment),
            )
        }
    }
}
