package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Codec
import com.programmesport.ContentPack
import com.programmesport.Decision
import com.programmesport.Goal
import com.programmesport.GoalStatus
import com.programmesport.LocalDatabase
import com.programmesport.OnDemandLocalFacts
import com.programmesport.Repository
import com.programmesport.SessionKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * La persistance existante refuse un second départ tant qu'une séance est ouverte.
 * L'échec survient avant l'ajout de la décision : le journal ne garde pas d'écriture partielle.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class OnDemandJournalStartTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun aSecondOpenSessionIsRefusedWithoutAPartialDecisionOrAGoalChange() {
        val pack = ContentPack.load()
        val now = 1_800_000_000_000L
        val goal = Goal(
            "run", "Course", "run", "run_5k_seconds",
            null, "s", 1.0, now + 60 * 86_400_000L, GoalStatus.ACTIVE, now, now,
        )
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = Repository(db)
            val view = SessionChange.consult(pack, OnDemandLocalFacts(goals = listOf(goal)), now, SessionKind.STRENGTH, 45, false)
            val session = SessionChange.sessionToStart(SessionChange.accept(view, now + 1))!!
            runBlocking {
                repo.put("goal", goal.id, Codec.json.encodeToString(goal), now)
                val before = Snapshot(repo.current(), true)
                assertEquals(listOf(goal.id), before.goals.map { it.id })
                assertTrue(before.sessions.isEmpty() && before.decisions.isEmpty() && before.goalPrograms.isEmpty())
                repo.start(
                    session,
                    Decision(
                        "decision-on-demand",
                        session.started,
                        session.plan.id,
                        listOf("Séance à la demande commencée par une action explicite."),
                        applied = true,
                    ),
                )
                val opened = Snapshot(repo.current(), true)
                assertEquals(listOf(session.id), opened.sessions.map { it.id })
                assertEquals("Musculation · Full Body", opened.sessions.single().plan.name)
                assertEquals(session.plan.steps, opened.sessions.single().plan.steps)
                assertEquals(session.initialPlan, opened.sessions.single().initialPlan)
                assertEquals(listOf("decision-on-demand"), opened.decisions.map { it.id })
                assertEquals(listOf(goal.id), opened.goals.map { it.id })
                assertEquals(goal.priority, opened.goals.single().priority, 0.0)
                assertTrue(opened.goalPrograms.isEmpty())
                var thrown: Throwable? = null
                try {
                    repo.start(
                        session.copy(id = session.id + "-bis"),
                        Decision("decision-bis", session.started + 1, session.plan.id, listOf("second départ"), applied = true),
                    )
                } catch (caught: Throwable) {
                    thrown = caught
                }
                val text = generateSequence(thrown) { it.cause }.joinToString(" | ") { "${it?.javaClass?.simpleName}: ${it?.message}" }
                assertTrue(text, text.contains("Une séance est déjà en cours"))
                val after = Snapshot(repo.current(), true)
                assertEquals(listOf(session.id), after.sessions.map { it.id })
                assertEquals(listOf("decision-on-demand"), after.decisions.map { it.id })
                assertEquals(before.goals, after.goals)
                assertTrue(after.goalPrograms.isEmpty())
            }
        } finally {
            db.close()
        }
    }
}
