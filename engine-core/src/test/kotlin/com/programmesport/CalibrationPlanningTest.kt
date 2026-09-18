package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class CalibrationPlanningTest {
    private val pack = ContentPack.load()
    private val planner = CalibrationPlanning(pack)
    private val day = 86400000L
    private val now = 100 * day
    private val inventory =
        pack.equipment.map { it.copy(confirmed = true, values = listOf(20.0, 40.0, 60.0, 62.5)) }
    private val load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0)
    private val warm = load.copy(kg = 20.0)

    private fun plan() =
        planner.create("bench", "bench", load, warm, inventory, acknowledged = true)

    private fun activity(
        p: Plan = plan(),
        id: String = "reference",
        at: Long = now - day,
    ): Activity {
        val work = p.steps.single { it.block == Block.MAIN }
        return Activity(
            id,
            "strength",
            at,
            "UTC",
            context = "calibration",
            targets = p.steps,
            sources = listOf(Source(Origin.MANUAL, "fixture", at = at)),
            sets =
                (1..work.sets).map { n ->
                    SetResult(
                        "$id-$n",
                        work.id,
                        work.exercise,
                        work.block,
                        n,
                        at + n * 1000,
                        work.load,
                        reps = work.reps,
                        rir = 4,
                        techniqueOk = true,
                    )
                },
        )
    }

    private fun session(p: Plan, a: Activity) =
        SessionReducer.start(a.id, p, a.at)
            .copy(finished = a.at + 900000, actual = a.sets, stage = Stage.COMPLETE)

    private fun input(a: List<Activity>, s: List<Session> = emptyList()) =
        Input(a, emptyList(), emptyList(), inventory, Settings(), sessions = s)

    private fun engine(p: Pack = pack) =
        Engine(p, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))

    private fun refuses(block: () -> Unit) {
        try {
            block()
            fail("Expected invalid input to be rejected")
        } catch (_: IllegalArgumentException) {}
    }

    @Test
    fun everyDedicatedMovementHasACompleteSessionWithoutUsingHistoricalLoads() {
        assertEquals(22, planner.exerciseIds.size)
        for (id in planner.exerciseIds) {
            val e = pack.exercises.first { it.id == id }
            val item = inventory.firstOrNull {
                it.id in e.equipment && it.kind != LoadKind.BODYWEIGHT
            }
            val l =
                if (item == null) Load(LoadKind.BODYWEIGHT)
                else Load(item.kind, 20.0, item.id, item.tare)
            val p = planner.create(id, id, l, l, inventory, acknowledged = true)
            assertTrue(
                "$id: ${Validator(pack).errors(p, inventory)}",
                Validator(pack).errors(p, inventory).isEmpty(),
            )
            assertTrue(p.calibration)
            assertEquals(l, p.steps.single { it.block == Block.MAIN }.load)
            assertEquals(1, p.steps.count { it.block == Block.WARMUP && it.exercise == id })
        }
    }

    @Test
    fun unconfirmedDifficultyDoseAndUnavailableLoadsAreRejected() {
        refuses { planner.create("x", "bench", load, warm, inventory, acknowledged = false) }
        refuses {
            planner.create("x", "bench", load.copy(kg = 59.0), warm, inventory, acknowledged = true)
        }
        refuses { planner.create("x", "bench", warm, load, inventory, acknowledged = true) }
        refuses {
            planner.create(
                "x",
                "bench",
                load,
                warm.copy(tare = null),
                inventory,
                acknowledged = true,
            )
        }
        refuses {
            planner.create(
                "x",
                "bench",
                Load(LoadKind.BODYWEIGHT, equipment = "bench"),
                warm,
                inventory,
                acknowledged = true,
            )
        }
        refuses { planner.create("x", "squat", load, warm, inventory, acknowledged = true) }
        refuses {
            planner.create("x", "bench", load, warm, inventory, reps = 1, acknowledged = true)
        }
        refuses {
            planner.create("x", "bench", load, warm, inventory, rest = 0, acknowledged = true)
        }
        refuses { planner.create("x", "db_row", load, warm, inventory, acknowledged = true) }
    }

    @Test
    fun explicitFreshReferenceDoesNotRecoverAnOldRecordOrCountAnUnperformedSession() {
        val p = plan()
        val old = activity(at = now - 60 * day)
        val prepared =
            engine(pack.copy(templates = listOf(p))).recommend(input(listOf(old))).plans.single {
                it.id == p.id
            }
        assertEquals(load, prepared.steps.single { it.block == Block.MAIN }.load)
        assertTrue(prepared.steps.all { it.adjustment == null })
        assertFalse(
            CalibrationPlanning.review(p, old.copy(at = now, sets = emptyList()), now).usable
        )
        assertEquals(1, input(listOf(old)).activities.size)
    }

    @Test
    fun incompleteUnknownOrAdverseActualsNeverValidateAReference() {
        val p = plan()
        val a = activity(p)
        val variants =
            listOf(
                a.copy(sets = a.sets.take(1)),
                a.copy(sets = a.sets.map { it.copy(rir = null) }),
                a.copy(sets = a.sets.map { it.copy(techniqueOk = null) }),
                a.copy(sets = a.sets.map { it.copy(techniqueOk = false) }),
                a.copy(sets = a.sets.map { it.copy(reps = 5) }),
                a.copy(sets = a.sets.map { it.copy(rir = 2) }),
                a.copy(sets = a.sets.map { it.copy(realRest = 120) }),
                a.copy(sets = a.sets.map { it.copy(load = warm) }),
                a.copy(sets = a.sets.map { it.copy(perSide = true) }),
                a.copy(context = "light"),
                a.copy(context = "pain"),
                a.copy(context = "illness"),
            )
        for (v in variants) {
            val review = CalibrationPlanning.review(p, v, now)
            assertFalse(v.toString(), review.usable)
            assertTrue(review.items.single().issues.isNotEmpty())
            assertTrue(PrescriptionPlanning(pack, now).repeat(session(p, v), v).calibration)
        }
    }

    @Test
    fun fullReferenceSeedsAnOrdinarySessionAtTheSameDoseOnly() {
        val p = plan()
        val a = activity(p)
        val s = session(p, a)
        assertTrue(CalibrationPlanning.review(p, a, now).usable)
        val repeated =
            engine().recommend(input(listOf(a), listOf(s))).plans.single {
                it.id == "repeat-${s.id}"
            }
        assertFalse(repeated.calibration)
        assertEquals(load, repeated.steps.single { it.block == Block.MAIN }.load)
        assertTrue(s.plan.calibration)
        assertTrue(a.sets.all { it.rir == 4 })
        val started = SessionReducer.start("next", repeated, now)
        assertTrue(started.actual.isEmpty())
    }

    @Test
    fun twoLaterUsualSuccessesAreStillNeededForTheNextCharge() {
        val p = plan()
        val a = activity(p, at = now - 5 * day)
        val normal = PrescriptionPlanning(pack, now).repeat(session(p, a), a)
        val b = activity(normal, "usual1", now - 3 * day).copy(context = "normal")
        val c = activity(normal, "usual2", now - day).copy(context = "normal")
        fun charge(history: List<Activity>) =
            PrescriptionPlanning(pack, now)
                .prepare(normal, input(history))
                .plan
                .steps
                .single { it.block == Block.MAIN }
                .load
                .kg
        assertEquals(60.0, charge(listOf(a, b))!!, 0.0)
        assertEquals(62.5, charge(listOf(a, b, c))!!, 0.0)
    }

    @Test
    fun historicalAndFutureRecordsDoNotBecomeCurrentReferences() {
        val p = plan()
        for (at in listOf(now - 28 * day, now - 60 * day, now + day)) assertFalse(
            CalibrationPlanning.review(p, activity(p, at = at), now).usable
        )
        assertTrue(CalibrationPlanning.review(p, activity(p, at = now - 27 * day), now).usable)
    }

    @Test
    fun warmupOnlyAndDuplicatedSeriesNeverValidateTheWork() {
        val p = plan()
        val a = activity(p)
        assertFalse(
            CalibrationPlanning.review(
                    p,
                    a.copy(sets = a.sets.map { it.copy(block = Block.WARMUP) }),
                    now,
                )
                .usable
        )
        assertFalse(
            CalibrationPlanning.review(p, a.copy(sets = a.sets.map { it.copy(ordinal = 1) }), now)
                .usable
        )
        val warmup =
            a.sets.map {
                it.copy(
                    id = "warm-${it.id}",
                    step = "reference-warmup",
                    block = Block.WARMUP,
                    load = warm,
                )
            }
        assertTrue(CalibrationPlanning.review(p, a.copy(sets = warmup + a.sets), now).usable)
    }

    @Test
    fun correctedMissingMarginRevokesTheReferenceWithoutRewritingTheOriginalPlan() {
        val p = plan()
        val original = activity(p)
        val corrected = original.copy(sets = original.sets.map { it.copy(rir = null) })
        val s = session(p, original)
        assertFalse(PrescriptionPlanning(pack, now).repeat(s, original).calibration)
        assertTrue(PrescriptionPlanning(pack, now).repeat(s, corrected).calibration)
        val serialized = Codec.json.decodeFromString<Activity>(Codec.json.encodeToString(corrected))
        assertFalse(CalibrationPlanning.review(p, serialized, now).usable)
        assertTrue(s.plan.calibration)
        assertTrue(original.sets.all { it.rir == 4 })
    }

    @Test
    fun anOldReferenceStillNeedsAProgressiveReturnBeforeNormalDose() {
        val p = plan()
        val a = activity(p, at = now - 10 * day)
        val repeated =
            engine().recommend(input(listOf(a), listOf(session(p, a)))).plans.single {
                it.id == "repeat-${a.id}"
            }
        assertFalse(repeated.calibration)
        val work = repeated.steps.single { it.block == Block.MAIN }
        assertEquals("return", work.adjustment!!.kind)
        assertEquals(4, work.reps)
        assertEquals(load, work.load)
    }
}
