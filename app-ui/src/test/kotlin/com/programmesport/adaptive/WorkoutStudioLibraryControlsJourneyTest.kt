package com.programmesport.adaptive

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.cancel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkoutStudioLibraryControlsJourneyTest {
    @get:Rule val compose = createComposeRule()

    private fun draft() = WorkoutDraft(name = "Ma séance sauvegardée", steps = listOf(
        Step("personal-squat", "squat", Block.MAIN, 2, reps = 8, rest = 60, rir = 4,
            instruction = "Geste contrôlé", purpose = "Choix synthétique"),
    ))

    @Test
    @Config(fontScale = 2f)
    fun largeTextKeepsOpeningAndDeletionReadableAndOpensTheExactSavedDraft() {
        val model = AppModel(ApplicationProvider.getApplicationContext<Application>())
        val saved = compose.repositoryFixture { model.repo.reset(); model.repo.saveWorkoutTemplate(draft()) }
        var opened: WorkoutDraft? = null
        compose.setContent {
            val state by model.state.collectAsState()
            val busy by model.busy.collectAsState()
            MaterialTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    WorkoutStudioLibrary(model, state, busy, null, { opened = it }, { fail("No deletion requested") })
                }
            }
        }
        try {
            compose.awaitOrDump("library loaded") { compose.onAllNodesWithText("Ouvrir dans l’atelier").fetchSemanticsNodes().isNotEmpty() }
            for (label in listOf("Ouvrir dans l’atelier", "Supprimer")) {
                val text = compose.onNodeWithText(label, useUnmergedTree = true)
                text.performScrollTo().assertIsDisplayed()
                val results = mutableListOf<TextLayoutResult>()
                text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
                val layout = results.single()
                println("STUDIO_LIBRARY_LAYOUT label=$label size=${layout.size} paragraph=${layout.multiParagraph.width} constraints=${layout.layoutInput.constraints} lines=${layout.lineCount} widthOverflow=${layout.didOverflowWidth} heightOverflow=${layout.didOverflowHeight} maxLines=${layout.layoutInput.maxLines} exceededLines=${layout.multiParagraph.didExceedMaxLines} ink=${(0 until layout.lineCount).map { listOf(layout.getLineLeft(it), layout.getLineRight(it), layout.getLineTop(it), layout.getLineBottom(it), layout.getLineEnd(it, true), layout.isLineEllipsized(it)) }}")
                // Shrink-wrapped Text can retain a wider paragraph constraint (312 px) than
                // its measured box (230 px), so hasVisualOverflow alone does not prove clipping.
                // Check the laid-out text and its visible box, without a clipping tolerance.
                val visible = text.fetchSemanticsNode().boundsInRoot
                assertTrue("The command '$label' is horizontally clipped by its parent", visible.width >= layout.size.width)
                assertTrue("The command '$label' is vertically clipped by its parent", visible.height >= layout.size.height)
                assertEquals("The command '$label' is incomplete", label.length, layout.getLineEnd(layout.lineCount - 1, true))
                for (line in 0 until layout.lineCount) {
                    assertFalse("The command '$label' is ellipsized", layout.isLineEllipsized(line))
                    assertTrue("The command '$label' overflows its left edge", layout.getLineLeft(line) >= 0f)
                    assertTrue("The command '$label' overflows its right edge", layout.getLineRight(line) <= layout.size.width)
                    assertTrue("The command '$label' overflows its top edge", layout.getLineTop(line) >= 0f)
                    assertTrue("The command '$label' overflows its bottom edge", layout.getLineBottom(line) <= layout.size.height)
                }
                for (word in Regex("[\\p{L}\\p{M}]+").findAll(label)) {
                    assertEquals("A word of '$label' is broken: ${word.value}",
                        layout.getLineForOffset(word.range.first), layout.getLineForOffset(word.range.last))
                }
            }
            compose.onNodeWithText("Ouvrir dans l’atelier").performScrollTo().performTouchInput { click() }
            compose.runOnIdle {
                assertEquals(saved.templateId, opened?.templateId)
                assertEquals(saved.steps, opened?.steps)
                assertEquals(saved.name, opened?.name)
                assertNotNull(opened?.templateRevision)
            }
            val after = compose.repositoryFixture { Snapshot(model.repo.current(), true) }
            assertEquals(saved, after.values<WorkoutDraft>(WorkoutStudio.DRAFT).single())
            assertEquals(1, after.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size)
            assertTrue(after.activities.isEmpty())
        } finally { compose.runOnIdle { model.viewModelScope.cancel() } }
    }

    @Test
    fun busyLibraryKeepsTheConfirmationInertAndOffersRealUndoWhenAvailable() {
        val model = AppModel(ApplicationProvider.getApplicationContext<Application>())
        val saved = compose.repositoryFixture { model.repo.reset(); model.repo.saveWorkoutTemplate(draft()) }
        var temporarilyBusy by mutableStateOf(false)
        var deleted = 0
        compose.setContent {
            val state by model.state.collectAsState()
            val busy by model.busy.collectAsState()
            MaterialTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    WorkoutStudioLibrary(model, state, busy || temporarilyBusy, null, {}, { deleted++ })
                }
            }
        }
        try {
            compose.awaitOrDump("library loaded") { compose.onAllNodesWithTag("studio-delete-${saved.templateId}").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("studio-delete-${saved.templateId}").performScrollTo().performClick()
            compose.runOnIdle { temporarilyBusy = true }
            compose.onNodeWithText("Supprimer le modèle").assertIsNotEnabled()
            compose.onNodeWithText("Annuler").assertIsNotEnabled()
            assertEquals(0, deleted)
            compose.runOnIdle { temporarilyBusy = false }
            compose.onNodeWithText("Supprimer le modèle").assertIsEnabled().performClick()
            compose.awaitOrDump("template removed") { !model.busy.value && model.state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).isEmpty() }
            compose.runOnIdle { temporarilyBusy = true }
            compose.onNodeWithText("Annuler la suppression du modèle").assertIsNotEnabled()
            compose.runOnIdle { temporarilyBusy = false }
            compose.onNodeWithText("Annuler la suppression du modèle").assertIsEnabled().performClick()
            compose.awaitOrDump("same template restored") { !model.busy.value && model.state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).singleOrNull()?.id == saved.templateId }
            assertEquals(1, deleted)
            val after = compose.repositoryFixture { Snapshot(model.repo.current(), true) }
            assertTrue(after.activities.isEmpty())
            assertTrue(after.sessions.isEmpty())
        } finally { compose.runOnIdle { model.viewModelScope.cancel() } }
    }
}
