package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    @Test
    fun malformedTimerCannotPassBackupInspection() {
        val s =
            SessionReducer.start("s", pack.templates.first(), now)
                .copy(timer = Timer(now, 0, "boot", -30))
        val e = Entry("e", "s", "session", now, now, "UTC", Codec.json.encodeToString(s))
        assertThrows(IllegalArgumentException::class.java) {
            Journal.inspect(Codec.json.encodeToString(Backup(Versions.DB, now, listOf(e))))
        }
    }

    @Test
    fun warmupAloneDoesNotUnlockNormalTemplates() {
        val a = activity("warm", "strength").copy(sets = listOf(result(block = Block.WARMUP)))
        assertTrue(
            engine.recommend(input.copy(activities = listOf(a))).plans.all { it.calibration }
        )
    }

    @Test
    fun squatReferenceDoesNotUnlockHardPullups() {
        val a = activity("legs", "strength").copy(sets = listOf(result()))
        val confirmed =
            pack.equipment.map { if (it.id == "pullbar") it.copy(confirmed = true) else it }
        val r = engine.recommend(input.copy(activities = listOf(a), equipment = confirmed))
        assertFalse(r.plans.any { it.id == "pull" })
    }

    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-09-15T12:00:00Z").toEpochMilli()
    private val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings())
    private val day = 86400000L

    private fun activity(
        id: String,
        sport: String = "run",
        at: Long = now,
        duration: Long? = 3600,
        rpe: Double? = 7.0,
    ) =
        Activity(
            id,
            sport,
            at,
            "Europe/Paris",
            duration = duration,
            rpe = rpe,
            sources = listOf(Source(Origin.MANUAL, "test", at = at)),
        )

    private fun result(ex: String = "squat", block: Block = Block.MAIN, n: Int = 1) =
        SetResult("r$n", "step", ex, block, n, now, Load(LoadKind.BODYWEIGHT), reps = 8)

    @Test
    fun contentIntegrityAndCompleteness() {
        assertEquals(207, pack.exercises.size)
        assertEquals(205, pack.exercises.count { it.id !in setOf("swim_freestyle", "combat_shadow") })
        assertEquals(1, pack.exercises.count { it.id == "swim_freestyle" })
        assertEquals(1, pack.exercises.count { it.id == "combat_shadow" })
        val p = pack.templates.first { it.id == "foundation" }
        assertTrue(Validator(pack).errors(p, pack.equipment).isEmpty())
        assertEquals(10, pack.qualities.size)
    }

    @Test
    fun runNeedsAnExplicitPaceEvenDuringWarmup() {
        assertFalse(engine.recommend(input).plans.any { it.id == "easy_run" })
        val run =
            engine.recommend(input.copy(settings = Settings(easyPace = 390))).plans.first {
                it.id == "easy_run"
            }
        assertTrue(
            run.steps
                .filter { it.exercise == "run" }
                .all { it.paceLow != null && it.paceHigh != null }
        )
        assertEquals(435, run.steps.first { it.exercise == "run" }.paceLow)
    }

    @Test
    fun unknownTareIsNeverAFullBarLoad() {
        assertTrue(Load(LoadKind.ADDED_UNKNOWN_TARE, 20.0, "ez").valid())
        assertFalse(Load(LoadKind.ADDED_UNKNOWN_TARE, 20.0, "ez", 10.0).valid())
        assertFalse(Load(LoadKind.BAR_TOTAL, 20.0, "ez").valid())
        assertTrue(Load(LoadKind.PAIR, 12.0).label().contains("12 kg/main"))
    }

    @Test
    fun catalogueRangeDoesNotCreateInventedIncrements() {
        val inv = Equipment("db", "Paire", LoadKind.PAIR, listOf(10.0, 12.0), confirmed = true)
        assertTrue(inv.allows(Load(LoadKind.PAIR, 12.0, "db")))
        assertFalse(inv.allows(Load(LoadKind.PAIR, 11.0, "db")))
    }

    @Test
    fun incompletePrescriptionIsBlocked() {
        val p =
            pack.templates
                .first()
                .copy(
                    steps =
                        listOf(
                            pack.templates.first().steps.first().copy(reps = null, seconds = null)
                        )
                )
        assertTrue(Validator(pack).errors(p, pack.equipment).size >= 2)
    }

    @Test
    fun unilateralQuantitiesMustBeExplicit() {
        val p = pack.templates.first()
        val changed =
            p.copy(
                steps =
                    p.steps.map { if (it.exercise == "dead_bug") it.copy(perSide = false) else it }
            )
        assertTrue(Validator(pack).errors(changed, pack.equipment).any { it.contains("côté") })
    }

    @Test
    fun warmupDoesNotBuildStrength() {
        val a =
            activity("a", "strength")
                .copy(sets = listOf(result(block = Block.WARMUP)), planned = mapOf("squat" to 3))
        assertTrue(engine.contribution(a).stimulus.isEmpty())
    }

    @Test
    fun partialSessionOnlyGetsItsDose() {
        val a =
            activity("a", "strength").copy(sets = listOf(result()), planned = mapOf("squat" to 3))
        assertEquals(.2, engine.contribution(a).stimulus.getValue("legs"), 1e-8)
    }

    @Test
    fun oneRepetitionIsNotAWholePrescribedSet() {
        val target =
            Step(
                "step",
                "squat",
                Block.MAIN,
                1,
                reps = 8,
                rest = 60,
                instruction = "Squat contrôlé",
                purpose = "test",
            )
        val a =
            activity("a", "strength")
                .copy(
                    sets = listOf(result().copy(reps = 1)),
                    planned = mapOf("squat" to 1),
                    targets = listOf(target),
                )
        assertEquals(.075, engine.contribution(a).stimulus.getValue("legs"), 1e-8)
    }

    @Test
    fun missingExternalDurationIsNotSixtyMinutes() {
        assertTrue(
            engine.contribution(activity("a", duration = null)).stimulus.values.all { it == 0.0 }
        )
    }

    @Test
    fun missingRpeIsNotReportedAsZero() {
        val a = activity("a", rpe = null)
        assertNull(a.rpe)
        assertEquals(.25, engine.contribution(a).stimulus.getValue("run"), 0.0)
    }

    @Test
    fun swimmingNeverBecomesRunningSpecificity() {
        val a = (1..365).map { activity("s$it", "swim", now - it * day) }
        val q = engine.replay(input.copy(activities = a)).getValue("run")
        assertEquals(0.0, q.coverage, 0.0)
        assertNull(q.directAt)
    }

    @Test
    fun coverageDecaysContinuouslyAcrossWeekBoundary() {
        val fresh = engine.replay(input.copy(activities = listOf(activity("r"))))["run"]!!
        val aged =
            engine
                .replay(input.copy(activities = listOf(activity("r", at = now - 5 * day))))["run"]!!
        assertEquals(fresh.coverage / 2, aged.coverage, 1e-9)
    }

    @Test
    fun refusalDoesNotCreateDebtOrMutateInput() {
        val before = input.copy(activities = listOf(activity("a")))
        val result = engine.recommend(before.copy(declined = true))
        assertTrue(result.plans.isEmpty())
        assertTrue(result.qualities.values.all { it.opportunities == 0 })
        assertEquals(1, before.activities.size)
    }

    @Test
    fun viewingDecisionsDoesNotCountOpportunities() {
        val d = Decision("d", now, null, emptyList(), missed = setOf("pull"), applied = false)
        assertEquals(
            0,
            engine.replay(input.copy(decisions = listOf(d))).getValue("pull").opportunities,
        )
    }

    @Test
    fun appliedMissedOpportunitiesAccumulate() {
        val ds =
            (1..3).map {
                Decision(
                    "d$it",
                    now - it * 1000,
                    null,
                    emptyList(),
                    missed = setOf("pull"),
                    applied = true,
                )
            }
        assertEquals(3, engine.replay(input.copy(decisions = ds)).getValue("pull").opportunities)
    }

    @Test
    fun lateArrivalDoesNotRewriteALivePlan() {
        assertTrue(
            engine
                .recommend(input.copy(live = true, activities = listOf(activity("late"))))
                .plans
                .isEmpty()
        )
    }

    @Test
    fun redFlagBlocksEveryAlternative() {
        val p = Pain("p", "other", "central", 9, now, "effort", emptySet(), redFlag = true)
        val r = engine.recommend(input.copy(pain = listOf(p)))
        assertTrue(r.plans.isEmpty())
        assertTrue(r.message.contains("112"))
    }

    @Test
    fun resolvedPainDoesNotBlockForever() {
        val p = Pain("p", "genou", "gauche", 5, now, "effort", setOf("zone"), status = "resolved")
        assertEquals(
            engine.recommend(input).plans,
            engine.recommend(input.copy(pain = listOf(p))).plans,
        )
    }

    @Test
    fun activeRestrictionExcludesAffectedExercises() {
        val p = Pain("p", "genou", "gauche", 4, now, "effort", setOf("no_run"))
        val r = engine.recommend(input.copy(settings = Settings(easyPace = 390), pain = listOf(p)))
        assertFalse(r.plans.any { it.id == "easy_run" })
    }

    @Test
    fun noUnknownDateSentinelInflatesUrgency() {
        assertTrue(engine.replay(input).values.all { it.urgency == 1.0 && it.last == null })
    }

    @Test
    fun futureActivityIsNotAnExposure() {
        assertEquals(
            engine.replay(input),
            engine.replay(input.copy(activities = listOf(activity("future", at = now + day)))),
        )
    }

    @Test
    fun duplicateActivityIdIsNotDoubleCounted() {
        val a = activity("a")
        assertEquals(
            engine.replay(input.copy(activities = listOf(a))),
            engine.replay(input.copy(activities = listOf(a, a))),
        )
    }

    @Test
    fun replayIsOrderIndependentAcrossThirtyNinetyAnd365Days() {
        for (days in listOf(30, 90, 365)) {
            val a =
                (0 until days step 2).map {
                    activity("a$it", if (it % 4 == 0) "run" else "bike", now - it * day)
                }
            assertEquals(
                engine.replay(input.copy(activities = a)),
                engine.replay(input.copy(activities = a.reversed())),
            )
        }
    }

    @Test
    fun correctedActivityReplacesOldContribution() {
        val a = activity("a")
        val e1 = Entry("1", "a", "activity", now, now, "UTC", Codec.json.encodeToString(a))
        val e2 =
            e1.copy(
                id = "2",
                recorded = now + 1,
                payload = Codec.json.encodeToString(a.copy(sport = "swim")),
                supersedes = "1",
            )
        assertTrue(Journal.validate(listOf(e1, e2)).isEmpty())
        val selected =
            Journal.visible(listOf(e1, e2)).map {
                Codec.json.decodeFromString<Activity>(it.payload)
            }
        assertEquals(
            0.0,
            engine.replay(input.copy(activities = selected)).getValue("run").coverage,
            0.0,
        )
    }

    @Test
    fun backupRoundTripRetainsExactReplay() {
        val a = (0..364).map { activity("a$it", at = now - it * day) }
        val entries = a.mapIndexed { n, v ->
            Entry("e$n", v.id, "activity", v.at, now + n, "UTC", Codec.json.encodeToString(v))
        }
        val b = Backup(Versions.DB, now, entries)
        val restored = Journal.inspect(Codec.json.encodeToString(b))
        assertEquals(b, restored)
        assertEquals(
            engine.replay(input.copy(activities = a)),
            engine.replay(
                input.copy(
                    activities =
                        Journal.visible(restored.entries).map {
                            Codec.json.decodeFromString<Activity>(it.payload)
                        }
                )
            ),
        )
    }

    @Test
    fun invalidRestoreIsRejectedBeforeAnyMutation() {
        val invalid = """{"schema":99,"at":0,"entries":[]}"""
        assertThrows(IllegalArgumentException::class.java) { Journal.inspect(invalid) }
    }

    @Test
    fun missingCorrectionParentIsRejected() {
        val e = Entry("1", "x", "activity", now, now, "UTC", "{}", supersedes = "missing")
        assertTrue(Journal.validate(listOf(e)).isNotEmpty())
    }

    @Test
    fun sourceIdentifiersAreIdempotenceKeys() {
        val a =
            activity("a")
                .copy(sources = listOf(Source(Origin.IMPORTED, "provider", "source-1", now)))
        assertTrue(Deduplication.sameSource(a, a.copy(id = "b")))
        assertFalse(
            Deduplication.sameSource(
                a,
                a.copy(sources = listOf(Source(Origin.IMPORTED, "other", "source-1", now))),
            )
        )
    }

    @Test
    fun historicalWeightIsNotTodaysWeight() {
        val o =
            Observation(
                "w",
                "weight",
                80.0,
                "kg",
                now - 31 * day,
                "UTC",
                Source(Origin.MANUAL, "scale", at = now - 31 * day),
            )
        assertNull(Analytics.weight(now, listOf(o)))
        assertEquals(80.0, Analytics.weight(now - 30 * day, listOf(o))!!.kg, 0.0)
    }

    @Test
    fun e1rmRequiresActualRirAndComparableTechnique() {
        val r =
            result()
                .copy(
                    load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0),
                    reps = 6,
                    techniqueOk = true,
                )
        assertNull(Analytics.e1rm(r))
        assertEquals(72.0, Analytics.e1rm(r.copy(rir = 2))!!, .0001)
        assertNull(Analytics.e1rm(r.copy(rir = 2, context = "pain")))
    }

    @Test
    fun insufficientProjectionHistoryProducesNoDate() {
        assertNull(Analytics.forecast(listOf(Point(now, 80.0)), 70.0, pack.policy))
    }

    @Test
    fun projectionRequiresConsistentFavorableTrend() {
        val p = (0..7).map { Point(now - it * 7 * day, 80.0 + it) }
        val f = Analytics.forecast(p, 76.0, pack.policy)
        assertNotNull(f)
        assertTrue(f!!.prudent >= f.central && f.central >= f.favorable)
        assertNull(Analytics.forecast(p, 90.0, pack.policy))
    }

    @Test
    fun largeHistoryRemainsFinite() {
        val a = (0..9999).map { activity("a$it", at = now - it * day) }
        val q = engine.replay(input.copy(activities = a))
        assertTrue(
            q.values.all {
                it.coverage.isFinite() &&
                    it.fatigue.isFinite() &&
                    it.coverage <= pack.policy.capCoverage
            }
        )
    }
}
