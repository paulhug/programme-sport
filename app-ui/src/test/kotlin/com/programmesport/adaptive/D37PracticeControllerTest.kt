package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.*
import com.programmesport.chemin.c6.*
import java.time.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Real Room/read-only C4; synthetic personal rows. No provider, classifier execution or native readiness claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class D37PracticeControllerTest {
    private val now = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli()
    private var wall = now
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant(), zone)
        override fun instant(): Instant = Instant.ofEpochMilli(wall)
    }
    private val pack get() = ContentPack.load()
    private val phrase = "Je veux courir 10 km sur route en moins de 50 minutes et réussir un trail de nuit."
    private fun runCase(body: suspend CoroutineScope.(Repository, Goal, PathProject) -> Unit) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "SYNTHETIC-d37-${UUID.randomUUID()}.db"
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            val repo = Repository(db, clock)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
            d37SyntheticRunningReference(repo, pack, now - 172800000)
            val easy = Activity("SYNTHETIC-easy", "run", now - 345600000, "UTC", duration = 2700,
                distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = now - 345600000)))
            repo.put("activity", easy.id, Codec.json.encodeToString(easy), easy.at)
            val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), repo.ambitionFacts(pack))
            val adoption = repo.prepareAmbition(project, 0, pack)
            val gateway = AssistantGateway(clock)
            val receipt = repo.confirmAmbition(adoption, gateway, gateway.approveReviewed(adoption.request, false), pack)
            val goal = repo.readAmbitionPath(receipt.entity, pack).goal
            requireNotNull(goal.heldPath)
            wall = now + 10 // Actual append may record the second Goal head one millisecond later.
            body(repo, goal, CheminProjector.project(AmbitionUnderstanding.understand(phrase), repo.ambitionFacts(pack)))
        } finally { db.close(); context.deleteDatabase(name) }
    }
    private fun choice(candidate: PathSessionCandidate) = PathPlacement.Choice(LocalDate.parse(candidate.envelope!!.civilDay),
        LocalTime.of(20, 17), "UTC", now)
    private fun input(candidate: PathSessionCandidate, complete: Boolean) = D37NightInput("SYNTHETIC-known-route",
        LocalDate.parse(candidate.envelope!!.civilDay), if (complete) NightRehearsal.Checklist(true, true, true, true)
        else NightRehearsal.Checklist(), NightRehearsal.Fatigue.UNKNOWN)

    @Test fun incompleteChecklistCannotIssueConfigurationReviewOrWriteAnyCanonicalFact() = runCase { repo, goal, project ->
        val candidate = project.sessions.first { it.plan.id.startsWith("custom-running-easy-") }
        val before = repo.current()
        var reads = 0
        var receipts = 0
        val controller = D37PracticeController(this, repo, pack, { g, facts -> AmbitionProtocols.selections(g, facts) },
            { facts -> reads++; D37PracticeRuntime("SYNTHETIC-privacy", facts.at, D37PracticeRuntime.Mode.NOT_READ) },
            { receipts++ }, {}, clock)
        try {
            controller.open(goal.id, candidate.id)!!.join()
            assertNull(controller.state.value.errorFr)
            controller.chooseTime(choice(candidate))!!.join()
            assertTrue(controller.state.value.clockResult.toString(), controller.state.value.clockResult is PathPlacement.Result.Ready)
            controller.prepareNight(choice(candidate), input(candidate, false))!!.join()
            assertNotNull(controller.state.value.errorFr)
            assertNull(controller.state.value.action)
            assertNull(controller.confirm())
            assertEquals(before, repo.current())
            assertEquals(0, receipts)
            assertTrue(reads >= 3)
        } finally { controller.dispose() }
    }

    @Test fun unauthorizedClassificationIsRefusedBeforeConfigurationReviewAndNeverDowngradedToNormal() = runCase { repo, goal, project ->
        val candidate = project.sessions.first { it.plan.id.startsWith("custom-running-easy-") }
        val before = repo.current()
        val controller = D37PracticeController(this, repo, pack, { g, facts -> AmbitionProtocols.selections(g, facts) },
            { facts -> D37PracticeRuntime("SYNTHETIC-revoked", facts.at, D37PracticeRuntime.Mode.AUTHORIZED_CLASSIFICATION,
                "SYNTHETIC-classifier", SourceRef("SYNTHETIC-read", "SYNTHETIC-origin", "r1", now - 1),
                D37ShortSleepSignal(now - 1, LocalDate.parse(candidate.envelope!!.civilDay), true, false)) }, {}, {}, clock)
        try {
            controller.open(goal.id, candidate.id)!!.join()
            controller.chooseTime(choice(candidate))!!.join()
            controller.prepareNight(choice(candidate), input(candidate, true))!!.join()
            assertTrue(controller.state.value.errorFr.orEmpty().contains("autorisation"))
            assertNull(controller.state.value.action)
            assertNull(controller.confirm())
            assertEquals(before, repo.current())
        } finally { controller.dispose() }
    }

    @Test fun nonRunningCandidateNeverManufacturesAnEasyOutingOrWritesAnything() = runCase { repo, goal, project ->
        val candidate = project.sessions.first { it.plan.sport != "run" }
        val before = repo.current()
        val controller = D37PracticeController(this, repo, pack, { g, facts -> AmbitionProtocols.selections(g, facts) }, { null }, {}, {}, clock)
        try {
            controller.open(goal.id, candidate.id)!!.join()
            assertTrue(controller.state.value.errorFr.orEmpty().contains("sortie facile"))
            assertNull(controller.state.value.candidate)
            assertNull(controller.confirm())
            assertEquals(before, repo.current())
        } finally { controller.dispose() }
    }

    @Test fun closingAndReopeningTheSurfaceRereadsFactsWithoutKeepingAnyDraftOrReview() = runCase { repo, goal, project ->
        val candidate = project.sessions.first { it.plan.id.startsWith("custom-running-easy-") }
        val before = repo.current()
        var reads = 0
        val controller = D37PracticeController(this, repo, pack, { g, facts -> AmbitionProtocols.selections(g, facts) },
            { facts -> reads++; D37PracticeRuntime("SYNTHETIC-privacy", facts.at, D37PracticeRuntime.Mode.NOT_READ) }, {}, {}, clock)
        try {
            controller.open(goal.id, candidate.id)!!.join()
            controller.chooseTime(choice(candidate))!!.join()
            assertTrue(controller.state.value.clockResult is PathPlacement.Result.Ready)
            controller.close()
            assertNull(controller.state.value.goal)
            assertNull(controller.state.value.clockResult)
            assertNull(controller.state.value.action)
            controller.open(goal.id, candidate.id)!!.join()
            assertEquals(goal.id, controller.state.value.goal?.id)
            assertNull(controller.state.value.clockResult)
            assertNull(controller.state.value.action)
            assertTrue(reads >= 3)
            assertEquals(before, repo.current())
        } finally { controller.dispose() }
    }
    @Test fun completeVoluntaryChecklistPreparesCanonicalConditionsWithoutCreatingASecondSessionOrWritingBeforeConfirmation() = runCase { repo, goal, project ->
        val candidate = project.sessions.first { it.plan.id.startsWith("custom-running-easy-") }
        val before = repo.current()
        var receipts = 0
        val controller = D37PracticeController(this, repo, pack, { g, facts -> AmbitionProtocols.selections(g, facts) },
            { facts -> D37PracticeRuntime("SYNTHETIC-unread-health", facts.at, D37PracticeRuntime.Mode.NOT_READ) },
            { receipts++ }, {}, clock)
        try {
            controller.open(goal.id, candidate.id)!!.join()
            controller.chooseTime(choice(candidate))!!.join()
            controller.prepareNight(choice(candidate), input(candidate, true))!!.join()
            assertNull(controller.state.value.errorFr)
            assertTrue(controller.state.value.report?.applied == true)
            assertEquals(com.programmesport.experience.actions.ActionPhase.PREPARED, controller.state.value.action?.phase)
            assertEquals(before, repo.current())
            assertEquals(0, receipts)
            assertTrue(repo.currentKinds(setOf("session")).isEmpty())
            controller.discardReview()
            assertNull(controller.state.value.action)
            assertNull(controller.confirm())
            assertEquals(before, repo.current())
        } finally { controller.dispose() }
    }

}

