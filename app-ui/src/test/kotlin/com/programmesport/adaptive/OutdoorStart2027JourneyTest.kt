package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.programmesport.OutdoorLocationStatus
import com.programmesport.TravelMode
import com.programmesport.experience.outdoor.*
import java.time.Instant
import java.time.ZoneId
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
 * Décisions CV-OUTDOOR-1, 2 et 3 sur le banc : « Commencer » (ou « Démarrer une sortie ») ouvre la feuille « Commencer la
 * sortie » ; le type est présélectionné d'après le parcours, ou choisi par la personne ; « Enregistrer » porte le type
 * affiché ; la ligne d'état de la page sortie et la barre de reprise disent l'état avec les mots de la décision, entiers
 * à 360 dp et 200 %. Les gestes sont relevés, rien n'est écrit (l'hôte réel est celui de Work).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorStart2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private val intents = mutableListOf<StartIntent2027>()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-18T09:30:00Z").toEpochMilli()
    private val tenFortyTwo = Instant.parse("2026-10-18T08:42:00Z").toEpochMilli()

    private fun themed(scale: Float = 1f, width: Int = 411, content: @Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Surface(Modifier.size(DpSize(width.dp, 891.dp))) { content() }
            }
        }
    }

    /** L'entrée d'Outdoor et sa feuille, comme l'hôte les tiendra : le type touché est gardé, la feuille se ferme sur un geste. */
    @Composable
    private fun Entry(travel: TravelMode?, routeName: String?) {
        var open by remember { mutableStateOf(false) }
        var chosen by remember { mutableStateOf<OutdoorKind2027?>(null) }
        val entry = OutdoorStart.entry(hasRoute = travel != null, outingOpen = false)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
            OutdoorRouteActions2027(OutdoorStart.DOWNLOAD_FR.takeIf { travel != null }, {}, entry.labelFr) { if (entry.opensSheet) open = true }
        }
        if (open) OutdoorStartSheet2027(OutdoorStart.scene(OutdoorStartInput2027(travel, routeName, chosen)), onKind = { chosen = it },
            onIntent = { intents += it; open = false })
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

    @Test fun commencerOpensTheSheetPreselectedFromTheRouteAndEnregistrerCarriesTheShownKind() {
        themed { Entry(TravelMode.WALK, "Boucle des étangs") }
        compose.onNodeWithTag("outdoor-action-primary").assertTextEquals("Commencer").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("outing-start-title").assertTextEquals("Commencer la sortie")
        compose.onNodeWithTag("outing-start-route").assertTextEquals("Boucle des étangs")
        // Les sept types, dans l'ordre ; Marche présélectionnée (un parcours Marche n'est jamais une randonnée).
        val kinds = compose.onAllNodes(hasAnyAncestor(hasTestTag("outing-start-kinds")) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
        kinds.assertCountEquals(7)
        compose.onNodeWithTag("outing-start-kind-walk").assertIsSelected().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("outing-start-kind-hike").assertIsNotSelected()
        compose.onNodeWithText(OutdoorStart.CONSENT_FR, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("outing-start-follow").assertTextEquals("Suivre sans enregistrer")
        compose.onNodeWithTag("outing-start-cancel").assertTextEquals("Annuler")
        compose.onAllNodesWithText("Confirmer").assertCountEquals(0)
        // La personne choisit Course : « Enregistrer » porte Course.
        compose.onNodeWithTag("outing-start-kind-run").performScrollTo().performClick()
        compose.onNodeWithTag("outing-start-kind-run").assertIsSelected()
        compose.onNodeWithTag("outing-start-kind-walk").assertIsNotSelected()
        compose.onNodeWithTag("outing-start-record").performScrollTo().assertTextEquals("Enregistrer").assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(listOf<StartIntent2027>(StartIntent2027.Record(OutdoorKind2027.RUN)), intents)
        compose.onAllNodesWithTag("outing-start").assertCountEquals(0)
    }

    @Test fun withoutARouteDemarrerUneSortieAsksTheKindAndOffersNoFollowing() {
        themed { Entry(null, null) }
        compose.onNodeWithTag("outdoor-action-primary").assertTextEquals("Démarrer une sortie").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag("outing-start-follow").assertCountEquals(0)
        compose.onAllNodesWithTag("outing-start-route").assertCountEquals(0)
        compose.onAllNodes(hasAnyAncestor(hasTestTag("outing-start-kinds")) and isSelected()).assertCountEquals(0)
        compose.onNodeWithTag("outing-start-why").assertTextEquals("Choisissez le type de sortie.")
        compose.onNodeWithTag("outing-start-record").performScrollTo().assertIsNotEnabled().performClick()
        assertTrue("aucun départ sans type choisi", intents.isEmpty())
        compose.onNodeWithTag("outing-start-kind-hike").performScrollTo().performClick()
        compose.onAllNodesWithTag("outing-start-why").assertCountEquals(0)
        compose.onNodeWithTag("outing-start-record").performScrollTo().assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(listOf<StartIntent2027>(StartIntent2027.Record(OutdoorKind2027.HIKE)), intents)
    }

    @Test fun followingWithoutRecordingAndCancelAreTheirOwnGestures() {
        themed { Entry(TravelMode.BIKE, "Canal") }
        compose.onNodeWithTag("outdoor-action-secondary").assertTextContains("Télécharger")
        compose.onNodeWithTag("outdoor-action-primary").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("outing-start-kind-bike").assertIsSelected()
        compose.onNodeWithTag("outing-start-follow").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("outdoor-action-primary").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("outing-start-cancel").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf(StartIntent2027.FollowOnly, StartIntent2027.Cancel), intents)
    }

    @Test fun duringAStartTheButtonsWaitAndTheHostAnswerIsSaid() {
        val scene = OutdoorStart.scene(OutdoorStartInput2027(TravelMode.RUN, "Parc", starting = true))
        themed { Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
            OutdoorStart2027(scene, {}, { intents += it }, messageFr = "Localisation refusée : aucun enregistrement n'a démarré.")
        } }
        compose.onNodeWithTag("outing-start-record").assertIsNotEnabled()
        compose.onNodeWithTag("outing-start-follow").assertIsNotEnabled()
        compose.onNodeWithTag("outing-start-message").assertTextEquals("Localisation refusée : aucun enregistrement n'a démarré.")
    }

    @Test fun at360dpAnd200PercentTheSheetKeepsEveryWordAndEveryButton() {
        val scene = OutdoorStart.scene(OutdoorStartInput2027(TravelMode.WALK, "Boucle des étangs et du moulin"))
        themed(scale = 2f, width = 360) { Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            OutdoorStart2027(scene, {}, { intents += it })
        } }
        assertNothingCut()
        listOf("outing-start-cancel", "outing-start-follow", "outing-start-record").forEach {
            compose.onNodeWithTag(it).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithTag("outing-start-kind-long_distance").performScrollTo().assertIsDisplayed()
    }

    @Test fun theRecordingLineSitsUnderTheTitleWithItsWordsAndOneReading() {
        var settings = 0
        val live = OutingRecording.line(OutingRecordingInput2027(OutdoorRecordingPhase2027.RECORDING, 2_400.0, 18 * 60_000L + 5_000, tenFortyTwo,
            silenceS = 75), now, zone)!!
        val off = OutingRecording.line(OutingRecordingInput2027(OutdoorRecordingPhase2027.RECORDING, 2_400.0, 18 * 60_000L, tenFortyTwo,
            location = OutdoorLocationStatus.DISABLED), now, zone)!!
        val cut = OutingRecording.line(OutingRecordingInput2027(OutdoorRecordingPhase2027.INTERRUPTED, 2_400.0, null, tenFortyTwo), now, zone)!!
        themed(scale = 2f, width = 360) { Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Box(Modifier.testTag("live")) { OutingRecordingLine2027(live) }
            Box(Modifier.testTag("off")) { OutingRecordingLine2027(off) { settings++ } }
            Box(Modifier.testTag("cut")) { OutingRecordingLine2027(cut) }
        } }
        fun under(tag: String, inner: String) = compose.onNode(hasTestTag(inner) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
        under("live", "outing-recording-text").assertTextEquals("Enregistrement · 2,4 km mesurés · 18 min écoulées")
        under("live", "outing-recording-signal").assertTextEquals("Signal GPS perdu · dernière position il y a 1 min")
        under("live", "outing-recording-detail").assertTextEquals("La trace aura un trou : rien n'est mesuré tant qu'il ne revient pas.")
        compose.onNode(hasContentDescription(live.accessibilityFr)).assertExists()
        under("cut", "outing-recording-text").assertTextEquals("Enregistrement interrompu · dernière mesure à 10:42")
        under("cut", "outing-recording-detail").assertTextEquals(
            "Le téléphone a arrêté l'enregistrement. Ce qui a été mesuré est gardé ; la période sans mesure restera un trou.")
        assertNothingCut()
        compose.onNode(hasTestTag("outing-recording-action") and hasAnyAncestor(hasTestTag("off"))).performScrollTo()
            .assertTextEquals("Réglages de localisation").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, settings)
        compose.onAllNodes(hasTestTag("outing-recording-action"), useUnmergedTree = true).assertCountEquals(1)
    }

    @Test fun outsideOutdoorTheResumeBarSaysTheOutingAndATouchOpensIt() {
        var opened = 0
        fun badge(p: OutdoorRecordingPhase2027) = OutingRecording.badge(OutingRecordingInput2027(p, 2_400.0, 18 * 60_000L, tenFortyTwo), now, zone)!!
        val live = badge(OutdoorRecordingPhase2027.RECORDING)
        themed(scale = 2f, width = 360) { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.testTag("bar-live")) { LiveOutingBar(live, { opened++ }) }
            Box(Modifier.testTag("bar-paused")) { LiveOutingBar(badge(OutdoorRecordingPhase2027.PAUSED), { opened++ }) }
            Box(Modifier.testTag("bar-cut")) { LiveOutingBar(badge(OutdoorRecordingPhase2027.INTERRUPTED), { opened++ }) }
            OutdoorNotice2027(live.noticeFr, live.openFr, { opened++ })
        } }
        fun text(tag: String) = compose.onNode(hasTestTag("live-outing-bar-text") and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
        text("bar-live").assertTextEquals("Sortie en cours · 2,4 km · 18 min")
        text("bar-paused").assertTextEquals("Sortie en pause · touchez pour reprendre")
        text("bar-cut").assertTextEquals("Sortie interrompue · dernière mesure à 10:42 · reprendre ou terminer")
        compose.onNode(hasContentDescription("Sortie en cours, 2,4 km, 18 min. Ouvre la page de la sortie.")).assertHasClickAction()
        assertNothingCut()
        compose.onNodeWithText("Sortie en cours · 2,4 km", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Ouvrir").performClick()
        compose.onAllNodesWithTag("live-outing-bar").onFirst().performClick()
        assertEquals(2, opened)
    }
}
