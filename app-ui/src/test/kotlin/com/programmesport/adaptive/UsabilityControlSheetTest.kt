package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Codec
import com.programmesport.ContentPack
import com.programmesport.ExerciseGoalSpec
import com.programmesport.Goal
import com.programmesport.GoalMeasure
import com.programmesport.GoalStatus
import com.programmesport.OnDemandLocalFacts
import com.programmesport.Settings
import com.programmesport.experience.training.TrainingHero
import com.programmesport.experience.training.TrainingHomeScene
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1200dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UsabilityControlSheetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun closingTheFreeSessionSheetCreatesNothingAndEquipmentIsExplicit() {
        var started = 0
        var rested: Boolean? = null
        val gear = mutableListOf<Boolean>()
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(
                    pack = ContentPack.load(),
                    facts = OnDemandLocalFacts(),
                    bodyweightOnly = false,
                    onClose = {},
                    onStart = { _, _, done -> started++; done(true, null) },
                    onEquipmentChoice = { gear += it },
                    onRestToday = { rested = it },
                    now = { 1_800_000_000_000L },
                )
            }
        }
        compose.waitUntil { gear.isNotEmpty() }
        assertEquals(listOf(false), gear.toList())
        compose.onNodeWithTag("session-change-gear-bodyweight").performClick()
        compose.waitUntil { gear.last() }
        compose.onNodeWithTag("session-change-gear-equipped").performClick()
        compose.waitUntil { !gear.last() }
        compose.onNodeWithTag("session-change-keep").assertTextContains("Fermer sans créer de séance")
        compose.onNodeWithTag("session-change-keep").performClick()
        compose.onNodeWithTag("session-change-rest").performClick()
        assertEquals(0, started)
        assertEquals(true, rested)
    }

    @Test fun aProposedRunDoesNotHideTheFreeSession() {
        var opened = 0
        val proposed = TrainingHomeScene(
            null,
            TrainingHero.Next("run-5", "Course 5 km", "32 min", null, emptyList(), emptyList(), emptyList()),
            emptyList(), null, emptyList(), "Aucune séance guidée cette semaine",
        )
        compose.setContent {
            MaterialTheme {
                TrainingHome2027(proposed, {}, {}, {}, {}, {}, {}, {}, {}, chooseSession = { opened++ })
            }
        }
        compose.onNodeWithTag("training-home-choose-session").assertTextContains("Changer ma séance").performClick()
        assertEquals(1, opened)
    }

    @Test fun anEmptyHomeStillOffersAFreeSession() {
        var opened = 0
        val empty = TrainingHomeScene(
            null,
            TrainingHero.Empty("Pas encore de séance proposée", "Choisir mes objectifs"),
            emptyList(), null, emptyList(), "Aucune séance guidée cette semaine",
        )
        compose.setContent {
            MaterialTheme {
                TrainingHome2027(empty, {}, {}, {}, {}, {}, {}, {}, {}, chooseSession = { opened++ })
            }
        }
        compose.onNodeWithTag("training-home-choose-session").assertTextContains("Choisir une séance").performClick()
        assertEquals(1, opened)
    }


    @Test fun anOpenSessionOffersOnlyResumeEvenWhenAnotherPlanExists() {
        var resumed = 0
        var chosen = 0
        val scene = TrainingHomeScene(
            com.programmesport.experience.training.LiveTeaser("OPEN", "Séance ouverte", "En pause", "Séries 1/3", 1f/3),
            TrainingHero.Next("NEXT", "Autre proposition", "32 min", null, emptyList(), emptyList(), emptyList()),
            emptyList(), null, emptyList(), "Semaine synthétique",
        )
        compose.setContent { MaterialTheme {
            TrainingHome2027(scene, { resumed++ }, {}, {}, {}, {}, {}, {}, {}, chooseSession = { chosen++ })
        } }
        compose.onNodeWithTag("training-home-choose-session").assertDoesNotExist()
        compose.onNodeWithTag("training-home-next").assertDoesNotExist()
        compose.onNodeWithTag("training-home-resume").assertTextContains("Reprendre la séance").performClick()
        assertEquals(1, resumed)
        assertEquals(0, chosen)
    }

    @Test fun computationDoesNotPresentAnInventedAbsenceOfPlan() {
        val scene = TrainingHomeScene(null, TrainingHero.Computing("Calcul en cours"),
            emptyList(), null, emptyList(), "Semaine synthétique")
        compose.setContent { MaterialTheme {
            TrainingHome2027(scene, {}, {}, {}, {}, {}, {}, {}, {}, chooseSession = {})
        } }
        compose.onNodeWithTag("training-home-choose-session").assertDoesNotExist()
    }

    private fun trajectoryWithBothGoals(): AppModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = AppModel(app)
        val now = 1_800_000_000_000L
        fun goal(id: String, name: String, priority: Double, run: Boolean) = Goal(
            id, name, if (run) "run" else "pull",
            if (run) "run_21k_seconds" else "exercise_pullup_reps",
            if (run) 6300.0 else 8.0, if (run) "s" else "répétitions",
            priority, now + 90L * 86_400_000L, GoalStatus.ACTIVE, now, now,
            lowerIsBetter = run,
            exerciseTarget = if (run) null else ExerciseGoalSpec("pullup", GoalMeasure.REPS),
        )
        val snap = compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390)))
            vm.repo.put("goal", "km21", Codec.json.encodeToString(goal("km21", "21 km", 1.5, true)))
            vm.repo.put("goal", "pullups", Codec.json.encodeToString(goal("pullups", "Mes tractions", 0.5, false)))
            Snapshot(vm.repo.current(), true)
        }
        assertEquals(listOf("km21", "pullups"), snap.goals.map { it.id }.sorted())
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                CoachScreen(vm, snap, {}, {}, {}, {}, {}, {})
            }
        }
        return vm
    }

    @Test fun managingAGoalIsReachableFromTheDefaultTrajectory() {
        trajectoryWithBothGoals()
        compose.onNodeWithTag("coach-details").performScrollTo().performClick()
        compose.onNodeWithTag("coach-goal-manage-pullups").performScrollTo().performClick()
        compose.onNodeWithTag("goal-action-delete").assertExists()
    }

    @Test fun theRequestedGoalOpensInsteadOfTheHighestPriority() {
        trajectoryWithBothGoals()
        compose.onNodeWithTag("coach-details").performScrollTo().performClick()
        compose.onNodeWithTag("coach-roadmap-km21").assertExists()
        compose.onNodeWithTag("coach-roadmap-pullups").performScrollTo().performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Feuille de Route Adaptative").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Mes tractions").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, compose.onAllNodesWithText("21 km").fetchSemanticsNodes().size)
    }
}
