package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProgramComposerReceiptJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val source = Goal("source", "Objectif enregistré", null, "weight", 75.0, "kg", 1.0, null,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11)
    private fun snapshot(goal: Goal = source) = Snapshot(listOf(Entry("event", goal.id, "goal", 20, 20, "UTC", Codec.json.encodeToString(goal))), true)
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun click(label: String) = compose.onAllNodesWithText(label).onLast().performScrollTo().performClick()

    @Test fun rotationDuringSubmissionUsesCurrentReturnAndOneImmutablePayload() {
        val restoration = StateRestorationTester(compose)
        var generation by mutableIntStateOf(0)
        var receipt: (() -> Unit)? = null
        var submissions = 0
        var ticket: ProgramComposerContinuity.Submission? = null
        val returns = mutableListOf<Pair<Int, String>>()
        restoration.setContent { MaterialTheme {
            val currentGeneration = generation
            GoalProgramComposer(snapshot(), ContentPack.load(), {}, submit = { packet, _, done ->
                submissions++; ticket = packet; receipt = done
            }, onCreated = { returns += currentGeneration to it }) { _, _, _ -> fail("Legacy callback") }
        } }
        field("Titre du programme", "Cap conservé")
        click("Rattacher · ${source.name}")
        click("Créer le programme et ses objectifs")
        compose.runOnIdle { assertEquals(1, submissions); generation = 1 }
        compose.onNodeWithText("Titre du programme").assertDoesNotExist()
        compose.onNodeWithText("Créer le programme et ses objectifs").assertIsNotEnabled()
        compose.onNodeWithText("Fermer").assertIsNotEnabled()
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertEquals(1, submissions)
            requireNotNull(receipt).invoke()
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(listOf(1 to ticket!!.program.id), returns)
            requireNotNull(receipt).invoke()
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, returns.size); assertEquals(source, ticket!!.expected[source.id]) }
    }

    @Test fun failedSubmissionKeepsFieldsAndSourcesAndLateOldSuccessCannotCloseRetry() {
        var failed: ((String) -> Unit)? = null
        val receipts = mutableListOf<() -> Unit>()
        val packets = mutableListOf<ProgramComposerContinuity.Submission>()
        var returned = 0
        compose.setContent { MaterialTheme {
            GoalProgramComposer(snapshot(), ContentPack.load(), {}, submit = { packet, fail, done ->
                packets += packet; failed = fail; receipts += done
            }, onCreated = { returned++ }) { _, _, _ -> fail("Legacy callback") }
        } }
        field("Titre du programme", "Brouillon à garder")
        field("Description facultative", "Une intention exacte")
        click("Rattacher · ${source.name}")
        click("Créer le programme et ses objectifs")
        compose.runOnIdle { failed!!.invoke("Stockage momentanément indisponible") }
        compose.onNodeWithText("Stockage momentanément indisponible").assertExists()
        compose.onNodeWithText("Titre du programme").performScrollTo().assertTextContains("Brouillon à garder")
        compose.onNodeWithText("Description facultative").performScrollTo().assertTextContains("Une intention exacte")
        click("Créer le programme et ses objectifs")
        compose.runOnIdle { receipts.first().invoke(); assertEquals(0, returned) }
        compose.onNodeWithText("Créer le programme et ses objectifs").assertIsNotEnabled()
        compose.runOnIdle { receipts.last().invoke() }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(1, returned)
            assertEquals(2, packets.size)
            assertEquals(packets.first().program.id, packets.last().program.id)
            assertEquals(packets.first().expected, packets.last().expected)
        }
    }

    @Test fun concurrentSourceChangePreservesReviewUntilExplicitRemovalAndReattachment() {
        var current by mutableStateOf(snapshot())
        var packet: ProgramComposerContinuity.Submission? = null
        compose.setContent { MaterialTheme {
            GoalProgramComposer(current, ContentPack.load(), {}, submit = { submitted, _, _ -> packet = submitted }) { _, _, _ -> fail("Legacy callback") }
        } }
        field("Titre du programme", "Même programme")
        click("Rattacher · ${source.name}")
        val fresh = source.copy(baseline = 79.0) // Deliberately identical id and modified timestamp.
        compose.runOnIdle { current = snapshot(fresh) }
        compose.onNodeWithText("Créer le programme et ses objectifs").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Titre du programme").performScrollTo().assertTextContains("Même programme")
        assertNull(packet)
        compose.onNodeWithContentDescription("Retirer · ${source.name}").performScrollTo().performClick()
        click("Rattacher · ${source.name}")
        click("Créer le programme et ses objectifs")
        compose.runOnIdle {
            assertEquals(fresh, packet!!.expected[source.id])
            assertEquals(79.0, packet!!.goals.single().baseline!!, 0.0)
            assertEquals("Même programme", packet!!.program.title)
        }
    }

    @Test fun unfinishedChildSurvivesRotationAndCancelNeverDiscardsTheParentOrAddsAnObjective() {
        val restoration = StateRestorationTester(compose)
        var submitted = 0
        restoration.setContent { MaterialTheme {
            GoalProgramComposer(snapshot(), ContentPack.load(), {}) { _, _, _ -> submitted++ }
        } }
        field("Titre du programme", "Mon cap")
        click("Sport ou compétence libre")
        field("Sport, activité ou compétence", "Ma pratique précise")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Sport, activité ou compétence").performScrollTo().assertTextContains("Ma pratique précise")
        compose.onAllNodesWithText("Fermer").onLast().performClick()
        compose.onNodeWithText("Abandonner cet objectif ?").assertExists()
        compose.onNodeWithText("Abandonner").performClick()
        compose.onNodeWithText("Titre du programme").performScrollTo().assertTextContains("Mon cap")
        compose.onNodeWithText("1. Ma pratique précise").assertDoesNotExist()
        assertEquals(0, submitted)
        click("Sport ou compétence libre")
        field("Sport, activité ou compétence", "Pratique retenue")
        click("Ajouter au brouillon")
        compose.onNodeWithText("1. Pratique retenue").performScrollTo().assertExists()
        compose.onNodeWithText("Créer le programme et ses objectifs").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, submitted) }
    }
}
