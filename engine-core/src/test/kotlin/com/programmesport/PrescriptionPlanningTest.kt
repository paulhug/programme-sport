package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class PrescriptionPlanningTest {
    private val day = 86400000L
    private val now = 100 * day
    private val pack = ContentPack.load()
    private val load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0)
    private val work =
        Step(
            "work",
            "bench",
            Block.MAIN,
            2,
            reps = 10,
            load = load,
            rest = 90,
            tempo = "2/0/1",
            rir = 3,
            instruction = "Test",
            purpose = "Test",
        )
    private val plan =
        pack.templates.first().let { p ->
            p.copy(
                id = "bench-plan",
                name = "Force test",
                calibration = false,
                steps = p.steps.filter { it.block != Block.MAIN } + work,
            )
        }
    private val inventory =
        pack.equipment.map { e ->
            if (e.id == "bar20") e.copy(confirmed = true, values = listOf(57.5, 60.0, 62.5, 65.0))
            else e.copy(confirmed = true)
        }

    private fun input(history: List<Activity>, sessions: List<Session> = emptyList()) =
        Input(history, emptyList(), emptyList(), inventory, Settings(), sessions = sessions)

    private fun activity(
        id: String,
        at: Long,
        target: Step = work,
        reps: Int? = target.reps,
        context: String = "normal",
    ): Activity =
        Activity(
            id,
            "strength",
            at,
            "UTC",
            sources = listOf(Source(Origin.MANUAL, "test", at = at)),
            targets = listOf(target),
            context = context,
            sets =
                (1..target.sets).map { n ->
                    SetResult(
                        "$id-$n",
                        target.id,
                        target.exercise,
                        target.block,
                        n,
                        at + n * 1000,
                        target.load,
                        reps = reps,
                        seconds = target.seconds,
                        distanceM = target.distanceM,
                        rir = if (target.reps != null) 3 else null,
                        rpe = 4.0,
                        techniqueOk = true,
                        perSide = target.perSide,
                    )
                },
        )

    private fun prepare(history: List<Activity>, p: Plan = plan, at: Long = now) =
        PrescriptionPlanning(pack, at).prepare(p, input(history))

    private fun main(prepared: PrescriptionPlanning.Prepared) =
        prepared.plan.steps.first { it.id == "work" }

    @Test
    fun shortBreakDoesNotCreateASpecialModeAndFutureEventsCannotEndABreak() {
        for (days in 0..6) assertNull(
            main(prepare(listOf(activity("a", now - days * day)))).adjustment
        )
        val future = activity("future", now + day)
        val prepared = prepare(listOf(activity("a", now - 10 * day), future))
        assertEquals(70, main(prepared).adjustment!!.percent)
    }

    @Test
    fun sevenThirteenFourteenAndTwentySevenDaysUseThreeMeasuredExposures() {
        for (gap in listOf(7, 13, 14, 27)) {
            val history = mutableListOf(activity("anchor", now - gap * day))
            for (phase in 1..3) {
                val at = now + (phase - 1) * 2 * day
                val p = prepare(history, at = at)
                assertTrue(p.errors.toString(), p.errors.isEmpty())
                val target = main(p)
                assertEquals(phase, target.adjustment!!.phase)
                assertEquals(6 + phase, target.reps)
                assertEquals(load, target.load)
                assertEquals(2, target.sets)
                assertEquals(90, target.rest)
                assertEquals("anchor", target.adjustment!!.episode)
                assertEquals(p, prepare(history.reversed(), at = at))
                history += activity("return-$phase", at, target, context = "return")
            }
            val full = main(prepare(history, at = now + 6 * day))
            assertEquals(10, full.reps)
            assertEquals("restore", full.adjustment!!.kind)
            history += activity("restored", now + 6 * day, full)
            assertNull(main(prepare(history, at = now + 7 * day)).adjustment)
        }
    }

    @Test
    fun viewingDecliningOrWarmingUpDoesNotAdvanceRecovery() {
        val old = activity("anchor", now - 10 * day)
        val initial = prepare(listOf(old))
        val target = main(initial)
        val warm =
            activity("warm", now - day).let { a ->
                a.copy(sets = a.sets.map { it.copy(block = Block.WARMUP) })
            }
        assertEquals(target.adjustment, main(prepare(listOf(old, warm))).adjustment)
        assertEquals(initial, prepare(listOf(old)))
        val e =
            Engine(
                pack.copy(templates = listOf(plan)),
                Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC),
            )
        assertTrue(e.recommend(input(listOf(old)).copy(declined = true)).plans.isEmpty())
    }

    @Test
    fun partialUnknownMarginPainLightAndDegradedTechniqueCannotAdvanceAStage() {
        val old = activity("anchor", now - 10 * day)
        val target = main(prepare(listOf(old)))
        val first = activity("first", now, target, context = "return")
        val variants =
            listOf(
                first.copy(sets = first.sets.take(1)),
                first.copy(sets = first.sets.map { it.copy(rir = null) }),
                first.copy(sets = first.sets.map { it.copy(techniqueOk = false) }),
                first.copy(sets = first.sets.map { it.copy(realRest = 180) }),
                first.copy(context = "light"),
                first.copy(context = "pain"),
                first.copy(context = "illness"),
            )
        for (a in variants) assertEquals(
            1,
            main(prepare(listOf(old, a), at = now + 2 * day)).adjustment!!.phase,
        )
    }

    @Test
    fun correctedEarlierStageReplaysWithoutInventingLaterSuccesses() {
        val old = activity("anchor", now - 10 * day)
        val first = activity("first", now, main(prepare(listOf(old))), context = "return")
        val second =
            activity(
                "second",
                now + 2 * day,
                main(prepare(listOf(old, first), at = now + 2 * day)),
                context = "return",
            )
        val corrected = first.copy(sets = first.sets.map { it.copy(rir = null) })
        assertEquals(
            1,
            main(prepare(listOf(old, corrected, second), at = now + 4 * day)).adjustment!!.phase,
        )
    }

    @Test
    fun swimmingAndAnotherExerciseDoNotEraseTheSpecificInterruption() {
        val old = activity("anchor", now - 12 * day)
        val other = activity("squat", now - day, work.copy(exercise = "squat"))
        val swim =
            Activity(
                "swim",
                "swim",
                now - day,
                "UTC",
                duration = 3600,
                sources = listOf(Source(Origin.MANUAL, "test", at = now - day)),
            )
        assertEquals(70, main(prepare(listOf(old, other, swim))).adjustment!!.percent)
    }

    @Test
    fun afterTwentyEightDaysOldRecordsCannotPrescribeACurrentLoadedSession() {
        for (gap in listOf(28, 60, 365)) {
            val old = activity("old", now - gap * day)
            assertTrue(prepare(listOf(old)).errors.any { it.contains("28 jours") })
            val fresh = activity("new-reference", now, context = "calibration")
            assertTrue(prepare(listOf(old, fresh), at = now + day).errors.isEmpty())
            assertNull(main(prepare(listOf(old, fresh), at = now + day)).adjustment)
        }
    }

    @Test
    fun anUnknownOldDoseRequiresCalibrationInsteadOfAnInventedPercentage() {
        val old =
            activity("old", now - 10 * day).let { a ->
                a.copy(sets = a.sets.map { it.copy(techniqueOk = null) })
            }
        assertTrue(prepare(listOf(old)).errors.isNotEmpty())
        val ordinary = prepare(listOf(old), plan.copy(id = "custom-user"))
        assertTrue(ordinary.errors.isNotEmpty())
        val calibration = prepare(listOf(old), plan.copy(id = "custom-user", calibration = true))
        assertTrue(calibration.errors.isEmpty())
        assertEquals(work.load, main(calibration).load)
    }

    @Test
    fun timedRecoveryUsesKnownDurationAndDeclaredEffortWithoutDefaultRpe() {
        val timed = work.copy(reps = null, seconds = 100, rir = null)
        val timedPlan = plan.copy(steps = plan.steps.map { if (it.id == "work") timed else it })
        val old = activity("old", now - 10 * day, timed)
        val target = main(prepare(listOf(old), timedPlan))
        assertEquals(70, target.seconds)
        val first = activity("first", now, target, context = "return")
        assertEquals(80, main(prepare(listOf(old, first), timedPlan, now + 2 * day)).seconds)
        val unknown = first.copy(sets = first.sets.map { it.copy(rpe = null) })
        assertEquals(70, main(prepare(listOf(old, unknown), timedPlan, now + 2 * day)).seconds)
        val harder = first.copy(sets = first.sets.map { it.copy(rpe = 7.0) })
        assertEquals(70, main(prepare(listOf(old, harder), timedPlan, now + 2 * day)).seconds)
    }

    @Test
    fun twoSuccessesApplyOneRealIncrementToANewPrescriptionOnly() {
        val history = listOf(activity("a", now - 4 * day), activity("b", now - day))
        val prepared = prepare(history)
        val target = main(prepared)
        assertEquals(62.5, target.load.kg!!, 0.0)
        assertEquals("increase", target.adjustment!!.kind)
        assertEquals(work.reps, target.reps)
        assertEquals(work.load, plan.steps.last().load)
        assertEquals(prepared, prepare(history.reversed()))
        assertEquals(60.0, main(prepare(history, plan.copy(id = "custom-user"))).load.kg!!, 0.0)
        val firstNew = activity("new", now, target)
        assertEquals(62.5, main(prepare(history + firstNew, at = now + day)).load.kg!!, 0.0)
    }

    @Test
    fun threeComparableDeclinesOutOfFourLowerOnlyOneConfirmedStep() {
        val history =
            (1..4).map { activity("a$it", now - (9 - it * 2) * day, reps = if (it == 2) 10 else 8) }
        val target = main(prepare(history))
        assertEquals(57.5, target.load.kg!!, 0.0)
        assertEquals("decrease", target.adjustment!!.kind)
        assertEquals(10, target.reps)
        assertEquals(90, target.rest)
        assertEquals(60.0, main(prepare(history.takeLast(2))).load.kg!!, 0.0)
    }

    @Test
    fun repeatCandidatesUseCurrentActivityFactsAndPreserveClosedAndLiveSessions() {
        val at = now - 2 * day
        val activity = activity("session", at).copy(targets = plan.steps)
        val session =
            SessionReducer.start("session", plan, at)
                .copy(
                    finished = at + 1000,
                    stage = Stage.COMPLETE,
                    actual = activity.sets,
                )
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val i = input(listOf(activity), listOf(session))
        val next = engine.recommend(i).plans.first { it.id == "repeat-session" }
        assertEquals("Suite · Force test", next.name)
        assertEquals(60.0, next.steps.last().load.kg!!, 0.0)
        assertEquals(plan, session.plan)
        assertFalse(
            engine.recommend(i.copy(activities = emptyList())).plans.any {
                it.id == "repeat-session"
            }
        )
        assertTrue(engine.recommend(i.copy(live = true)).plans.isEmpty())
    }

    @Test
    fun adjustmentAuditSurvivesSerializationAndRejectsInvalidBaselines() {
        val next = prepare(listOf(activity("old", now - 10 * day))).plan
        val session = SessionReducer.start("s", next, now).copy(finished = now + 1000)
        val a = SessionReducer.activity(session, "UTC")
        assertEquals("return", a.context)
        val decoded = Codec.json.decodeFromString<Session>(Codec.json.encodeToString(session))
        assertEquals(session, decoded)
        assertTrue(next.steps.all { AdjustmentValidation.valid(it) })
        val target = main(PrescriptionPlanning.Prepared(next, emptyList()))
        assertFalse(
            AdjustmentValidation.valid(
                target.copy(adjustment = target.adjustment!!.copy(percent = 300))
            )
        )
    }

    @Test
    fun missingTargetsDoNotTurnOldFactsIntoCurrentReferences() {
        val old = activity("old", now - 30 * day).copy(targets = emptyList())
        assertTrue(prepare(listOf(old)).errors.isNotEmpty())
    }

    @Test
    fun aNewInterruptionStartsFromTheLastConfirmedReducedDose() {
        val old = activity("old", now - 10 * day)
        val first = activity("first", now, main(prepare(listOf(old))), context = "return")
        val next = main(prepare(listOf(old, first), at = now + 8 * day))
        assertEquals("first", next.adjustment!!.episode)
        assertEquals(1, next.adjustment!!.phase)
        assertEquals(4, next.reps)
    }

    @Test
    fun restrictionsAndUnavailableIncrementsStillRejectTheAdaptedCandidate() {
        val history = listOf(activity("a", now - 4 * day), activity("b", now - day))
        val clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
        val e = Engine(pack.copy(templates = listOf(plan)), clock)
        val blocked =
            input(history)
                .copy(
                    equipment =
                        inventory.map { if (it.id == "bar20") it.copy(confirmed = false) else it }
                )
        assertTrue(e.recommend(blocked).plans.isEmpty())
        val active = input(history).copy(live = true)
        assertTrue(e.recommend(active).plans.isEmpty())
    }

    @Test
    fun mixedDosesDoNotSilentlyReduceTwoVariablesAtOnce() {
        val mixed = work.copy(seconds = 50)
        val old = activity("old", now - 10 * day, mixed)
        val p = plan.copy(steps = plan.steps.map { if (it.id == "work") mixed else it })
        assertTrue(prepare(listOf(old), p).errors.any { it.contains("dose mixte") })
    }
}
