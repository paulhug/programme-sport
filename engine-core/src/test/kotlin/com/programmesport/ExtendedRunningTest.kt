package com.programmesport

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class ExtendedRunningTest {
    private val pack = ContentPack.load()
    private val now = 1800000000000L

    private fun clock(ms: Long = 0) = BenchmarkClock(now + ms, 10000 + ms, "boot")

    private fun p(id: String) = pack.tests.first { it.id == id }

    private fun live(id: String): BenchmarkRun {
        val protocol = p(id)
        val shuttle = protocol.guided!!.mode == BenchmarkMode.SHUTTLE
        val c = BenchmarkCourse("track", true, true, 360, 420)
        val warm = BenchmarkPlanning.warmup(protocol, 1, c)
        val r =
            BenchmarkRun(
                "attempt",
                protocol,
                BenchmarkConditions(
                    "Piste mesurée",
                    warmupDose = 1,
                    course = c,
                    sound = shuttle,
                    audioVersion = if (shuttle) ShuttleBenchmark.VERSION else null,
                ),
                now,
                warm,
                "ref",
                stage = BenchmarkStage.READY,
                warmupFacts =
                    warm.mapIndexed { n, s ->
                        BenchmarkWarmupFact(
                            s.id,
                            now + n * 60000,
                            s.reps,
                            s.seconds,
                            true,
                            s.distanceM,
                        )
                    },
                warmupClock = clock(),
            )
        return BenchmarkReducer.apply(
            r,
            BenchmarkAction("begin", r.id, BenchmarkActionKind.BEGIN, clock(960000)),
        )
    }

    private fun stop(run: BenchmarkRun, ms: Long) =
        BenchmarkReducer.apply(
            run,
            BenchmarkAction("stop", run.id, BenchmarkActionKind.STOP, clock(960000 + ms)),
        )

    private fun save(
        run: BenchmarkRun,
        value: Double,
        seconds: Double? = null,
        distance: Double? = null,
    ) =
        BenchmarkReducer.apply(
            run,
            BenchmarkAction(
                "save",
                run.id,
                BenchmarkActionKind.SAVE,
                clock(40000000),
                value = value,
                seconds = seconds,
                distanceM = distance,
                respected = true,
                rpe = 8.0,
                heartRate = 178,
            ),
        )

    private fun audio(run: BenchmarkRun) =
        BenchmarkReducer.apply(
            run,
            BenchmarkAction("audio", run.id, BenchmarkActionKind.AUDIO_STARTED, clock(960100)),
        )

    private fun rows(r: BenchmarkRun) =
        listOf(
            Entry("r", r.id, "benchmark", now, now, "UTC", Codec.json.encodeToString(r)),
            Entry("t", r.id, "test", now, now, "UTC", Codec.json.encodeToString(r.result!!)),
            Entry(
                "a",
                r.id,
                "activity",
                now,
                now,
                "UTC",
                Codec.json.encodeToString(BenchmarkReducer.activity(r, "UTC")),
            ),
        )

    @Test
    fun OnlyRequestedFixedDistancesExistAndEveryLongResultSurvivesBackup() {
        assertEquals(
            listOf(5000.0, 10000.0, 15000.0, 21000.0, 30000.0, 42000.0, 21097.5, 42195.0),
            pack.tests
                .filter { it.guided?.mode == BenchmarkMode.RUN_TIME }
                .map { it.guided!!.distanceM },
        )
        for (km in listOf(5, 10, 15, 21, 30, 42)) {
            val duration = km * 420.0
            val review = stop(live("run_${km}k"), (duration * 1000).toLong())
            val run = save(review, duration, distance = km * 1000.0)
            assertEquals("standardized", run.result!!.context)
            assertTrue(run.result!!.lowerIsBetter)
            assertEquals(km * 1000.0, BenchmarkReducer.activity(run, "UTC").distanceM!!, 0.0)
            assertTrue(BenchmarkReducer.journalIssues(rows(run)).isEmpty())
            Journal.inspect(
                Codec.json.encodeToString(Backup(Versions.DB, now + 40000000, rows(run)))
            )
            assertEquals(
                "free",
                save(review, duration, distance = km * 1000.0 - 100).result!!.context,
            )
        }
        // D43 adds exact official distances; the six existing protocols above keep their own metres.
        for ((id, distance) in mapOf("run_half_marathon_21097p5" to 21097.5, "run_marathon_42195" to 42195.0)) {
            val duration = distance * 0.42
            val review = stop(live(id), (duration * 1000).toLong())
            val run = save(review, duration, distance = distance)
            assertEquals(id, run.result!!.protocol)
            assertEquals(p(id).version, run.result!!.version)
            assertEquals("standardized", run.result!!.context)
            assertEquals(distance, run.result!!.distanceM!!, 0.0)
            assertEquals(distance, BenchmarkReducer.activity(run, "UTC").distanceM!!, 0.0)
            assertTrue(BenchmarkReducer.journalIssues(rows(run)).isEmpty())
            val restored = Journal.inspect(Codec.json.encodeToString(Backup(Versions.DB, now + 40000000, rows(run))))
            assertEquals(rows(run), restored.entries)
            assertEquals(run.result, Codec.json.decodeFromString<TestResult>(restored.entries.single { it.kind == "test" }.payload))
            val legacyDistance = if (id == "run_half_marathon_21097p5") 21000.0 else 42000.0
            assertEquals("free", save(review, duration, distance = legacyDistance).result!!.context)
        }
        assertEquals(21000.0, p("run_21k").guided!!.distanceM!!, 0.0)
        assertEquals(42000.0, p("run_42k").guided!!.distanceM!!, 0.0)
    }

    @Test
    fun AShortReferenceCannotSetAMarathonPaceButLongRecentEasyDataCan() {
        val a =
            Activity(
                "ref",
                "run",
                now - 3 * 86400000,
                "UTC",
                duration = 1800,
                distanceM = 5000.0,
                rpe = 4.0,
                sources = emptyList(),
            )
        val input =
            Input(listOf(a), emptyList(), emptyList(), pack.equipment, Settings(easyPace = 420))
        assertNull(RunningBenchmark.reference(p("run_42k"), input, now))
        val long = a.copy(duration = 17640, distanceM = 42000.0)
        assertEquals(
            420,
            RunningBenchmark.reference(p("run_42k"), input.copy(activities = listOf(long)), now)!!
                .pace,
        )
        assertNull(
            RunningBenchmark.reference(
                p("run_42k"),
                input.copy(activities = listOf(long.copy(rpe = null))),
                now,
            )
        )
        assertNull(
            RunningBenchmark.reference(
                p("run_42k"),
                input.copy(activities = listOf(long.copy(sport = "bike"))),
                now,
            )
        )
    }

    @Test
    fun HoursMinutesAndSecondsAreParsedWithoutAmbiguousOutOfRangeParts() {
        assertEquals(15330.0, RunningBenchmark.parseTime("4:15:30")!!, 0.0)
        assertEquals(1800.5, RunningBenchmark.parseTime("30:00,5")!!, 0.0)
        assertEquals(720.0, RunningBenchmark.parseTime("720")!!, 0.0)
        for (text in
            listOf(
                "",
                "NaN",
                "Infinity",
                "-2",
                "4:90:00",
                "1:2:60",
                "1.5:30",
                "24:00:01",
                "1:2:3:4",
            )) assertNull(text, RunningBenchmark.parseTime(text))
    }

    @Test
    fun IdentifiedCadenceHasKnownFirstTransitionsAndUnambiguousStageCounts() {
        assertEquals(
            listOf(7, 8, 8, 8, 9, 9, 10, 10, 10, 11, 11),
            (1..11).map(ShuttleBenchmark::count),
        )
        assertEquals(11471L, ShuttleBenchmark.legs.first().endMs)
        assertEquals(62294L, ShuttleBenchmark.legs[6].endMs)
        assertEquals(126294L, ShuttleBenchmark.legs[14].endMs)
        assertEquals(8.5, ShuttleBenchmark.speed(1), 0.0)
        assertEquals(18.5, ShuttleBenchmark.speed(21), 0.0)
        for (leg in ShuttleBenchmark.legs) assertEquals(
            ShuttleScore(leg.stage, leg.shuttle, leg.total),
            ShuttleBenchmark.result(leg.total),
        )
        assertEquals(ShuttleScore(0, 0, 0), ShuttleBenchmark.result(0, 0))
        assertThrows(IllegalArgumentException::class.java) { ShuttleBenchmark.result(1, 8) }
        assertThrows(IllegalArgumentException::class.java) { ShuttleBenchmark.result(0, 1) }
    }

    @Test
    fun RawShuttleCountVersionAndMaximumHeartRateArePreservedWithoutDoubleWork() {
        val run = save(stop(audio(live("leger_20m")), 180000), 15.0, 170.0)
        val t = run.result!!
        assertEquals("standardized", t.context)
        assertEquals(ShuttleScore(2, 8, 15), t.shuttle)
        assertEquals(ShuttleBenchmark.VERSION, t.audio)
        assertEquals(300.0, t.distanceM!!, 0.0)
        assertEquals(178, t.heartRate)
        val a = BenchmarkReducer.activity(run, "UTC")
        assertEquals(1, a.sets.count { it.block == Block.MAIN })
        assertEquals(14, a.sets.count { it.block == Block.WARMUP })
        assertTrue(BenchmarkReducer.journalIssues(rows(run)).isEmpty())
        Journal.inspect(Codec.json.encodeToString(Backup(Versions.DB, now + 40000000, rows(run))))
        assertFalse(
            BenchmarkReducer.valid(run.copy(result = t.copy(shuttle = ShuttleScore(2, 8, 16))))
        )
        assertFalse(
            BenchmarkReducer.valid(
                run.copy(conditions = run.conditions.copy(audioVersion = "other"))
            )
        )
    }

    @Test
    fun MissingAudioOrInventedFutureShuttlesNeverProduceAStandardRecord() {
        assertEquals("free", save(stop(live("leger_20m"), 180000), 15.0, 170.0).result!!.context)
        assertEquals(
            "free",
            save(stop(audio(live("leger_20m")), 30000), 15.0, 20.0).result!!.context,
        )
        assertThrows(IllegalArgumentException::class.java) {
            save(stop(audio(live("leger_20m")), 180000), 15.5, 170.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            save(stop(audio(live("leger_20m")), 180000), Double.NaN, 170.0)
        }
    }

    @Test
    fun AudioFailureArrivingAfterSaveDowngradesScoreAndCorrectionCannotEraseIt() {
        val original = save(stop(audio(live("leger_20m")), 180000), 15.0, 170.0)
        val failed =
            BenchmarkReducer.apply(
                original,
                BenchmarkAction(
                    "fault",
                    original.id,
                    BenchmarkActionKind.AUDIO_FAILED,
                    clock(1140000),
                    note = "Appel",
                ),
            )
        assertEquals("free", failed.result!!.context)
        assertTrue(failed.interrupted)
        assertEquals(original.result!!.value, failed.result!!.value, 0.0)
        val corrected =
            BenchmarkReducer.apply(
                failed,
                BenchmarkAction(
                    "correction",
                    failed.id,
                    BenchmarkActionKind.CORRECT,
                    clock(2000000),
                    value = 14.0,
                    seconds = 170.0,
                    respected = true,
                    correctionReason = "Navette comptée deux fois",
                ),
            )
        assertEquals("free", corrected.result!!.context)
        assertTrue(BenchmarkReducer.journalIssues(rows(corrected)).isEmpty())
        assertEquals(
            corrected,
            Codec.json.decodeFromString<BenchmarkRun>(Codec.json.encodeToString(corrected)),
        )
    }

    @Test
    fun ComparisonSeparatesDistancesAndAudioVersionAndRetestProtectsPreviousLongEffort() {
        val a = save(stop(live("run_42k"), 17640000), 17640.0, distance = 42000.0).result!!
        val b =
            a.copy(id = "b", attempt = "b", protocol = "run_5k", value = 1600.0, seconds = 1600.0)
        assertEquals(
            17640.0,
            BenchmarkReview.compare(listOf(a, b), a.id, now + 40000000).best!!.value,
            0.0,
        )
        val original = save(stop(audio(live("leger_20m")), 180000), 15.0, 170.0).result!!
        val other =
            original.copy(
                id = "other",
                attempt = "other",
                value = 14.0,
                shuttle = ShuttleBenchmark.result(14),
                distanceM = 280.0,
                version = "different",
            )
        assertEquals(
            1,
            BenchmarkReview.compare(listOf(original, other), original.id, now + 40000000).count,
        )
        val run = save(stop(live("run_42k"), 17640000), 17640.0, distance = 42000.0)
        val input =
            Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(easyPace = 420))
        assertTrue(
            BenchmarkPlanning(pack, now + 30 * 86400000L)
                .errors(p("leger_20m"), input, listOf(run))
                .any { "réexaminé" in it }
        )
    }

    @Test
    fun PcmPreviewAndFullStreamHaveBoundedLengthAndSignalOnsets() {
        val out = ByteArrayOutputStream()
        ShuttleWave.write(out, preview = true)
        val bytes = out.toByteArray()
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", bytes.copyOfRange(0, 4).decodeToString())
        assertEquals(16000, b.getInt(24))
        assertEquals(bytes.size - 44, b.getInt(40))
        fun sample(ms: Long) = b.getShort(44 + (ms * 16 * 2).toInt())
        assertEquals(0, sample(2990).toInt())
        assertTrue((3001L..3130L).any { sample(it).toInt() != 0 })
        assertEquals(0, sample(10000).toInt())
        assertTrue((11472L..11500L).any { sample(it).toInt() != 0 })
        var size = 0L
        ShuttleWave.write(
            object : OutputStream() {
                override fun write(b: Int) {
                    size++
                }

                override fun write(b: ByteArray, off: Int, len: Int) {
                    size += len
                }
            }
        )
        assertEquals(44 + (ShuttleBenchmark.endMs + 1200) * 32, size)
        assertTrue(size in 38000000..45000000)
    }
}
