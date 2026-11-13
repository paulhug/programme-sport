package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class CorrectionIntegrationTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @Test
    fun editingAClosedSessionRevisesItsActivityAndRestoresWithBothRawVersions() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    LocalDatabase::class.java,
                )
                .build()
        val repo = Repository(db)
        try {
            val p = ContentPack.load().templates.first()
            val step = p.steps.first { it.block == Block.MAIN }
            val fact =
                SetResult(
                    "r",
                    step.id,
                    step.exercise,
                    step.block,
                    1,
                    2000,
                    step.load,
                    reps = 6,
                    rir = 4,
                    techniqueOk = true,
                    perSide = step.perSide,
                )
            val session = SessionReducer.start("s", p, 1000).copy(actual = listOf(fact))
            repo.start(session, Decision("d", 1000, p.id, emptyList()))
            repo.act(Action("end", "s", ActionKind.ABORT, 3000, 3000, "b"))
            val before = Snapshot(repo.visible.first(), true)
            val action =
                Action(
                    "edit",
                    "s",
                    ActionKind.EDIT_RESULT,
                    4000,
                    4000,
                    "b",
                    fact.copy(reps = 8, rir = null),
                    fact.id,
                )
            repo.act(action)
            val backup = repo.backup()
            repo.act(action)
            assertEquals(backup.entries, repo.backup().entries)
            val after = Snapshot(repo.visible.first(), true)
            assertEquals(1, after.activities.size)
            assertEquals(8, after.activities.single().sets.single().reps)
            assertNull(after.activities.single().sets.single().rir)
            assertEquals(before.activities.single().duration, after.activities.single().duration)
            assertEquals(before.sessions.single().finished, after.sessions.single().finished)
            val versions =
                backup.entries
                    .filter { it.kind == "activity" }
                    .map { Codec.json.decodeFromString<Activity>(it.payload).sets.single().reps }
            assertEquals(listOf(6, 8), versions)
            assertTrue(Journal.validate(backup.entries).isEmpty())
            repo.reset()
            restoreOwner.attach(db)
            repo.restore(backup)
            assertEquals(after.entries, repo.visible.first())
        } finally {
            db.close()
        }
    }

    @Test
    fun sameDateRecordsKeepTheirOrderAcrossRestoreAndPagination() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    LocalDatabase::class.java,
                )
                .build()
        try {
            val repo =
                Repository(
                    db,
                    java.time.Clock.fixed(
                        java.time.Instant.ofEpochMilli(100000),
                        java.time.ZoneOffset.UTC,
                    ),
                )
            listOf("z", "a", "m", "b", "y").forEach { id ->
                val activity = Activity(id, "walk", 1000, "UTC", duration = 120, sources = emptyList())
                repo.put(
                    "activity",
                    id,
                    Codec.json.encodeToString(Activity.serializer(), activity),
                    1000,
                )
            }
            val before = repo.current()
            val expectedIds = before.map { it.entity }
            val pages = (0..2).flatMap { page -> repo.historyPage(page * 2, 2).map { it.id } }
            assertEquals(expectedIds, pages)
            val backup = repo.backup()
            repo.reset()
            restoreOwner.attach(db)
            repo.restore(backup)
            assertEquals(before, repo.current())
            assertEquals(
                expectedIds,
                (0..2).flatMap { page -> repo.historyPage(page * 2, 2).map { it.id } },
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun completedResetRemovesItsActivityAtomicallyAndBackupKeepsTheCorrection() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    LocalDatabase::class.java,
                )
                .build()
        val repo =
            Repository(
                db,
                java.time.Clock.fixed(
                    java.time.Instant.ofEpochMilli(100000),
                    java.time.ZoneOffset.UTC,
                ),
            )
        try {
            val p = ContentPack.load().templates.first()
            val s = SessionReducer.start("s", p, 1000)
            val step = p.steps.first()
            repo.start(s, Decision("d", 1000, p.id, emptyList(), applied = true))
            repo.act(
                Action(
                    "v",
                    "s",
                    ActionKind.VALIDATE,
                    2000,
                    2000,
                    "b",
                    SetResult(
                        "r",
                        step.id,
                        step.exercise,
                        step.block,
                        1,
                        2000,
                        step.load,
                        seconds = 123,
                    ),
                )
            )
            repo.act(Action("f", "s", ActionKind.ABORT, 3000, 3000, "b"))
            assertEquals(1, repo.visible.first().count { it.kind == "activity" })
            val a = Action("reset", "s", ActionKind.RESET_SESSION, 4000, 4000, "b")
            repo.act(a)
            val once = repo.backup()
            repo.act(a)
            assertEquals(once, repo.backup())
            val visible = Snapshot(repo.visible.first(), true)
            assertTrue(visible.activities.isEmpty())
            assertNotNull(visible.live)
            assertTrue(visible.live!!.actual.isEmpty())
            assertEquals(Stage.PAUSED, visible.live!!.stage)
            assertTrue(once.entries.any { it.kind == "activity" && it.deleted })
            assertTrue(Journal.validate(once.entries).isEmpty())
            repo.reset()
            restoreOwner.attach(db)
            repo.restore(once)
            assertEquals(visible.entries, repo.visible.first())
        } finally {
            db.close()
        }
    }

    @Test
    fun resettingAnotherClosedSessionCannotCreateTwoLiveSessions() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    LocalDatabase::class.java,
                )
                .build()
        val repo =
            Repository(
                db,
                java.time.Clock.fixed(
                    java.time.Instant.ofEpochMilli(100000),
                    java.time.ZoneOffset.UTC,
                ),
            )
        try {
            val p = ContentPack.load().templates.first()
            repo.start(
                SessionReducer.start("old", p, 1000),
                Decision("d", 1000, p.id, emptyList(), applied = true),
            )
            repo.act(Action("f", "old", ActionKind.ABORT, 2000, 2000, "b"))
            repo.start(
                SessionReducer.start("current", p, 3000),
                Decision("d2", 3000, p.id, emptyList(), applied = true),
            )
            val before = repo.backup()
            var rejected = false
            try {
                repo.act(Action("r", "old", ActionKind.RESET_SESSION, 4000, 4000, "b"))
            } catch (e: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(before, repo.backup())
        } finally {
            db.close()
        }
    }

    @Test
    fun gpxAndroidParserRoundTripsWithoutConnectingSegmentsAndPersistsAsRouteOnly() = runBlocking {
        val xml =
            "<gpx version=\"1.1\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><name>Test public Paris</name><trkseg><trkpt lat=\"48.86\" lon=\"2.35\"/><trkpt lat=\"48.87\" lon=\"2.35\"/></trkseg><trkseg><trkpt lat=\"48.88\" lon=\"2.35\"/><trkpt lat=\"48.89\" lon=\"2.35\"/></trkseg></trk></gpx>"
        val route = GpxImport.parse(xml.toByteArray(), 1000).single()
        val back = GpxImport.parse(RouteMath.gpx(route).toByteArray(), 2000).single()
        assertEquals(route.segments, back.segments)
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    LocalDatabase::class.java,
                )
                .build()
        val repo =
            Repository(
                db,
                java.time.Clock.fixed(
                    java.time.Instant.ofEpochMilli(100000),
                    java.time.ZoneOffset.UTC,
                ),
            )
        try {
            repo.put("route", route.id, Codec.json.encodeToString(RunningRoute.serializer(), route))
            val snapshot = Snapshot(repo.visible.first(), true)
            assertEquals(listOf(route), snapshot.routes)
            assertTrue(snapshot.activities.isEmpty())
        } finally {
            db.close()
        }
    }
}
