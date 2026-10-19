package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Parcours réel : objectif libre 17,4 km → course admissible enregistrée au journal
 * (LocalStore.saveActivity) → « Mes objectifs de course » ; puis course de 17,0 km et
 * correction du journal. Libellés provisoires (Claude).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1600dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FreeRunGoalJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun run(id: String, at: Long, distanceM: Double, active: Long) = Activity(id, "run", at, "UTC",
        duration = active, distanceM = distanceM, rpe = 5.0, sources = listOf(Source(Origin.MEASURED, "Montre", id, at)),
        activeDuration = active, effortContinuity = EffortContinuity.CONTINUOUS)

    private fun open(vm: AppModel) {
        compose.openProductDestination("tests")
        compose.waitUntil(15000) { compose.onAllNodesWithText("Mes objectifs de course").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Mes objectifs de course").onLast().performScrollTo().performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("running-goals-v2").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun text(t: String, substring: Boolean = true) = compose.onAllNodesWithText(t, substring = substring)

    @Test fun freeGoal174ShowsTheAdmissibleRunIgnores170AndFollowsJournalCorrection() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("nav-training").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded }
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val goal = RunningGoals.timedGoal(vm.pack, RunningGoalRequest(distanceM = 17400.0, targetSeconds = 5400.0), now, "goal-17-4")
        compose.repositoryFixture {
            vm.repo.put("goal", goal.id, Codec.json.encodeToString(Goal.serializer(), goal))
            vm.repo.saveActivity(run("run-170", now - 5 * day, 17000.0, 6100))
        }
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.goals.any { it.id == goal.id } && vm.state.value.activities.any { it.id == "run-170" } }
        open(vm)
        // Absence dite, sans prédiction ; 17,0 km n'est pas comparable ; distance libre ≠ test standardisé.
        compose.onNodeWithTag("running-goal-realized-${goal.id}").performScrollTo().assertExists()
        text("Aucune course réalisée comparable sur exactement 17,4 km").onFirst().assertExists()
        text("Distance libre : aucun test standardisé").onFirst().assertExists()
        text("Cible : 1:30:00").onFirst().assertExists()
        text("Dernière course comparable").assertCountEquals(0)
        // Course admissible exactement 17,4 km.
        compose.repositoryFixture { vm.repo.saveActivity(run("run-174", now - 2 * day, 17400.0, 6300)) }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Dernière course comparable", substring = true).fetchSemanticsNodes().isNotEmpty() }
        text("Dernière course comparable : 1:45:00 · 6:02/km").onFirst().assertExists()
        text("Mesure enregistrée").onFirst().assertExists()
        text("pas un test standardisé").onFirst().assertExists()
        text("Évolution :").assertCountEquals(0)
        text("Course comparable antérieure").assertCountEquals(0)
        // Correction du journal (même activité) : la nouvelle durée remplace l'ancienne.
        compose.repositoryFixture { vm.repo.saveActivity(run("run-174", now - 2 * day, 17400.0, 6264)) }
        compose.waitUntil(15000) { compose.onAllNodesWithText("1:44:24", substring = true).fetchSemanticsNodes().isNotEmpty() }
        text("1:45:00").assertCountEquals(0)
        text("Course comparable antérieure").assertCountEquals(0)
        // Message réconcilié sur les résultats libres.
        text("apparaît comme course comparable, jamais comme test standardisé").onFirst().assertExists()
    }
}
