package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual Studio autosave and canonical draft; a recoverable validation failure, not storage recovery. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class StudioDraftFailureOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun correctingAnOverlongDoseFieldRearmsAutosaveWithoutRetryOrApplyingTheDose() {
        val model = AppModel(ApplicationProvider.getApplicationContext<Application>())
        val models = ViewModelStore().apply { put("studio-failed-input", model) }
        val step = Step("synthetic-draft-failure", "pushup", Block.MAIN, 2, reps = 6, rest = 30, rir = 4,
            instruction = "Geste contrôlé.", purpose = "Choix personnel.")
        val original = WorkoutDraft(name = "SYNTHETIC editable dose", steps = listOf(step),
            selected = "pushup", sets = "2", reps = "6", rest = "30", editing = step.id)
        try {
            compose.repositoryFixture {
                model.repo.reset()
                model.repo.put(WorkoutStudio.DRAFT, WorkoutStudio.CURRENT, Codec.json.encodeToString(WorkoutDraft.serializer(), original))
                model.state.first { it.loaded && it.values<WorkoutDraft>(WorkoutStudio.DRAFT).singleOrNull() == original }
            }
            compose.setContent { MaterialTheme {
                val state by model.state.collectAsState()
                Builder(model, state, { fail("Correcting an input must not close the Studio") },
                    preview = { fail("Correcting a draft must not prepare a session") })
            } }
            compose.awaitOrDump("actual dose editor is ready") {
                !model.busy.value && compose.onAllNodesWithText("Nombre de séries").fetchSemanticsNodes().size == 1
            }
            // The real numeric field currently accepts pasted text beyond the draft's 200-character limit.
            val invalid = "9".repeat(201)
            compose.onNodeWithText("Nombre de séries").performScrollTo().performTextReplacement(invalid)
            compose.onNodeWithText("Nombre de séries").assertTextContains(invalid)
            compose.awaitOrDump("the real autosave rejects this invalid draft and exposes its failure") {
                !model.busy.value && compose.onAllNodesWithTag("studio-draft-status").fetchSemanticsNodes().any {
                    it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }
                        .any { text -> text.text == "Brouillon non enregistré" }
                }
            }
            val failedSaveMessage=requireNotNull(model.message.value)
            compose.onNodeWithText(failedSaveMessage).assertExists()
            assertEquals(original, compose.repositoryFixture {
                model.repo.currentKinds(setOf(WorkoutStudio.DRAFT)).single { it.entity == WorkoutStudio.CURRENT }
                    .let { Codec.json.decodeFromString(WorkoutDraft.serializer(), it.payload) }
            })
            // Correct the actual field only: no Retry, no adding/updating the exercise and no reopening.
            compose.onNodeWithText("Nombre de séries").performTextReplacement("3")
            compose.onNodeWithText("Nombre de séries").assertTextContains("3")
            compose.awaitOrDump("a different valid input resumes the same actual autosave") {
                !model.busy.value && model.state.value.values<WorkoutDraft>(WorkoutStudio.DRAFT).singleOrNull() == original.copy(sets = "3")
            }
            val stored = compose.repositoryFixture {
                model.repo.currentKinds(setOf(WorkoutStudio.DRAFT)).single { it.entity == WorkoutStudio.CURRENT }
                    .let { Codec.json.decodeFromString(WorkoutDraft.serializer(), it.payload) }
            }
            assertEquals(original.copy(sets = "3"), stored)
            assertEquals(2, stored.steps.single().sets) // Editing text did not apply a dose or invent a performed set.
            assertEquals(step.id, stored.editing)
            compose.onNodeWithTag("studio").assertExists()
            compose.onNodeWithTag("studio-draft-status").assertTextContains("Brouillon conservé sur cet appareil")
            compose.onNodeWithText(failedSaveMessage).assertDoesNotExist()
            assertTrue(compose.repositoryFixture { model.repo.current().none { it.kind in setOf("session", "activity") } })
        } finally { compose.runOnIdle { models.clear() } }
    }
}
