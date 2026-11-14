package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.ZoneOffset
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import org.robolectric.util.ReflectionHelpers
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class GoalEditorGestureSourceJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    private val restoration = StateRestorationTester(compose)
    private val parent = GoalProgram("parent", "Programme exact", defaultPriority = 1.5,
        defaultDeadline = 1_900_000_042_123L, created = 10, modified = 20, goalOrder = listOf("goal"))
    private val source = Goal("goal", "Allure déclarée", null, "custom", 300.0, "s/km", 0.5,
        1_901_000_000_123L, GoalStatus.ACTIVE, 10, 20, baseline = 320.0, baselineAt = 1_700_000_000_123L,
        lowerIsBetter = true, programId = parent.id, inheritProgramPriority = true, inheritProgramDeadline = true)
    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).also { it.currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }
    @After fun dispose() { compose.runOnIdle { models.clear() } }
    private fun model(): AppModel {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        models.put("goal", vm)
        // Like the screen it replaces: state is shared WhileSubscribed, so observe it before awaiting it.
        vm.viewModelScope.launch { vm.state.collect {} }
        compose.repositoryFixture { vm.repo.saveGoalProgram(parent, listOf(source), mapOf(source.id to null)) }
        compose.awaitOrDump("canonical source loaded", 20_000) { vm.state.value.loaded && vm.state.value.goals.singleOrNull() == source }
        return vm
    }
    private fun render(vm: AppModel, owner: Owner = Owner(), closed: () -> Unit = {}) {
        restoration.setContent {
            val state by vm.state.collectAsState()
            var open by rememberSaveable { mutableStateOf(true) }
            CompositionLocalProvider(LocalLifecycleOwner provides owner, LocalGoalFormZone provides ZoneOffset.UTC) {
                MaterialTheme {
                    if (open) GoalFormWithReceipt(source, state.goals.singleOrNull { it.id == source.id }, state.goalPrograms,
                        vm.pack, { open = false; closed() }, save = { expected, expectedParent, value, failed, done ->
                            vm.saveGoal(expected, value, expectedProgram = expectedParent, onError = failed, onSaved = done)
                        })
                    else Text("CURRENT-GOAL-EDITOR-CLOSED")
                }
            }
        }
    }
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun saveAction() = requireNotNull(compose.onNodeWithText("Enregistrer l’objectif").performScrollTo()
        .fetchSemanticsNode().config[SemanticsActions.OnClick].action)

    @Test fun aCapturedSaveCannotReviveAfterPauseAndTheFreshSavePreservesRawInheritedMetadata() {
        val vm = model(); val owner = Owner(); render(vm, owner)
        field("Nom", "Nom en cours")
        val old = saveAction()
        val before = compose.repositoryFixture { vm.repo.current() }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.waitForIdle()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        compose.runOnIdle { old() }
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("Nom en cours")
        val fresh = saveAction()
        compose.runOnIdle { fresh() }
        compose.awaitOrDump("fresh exact save committed", 20_000) { vm.state.value.goals.single().name == "Nom en cours" }
        val value = vm.state.value.goals.single()
        assertEquals(source.copy(name = "Nom en cours", modified = value.modified), value)
        assertEquals(listOf(parent), vm.state.value.goalPrograms)
        assertTrue(vm.state.value.activities.isEmpty()); assertTrue(vm.state.value.tests.isEmpty())
    }
    @Test fun anInFlightReceiptSurvivesPrivateRestorationAndClosesOnlyTheCurrentResumedEditorOnce() {
        val vm = model(); val lifecycle = Owner(); var closes = 0; render(vm, lifecycle) { closes++ }
        field("Nom", "Nom confirmé")
        val mutex = ReflectionHelpers.getField<Mutex>(vm.repo, "mutex"); val owner = Any(); var held = false
        try {
            compose.repositoryFixture { mutex.lock(owner); held = true }
            val old = saveAction()
            compose.runOnIdle { old(); old() }
            compose.awaitOrDump("goal write actually queued") { vm.busy.value }
            restoration.emulateSavedInstanceStateRestore()
            compose.runOnIdle { lifecycle.registry.currentState = Lifecycle.State.STARTED }
            mutex.unlock(owner); held = false
            compose.awaitOrDump("commit acknowledged while paused", 20_000) { !vm.busy.value && vm.state.value.goals.single().name == "Nom confirmé" }
            assertEquals(0, closes)
            compose.onNodeWithText("CURRENT-GOAL-EDITOR-CLOSED").assertDoesNotExist()
            compose.runOnIdle { lifecycle.registry.currentState = Lifecycle.State.RESUMED }
            compose.awaitOrDump("current editor closed", 20_000) {
                compose.onAllNodesWithText("CURRENT-GOAL-EDITOR-CLOSED").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(1, closes)
            compose.runOnIdle { old(); lifecycle.registry.currentState = Lifecycle.State.STARTED }
            compose.runOnIdle { lifecycle.registry.currentState = Lifecycle.State.RESUMED }
            compose.waitForIdle()
            assertEquals(1, closes)
            assertEquals(2, compose.repositoryFixture { vm.repo.backup().entries.count { it.kind == "goal" } })
            assertEquals(1, compose.repositoryFixture { vm.repo.backup().entries.count { it.kind == "goal_program" } })
        } finally { if (held) mutex.unlock(owner) }
    }
    @Test fun anOldReloadDoesNotAcceptASecondUnseenParentAndKeepingTheDraftCannotSaveOverEitherVersion() {
        val vm = model(); render(vm)
        field("Nom", "Brouillon conservé")
        val updated = parent.copy(title = "Premier changement", defaultPriority = 1.0, modified = 30)
        compose.repositoryFixture { vm.repo.editGoalProgram(parent, updated, listOf(source), emptyList()) }
        compose.awaitOrDump("first parent conflict") { compose.onAllNodesWithTag("goal-reload-source").fetchSemanticsNodes().isNotEmpty() }
        val oldReload = requireNotNull(compose.onNodeWithTag("goal-reload-source").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        val newer = updated.copy(title = "Deuxième changement", defaultPriority = 0.5, defaultDeadline = null, modified = 40)
        compose.repositoryFixture { vm.repo.editGoalProgram(updated, newer, listOf(source), emptyList()) }
        compose.awaitOrDump("second exact parent loaded") { vm.state.value.goalPrograms.single() == newer }
        compose.waitForIdle()
        val before = compose.repositoryFixture { vm.repo.current() }
        compose.runOnIdle { oldReload() }
        compose.onNodeWithTag("goal-source-changed").assertExists()
        compose.onNodeWithTag("goal-keep-draft").performClick()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("Brouillon conservé")
        val save = saveAction(); compose.runOnIdle { save() }
        compose.onNodeWithTag("goal-source-changed").assertExists()
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        compose.onNodeWithTag("goal-reload-source").performClick()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains(source.name)
        compose.onNodeWithTag("goal-deadline-provenance").performScrollTo().assertTextContains("aucune")
        compose.onNodeWithTag("goal-clear-deadline").performScrollTo().performClick()
        field("Nom", "Choix propre après relecture")
        val fresh = saveAction(); compose.runOnIdle { fresh() }
        compose.awaitOrDump("current parent guarded save", 20_000) { vm.state.value.goals.single().name == "Choix propre après relecture" }
        val value = vm.state.value.goals.single()
        assertEquals(source.copy(name = value.name, deadline = null, inheritProgramDeadline = false, modified = value.modified), value)
        assertEquals(listOf(newer), vm.state.value.goalPrograms)
    }
    @Test fun aPreReloadSaveCannotReinjectTheOldGoalTypeIntoTheReloadedSourceWithTheSameId() {
        val vm = model(); render(vm)
        field("Nom", "Ancienne saisie")
        val old = saveAction()
        val updated = source.copy(name = "Fréquence source actuelle", metric = "rhr", unit = "bpm", target = 55.0,
            baseline = 60.0, modified = 30)
        compose.repositoryFixture { vm.repo.saveGoal(source, updated, expectedProgram = parent) }
        compose.awaitOrDump("updated source conflict") { compose.onAllNodesWithTag("goal-reload-source").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("goal-reload-source").performClick()
        compose.onNodeWithText("Unité").performScrollTo().assertTextContains("bpm")
        compose.onNodeWithText("Cible chiffrée · facultatif").performScrollTo().assertTextContains("55")
        val afterReload = compose.repositoryFixture { vm.repo.current() }
        compose.runOnIdle { old() }
        assertEquals(afterReload, compose.repositoryFixture { vm.repo.current() })
        assertEquals(updated, vm.state.value.goals.single())
        field("Nom", "Nom sur nouvelle mesure")
        val fresh = saveAction(); compose.runOnIdle { fresh() }
        compose.awaitOrDump("fresh current-type save", 20_000) { vm.state.value.goals.single().name == "Nom sur nouvelle mesure" }
        val value = vm.state.value.goals.single()
        assertEquals(updated.copy(name = value.name, modified = value.modified), value)
        assertEquals("bpm", value.unit)
        assertEquals(60.0, value.baseline!!, 0.0)
        assertEquals(listOf(parent), vm.state.value.goalPrograms)
    }
}
