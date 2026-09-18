package com.programmesport

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class BenchmarkTest {
    private val pack = ContentPack.load()
    private val now = 1800000000000L

    private fun protocol(id: String = "pushup_120") = pack.tests.first { it.id == id }

    private fun clock(ms: Long = 0) = BenchmarkClock(now + ms, 10000 + ms, "boot")

    private fun raw(p: TestProtocol = protocol(), id: String = "test") =
        BenchmarkRun(
            id,
            p,
            BenchmarkConditions("Profondeur 90°, mêmes appuis", null, 3),
            now,
            BenchmarkPlanning.warmup(p, 3),
            "reference",
            warmupClock = clock(),
        )

    private fun warmup(r: BenchmarkRun = raw()): BenchmarkRun {
        var result = r
        r.warmup.forEachIndexed { index, step ->
            result =
                BenchmarkReducer.apply(
                    result,
                    BenchmarkAction(
                        "warm-$index",
                        r.id,
                        BenchmarkActionKind.WARMUP_DONE,
                        clock((index + 1) * 65000L),
                        BenchmarkWarmupFact(
                            step.id,
                            now + (index + 1) * 65000L,
                            step.reps,
                            step.seconds,
                            true,
                        ),
                    ),
                )
        }
        return result
    }

    private fun running(r: BenchmarkRun = warmup()) =
        BenchmarkReducer.apply(
            r,
            BenchmarkAction("begin", r.id, BenchmarkActionKind.BEGIN, clock(540000)),
        )

    private fun review(r: BenchmarkRun = running(), t: Long = 660000) =
        BenchmarkReducer.apply(
            r,
            BenchmarkAction("stop", r.id, BenchmarkActionKind.STOP, clock(t)),
        )

    private fun save(r: BenchmarkRun = review(), value: Double = 25.0, reps60: Int? = 15) =
        BenchmarkReducer.apply(
            r,
            BenchmarkAction(
                "save",
                r.id,
                BenchmarkActionKind.SAVE,
                clock(670000),
                value = value,
                seconds = 120.0,
                reps60 = reps60,
                respected = true,
            ),
        )

    private fun input(): Input {
        val step =
            Step(
                "p",
                "pushup",
                Block.MAIN,
                2,
                reps = 6,
                rest = 90,
                rir = 4,
                instruction = "Facile",
                purpose = "Repères",
            )
        val a =
            Activity(
                "reference",
                "strength",
                now - 3L * 86400000,
                "UTC",
                sources = emptyList(),
                sets =
                    (1..2).map { n ->
                        SetResult(
                            "r$n",
                            step.id,
                            step.exercise,
                            Block.MAIN,
                            n,
                            now - 3L * 86400000,
                            step.load,
                            reps = 6,
                            rir = 4,
                            techniqueOk = true,
                        )
                    },
                targets = listOf(step),
                planned = mapOf("pushup" to 2),
            )
        return Input(
            listOf(a),
            emptyList(),
            emptyList(),
            pack.equipment.map { it.copy(confirmed = true) },
            Settings(),
        )
    }

    @Test
    fun sixProfilesHaveKnownExercisesAndNoOfficialAudioIsSimulated() {
        val protocols = pack.tests.filter { it.guided != null && !it.guided!!.mode.isRun }
        assertEquals(6, protocols.size)
        assertTrue(
            protocols.all { p ->
                pack.exercises.any { it.id == p.guided!!.exercise } && !p.audioRequired
            }
        )
        assertEquals(120, protocol().guided!!.capSeconds)
        assertEquals(120, protocol("plank_120").guided!!.capSeconds)
        assertTrue(protocols.all { BenchmarkReducer.valid(raw(it)) })
    }

    @Test
    fun readinessUsesOnlyRecentCompleteSameMovementReferencesAndRestrictsPreparation() {
        val planner = BenchmarkPlanning(pack, now)
        val input = input()
        assertEquals(3, planner.suggestedDose(protocol(), input))
        assertTrue(planner.errors(protocol(), input, emptyList()).isEmpty())
        assertNull(planner.reference(protocol("pullup_max"), input))
        assertNull(
            planner.reference(
                protocol(),
                input.copy(activities = input.activities.map { it.copy(at = now - 8L * 86400000) }),
            )
        )
        assertNull(
            planner.reference(
                protocol(),
                input.copy(
                    activities =
                        input.activities.map {
                            it.copy(sets = it.sets.map { s -> s.copy(rir = null) })
                        }
                ),
            )
        )
        assertThrows(IllegalArgumentException::class.java) {
            planner.create(
                "x",
                protocol(),
                raw().conditions.copy(warmupDose = 4),
                input,
                emptyList(),
                clock(),
            )
        }
    }

    @Test
    fun painWarmupRestrictionDeadlineAndRecentTestBlockMaxima() {
        val planner = BenchmarkPlanning(pack, now)
        val i = input()
        val pain = Pain("pain", "coude", "gauche", 2, now, "Au repos", emptySet())
        assertTrue(
            planner.errors(protocol(), i.copy(pain = listOf(pain)), emptyList()).any {
                "Douleur" in it
            }
        )
        assertTrue(
            planner
                .errors(
                    protocol(),
                    i.copy(pain = listOf(pain.copy(zone = "dos", rules = setOf("no_overhead")))),
                    emptyList(),
                )
                .any { "Restriction" in it }
        )
        assertTrue(planner.errors(protocol(), i.copy(live = true), emptyList()).isNotEmpty())
        val old = save().copy(effortClock = clock(-86400000))
        assertTrue(planner.errors(protocol(), i, listOf(old)).any { "récent" in it })
        assertTrue(planner.errors(protocol("pushup_max"), i, listOf(old)).any { "réexaminé" in it })
    }

    @Test
    fun continuousClockSurvivesSerializationAndWallChangesButNeverInventsRebootDuration() {
        val r = running()
        val restored = Codec.json.decodeFromString<BenchmarkRun>(Codec.json.encodeToString(r))
        assertEquals(r, restored)
        assertEquals(
            120000L,
            BenchmarkReducer.elapsed(restored.effortClock!!, clock(660000).copy(wall = 1)),
        )
        assertNull(
            BenchmarkReducer.elapsed(restored.effortClock!!, clock(660000).copy(boot = "other"))
        )
        assertEquals(BenchmarkStage.RUNNING, r.stage) // no timer tick mutates the run
        assertNull(r.result)
        val stopped =
            BenchmarkReducer.apply(
                r,
                BenchmarkAction(
                    "stop",
                    r.id,
                    BenchmarkActionKind.STOP,
                    clock(660000).copy(boot = "other"),
                ),
            )
        assertEquals("free", save(stopped).result!!.context)
    }

    @Test
    fun confirmedTimedScoreIsOneActivityAndWarmupNeverBecomesWork() {
        val run = save()
        assertEquals("standardized", run.result!!.context)
        assertEquals(15, run.result!!.reps60)
        val a = BenchmarkReducer.activity(run, "UTC")
        assertEquals(1, a.sets.count { it.block == Block.MAIN })
        assertEquals(25, a.sets.single { it.block == Block.MAIN }.reps)
        assertEquals(5, a.sets.count { it.block == Block.WARMUP })
        assertEquals("test", a.context)
        assertNull(Analytics.e1rm(a.sets.last()))
    }

    @Test
    fun zeroIsARealScoreButUnknownAndInvalidSplitsAreRejected() {
        assertEquals(0.0, save(value = 0.0, reps60 = 0).result!!.value, 0.0)
        assertEquals(
            0,
            BenchmarkReducer.activity(save(value = 0.0, reps60 = 0), "UTC").sets.count {
                it.block == Block.MAIN
            },
        )
        assertThrows(IllegalArgumentException::class.java) { save(value = 4.5) }
        assertThrows(IllegalArgumentException::class.java) { save(value = 10.0, reps60 = 15) }
        assertThrows(IllegalArgumentException::class.java) {
            BenchmarkReducer.apply(
                review(),
                BenchmarkAction("x", "test", BenchmarkActionKind.SAVE, clock(700000)),
            )
        }
    }

    @Test
    fun MissingSplitChangedWarmupEarlyStopAndInterruptionRemainFree() {
        assertEquals("free", save(reps60 = null).result!!.context)
        assertEquals("free", save(review(t = 650000)).result!!.context)
        val r =
            review().let {
                it.copy(
                    warmupFacts =
                        it.warmupFacts.mapIndexed { n, f ->
                            if (n == 0) f.copy(seconds = 100) else f
                        }
                )
            }
        assertEquals("free", save(r).result!!.context)
        val interrupted =
            BenchmarkReducer.apply(
                running(),
                BenchmarkAction(
                    "pain",
                    "test",
                    BenchmarkActionKind.INTERRUPT,
                    clock(660000),
                    note = "Douleur",
                ),
            )
        assertEquals("free", save(interrupted).result!!.context)
        val quick = running(warmup()).copy(warmupElapsedMs = 10000)
        assertEquals("free", save(review(quick)).result!!.context)
    }

    @Test
    fun HoldCapPreservesRawValueButDoesNotCreateAStandardRecordAboveCap() {
        val r = review(running(warmup(raw(protocol("plank_120")))))
        fun result(v: Double) =
            BenchmarkReducer.apply(
                r,
                BenchmarkAction(
                    "save",
                    r.id,
                    BenchmarkActionKind.SAVE,
                    clock(680000),
                    value = v,
                    respected = true,
                ),
            )
        assertEquals("standardized", result(120.0).result!!.context)
        assertEquals(125.0, result(125.0).result!!.value, 0.0)
        assertEquals("free", result(125.0).result!!.context)
    }

    @Test
    fun DuplicateActionIsIdempotentAndPreparationOnlyBuildsNoStrength() {
        val first = raw()
        val a =
            BenchmarkAction(
                "one",
                first.id,
                BenchmarkActionKind.WARMUP_DONE,
                clock(240000),
                BenchmarkWarmupFact("walk", now + 240000, seconds = 240, easy = true),
            )
        val once = BenchmarkReducer.apply(first, a)
        assertEquals(once, BenchmarkReducer.apply(once, a))
        val undo = BenchmarkAction("undo", first.id, BenchmarkActionKind.UNDO_WARMUP, clock(250000))
        val undone = BenchmarkReducer.apply(once, undo)
        assertTrue(undone.warmupFacts.isEmpty())
        assertEquals(BenchmarkStage.WARMUP, undone.stage)
        assertEquals(undone, BenchmarkReducer.apply(undone, undo))
        assertEquals(1, once.warmupFacts.size)
        val discarded =
            BenchmarkReducer.apply(
                undone,
                BenchmarkAction(
                    "discard-undo",
                    first.id,
                    BenchmarkActionKind.DISCARD,
                    clock(260000),
                ),
            )
        assertTrue(BenchmarkReducer.activity(discarded, "UTC").sets.isEmpty())
        val ready = warmup()
        assertEquals(BenchmarkStage.READY, ready.stage)
        assertEquals(ready.warmupFacts.dropLast(1), BenchmarkReducer.apply(ready, undo).warmupFacts)
        assertThrows(IllegalArgumentException::class.java) {
            BenchmarkReducer.apply(running(), undo)
        }
        val stopped =
            BenchmarkReducer.apply(
                once,
                BenchmarkAction("end", first.id, BenchmarkActionKind.DISCARD, clock(300000)),
            )
        val contribution =
            Engine(pack, java.time.Clock.systemUTC())
                .contribution(BenchmarkReducer.activity(stopped, "UTC"))
        assertTrue(contribution.stimulus.isEmpty())
        assertNull(stopped.result)
    }

    @Test
    fun ComparisonRequiresVersionConditionsWeightAndThreeRecentStandardTests() {
        val r = save().result!!
        val points =
            (0..2).map { n ->
                r.copy(
                    id = "r$n",
                    attempt = "r$n",
                    at = now - (2 - n) * 30L * 86400000,
                    value = 10.0 + n * 5,
                    reps60 = 5 + n,
                    conditions =
                        r.conditions!!.copy(
                            bodyWeight =
                                WeightContext(
                                    70.0,
                                    now - (2 - n) * 30L * 86400000,
                                    false,
                                    "mesurée",
                                )
                        ),
                )
            }
        val compared = BenchmarkReview.compare(points, "r2", now)
        assertEquals(15.0, compared.median!!, 0.0)
        assertEquals(10.0, compared.delta!!, 0.0)
        assertNull(
            BenchmarkReview.compare(
                    points.mapIndexed { n, t -> if (n == 0) t.copy(version = "other") else t },
                    "r2",
                    now,
                )
                .median
        )
        assertNull(
            BenchmarkReview.compare(
                    points.mapIndexed { n, t ->
                        if (n == 0)
                            t.copy(
                                conditions = t.conditions!!.copy(description = "autre profondeur")
                            )
                        else t
                    },
                    "r2",
                    now,
                )
                .median
        )
        assertNull(BenchmarkReview.compare(points, "r2", now + 200L * 86400000).median)
        assertEquals(20.0, compared.best!!.value, 0.0)
        assertNull(
            BenchmarkReview.compare(
                    points.map { it.copy(conditions = it.conditions!!.copy(bodyWeight = null)) },
                    "r2",
                    now,
                )
                .median
        )
    }

    @Test
    fun MalformedRunAndNonFiniteScoresAreRejectedWithoutLosingLegacyScores() {
        assertFalse(BenchmarkReducer.valid(raw().copy(warmup = emptyList())))
        assertFalse(BenchmarkReducer.valid(raw().copy(stage = BenchmarkStage.RUNNING)))
        assertFalse(BenchmarkReducer.validResult(save().result!!.copy(value = Double.NaN)))
        val valid = save()
        assertFalse(BenchmarkReducer.valid(valid.copy(result = valid.result!!.copy(value = 1e12))))
        assertFalse(
            BenchmarkReducer.valid(valid.copy(interrupted = true))
        ) // standard score cannot conceal an interruption
        assertTrue(
            BenchmarkReducer.validResult(
                TestResult("old", "pushup_submax", 10.0, now, false, false)
            )
        )
    }

    @Test
    fun PreviousStrengthPayloadWithoutCourseOrSoundFieldsRetainsItsScoreAndSilence() {
        val current = save()
        val newFields =
            setOf(
                "course",
                "sound",
                "distanceM",
                "heartRate",
                "lowerIsBetter",
                "paceLow",
                "paceHigh",
            )
        fun legacy(node: JsonElement): JsonElement =
            when (node) {
                is JsonObject ->
                    JsonObject(node.filterKeys { it !in newFields }.mapValues { legacy(it.value) })
                is JsonArray -> JsonArray(node.map { legacy(it) })
                else -> node
            }
        val old = legacy(Codec.json.encodeToJsonElement(current))
        val recovered = Codec.json.decodeFromString<BenchmarkRun>(old.toString())
        assertEquals(current, recovered)
        assertTrue(BenchmarkReducer.valid(recovered))
        assertFalse(recovered.conditions.sound)
        assertNull(recovered.conditions.course)
    }
}
