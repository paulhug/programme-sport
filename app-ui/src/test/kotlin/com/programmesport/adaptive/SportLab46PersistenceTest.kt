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
    @Test fun unknownMachineBecomesOnlyTheExplicitlyEnteredPersistedLoad() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "lab46-${UUID.randomUUID()}.db"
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
