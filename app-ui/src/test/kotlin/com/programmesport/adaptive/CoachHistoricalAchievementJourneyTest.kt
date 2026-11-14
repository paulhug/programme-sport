package com.programmesport.adaptive

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Completed and partial guided sessions are reduced by the real domain before rendering the Coach. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachHistoricalAchievementJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val started = Instant.parse("2026-03-08T11:30:00Z").toEpochMilli()
    private val sourceZone = ZoneId.of("Pacific/Auckland")
    private val pack = ContentPack.load()
    private val goal = Goal("goal-source", "100 pompes en 3 minutes", "push", "exercise_pushup_reps", 100.0,
        "répétitions", 1.0, null, GoalStatus.ACTIVE, started, started,
        exerciseTarget = ExerciseGoalSpec("pushup", GoalMeasure.REPS, windowSeconds = 180))
    private fun recorded(id: String, at: Long, reps: Int, partial: Boolean): Activity {
        val step = Step("work", "pushup", Block.MAIN, if (partial) 2 else 1, seconds = 180, rest = 120,
            instruction = "Compte réellement saisi dans la fenêtre.", purpose = "Réalisation explicite.")
        var session = SessionReducer.start(id, Plan("timed", "Pompes", "strength", listOf(step)), at)
        fun apply(kind: ActionKind, offset: Long, result: SetResult? = null) {
            session = SessionReducer.apply(session, Action("$id-$kind", id, kind, at + offset, offset, "boot", result))
        }
        apply(ActionKind.VALIDATE, 1000, SetResult("$id-count", step.id, "pushup", Block.MAIN, 1, at + 1000,
            Load(LoadKind.BODYWEIGHT), reps = reps, seconds = 180, rir = 0, rpe = 10.0, techniqueOk = true))
        if (partial) apply(ActionKind.ABORT, 2000)
        else { apply(ActionKind.READY, 2000); apply(ActionKind.FINISH, 3000) }
        return SessionReducer.activity(session, sourceZone.id)
    }
    private fun review(activities: List<Activity>) = GoalProgress.analyze(pack, goal,
        Input(activities, emptyList(), emptyList(), emptyList(), Settings(timeZoneId = "America/New_York")),
        emptyList(), emptyList(), started + 2 * 86_400_000L)

    @Test fun subsequentPartialCannotMakeTheCoachClaimHistoricalSuccessIsCurrentAndCorrectionRemovesIt() {
        val completed = recorded("SYNTHETIC-completed", started, 100, false)
        val partial = recorded("SYNTHETIC-partial", started + 86_400_000L, 50, true)
        assertEquals(ActivityState.PARTIAL, partial.state)
        var reading by mutableStateOf(review(listOf(completed)))
        compose.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) { GoalAnalysisPanel(reading) }
        } }
        compose.onNodeWithText("Cible atteinte ou dépassée dans cette série ; à confirmer dans des conditions comparables.")
            .performScrollTo().assertExists()
        compose.runOnIdle { reading = review(listOf(completed, partial)) }
        val historical = requireNotNull(reading.achievement)
        assertFalse(historical.currentComparable)
        assertEquals("SYNTHETIC-completed-count", historical.fact.evidence)
        compose.onNodeWithText("Cible atteinte historiquement : voir le relevé daté. Ce fait ne confirme pas le niveau actuel.")
            .performScrollTo().assertExists()
        compose.onNodeWithText("Cible atteinte ou dépassée dans cette série ; à confirmer dans des conditions comparables.").assertDoesNotExist()
        // The source's civil date differs from the settings zone; the historical explanation keeps it.
        compose.onNodeWithText(reading.projection).performScrollTo().assertTextContains("09/03/2026", substring = true)
            .assertTextContains("Pacific/Auckland", substring = true)
        compose.onAllNodesWithText(historical.fact.evidence, substring = true).assertCountEquals(0)
        val corrected = completed.copy(corrected = true, sets = completed.sets.map { it.copy(reps = 80) })
        compose.runOnIdle { reading = review(listOf(corrected, partial)) }
        assertNull(reading.achievement)
        compose.onNodeWithText("Cible atteinte historiquement : voir le relevé daté. Ce fait ne confirme pas le niveau actuel.").assertDoesNotExist()
        compose.onNodeWithText("Cible atteinte ou dépassée dans cette série ; à confirmer dans des conditions comparables.").assertDoesNotExist()
        compose.onNodeWithText("Écart restant à la cible : 20 répétitions").performScrollTo().assertExists()
        assertEquals(80, corrected.sets.single().reps)
        assertEquals(50, partial.sets.single().reps)
    }
}
