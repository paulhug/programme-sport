package com.programmesport.adaptive

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.journal.ActivityOutcome
import com.programmesport.experience.progress.ProgressPeriod
import com.programmesport.experience.progress.ProgressInputs
import com.programmesport.experience.progress.ProgressUniverse
import com.programmesport.experience.today.Trajectory
import com.programmesport.experience.training.TrainingHome
import com.programmesport.experience.training.TrainingHomeInputs
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * Le journal affiché lit les activités réellement écrites dans Room (LocalStore), rouvertes,
 * puis composées. SQLite de Robolectric, pas SQLCipher, pas un Galaxy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class JournalScreenLocalStoreTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val boot = "journal-screen-boot"
    private val zone = ZoneId.of("UTC")
    private val plan = Plan(
        "demo", "Haut du corps (démonstration)", "strength", listOf(
            Step("w", "arm_circle", Block.WARMUP, 1, seconds = 60, rest = 0, instruction = "Tourner les bras.", purpose = "Échauffement"),
            Step("b", "bench", Block.MAIN, 3, reps = 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 30, instruction = "Pousser.", purpose = "Travail"),
        ),
    )

    private class Drive(private val repo: Repository, val id: String, private val plan: Plan, private val boot: String) {
        var at = 1_700_000_000_000L
        private var n = 0
        suspend fun begin() {
            repo.start(SessionReducer.start(id, plan, at, BenchmarkClock(at, at, boot)), Decision("decision-$id", at, plan.id, listOf("Journal LocalStore")))
        }
        suspend fun send(kind: ActionKind, result: SetResult? = null, target: String? = null) {
            at += 1_000
            assertEquals(SessionCommit.APPLIED, repo.act(Action("act-$id-${++n}", id, kind, at, at, boot, result, target)))
        }
        suspend fun validate(step: String, exercise: String, block: Block, ordinal: Int, reps: Int? = null, seconds: Int? = null): SetResult {
            val result = SetResult("set-$id-$step-$ordinal", step, exercise, block, ordinal, at, if (reps == null) Load(LoadKind.BODYWEIGHT) else Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), reps, seconds)
            send(ActionKind.VALIDATE, result)
            return result
        }
    }

    @Test fun historyScreenReadsStoredPartialAbandonedAndCorrectedActivities() {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            runBlocking {
                val repo = Repository(db)
                val base = 1_700_000_000_000L
                val done = Drive(repo, "done", plan, boot).also { it.at = base }
                done.begin()
                done.validate("w", "arm_circle", Block.WARMUP, 1, seconds = 60)
                done.send(ActionKind.READY)
                repeat(3) { i ->
                    done.validate("b", "bench", Block.MAIN, i + 1, reps = 8)
                    done.send(ActionKind.READY)
                }
                done.send(ActionKind.FINISH)
                val partial = Drive(repo, "partial", plan, boot).also { it.at = base + 3_600_000L }
                partial.begin()
                partial.validate("w", "arm_circle", Block.WARMUP, 1, seconds = 60)
                partial.send(ActionKind.READY)
                partial.validate("b", "bench", Block.MAIN, 1, reps = 8)
                partial.send(ActionKind.ABORT)
                val abandon = Drive(repo, "abandon", plan, boot).also { it.at = base + 7_200_000L }
                abandon.begin()
                abandon.send(ActionKind.ABORT)
                val corrected = Drive(repo, "corrected", plan, boot).also { it.at = base + 10_800_000L }
                corrected.begin()
                corrected.validate("w", "arm_circle", Block.WARMUP, 1, seconds = 60)
                corrected.send(ActionKind.READY)
                val bench = corrected.validate("b", "bench", Block.MAIN, 1, reps = 8)
                corrected.send(ActionKind.FINISH)
                corrected.send(ActionKind.EDIT_RESULT, bench.copy(reps = 6), bench.id)
            }
        } finally {
            db.close()
        }
        val reopened = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            val state = Snapshot(runBlocking { Repository(reopened).current() }, true)
            val byId = state.activities.associateBy { it.id }
            assertEquals(ActivityState.COMPLETED, byId.getValue("done").state)
            assertEquals(ActivityState.PARTIAL, byId.getValue("partial").state)
            assertEquals(ActivityState.ABANDONED, byId.getValue("abandon").state)
            assertTrue(byId.getValue("corrected").corrected)
            assertEquals(6, byId.getValue("corrected").sets.single { it.exercise == "bench" }.reps)
            assertEquals(listOf("set-partial-w-1", "set-partial-b-1"), byId.getValue("partial").sets.map { it.id })

            val now = Instant.ofEpochMilli(byId.values.maxOf { it.at } + 3_600_000L)
            val progress = ProgressUniverse.home(ProgressInputs(
                state.activities, emptyList(), emptyList(), emptyList(), emptyMap(), emptyMap(),
                ProgressPeriod.ALL, now, zone,
            ))
            assertEquals("2 activités réalisées · 1 partielle", progress.facts.activitiesFr)
            val home = TrainingHome.scene(TrainingHomeInputs(Trajectory.Computing, null, state.sessions, emptyMap(), now, zone))
            assertEquals("2 séances guidées réalisées cette semaine · 1 partielle", home.weekFr)
            assertFalse(home.recent.any { it.outcome == ActivityOutcome.PARTIAL && it.outcomeFr == "Réalisée" })
            assertTrue(home.recent.any { it.outcome == ActivityOutcome.PARTIAL && it.setsFr.contains("faite") })

            val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
            compose.activity.setContent { MaterialTheme { Surface { HistoryScreen(state, vm, {}, {}, {}) } } }
            compose.onNodeWithTag("activity-history-state-done").performScrollTo().assertExists()
            assertEquals("Réalisée", compose.onNodeWithTag("activity-history-state-done").fetchText())
            assertEquals("Partiellement réalisée", compose.onNodeWithTag("activity-history-state-partial").fetchText())
            assertEquals("Abandonnée", compose.onNodeWithTag("activity-history-state-abandon").fetchText())
            assertEquals("Réalisée · corrigée", compose.onNodeWithTag("activity-history-state-corrected").fetchText())
            compose.onNodeWithTag("activity-history-detail-partial").performScrollTo().performClick()
            compose.onNodeWithTag("activity-record-details").assertExists()
            compose.onNodeWithText("ACTIVITÉ PARTIELLEMENT RÉALISÉE", substring = true).assertExists()
        } finally {
            reopened.close()
            context.deleteDatabase(name)
        }
    }

    private fun SemanticsNodeInteraction.fetchText(): String =
        fetchSemanticsNode().config[SemanticsProperties.Text].joinToString { it.text }
}
