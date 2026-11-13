package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Vrai réducteur, vraie transaction Room, journal/reprise/restauration ; aucune performance automatique. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class BatteryCanonicalJourneyTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun clock(ms: Long = 0) = BenchmarkClock(now + ms, 10_000 + ms, "synthetic-boot")
    private fun battery() = AssessmentBattery("battery", "SYNTHETIC batterie", listOf(BatteryItem("one", "pushup_120", 1)), createdAt = now)
    private suspend fun apply(repo: Repository, action: BenchmarkAction) = repo.actBenchmark(action, repo.current().map { it.id }.toSet())
    private suspend fun ready(repo: Repository): BenchmarkRun {
        repo.saveAssessmentBattery(pack, battery())
        val p = pack.tests.first { it.id == "pushup_120" }
        val run = BenchmarkRun("attempt", p,
            BenchmarkConditions("SYNTHETIC mêmes appuis", warmupDose = 3, battery = BenchmarkBatteryContext("battery", "one")),
            now, BenchmarkPlanning.warmup(p, 3), "reference", warmupClock = clock())
        repo.startBenchmark(run, repo.current().map { it.id }.toSet())
        run.warmup.forEachIndexed { n, step -> apply(repo, BenchmarkAction("w$n", run.id, BenchmarkActionKind.WARMUP_DONE,
            clock((n + 1) * 65_000L), BenchmarkWarmupFact(step.id, now + (n + 1) * 65_000L, step.reps, step.seconds, true))) }
        apply(repo, BenchmarkAction("begin", run.id, BenchmarkActionKind.BEGIN, clock(540_000)))
        return Snapshot(repo.current(), true).liveBenchmark!!
    }
    private suspend fun finish(repo: Repository, run: BenchmarkRun): BenchmarkAction {
        apply(repo, BenchmarkAction("stop", run.id, BenchmarkActionKind.STOP, clock(660_000)))
        val action = BenchmarkAction("save", run.id, BenchmarkActionKind.SAVE, clock(670_000), value = 25.0, seconds = 120.0, reps60 = 15, respected = true)
        apply(repo, action)
        return action
    }
    private fun withRepo(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        restoreOwner.attach(db)
        try { block(Repository(db)) } finally { db.close() }
    }
    @Test fun realResultCorrectionAndRestoreKeepOneCanonicalIdentityAndOneLink() = withRepo { repo ->
        val run = ready(repo)
        val action = finish(repo, run)
        var snapshot = repo.sportSnapshot(pack)
        assertEquals(AssessmentBattery.Status.COMPLETED, snapshot.batteries.single().status)
        val link = snapshot.links.single()
        assertEquals(run.id, link.testId)
        assertEquals(now + 540_000, link.attemptedAt)
        assertEquals(25.0, snapshot.resultsFor("battery").single().result.value, 0.0)
        val saved = repo.backup()
        apply(repo, action)
        assertEquals(saved.entries, repo.backup().entries)
        apply(repo, action.copy(id = "correct", kind = BenchmarkActionKind.CORRECT, value = 24.0, correctionReason = "SYNTHETIC double comptage"))
        snapshot = repo.sportSnapshot(pack)
        assertEquals(24.0, snapshot.resultsFor("battery").single().result.value, 0.0)
        assertEquals(link, snapshot.links.single())
        assertEquals(1, snapshot.input.activities.size)
        assertEquals(1, snapshot.tests.size)
        val backup = repo.backup()
        repo.reset(); repo.restore(Journal.inspect(Codec.json.encodeToString(backup))); repo.restore(Journal.inspect(Codec.json.encodeToString(backup)))
        assertEquals(link, repo.sportSnapshot(pack).links.single())
        assertEquals(1, repo.sportSnapshot(pack).tests.size)
        assertTrue(Journal.validate(repo.backup().entries).isEmpty())
    }
    @Test fun interruptedPreparationRestoresItsContextWithoutAScoreOrCompletedBattery() = withRepo { repo ->
        val run = ready(repo)
        apply(repo, BenchmarkAction("interrupt", run.id, BenchmarkActionKind.INTERRUPT, clock(550_000), note = "SYNTHETIC arrêt choisi"))
        apply(repo, BenchmarkAction("discard", run.id, BenchmarkActionKind.DISCARD, clock(560_000)))
        val backup = repo.backup()
        repo.reset(); repo.restore(Journal.inspect(Codec.json.encodeToString(backup)))
        val snapshot = repo.sportSnapshot(pack)
        assertEquals(BenchmarkBatteryContext("battery", "one"), snapshot.benchmarks.single().conditions.battery)
        assertTrue(snapshot.tests.isEmpty()); assertTrue(snapshot.links.isEmpty())
        assertEquals(AssessmentBattery.Status.PLANNED, snapshot.batteries.single().status)
    }
    @Test fun stoppingTheGroupDuringTheTestNeverDiscardsTheCanonicalMeasurement() = withRepo { repo ->
        val run = ready(repo)
        repo.setAssessmentBatteryStatus("battery", AssessmentBattery.Status.ABANDONED)
        finish(repo, run)
        val snapshot = repo.sportSnapshot(pack)
        assertEquals(25.0, snapshot.tests.single().value, 0.0)
        assertTrue(snapshot.links.isEmpty())
        assertEquals(AssessmentBattery.Status.ABANDONED, snapshot.batteries.single().status)
    }
    @Test fun anAssociationMadeDuringTheEffortCannotEraseItsLaterMeasuredResult() = withRepo { repo ->
        val run = ready(repo)
        repo.recordBatteryResult(pack, "battery", "one", TestResult("other-score", "pushup_120", 12.0, now, true, true))
        finish(repo, run)
        val snapshot = repo.sportSnapshot(pack)
        assertEquals(setOf("other-score", run.id), snapshot.tests.map { it.id }.toSet())
        assertEquals("other-score", snapshot.links.single().testId)
        assertEquals(25.0, snapshot.tests.single { it.id == run.id }.value, 0.0)
        assertEquals(1, snapshot.input.activities.size)
        assertTrue(Journal.validate(repo.backup().entries).isEmpty())
    }
    @Test fun deletedMeasureCanBeRetakenWithoutResurrectingTheOldOne() = withRepo { repo ->
        repo.saveAssessmentBattery(pack, battery())
        val result = TestResult("old", "pushup_120", 12.0, now, true, true)
        repo.recordBatteryResult(pack, "battery", "one", result)
        repo.delete("test", "old")
        assertEquals(1, repo.sportSnapshot(pack).missingResultLinks.size)
        val replacement = result.copy(id = "new", at = now + 86_400_000, value = 13.0)
        repo.recordBatteryResult(pack, "battery", "one", replacement)
        val snapshot = repo.sportSnapshot(pack)
        assertEquals(listOf("new"), snapshot.tests.map { it.id })
        assertEquals("new", snapshot.links.single().testId)
        assertTrue(snapshot.missingResultLinks.isEmpty())
        assertTrue(repo.backup().entries.any { it.entity == "old" && it.deleted })
    }
    @Test fun undoWithAStaleReceiptDoesNotEraseANewResult() = withRepo { repo ->
        val row = repo.saveAssessmentBattery(pack, battery())
        repo.recordBatteryResult(pack, "battery", "one", TestResult("score", "pushup_120", 12.0, now, true, true))
        val before = repo.backup()
        assertTrue(runCatching { repo.undoAssessmentBattery("battery", row.id, null) }.isFailure)
        assertEquals(before.entries, repo.backup().entries)
    }
    @Test fun voluntaryResumeDateSurvivesCanonicalUpdatesAndRestoreWithoutInventingLegacyDates() = withRepo { repo ->
        repo.saveAssessmentBattery(pack, battery())
        assertTrue(repo.sportSnapshot(pack).batteryResumedAt.isEmpty())
        repo.setAssessmentBatteryStatus("battery", AssessmentBattery.Status.PARTIAL)
        repo.setAssessmentBatteryStatus("battery", AssessmentBattery.Status.IN_PROGRESS)
        val resumed = repo.backup().entries.single { it.sourceId == "battery-resume:battery" }.recorded
        assertEquals(resumed, repo.sportSnapshot(pack).batteryResumedAt["battery"])
        val saved = repo.backup()
        repo.reset(); repo.restore(Journal.inspect(Codec.json.encodeToString(saved)))
        assertEquals(resumed, repo.sportSnapshot(pack).batteryResumedAt["battery"])
        assertTrue(repo.sportSnapshot(pack).tests.isEmpty())
        assertTrue(Journal.validate(repo.backup().entries).isEmpty())
    }
    @Test fun aLegacyAttemptHasNoImplicitBatteryContext() {
        val conditions = Codec.json.decodeFromString<BenchmarkConditions>("""{"description":"SYNTHETIC","warmupDose":3}""")
        assertNull(conditions.battery)
        assertFalse(Codec.json.encodeToString(conditions).contains("\"battery\""))
    }

    @Test fun orderedBatteryRecoversAfterTheFinishedAttemptAndRestorationKeepsTheGate() = withRepo { repo ->
        val first = ready(repo)
        val group = battery().copy(items = battery().items + BatteryItem("two", "plank_120", 2, restMinutesBefore = 5))
        repo.saveAssessmentBattery(pack, group)
        finish(repo, first)
        val snapshot = repo.sportSnapshot(pack)
        val actual = snapshot.resultsFor(group.id)
        val completed = BatterySequence.completedAt(actual.single(), snapshot.benchmarks)
        assertTrue(completed >= now + 660_000)
        val p = pack.tests.first { it.id == "plank_120" }
        fun next(at: Long) = BenchmarkRun("second", p,
            BenchmarkConditions("SYNTHETIC", warmupDose = 3, battery = BenchmarkBatteryContext(group.id, "two")),
            at, BenchmarkPlanning.warmup(p, 3), "reference", warmupClock = BenchmarkClock(at, 5000, "synthetic-boot"))
        val backup = repo.backup()
        repo.reset(); repo.restore(Journal.inspect(Codec.json.encodeToString(backup)))
        val tooSoon = next(completed + 299_999)
        assertTrue(runCatching { repo.startBenchmark(tooSoon, repo.current().map { it.id }.toSet()) }.isFailure)
        assertEquals(1, repo.sportSnapshot(pack).tests.size)
        val allowed = next(completed + 300_000)
        repo.startBenchmark(allowed, repo.current().map { it.id }.toSet())
        assertEquals("second", Snapshot(repo.current(), true).liveBenchmark?.id)
        assertEquals(1, repo.sportSnapshot(pack).tests.size)
    }

    @Test fun aLaterTrialCannotStartWhenThePreviousTrialIsMissing() = withRepo { repo ->
        val group = battery().copy(items = battery().items + BatteryItem("two", "plank_120", 2))
        repo.saveAssessmentBattery(pack, group)
        val p = pack.tests.first { it.id == "plank_120" }
        val run = BenchmarkRun("second", p,
            BenchmarkConditions("SYNTHETIC", warmupDose = 3, battery = BenchmarkBatteryContext(group.id, "two")),
            now, BenchmarkPlanning.warmup(p, 3), "reference", warmupClock = clock())
        val before = repo.backup()
        assertTrue(runCatching { repo.startBenchmark(run, repo.current().map { it.id }.toSet()) }.isFailure)
        assertEquals(before.entries, repo.backup().entries)
    }
}
