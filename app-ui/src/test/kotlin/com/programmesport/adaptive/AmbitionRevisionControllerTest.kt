package com.programmesport.adaptive

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c7.JournalFingerprint
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.ambition.AmbitionRevisionStage
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Actual repository/P4 and both host controllers; declared SYNTHETIC completed activities, no model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionRevisionControllerTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: LocalDatabase
    private lateinit var repo: Repository
    private lateinit var scope: CoroutineScope
    // One civil-day clock for facts, P4 permits and both controllers; 20:17 stays future.
    private val clock = Clock.fixed(Instant.parse("2026-11-03T08:00:00Z"), ZoneOffset.UTC)
    private val pack = ContentPack.load()
    private val receipts = mutableListOf<ActionReceipt>()
    private val errors = mutableListOf<String>()
    private lateinit var revision: AmbitionRevisionController
    private lateinit var placement: AmbitionPlacementController

    @Before fun ready() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        repo = Repository(db, clock)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        revision = AmbitionRevisionController(scope, repo, pack, AmbitionRevisionBinding::scene, receipts::add, errors::add, clock)
        placement = AmbitionPlacementController(scope, repo, pack, receipts::add, errors::add, clock)
        compose.setContent { MaterialTheme { Text("SYNTHETIC · contrôleurs de chemin et de placement réels") } }
    }
    @After fun close() {
        compose.runOnIdle { revision.close(); placement.dispose(); scope.cancel() }
        compose.repositoryFixture { db.close() }
    }

    private fun adoptedRun(): Goal = compose.repositoryFixture {
        val now = clock.millis()
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = "UTC",
            weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
        pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
        val protocol = pack.tests.single { it.id == "run_10k" }
        val reference = TestResult("SYNTHETIC-c7-reference", protocol.id, 3600.0, now - 2 * 86_400_000L,
            true, true, context = "standardized", version = protocol.version, attempt = "SYNTHETIC-c7-reference",
            conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0,
            distanceM = 10000.0, lowerIsBetter = true)
        repo.put("test", reference.id, Codec.json.encodeToString(reference), reference.at)
        val easy = Activity("SYNTHETIC-c7-prior-run", "run", now - 4 * 86_400_000L, "UTC", duration = 2700,
            distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · réalisé", at = now - 4 * 86_400_000L)))
        repo.saveActivity(easy)
        val project = CheminProjector.project(AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes."), repo.ambitionFacts(pack))
        val checked = repo.prepareAmbition(project, 0, pack)
        val gateway = AssistantGateway(clock)
        val receipt = repo.confirmAmbition(checked, gateway, gateway.approveReviewed(checked.request, false), pack)
        repo.readAmbitionPath(receipt.entity, pack).goal.also { assertNotNull(it.heldPath) }
    }
    private fun openRevision(goal: Goal) {
        compose.runOnIdle { revision.open(goal.id) }
        compose.awaitOrDump("fresh revision controller read", 20_000) { !revision.busy.value && (revision.presentation.value != null || revision.errorFr.value != null) }
        assertNull(revision.errorFr.value, revision.errorFr.value)
    }
    private fun openPlacement(goal: Goal) {
        compose.runOnIdle { placement.open(goal.id) }
        compose.awaitOrDump("fresh placement controller read", 20_000) { !placement.state.value.busy }
    }
    private fun completed(sport: String, id: String): Activity {
        val at = clock.millis() - 3_600_000L
        return Activity(id, sport, at, "UTC", duration = if (sport == "run") 2700 else 600,
            distanceM = if (sport == "run") 6000.0 else 700.0, rpe = 4.0,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · activité terminée déclarée", at = at)))
    }

    private fun contentDiff(goalId: String): String = compose.repositoryFixture {
        val read = repo.readAmbitionPath(goalId, pack)
        val held = requireNotNull(read.current)
        val fresh = CheminProjector.project(AmbitionUnderstanding.understand(read.goal.name), read.facts,
            com.programmesport.chemin.c6.AmbitionProtocols.selections(read.goal, pack))
        held.sessions.joinToString("; ") { old ->
            val possible = fresh.sessions.filter { it.methodId == old.methodId && it.plan.id == old.plan.id }
            val next = possible.firstOrNull { it.envelope?.civilDay == old.envelope?.civilDay } ?: possible.firstOrNull()
            "${old.plan.id}: exists=${next != null}, plan=${old.plan == next?.plan}, steps=${old.plan.steps == next?.plan?.steps}, sources=${old.sources == next?.sources}, envelope=${old.envelope} -> ${next?.envelope}"
        }
    }

    @Test fun prescriptionDiagnosticKeepsItsIdentityInTheEngineButNotInTheDisplayedRevision() {
        val original = adoptedRun()
        val read = compose.repositoryFixture { repo.readAmbitionPath(original.id, pack) }
        val sessionId = "SYNTHETIC-internal-session-identity"
        val diagnostic = "$sessionId : prescription, méthode, exigences ou sources différentes des offres recalculées des solveurs autorisés."
        val assessment = com.programmesport.chemin.c7.PathRevisionEngine.Assessment(null,
            com.programmesport.chemin.c7.PathRevisionKind.UNAVAILABLE, listOf(diagnostic), listOf(diagnostic))
        val scene = AmbitionRevisionBinding.scene(read, null, assessment)
        assertEquals(AmbitionRevisionStage.UNAVAILABLE, scene.stage)
        assertFalse(scene.canPrepareAdoption)
        assertEquals("Cette séance a changé : relis la proposition.", scene.noticeFr)
        assertTrue(scene.limitsFr.contains("Cette séance a changé : relis la proposition."))
        assertFalse(scene.limitsFr.any { sessionId in it })
        assertEquals(listOf(diagnostic), assessment.criticFindings)
    }

    @Test fun isolatedCompletedActivityHasAnExplicitP4ReconfirmationThenAllowsTheNextExactPlacement() {
        val original = adoptedRun()
        openPlacement(original)
        assertNull(placement.state.value.errorFr, placement.state.value.errorFr)
        assertTrue(placement.state.value.project!!.sessions.isNotEmpty())
        val before = compose.repositoryFixture { repo.readAmbitionPath(original.id, pack) }
        val walk = completed("walk", "SYNTHETIC-c7-one-walk")
        compose.repositoryFixture { repo.saveActivity(walk) }
        openRevision(original)
        assertEquals(AmbitionRevisionStage.CURRENT, revision.presentation.value!!.stage)
        val after = compose.repositoryFixture { repo.readAmbitionPath(original.id, pack) }
        assertNotEquals(JournalFingerprint.of(before.before!!), JournalFingerprint.of(after.facts.journal))
        fun outsideNormalizedActivity(j: SelfJournal) = j.copy(input = j.input.copy(activities = emptyList()),
            entries = j.entries.filterNot { it.kind in setOf("activity", "raw_activity") })
        assertEquals("No non-activity business fact changed; only canonical activity and its linked raw source were appended.",
            JournalFingerprint.of(outsideNormalizedActivity(before.before!!)),
            JournalFingerprint.of(outsideNormalizedActivity(after.facts.journal)))
        val newRaw = after.facts.journal.entries.filter { it.kind == "raw_activity" && it.entity in
            after.facts.journal.input.activities.single { activity -> activity.id == walk.id }.rawObservationIds }
        assertEquals(1, newRaw.size)
        assertEquals(walk.id, Codec.json.decodeFromString<RawActivityObservation>(newRaw.single().payload).activity.id)
        openPlacement(original)
        assertNotNull("Fresh facts must not silently replace the held baseline.", placement.state.value.errorFr)
        assertTrue("STABLE after a harmless completion needs a real decision: stage=${revision.presentation.value!!.stage}, limits=${revision.presentation.value!!.limitsFr}, C4=${contentDiff(original.id)}",
            revision.presentation.value!!.canPrepareReconfirmation)
        val criticalBefore = compose.repositoryFixture { repo.currentKinds(setOf("activity", "test", "session")) }
        compose.runOnIdle { revision.prepareReconfirmation() }
        compose.awaitOrDump("reconfirmation P4 prepared", 20_000) { !revision.busy.value && revision.action.value != null }
        assertEquals(revision.errorFr.value, ActionPhase.PREPARED, revision.action.value!!.phase)
        assertEquals(original, compose.repositoryFixture { repo.readAmbitionPath(original.id, pack).goal })
        compose.runOnIdle { revision.confirm() }
        compose.awaitOrDump("reconfirmation committed", 20_000) { revision.action.value?.phase == ActionPhase.DONE || revision.action.value?.phase == ActionPhase.REFUSED }
        assertEquals(revision.errorFr.value, ActionPhase.DONE, revision.action.value!!.phase)
        val renewed = compose.repositoryFixture { repo.readAmbitionPath(original.id, pack) }
        assertEquals(PathDecision.RECONFIRM_CURRENT, renewed.lastDecision!!.decision)
        assertEquals(original.copy(heldPath = renewed.goal.heldPath), renewed.goal)
        assertEquals(before.current!!.sessions.map { it.plan.steps }, renewed.current!!.sessions.map { it.plan.steps })
        assertEquals(criticalBefore, compose.repositoryFixture { repo.currentKinds(setOf("activity", "test", "session")) })
        openPlacement(renewed.goal)
        assertNull(placement.state.value.errorFr, placement.state.value.errorFr)
        val candidate = placement.state.value.project!!.sessions.first { it.plan.steps.none { step -> step.hard } }
        val envelope = candidate.envelope!!
        val chosenDate = LocalDate.parse(envelope.civilDay)
        val chosenTime = LocalTime.of(20, 17)
        assertTrue("The explicit fixture choice must be in the future, without bypassing the past guard.",
            chosenDate.atTime(chosenTime).atZone(java.time.ZoneId.of(envelope.zoneId)).toInstant().isAfter(clock.instant()))
        compose.runOnIdle { placement.prepare(candidate.id, chosenDate, chosenTime, envelope.zoneId) }
        compose.awaitOrDump("next exact placement P4", 20_000) { !placement.state.value.busy }
        assertEquals(placement.state.value.errorFr, ActionPhase.PREPARED, placement.state.value.action?.phase)
        assertTrue(compose.repositoryFixture { repo.currentKinds(setOf("activity")).map { Codec.json.decodeFromString<Activity>(it.payload) }.none { it.state == ActivityState.PLANNED } })
        compose.runOnIdle { placement.confirm() }
        compose.awaitOrDump("one next planned activity", 20_000) { placement.state.value.action?.phase in setOf(ActionPhase.DONE, ActionPhase.REFUSED) }
        assertEquals(placement.state.value.errorFr, ActionPhase.DONE, placement.state.value.action?.phase)
        val planned = compose.repositoryFixture { repo.currentKinds(setOf("activity")).map { Codec.json.decodeFromString<Activity>(it.payload) }.single { it.state == ActivityState.PLANNED } }
        assertEquals(candidate.plan.steps, planned.targets)
        val canonicalWalk = compose.repositoryFixture { repo.activity(walk.id) }
        assertEquals(walk.copy(rawObservationIds = canonicalWalk!!.rawObservationIds), canonicalWalk)
        // A genuine P4 booking is a dated planning fact, not performance or an implicit held-path update.
        openRevision(renewed.goal)
        assertTrue("A canonical PLANNED booking must not strand the next placement: stage=${revision.presentation.value!!.stage}, limits=${revision.presentation.value!!.limitsFr}",
            revision.presentation.value!!.canPrepareAdoption || revision.presentation.value!!.canPrepareReconfirmation)
    }

    @Test fun oneRelevantCompletedRunCannotLeaveBothAQualifiedRevisionAndReconfirmationUnavailable() {
        val goal = adoptedRun()
        val run = completed("run", "SYNTHETIC-c7-one-relevant-run")
        compose.repositoryFixture { repo.saveActivity(run) }
        openRevision(goal)
        val scene = revision.presentation.value!!
        assertTrue("Actual controller dead end after one completed run: stage=${scene.stage}, limits=${scene.limitsFr}, errors=$errors, C4=${contentDiff(goal.id)}",
            scene.canPrepareAdoption || scene.canPrepareReconfirmation)
        assertTrue(compose.repositoryFixture { repo.currentKinds(setOf("activity")).map { Codec.json.decodeFromString<Activity>(it.payload) }.none { it.state == ActivityState.PLANNED } })
        assertNull(revision.action.value)
    }
    @Test fun aReceiptPresentationFailureCannotTurnACommittedDecisionIntoARefusal() {
        val goal = adoptedRun()
        compose.repositoryFixture { repo.saveActivity(completed("walk", "SYNTHETIC-c7-receipt-walk")) }
        compose.runOnIdle {
            revision.close()
            revision = AmbitionRevisionController(scope, repo, pack, AmbitionRevisionBinding::scene,
                { throw IllegalStateException("SYNTHETIC receipt display failure") }, errors::add, clock)
        }
        openRevision(goal)
        assertTrue(revision.presentation.value!!.canPrepareReconfirmation)
        compose.runOnIdle { revision.prepareReconfirmation() }
        compose.awaitOrDump("receipt failure case prepared", 20_000) { revision.action.value?.phase == ActionPhase.PREPARED }
        compose.runOnIdle { revision.confirm() }
        compose.awaitOrDump("committed decision stays done", 20_000) { revision.action.value?.phase in setOf(ActionPhase.DONE, ActionPhase.REFUSED) }
        assertEquals(ActionPhase.DONE, revision.action.value!!.phase)
        assertEquals(goal.id, revision.decidedGoalId.value)
        assertEquals(PathDecision.RECONFIRM_CURRENT, compose.repositoryFixture { repo.readAmbitionPath(goal.id, pack).lastDecision!!.decision })
        assertTrue(errors.any { it.contains("enregistrée") })
    }

}
