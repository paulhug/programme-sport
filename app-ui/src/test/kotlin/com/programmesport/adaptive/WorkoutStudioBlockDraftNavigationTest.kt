package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class WorkoutStudioBlockDraftNavigationTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    @After fun clear() { compose.runOnIdle { models.clear() } }

    private fun click(tag: String) = compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().performClick()
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().performTextReplacement(value)

    @Test fun changingStudioTabsKeepsTheUnsubmittedSupersetParameters() = exerciseBlockDraftNavigation(false)

    @Test fun savingTheModelKeepsTheUnsubmittedSupersetParametersAcrossTabs() = exerciseBlockDraftNavigation(true)

    private fun exerciseBlockDraftNavigation(saveModel: Boolean) {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("studio-block", vm)
        val draft = WorkoutDraft(name = "SYNTHETIC bloc", steps = listOf(
            Step("synthetic-a", "squat", Block.MAIN, 2, reps = 8, rest = 30, rir = 4, instruction = "SYNTHETIC", purpose = "Test"),
            Step("synthetic-b", "pushup", Block.MAIN, 2, reps = 6, rest = 30, rir = 4, instruction = "SYNTHETIC", purpose = "Test"),
        ))
        compose.repositoryFixture { vm.repo.reset(); vm.repo.saveWorkoutTemplate(draft) }
        compose.setContent {
            val state by vm.state.collectAsState()
            if (state.loaded && state.values<WorkoutDraft>(WorkoutStudio.DRAFT).any { it.steps.size == 2 })
                MaterialTheme { Builder(vm, state, {}, preview = {}) }
        }
        compose.awaitOrDump("Studio loaded") { compose.onAllNodesWithTag("builder-step-synthetic-a").fetchSemanticsNodes().isNotEmpty() }
        for (id in listOf("synthetic-a", "synthetic-b")) {
            compose.onNode(hasText("Grouper") and hasAnyAncestor(hasTestTag("builder-step-$id")))
                .performScrollTo().performClick()
        }
        field("Nom du bloc", "SYNTHETIC alternance")
        click("choice-Enchaînement du bloc")
        compose.onNodeWithText("Alterner les exercices à chaque passage").performClick()
        field("Passages du superset", "4")
        field("Repos entre exercices du superset (secondes)", "15")
        field("Repos après chaque passage (secondes)", "75")
        if (saveModel) {
            val before = compose.repositoryFixture { vm.repo.backup().entries }.count { it.kind == WorkoutStudio.TEMPLATE }
            compose.awaitOrDump("save command available") { !vm.busy.value }
            click("studio-save-model")
            compose.awaitOrDump("actual saved model acknowledged") {
                !vm.busy.value && compose.repositoryFixture { vm.repo.backup().entries }
                    .count { it.kind == WorkoutStudio.TEMPLATE } == before + 1
            }
        }
        click("studio-tab-MODELS")
        click("studio-tab-SESSION")
        compose.onNodeWithText("Nom du bloc").performScrollTo().assertTextContains("SYNTHETIC alternance")
        compose.onNodeWithText("Passages du superset").performScrollTo().assertTextContains("4")
        compose.onNodeWithText("Repos entre exercices du superset (secondes)").performScrollTo().assertTextContains("15")
        compose.onNodeWithText("Repos après chaque passage (secondes)").performScrollTo().assertTextContains("75")
        assertTrue(compose.repositoryFixture { vm.repo.backup().entries }
            .filter { it.kind == WorkoutStudio.TEMPLATE }.all { Codec.json.decodeFromString<WorkoutTemplate>(it.payload).blocks.isEmpty() })
        compose.awaitOrDump("autosave settled") { !vm.busy.value }
        compose.onNodeWithText("Créer ce bloc").performScrollTo().performClick()
        compose.awaitOrDump("superset composed") { compose.onAllNodesWithTag("studio-block-composer").fetchSemanticsNodes().isEmpty() }
        compose.awaitOrDump("composed superset persisted") {
            compose.repositoryFixture { vm.repo.backup().entries }.filter { it.kind == WorkoutStudio.DRAFT }
                .any { Codec.json.decodeFromString<WorkoutDraft>(it.payload).blocks.any { b -> b.name == "SYNTHETIC alternance" } }
        }
        val saved = compose.repositoryFixture { vm.repo.backup().entries }.last { it.kind == WorkoutStudio.DRAFT }
            .let { Codec.json.decodeFromString<WorkoutDraft>(it.payload) }
        assertEquals(WorkoutBlockMode.SUPERSET, saved.blocks.single().mode)
        assertEquals(15, saved.blocks.single().betweenSeconds)
        assertEquals(75, saved.blocks.single().afterSeconds)
        assertEquals(listOf(4, 4), saved.steps.map { it.sets })
    }
}
