package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * Parcours du journal sportif sur le dépôt réellement utilisé (Room), puis réouverture du fichier.
 * SQLite de Robolectric (Framework), pas SQLCipher, pas ART, pas un Galaxy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SportJournalJourneyTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val boot = "sport-journal-boot"
    private val start = 1_700_000_000_000L
    private val load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0)
    private val plan = Plan(
        "demo", "Haut du corps (démonstration)", "strength", listOf(
            Step("w", "arm_circle", Block.WARMUP, 1, seconds = 60, rest = 0, instruction = "Tourner les bras.", purpose = "Échauffement"),
            Step("b", "bench", Block.MAIN, 3, reps = 8, load = load, rest = 30, instruction = "Pousser.", purpose = "Travail"),
        ),
    )

    private fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()

    private class Drive(private val repo: Repository, val id: String, private val plan: Plan, private val boot: String) {
        var at = 1_700_000_000_000L
        private var n = 0
        val sets = mutableListOf<SetResult>()
        suspend fun begin() {
            val session = SessionReducer.start(id, plan, at, BenchmarkClock(at, at, boot))
            repo.start(session, Decision("decision-$id", at, plan.id, listOf("Démonstration du journal sportif")))
        }
        suspend fun send(kind: ActionKind, result: SetResult? = null, target: String? = null) {
            at += 1_000
            val action = Action("act-$id-${++n}", id, kind, at, at, boot, result, target)
            assertEquals(SessionCommit.APPLIED, repo.act(action))
        }
        suspend fun validate(step: String, exercise: String, block: Block, ordinal: Int, reps: Int? = null, seconds: Int? = null) {
            val result = SetResult("set-$id-$step-$ordinal", step, exercise, block, ordinal, at, if (reps == null) Load(LoadKind.BODYWEIGHT) else Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), reps, seconds)
            sets += result
            send(ActionKind.VALIDATE, result)
        }
    }

    private fun activities(entries: List<Entry>) =
        entries.filter { it.kind == "activity" && !it.deleted }.map { Codec.json.decodeFromString<Activity>(it.payload) }

    private suspend fun reopen(name: String, check: suspend (Repository) -> Unit) {
        val db = open(name)
        try {
            check(Repository(db))
        } finally {
            db.close()
        }
    }

    @Test fun aFinishedSessionSurvivesReopenAsOneCompletedActivity() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val drive = Drive(Repository(db), "done", plan, boot)
            drive.begin()
            drive.validate("w", "arm_circle", Block.WARMUP, 1, seconds = 60)
            drive.send(ActionKind.READY)
            repeat(3) { i ->
                drive.validate("b", "bench", Block.MAIN, i + 1, reps = 8)
                drive.send(ActionKind.READY)
            }
            drive.send(ActionKind.FINISH)
        } finally {
            db.close()
        }
        reopen(name) { repo ->
            val saved = activities(repo.current())
            assertEquals(listOf("done"), saved.map { it.id })
            assertEquals(ActivityState.COMPLETED, saved.single().state)
            assertEquals(listOf("set-done-w-1", "set-done-b-1", "set-done-b-2", "set-done-b-3"), saved.single().sets.map { it.id })
            assertFalse(saved.single().corrected)
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun anInterruptedSessionKeepsTheValidatedSetsAsPartial() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val drive = Drive(Repository(db), "partial", plan, boot)
            drive.begin()
            drive.validate("w", "arm_circle", Block.WARMUP, 1, seconds = 60)
            drive.send(ActionKind.READY)
            drive.validate("b", "bench", Block.MAIN, 1, reps = 8)
            drive.send(ActionKind.READY)
            drive.validate("b", "bench", Block.MAIN, 2, reps = 8)
            drive.send(ActionKind.ABORT)
        } finally {
            db.close()
        }
        reopen(name) { repo ->
            val saved = activities(repo.current()).single()
            assertEquals(ActivityState.PARTIAL, saved.state)
            assertEquals(listOf("set-partial-w-1", "set-partial-b-1", "set-partial-b-2"), saved.sets.map { it.id })
            assertFalse(ActivityFacts.isCompleted(saved))
            assertTrue(ActivityFacts.setsAreFacts(saved))
            val exposures = ExerciseProgress.exposures(listOf(saved), "bench", saved.at + 86_400_000L)
            assertEquals(listOf("set-partial-b-1", "set-partial-b-2"), exposures.single().sets.map { it.id })
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun anAbandonWithNoSetIsKeptAndDoesNotFeedTheNextPrescription() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val drive = Drive(Repository(db), "abandon", plan, boot)
            drive.begin()
            drive.send(ActionKind.ABORT)
            val demonstrated = Activity(
                "long-run", "run", start - 5 * 86_400_000L, "UTC", duration = 70 * 60L, distanceM = 12_000.0, rpe = 4.0,
                sources = listOf(Source(Origin.MANUAL, "journal", at = start)),
            )
            repoPutRun(Repository(db), demonstrated)
        } finally {
            db.close()
        }
        reopen(name) { repo ->
            val saved = activities(repo.current())
            val abandon = saved.single { it.id == "abandon" }
            assertEquals(ActivityState.ABANDONED, abandon.state)
            assertTrue(abandon.sets.isEmpty())
            assertFalse(ActivityFacts.isObserved(abandon))
            assertTrue(ExerciseProgress.exposures(listOf(abandon), "bench", start + 1).isEmpty())
            val snap = Snapshot(repo.current(), true)
            val goal = Goal("g21", "21 km", "run", "run_21k_seconds", 6300.0, "s", 1.5, start + 70L * 86_400_000L, GoalStatus.ACTIVE, start, start, lowerIsBetter = true)
            val input = snap.input(ContentPack.load()).copy(goals = listOf(goal), settings = Settings(easyPace = 420))
            assertTrue(input.activities.none { it.id == "abandon" })
            assertEquals(listOf("long-run"), input.activities.map { it.id })
            val plan = RunningPrograms.build(ContentPack.load(), input, emptyList(), start).plans.first { it.id.startsWith("custom-running-easy-") }
            assertEquals(70 * 60, plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 })
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun aCorrectionAfterRecordingKeepsTheSameActivityAndMarksItCorrected() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val repo = Repository(db)
            val drive = Drive(repo, "corrected", plan, boot)
            drive.begin()
            drive.validate("w", "arm_circle", Block.WARMUP, 1, seconds = 60)
            drive.send(ActionKind.READY)
            drive.validate("b", "bench", Block.MAIN, 1, reps = 8)
            drive.send(ActionKind.FINISH)
            val original = drive.sets.single { it.id == "set-corrected-b-1" }
            drive.send(ActionKind.EDIT_RESULT, original.copy(reps = 6), original.id)
        } finally {
            db.close()
        }
        reopen(name) { repo ->
            val saved = activities(repo.current())
            assertEquals(1, saved.size)
            assertEquals("corrected", saved.single().id)
            assertEquals(ActivityState.COMPLETED, saved.single().state)
            assertTrue(saved.single().corrected)
            assertEquals(6, saved.single().sets.single { it.exercise == "bench" }.reps)
            assertTrue(saved.single().notes.orEmpty().contains("Résultats corrigés"))
        }
        context.deleteDatabase(name)
        Unit
    }

    @Test fun anOldActivityWithoutTheCorrectedFieldRestoresAndReopensUnchanged() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val other = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val legacy = """{"id":"legacy-walk","sport":"walk","at":$start,"zone":"UTC","sources":[{"origin":"MANUAL","name":"journal antérieur","at":$start}],"state":"COMPLETED"}"""
        val password = "motdepasse-local-uniquement".toCharArray()
        val db = open(name)
        try {
            Repository(db).put("activity", "legacy-walk", legacy, start)
            val backup = Repository(db).backup()
            val encrypted = EncryptedBackup.encrypt(Codec.json.encodeToString(backup).toByteArray(), password)
            val damaged = encrypted.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            assertThrows(Exception::class.java) { EncryptedBackup.decrypt(damaged, password) }
            assertEquals(backup.entries, Repository(db).backup().entries)
            val target = open(other)
            try {
                restoreOwner.attach(target)
                val inspected = Journal.inspect(EncryptedBackup.decrypt(encrypted, password).toString(Charsets.UTF_8))
                val restored=Repository(target)
                val restoreReceipt=restored.restore(inspected)
                assertAuthenticatedRestore(restored,restoreReceipt,inspected.entries,emptyList())
            } finally {
                target.close()
            }
        } finally {
            db.close()
            password.fill('\u0000')
        }
        reopen(other) { repo ->
            val saved = activities(repo.current()).single()
            assertEquals("legacy-walk", saved.id)
            assertEquals(ActivityState.COMPLETED, saved.state)
            assertFalse(saved.corrected)
            assertEquals(1, activities(repo.current()).size)
        }
        context.deleteDatabase(name)
        context.deleteDatabase(other)
        Unit
    }

    @Test fun aLateHealthImportDoesNotRewritePartialOrDuplicateItsSets() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val repo = Repository(db)
            val drive = Drive(repo, "linked", plan, boot)
            drive.begin()
            drive.validate("w", "arm_circle", Block.WARMUP, 1, seconds = 60)
            drive.send(ActionKind.READY)
            drive.validate("b", "bench", Block.MAIN, 1, reps = 8)
            drive.send(ActionKind.ABORT)
            val partial = activities(repo.current()).single()
            assertEquals(ActivityState.PARTIAL, partial.state)
            val incoming = HealthImport.activity(
                "record/late-partial", partial.sport, partial.at, partial.zone,
                (partial.duration ?: 600L).coerceAtLeast(60L), "watch", partial.at, "import tardif",
            )
            val review = HealthImport.review(listOf(incoming), repo.healthSnapshot())
            assertEquals(HealthImportStatus.POSSIBLE_DUPLICATE, review.items.single().status)
            assertEquals(1, repo.importHealth(review, mapOf(incoming.entity to HealthImportChoice(HealthImportAction.LINK, partial.id))))
        } finally {
            db.close()
        }
        reopen(name) { repo ->
            val saved = activities(repo.current())
            assertEquals(listOf("linked"), saved.map { it.id })
            assertEquals(ActivityState.PARTIAL, saved.single().state)
            assertEquals(listOf("set-linked-w-1", "set-linked-b-1"), saved.single().sets.map { it.id })
            assertFalse(saved.single().corrected)
            assertTrue(saved.single().sources.any { it.origin == Origin.IMPORTED })
        }
        context.deleteDatabase(name)
        Unit
    }

    private suspend fun repoPutRun(repo: Repository, activity: Activity) {
        repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
    }
}
