package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.ambition.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProofSource2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val p = pack.tests.single { it.id == "hang_max" }
    private val source = ProofSource("test", "synthetic-proof", now, null, "exact-canonical-head")
    private var state by mutableStateOf<ProofInspectionState?>(null)
    private var dark by mutableStateOf(false)
    private var returned = 0
    private var currentOpened = 0
    private fun fields(value: Double): List<ProofInspectionField> {
        val result = TestResult(source.id, p.id, value, now, true, true, context = "standardized", version = p.version,
            conditions = BenchmarkConditions("Pronation déclarée exactement, sans charge ajoutée.", warmupDose = 1), seconds = value)
        val entry = Entry("exact-canonical-head", source.id, "test", now, now, "UTC", Codec.json.encodeToString(result))
        return ProofInspectionScenes.content(SourceRef(source.kind, source.id, source.revision, now), entry, pack).fields
    }
    private fun show() {
        // Dialog has its own Android density; the system scale must be real, not only a parent local.
        RuntimeEnvironment.setFontScale(2f)
        compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
            MaterialTheme(if (dark) darkColorScheme() else lightColorScheme()) {
                Box(Modifier.size(360.dp, 720.dp)) {
                    Text("Mon ambition · onglet Preuves", Modifier.testTag("proof-parent-ambition"))
                    state?.let { shown -> ProofSource2027(shown,
                        onClose = { returned++; state = null },
                        onOpenCurrent = { currentOpened++; state = shown.copy(scene = ProofInspectionScene(
                            p.name, "Version actuelle · consultation distincte", "Cette consultation distincte ne remplace pas la preuve citée.",
                            fields(99.0), false, false)) }) }
                }
            }
        }
    }
    }
    private fun noClip(tag: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val result = layouts.first()
        assertEquals("The actual dialog must render at 200%", 2f, result.layoutInput.density.fontScale, .001f)
        assertFalse("360dp / 200% / $tag size=${result.size} constraints=${result.layoutInput.constraints} lines=${result.lineCount} width=${result.didOverflowWidth} height=${result.didOverflowHeight}", result.hasVisualOverflow)
    }

    @Test fun exactHistoricalSourceIsReadableAt360And200PercentAndReturnsToTheSameAmbition() {
        state = ProofInspectionState(source, scene = ProofInspectionScene(p.name, "Version citée · historique",
            "La version citée est conservée. Une modification existe, sans remplacer cette preuve.", fields(40.0), true, true))
        show()
        listOf(false, true).forEach { theme ->
            compose.runOnIdle { dark = theme }
            compose.onNodeWithTag("proof-source-status").performScrollTo().assertIsDisplayed()
            noClip("proof-source-status")
            compose.onNodeWithTag("proof-source-notice").performScrollTo().assertIsDisplayed()
            noClip("proof-source-notice")
            compose.onAllNodesWithText("40 s").onFirst().performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("proof-source-return").performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithTag("proof-source-return").performClick()
        compose.onNodeWithTag("proof-parent-ambition").assertTextEquals("Mon ambition · onglet Preuves").assertIsDisplayed()
        assertEquals(1, returned); assertEquals(0, currentOpened)
    }

    @Test fun aCurrentVersionRequiresItsOwnGestureAndIsNeverLabeledTheExactProof() {
        state = ProofInspectionState(source.copy(revision = null), scene = ProofInspectionScene("Source de la preuve",
            "Révision de la preuve non fournie", "Aucune version courante n’est ouverte automatiquement.", emptyList(), true, false))
        show()
        compose.onAllNodesWithTag("proof-source-field").assertCountEquals(0)
        compose.onNodeWithTag("proof-source-current-distinct").performScrollTo().performClick()
        compose.onNodeWithTag("proof-source-status").performScrollTo().assertTextEquals("Version actuelle · consultation distincte")
        compose.onAllNodesWithText("99 s").onFirst().performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertFalse(state!!.scene!!.exactCitation) }
        assertEquals(1, currentOpened); assertEquals(0, returned)
        compose.onAllNodesWithText("Demander").assertCountEquals(0)
    }

    @Test fun deletedOrInaccessibleEvidenceStaysUnknownAndTheReturnRemainsReachable() {
        state = ProofInspectionState(source, scene = ProofInspectionScene("Source de la preuve", "Source supprimée",
            "Une suppression canonique est enregistrée. Aucune ancienne valeur n’est restaurée.", emptyList(), false, false))
        show()
        compose.onNodeWithTag("proof-source-status").performScrollTo().assertTextEquals("Source supprimée")
        compose.onAllNodesWithTag("proof-source-field").assertCountEquals(0)
        compose.onAllNodesWithTag("proof-source-current-distinct").assertCountEquals(0)
        compose.runOnIdle { state = state!!.copy(scene = state!!.scene!!.copy(statusFr = "Source privée ou domaine non accessible")) }
        compose.onNodeWithTag("proof-source-status").performScrollTo().assertIsDisplayed()
        noClip("proof-source-status")
        compose.onNodeWithTag("proof-source-return").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("proof-parent-ambition").performScrollTo().assertIsDisplayed()
        assertEquals(1, returned); assertEquals(0, currentOpened)
    }
}
