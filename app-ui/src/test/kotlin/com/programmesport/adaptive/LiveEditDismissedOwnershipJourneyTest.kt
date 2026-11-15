package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Vrai éditeur/Room : la confirmation n'a plus autorité une fois son écran démonté. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class LiveEditDismissedOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun anApplyCallbackFromADismissedEditorCannotWriteAfterTheSameEditorReopens() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("SYNTHETIC-editor-lease", vm) }
        var shown by mutableStateOf(true)
        try {
            val plan = vm.pack.templates.first()
            val main = plan.steps.first { it.block == Block.MAIN }
            val source = SessionReducer.start("SYNTHETIC-editor-lease", plan, System.currentTimeMillis()).copy(
                current = main.id, stage = Stage.WORK,
                done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet())
            compose.repositoryFixture {
                vm.repo.reset()
                val equipment = vm.pack.equipment.first { it.id == "bench" }.copy(confirmed = true)
                vm.repo.put("equipment", equipment.id, Codec.json.encodeToString(equipment))
                vm.repo.start(source, Decision("SYNTHETIC-editor-start", source.started, plan.id, emptyList()))
            }
            compose.setContent { MaterialTheme {
                if (shown) LiveSessionEditor(vm, source, initialKind = PlanEditKind.REORDER) { shown = false }
            } }
            fun review() {
                compose.awaitOrDump("éditeur réel disponible") {
                    !vm.busy.value && compose.onAllNodesWithTag("live-session-editor-v2").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithTag("move-down-${main.id}").performScrollTo().assertIsEnabled().performClick()
                compose.onNodeWithText("Vérifier l’adaptation").performScrollTo().assertIsDisplayed().performClick()
                compose.awaitOrDump("revue exacte disponible") {
                    !vm.busy.value && compose.onAllNodesWithTag("live-edit-review-v2").fetchSemanticsNodes().isNotEmpty()
                }
            }
            review()
            val oldApply = compose.onNodeWithText("Appliquer à la suite de la séance").capturedClick()
            val entries = compose.repositoryFixture { vm.repo.current() }
            compose.runOnIdle { shown = false }
            compose.waitForIdle()
            compose.runOnIdle { shown = true }
            compose.awaitOrDump("nouvel éditeur disponible") {
                compose.onAllNodesWithTag("live-session-editor-v2").fetchSemanticsNodes().isNotEmpty()
            }
            compose.runOnIdle { oldApply() }
            compose.waitForIdle()
            assertFalse(vm.busy.value)
            assertEquals(entries, compose.repositoryFixture { vm.repo.current() })
            compose.onNodeWithTag("live-edit-review-v2").assertDoesNotExist()
            review()
            // La revue est longue : l’action de confirmation est atteinte dans le défilement du formulaire avant l’appui.
            compose.onNodeWithText("Appliquer à la suite de la séance").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("confirmation courante appliquée") { !vm.busy.value && !shown }
            val saved = compose.repositoryFixture { Snapshot(vm.repo.current(), true).sessions.single { it.id == source.id } }
            assertEquals(source.actual, saved.actual)
            assertEquals(source.plan.steps.toSet(), saved.plan.steps.toSet())
            assertNotEquals(source.plan.steps.map { it.id }, saved.plan.steps.map { it.id })
            assertEquals(1, saved.timelineActions.count { it.kind == ActionKind.EDIT_PLAN })
        } finally {
            compose.runOnIdle { models.clear() }
        }
    }
}
