package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.assertEquals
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
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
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

    /** Le guide seul, sans fiche autour, avec un passage de préparation contrôlé par le test. */
    private fun openGuide(id: String, gate: GuidePreparationGate2027) = compose.setContent {
        MaterialTheme { Surface { Column(Modifier.verticalScroll(rememberScrollState())) {
            ExerciseExplorer2027(id, gate = gate) { Text("repli", Modifier.testTag("fallback")) }
        } } }
    }

    /** CV-GUIDES-4 : dès l'ouverture, tout le texte du guide ; seule la figure attend, à sa place définitive, contrôles inactifs. */
    @Test
    fun theGuideTextComesFirstAndOnlyTheFigureWaits() {
        val guide = requireNotNull(com.programmesport.visual.guide.Guides.of("bench"))
        val release = kotlinx.coroutines.CompletableDeferred<Unit>()
        openGuide("bench") { release.await() }
        compose.waitForIdle()
        // La figure attend, au ratio définitif, et le dit.
        val box = compose.onNodeWithTag("exercise-explorer-loading").assertExists().fetchSemanticsNode().boundsInRoot
        assertEquals(GuideFrameRatio2027.of("bench"), box.width / box.height, .02f)
        compose.onNodeWithText(GUIDE_FIGURE_PREPARING_FR).assertExists()
        compose.onAllNodesWithTag("exercise-explorer").assertCountEquals(0)
        // Le texte est déjà là : étape et consigne, frise, erreurs, sécurité, variantes.
        compose.onNodeWithTag("exercise-explorer-step").assertExists()
        compose.onNodeWithTag("exercise-explorer-timeline").assertExists()
        compose.onNodeWithTag("exercise-explorer-tempo").assertExists()
        guide.errors.forEach { compose.onNodeWithTag("exercise-explorer-error-${it.id}").assertExists().assertIsNotEnabled() }
        compose.onNodeWithText("SÉCURITÉ").assertExists()
        if (guide.variants.isNotEmpty()) compose.onNodeWithText("VARIANTES").assertExists()
        // Rien ne se règle sur une image absente.
        listOf("exercise-explorer-play", "exercise-explorer-next", "exercise-explorer-previous", "exercise-explorer-layer-joints")
            .forEach { compose.onNodeWithTag(it).assertIsNotEnabled() }
        compose.onAllNodesWithTag("exercise-explorer-markers").assertCountEquals(0)

        release.complete(Unit)
        awaitExplorer()
        compose.onNodeWithTag("exercise-explorer-next").assertIsEnabled()
        compose.onNodeWithTag("exercise-explorer-layer-joints").assertIsEnabled()
        compose.onNodeWithTag("exercise-explorer-error-${guide.errors.first().id}").assertIsEnabled()
        compose.onAllNodesWithTag("exercise-explorer-loading").assertCountEquals(0)
        val figure = compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().boundsInRoot
        assertEquals("la figure prend exactement la place réservée", box.height, figure.height, 1f)
    }

    /** La table des ratios couvre les cinq guides et suit exactement `prepareFrame` : la place réservée est la bonne. */
    @Test
    fun theRatioTableMatchesEveryPreparedFrame() {
        val a = com.programmesport.anatomy.AnatomyV2.default
        assertEquals(com.programmesport.visual.guide.Guides.IDS.toSet(), GuideFrameRatio2027.TABLE.keys)
        com.programmesport.visual.guide.Guides.IDS.forEach { id ->
            val frame = com.programmesport.visual.explorer.ExerciseExplorer(requireNotNull(com.programmesport.visual.guide.Guides.of(id)),
                requireNotNull(com.programmesport.visual.ExerciseMotions.of(id)), a.taxonomy, a.exercises).prepareFrame()
            assertEquals(id, frame.width / frame.height, GuideFrameRatio2027.of(id), 1e-4f)
        }
    }

    /** CV-GUIDES-4 : un échec de préparation garde les consignes, offre « Réessayer », et ne parle jamais de démonstration retirée. */
    @Test
    fun aFailedFigureKeepsTheGuideAndCanBeRetried() {
        var attempts = 0
        openGuide("deadlift") { if (attempts++ == 0) error("préparation simulée en échec") }
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("exercise-explorer-unavailable").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(GUIDE_FIGURE_FAILED_FR).assertExists()
        compose.onAllNodesWithText("Démonstration retirée", substring = true).assertCountEquals(0)
        compose.onAllNodesWithTag("fallback").assertCountEquals(0)
        compose.onNodeWithTag("exercise-explorer-step").assertExists()
        compose.onNodeWithTag("exercise-explorer-next").assertIsNotEnabled()
        val failedBox = compose.onNodeWithTag("exercise-explorer-failed").fetchSemanticsNode().boundsInRoot
        assertEquals(GuideFrameRatio2027.of("deadlift"), failedBox.width / failedBox.height, .02f)
        compose.onNodeWithTag("exercise-explorer-unavailable-retry").performClick()
        awaitExplorer()
        compose.onAllNodesWithTag("exercise-explorer-unavailable").assertCountEquals(0)
        compose.onNodeWithTag("exercise-explorer-next").assertIsEnabled()
    }

    /** CV-GUIDES-6 : sous un guide, la fiche ne double ni les étapes ni les erreurs ; la note du guide est dite une fois. */
    @Test
    fun underAGuideTheSheetDoesNotRepeatTheGestureOrItsErrors() {
        val note = requireNotNull(com.programmesport.visual.guide.Guides.of("bench")).provenance.noteFr
        open("bench")
        awaitExplorer()
        compose.onAllNodesWithTag("exercise-sheet-steps").assertCountEquals(0)
        compose.onAllNodesWithTag("exercise-sheet-errors").assertCountEquals(0)
        compose.onAllNodesWithText("Le geste, pas à pas").assertCountEquals(0)
        compose.onAllNodesWithText("Erreurs fréquentes").assertCountEquals(0)
        compose.onNodeWithTag("exercise-sheet-provenance").assertTextEquals(note)
        compose.onAllNodesWithText(note).assertCountEquals(1)
        // La fiche garde Préparer, Respiration et rythme, Quand s'arrêter, Adapter.
        compose.onNodeWithTag("exercise-sheet-setup").assertExists()
        compose.onNodeWithText("Respiration et rythme").assertExists()
        compose.onNodeWithTag("exercise-sheet-stop").assertExists()
        compose.onNodeWithText("Adapter").assertExists()
    }

    @Test
    fun otherExercisesKeepTheirPoses() {
        open(pack.exercises.first { !ExplorerGuides.has(it.id) && it.id in ExerciseSketches }.id)
        compose.onNodeWithTag("exercise-sketch").assertExists()
        compose.onAllNodesWithTag("exercise-explorer").assertCountEquals(0)
    }
}
