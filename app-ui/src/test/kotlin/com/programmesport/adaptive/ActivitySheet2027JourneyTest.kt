package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.programmesport.experience.journal.*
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
 * Décisions CV-JOURNAL-5, 6 et 7 sur le banc, à 360 dp et police à 200 % : la fiche « Sortie et sources » dit sport, date
 * locale, état, provenance, distance, durées et trace avec les mots décidés, entiers ; « Retirer du journal sportif » ne
 * sort qu'après la confirmation ; une trace absente n'est pas dite « supprimée » et propose « Restaurer une trace ». Les
 * gestes sont relevés, rien n'est écrit (l'hôte réel est celui de Work et de Codex).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivitySheet2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private val intents = mutableListOf<SheetIntent2027>()
    private val paris = ZoneId.of("Europe/Paris")
    private val at = Instant.parse("2026-10-18T05:42:00Z").toEpochMilli()

    private fun outing(trace: TraceState2027, reasons: Set<NotRetainedReason2027> = emptySet()) = ActivitySheet.scene(ActivitySheetInput2027(
        sportId = "walk", startUtcMillis = at, zone = paris, outdoor = true, distanceM = 8432.7, elapsedS = 4320, activeS = 3900,
        durationCase = if (reasons.isEmpty()) ActivityDurations.Case.PAUSES_MEASURED else ActivityDurations.Case.DATA_GAPS,
        provenance = listOf(
            FieldProvenance2027(SheetField2027.SPORT, SourceKind2027.USER_CHOICE),
            FieldProvenance2027(SheetField2027.DISTANCE, SourceKind2027.GPS_TRACE),
            FieldProvenance2027(SheetField2027.TOTAL_DURATION, SourceKind2027.GPS_TRACE),
            FieldProvenance2027(SheetField2027.ACTIVE_DURATION, SourceKind2027.GPS_TRACE),
        ),
        status = JournalStatusInput2027(true, reasons), trace = trace,
    ))

    private fun show(scene: ActivitySheetScene2027) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Surface(Modifier.size(DpSize(360.dp, 800.dp))) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                        ActivitySheet2027(scene, onIntent = { intents += it })
                    }
                }
            }
        }
    }

    private fun texts(): List<String> = compose.onAllNodes(SemanticsMatcher("texte") { it.config.contains(SemanticsProperties.Text) }, useUnmergedTree = true)
        .fetchSemanticsNodes().flatMap { n -> n.config[SemanticsProperties.Text].map { it.text } }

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

    @Test fun aRetainedOutingReadsInTheDecidedOrderAndRemovesOnlyAfterConfirmation() {
        show(outing(TraceState2027.PRESENT))
        compose.onNodeWithTag("activity-sheet-title").assertTextEquals("Sortie et sources")
        compose.onNodeWithTag("activity-sheet-sport").assertTextEquals("Marche")
        compose.onNodeWithTag("activity-sheet-date").assertTextEquals("dim. 18 oct., 07:42")
        compose.onNodeWithTag("activity-sheet-status").assertDoesNotExist()
        val all = texts()
        val order = listOf("Sortie et sources", "Marche", "dim. 18 oct., 07:42", "Type · votre choix", "Distance · trace GPS", "Distance mesurée", "8,4 km",
            "Durée totale", "1 h 12", "du départ à l'arrêt, pauses comprises", "Durée active", "1 h 05", "Pauses exclues. Sert de référence.",
            "Consulter la trace GPS", "Corriger les informations", "Retirer du journal sportif", "La trace GPS reste sur l'appareil.")
        val idx = order.map { w -> all.indexOf(w).also { assertTrue("« $w » absent de ${all}", it >= 0) } }
        assertEquals("ordre de la fiche", idx.sorted(), idx)
        assertFalse(all.any { "définitivement" in it || "secondes" in it || "Outdoor GPS" in it })
        assertNothingCut()

        compose.onNodeWithTag("activity-sheet-trace-open").performScrollTo().performClick()
        compose.onNodeWithTag("activity-sheet-correct").performScrollTo().performClick()
        assertEquals(listOf(SheetIntent2027.OpenTrace, SheetIntent2027.Correct), intents)

        compose.onNodeWithTag("activity-sheet-remove").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("rien n'est retiré avant la confirmation", 2, intents.size)
        compose.onNodeWithText("Retirer cette sortie du journal sportif ?").assertIsDisplayed()
        compose.onNodeWithText("Elle ne comptera plus dans Progrès ni pour le Coach. La trace GPS reste sur l'appareil, mais cette sortie ne pourra plus être ajoutée de nouveau au journal.").assertIsDisplayed()
        compose.onNodeWithTag("activity-sheet-remove-cancel").performClick()
        compose.waitForIdle()
        assertEquals(2, intents.size)
        compose.onNodeWithTag("activity-sheet-remove").performScrollTo().performClick()
        compose.onNodeWithTag("activity-sheet-remove-confirm").assertTextEquals("Retirer").performClick()
        compose.waitForIdle()
        assertEquals(SheetIntent2027.Remove, intents.last())
    }

    @Test fun anIncompleteOutingWithoutItsTraceSaysWhyWithoutAlertAndOffersARestore() {
        show(outing(TraceState2027.ABSENT, setOf(NotRetainedReason2027.DATA_GAPS)))
        compose.onNodeWithTag("activity-sheet-status-label").assertTextEquals("Trace incomplète · hors comparaison")
        compose.onNodeWithTag("activity-sheet-status-sentence").assertTextEquals("Données interrompues : cette sortie ne sert pas de référence.")
        val all = texts()
        assertFalse("pas d'« À relire » pour une sortie non retenue", "À relire" in all)
        assertFalse("pas d'action d'arbitrage", all.any { "Choisissez" in it })
        compose.onNodeWithTag("activity-sheet-trace-label").assertTextEquals("Trace GPS absente de cet appareil")
        assertTrue("Supprimée, ou pas encore restaurée depuis son fichier de sauvegarde. L'activité reste dans votre journal." in all)
        assertFalse(all.any { "supprimée de cet appareil" in it || "reste sur l'appareil" in it })
        assertTrue("Le retrait ne supprime aucune trace GPS." in all)
        assertNothingCut()
        compose.onNodeWithTag("activity-sheet-trace-action").assertTextEquals("Restaurer une trace").performScrollTo().performClick()
        assertEquals(listOf<SheetIntent2027>(SheetIntent2027.RestoreTrace), intents)
    }
}
