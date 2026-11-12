package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.PathPlacement
import com.programmesport.experience.actions.ActionPhase
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionPlacementControllerTest {
    private val pack get() = ContentPack.load()
    private val phrase = "Je veux courir 10 km sur route en moins de 50 minutes."
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private var now = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli()
    private val clock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
        override fun instant() = Instant.ofEpochMilli(now)
    }
    private fun settings(zone: String = "UTC", budget: Map<Int, Int>? = (1..7).associateWith { 180 }) =
        Settings(easyPace = 390, timeZoneId = zone, weeklyMinutes = budget, windows = listOf("00:00", "23:59"))
    private fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
    private fun test(at: Long = now, settings: Settings = settings(),
        body: suspend CoroutineScope.(Repository, LocalDatabase, Goal, String) -> Unit) = runBlocking {
        now = at
        // Each method owns a private Robolectric directory. Keep the real on-disk fixture
        // short enough for native SQLite, including its journal/WAL files, on Windows.
        val name = "p.db"
        val db = open(name)
        try {
            val repo = Repository(db, clock)
            repo.put("settings", "preferences", Codec.json.encodeToString(settings), now)
            val protocol = pack.tests.single { it.id == "run_10k" }
            val reference = TestResult("SYNTHETIC-test", protocol.id, 3600.0, now - 2 * 86_400_000L, true, true,
                context = "standardized", version = protocol.version, attempt = "SYNTHETIC-test",
                conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                    course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
            repo.put("test", reference.id, Codec.json.encodeToString(reference), reference.at)
            val easy = Activity("SYNTHETIC-easy", "run", now - 4 * 86_400_000L, "UTC", duration = 2700,
                distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = now - 4 * 86_400_000L)))
            repo.put("activity", easy.id, Codec.json.encodeToString(easy), easy.at)
            pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), repo.ambitionFacts(pack, now))
            val goal = AmbitionAdoption.goal(project, 0, now)
            repo.createGoals(listOf(goal))
            body(repo, db, goal, name)
        } finally { db.close(); context.deleteDatabase(name) }
    }
    private fun candidate(controller: AmbitionPlacementController) = requireNotNull(controller.state.value.project)
        .sessions.first { it.plan.sport == "run" && it.plan.steps.none { step -> step.hard } }
    private suspend fun choose(controller: AmbitionPlacementController, candidate: PathSessionCandidate = candidate(controller),
        time: String = "10:17", offset: Int? = null) {
        val envelope = requireNotNull(candidate.envelope)
        controller.prepare(candidate.id, LocalDate.parse(envelope.civilDay), LocalTime.parse(time), envelope.zoneId, offset)!!.join()
    }
    private suspend fun planned(repo: Repository) = repo.currentKinds(setOf("activity"))
        .map { Codec.json.decodeFromString<Activity>(it.payload) }.filter { it.state == ActivityState.PLANNED }

    @Test fun explicitP4ValidationWritesOneExactPrescriptionAndReopensWithCanonicalUndo() = test { repo, db, goal, name ->
        val turn = AssistantTurn("SYNTHETIC-turn", "SYNTHETIC-conversation", now, "SYNTHETIC question", "SYNTHETIC answer", "fixture")
        repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn), turn.at)
        val before = repo.current()
        val receipts = mutableListOf<ActionReceipt>(); val errors = mutableListOf<String>()
        val controller = AmbitionPlacementController(this, repo, pack, receipts::add, errors::add, clock)
        try {
            controller.open(goal.id)!!.join()
            val chosen = candidate(controller)
            choose(controller, chosen)
            assertEquals(emptyList<String>(), errors)
            assertTrue(controller.state.value.reviewCurrent)
            assertEquals(ActionPhase.PREPARED, controller.state.value.action!!.phase)
            assertEquals(before, repo.current())
            assertTrue(receipts.isEmpty())
            val ready = controller.state.value.result as PathPlacement.Result.Ready
            assertEquals("10:17", ready.review.choice.localTime.toString())
            assertEquals(repo.current().map { it.id }.sorted(), ready.review.adoption.journalRevisions)
            assertTrue(ready.review.adoption.journalRevisions.contains(before.single { it.kind == "assistant_turn" }.id))
            val exactTargets = Codec.json.encodeToString(chosen.plan.steps)
            controller.confirm()!!.join()
            assertEquals(1, receipts.size)
            assertEquals(ActionPhase.DONE, controller.state.value.action!!.phase)
            assertNull(controller.confirm())
            val activity = planned(repo).single()
            assertEquals(ready.review.startAt, activity.at)
            assertEquals(exactTargets, Codec.json.encodeToString(activity.targets))
            assertEquals(chosen.plan.steps, activity.targets)
            assertTrue(activity.sets.isEmpty())
            assertEquals(activity.targets, WeekActions.adoptedPlan(activity).steps)
            assertTrue(repo.currentKinds(setOf("session")).isEmpty())
            assertEquals(before, repo.current().filterNot { it.kind == "activity" && it.entity == activity.id })
            assertEquals(8, repo.undoSecondsLeft(receipts.single().undo))
            controller.dispose(); db.close()
            val reopened = open(name)
            try {
                val canonical = Repository(reopened, clock)
                assertEquals(activity, planned(canonical).single())
                now += 7_999
                canonical.undoJournalChange(receipts.single().undo)
                assertTrue(planned(canonical).isEmpty())
                val removed = canonical.backup().entries.last { it.kind == "activity" && it.entity == activity.id }
                assertTrue(removed.deleted)
                assertEquals(receipts.single().revision, removed.supersedes)
                assertEquals(before, canonical.current())
            } finally { reopened.close() }
        } finally { controller.dispose() }
    }

    @Test fun sourceRevisionChangesInvalidateTheVisibleReviewAndNeverWrite() = test { repo, _, goal, _ ->
        val receipts = mutableListOf<ActionReceipt>()
        val controller = AmbitionPlacementController(this, repo, pack, receipts::add, {}, clock)
        try {
            controller.open(goal.id)!!.join(); choose(controller)
            assertTrue(controller.state.value.reviewCurrent)
            repo.put("settings", "preferences", Codec.json.encodeToString(settings().copy(theme = "light")), now)
            val changed = repo.current()
            withTimeout(10_000) { controller.state.first { !it.reviewCurrent } }
            assertNull(controller.confirm())
            assertEquals(PathPlacement.Code.STALE_SNAPSHOT, (controller.state.value.result as PathPlacement.Result.Rejected).code)
            assertTrue(planned(repo).isEmpty()); assertTrue(receipts.isEmpty())
            assertEquals(changed, repo.current())
            controller.open(goal.id)!!.join(); choose(controller)
            repo.setGoalStatus(goal.id, GoalStatus.PAUSED)
            controller.confirm()?.join()
            assertTrue(planned(repo).isEmpty()); assertTrue(receipts.isEmpty())
        } finally { controller.dispose() }
    }

    @Test fun dismissalCloseAndExpiredChoiceDoNotCarryAuthorityIntoAnotherPreview() = test { repo, _, goal, _ ->
        val receipts = mutableListOf<ActionReceipt>()
        val controller = AmbitionPlacementController(this, repo, pack, receipts::add, {}, clock)
        try {
            val before = repo.current()
            controller.open(goal.id)!!.join(); choose(controller)
            controller.dismissReview()
            assertNull(controller.confirm()); assertEquals(before, repo.current())
            controller.close()
            controller.open(goal.id)!!.join(); choose(controller)
            now += com.programmesport.chemin.c6.AmbitionAdoption.REVIEW_MILLIS + 1 // V1.1 : délai de revue porté à 15 min
            controller.confirm()!!.join()
            assertFalse(controller.state.value.reviewCurrent)
            assertEquals(ActionPhase.REFUSED, controller.state.value.action!!.phase)
            assertTrue(planned(repo).isEmpty()); assertTrue(receipts.isEmpty())
            assertEquals(before, repo.current())
        } finally { controller.dispose() }
    }

    @Test fun aForgedDisplayedCandidateIsNeverSubstitutedWithAFreshDose() = test { repo, _, goal, _ ->
        val controller = AmbitionPlacementController(this, repo, pack, {}, {}, clock)
        try {
            controller.open(goal.id)!!.join()
            val project = requireNotNull(controller.state.value.project)
            val selected = candidate(controller)
            @Suppress("UNCHECKED_CAST")
            val sessions = project.sessions as MutableList<PathSessionCandidate>
            sessions[sessions.indexOf(selected)] = selected.copy(plan = selected.plan.copy(steps = selected.plan.steps.map { it.copy(sets = 999) }))
            val before = repo.current()
            choose(controller, selected)
            assertEquals(PathPlacement.Code.STALE_SNAPSHOT, (controller.state.value.result as PathPlacement.Result.Rejected).code)
            assertFalse(controller.state.value.reviewCurrent); assertNull(controller.confirm())
            assertEquals(before, repo.current())
        } finally { controller.dispose() }
    }

    @Test fun rollbackFromCanonicalP4ConsumesTheControllerReviewWithoutPartialWrites() = test { repo, db, goal, _ ->
        val receipts = mutableListOf<ActionReceipt>()
        val controller = AmbitionPlacementController(this, repo, pack, receipts::add, {}, clock)
        try {
            controller.open(goal.id)!!.join(); choose(controller)
            val before = repo.current()
            val id = (controller.state.value.result as PathPlacement.Result.Ready).review.adoption.activities.single().id
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER synthetic_placement_failure BEFORE INSERT ON journal WHEN NEW.entity='$id' BEGIN SELECT RAISE(ABORT,'synthetic placement failure'); END")
            controller.confirm()!!.join()
            assertEquals(before, repo.current()); assertTrue(receipts.isEmpty())
            assertEquals(ActionPhase.REFUSED, controller.state.value.action!!.phase)
            db.openHelper.writableDatabase.execSQL("DROP TRIGGER synthetic_placement_failure")
            assertNull(controller.confirm()); assertTrue(planned(repo).isEmpty())
        } finally { controller.dispose() }
    }

    @Test fun autumnOverlapExposesBothInstantsAndOnlyAnExplicitOffsetCanReachP4() = test(
        at = OffsetDateTime.parse("2026-10-25T00:00:00+02:00").toInstant().toEpochMilli(),
        settings = settings("Europe/Paris"),
    ) { repo, _, goal, _ ->
        val receipts = mutableListOf<ActionReceipt>()
        val controller = AmbitionPlacementController(this, repo, pack, receipts::add, {}, clock)
        try {
            controller.open(goal.id)!!.join()
            val selected = candidate(controller)
            val before = repo.current()
            choose(controller, selected, "02:30")
            val rejected = controller.state.value.result as PathPlacement.Result.Rejected
            assertEquals(PathPlacement.Code.DST_OVERLAP, rejected.code)
            assertEquals(2, rejected.candidateInstants.size)
            assertNull(controller.confirm()); assertEquals(before, repo.current())
            choose(controller, selected, "02:30", 3600)
            assertTrue(controller.state.value.reviewCurrent)
            val ready = controller.state.value.result as PathPlacement.Result.Ready
            assertEquals(rejected.candidateInstants.last(), ready.review.startAt)
            assertEquals(3600, ready.review.choice.offsetSeconds)
            // The human P4 label identifies the explicitly chosen repeated-hour occurrence.
            assertTrue(controller.state.value.action!!.changes.any {
                it.afterFr.contains("02:30") && it.afterFr.contains("après le changement d’heure")
            })
            controller.confirm()!!.join()
            assertEquals(1, receipts.size)
            val activity = planned(repo).single()
            assertEquals(3600, Instant.ofEpochMilli(activity.at).atZone(ZoneId.of(activity.zone)).offset.totalSeconds)
            assertEquals(selected.plan.steps, activity.targets)
        } finally { controller.dispose() }
    }

    @Test fun springGapAndUnknownDailyBudgetStayReadOnly() {
        test(at = OffsetDateTime.parse("2026-03-29T00:00:00+01:00").toInstant().toEpochMilli(), settings = settings("Europe/Paris")) { repo, _, goal, _ ->
            val controller = AmbitionPlacementController(this, repo, pack, {}, {}, clock)
            try {
                controller.open(goal.id)!!.join(); choose(controller, time = "02:30")
                assertEquals(PathPlacement.Code.DST_GAP, (controller.state.value.result as PathPlacement.Result.Rejected).code)
                assertFalse(controller.state.value.reviewCurrent); assertNull(controller.confirm()); assertTrue(planned(repo).isEmpty())
            } finally { controller.dispose() }
        }
        test(at = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli(), settings = settings(budget = null)) { repo, _, goal, _ ->
            val controller = AmbitionPlacementController(this, repo, pack, {}, {}, clock)
            try {
                controller.open(goal.id)!!.join(); choose(controller)
                assertEquals(PathPlacement.Code.MISSING_BUDGET, (controller.state.value.result as PathPlacement.Result.Rejected).code)
                assertFalse(controller.state.value.reviewCurrent); assertNull(controller.confirm()); assertTrue(planned(repo).isEmpty())
            } finally { controller.dispose() }
        }
    }
}
