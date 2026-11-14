package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * R-01 (D-11) : dans une navigation défilante — texte agrandi, paysage court —, le retour vers
 * l'objet d'origine reste épinglé hors de la liste, sous la forme d'une puce d'une ligne.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantOriginReturnPinnedTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }

    @Test
    fun inAShortLandscapeAtTwoHundredPercentTheReturnToTheOriginStaysPinned() {
        val vm = vm()
        val thread = "SYNTHETIC-sport-loop-origin"
        compose.repositoryFixture {
            vm.repo.reset()
            repeat(15) { i ->
                val turn = AssistantTurn("SYNTHETIC-sport-loop-$i", thread, 1000L + i, "Question $i",
                    "Réponse synthétique conservée. ".repeat(120) + " FIN-${i.toString().padStart(2, '0')}", "fixture")
                vm.repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn), turn.at)
            }
        }
        val initialTurnIds = compose.repositoryFixture {
            vm.repo.conversation(thread, limit = 100).map { it.id }
        }
        assertEquals(15, initialTurnIds.size)
        compose.runOnIdle { vm.openAssistantConversation(thread) }
        val exercise = vm.pack.exercises.first { it.id == "bench" }
        var returned: String? = null
        compose.activity.setContent {
            MaterialTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    Box(Modifier.requiredSize(360.dp, 260.dp).testTag("origin-test-window")) {
                        val state by vm.state.collectAsState()
                        AssistantScreenConnected(
                            vm, state, {},
                            initialContext = AssistantContextSelection("exercise", exercise.id),
                            onSessionSwitchAction = {},
                            origin = AssistantOrigin(
                                exercise.fr, "exercice",
                                com.programmesport.experience.copilot.LiveCard.Unknown(
                                    "Ce que le journal permet de lire sur cet exercice", "SYNTHETIC sans mesure",
                                ),
                            ) { returned = exercise.id },
                        )
                    }
                }
            }
        }
        compose.awaitOrDump("la longue réponse est chargée") {
            compose.onAllNodesWithText("FIN-14", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("assistant-thread").performScrollToIndex(0)
        // Un seul repère de retour : la puce épinglée, en une ligne, cible de 48 dp.
        compose.onAllNodesWithTag("assistant-origin-back").assertCountEquals(1)
        val chip = compose.onNodeWithTag("assistant-origin-back")
        chip.assertIsDisplayed().assertHasClickAction()
        assertTrue(
            "la puce nomme l'objet d'origine",
            chip.fetchSemanticsNode().config[SemanticsProperties.Text].orEmpty().any { it.text.startsWith("← Revenir à ") },
        )
        val input = compose.onNodeWithTag("assistant-input")
        val send = compose.onNodeWithTag("assistant-send")
        input.assertIsDisplayed().assertHasClickAction()
        send.assertIsDisplayed().assertIsNotEnabled()
        val inputBounds = input.getUnclippedBoundsInRoot()
        assertTrue("le champ conserve au moins 200 dp à 360 dp : $inputBounds",
            inputBounds.right.value - inputBounds.left.value >= 200f)
        input.performTextInput("Pourquoi cet exercice ?")
        input.assertTextContains("Pourquoi cet exercice ?")
        val readingPosition = compose.onNodeWithTag("assistant-thread").fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange].value()
        val turnsBeforeSend = vm.assistantTurns.value
        send.assertIsEnabled().performClick()
        compose.awaitOrDump("le nouveau tour est engagé et le fil relu", 20_000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.assistantPending.value == null && vm.assistantTurns.value > turnsBeforeSend
        }
        assertEquals("", input.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        val storedTurns = compose.repositoryFixture { vm.repo.conversation(thread, limit = 100) }
        assertEquals(16, storedTurns.size)
        assertEquals(initialTurnIds, storedTurns.take(15).map { it.id })
        assertEquals("Pourquoi cet exercice ?", storedTurns.last().userText)
        assertEquals("l'envoi conserve la position de lecture", readingPosition,
            compose.onNodeWithTag("assistant-thread").fetchSemanticsNode()
                .config[SemanticsProperties.VerticalScrollAxisRange].value(), 0f)
        for (i in 0..14) {
            compose.onNodeWithTag("assistant-thread")
                .performScrollToNode(hasText("FIN-${i.toString().padStart(2, '0')}", substring = true))
            chip.assertIsDisplayed()
        }
        compose.onNodeWithTag("assistant-thread")
            .performScrollToNode(hasText("Pourquoi cet exercice ?", substring = true))
        compose.onNodeWithText("Pourquoi cet exercice ?").performScrollTo().assertIsDisplayed()
        chip.assertIsDisplayed()
        val chipBounds = chip.getUnclippedBoundsInRoot()
        assertTrue("cible de 48 dp", chipBounds.bottom.value - chipBounds.top.value >= 48f)
        // Et elle reste affichée quand la liste a défilé jusqu'au bout : elle est hors de la liste. Le bout, c'est le dernier
        // élément réel du fil (l'échange qui vient d'être envoyé, sous FIN-14), pas une recherche de texte vers le bas.
        // La ligne « réponse en cours » est remplacée par la réponse finale : on compte le fil une fois la réponse close.
        compose.awaitOrDump("la réponse à l'envoi est close") { vm.assistantPending.value == null }
        compose.waitForIdle()
        val list = compose.onNodeWithTag("assistant-thread")
        val rows = list.fetchSemanticsNode().config[SemanticsProperties.CollectionInfo].rowCount
        assertTrue("le fil contient les 15 échanges et l'envoi : $rows", rows > 15)
        list.performScrollToIndex(rows - 1)
        assertTrue("le bout du fil montre l'envoi", compose.onAllNodesWithText("Pourquoi cet exercice ?", substring = true).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag("assistant-origin-back").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("assistant-origin-back").performClick()
        compose.runOnIdle { assertEquals(exercise.id, returned) }
    }
}
