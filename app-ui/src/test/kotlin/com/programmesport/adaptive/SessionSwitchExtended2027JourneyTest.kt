package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.experience.training.OnDemandAction2027
import com.programmesport.experience.training.RefusalAction2027
import com.programmesport.experience.training.SessionSwitch
import com.programmesport.experience.training.SwitchChoice
import com.programmesport.experience.training.SwitchProposal
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * « Changer ma séance » étendu (CV-SEANCE-3, 4, 7, 8) sur le catalogue de DÉMONSTRATION : piscine surveillée jamais
 * cochée d'office, refus prévisible avec ses actions, matériel sur place, proposition unique avec « À savoir »,
 * « Voir la séance complète » et « Commencer », séance prévue gardée, rien de coupé à 360 dp × 200 %.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h2000dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionSwitchExtended2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private var proposal by mutableStateOf<SwitchProposal?>(null)
    private var choice: SwitchChoice? = null
    private val actions = mutableListOf<RefusalAction2027>()
    private var started = 0
    private var kept = 0
    private val dir = File(System.getProperty("ui.captures.dir")
        ?: "/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/ui-captures/session-switch-2027")

    private fun show(scale: Float = 1f) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Surface { Column(Modifier.verticalScroll(rememberScrollState())) {
                    SessionSwitchExtendedDemoHost(proposal = proposal, onStart = { started++ }, onKeep = { kept++ }, onAction = { actions += it }, onChoice = { choice = it })
                } }
            }
        }
    }

    private fun capture(name: String) {
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun assertNothingCut() {
        compose.onAllNodes(SemanticsMatcher("texte") { it.config.contains(SemanticsProperties.Text) }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            val layouts = mutableListOf<TextLayoutResult>()
            n.config.getOrElseNullable(SemanticsActions.GetTextLayoutResult) { null }?.action?.invoke(layouts)
            layouts.forEach { l ->
                assertFalse("« ${l.layoutInput.text} » coupé", l.didOverflowHeight)
                (0 until l.lineCount).forEach { i -> assertFalse("« ${l.layoutInput.text} » : ellipse", l.isLineEllipsized(i)) }
            }
        }
    }

    @Test fun swimmingWaitsForTheSupervisedPoolThenGoesOn() {
        show()
        compose.onNodeWithTag("switch-promise").assertTextEquals(SessionSwitch.PROMISE_FR)
        compose.onNodeWithTag("switch-tile-swim").performClick()
        compose.onNodeWithTag("switch-question").assertTextEquals("Où nagez-vous aujourd'hui ?")
        compose.onNodeWithTag("switch-confirm-box").assertIsOff()
        compose.onNodeWithTag("switch-continue").assertIsNotEnabled()
        compose.onNodeWithTag("switch-confirm-required").assertTextEquals("Cochez la piscine surveillée pour voir la séance.")
        capture("01-natation-confirmation-411")
        compose.onNodeWithTag("switch-confirm-box").performClick().assertIsOn()
        compose.onNodeWithTag("switch-confirm-required").assertDoesNotExist()
        compose.onNodeWithTag("switch-continue").assertIsEnabled().performClick()
        compose.onNodeWithTag("switch-question").assertTextEquals("Combien de temps avez-vous ?")
        assertEquals(true, choice?.confirmed)
        compose.onNodeWithTag("switch-keep").assertTextEquals("Garder « Haut du corps »")
    }

    @Test fun vmaWithoutTestShowsTheRefusalAndItsActionsAndBackReturnsToTheTypes() {
        show()
        compose.onNodeWithTag("switch-tile-run").performClick()
        compose.onNodeWithText(com.programmesport.experience.training.OnDemandWords.LONG_RUN_CHIP_FR).assertExists()
        compose.onNodeWithTag("switch-tile-vma").performClick()
        compose.onNodeWithTag("switch-refusal").assertExists()
        compose.onNodeWithText("Ces séances se calculent avec un test Luc Léger de moins de 28 jours.").assertExists()
        compose.onNodeWithTag("switch-tile-45").assertDoesNotExist()
        compose.onNodeWithTag("switch-start").assertDoesNotExist()
        capture("02-vma-refus-411")
        compose.onNodeWithTag("switch-refusal-action-TAKE_LUC_LEGER").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(OnDemandAction2027.TAKE_LUC_LEGER, actions.single().action)
        compose.onNodeWithTag("switch-refusal-action-SEE_EASY_RUN").assertExists()
        compose.onNodeWithTag("switch-back").performClick()
        compose.onNodeWithTag("switch-question").assertTextEquals("Quel type de séance ?")
        compose.onNodeWithTag("switch-keep").performClick()
        assertEquals(1, kept)
    }

    @Test fun strengthOnSiteEquipmentThenOneProposalWithKnowSeeFullAndStart() {
        show()
        compose.onNodeWithTag("switch-tile-strength").performClick()
        compose.onNodeWithTag("switch-question").assertTextEquals("Quelle pratique ?")
        compose.onNodeWithTag("switch-tile-strength").performClick()
        compose.onNodeWithTag("switch-tile-upper").performClick()
        compose.onNodeWithTag("switch-tile-45").performClick()
        compose.onNodeWithTag("switch-question").assertTextEquals("Avec quel matériel ?")
        compose.onNodeWithTag("switch-tile-saved").assertIsNotEnabled()
        compose.onNodeWithText("Aucun matériel enregistré").assertExists()
        compose.onNodeWithTag("switch-tile-onsite").performClick()
        compose.onNodeWithTag("switch-onsite-dumbbells").performClick().assertIsOn()
        capture("03-materiel-sur-place-411")
        compose.onNodeWithTag("switch-continue").performClick()
        assertEquals(setOf("dumbbells"), choice?.onSite)
        assertEquals(0, started)
        proposal = SessionSwitchExtendedDemo.ready
        compose.waitForIdle()
        compose.onNodeWithTag("switch-question").assertTextEquals("Proposition prête")
        compose.onNodeWithText("Développé couché aux haltères · 4 × 8 · Charge à choisir sur place (Paire d'haltères)", substring = true).assertExists()
        compose.onNodeWithTag("switch-know").assertExists()
        compose.onAllNodesWithText("Plus courte que vos 45 min", substring = true).assertCountEquals(1)
        compose.onNodeWithTag("switch-detail").assertTextEquals("Voir la séance complète")
        capture("04-proposition-411")
        compose.onNodeWithTag("switch-start").performClick()
        assertEquals(1, started)
    }

    @Test fun largeTextOnANarrowScreenCutsNothingAlongTheWholePath() {
        show(2f)
        assertNothingCut()
        compose.onNodeWithTag("switch-tile-swim").performClick()
        assertNothingCut(); capture("05-natation-360-200")
        compose.onNodeWithTag("switch-confirm-box").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("switch-continue").performClick()
        compose.onNodeWithTag("switch-back").performClick()
        compose.onNodeWithTag("switch-back").performClick()
        compose.onNodeWithTag("switch-tile-hyrox").performClick()
        compose.onNodeWithText("Les séances HYROX suivent votre objectif HYROX.").assertExists()
        compose.onNodeWithTag("switch-refusal-action-CREATE_HYROX_GOAL").assertHeightIsAtLeast(48.dp)
        assertNothingCut(); capture("06-hyrox-360-200")
        compose.onNodeWithTag("switch-back").performClick()
        compose.onNodeWithTag("switch-tile-strength").performClick()
        compose.onNodeWithTag("switch-tile-strength").performClick()
        compose.onNodeWithTag("switch-tile-full").performClick()
        compose.onNodeWithTag("switch-tile-other").performClick()
        compose.onNodeWithTag("switch-other-ok").performClick()
        assertTrue(choice?.minutes in 15..120)
        proposal = SessionSwitchExtendedDemo.ready
        compose.onNodeWithTag("switch-tile-none").performClick()
        compose.waitForIdle()
        assertNothingCut(); capture("07-proposition-360-200")
        compose.onNodeWithTag("switch-start").assertHeightIsAtLeast(52.dp)
    }
}
