package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class LiveSessionEditingTest {
    private val pack: Pack = ContentPack.load()
    private val plan: Plan = pack.templates.first { it.id == "foundation" }
    private val first: Step = plan.steps.first { it.block == Block.MAIN }
    private val next: Step = plan.steps.first { it.exercise == "squat" }

    private fun session() =
        SessionReducer.start("s", plan, 1000)
            .copy(
                current = first.id,
                stage = Stage.WORK,
                done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet(),
            )

    private fun result() =
        SetResult(
            "actual",
            first.id,
            first.exercise,
            first.block,
            1,
            2000,
            first.load,
            reps = 4,
            rir = 4,
            techniqueOk = true,
        )

    private fun replacement() =
        next.copy(id = "new-squat", sets = 1, dependsOn = first.dependsOn, rir = 4)

    private fun edit(s: Session, e: PlanEdit, id: String = "edit") =
        SessionReducer.apply(
            s,
            Action(id, s.id, ActionKind.EDIT_PLAN, 3000, 3000, "boot", edit = e),
        )

    private fun undo(s: Session) =
        SessionReducer.apply(s, Action("undo", s.id, ActionKind.UNDO_PLAN_EDIT, 4000, 4000, "boot"))

    private fun rejected(block: () -> Unit) {
        try {
            block()
            fail("Must reject")
        } catch (_: IllegalArgumentException) {}
    }

    @Test
    fun replacementAfterFirstSetPreservesActualOriginalDoseAndRestThenReplaysExactly() {
        val original =
            session()
                .copy(
                    actual = listOf(result()),
                    stage = Stage.REST,
                    timer = Timer(2000, 2000, "boot", 90),
                )
        val e = PlanEdit(PlanEditKind.REPLACE, first.id, replacement())
        val changed = edit(original, e)
        assertEquals(original.actual, changed.actual)
        assertEquals(first, changed.plan.steps.first { it.id == first.id })
        assertEquals(setOf(first.id), changed.retired)
        assertTrue(first.id in changed.skipped)
        assertEquals("new-squat", changed.current)
        assertEquals(Stage.REST, changed.stage)
        assertEquals(original.timer, changed.timer)
        val restored = Codec.json.decodeFromString<Session>(Codec.json.encodeToString(changed))
        assertEquals(changed, restored)
        assertEquals(changed, edit(changed, e))
        val ready =
            SessionReducer.apply(
                restored,
                Action("ready", "s", ActionKind.READY, 91000, 91000, "boot"),
            )
        assertEquals("new-squat", ready.current)
        assertEquals(original.actual, ready.actual)
        assertNull(ready.planUndo)
        val activity = SessionReducer.activity(ready.copy(finished = 92000), "UTC")
        assertEquals(original.actual, activity.sets)
        assertFalse(
            PrescriptionPlanning(pack, 93000).repeat(ready, activity).steps.any {
                it.id == first.id
            }
        )
        assertTrue(activity.targets.any { it == first })
    }

    @Test
    fun latestAdaptationUndoRestoresTimerOrderAndActualWithoutErasingAudit() {
        val original =
            session()
                .copy(
                    actual = listOf(result()),
                    stage = Stage.PAUSED,
                    previous = Stage.REST,
                    timer = Timer(2000, 2000, "boot", 90, 73),
                )
        val changed = edit(original, PlanEdit(PlanEditKind.REPLACE, first.id, replacement()))
        assertTrue(LiveSessionEditing.canUndo(changed))
        assertTrue(LiveSessionEditing.validUndo(changed))
        val restored = undo(changed)
        assertEquals(
            original.copy(actions = restored.actions, corrections = restored.corrections, timelineActions = restored.timelineActions, timing = restored.timing),
            restored,
        )
        assertEquals(listOf(ActionKind.EDIT_PLAN,ActionKind.UNDO_PLAN_EDIT),restored.timelineActions.map { it.kind })
        assertEquals(listOf(3000L,4000L),restored.timelineActions.map { it.at })
        assertEquals(original.plan,restored.initialPlan)
        assertEquals(2, restored.corrections.size)
        val advanced =
            SessionReducer.apply(
                changed,
                Action("resume", "s", ActionKind.RESUME, 4000, 4000, "boot"),
            )
        rejected { undo(advanced) }
    }

    @Test
    fun reorderChangesOnlyFutureOrderAndRespectsCompletedPositionsBlocksAndDependencies() {
        val s = session()
        val ids = s.plan.steps.map { it.id }.toMutableList()
        val i = ids.indexOf(first.id)
        val j = ids.indexOf(next.id)
        ids[i] = next.id
        ids[j] = first.id
        val changed = edit(s, PlanEdit(PlanEditKind.REORDER, order = ids))
        assertEquals(next.id, changed.current)
        assertEquals(Stage.TRANSITION, changed.stage)
        assertEquals(s.plan.steps.toSet(), changed.plan.steps.toSet())
        assertEquals(s.actual, changed.actual)
        rejected {
            edit(s.copy(actual = listOf(result())), PlanEdit(PlanEditKind.REORDER, order = ids))
        }
        rejected { edit(s, PlanEdit(PlanEditKind.REORDER, order = ids.reversed())) }
        rejected { edit(s, PlanEdit(PlanEditKind.REORDER, order = ids.drop(1))) }
        val prerequisite =
            s.copy(
                plan =
                    s.plan.copy(
                        steps =
                            s.plan.steps.map {
                                if (it.id == next.id) it.copy(dependsOn = setOf(first.id)) else it
                            }
                    )
            )
        rejected { edit(prerequisite, PlanEdit(PlanEditKind.REORDER, order = ids)) }
        rejected { edit(prerequisite, PlanEdit(PlanEditKind.REPLACE, first.id, replacement())) }
    }

    @Test
    fun removeKeepsPartialWorkAndAdditionDoesNotFabricateStimulusOrRestoreRetiredStepsOnReset() {
        val s = session().copy(actual = listOf(result()))
        val removed = edit(s, PlanEdit(PlanEditKind.REMOVE, first.id))
        assertEquals(s.actual, removed.actual)
        val added = edit(removed, PlanEdit(PlanEditKind.ADD, step = replacement()), "add")
        assertEquals(s.actual, added.actual)
        assertTrue(
            added.plan.steps.indexOfFirst { it.id == "new-squat" } <
                added.plan.steps.indexOfFirst { it.block == Block.COOLDOWN }
        )
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(5000), ZoneOffset.UTC))
        val a = SessionReducer.activity(s.copy(finished = 5000), "UTC")
        val b = SessionReducer.activity(added.copy(finished = 5000), "UTC")
        assertEquals(engine.contribution(a), engine.contribution(b))
        val sameExercise =
            edit(s, PlanEdit(PlanEditKind.ADD, step = first.copy(id = "extra-work", sets = 5)))
        assertEquals(
            engine.contribution(a),
            engine.contribution(SessionReducer.activity(sameExercise.copy(finished = 5000), "UTC")),
        )
        val reset =
            SessionReducer.apply(
                added,
                Action("reset", "s", ActionKind.RESET_SESSION, 6000, 6000, "boot"),
            )
        assertFalse(reset.plan.steps.any { it.id == first.id })
        assertTrue(reset.plan.steps.any { it.id == "new-squat" })
        assertTrue(reset.actual.isEmpty())
        rejected { edit(added, PlanEdit(PlanEditKind.ADD, step = replacement()), "duplicate") }
        rejected { edit(s.copy(finished = 5000), PlanEdit(PlanEditKind.ADD, step = replacement())) }
    }

    @Test
    fun reviewRejectsUnconfirmedLoadRestrictionsAndMissingRunningPace() {
        val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings())
        val s = session()
        assertTrue(
            LiveSessionEditing.review(
                    pack,
                    input,
                    s,
                    PlanEdit(PlanEditKind.REPLACE, first.id, replacement()),
                    3000,
                )
                .isNotEmpty()
        )
        val loaded =
            replacement()
                .copy(exercise = "bench", load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0))
        rejected {
            LiveSessionEditing.review(
                pack,
                input,
                s,
                PlanEdit(PlanEditKind.ADD, step = loaded),
                3000,
            )
        }
        val restricted =
            input.copy(
                pain =
                    listOf(
                        Pain(
                            "pain",
                            "lower",
                            "both",
                            4,
                            1000,
                            "test",
                            setOf("zone"),
                            redFlag = true,
                        )
                    )
            )
        rejected {
            LiveSessionEditing.review(
                pack,
                restricted,
                s,
                PlanEdit(PlanEditKind.ADD, step = replacement()),
                3000,
            )
        }
        rejected {
            LiveSessionEditing.review(
                pack,
                input,
                s,
                PlanEdit(
                    PlanEditKind.ADD,
                    step =
                        replacement()
                            .copy(exercise = "run", reps = null, seconds = 60, paceLow = null),
                ),
                3000,
            )
        }
        rejected { edit(s, PlanEdit(PlanEditKind.REMOVE, s.plan.steps.first().id)) }
    }

    @Test
    fun demandingRunningCannotBypassSpacingWhenTheEasyPaceIsUnknownOrFaster() {
        val e = pack.exercises.first { it.id == "run" }
        assertTrue(LiveSessionEditing.demanding(e, null, 300, null))
        assertTrue(LiveSessionEditing.demanding(e, null, 300, 420))
        assertFalse(LiveSessionEditing.demanding(e, null, 450, 420))
        val input =
            Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(easyPace = 420))
        val run =
            replacement()
                .copy(
                    exercise = "run",
                    reps = null,
                    seconds = 60,
                    paceLow = 300,
                    paceHigh = 300,
                    hard = false,
                )
        rejected {
            LiveSessionEditing.review(
                pack,
                input,
                session(),
                PlanEdit(PlanEditKind.ADD, step = run),
                3000,
            )
        }
    }

    @Test
    fun malformedUndoCannotRewriteTheTargetOfARecordedSetFromABackup() {
        val s = session().copy(actual = listOf(result()))
        val changed = edit(s, PlanEdit(PlanEditKind.REPLACE, first.id, replacement()))
        val forged =
            changed.copy(
                planUndo =
                    changed.planUndo!!.copy(
                        plan =
                            plan.copy(
                                steps =
                                    plan.steps.map {
                                        if (it.id == first.id) it.copy(exercise = "squat") else it
                                    }
                            )
                    )
            )
        assertFalse(LiveSessionEditing.validUndo(forged))
        val entry =
            Entry("event", "s", "session", 1000, 3000, "UTC", Codec.json.encodeToString(forged))
        assertFalse(Journal.validate(listOf(entry)).isEmpty())
        rejected { undo(forged) }
        for (reference in listOf(mapOf(first.exercise to 0), mapOf("missing-exercise" to 1))) {
            val malformed = changed.copy(plannedReference = reference)
            val malformedEntry = entry.copy(payload = Codec.json.encodeToString(malformed))
            assertFalse(Journal.validate(listOf(malformedEntry)).isEmpty())
            val malformedUndo =
                changed.copy(planUndo = changed.planUndo!!.copy(plannedReference = reference))
            assertFalse(LiveSessionEditing.validUndo(malformedUndo))
            rejected { undo(malformedUndo) }
        }
    }
}
