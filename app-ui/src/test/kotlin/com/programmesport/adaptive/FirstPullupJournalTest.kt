package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.training.SetDraft
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class FirstPullupJournalTest {
    @Test fun ordinaryJournalReopensWithoutInventingThenRetainsTheActuallyCompletedReference() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val pack = ContentPack.load()
        var at = 1_800_000_000_000L
        val input = SessionOnDemandBridge.input(pack, OnDemandLocalFacts(sessionEquipmentIds = setOf("pullbar")))
        val plan = FirstAssessment.build(pack, input, at,
            FirstAssessment.GripWidth(FirstAssessment.GripCategory.SHOULDER), FirstAssessment.DeclaredTechnique(true)).plan!!
        var db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            var repo = Repository(db)
            var session = SessionReducer.start("first-pullup", plan, at, BenchmarkClock(at, at, "boot"))
            repo.start(session, Decision("decision", at, plan.id, emptyList()))
            db.close()
            db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            repo = Repository(db)
            val interrupted = Snapshot(repo.current(), true)
            assertTrue(interrupted.activities.isEmpty())
            assertTrue(interrupted.tests.isEmpty())
            assertTrue(interrupted.sessions.single().actual.isEmpty())
            assertNull(interrupted.sessions.single().finished)
            var n = 0
            suspend fun act(kind: ActionKind, result: SetResult? = null) {
                at += 60_000
                val action = Action("a${++n}", session.id, kind, at, at, "boot", result, null)
                assertEquals(SessionCommit.APPLIED, repo.act(action))
                session = SessionReducer.apply(session, action)
            }
            for (step in plan.steps) repeat(step.sets) { index ->
                val draft = SetDraft.seed(step, index + 1, null)
                val declared = if (step.block == Block.MAIN) draft.withRir(3).withTechnique(true).withRealRest(120) else draft
                val result = declared.build("r${step.id}-$index", at)!!
                act(ActionKind.VALIDATE, result)
                act(ActionKind.READY)
            }
            act(ActionKind.FINISH)
            db.close()
            db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            val saved = Snapshot(Repository(db).current(), true)
            val reading = FirstPullupFeedback.read(pack, saved.input(pack), saved.sessions.single(), at)
            assertEquals(4, reading.repetitions)
            assertTrue(reading.retained)
            assertTrue(saved.tests.isEmpty())
            assertEquals(session.id, saved.activities.single().sources.single().recordId)
            assertEquals(Origin.MANUAL, saved.activities.single().sources.single().origin)
            assertEquals(plan.steps.size, saved.sessions.single().plan.steps.size)
            assertTrue(saved.equipment.isEmpty())
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
