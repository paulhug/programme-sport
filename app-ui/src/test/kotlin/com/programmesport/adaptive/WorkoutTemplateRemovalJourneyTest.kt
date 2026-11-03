package com.programmesport.adaptive

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkoutTemplateRemovalJourneyTest {
    @get:Rule val compose = createComposeRule()

    private fun draft(name: String) = WorkoutDraft(name = name, steps = listOf(
        Step("personal-squat", "squat", Block.MAIN, 2, reps = 8, rest = 60, rir = 4,
            instruction = "Geste contrôlé", purpose = "Choix synthétique"),
    ))

    @Test fun changedTemplateIsNotDeletedByAnOlderConfirmationAndFreshRemovalRemainsUndoable() {
        val model = AppModel(ApplicationProvider.getApplicationContext<Application>())
        val original = compose.repositoryFixture {
            model.repo.reset()
            model.repo.saveWorkoutTemplate(draft("Modèle avant confirmation"))
        }
        var removed = 0
        compose.setContent {
            val state by model.state.collectAsState()
            val busy by model.busy.collectAsState()
            MaterialTheme {
                Column {
                    Text(state.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).singleOrNull()?.name.orEmpty(),
                        Modifier.testTag("rendered-template-name"))
                    WorkoutTemplateRemoval(model, state, original.templateId, busy) { removed++ }
                }
            }
        }
        compose.awaitOrDump("original template rendered") {
            compose.onAllNodesWithTag("studio-detail-delete").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("studio-detail-delete").performClick()
        val changed = compose.repositoryFixture {
            model.repo.saveWorkoutTemplate(original.copy(name = "Modèle modifié après confirmation"))
        }
        compose.awaitOrDump("new revision rendered behind the existing confirmation") {
            model.state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).singleOrNull()?.name == changed.name
        }
        compose.waitForIdle()
        compose.onNodeWithText("Supprimer le modèle").performClick()
        compose.awaitOrDump("deletion attempt completed") {
            !model.busy.value && compose.onAllNodesWithText("Supprimer ce modèle ?").fetchSemanticsNodes().isEmpty()
        }
        val preserved = compose.repositoryFixture { Snapshot(model.repo.current(), true) }
        assertEquals("An older confirmation must not delete the new template revision", changed.name,
            preserved.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).singleOrNull()?.name)
        assertEquals(changed, preserved.values<WorkoutDraft>(WorkoutStudio.DRAFT).single())
        assertEquals(0, removed)
        compose.onNodeWithText("L'opération n'a pas pu être terminée. Relis l'état actuel avant de réessayer.").assertExists()

        compose.onNodeWithTag("studio-detail-delete").performClick()
        compose.onNodeWithText("Supprimer le modèle").performClick()
        compose.awaitOrDump("freshly confirmed removal") {
            !model.busy.value && model.state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).isEmpty()
        }
        assertEquals(1, removed)
        compose.onNodeWithText("Annuler la suppression du modèle").performClick()
        compose.awaitOrDump("same template restored") {
            !model.busy.value && model.state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).singleOrNull()?.name == changed.name
        }
        val restored = compose.repositoryFixture { Snapshot(model.repo.current(), true) }
        assertEquals(changed.templateId, restored.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single().id)
        assertTrue(restored.activities.isEmpty())
        assertTrue(restored.sessions.isEmpty())
    }

    @Test fun changingTheOpenedTemplateClosesTheOldConfirmationWithoutDeletingEitherTemplate() {
        val model = AppModel(ApplicationProvider.getApplicationContext<Application>())
        val templates = compose.repositoryFixture {
            model.repo.reset()
            listOf(model.repo.saveWorkoutTemplate(draft("Premier modèle")),
                model.repo.saveWorkoutTemplate(draft("Second modèle")))
        }
        var currentId by mutableStateOf(templates.first().templateId)
        compose.setContent {
            val state by model.state.collectAsState()
            val busy by model.busy.collectAsState()
            MaterialTheme { WorkoutTemplateRemoval(model, state, currentId, busy) { fail("No deletion requested") } }
        }
        compose.awaitOrDump("first detail rendered") {
            compose.onAllNodesWithTag("studio-detail-delete").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("studio-detail-delete").performClick()
        compose.onNodeWithText("Supprimer ce modèle ?").assertExists()
        compose.runOnIdle { currentId = templates.last().templateId }
        compose.onNodeWithText("Supprimer ce modèle ?").assertDoesNotExist()
        assertEquals(templates.map { it.templateId }.toSet(), compose.repositoryFixture {
            Snapshot(model.repo.current(), true).values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).map { it.id }.toSet()
        })
    }
}
