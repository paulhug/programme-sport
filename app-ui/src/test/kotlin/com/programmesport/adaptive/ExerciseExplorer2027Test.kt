package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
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

    /**
     * La figure est préparée hors fil principal. Les actions « Voir : » n'existent que lorsque
     * l'image correspond à l'état : c'est le signal que la couche vient d'être publiée, pas un délai.
     */
    private fun figureMatchesState(): Boolean =
        compose.onAllNodesWithTag("exercise-explorer").fetchSemanticsNodes().firstOrNull()
            ?.config?.getOrNull(SemanticsActions.CustomActions)
            ?.any { it.label.startsWith("Voir : ") } == true

    @Test fun admittedMachineDoesNotOverflowAndroidAccessibilityActions() {
        open("lat_pulldown")
        awaitExplorer()
        compose.waitUntil(15_000) { figureMatchesState() }
        val actions=compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertTrue("Android supports at most 32 custom actions; received ${actions.size}",actions.size<=32)
        val anatomy=com.programmesport.anatomy.AnatomyV2.default
        val explorer=com.programmesport.visual.explorer.ExerciseExplorer(
            com.programmesport.visual.guide.Guides.of("lat_pulldown")!!,
            com.programmesport.visual.ExerciseMotions.of("lat_pulldown")!!,anatomy.taxonomy,anatomy.exercises)
        val expected=explorer.accessibleTargets(explorer.scene(com.programmesport.visual.explorer.ExplorerState()))
            .map { "Voir : ${it.second}" }.sorted()
        val reached=mutableListOf<String>()
        var pages=0
        while(true) {
            val page=compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().config[SemanticsActions.CustomActions]
            assertTrue(page.size<=32)
            reached+=page.filter { it.label.startsWith("Voir : ") }.map { it.label }
            val next=page.singleOrNull { it.label.startsWith("Autres repères") } ?: break
            assertTrue(++pages<10)
            compose.runOnIdle { assertTrue(next.action()) }
            compose.waitForIdle()
        }
        assertEquals("All original targets remain reachable, including duplicate labels",expected,reached.sorted())
        // A stale accessibility node can repeat its action before the next event is delivered.
        val staleForward=actions.first { it.label.startsWith("Autres repères") }
        compose.runOnIdle { assertTrue(staleForward.action());assertTrue(staleForward.action()) }
        compose.waitForIdle()
        assertTrue(compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().config[
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription].contains("Repères 2 sur 2"))
        val last=compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().config[SemanticsActions.CustomActions]
            .last { it.label.startsWith("Voir : ") }
        compose.runOnIdle { assertTrue(last.action()) }
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("exercise-explorer-card").fetchSemanticsNodes().isNotEmpty() }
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

        // Run 38436568205, API 36 : le toucher de l'erreur part pendant que la couche articulations
        // republie la figure. performClick vise le dernier centre mesuré ; la ligne bouge, SelectError
        // n'est pas émis, et la fiche (AnimatedVisibility de selection) est absente. L'action de la
        // ligne est le même onClick qu'un toucher une fois la figure stabilisée.
        compose.onNodeWithTag("exercise-explorer-layer-joints").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("exercise-explorer-layer-joints").assertIsSelected()
        compose.awaitOrDump("la figure après la couche articulations") { figureMatchesState() }
        compose.onNodeWithTag("exercise-explorer-error-err-bounce").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.awaitOrDump("la fiche « Rebond sur la poitrine »") {
            compose.onAllNodesWithTag("exercise-explorer-card").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Rebond sur la poitrine").fetchSemanticsNodes().isNotEmpty()
        }
        // Le titre est dans la liste et dans la fiche : la phrase de correction n'existe que dans la fiche.
        compose.onNode(
            hasTestTag("exercise-explorer-card") and
                hasAnyDescendant(hasText("Rebond sur la poitrine")) and
                hasAnyDescendant(hasText("Freiner les derniers centimètres", substring = true)),
        ).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Rebond sur la poitrine").assertCountEquals(2)
        compose.onNodeWithText("Fermer").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.awaitOrDump("la fiche d'erreur est fermée") {
            compose.onAllNodesWithTag("exercise-explorer-card").fetchSemanticsNodes().isEmpty()
        }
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
