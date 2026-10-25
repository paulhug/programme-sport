package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.training.OnDemandAction2027
import org.junit.Assert.*
import org.junit.Rule
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** L-CL-29 — trois constats sur l'hôte réel, vrai `ContentPack` et vrais moteurs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class, qualifiers = "w360dp-h740dp")
@OptIn(ExperimentalTestApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SessionSwitchHostFindingsTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    private val pack = ContentPack.load()
    private val facts = OnDemandLocalFacts(storedEquipment = pack.equipment.map { it.copy(confirmed = true) })
    private fun awaitTag(tag: String) = compose.awaitOrDump(tag, 45_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    @Test fun aRefusedStartKeepsTheProposalReadableAndNotStartable() {
        var calls = 0
        compose.setContent { MaterialTheme { SessionSwitchSheetContent(pack, facts, false, {}, { _, _, done -> calls++; done(false, "Une séance est déjà en cours. Rien n'est écrit.") }) } }
        awaitTag("switch-tile-walk")
        compose.onNodeWithTag("switch-tile-walk").performScrollTo().performClick()
        compose.onNodeWithTag("switch-tile-WALK:ENDURANCE").performScrollTo().performClick()
        compose.onNodeWithTag("switch-tile-45").performScrollTo().performClick()
        awaitTag("switch-start")
        compose.onNodeWithTag("switch-start").performScrollTo().performClick()
        awaitTag("switch-start-error")
        assertEquals(1, calls)
        compose.onNodeWithTag("switch-proposal").assertExists()
        compose.onNodeWithTag("switch-proposal-title").assertExists()
        compose.onNodeWithTag("switch-start-error").assertTextEquals("Une séance est déjà en cours. Rien n'est écrit.")
        compose.onNodeWithTag("switch-start").assertIsNotEnabled()
        assertTrue(compose.onAllNodesWithTag("switch-none").fetchSemanticsNodes().isEmpty())
    }

    @Test fun theAssistantsWithoutEquipmentAnswerIsNotAskedAgain() {
        val initial = OnDemandConversationState(kind = SessionKind.STRENGTH, minutes = 45, fullEquipment = false, startedAt = 0)
        compose.setContent { MaterialTheme { SessionSwitchSheetContent(pack, facts, false, {}, { _, _, _ -> }, initialState = initial) } }
        compose.awaitOrDump("switch-proposal|switch-refusal", 45_000) {
            compose.onAllNodesWithTag("switch-proposal").fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithTag("switch-refusal").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("la question du matériel n'est pas reposée", compose.onAllNodesWithTag("switch-tile-saved").fetchSemanticsNodes().isEmpty())
    }

    @Test fun aDurationTheEngineAlreadyRefusedIsNeverOfferedAgain() {
        val initial = OnDemandConversationState(kind = SessionKind.MOBILITY, minutes = 15, startedAt = 0)
        compose.setContent { MaterialTheme { SessionSwitchSheetContent(pack, facts, false, {}, { _, _, _ -> }, initialState = initial) } }
        val tag = "switch-refusal-action-${OnDemandAction2027.SEE_WITH_MINUTES.name}"
        compose.awaitOrDump("switch-proposal|switch-refusal", 45_000) {
            compose.onAllNodesWithTag("switch-proposal").fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithTag("switch-refusal").fetchSemanticsNodes().isNotEmpty()
        }
        // Sur le moteur actuel (CW-ENGINES-003), 15 min est refusé avec « 16 min », puis 16 min aussi : un seul saut, jamais une boucle.
        var hops = 0
        while (compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() && hops < 5) {
            compose.onNodeWithTag(tag).performScrollTo().performClick(); hops++
            compose.awaitOrDump("switch-proposal|switch-refusal", 45_000) {
                compose.onAllNodesWithTag("switch-proposal").fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithTag("switch-refusal").fetchSemanticsNodes().isNotEmpty()
            }
        }
        assertTrue("au plus un saut par minute demandée : $hops", hops <= 2)
    }
}
