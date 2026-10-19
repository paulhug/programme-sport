package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.programmesport.experience.planning.*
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
 * L-CL-27 « Temps disponible pour mes séances » sur le banc de DÉMONSTRATION, petite fenêtre 360 × 640 dp : sept jours
 * non renseignés, un budget choisi et confirmé, une modification annulée sans rien écrire, le dernier budget effacé,
 * une saisie refusée, la séance qui tient dans le budget, la contradiction dite, police 200 %, TalkBack, rotation et
 * réouverture. Captures synthétiques : elles ne valent pas un essai sur téléphone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w360dp-h640dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeeklyBudget2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val saves = mutableListOf<WeeklyBudgetIntent.Save>()
    private val dir = File(System.getProperty("captures.dir") ?: "/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/ui-captures/budget2027")

    private fun themed(scale: Float = 1f, content: @Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) { Surface(Modifier.fillMaxSize()) { content() } }
        }
    }

    private fun host(input: PlanningInput2027, scale: Float = 1f) = themed(scale) {
        Planning2027Prototype(input, Planning2027Demo.ids(), onBudget = { saves += it })
    }

    private fun capture(name: String) {
        compose.waitForIdle(); dir.mkdirs()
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

    // L'action d'accessibilité : le reçu en bas d'écran peut couvrir le bouton sur une petite fenêtre.
    private fun openEditor() { compose.onNodeWithTag("budget-edit").performScrollTo().performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle() }

    @Test fun sevenUnsetDaysThenOneBudgetChosenConfirmedAndShownAfterReopening() {
        host(Planning2027Demo.budgetUnset)
        compose.onNodeWithTag("budget-summary").performScrollTo().assertTextEquals("Aucun temps renseigné")
        compose.onNodeWithTag("budget-day-1").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Lundi, non renseigné")))
        capture("01-sept-jours-non-renseignes")
        openEditor()
        compose.onNodeWithTag("budget-save").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("budget-edit-day-2").performScrollTo().performClick()
        compose.onNodeWithTag("budget-preset-45").performScrollTo().performClick()
        compose.onNodeWithTag("budget-edit-day-2").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Mardi, 45 minutes, modifié, non enregistré")))
        compose.onNodeWithTag("budget-save").performScrollTo().performClick()
        compose.onNodeWithText("Mardi : Non renseigné → 45 min").assertExists()
        assertTrue("rien n'est écrit avant la confirmation", saves.isEmpty())
        compose.onNodeWithTag("budget-confirm").performClick()
        assertEquals(listOf(WeeklyBudgetIntent.Save(WeeklyBudget2027(mapOf(2 to 45)))), saves)
        compose.onNodeWithTag("budget-receipt", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("budget-summary").performScrollTo().assertTextEquals("Renseigné pour 1 jour sur 7")
        // Réouverture : la valeur conservée revient, rien n'est changé.
        openEditor()
        compose.onNodeWithTag("budget-edit-day-2").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Mardi, 45 minutes")))
        compose.onNodeWithTag("budget-unchanged").assertExists()
    }

    @Test fun aChangeCancelledWritesNothingAndClearingTheLastBudgetSaysAllDaysAreUnset() {
        host(Planning2027Demo.budgetSet)
        openEditor()
        compose.onNodeWithTag("budget-edit-day-3").performScrollTo().performClick()
        compose.onNodeWithTag("budget-preset-30").performScrollTo().performClick()
        compose.onNodeWithTag("budget-cancel").performScrollTo().performClick()
        assertTrue(saves.isEmpty())
        compose.onNodeWithTag("budget-day-3").performScrollTo().assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Mercredi, 45 minutes")))
        openEditor()
        compose.onNodeWithTag("budget-edit-day-3").performScrollTo().performClick()
        compose.onNodeWithTag("budget-clear").performScrollTo().performClick()
        compose.onNodeWithTag("budget-save").performScrollTo().performClick()
        compose.onNodeWithText("Mercredi : 45 min → Non renseigné").assertExists()
        compose.onNodeWithTag("budget-confirm").performClick()
        assertEquals(WeeklyBudget2027(), saves.single().budget)
        compose.onNodeWithText("Temps disponible effacé : les sept jours sont non renseignés", substring = true).assertExists()
        compose.onNodeWithTag("budget-summary").performScrollTo().assertTextEquals("Aucun temps renseigné")
    }

    @Test fun anInvalidValueIsRefusedWithItsReasonAndNothingChanges() {
        host(Planning2027Demo.budgetUnset)
        openEditor()
        compose.onNodeWithTag("budget-edit-day-5").performScrollTo().performClick()
        compose.onNodeWithTag("budget-other").performScrollTo().performClick()
        compose.onNodeWithTag("budget-other-field").performScrollTo().performTextInput("5")
        compose.onNodeWithTag("budget-other-ok").performScrollTo().performClick()
        compose.onNodeWithTag("budget-other-error", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("budget-save").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("budget-other-field").performTextReplacement("35")
        compose.onNodeWithTag("budget-other-ok").performScrollTo().performClick()
        compose.onNodeWithTag("budget-edit-day-5").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Vendredi, 35 minutes, modifié, non enregistré")))
    }

    @Test fun theSessionThatFitsAndTheContradictionAreSaidWithoutInventingADay() {
        host(Planning2027Demo.budgetSet)
        compose.onNodeWithTag("planning-budget-${Planning2027Demo.footing}", useUnmergedTree = true).performScrollTo().assertTextEquals("Tient dans vos 45 min du mercredi")
        val k = Planning2027Demo.judoContradictory
        compose.onNodeWithTag("planning-nature-$k", useUnmergedTree = true).performScrollTo().assertTextEquals(PlanningAgenda.CONTRADICTORY)
        compose.onNodeWithTag("planning-detail-$k", useUnmergedTree = true).assertTextContains("Rétablissez la date", substring = true)
        compose.onNodeWithTag("planning-restore-$k").assertExists()
        capture("02-seance-et-contradiction")
    }

    @Test fun atLargeTextOnASmallWindowNothingIsCut() {
        host(Planning2027Demo.budgetSet, scale = 2f)
        compose.onNodeWithTag("budget-section").performScrollTo()
        assertNothingCut()
        capture("03-section-200")
        openEditor()
        compose.onNodeWithTag("budget-edit-day-3").performScrollTo().performClick()
        assertNothingCut()
        capture("04-feuille-200")
    }

    @Test fun theDraftSurvivesRotationAndIsNeverWrittenByIt() {
        val restore = StateRestorationTester(compose)
        restore.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Surface { Column(Modifier.verticalScroll(rememberScrollState())) {
                    WeeklyBudgetSheet2027(WeeklyBudget2027(mapOf(2 to 45)), onSave = { saves += it }, onCancel = {})
                } }
            }
        }
        compose.onNodeWithTag("budget-edit-day-6").performScrollTo().performClick()
        compose.onNodeWithTag("budget-preset-90").performScrollTo().performClick()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("budget-edit-day-6").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Samedi, 1 heure 30, modifié, non enregistré")))
        compose.onNodeWithTag("budget-edit-day-2").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Mardi, 45 minutes")))
        assertTrue(saves.isEmpty())
        compose.onNodeWithTag("budget-save").performScrollTo().assertIsEnabled()
    }
}
