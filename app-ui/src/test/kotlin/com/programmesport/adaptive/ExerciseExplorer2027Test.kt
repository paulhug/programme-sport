package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fiche d'un exercice guidé : l'explorateur 2027 remplace la planche de poses, et chaque geste a son
 * équivalent visible (étapes, couches, erreurs, fiche de sélection). Les autres exercices gardent
 * leur planche.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExerciseExplorer2027Test {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()

    private fun open(id: String, tempo: String? = null) = compose.setContent {
        MaterialTheme { Surface { ExerciseDetailScreen(pack.exercises.first { it.id == id }, "Retour", tempo) {} } }
    }

    private fun awaitExplorer() = compose.waitUntil(15_000) {
        compose.onAllNodesWithTag("exercise-explorer").fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun guidedExerciseOpensTheExplorerWithStepsLayersAndErrors() {
        open("bench")
        awaitExplorer()
        compose.onAllNodesWithTag("exercise-sketch").assertCountEquals(0)
        val before = compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().config.toString()
        compose.onNodeWithTag("exercise-explorer-next").performScrollTo().performClick()
        compose.waitForIdle()
        val after = compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().config.toString()
        assertTrue("l'étape suivante change la description lue", before != after)

        compose.onNodeWithTag("exercise-explorer-layer-joints").performScrollTo().performClick()
        compose.onNodeWithTag("exercise-explorer-error-err-bounce").performScrollTo().performClick()
        compose.onNodeWithTag("exercise-explorer-card").assertExists()
        compose.onNodeWithText("Fermer").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag("exercise-explorer-card").assertCountEquals(0)
    }

    @Test
    fun theTimelineIsScrubbable() {
        open("pushup")
        awaitExplorer()
        val timeline = compose.onNodeWithTag("exercise-explorer-timeline").performScrollTo()
        timeline.assert(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo))
        timeline.performTouchInput { click(center.copy(x = width * .75f)) }
        compose.waitForIdle()
        val t = timeline.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo].current
        assertTrue("le toucher place la répétition aux trois quarts", t > 0f)
    }

    @Test
    fun fromALiveSessionTheExplorerFollowsThePrescribedTempo() {
        open("bench", "3 / 1 / 2")
        awaitExplorer()
        compose.onNodeWithTag("exercise-explorer-tempo").performScrollTo().assertTextContains("Tempo de votre séance : 3 / 1 / 2", substring = true)
    }

    @Test
    fun otherExercisesKeepTheirPoses() {
        open(pack.exercises.first { !ExplorerGuides.has(it.id) && it.id in ExerciseSketches }.id)
        compose.onNodeWithTag("exercise-sketch").assertExists()
        compose.onAllNodesWithTag("exercise-explorer").assertCountEquals(0)
    }
}