/** Existing public Benchmark lifecycle; no orphan score and no altered measurement age. */
internal suspend fun d37SyntheticRunningReference(repo: Repository, pack: Pack, at: Long) {
    val id = "SYNTHETIC-d37-running-reference"
    val protocol = pack.tests.single { it.id == "run_10k" }
    val conditions = BenchmarkConditions("SYNTHETIC route mesurée", warmupDose = 1,
        course = BenchmarkCourse("road", true, true, 300, 390))
    val preparation = 1_080_000L
    val created = at - preparation
    fun clock(wall: Long) = BenchmarkClock(wall, 10_000 + wall - created, "SYNTHETIC-d37-boot")
    val run = BenchmarkRun(id, protocol, conditions, created,
        BenchmarkPlanning.warmup(protocol, conditions.warmupDose, conditions.course),
        "SYNTHETIC-recorded-preparation", warmupClock = clock(created))
    repo.startBenchmark(run, repo.current().map { it.id }.toSet())
    suspend fun apply(action: BenchmarkAction) = repo.actBenchmark(action, repo.current().map { it.id }.toSet())
    var elapsed = 0L
    run.warmup.forEachIndexed { index, step ->
        elapsed += (step.seconds?.toLong() ?: step.reps?.let { it * 3L } ?: 20L) * 1000
        require(elapsed < preparation)
        val current = created + elapsed
        apply(BenchmarkAction("$id-w$index", id, BenchmarkActionKind.WARMUP_DONE, clock(current),
            BenchmarkWarmupFact(step.id, current, step.reps, step.seconds, true, step.distanceM)))
    }
    apply(BenchmarkAction("$id-begin", id, BenchmarkActionKind.BEGIN, clock(at)))
    val stop = at + 3_600_000
    apply(BenchmarkAction("$id-stop", id, BenchmarkActionKind.STOP, clock(stop)))
    apply(BenchmarkAction("$id-save", id, BenchmarkActionKind.SAVE, clock(stop + 1000),
        value = 3600.0, seconds = 3600.0, distanceM = 10000.0, respected = true))
    val backup = repo.backup()
    require(BenchmarkReducer.journalIssues(backup.entries).isEmpty())
    require(Journal.inspect(Codec.json.encodeToString(backup)).entries == backup.entries)
}
