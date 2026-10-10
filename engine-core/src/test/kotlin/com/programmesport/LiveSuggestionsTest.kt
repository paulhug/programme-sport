package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class LiveSuggestionsTest {
    private val day = 86400000L
    private val now = 100 * day
    private val pack: Pack = ContentPack.load()
    private val plan: Plan = pack.templates.first { it.id == "foundation" }
    private val first: Step = plan.steps.first { it.block == Block.MAIN }
    private val input =
        Input(
            emptyList(),
            emptyList(),
            emptyList(),
            pack.equipment.map { if (it.id == "bench") it.copy(confirmed = true) else it },
            Settings(),
        )
    private val planner = LiveSuggestions(pack, now)

    private fun session() =
        SessionReducer.start("live", plan, now - 10000)
            .copy(
                current = first.id,
                stage = Stage.WORK,
                done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet(),
            )

    private fun result(step: Step = first, ordinal: Int = 1, at: Long = now - 1000) =
        SetResult(
            "result-$ordinal",
            step.id,
            step.exercise,
            step.block,
            ordinal,
            at,
            step.load,
            reps = step.reps,
            seconds = step.seconds,
            distanceM = step.distanceM,
            rir = step.rir ?: 4,
            rpe = 4.0,
            techniqueOk = true,
            perSide = step.perSide,
        )

    private fun history(step: Step, days: Int = 4, id: String = "reference") =
        Activity(
            id,
            "strength",
            now - days * day,
            "UTC",
            sources = listOf(Source(Origin.MANUAL, "test", at = now - days * day)),
            targets = listOf(step),
            sets = (1..step.sets).map { result(step, it, now - days * day + it * 1000) },
        )

    private fun propose(
        s: Session = session(),
        e: String = "incline_pushup",
        i: Input = input,
        kind: PlanEditKind = PlanEditKind.REPLACE,
    ) = planner.propose(i, s, kind, e, first.id)

    private fun step(proposal: LiveSuggestion, e: String, s: Session = session()): Step {
        val v = requireNotNull(proposal.values) { proposal.toString() }
        return Step(
            "chosen",
            e,
            Block.MAIN,
            v.sets,
            v.reps,
            v.seconds,
            v.distanceM,
            requireNotNull(v.load),
            v.rest,
            v.tempo,
            v.rir,
            paceLow = v.paceLow,
            paceHigh = v.paceHigh,
            instruction = "Test",
            purpose = "Test",
            dependsOn = first.dependsOn,
            hard =
                LiveSessionEditing.demanding(
                    pack.exercises.first { it.id == e },
                    v.rir,
                    v.paceLow,
                    input.settings.easyPace,
                ),
            suggestion = proposal.trace,
        )
    }

    @Test
    fun sameMovementKeepsOnlyRemainingWorkAndIsDeterministic() {
        val s = session().copy(actual = listOf(result()))
        val p = propose(s, first.exercise)
        assertEquals(1, p.values!!.sets)
        assertEquals(first.reps, p.values!!.reps)
        assertEquals(first.rest, p.values!!.rest)
        assertEquals("current-plan", p.trace!!.basis)
        assertEquals(p, propose(s, first.exercise))
        assertEquals(listOf(result()), s.actual)
    }

    @Test
    fun protocolIsExplicitAndDoesNotDuplicateAlreadyPlannedVolume() {
        val p = propose()
        assertEquals(2, p.values!!.sets)
        assertEquals(6, p.values!!.reps)
        assertEquals(4, p.values!!.rir)
        assertTrue(p.values!!.rest >= first.rest)
        assertEquals("calibration-protocol", p.trace!!.basis)
        assertNull(propose(e = "squat", kind = PlanEditKind.ADD).values)
        val partial = session().copy(actual = listOf(result()))
        assertEquals(1, propose(partial).values!!.sets)
    }

    @Test
    fun addingTwiceDoesNotProposeTheSameDoseAgain() {
        val p = propose(kind = PlanEditKind.ADD)
        val candidate = step(p, "incline_pushup").copy(dependsOn = emptySet())
        val s =
            SessionReducer.apply(
                session(),
                Action(
                    "edit",
                    "live",
                    ActionKind.EDIT_PLAN,
                    now,
                    1,
                    "boot",
                    edit = PlanEdit(PlanEditKind.ADD, step = candidate),
                ),
            )
        assertNull(propose(s, kind = PlanEditKind.ADD).values)
        assertTrue(s.actual.isEmpty())
    }

    @Test
    fun recentCompleteHistorySuppliesOnlyThisExercisesConfirmedLoad() {
        val bench =
            first.copy(
                id = "bench",
                exercise = "bench",
                sets = 3,
                reps = 10,
                rir = 4,
                load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0),
            )
        val inventory =
            pack.equipment.map {
                if (it.id == "bar20") it.copy(confirmed = true, values = listOf(60.0))
                else it.copy(confirmed = true)
            }
        val i = input.copy(equipment = inventory, activities = listOf(history(bench)))
        val p = propose(e = "bench", i = i)
        assertEquals("recorded-reference", p.trace!!.basis)
        assertEquals(bench.load, p.values!!.load)
        assertEquals(2, p.values!!.sets)
        assertEquals(10, p.values!!.reps)
        val other = propose(e = "db_bench", i = i)
        assertNull(other.values!!.load)
        assertTrue(other.missing.isNotEmpty())
        assertEquals("calibration-protocol", other.trace!!.basis)
    }

    @Test
    fun unknownLatestMarginStaleHistoryAndMissingEquipmentCannotSupplyACharge() {
        val bench =
            first.copy(
                id = "bench",
                exercise = "bench",
                reps = 10,
                rir = 4,
                load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0),
            )
        val good = history(bench)
        val bad =
            history(bench, 2, "bad").let { it.copy(sets = it.sets.map { r -> r.copy(rir = null) }) }
        for (activities in listOf(listOf(good, bad), listOf(history(bench, 29)))) {
            val p = propose(e = "bench", i = input.copy(activities = activities))
            assertEquals("calibration-protocol", p.trace!!.basis)
            assertNull(p.values!!.load)
        }
        val p = propose(e = "bench", i = input.copy(activities = listOf(good)))
        assertNull(p.values!!.load)
        assertTrue(p.missing.isNotEmpty())
    }

    @Test
    fun recoveryDoseIsAppliedAndCannotBeIncreasedByLiveBlockChoice() {
        val reference =
            first.copy(id = "reference", exercise = "incline_pushup", reps = 10, rir = 4)
        val i = input.copy(activities = listOf(history(reference, 10)))
        val s = session().copy(plan = plan.copy(calibration = false))
        val p = propose(s, i = i)
        assertEquals(7, p.values!!.reps)
        val candidate = step(p, reference.exercise)
        LiveSessionEditing.review(
            pack,
            i,
            s,
            PlanEdit(PlanEditKind.REPLACE, first.id, candidate),
            now,
        )
        for (block in listOf(Block.MAIN, Block.CORE)) {
            try {
                LiveSessionEditing.review(
                    pack,
                    i,
                    s,
                    PlanEdit(
                        PlanEditKind.ADD,
                        step = candidate.copy(reps = 10, block = block, dependsOn = emptySet()),
                    ),
                    now,
                )
                fail("Must retain the return dose")
            } catch (_: IllegalArgumentException) {}
        }
    }

    @Test
    fun painOrDifficultActualWorkStopsSuggestions() {
        val restricted =
            input.copy(
                pain =
                    listOf(
                        Pain(
                            "p",
                            "all",
                            "both",
                            5,
                            now - 1000,
                            "test",
                            emptySet(),
                            redFlag = true,
                        )
                    )
            )
        assertNull(propose(i = restricted).values)
        assertNull(propose(session().copy(actual = listOf(result().copy(rir = 0)))).values)
        assertNull(
            propose(session().copy(actual = listOf(result().copy(techniqueOk = false)))).values
        )
    }

    @Test
    fun runningUsesDeclaredPaceAndUnsupportedMovementsRemainUnspecified() {
        val p = propose(e = "run")
        assertNotNull(p.values)
        assertNull(p.values!!.paceLow)
        assertTrue(p.missing.any { "allure" in it })
        val declared = propose(e = "run", i = input.copy(settings = Settings(easyPace = 390)))
        assertEquals(390, declared.values!!.paceLow)
        assertEquals(390, declared.values!!.paceHigh)
        val unsupported =
            pack.exercises.first { e ->
                e.id !in CalibrationPlanning(pack).exerciseIds &&
                    pack.templates.none {
                        it.calibration &&
                            it.steps.any { t ->
                                t.exercise == e.id &&
                                    t.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY)
                            }
                    }
            }
        assertNull(propose(e = unsupported.id).values)
    }

    @Test
    fun proposalTraceKeepsOriginalOfferWhenAcceptedValuesChangeAndSurvivesJournalRestore() {
        val p = propose()
        val accepted = step(p, "incline_pushup").copy(reps = 8)
        LiveSessionEditing.review(
            pack,
            input,
            session(),
            PlanEdit(PlanEditKind.REPLACE, first.id, accepted),
            now,
        )
        val changed =
            SessionReducer.apply(
                session(),
                Action(
                    "edit",
                    "live",
                    ActionKind.EDIT_PLAN,
                    now,
                    1,
                    "boot",
                    edit = PlanEdit(PlanEditKind.REPLACE, first.id, accepted),
                ),
            )
        val restored = Codec.json.decodeFromString<Session>(Codec.json.encodeToString(changed))
        assertEquals(changed, restored)
        val chosen = restored.plan.steps.first { it.id == accepted.id }
        assertEquals(8, chosen.reps)
        assertEquals(6, chosen.suggestion!!.proposed.reps)
        val entry =
            Entry("event", "live", "session", now, now, "UTC", Codec.json.encodeToString(restored))
        assertTrue(Journal.validate(listOf(entry)).isEmpty())
        val forged =
            restored.copy(
                plan =
                    restored.plan.copy(
                        steps =
                            restored.plan.steps.map {
                                if (it.id == chosen.id)
                                    it.copy(suggestion = it.suggestion!!.copy(exercise = "squat"))
                                else it
                            }
                    )
            )
        assertFalse(
            Journal.validate(listOf(entry.copy(payload = Codec.json.encodeToString(forged))))
                .isEmpty()
        )
        assertTrue(restored.actual.isEmpty())
    }

    @Test
    fun tempoAcceptsExistingConventionsAndRejectsIncompleteOrInvalidNumericPhases() {
        assertEquals(listOf("2", "1", "2"), TempoInput.parts("2/1/2"))
        assertEquals(listOf("3", "0", "X", "1"), TempoInput.parts("3-0-X-1"))
        for (text in listOf("2/1/2", "3-0-X-1", "0,5 / 0 / 1", "contrôlé")) assertTrue(
            text,
            TempoInput.valid(text),
        )
        for (text in listOf("3101", "3100", "0111", "2 / / 1", "-2 / 1 / 2", "2/1", "0/0/0", "2/1/NaN")) assertFalse(
            text,
            TempoInput.valid(text),
        )
        assertTrue(TempoInput.example("lat_pulldown").contains("tirer"))
    }
}
