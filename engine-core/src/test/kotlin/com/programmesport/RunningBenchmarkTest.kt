package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class RunningBenchmarkTest {
    private val pack = ContentPack.load()
    private val now = 1800000000000L

    private fun protocol(id: String = "cooper_720") = pack.tests.first { it.id == id }

    private fun clock(ms: Long = 0) = BenchmarkClock(now + ms, 10000 + ms, "boot")

    private fun course() = BenchmarkCourse("track", true, true, 360, 420, "sec", 0.0)

    private fun input() =
        Input(
            listOf(
                Activity(
                    "reference",
                    "run",
                    now - 3L * 86400000,
                    "UTC",
                    duration = 1800,
                    distanceM = 5000.0,
                    rpe = 4.0,
                    sources = emptyList(),
                )
            ),
            emptyList(),
            emptyList(),
            pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 420),
        )

    private fun raw(id: String = "cooper_720", c: BenchmarkCourse = course()): BenchmarkRun {
        val p = protocol(id)
        return BenchmarkRun(
            "attempt",
            p,
            BenchmarkConditions("Piste de 400 m", warmupDose = 1, course = c),
            now,
            RunningBenchmark.warmup(c),
            "reference",
            warmupClock = clock(),
        )
    }

    private fun running(r: BenchmarkRun = raw()): BenchmarkRun {
        var current = r
        r.warmup.forEachIndexed { n, s ->
            current =
                BenchmarkReducer.apply(
                    current,
                    BenchmarkAction(
                        "w$n",
                        r.id,
                        BenchmarkActionKind.WARMUP_DONE,
                        clock((n + 1) * 70000L),
                        BenchmarkWarmupFact(
                            s.id,
                            now + (n + 1) * 70000L,
                            s.reps,
                            s.seconds,
                            true,
                            s.distanceM,
                        ),
                    ),
                )
        }
        return BenchmarkReducer.apply(
            current,
            BenchmarkAction("begin", r.id, BenchmarkActionKind.BEGIN, clock(960000)),
        )
    }

    private fun review(r: BenchmarkRun = running(), seconds: Long = 720) =
        BenchmarkReducer.apply(
            r,
            BenchmarkAction("stop", r.id, BenchmarkActionKind.STOP, clock(960000 + seconds * 1000)),
        )

    private fun saved(
        r: BenchmarkRun = review(),
        value: Double = 2500.0,
        distance: Double? = null,
        seconds: Double? = 720.0,
    ) =
        BenchmarkReducer.apply(
            r,
            BenchmarkAction(
                "save",
                r.id,
                BenchmarkActionKind.SAVE,
                clock(5000000),
                value = value,
                seconds = seconds,
                respected = true,
                distanceM = distance,
                heartRate = 160,
            ),
        )

    @Test
    fun ReferencesRejectCyclingMissingEffortOldAndShortFiveKmHistory() {
        val i = input()
        assertEquals(360, RunningBenchmark.reference(protocol(), i, now)!!.pace)
        listOf(
                i.activities.single().copy(sport = "bike"),
                i.activities.single().copy(rpe = null),
                i.activities.single().copy(at = now - 29L * 86400000),
                i.activities.single().copy(carriedKg = 5.0),
                i.activities.single().copy(context = "test"),
            )
            .forEach { a ->
                assertNull(
                    RunningBenchmark.reference(protocol(), i.copy(activities = listOf(a)), now)
                )
            }
        assertNull(
            RunningBenchmark.reference(
                protocol("run_5k"),
                i.copy(activities = i.activities.map { it.copy(distanceM = 4900.0) }),
                now,
            )
        )
        assertNotNull(RunningBenchmark.reference(protocol("run_5k"), i, now))
    }

    @Test
    fun PreparationUsesCurrentPacesAndDoesNotAllowInventedFasterTargets() {
        val planner = BenchmarkPlanning(pack, now)
        val c = raw().conditions
        val r = planner.create("new", protocol(), c, input(), emptyList(), clock())
        assertTrue(BenchmarkReducer.valid(r))
        assertEquals("reference", r.reference)
        assertFalse(r.conditions.sound)
        assertEquals(450, r.warmup.first().paceLow)
        assertEquals(
            listOf(480, 424, 379),
            r.warmup.filter { it.id.startsWith("stride-") }.map { it.paceLow },
        )
        assertEquals(3, r.warmup.count { it.distanceM == 40.0 })
        assertThrows(IllegalArgumentException::class.java) {
            planner.create(
                "x",
                protocol(),
                c.copy(course = course().copy(targetPace = 300)),
                input(),
                emptyList(),
                clock(),
            )
        }
        assertTrue(
            planner.errors(protocol(), input().copy(settings = Settings()), emptyList()).any {
                "allure facile" in it
            }
        )
    }

    @Test
    fun CooperRequiresTwelveMinutesAndPreservesRawDistanceAndCardiacData() {
        val r = saved()
        val t = r.result!!
        assertEquals("standardized", t.context)
        assertEquals(2500.0, t.distanceM!!, 0.0)
        assertEquals(720.0, t.seconds!!, 0.0)
        assertEquals(160, t.heartRate)
        assertFalse(t.lowerIsBetter)
        assertEquals("free", saved(review(seconds = 700), seconds = 700.0).result!!.context)
        val activity = BenchmarkReducer.activity(r, "UTC")
        assertEquals(1, activity.sets.count { it.block == Block.MAIN })
        assertEquals(13, activity.sets.count { it.block == Block.WARMUP })
        assertEquals("run", activity.sport)
        assertEquals(r.effortClock!!.wall, activity.at)
        assertEquals(720L, activity.duration)
        assertEquals(2500.0, activity.distanceM!!, 0.0)
    }

    @Test
    fun FiveKmNeedsActualDistanceAndInterruptionNeverBecomesARecord() {
        val r = review(running(raw("run_5k")), 1800)
        val complete = saved(r, 1800.0, 5000.0, null)
        assertEquals("standardized", complete.result!!.context)
        assertTrue(complete.result!!.lowerIsBetter)
        assertEquals("free", saved(r, 1800.0, null, null).result!!.context)
        assertEquals("free", saved(r, 1800.0, 4900.0, null).result!!.context)
        val interrupted =
            BenchmarkReducer.apply(
                running(raw("run_5k")),
                BenchmarkAction(
                    "pain",
                    "attempt",
                    BenchmarkActionKind.INTERRUPT,
                    clock(1200000),
                    note = "Douleur",
                ),
            )
        assertEquals("free", saved(interrupted, 240.0, 1000.0, null).result!!.context)
        val rebooted =
            BenchmarkReducer.apply(
                running(),
                BenchmarkAction(
                    "reboot-stop",
                    "attempt",
                    BenchmarkActionKind.STOP,
                    BenchmarkClock(now + 2000000, 500, "reboot"),
                ),
            )
        assertEquals("free", saved(rebooted).result!!.context)
    }

    @Test
    fun CourseMeasurementSurfaceAndPreparationDeviationsAreExplicit() {
        listOf(
                course().copy(measured = false),
                course().copy(flat = false),
                course().copy(surface = "treadmill"),
            )
            .forEach { c ->
                assertEquals("free", saved(review(running(raw(c = c)))).result!!.context)
            }
        val quick = running().copy(warmupElapsedMs = 600000)
        assertEquals("free", saved(review(quick)).result!!.context)
        val modified =
            running().let {
                it.copy(
                    warmupFacts =
                        it.warmupFacts.mapIndexed { n, f ->
                            if (n == 0) f.copy(seconds = 200) else f
                        }
                )
            }
        assertEquals("free", saved(review(modified)).result!!.context)
    }

    @Test
    fun InvalidNumbersAndForgedScoresCannotEnterTheJournal() {
        for (v in listOf(Double.NaN, Double.POSITIVE_INFINITY, -1.0, 20001.0)) {
            assertThrows(IllegalArgumentException::class.java) { saved(value = v) }
        }
        val r = saved()
        assertFalse(BenchmarkReducer.valid(r.copy(result = r.result!!.copy(lowerIsBetter = true))))
        assertFalse(BenchmarkReducer.valid(r.copy(result = r.result!!.copy(heartRate = 999))))
        val text = Codec.json.encodeToString(r)
        assertEquals(r, Codec.json.decodeFromString<BenchmarkRun>(text))
    }

    @Test
    fun BackupRejectsASecondSummaryThatDisagreesWithTheRawRunningScore() {
        val r = saved()
        val a = BenchmarkReducer.activity(r, "UTC")
        val rows =
            listOf(
                Entry(
                    "attempt-row",
                    r.id,
                    "benchmark",
                    now,
                    now,
                    "UTC",
                    Codec.json.encodeToString(r),
                ),
                Entry(
                    "score-row",
                    r.id,
                    "test",
                    now,
                    now,
                    "UTC",
                    Codec.json.encodeToString(r.result!!),
                ),
                Entry(
                    "activity-row",
                    r.id,
                    "activity",
                    now,
                    now,
                    "UTC",
                    Codec.json.encodeToString(a),
                ),
            )
        assertTrue(BenchmarkReducer.journalIssues(rows).isEmpty())
        assertNotNull(
            Journal.inspect(Codec.json.encodeToString(Backup(Versions.DB, now + 6000000, rows)))
        )
        val forged = rows.map {
            if (it.kind == "activity")
                it.copy(payload = Codec.json.encodeToString(a.copy(distanceM = 5000.0)))
            else it
        }
        assertTrue(BenchmarkReducer.journalIssues(forged).isNotEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            Journal.inspect(Codec.json.encodeToString(Backup(Versions.DB, now, forged)))
        }
    }

    @Test
    fun ZeroAndSubsecondRawScoresDoNotInventPositiveWork() {
        assertTrue(
            BenchmarkReducer.activity(saved(value = 0.0), "UTC").sets.all {
                it.block == Block.WARMUP
            }
        )
        val zero = saved(review(running(raw("run_5k"))), 0.0, 0.0, null)
        assertEquals(0.0, zero.result!!.value, 0.0)
        val a = BenchmarkReducer.activity(zero, "UTC")
        assertTrue(a.sets.all { it.block == Block.WARMUP })
        assertNull(a.duration)
        assertNull(a.distanceM)
        val sub = saved(review(running(raw("run_5k"))), .5, null, null)
        assertTrue(BenchmarkReducer.activity(sub, "UTC").sets.all { it.block == Block.WARMUP })
    }

    @Test
    fun FiveKmComparisonUsesMinimumAndKeepsRoutesAndSurfacesSeparate() {
        val t = saved(review(running(raw("run_5k")), 1800), 1800.0, 5000.0, null).result!!
        val points =
            listOf(1800.0, 1700.0, 1750.0).mapIndexed { n, v ->
                t.copy(
                    id = "p$n",
                    attempt = "p$n",
                    value = v,
                    seconds = v,
                    at = now - (2 - n) * 50L * 86400000,
                    conditions = t.conditions!!.copy(course = course().copy(weather = "Météo $n")),
                )
            }
        val comparison = BenchmarkReview.compare(points, "p2", now)
        assertEquals(1700.0, comparison.best!!.value, 0.0)
        assertEquals(1750.0, comparison.median!!, 0.0)
        val treadmill = points.mapIndexed { n, p ->
            if (n == 0)
                p.copy(
                    conditions = p.conditions!!.copy(course = course().copy(surface = "treadmill"))
                )
            else p
        }
        assertNull(BenchmarkReview.compare(treadmill, "p2", now).median)
        val differentRoute = points.mapIndexed { n, p ->
            if (n == 0) p.copy(conditions = p.conditions!!.copy(description = "Autre piste")) else p
        }
        assertNull(BenchmarkReview.compare(differentRoute, "p2", now).median)
    }

    @Test
    fun RepeatSameFamilyAndActivePainPreserveRecovery() {
        val planner = BenchmarkPlanning(pack, now + 86400000)
        assertTrue(
            planner.errors(protocol("run_5k"), input(), listOf(saved())).any { "réexaminé" in it }
        )
        val pain = Pain("p", "genou", "gauche", 2, now, "Pendant la marche", emptySet())
        assertTrue(
            planner.errors(protocol(), input().copy(pain = listOf(pain)), emptyList()).any {
                "Douleur" in it
            }
        )
    }

    @Test
    fun CueMarkersDoNotReplayMissedSignalsOrInferDistance() {
        val p = protocol().guided!!
        assertEquals(60, BenchmarkCues.due(p, 59900, 60010))
        assertNull(BenchmarkCues.due(p, 60010, 60200))
        assertNull(BenchmarkCues.due(p, null, 60010))
        assertNull(BenchmarkCues.due(p, 59900, 65000))
        assertNull(BenchmarkCues.due(p, 60010, 1000))
        assertEquals(720, BenchmarkCues.due(p, 719900, 720000))
        assertEquals(300, BenchmarkCues.due(protocol("run_5k").guided!!, 299900, 300010))
        assertNull(BenchmarkCues.due(protocol("run_5k").guided!!, 59900, 60010))
    }
}
