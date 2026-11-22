package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.*
import com.programmesport.chemin.c6.*
import com.programmesport.experience.actions.ActionPhase
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.cancelAndJoin
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Real conditions/C7/placement P4 transactions. No fabricated event identity or Health grant. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class D37PlacementTransactionTest {
    private class Live {
        var wall = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli()
        var available = true
        var reads = 0
        var advanceOnRead = 0L
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant(), zone)
            override fun instant(): Instant = Instant.ofEpochMilli(wall)
        }
        fun read(@Suppress("UNUSED_PARAMETER") facts: PathFacts): D37PracticeRuntime? {
            reads++
            wall += advanceOnRead
            return if (!available) null else D37PracticeRuntime("SYNTHETIC:sleep-not-read", wall, D37PracticeRuntime.Mode.NOT_READ)
        }
    }
    private data class Fixture(val repo: Repository, val pack: Pack, val live: Live, val goalId: String,
        val scope: CoroutineScope, val context: Context, val databaseName: String) {
        suspend fun current(): Pair<HeldPathRead, PathProject> {
            val read = repo.readAmbitionPath(goalId, pack)
            return read to CheminProjector.project(AmbitionUnderstanding.understand(read.goal.name), read.facts,
                AmbitionProtocols.selections(read.goal, read.facts))
        }
        suspend fun configureNight() {
            val (_, project) = current()
            val candidate = project.sessions.firstOrNull { it.plan.id.startsWith("custom-running-easy-") }
                ?: error("Actual requirements=${project.requirements}; sessions=${project.sessions.map { it.plan.id }}; reasons=${project.reasonsFr}")
            val day = LocalDate.parse(candidate.envelope!!.civilDay)
            val choice = PathPlacement.Choice(day, LocalTime.of(20, 17), "UTC", live.wall)
            var receipt: ActionReceipt? = null
            val controller = D37PracticeController(scope, repo, pack, AmbitionProtocols::selections,
                { it.practiceRuntime }, { receipt = it }, {}, live.clock)
            try {
                controller.open(goalId, candidate.id)!!.join()
                assertNull(controller.state.value.errorFr)
                controller.chooseTime(choice)!!.join()
                assertTrue(controller.state.value.clockResult.toString(), controller.state.value.clockResult is PathPlacement.Result.Ready)
                val before = repo.backup()
                controller.prepareNight(choice, D37NightInput("SYNTHETIC-known-loop", day,
                    NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.UNKNOWN))!!.join()
                assertEquals(controller.state.value.errorFr, ActionPhase.PREPARED, controller.state.value.action?.phase)
                assertEquals("Preparation is read only", before, repo.backup())
                controller.confirm()!!.join()
                assertEquals(controller.state.value.errorFr, ActionPhase.DONE, controller.state.value.action?.phase)
                assertNotNull(receipt)
            } finally { controller.dispose() }
            live.wall += 10
        }
        suspend fun configureDescent() {
            val (_, project) = current()
            val candidate = project.sessions.firstOrNull { it.plan.id.startsWith("custom-running-easy-") }
                ?: error("Actual requirements=${project.requirements}; sessions=${project.sessions.map { it.plan.id }}; reasons=${project.reasonsFr}")
            val day = LocalDate.parse(candidate.envelope!!.civilDay)
            val choice = PathPlacement.Choice(day, LocalTime.of(20, 17), "UTC", live.wall)
            val segment = candidate.plan.steps.first { it.block == Block.MAIN && it.exercise == "run" }
            val controller = D37PracticeController(scope, repo, pack, AmbitionProtocols::selections,
                { it.practiceRuntime }, {}, {}, live.clock)
            try {
                controller.open(goalId, candidate.id)!!.join()
                assertNull(controller.state.value.errorFr)
                assertTrue(controller.state.value.kinds.toString(), D37PracticeKind.TECHNICAL_DESCENT in controller.state.value.kinds)
                controller.chooseTime(choice)!!.join()
                val before = repo.backup()
                controller.prepareDescent(choice, D37TechnicalDescentInput(segment.id, "SYNTHETIC-marked-dry-route",
                    TechnicalDescent.TerrainStage.DRY_ROLLING, false))!!.join()
                assertEquals(controller.state.value.errorFr, ActionPhase.PREPARED, controller.state.value.action?.phase)
                assertEquals(before, repo.backup())
                controller.confirm()!!.join()
                assertEquals(controller.state.value.errorFr, ActionPhase.DONE, controller.state.value.action?.phase)
            } finally { controller.dispose() }
            live.wall += 10
        }
        suspend fun adoptPractice(): ActionReceipt {
            val review = repo.preparePathDecision(goalId, PathDecision.ADOPT, pack)
            val gateway = AssistantGateway(live.clock)
            val receipt = repo.confirmPathDecision(review, gateway, gateway.approveReviewed(review.request, false), pack)
            live.wall += 10 // Follow the actual immutable metadata head, not a future fixed-clock head.
            return receipt
        }
        suspend fun ready(kind: D37PracticeMarkers.Kind = D37PracticeMarkers.Kind.NIGHT_REHEARSAL): Pair<PathProject, PathPlacement.Review> {
            val (read, project) = current()
            val candidate = project.sessions.single { c -> c.plan.steps.any {
                D37PracticeMarkers.read(it.id)?.kind == kind
            } }
            val declaration = requireNotNull(read.goal.ambitionConfiguration).choices.single { D37PracticeDeclaration.validChoice(it) }
            val start = declaration.conditions.getValue("start_at")!!.toLong()
            val civil = Instant.ofEpochMilli(start).atZone(ZoneOffset.UTC)
            val choice = PathPlacement.Choice(civil.toLocalDate(), civil.toLocalTime(), "UTC", live.wall)
            val result = PathPlacement.prepare(project, read.facts, candidate.id, choice, repo.current().map { it.id }.sorted())
            assertTrue(result.toString(), result is PathPlacement.Result.Ready)
            return project to (result as PathPlacement.Result.Ready).review
        }
    }
    private fun runCase(phrase: String = "Je veux courir 10 km sur route en moins de 50 minutes et réussir un trail de nuit.",
        body: suspend Fixture.() -> Unit) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = ShortFixtureDatabaseNames.next(context)
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            val live = Live()
            val repo = Repository(db, live.clock, live::read)
            val pack = ContentPack.load()
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), live.wall)
            d37SyntheticRunningReference(repo, pack, live.wall - 172800000)
            val easy = Activity("SYNTHETIC-easy", "run", live.wall - 345600000, "UTC", duration = 2700,
                distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = live.wall - 345600000)))
            repo.put("activity", easy.id, Codec.json.encodeToString(easy), easy.at)
            val initial = CheminProjector.project(AmbitionUnderstanding.understand(phrase), repo.ambitionFacts(pack))
            val adoption = repo.prepareAmbition(initial, 0, pack)
            val gateway = AssistantGateway(live.clock)
            val receipt = repo.confirmAmbition(adoption, gateway, gateway.approveReviewed(adoption.request, false), pack)
            live.wall += 10
            Fixture(repo, pack, live, receipt.entity, this, context, name).body()
        } finally {
            // dispose() annule les observateurs Room sans les attendre : fermer la base pendant leur dernière requête
            // la fait échouer (« connection pool has been closed »). On attend leur arrêt réel avant de fermer.
            coroutineContext[kotlinx.coroutines.Job]!!.children.toList().forEach { it.cancelAndJoin() }
            db.close(); context.deleteDatabase(name)
        }
    }

    @Test fun realConditionsAndC7AdoptionReopenThenPlaceOneExactActivityAndUndo() = runCase {
        val beforeActivities = repo.currentKinds(setOf("activity"))
        val beforeEvidence = repo.currentKinds(setOf("test", "observation", "session"))
        configureNight()
        adoptPractice()
        assertEquals(beforeActivities, repo.currentKinds(setOf("activity")))
        val (project, ready) = ready()
        var receipt: ActionReceipt? = null
        val controller = AmbitionPlacementController(scope, repo, pack, { receipt = it }, {}, live.clock)
        try {
            controller.open(goalId, ready.candidate.id)!!.join()
            assertNull(controller.state.value.errorFr)
            controller.prepare(ready.candidate.id, ready.choice.civilDate, ready.choice.localTime, "UTC")!!.join()
            assertEquals(controller.state.value.errorFr, ActionPhase.PREPARED, controller.state.value.action?.phase)
            assertEquals(beforeActivities, repo.currentKinds(setOf("activity")))
            controller.confirm()!!.join()
            assertEquals(controller.state.value.errorFr, ActionPhase.DONE, controller.state.value.action?.phase)
            val added = repo.currentKinds(setOf("activity")).filter { row -> beforeActivities.none { it.id == row.id } }
            assertEquals(1, added.size)
            val activity = Codec.json.decodeFromString<Activity>(added.single().payload)
            assertEquals(ActivityState.PLANNED, activity.state)
            assertEquals(ready.startAt, activity.at)
            assertEquals(ready.candidate.plan.steps, activity.targets)
            assertEquals(project.sessions.single { it.id == ready.candidate.id }.plan.steps, activity.targets)
            assertEquals(beforeEvidence, repo.currentKinds(setOf("test", "observation", "session")))
            val db2 = Room.databaseBuilder(context, LocalDatabase::class.java, databaseName).build()
            try {
                val reopened = Repository(db2, live.clock, live::read)
                assertEquals(activity, Codec.json.decodeFromString<Activity>(reopened.currentKinds(setOf("activity")).single { it.entity == activity.id }.payload))
                assertEquals(repo.readAmbitionPath(goalId, pack).current, reopened.readAmbitionPath(goalId, pack).current)
            } finally { db2.close() }
            val undo = requireNotNull(receipt).undo
            live.wall += 7_999 // Still inside the real eight-second canonical undo window.
            repo.undoJournalChange(undo)
            assertEquals(beforeActivities, repo.currentKinds(setOf("activity")))
            assertNull(controller.confirm())
        } finally { controller.dispose() }
    }

    @Test fun declaredTechnicalDescentAlsoReplaysThroughC7AndOneCanonicalPlacement() = runCase(
        "Je veux courir 10 km sur route en moins de 50 minutes et réussir les descentes techniques en trail.") {
        val beforeActivities = repo.currentKinds(setOf("activity"))
        val evidence = repo.currentKinds(setOf("test", "observation", "session"))
        configureDescent(); adoptPractice()
        val (_, ready) = ready(D37PracticeMarkers.Kind.TECHNICAL_DESCENT)
        assertTrue(ready.candidate.plan.steps.any { D37PracticeMarkers.read(it.id)?.kind == D37PracticeMarkers.Kind.TECHNICAL_DESCENT })
        val draft = repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack, practiceReview = ready)
        assertEquals(beforeActivities, repo.currentKinds(setOf("activity")))
        val gateway = AssistantGateway(live.clock)
        val receipt = repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
        val added = repo.currentKinds(setOf("activity")).filter { row -> beforeActivities.none { it.id == row.id } }
        assertEquals(1, added.size)
        val activity = Codec.json.decodeFromString<Activity>(added.single().payload)
        assertEquals(ActivityState.PLANNED, activity.state)
        assertEquals(ready.startAt, activity.at)
        assertEquals(ready.candidate.plan.steps, activity.targets)
        assertEquals(evidence, repo.currentKinds(setOf("test", "observation", "session")))
        repo.undoJournalChange(receipt.undo)
        assertEquals(beforeActivities, repo.currentKinds(setOf("activity")))
    }

    @Test fun aRealLiveCheckAdvancingTheClockCannotBackdateTheNewHeldDocument() = runCase {
        configureNight()
        live.advanceOnRead = 3 // A real live check completes after the initial read clock.
        adoptPractice()
        val read = repo.readAmbitionPath(goalId, pack)
        val held = requireNotNull(read.goal.heldPath)
        assertTrue(requireNotNull(read.current).at <= held.adoptedAt)
        assertTrue(requireNotNull(read.current).at <= held.lastDecision.at)
    }

    @Test fun missingRuntimeOrMissingPlacementReviewCannotCreateAnyActivity() = runCase {
        configureNight(); adoptPractice()
        val (_, ready) = ready()
        val before = repo.backup()
        assertTrue(runCatching { repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack) }.isFailure)
        assertEquals(before, repo.backup())
        live.available = false
        assertTrue(runCatching { repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack, practiceReview = ready) }.isFailure)
        assertEquals(before, repo.backup())
    }

    @Test fun runtimeRevokedAfterPlacementReviewIsRecheckedInsideTheSingleUseTransaction() = runCase {
        configureNight(); adoptPractice()
        val (_, ready) = ready()
        val draft = repo.prepareAction(CapabilityValue.WeekPlan(ready.adoption), pack = pack, practiceReview = ready)
        val before = repo.backup()
        val revision = repo.ambitionRevision()
        val reads = live.reads
        val gateway = AssistantGateway(live.clock)
        val permit = gateway.approveReviewed(draft.request, false)
        live.available = false // No journal head changed: the live check itself must reject.
        assertTrue(runCatching { repo.confirmAction(draft, gateway, permit) }.isFailure)
        assertTrue(live.reads > reads)
        assertEquals(revision, repo.ambitionRevision())
        assertEquals(before, repo.backup())
        live.available = true
        assertTrue("Consumed permit never revives", runCatching { repo.confirmAction(draft, gateway, permit) }.isFailure)
        assertEquals(before, repo.backup())
    }

    @Test fun runtimeRevokedAfterC7ReviewCannotPersistANewNightDocument() = runCase {
        configureNight()
        val review = repo.preparePathDecision(goalId, PathDecision.ADOPT, pack)
        val before = repo.backup()
        val gateway = AssistantGateway(live.clock)
        live.available = false
        assertTrue(runCatching { repo.confirmPathDecision(review, gateway, gateway.approveReviewed(review.request, false), pack) }.isFailure)
        assertEquals(before, repo.backup())
    }
}
