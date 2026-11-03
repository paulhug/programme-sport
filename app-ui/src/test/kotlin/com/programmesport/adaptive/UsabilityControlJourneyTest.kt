package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Action
import com.programmesport.ActionKind
import com.programmesport.Activity
import com.programmesport.ActivityFacts
import com.programmesport.ActivityState
import com.programmesport.BenchmarkClock
import com.programmesport.Block
import com.programmesport.Coach
import com.programmesport.Codec
import com.programmesport.ContentPack
import com.programmesport.Decision
import com.programmesport.Equipment
import com.programmesport.ExerciseGoalSpec
import com.programmesport.Goal
import com.programmesport.GoalMeasure
import com.programmesport.GoalProgram
import com.programmesport.GoalStatus
import com.programmesport.Input
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.LocalDatabase
import com.programmesport.Origin
import com.programmesport.Plan
import com.programmesport.Repository
import com.programmesport.SessionCommit
import com.programmesport.SessionKind
import com.programmesport.SessionOnDemand
import com.programmesport.SessionOnDemandRequest
import com.programmesport.SessionReducer
import com.programmesport.SetResult
import com.programmesport.Settings
import com.programmesport.Source
import com.programmesport.Step
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * Effets persistés des parcours d'entraînement ordinaires.
 * Room en mémoire Robolectric, pas SQLCipher, pas un Galaxy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class UsabilityControlJourneyTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val pack = ContentPack.load()
    private val boot = "usability-boot"
    private val start = 1_800_000_000_000L
    private val chosen = Load(LoadKind.PAIR, 12.5, "db")
    private val plan = Plan(
        "free", "Full Body", "strength", listOf(
            Step("w", "arm_circle", Block.WARMUP, 1, seconds = 60, rest = 0, instruction = "Tourner les bras.", purpose = "Échauffement"),
            Step("d", "db_row", Block.MAIN, 1, reps = 8, load = chosen, rest = 30, instruction = "Tirer.", purpose = "Travail"),
        ),
    )

    private fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()

    private class Drive(private val repo: Repository, val id: String, private val plan: Plan, private val boot: String) {
        var at = 1_800_000_000_000L
        private var n = 0
        suspend fun begin() {
            val session = SessionReducer.start(id, plan, at, BenchmarkClock(at, at, boot))
            repo.start(session, Decision("decision-$id", at, plan.id, listOf("Séance libre commencée")))
        }
        suspend fun send(kind: ActionKind, result: SetResult? = null) {
            at += 1_000
            val action = Action("act-$id-${++n}", id, kind, at, at, boot, result, null)
            assertEquals(SessionCommit.APPLIED, repo.act(action))
        }
        suspend fun validate(step: String, exercise: String, block: Block, ordinal: Int, load: Load, reps: Int? = null, seconds: Int? = null) {
            val result = SetResult("set-$id-$step-$ordinal", step, exercise, block, ordinal, at, load, reps, seconds)
            send(ActionKind.VALIDATE, result)
        }
    }

    private suspend fun reopen(name: String, check: suspend (Repository) -> Unit) {
        val db = open(name)
        try { check(Repository(db)) } finally { db.close() }
    }

    private suspend fun activities(repo: Repository) =
        repo.current().filter { it.kind == "activity" }.map { Codec.json.decodeFromString<Activity>(it.payload) }

    private fun goal(id: String, name: String, priority: Double, run: Boolean) = Goal(
        id, name, if (run) "run" else "pull",
        if (run) "run_21k_seconds" else "exercise_pullup_reps",
        if (run) 6300.0 else 8.0,
        if (run) "s" else "répétitions",
        priority, start + 90L * 86_400_000L, GoalStatus.ACTIVE, start, start,
        lowerIsBetter = run,
        exerciseTarget = if (run) null else ExerciseGoalSpec("pullup", GoalMeasure.REPS),
    )

    @Test fun aBlankProfileRecordsTheLoadThatWasActuallyEntered() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val repo = Repository(db)
            assertTrue(repo.current().none { it.kind == "activity" || it.kind == "session" })
            val drive = Drive(repo, "loaded", plan, boot)
            drive.begin()
            assertTrue(activities(repo).isEmpty())
            drive.validate("w", "arm_circle", Block.WARMUP, 1, Load(LoadKind.BODYWEIGHT), seconds = 60)
            drive.send(ActionKind.READY)
            drive.validate("d", "db_row", Block.MAIN, 1, chosen, reps = 8)
            drive.send(ActionKind.READY)
            drive.send(ActionKind.FINISH)
        } finally { db.close() }
        reopen(name) { repo ->
            val saved = activities(repo).single()
            assertEquals(ActivityState.COMPLETED, saved.state)
            val lifted = saved.sets.single { it.exercise == "db_row" }
            assertEquals(12.5, lifted.load.kg!!, 0.0)
            assertEquals(LoadKind.PAIR, lifted.load.kind)
            assertNotEquals(0.0, lifted.load.kg)
            assertTrue(saved.sets.none { it.load.kg == 0.0 })
            assertEquals(listOf("loaded"), Snapshot(repo.current(), true).input(pack).activities.map { it.id })
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun cancellingBeforeAnySetAddsNoObservedPerformance() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val repo = Repository(db)
            val drive = Drive(repo, "cancel", plan, boot)
            drive.begin()
            assertTrue(repo.current().any { it.kind == "session" && it.entity == "cancel" })
            try {
                repo.deleteWorkout("cancel")
                error("une séance encore ouverte ne se retire pas de l'historique")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains("Terminez ou annulez"))
            }
            drive.send(ActionKind.ABORT)
        } finally { db.close() }
        reopen(name) { repo ->
            val saved = activities(repo).single()
            assertEquals(ActivityState.ABANDONED, saved.state)
            assertTrue(saved.sets.isEmpty())
            assertFalse(ActivityFacts.isObserved(saved))
            assertTrue(Snapshot(repo.current(), true).input(pack).activities.isEmpty())
            assertTrue(saved.sets.none { it.load.kg == 0.0 })
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun aPartialSessionKeepsOnlyTheConfirmedSet() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val two = plan.copy(steps = plan.steps.map { if (it.id == "d") it.copy(sets = 2) else it })
        val db = open(name)
        try {
            val drive = Drive(Repository(db), "partial", two, boot)
            drive.begin()
            drive.validate("w", "arm_circle", Block.WARMUP, 1, Load(LoadKind.BODYWEIGHT), seconds = 60)
            drive.send(ActionKind.READY)
            drive.validate("d", "db_row", Block.MAIN, 1, chosen.copy(kg = 10.0), reps = 8)
            drive.send(ActionKind.ABORT)
        } finally { db.close() }
        reopen(name) { repo ->
            val saved = activities(repo).single()
            assertEquals(ActivityState.PARTIAL, saved.state)
            assertEquals(listOf("set-partial-w-1", "set-partial-d-1"), saved.sets.map { it.id })
            assertEquals(10.0, saved.sets.single { it.exercise == "db_row" }.load.kg!!, 0.0)
            assertTrue(saved.sets.none { it.load.kg == 0.0 })
            assertTrue(ActivityFacts.setsAreFacts(saved))
            assertFalse(ActivityFacts.isCompleted(saved))
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun deletingAnOldGoalKeepsTheJournalAndReleasesTheCoach() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val repo = Repository(db)
            val kept = Activity(
                "real-run", "run", start, "UTC", duration = 50 * 60L, distanceM = 8_000.0,
                sources = listOf(Source(Origin.MANUAL, "journal authentique", at = start)),
            )
            repo.put("activity", kept.id, Codec.json.encodeToString(kept), kept.at)
            repo.put("goal", "km21", Codec.json.encodeToString(goal("km21", "21 km", 1.5, true)), start)
            repo.put("goal", "pullups", Codec.json.encodeToString(goal("pullups", "Mes tractions", 0.5, false)), start)
            val program = GoalProgram("old-beta", "Ancienne bêta", created = start, modified = start, goalOrder = listOf("km21", "pullups"))
            repo.put("goal_program", program.id, Codec.json.encodeToString(program), start)
            repo.updateCoach { it.copy(coachGoalIds = setOf("km21", "pullups"), easyPace = 390) }
            val archived = goal("old", "Essai archivé", 1.0, false).copy(status = GoalStatus.ARCHIVED)
            repo.put("goal", archived.id, Codec.json.encodeToString(archived), start)
            repo.deleteGoal("km21")
        } finally { db.close() }
        reopen(name) { repo ->
            val snap = Snapshot(repo.current(), true)
            assertEquals(listOf("real-run"), snap.activities.map { it.id })
            assertEquals(setOf("pullups", "old"), snap.goals.map { it.id }.toSet())
            assertEquals(setOf("pullups"), snap.settings.coachGoalIds)
            assertEquals(listOf("pullups"), snap.goalPrograms.single().goalOrder)
            assertEquals(listOf("pullups"), Coach.focusedGoals(snap.input(pack)).map { it.id })
            assertEquals(listOf("pullups"), coachRoadmapGoals(snap.input(pack).goals.filter(Coach::active), snap.settings.coachGoalIds!!).map { it.id })
            assertTrue(repo.backup().entries.any { it.kind == "goal" && it.entity == "km21" && it.deleted })
            assertFalse(snap.activities.single().corrected)
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun deletingAProgramDetachesItsGoals() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val repo = Repository(db)
            val attached = goal("pullups", "Mes tractions", 1.0, false).copy(programId = "folder")
            repo.put("goal", attached.id, Codec.json.encodeToString(attached), start)
            val program = GoalProgram("folder", "Classeur", created = start, modified = start, goalOrder = listOf("pullups"))
            repo.put("goal_program", program.id, Codec.json.encodeToString(program), start)
            repo.deleteGoalProgram("folder")
        } finally { db.close() }
        reopen(name) { repo ->
            val snap = Snapshot(repo.current(), true)
            assertTrue(snap.goalPrograms.isEmpty())
            assertEquals("pullups", snap.goals.single().id)
            assertNull(snap.goals.single().programId)
            assertEquals(listOf("pullups"), Coach.focusedGoals(snap.input(pack)).map { it.id })
            assertTrue(repo.backup().entries.any { it.kind == "goal_program" && it.entity == "folder" && it.deleted })
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun deletingAFictionalWorkoutKeepsGoalsAndTheRealJournal() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val repo = Repository(db)
            val drive = Drive(repo, "fiction", plan, boot)
            drive.begin()
            drive.validate("w", "arm_circle", Block.WARMUP, 1, Load(LoadKind.BODYWEIGHT), seconds = 60)
            drive.send(ActionKind.READY)
            drive.validate("d", "db_row", Block.MAIN, 1, Load(LoadKind.PAIR, 0.0, "db"), reps = 8)
            drive.send(ActionKind.READY)
            drive.send(ActionKind.FINISH)
            val kept = Activity(
                "kept", "strength", start - 86_400_000L, "UTC",
                sources = listOf(Source(Origin.MANUAL, "séance réelle", at = start)),
                sets = listOf(SetResult("kept-1", "d", "db_row", Block.MAIN, 1, start - 86_400_000L, chosen, reps = 8)),
            )
            repo.put("activity", kept.id, Codec.json.encodeToString(kept), kept.at)
            repo.put("goal", "pullups", Codec.json.encodeToString(goal("pullups", "Mes tractions", 1.0, false)), start)
            repo.deleteWorkout("fiction")
        } finally { db.close() }
        reopen(name) { repo ->
            val snap = Snapshot(repo.current(), true)
            assertEquals(listOf("kept"), snap.activities.map { it.id })
            assertEquals(12.5, snap.activities.single().sets.single().load.kg!!, 0.0)
            assertEquals(listOf("pullups"), snap.goals.map { it.id })
            assertTrue(snap.sessions.none { it.id == "fiction" })
            val tombstones = repo.backup().entries.filter { it.deleted }
            assertTrue(tombstones.any { it.kind == "activity" && it.entity == "fiction" })
            assertTrue(tombstones.any { it.kind == "session" && it.entity == "fiction" })
            assertTrue(tombstones.none { it.entity == "pullups" || it.entity == "kept" })
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun pullupsStaySelectedWhenA21kGoalAlsoExists() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val repo = Repository(db)
            repo.put("goal", "km21", Codec.json.encodeToString(goal("km21", "21 km", 1.5, true)), start)
            repo.put("goal", "pullups", Codec.json.encodeToString(goal("pullups", "Mes tractions", 0.5, false)), start)
            repo.updateCoach { it.copy(coachGoalIds = setOf("pullups"), easyPace = 420) }
        } finally { db.close() }
        reopen(name) { repo ->
            val snap = Snapshot(repo.current(), true)
            val active = snap.input(pack).goals.filter(Coach::active).sortedWith(compareByDescending<Goal> { it.priority }.thenBy { it.id })
            assertEquals("km21", active.first().id)
            val opened = coachRoadmapGoals(active, snap.settings.coachGoalIds ?: active.map { it.id }.toSet())
            assertEquals(listOf("pullups"), opened.map { it.id })
            assertEquals(listOf("pullups"), Coach.focusedGoals(snap.input(pack)).map { it.id })
            assertEquals(setOf("km21", "pullups"), snap.goals.map { it.id }.toSet())
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun equipmentChoicesNeverTurnAnUnknownLoadIntoZero() {
        val gym = listOf(
            Equipment("db", "Haltères", LoadKind.PAIR, values = listOf(8.0, 10.0, 12.5), confirmed = true),
            Equipment("cable", "Poulie", LoadKind.MACHINE, values = listOf(20.0, 30.0), confirmed = true),
            Equipment("bar20", "Barre", LoadKind.BAR_TOTAL, tare = 20.0, minKg = 20.0, maxKg = 100.0, confirmed = true),
        )
        val input = Input(emptyList(), emptyList(), emptyList(), gym, Settings())
        listOf(20, 45, 90).forEach { minutes ->
            listOf(false, true).forEach { bodyweight ->
                val proposal = SessionOnDemand.propose(
                    pack, input, start,
                    SessionOnDemandRequest(SessionKind.STRENGTH, minutes, bodyweight, emptySet(), start),
                )
                val steps = proposal.plan?.plan?.steps.orEmpty()
                assertTrue("$minutes min, sans matériel=$bodyweight : ${proposal.blockers}", proposal.plan != null || proposal.blockers.isNotEmpty())
                assertTrue(steps.none { it.load.kg == 0.0 })
                if (bodyweight) {
                    steps.filter { it.block == Block.MAIN }.forEach { step ->
                        val required = pack.exercises.find { it.id == step.exercise }?.equipment.orEmpty()
                        assertTrue("${step.exercise} exige $required", required.isEmpty())
                    }
                }
            }
        }
        val equipped = SessionOnDemand.propose(
            pack, input, start, SessionOnDemandRequest(SessionKind.STRENGTH, 45, false, emptySet(), start),
        ).plan!!.plan
        assertTrue(
            "Contrat Mistral : une salle confirmée ne devient pas une séance d'haltères (docs/cursor/CONTRAT-SEANCE-LIBRE-MISTRAL.md)",
            equipped.steps.none { it.load.equipment == "db" },
        )
        assertTrue(SessionKind.entries.none { it.name == "UPPER" || it.name == "LOWER" || it.name == "FULL_BODY" })
    }

    @Test fun restSurvivesReopenWithoutCreatingAnActivity() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val repo = Repository(db)
            val decision = Decision(UUID.randomUUID().toString(), start, null, listOf(DayChoice.REST_REASON))
            repo.put("decision", decision.id, Codec.json.encodeToString(decision), decision.at)
            repo.put("goal", "km21", Codec.json.encodeToString(goal("km21", "21 km", 1.5, true)), start)
        } finally { db.close() }
        reopen(name) { repo ->
            val snap = Snapshot(repo.current(), true)
            assertTrue(snap.activities.isEmpty())
            assertTrue(snap.sessions.isEmpty())
            assertTrue(DayChoice.declined(snap.decisions, snap.activities, start + 1_000))
            assertEquals(listOf("km21"), snap.goals.map { it.id })
            assertTrue(snap.decisions.none { it.deferredPlan != null })
            val resume = Decision(UUID.randomUUID().toString(), start + 2_000, null, listOf(DayChoice.RESUME_REASON))
            repo.put("decision", resume.id, Codec.json.encodeToString(resume), resume.at)
            val after = Snapshot(repo.current(), true)
            assertFalse(DayChoice.declined(after.decisions, after.activities, start + 3_000))
            assertTrue(after.activities.isEmpty())
        }
        context.deleteDatabase(name)
        Unit
    }
}
