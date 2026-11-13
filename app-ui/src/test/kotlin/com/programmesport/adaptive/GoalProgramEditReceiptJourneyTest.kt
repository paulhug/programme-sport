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

/** Real form/review, VM and Room; no sport facts are supplied by this fixture. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class GoalProgramEditReceiptJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    private val restoration = StateRestorationTester(compose)
    private val parent = GoalProgram("SYNTHETIC-parent", "Même titre", defaultPriority = 1.0,
        defaultDeadline = 1_900_000_042_123L, created = 10, modified = 20, goalOrder = listOf("first", "second"))
    private val first = Goal("first", "Priorité héritée", null, "weight", 75.0, "kg", 0.5,
        1_901_000_000_123L, GoalStatus.ACTIVE, 10, 20, programId = parent.id, inheritProgramPriority = true)
    private val second = first.copy(id = "second", name = "Échéance héritée", priority = 1.5,
        deadline = 1_899_000_000_123L, inheritProgramPriority = false, inheritProgramDeadline = true)
    @After fun dispose() { compose.runOnIdle { models.clear() } }
    private fun model(): AppModel {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        models.put("program", vm)
        compose.repositoryFixture { vm.repo.saveGoalProgram(parent, listOf(first, second), mapOf(first.id to null, second.id to null)) }
        compose.awaitOrDump("canonical parent and children loaded", 20_000) { vm.state.value.loaded && vm.state.value.goals.size == 2 }
        return vm
    }
    private fun confirm() = requireNotNull(compose.onNodeWithText("Confirmer les changements").performScrollTo()
        .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
    private fun draft() = GoalProgramEditDraft(parent, listOf(first, second)).also {
        it.defaults(parent.copy(title = "Brouillon relu", defaultPriority = 0.5, defaultDeadline = null,
            modified = 30), false, false, 30)
    }
    private fun render(vm: AppModel, initial: GoalProgramEditDraft, lifecycleOwner: LifecycleOwner? = null) {
        var current by mutableStateOf(initial)
        restoration.setContent {
            val state by vm.state.collectAsState()
            var open by rememberSaveable { mutableStateOf(true) }
            val content: @Composable () -> Unit = { MaterialTheme {
                if (open) GoalProgramEdit2027(vm, state, current, { open = false }, { current = it })
                else Text("CURRENT-EDITOR-CLOSED")
            } }
            if (lifecycleOwner == null) content()
            else CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner, content = content)
        }
    }
    @Test fun aQueuedCommitAcknowledgesTheCurrentRotatedEditorOnceAndKeepsInheritedAndOwnFieldsDistinct() {
        val vm = model(); val draft = draft()
        val lifecycle = object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle: Lifecycle get() = registry
        }.also { it.registry.currentState = Lifecycle.State.RESUMED }
        render(vm, draft, lifecycle)
        val before = compose.repositoryFixture { vm.repo.currentKinds(setOf("goal", "activity", "session", "test", "observation")) }
        assertEquals(1.0, GoalPrograms.resolve(parent, first).priority, 0.0)
        assertEquals(parent.defaultDeadline, GoalPrograms.resolve(parent, second).deadline)
        compose.onNodeWithTag("program-edit-effective-first").performScrollTo().assertTextContains("Après · Priorité 0,5 (commune)")
        compose.onNodeWithTag("program-edit-effective-second").performScrollTo().assertTextContains("échéance aucune (commune)")
        val mutex = ReflectionHelpers.getField<Mutex>(vm.repo, "mutex"); val owner = Any(); var held = false
        try {
            compose.repositoryFixture { mutex.lock(owner); held = true }
            val old = confirm()
            compose.runOnIdle { old(); old() }
            compose.awaitOrDump("one write queued") { draft.pending != null && vm.busy.value }
            restoration.emulateSavedInstanceStateRestore()
            compose.runOnIdle { lifecycle.registry.currentState = Lifecycle.State.STARTED }
            mutex.unlock(owner); held = false
            compose.awaitOrDump("legitimate receipt retained while paused", 20_000) { draft.accepted != null }
            compose.onNodeWithText("CURRENT-EDITOR-CLOSED").assertDoesNotExist()
            compose.runOnIdle { lifecycle.registry.currentState = Lifecycle.State.RESUMED }
            compose.awaitOrDump("current composition receives successful commit", 20_000) {
                compose.onAllNodesWithText("CURRENT-EDITOR-CLOSED").fetchSemanticsNodes().isNotEmpty()
            }
            val saved = vm.state.value.goalPrograms.single()
            assertEquals("Brouillon relu", saved.title)
            assertEquals(listOf("first", "second"), saved.goalOrder)
            assertEquals(0.5, GoalPrograms.resolve(saved, first).priority, 0.0)
            assertEquals(first.deadline, GoalPrograms.resolve(saved, first).deadline)
            assertEquals(1.5, GoalPrograms.resolve(saved, second).priority, 0.0)
            assertNull(GoalPrograms.resolve(saved, second).deadline) // No old own date resurrected.
            assertEquals(listOf(first, second).toSet(), vm.state.value.goals.toSet())
            assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(setOf("goal", "activity", "session", "test", "observation")) })
            assertEquals(2, compose.repositoryFixture { vm.repo.backup().entries.count { it.kind == "goal_program" } })
            compose.runOnIdle { old() }
            assertEquals(2, compose.repositoryFixture { vm.repo.backup().entries.count { it.kind == "goal_program" } })
        } finally { if (held) mutex.unlock(owner) }
    }
    @Test fun anOldConfirmCannotReviveAfterPauseButTheFreshRenderedReviewCanCommit() {
        val vm = model(); val draft = draft()
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle: Lifecycle get() = registry
        }.also { it.registry.currentState = Lifecycle.State.RESUMED }
        render(vm, draft, owner)
        val before = compose.repositoryFixture { vm.repo.current() }
        val old = confirm()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.waitForIdle()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        compose.runOnIdle { old() }
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        assertNull(draft.pending)
        val fresh = confirm()
        compose.runOnIdle { fresh() }
        compose.awaitOrDump("fresh confirmation committed", 20_000) { vm.state.value.goalPrograms.single().title == "Brouillon relu" }
    }
    @Test fun removingTheParentThenCreatingAHomonymNeverRetargetsAnAlreadyReviewedChange() {
        val vm = model(); val draft = draft(); render(vm, draft)
        val old = confirm()
        val replacement = parent.copy(id = "SYNTHETIC-other-parent", goalOrder = emptyList())
        compose.repositoryFixture { vm.repo.deleteGoalProgram(parent); vm.repo.saveGoalProgram(replacement, emptyList()) }
        compose.awaitOrDump("different parent loaded") { vm.state.value.goalPrograms.singleOrNull()?.id == replacement.id }
        val afterReplacement = compose.repositoryFixture { vm.repo.current() }
        compose.runOnIdle { old() }
        compose.onNodeWithTag("program-source-changed").assertExists()
        assertEquals("Brouillon relu", draft.review!!.program.title)
        assertEquals(parent, draft.source)
        assertNull(draft.pending)
        assertEquals(afterReplacement, compose.repositoryFixture { vm.repo.current() })
        compose.onNodeWithText("Recharger la version actuelle").performClick()
        assertEquals(parent, draft.source)
        assertTrue(draft.error!!.contains("n’est plus disponible"))
        assertEquals(listOf(replacement), vm.state.value.goalPrograms)
    }
    @Test fun returningFromReviewRestoresPrivateMetadataInsteadOfResettingTheEditorsSource() {
        val vm = model()
        val draft = GoalProgramEditDraft(parent, listOf(first, second))
        render(vm, draft)
        val before = compose.repositoryFixture { vm.repo.current() }
        compose.onNodeWithText("Titre").performScrollTo().performTextReplacement("Brouillon avant relecture")
        compose.onNodeWithText("Relire les changements").performScrollTo().performClick()
        compose.onNodeWithTag("program-edit-review").assertExists()
        compose.onAllNodesWithText("Fermer").onLast().performClick()
        compose.onNodeWithText("Titre").performScrollTo().assertTextContains("Brouillon avant relecture")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Titre").performScrollTo().assertTextContains("Brouillon avant relecture")
        assertEquals(parent, draft.source)
        assertEquals(listOf(first, second), draft.children)
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
    }
}
