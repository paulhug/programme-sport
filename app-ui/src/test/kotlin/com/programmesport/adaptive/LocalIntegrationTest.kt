package com.programmesport.adaptive

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35, 36], application = TestSportApplication::class)
class LocalIntegrationTest {
    private val context
        get() = ApplicationProvider.getApplicationContext<Context>()

    private val clock = Clock.fixed(Instant.parse("2026-09-15T12:00:00Z"), ZoneOffset.UTC)

    private fun activity(id: String) =
        Activity(
            id,
            "run",
            clock.millis(),
            "UTC",
            duration = 1200,
            sources = listOf(Source(Origin.MANUAL, "test", at = clock.millis())),
        )

    @Test
    fun exportResetRestoreReplaysTheExactDatabase() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db, clock)
        try {
            val a = activity("a")
            repo.put("activity", "a", Codec.json.encodeToString(a))
            repo.put("activity", "a", Codec.json.encodeToString(a.copy(duration = 1500)))
            val before = repo.backup()
            assertEquals(2, before.entries.size)
            assertEquals(1, repo.visible.first().size)
            val checked = Journal.inspect(Codec.json.encodeToString(before))
            repo.reset()
            assertTrue(repo.visible.first().isEmpty())
            repo.restore(checked)
            assertEquals(before, repo.backup())
            assertEquals(1, repo.visible.first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun failedRestoreLeavesTheDatabaseUntouched() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db, clock)
        try {
            repo.put("activity", "a", Codec.json.encodeToString(activity("a")))
            val before = repo.backup()
            try {
                repo.restore(before.copy(schema = 999))
                fail("Invalid version accepted")
            } catch (_: IllegalArgumentException) {}
            assertEquals(before, repo.backup())
        } finally {
            db.close()
        }
    }

    @Test
    fun completedSessionAndActivityArePersistedTogether() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db, clock)
        try {
            val s = SessionReducer.start("s", ContentPack.load().templates.first(), clock.millis())
            repo.start(s, Decision("d", clock.millis(), s.plan.id, emptyList(), applied = true))
            val a = Action("a", "s", ActionKind.ABORT, clock.millis() + 1000, 1000, "boot")
            repo.act(a)
            repo.act(a)
            val visible = repo.visible.first()
            assertEquals(1, visible.count { it.kind == "activity" })
            assertEquals(1, visible.count { it.kind == "session" })
        } finally {
            db.close()
        }
    }

    @Test
    fun immediatelyResumingUsesTheCommittedPauseAndRetriesDoNotAppendEvents() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db, clock)
        try {
            val s = SessionReducer.start("s", ContentPack.load().templates.first(), clock.millis())
            repo.start(s, Decision("d", clock.millis(), s.plan.id, emptyList()))
            val pause =
                Action("pause", s.id, ActionKind.PAUSE, clock.millis() + 1000, 1000, "boot")
            val resume =
                Action("resume", s.id, ActionKind.RESUME, clock.millis() + 2000, 2000, "boot")

            repo.act(pause)
            val pausedJournal = repo.backup()
            val duplicatePause =
                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking { repo.act(pause.copy(id = "pause-again")) }
                }
            assertEquals("La séance est déjà en pause.", duplicatePause.message)
            assertEquals(pausedJournal, repo.backup())

            repo.act(resume)
            val resumedJournal = repo.backup()
            repo.act(resume)

            val resumed = Snapshot(repo.current(), true).live!!
            assertEquals(Stage.WARMUP, resumed.stage)
            assertNull(resumed.previous)
            assertTrue("pause" in resumed.actions)
            assertTrue("resume" in resumed.actions)
            assertEquals(resumedJournal, repo.backup())
        } finally {
            db.close()
        }
    }

    @Test
    fun aPainSignalPausesTheLiveSessionInTheSameTransaction() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db, clock)
        try {
            val s = SessionReducer.start("s", ContentPack.load().templates.first(), clock.millis())
            repo.start(s, Decision("d", clock.millis(), s.plan.id, emptyList(), applied = true))
            val p = Pain("p", "genou", "gauche", 5, clock.millis(), "effort", setOf("no_run"))
            repo.put("pain", "p", Codec.json.encodeToString(p))
            assertEquals(Stage.PAUSED, Snapshot(repo.visible.first()).live!!.stage)
        } finally {
            db.close()
        }
    }

    @Test
    fun aChangeBetweenValidationAndCommitCannotWriteASessionOrDecision() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db, clock)
        try {
            val pack = ContentPack.load()
            val equipment = pack.equipment.first { it.id == "bar20" }.copy(confirmed = true)
            for (change in listOf("equipment", "pain", "deleted-reference")) {
                repo.reset()
                repo.put("activity", "reference", Codec.json.encodeToString(activity("reference")))
                repo.put("equipment", equipment.id, Codec.json.encodeToString(equipment))
                val checked = repo.current().map { it.id }.toSet()
                when (change) {
                    "equipment" ->
                        repo.put(
                            "equipment",
                            equipment.id,
                            Codec.json.encodeToString(equipment.copy(confirmed = false)),
                        )
                    "pain" ->
                        repo.put(
                            "pain",
                            "pain",
                            Codec.json.encodeToString(
                                Pain(
                                    "pain",
                                    "genou",
                                    "gauche",
                                    5,
                                    clock.millis(),
                                    "effort",
                                    setOf("no_run"),
                                )
                            ),
                        )
                    else -> repo.delete("activity", "reference")
                }
                val beforeAttempt = repo.backup()
                val session = SessionReducer.start("new", pack.templates.first(), clock.millis())
                val decision =
                    Decision("new-decision", clock.millis(), session.plan.id, emptyList())
                try {
                    repo.start(session, decision, checked)
                    fail("Stale validation accepted after $change")
                } catch (e: IllegalArgumentException) {
                    assertTrue(e.message.orEmpty().contains("journal a changé"))
                }
                assertEquals("Rejected start must write nothing", beforeAttempt, repo.backup())
                assertEquals(repo.visible.first().toSet(), repo.current().toSet())
                if (change == "deleted-reference") {
                    // A new validation against the committed revisions can start normally.
                    repo.start(session, decision, repo.current().map { it.id }.toSet())
                    assertEquals(1, repo.current().count { it.kind == "session" })
                    assertEquals(1, repo.current().count { it.kind == "decision" })
                }
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun repeatedImportedSourceCreatesOnlyOneEvent() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db, clock)
        try {
            repo.put(
                "activity",
                "a",
                Codec.json.encodeToString(activity("a")),
                source = "provider",
                sourceId = "one",
            )
            repo.put(
                "activity",
                "b",
                Codec.json.encodeToString(activity("b")),
                source = "provider",
                sourceId = "one",
            )
            assertEquals(1, repo.backup().entries.size)
        } finally {
            db.close()
        }
    }

    @Test
    fun bothLegacyVersionsMigrateWithoutLosingHistory() = runBlocking {
        for (version in listOf(1, 2)) {
            val name = "migration-$version.db"
            context.deleteDatabase(name)
            val file = context.getDatabasePath(name)
            file.parentFile!!.mkdirs()
            val old = SQLiteDatabase.openOrCreateDatabase(file, null)
            old.execSQL(
                "CREATE TABLE journal (id TEXT NOT NULL PRIMARY KEY,entity TEXT NOT NULL,kind TEXT NOT NULL,at INTEGER NOT NULL,recorded INTEGER NOT NULL,zone TEXT NOT NULL,payload TEXT NOT NULL,supersedes TEXT,deleted INTEGER NOT NULL)"
            )
            if (version == 2) {
                old.execSQL("ALTER TABLE journal ADD COLUMN source TEXT NOT NULL DEFAULT 'manual'")
                old.execSQL("ALTER TABLE journal ADD COLUMN sourceId TEXT")
                old.execSQL("ALTER TABLE journal ADD COLUMN dedupe TEXT")
                old.execSQL("CREATE UNIQUE INDEX index_journal_dedupe ON journal(dedupe)")
            }
            old.execSQL(
                "INSERT INTO journal(id,entity,kind,at,recorded,zone,payload,deleted) VALUES (?,?,?,?,?,?,?,?)",
                arrayOf<Any>(
                    "e",
                    "a",
                    "activity",
                    clock.millis(),
                    clock.millis(),
                    "UTC",
                    Codec.json.encodeToString(activity("a")),
                    0,
                ),
            )
            old.version = version
            old.close()
            val db =
                Room.databaseBuilder(context, LocalDatabase::class.java, name)
                    .addMigrations(
                        LocalDatabase.MIGRATION_1_2,
                        LocalDatabase.MIGRATION_2_3,
                        LocalDatabase.MIGRATION_3_4,
                        LocalDatabase.MIGRATION_4_5,
                        LocalDatabase.MIGRATION_5_6,
                        LocalDatabase.MIGRATION_6_7,
                        LocalDatabase.MIGRATION_7_8,
                        LocalDatabase.MIGRATION_8_9,
                        LocalDatabase.MIGRATION_9_10,
                        LocalDatabase.MIGRATION_10_11,
                        LocalDatabase.MIGRATION_11_12,
                        LocalDatabase.MIGRATION_12_13,
                        LocalDatabase.MIGRATION_13_14,
                        LocalDatabase.MIGRATION_14_15,
                        LocalDatabase.MIGRATION_15_16,
                    LocalDatabase.MIGRATION_16_17,
                    LocalDatabase.MIGRATION_17_18,
                    )
                    .build()
            try {
                assertEquals("a", Repository(db, clock).visible.first().single().entity)
            } finally {
                db.close()
                context.deleteDatabase(name)
            }
        }
    }
}
