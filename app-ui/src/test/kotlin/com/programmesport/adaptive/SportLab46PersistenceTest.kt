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
class SportLab46PersistenceTest {
    @Test fun firstPullupResultPersistsOnlyTheRepetitionActuallyConfirmed() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val pack = ContentPack.load()
        val now = 1_800_000_000_000L
        val input = SessionOnDemandBridge.input(pack, OnDemandLocalFacts(sessionEquipmentIds = setOf("pullbar")))
        val plan = FirstAssessment.build(pack, input, now,
            FirstAssessment.GripWidth(FirstAssessment.GripCategory.WIDER), FirstAssessment.DeclaredTechnique(true)).plan!!
        var db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            val repo = Repository(db)
            var session = SessionReducer.start("pullup", plan, now, BenchmarkClock(now, now, "boot"))
            repo.start(session, Decision("decision-pullup", now, plan.id, emptyList()))
            var at = now
            var n = 0
            suspend fun apply(kind: ActionKind, result: SetResult? = null) {
                at += 60_000
                val action = Action("a${++n}", session.id, kind, at, at, "boot", result, null)
                assertEquals(SessionCommit.APPLIED, repo.act(action))
                session = SessionReducer.apply(session, action)
            }
            // Synthetic completed warm-up, followed by ONE actually declared pull-up.
            for (warmup in plan.steps.takeWhile { it.block == Block.WARMUP }) {
                repeat(warmup.sets) { index ->
                    val result = SetDraft.seed(warmup, index + 1, null).build("warm-${warmup.id}-$index", at)!!
                    apply(ActionKind.VALIDATE, result)
                    apply(ActionKind.READY)
                }
            }
            val main = plan.steps.first { it.block == Block.MAIN }
            val result = SetDraft.seed(main, 1, null).withReps(1).build("actual-pullup", at)!!
            apply(ActionKind.VALIDATE, result)
            apply(ActionKind.FINISH)
            db.close()
            db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            val saved = Snapshot(Repository(db).current(), true)
            val performed = saved.activities.single().sets.filter { it.block == Block.MAIN }
            assertEquals(1, performed.size)
            assertEquals(1, performed.single().reps)
            assertEquals(LoadKind.BODYWEIGHT, performed.single().load.kind)
            assertTrue(saved.tests.isEmpty())
            assertTrue(saved.sessions.single().plan.reasons.any { it.contains("plus large que les épaules") })
            assertTrue(BenchmarkPlanning(pack, at).errors(pack.tests.first { it.id == "pullup_max" },
                saved.input(pack), emptyList()).isNotEmpty())
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun unknownMachineBecomesOnlyTheExplicitlyEnteredPersistedLoad() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val pack = ContentPack.load()
        val now = 1_800_000_000_000L
        val facts = OnDemandLocalFacts()
        val view = SessionChange.consult(pack, facts, now, SessionKind.STRENGTH, 45, false,
            setOf("chest_press_machine", "lat_machine", "leg_press_machine"))
        val approved = SessionChange.sessionToStart(SessionChange.accept(view, now))!!
        assertNull(SessionChange.startRefusal(pack, facts, view, approved, false))
        val step = approved.plan.steps.first { it.load.kind == LoadKind.EQUIPMENT_UNKNOWN }.copy(sets = 1, rest = 0)
        // Isolate the load boundary with the engine's real exercise/load; no private user data.
        val plan = approved.plan.copy(steps = listOf(step))
        var db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            val repo = Repository(db)
            val start = SessionReducer.start("lab46", plan, now, BenchmarkClock(now, now, "boot"))
            repo.start(start, Decision("d", now, plan.id, emptyList()))
            val draft = SetDraft.seed(step, 1, null).resolveEquipment(pack.equipment)
            assertNull(draft.build("r", now))
            val result = draft.withLoad(12.5).withReps(8).build("r", now + 1000)!!
            assertEquals(SessionCommit.APPLIED, repo.act(Action("a", start.id, ActionKind.VALIDATE,
                now + 1000, now + 1000, "boot", result, null)))
            db.close()
            db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            val saved = Snapshot(Repository(db).current(), true)
            val reopened = saved.sessions.single().actual.single()
            assertEquals(12.5, reopened.load.kg!!, 0.0)
            assertEquals(LoadKind.MACHINE, reopened.load.kind)
            assertEquals(step.load.equipment, reopened.load.equipment)
            assertTrue(saved.equipment.isEmpty())
            assertTrue(saved.goals.isEmpty())
            assertEquals(step.load, saved.sessions.single().plan.steps.single().load)
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
