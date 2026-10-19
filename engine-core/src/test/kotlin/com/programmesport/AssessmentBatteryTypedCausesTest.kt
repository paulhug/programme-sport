package com.programmesport

import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Causes typées des batteries, lues sur les moteurs réels.
 * Les phrases historiques restent ; les faits ne sont pas déduits d'elles.
 */
class AssessmentBatteryTypedCausesTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val hour = 3_600_000L

    private fun protocol(id: String) = pack.tests.first { it.id == id }

    private fun input(
        activities: List<Activity> = emptyList(),
        easyPace: Int? = 390,
        pain: List<Pain> = emptyList(),
        live: Boolean = false,
        goals: List<Goal> = emptyList(),
    ) = Input(
        activities, goals, pain, pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = easyPace), live = live,
    )

    private fun item(id: String, protocolId: String, order: Int, rest: Int = 0, target: BatteryTarget? = null) =
        BatteryItem(id, protocolId, order, rest, target)

    private fun battery(vararg items: BatteryItem) =
        AssessmentBattery("b1", "Sélection automne", items.toList(), AssessmentBattery.Status.IN_PROGRESS, now - 40 * day)

    private fun result(protocolId: String, value: Double, at: Long, id: String = "$protocolId-$at") =
        TestResult(id, protocolId, value, at, true, true, context = "standardized", version = protocol(protocolId).version)

    private fun cause(report: AssessmentBatteryEngine.Report, protocolId: String, code: BatteryCauseCode) =
        report.stages.first { it.protocol.id == protocolId }.causes.firstOrNull { it.code == code }

    @Test
    fun closeMaximalAttemptsStayBlockedWhenDeclaredRestAlreadyLooksSufficient() {
        val attempted = now - 30 * 60_000L
        val items = listOf(
            item("pull", "pullup_max", 1),
            item("leger", "leger_20m", 2, rest = 250),
        )
        val done = BatteryResult("b1", "pull", "pullup_max", result("pullup_max", 6.0, attempted - hour), attemptedAt = attempted)
        val report = AssessmentBatteryEngine.build(pack, input(), listOf(done.result), battery(*items.toTypedArray()), listOf(done), now)
        val leger = report.stages.first { it.protocol.id == "leger_20m" }
        val pull = report.stages.first { it.protocol.id == "pullup_max" }
        assertTrue(pull.causes.none { it.code == BatteryCauseCode.MAXIMALS_TOO_CLOSE })
        val maximal = leger.causes.single { it.code == BatteryCauseCode.MAXIMALS_TOO_CLOSE }
        assertEquals(30 * 60_000L, maximal.facts.elapsedMs)
        assertEquals(250, maximal.facts.declaredRestMinutes)
        assertEquals(240, maximal.facts.minimumRestMinutes)
        assertEquals("pull", maximal.facts.previousItemId)
        assertEquals(attempted, maximal.facts.previousAttemptAt)
        assertTrue(leger.blockers.contains(maximal.engineText))
        assertTrue(maximal.engineText.contains("au moins 4 h de récupération"))
        assertTrue(maximal.engineText.contains("consigne, elle ne prouve pas le repos effectué"))
        assertEquals(leger.blockers, leger.causes.map { it.engineText })

        val rested = done.copy(attemptedAt = now - 5 * hour)
        val later = AssessmentBatteryEngine.build(pack, input(), emptyList(), battery(*items.toTypedArray()), listOf(rested), now)
        assertTrue(later.stages.first { it.protocol.id == "leger_20m" }.causes.none { it.code == BatteryCauseCode.MAXIMALS_TOO_CLOSE })
    }

    @Test
    fun recordedAttemptFeedsFamilySpacingAndTheExistingRecoveryControl() {
        val previousAt = now - 2 * day
        val previous = result("pullup_max", 5.0, previousAt, id = "old-pull")
        val report = AssessmentBatteryEngine.build(
            pack, input(), listOf(previous), battery(item("next", "pullup_max", 1)), emptyList(), now,
        )
        val spacing = cause(report, "pullup_max", BatteryCauseCode.FAMILY_SPACING)
        assertNotNull(spacing)
        assertEquals(21, spacing!!.facts.spacingDays)
        assertEquals(previousAt, spacing.facts.previousAttemptAt)
        assertEquals(previousAt + 21 * day, spacing.facts.eligibleAt)
        assertEquals("pull", spacing.facts.family)
        val recovery = cause(report, "pullup_max", BatteryCauseCode.QUALITY_RECOVERY)
        assertNotNull(recovery)
        assertEquals(72.0, recovery!!.facts.recoveryHours!!, 0.0)
        assertTrue(recovery.facts.qualityIds.contains("grip"))
        assertTrue(recovery.engineText.contains("préserver la récupération"))

        val plank = AssessmentBatteryEngine.build(
            pack, input(), listOf(result("pullup_max", 5.0, now - 2 * hour, "recent-pull")),
            battery(item("core", "plank_120", 1)), emptyList(), now,
        )
        assertNull(cause(plank, "plank_120", BatteryCauseCode.FAMILY_SPACING))
        assertNull(cause(plank, "plank_120", BatteryCauseCode.MAXIMALS_TOO_CLOSE))
        val shared = cause(plank, "plank_120", BatteryCauseCode.QUALITY_RECOVERY)
        assertNotNull(shared)
        assertEquals("core", shared!!.facts.qualityId)
        assertEquals(24.0, shared.facts.recoveryHours!!, 0.0)
        assertEquals("pullup_max", shared.facts.previousProtocolId)
    }

    @Test
    fun effortClockOfTheGuidedAttemptWinsOverTheScoreInstant() {
        val scoreAt = now - day
        val effortAt = now - 30 * day
        val score = result("pullup_max", 4.0, scoreAt, id = "same")
        val run = witness(protocol("pullup_max"), score, effortAt)
        val report = AssessmentBatteryEngine.build(
            pack, input(), listOf(score), battery(item("next", "pullup_max", 1)), emptyList(), now, runs = listOf(run),
        )
        assertNull(cause(report, "pullup_max", BatteryCauseCode.FAMILY_SPACING))
        assertNull(cause(report, "pullup_max", BatteryCauseCode.QUALITY_RECOVERY))
    }

    @Test
    fun correctedGuidedResultKeepsOneValueAndThePersonsReason() {
        val run = correctedPullup()
        val value = run.result!!
        val linked = BatteryResult("b1", "one", "pullup_max", value, attemptedAt = value.at)
        val report = AssessmentBatteryEngine.build(
            pack, input(), listOf(value),
            battery(item("one", "pullup_max", 1, target = BatteryTarget("pullup_max", 10.0))),
            listOf(linked), value.at + hour, runs = listOf(run),
        )
        val review = report.reviews.single()
        assertEquals(TrialStanding.RECORDED, review.standing)
        assertEquals(8.0, review.result!!.value, 0.0)
        assertEquals(listOf("Chronomètre lancé trop tard"), review.corrections)
        assertEquals(ComparisonDirection.HIGHER_IS_BETTER, review.direction)
        assertEquals("répétitions", review.unit)
        assertEquals(-2.0, review.targetDelta!!, 0.0)
        assertEquals(1, report.reviews.count { it.result?.id == value.id })
        val explanation = review.explanation("b1")
        assertEquals("b1", explanation.batteryId)
        assertEquals("one", explanation.itemId)
        assertEquals(8.0, explanation.result!!.value, 0.0)
        assertEquals("Chronomètre lancé trop tard", explanation.corrections.single())
    }

    @Test
    fun deletedMeasureStaysDeletedAndAnInvalidScoreIsNotZero() {
        val kept = result("pullup_max", 5.0, now - 10 * day, "older")
        val invalid = TestResult("bad", "pullup_max", 4.0, now - day, true, false, attempt = "other", context = "free")
        val unreadable = TestResult("nan", "plank_120", Double.NaN, now - hour, true, true)
        val report = AssessmentBatteryEngine.build(
            pack, input(), listOf(kept, invalid),
            battery(
                item("gone", "pullup_max", 1, target = BatteryTarget("pullup_max", 8.0)),
                item("bad", "pullup_max", 2),
                item("nan", "plank_120", 3),
            ),
            listOf(
                BatteryResult("b1", "bad", "pullup_max", invalid, invalid.at),
                BatteryResult("b1", "nan", "plank_120", unreadable, unreadable.at),
            ),
            now,
            missingLinks = listOf(BatteryResultLink("b1", "gone", "removed-score", now - 2 * day)),
            removedTests = listOf(RemovedTestFact("removed-score", "pullup_max", now - 2 * day, value = null, usable = false)),
        )
        val deleted = report.reviews.first { it.item.id == "gone" }
        assertEquals(TrialStanding.DELETED, deleted.standing)
        assertTrue(deleted.missing)
        assertNull(deleted.result)
        assertNull(deleted.targetDelta)
        assertNull(deleted.removed!!.value)
        assertFalse(deleted.removed!!.usable)
        assertEquals(PreviousStanding.COMPARABLE, deleted.comparablePrevious.standing)
        assertEquals(5.0, deleted.comparablePrevious.result!!.value, 0.0)

        val rejected = report.reviews.first { it.item.id == "bad" }
        assertEquals(TrialStanding.INVALIDATED, rejected.standing)
        assertNull(rejected.targetDelta)
        assertFalse(rejected.summary.contains("0 "))
        assertEquals(PreviousStanding.COMPARABLE, rejected.previous.standing)
        assertEquals(5.0, rejected.comparablePrevious.result!!.value, 0.0)
        assertEquals(4.0 - 5.0, rejected.comparablePrevious.delta!!, 0.0)
        val followed = result("pullup_max", 7.0, now - hour, "followed")
        val history = AssessmentBatteryEngine.build(
            pack, input(), listOf(kept, invalid, followed),
            battery(item("now", "pullup_max", 1)),
            listOf(BatteryResult("b1", "now", "pullup_max", followed, followed.at)),
            now,
        ).reviews.single()
        assertEquals(PreviousStanding.INVALIDATED, history.previous.standing)
        assertEquals("bad", history.previous.result!!.id)
        assertEquals(PreviousStanding.COMPARABLE, history.comparablePrevious.standing)
        assertEquals(5.0, history.comparablePrevious.result!!.value, 0.0)
        assertEquals(2.0, history.comparablePrevious.delta!!, 0.0)

        val missingNumber = report.reviews.first { it.item.id == "nan" }
        assertEquals(TrialStanding.INVALIDATED, missingNumber.standing)
        assertTrue(missingNumber.summary.contains("non chiffrable"))
        assertFalse(missingNumber.summary.contains("NaN"))
        assertNull(missingNumber.result!!.value.takeIf { it.isFinite() })
        assertNull(missingNumber.targetDelta)
    }

    @Test
    fun unknownProtocolRefusalIsReturnedWithTheHistoricalSentence() {
        val mixed = battery(
            item("real", "pullup_max", 1),
            item("ghost", "protocole_invente", 2),
        )
        val report = AssessmentBatteryEngine.build(pack, input(), emptyList(), mixed, emptyList(), now)
        assertEquals(listOf("pullup_max"), report.stages.map { it.protocol.id })
        val refusal = report.refusals.single()
        assertEquals(BatteryCauseCode.UNKNOWN_PROTOCOL, refusal.code)
        assertEquals("ghost", refusal.facts.itemId)
        assertEquals("protocole_invente", refusal.facts.protocolId)
        assertEquals(
            "Épreuve ghost : le protocole « protocole_invente » n'existe pas dans le pack — aucune épreuve inventée ; retirez-la de la batterie.",
            refusal.engineText,
        )
        val review = report.reviews.first { it.item.id == "ghost" }
        assertTrue(review.missing)
        assertTrue(review.summary.contains("non effectuée"))
        assertEquals(refusal, review.causes.single())
        assertNull(review.result)
    }

    @Test
    fun staleRunAndStaleMarkerExposeAgeWithoutInventingAReference() {
        val staleRun = Activity(
            "old-run", "run", now - 30 * day, "Europe/Paris",
            duration = 1200, distanceM = 3000.0, rpe = 4.0, sources = emptyList(),
        )
        val stale = AssessmentBatteryEngine.build(
            pack, input(activities = listOf(staleRun)), emptyList(),
            battery(item("run", "leger_20m", 1)), emptyList(), now,
        )
        val runCause = cause(stale, "leger_20m", BatteryCauseCode.RUN_REFERENCE_MISSING)
        assertNotNull(runCause)
        assertEquals(RunReferenceKind.STALE, runCause!!.facts.runReferenceKind)
        assertEquals(1500.0, runCause.facts.minimumDistanceM!!, 0.0)
        assertEquals(3000.0, runCause.facts.observedDistanceM!!, 0.0)
        assertEquals(now - 30 * day, runCause.facts.referenceAt)
        assertTrue(runCause.facts.referenceAgeMs!! >= 28 * day)
        assertTrue(runCause.engineText.contains("au moins 1500 mètres"))

        val freshRun = staleRun.copy(id = "fresh-run", at = now - 10 * day)
        val fresh = AssessmentBatteryEngine.build(
            pack, input(activities = listOf(freshRun)), emptyList(),
            battery(item("run", "leger_20m", 1)), emptyList(), now,
        )
        assertNull(cause(fresh, "leger_20m", BatteryCauseCode.RUN_REFERENCE_MISSING))

        val oldMarker = markerActivity(now - 8 * day)
        val marker = AssessmentBatteryEngine.build(
            pack, input(activities = listOf(oldMarker), easyPace = null), emptyList(),
            battery(item("pull", "pullup_max", 1)), emptyList(), now,
        )
        val markerCause = cause(marker, "pullup_max", BatteryCauseCode.EASY_MARKER_MISSING)
        assertNotNull(markerCause)
        assertEquals(MarkerGap.OUTSIDE_WINDOW, markerCause!!.facts.markerGap)
        assertTrue(markerCause.facts.markerAgeMs!! >= 7 * day)
        assertEquals(7 * day, markerCause.facts.markerWindowMs)
        val reading = BenchmarkPlanning(pack, now).referenceIssues(protocol("pullup_max"), input(listOf(oldMarker)))
        assertNull(reading.retained)
        assertTrue(reading.issues.isEmpty())

        val recent = markerActivity(now - 3 * day)
        val kept = BenchmarkPlanning(pack, now).referenceIssues(protocol("pullup_max"), input(listOf(recent)))
        assertNotNull(kept.retained)
        assertNull(kept.gap)
        val open = AssessmentBatteryEngine.build(
            pack, input(activities = listOf(recent), easyPace = null), emptyList(),
            battery(item("pull", "pullup_max", 1)), emptyList(), now,
        )
        assertNull(cause(open, "pullup_max", BatteryCauseCode.EASY_MARKER_MISSING))

        val withoutMargin = markerActivity(now - 3 * day, rir = null)
        val weak = BenchmarkPlanning(pack, now).referenceIssues(protocol("pullup_max"), input(listOf(withoutMargin)))
        assertEquals(MarkerGap.WORK_REFERENCE, weak.gap)
        assertEquals(WorkReferenceIssueCode.RIR_MISSING, weak.issues.single().code)
        assertEquals(listOf("RIR réel manquant sur au moins une série."), WorkReference.issues(weak.examined!!, effortReference = 6.0))
    }

    @Test
    fun eligibleInstantChangesCivilDateWhenTheZoneChanges() {
        val eligible = Instant.parse("2026-10-19T23:30:00Z").toEpochMilli()
        val attempt = eligible - 21 * day
        val at = attempt + day
        assertTrue(at - attempt < 21 * day)
        val previous = result("pullup_max", 4.0, attempt, "zone-pull")
        fun report(zone: String) = AssessmentBatteryEngine.build(
            pack, input(), listOf(previous), battery(item("next", "pullup_max", 1)), emptyList(), at, zoneId = zone,
        )
        val paris = cause(report("Europe/Paris"), "pullup_max", BatteryCauseCode.FAMILY_SPACING)!!
        val honolulu = cause(report("Pacific/Honolulu"), "pullup_max", BatteryCauseCode.FAMILY_SPACING)!!
        assertEquals(paris.facts.eligibleAt, honolulu.facts.eligibleAt)
        assertEquals(LocalDate.of(2026, 10, 20), BatteryTime.localDate(paris.facts.eligibleAt!!, paris.facts.timeZoneId!!))
        assertEquals(LocalDate.of(2026, 10, 19), BatteryTime.localDate(honolulu.facts.eligibleAt!!, honolulu.facts.timeZoneId!!))
        assertTrue(paris.engineText.contains("2026-10-19"))
        assertNull(BatteryTime.localDate(eligible, "Not/AZone"))
        val invalid = AssessmentBatteryEngine.build(
            pack, input(), listOf(previous), battery(item("next", "pullup_max", 1)), emptyList(), at, zoneId = "Not/AZone",
        )
        assertNull(cause(invalid, "pullup_max", BatteryCauseCode.FAMILY_SPACING)!!.facts.timeZoneId)
    }

    @Test
    fun backupRestoreKeepsTheCorrectedResultThenTheDeletion() {
        val run = correctedPullup()
        val value = run.result!!
        val zone = "Europe/Paris"
        val activity = BenchmarkReducer.activity(run, zone)
        val battery = AssessmentBattery(
            "battery", "Sélection", listOf(item("one", "pullup_max", 1, target = BatteryTarget("pullup_max", 10.0))),
            AssessmentBattery.Status.IN_PROGRESS, now,
        )
        val link = BatteryResultLink("battery", "one", value.id, value.at)
        fun entry(kind: String, entity: String, payload: String, revision: Int, deleted: Boolean = false, supersedes: String? = null) =
            Entry("$kind-$entity-$revision", entity, kind, value.at, value.at + revision, zone, payload, supersedes, deleted)
        val batteryEntry = entry("assessment_battery", battery.id, Codec.json.encodeToString(battery), 1)
        val testEntry = entry("test", value.id, Codec.json.encodeToString(value), 1)
        val runEntry = entry("benchmark", run.id, Codec.json.encodeToString(run), 1)
        val activityEntry = entry("activity", activity.id, Codec.json.encodeToString(activity), 1)
        val linkEntry = entry("battery_result_link", link.entity, Codec.json.encodeToString(link), 1)
        val saved = Backup(Versions.DB, value.at, listOf(batteryEntry, testEntry, runEntry, activityEntry, linkEntry))
        val text = Codec.json.encodeToString(saved)
        val restored = Journal.inspect(text)
        assertEquals(saved.entries, restored.entries)
        val explained = AssessmentBatteryEngine.explainJournal(pack, restored, "battery", value.at + hour, zone)
        assertNotNull(explained)
        val review = explained!!.reviews.single()
        assertEquals(TrialStanding.RECORDED, review.standing)
        assertEquals(8.0, review.result!!.value, 0.0)
        assertEquals(listOf("Chronomètre lancé trop tard"), review.corrections)
        assertEquals(ComparisonDirection.HIGHER_IS_BETTER, review.direction)
        assertEquals(-2.0, review.targetDelta!!, 0.0)
        assertEquals("Europe/Paris", review.causes.firstOrNull()?.facts?.timeZoneId ?: zone)

        val removed = listOf(
            entry("test", value.id, "null", 2, deleted = true, supersedes = testEntry.id),
            entry("benchmark", run.id, "null", 2, deleted = true, supersedes = runEntry.id),
            entry("activity", activity.id, "null", 2, deleted = true, supersedes = activityEntry.id),
        )
        val afterDelete = Backup(Versions.DB, value.at + 10, saved.entries + removed)
        val deletedBackup = Journal.inspect(Codec.json.encodeToString(afterDelete))
        val gone = AssessmentBatteryEngine.explainJournal(pack, deletedBackup, "battery", value.at + hour, zone)!!
        val deletedReview = gone.reviews.single()
        assertEquals(TrialStanding.DELETED, deletedReview.standing)
        assertNull(deletedReview.result)
        assertNull(deletedReview.targetDelta)
        assertEquals(8.0, deletedReview.removed!!.value!!, 0.0)
        assertFalse(deletedReview.removed!!.usable)
        assertTrue(deletedReview.corrections.isEmpty())
        assertEquals(AssessmentBattery.Status.IN_PROGRESS, gone.battery.status)
    }

    @Test
    fun explanationLinksBatteryTrialResultDirectionLoadAndSourcedPace() {
        val earlier = result("run_5k", 1600.0, now - 40 * day, "five-old")
        val current = result("run_5k", 1500.0, now - day, "five-now").copy(
            conditions = BenchmarkConditions(
                "Piste",
                warmupDose = 1,
                course = BenchmarkCourse("track", true, true, 300, 360),
            ),
        )
        val report = AssessmentBatteryEngine.build(
            pack, input(easyPace = 390), listOf(earlier, current),
            battery(item("five", "run_5k", 1, target = BatteryTarget("run_5k", 1400.0))),
            listOf(BatteryResult("b1", "five", "run_5k", current, current.at)),
            now,
        )
        val review = report.reviews.single()
        val explanation = report.explanations().single()
        assertEquals("b1", explanation.batteryId)
        assertEquals("five", explanation.itemId)
        assertEquals("run_5k", explanation.protocolId)
        assertEquals(TrialStanding.RECORDED, explanation.standing)
        assertEquals(1500.0, explanation.result!!.value, 0.0)
        assertEquals(ComparisonDirection.LOWER_IS_BETTER, explanation.direction)
        assertEquals("secondes", explanation.unit)
        assertEquals(-100.0, explanation.targetDelta!!, 0.0)
        assertEquals(PreviousStanding.COMPARABLE, explanation.comparablePrevious.standing)
        assertEquals(-100.0, explanation.comparablePrevious.delta!!, 0.0)
        assertEquals(true, explanation.comparablePrevious.sameVersion)
        assertEquals(300, review.recordedPace!!.targetSecPerKm)
        assertEquals(360, review.recordedPace!!.easySecPerKm)
        val stage = report.stages.single()
        assertEquals(PaceSource.DECLARED_EASY_PACE, stage.preparationFacts!!.pace.source)
        assertEquals(390, stage.preparationFacts!!.pace.easyPaceSecPerKm)
        assertEquals(435, stage.preparationFacts!!.pace.lowSecPerKm)
        assertEquals(455, stage.preparationFacts!!.pace.highSecPerKm)
        assertNull(stage.preparationFacts!!.load.addedKg)

        val unsourced = AssessmentBatteryEngine.build(
            pack, input(easyPace = null), emptyList(), battery(item("five", "run_5k", 1)), emptyList(), now,
        )
        assertEquals(PaceSource.NONE, unsourced.stages.single().preparationFacts!!.pace.source)
        assertNull(unsourced.stages.single().preparationFacts!!.pace.lowSecPerKm)
        assertTrue(unsourced.stages.single().preparation.any { it.contains("aucune allure chiffrée fabriquée") })

        val hang = AssessmentBatteryEngine.build(
            pack, input(), emptyList(),
            battery(item("hang", "hang_max", 1, target = BatteryTarget("hang_max", 60.0))),
            listOf(BatteryResult("b1", "hang", "hang_max", result("hang_max", 40.0, now - day), now - day)),
            now,
        ).reviews.single()
        assertEquals(BenchmarkMode.HOLD, protocol("hang_max").guided!!.mode)
        assertEquals("secondes", hang.unit)
        assertEquals(ComparisonDirection.HIGHER_IS_BETTER, hang.direction)
        assertEquals(LoadKind.BODYWEIGHT, hang.load!!.kind)
        assertNull(hang.load!!.addedKg)
        assertTrue(hang.load!!.known)
        assertEquals(-20.0, hang.targetDelta!!, 0.0)
        assertEquals(PreviousStanding.ABSENT, hang.previous.standing)
    }

    private fun markerActivity(at: Long, rir: Int? = 4): Activity {
        val step = Step("p", "pullup", Block.MAIN, 2, reps = 6, rest = 90, rir = 4, instruction = "Facile", purpose = "Repères")
        return Activity(
            "marker-$at-$rir", "strength", at, "Europe/Paris", sources = emptyList(),
            sets = (1..2).map { n ->
                SetResult("r$n-$at", step.id, step.exercise, Block.MAIN, n, at, step.load, reps = 6, rir = rir, techniqueOk = true)
            },
            targets = listOf(step),
        )
    }

    private fun witness(protocol: TestProtocol, score: TestResult, effortAt: Long) = BenchmarkRun(
        score.id, protocol, BenchmarkConditions("projection", warmupDose = 1), effortAt, emptyList(), score.id,
        warmupClock = BenchmarkClock(effortAt, 0, "battery-attempt"),
        effortClock = BenchmarkClock(effortAt, 0, "battery-attempt"),
        result = score,
    )

    private fun correctedPullup(): BenchmarkRun {
        val protocol = protocol("pullup_max")
        fun clock(ms: Long) = BenchmarkClock(now + ms, 10_000 + ms, "boot")
        var run = BenchmarkRun(
            "pull-corrected", protocol,
            BenchmarkConditions("Barre fixe, prise pronation", warmupDose = 3),
            now, BenchmarkPlanning.warmup(protocol, 3), "reference", warmupClock = clock(0),
        )
        run.warmup.forEachIndexed { index, step ->
            run = BenchmarkReducer.apply(
                run,
                BenchmarkAction(
                    "warm-$index", run.id, BenchmarkActionKind.WARMUP_DONE, clock((index + 1) * 65_000L),
                    BenchmarkWarmupFact(step.id, now + (index + 1) * 65_000L, step.reps, step.seconds, true),
                ),
            )
        }
        run = BenchmarkReducer.apply(run, BenchmarkAction("begin", run.id, BenchmarkActionKind.BEGIN, clock(540_000)))
        run = BenchmarkReducer.apply(run, BenchmarkAction("stop", run.id, BenchmarkActionKind.STOP, clock(660_000)))
        run = BenchmarkReducer.apply(
            run,
            BenchmarkAction("save", run.id, BenchmarkActionKind.SAVE, clock(670_000), value = 5.0, respected = true),
        )
        return BenchmarkReducer.apply(
            run,
            BenchmarkAction(
                "correct", run.id, BenchmarkActionKind.CORRECT, clock(680_000),
                value = 8.0, respected = true, correctionReason = "Chronomètre lancé trop tard",
            ),
        )
    }
}
