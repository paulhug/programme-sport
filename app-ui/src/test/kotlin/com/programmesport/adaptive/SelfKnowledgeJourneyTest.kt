package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.platform.LocalConfiguration
import com.programmesport.experience.copilot.AskAction
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.self.*
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RobolectricTestRunner

/**
 * Parcours SYNTHÉTIQUE de la surface P8, sans croyance réelle ni écriture. Captures : `SELF_TOUR=1`,
 * dossier `SELF_OUT`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp")
class SelfKnowledgeJourneyTest {
    @get:Rule val compose = createComposeRule()

    // Fixture SYNTHÉTIQUE : libellés, preuves, états et dates ne décrivent aucune personne réelle.
    private val syntheticModel = SelfKnowledge.present(
        findings = listOf(
            SelfBeliefFinding(
                id = "synthetic-frequency",
                statementFr = "Tu as enregistré des séances plusieurs semaines de suite.",
                nature = SelfKnowledgeNature.INFERRED,
                confidence = SelfKnowledgeConfidence.CONDITIONAL_TREND,
                evidence = listOf(
                    SelfBeliefEvidence("Séance enregistrée", SelfNode.Activity("synthetic-activity")),
                    SelfBeliefEvidence("Séance guidée", SelfNode.Session("synthetic-session")),
                ),
                reviewedOn = LocalDate.of(2026, 10, 20),
            ),
        ),
        proposals = listOf(
            SelfProposalFinding("synthetic-proposed", "Proposition à examiner", SelfProposalStatus.PROPOSED, false),
            SelfProposalFinding("synthetic-refused", "Proposition refusée", SelfProposalStatus.REFUSED, false),
            SelfProposalFinding("synthetic-validated", "Proposition validée", SelfProposalStatus.VALIDATED, false),
        ),
        emptyReasonFr = "Données synthétiques.",
    )

    private fun capture(name: String) {
        if (System.getenv("SELF_TOUR") != "1") return
        val out = File(System.getenv("SELF_OUT") ?: "build/screenshots/ce-que-je-sais").apply { mkdirs() }
        compose.waitForIdle()
        val bitmap = compose.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun has(tag: String) =
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun journey(name: String) {
        val opened = mutableStateListOf<AskAction>()
        compose.setContent {
            val dark = (LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SelfKnowledge2027(syntheticModel, { opened += it }, synthetic = true)
                }
            }
        }
        compose.onNodeWithTag("self-knowledge-synthetic").assertExists()
        compose.onNodeWithTag("self-belief-statement-synthetic-frequency").assertTextContains("Tu as enregistré des séances plusieurs semaines de suite.")
        compose.onNodeWithText("Nature : Déduit").assertExists()
        compose.onNodeWithText("Confiance : tendance à confirmer").assertExists()
        compose.onNodeWithTag("self-belief-reviewed-synthetic-frequency").assertTextContains("20 octobre 2026", substring=true)
        compose.onNodeWithTag("self-proposal-synthetic-proposed").assertExists()
        compose.onNodeWithTag("self-proposal-synthetic-refused").assertExists()
        compose.onNodeWithTag("self-proposal-synthetic-validated").assertExists()
        capture("$name-croyances")

        compose.onNodeWithTag("self-belief-challenge-synthetic-frequency").performScrollTo().performClick()
        compose.awaitOrDump("contestation préparée") { has("self-correction") }
        compose.onNodeWithTag("self-correction").assertExists()
        compose.onNodeWithText("correction à définir avec toi").assertExists()
        compose.onNodeWithTag("action-confirm").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Correction à venir avec l'intégration").assertExists()
        capture("$name-correction-preparee")
        compose.onNodeWithTag("action-dismiss").performScrollTo().performClick()
        compose.awaitOrDump("contestation fermée") { !has("self-correction") }
        assertFalse(has("self-correction"))

        compose.onNodeWithTag("self-proof-synthetic-frequency-0").performScrollTo().performClick()
        compose.onNodeWithTag("self-proof-synthetic-frequency-1").performScrollTo().performClick()
        assertEquals(
            listOf(
                AskAction.Open(SelfNode.Activity("synthetic-activity")),
                AskAction.Open(SelfNode.Session("synthetic-session")),
            ),
            opened,
        )
    }

    @Test fun light() = journey("clair")

    @Test
    @Config(qualifiers = "fr-rFR-w360dp-h800dp-night")
    fun dark() = journey("sombre")

    @Test
    @Config(fontScale = 2f)
    fun largeText() = journey("grand")
}
