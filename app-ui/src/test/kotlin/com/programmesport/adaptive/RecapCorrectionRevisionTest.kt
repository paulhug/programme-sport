package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Le vrai hôte du bilan → AppModel → runtime → CAS Room : aucun nouvel instantané caché. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RecapCorrectionRevisionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun anOlderRenderedCorrectionCannotOverwriteANewerRecordedCorrection() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("recap-correction-cas", vm) }
        try {
            val clock = vm.activeSession.runtime.clock.now()
            val step = Step("SYNTHETIC-step", "pushup", Block.MAIN, 2, reps = 8, rest = 60,
                instruction = "Consigne synthétique", purpose = "Continuité du bilan")
            val plan = Plan("SYNTHETIC-plan", "Séance synthétique", "strength", listOf(step))
            val started = SessionReducer.start("SYNTHETIC-recap", plan, clock.wall, clock)
            val result = SetResult("SYNTHETIC-result", step.id, step.exercise, step.block, 1, clock.wall,
                step.load, reps = 8)
            val runtime = vm.activeSession.runtime
            val frozen = compose.repositoryFixture {
                vm.repo.reset()
                vm.repo.start(started, Decision("SYNTHETIC-start", clock.wall, plan.id, emptyList()))
                assertEquals(SessionCommit.APPLIED, vm.repo.commitSession(runtime.action(started, ActionKind.VALIDATE, result)))
                val withResult = Snapshot(vm.repo.current(), true).sessions.single { it.id == started.id }
                assertEquals(SessionCommit.APPLIED, vm.repo.commitSession(runtime.action(withResult, ActionKind.ABORT)))
                Snapshot(vm.repo.current(), true)
            }
            val rendered = frozen.sessions.single { it.id == started.id }
            compose.setContent {
                val busy by vm.busy.collectAsState()
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    // Intentional publication delay: the visible recap still owns the older revision.
                    TrainingRecapHost(vm, frozen, rendered, busy, close = {}, exercise = {})
                }
            }
            compose.onNodeWithTag("training-correct-${result.id}").performScrollTo().performClick()
            compose.onNodeWithTag("training-correct-reps-plus").performScrollTo().performClick()
            val competing = result.copy(reps = 12)
            compose.repositoryFixture {
                assertEquals(SessionCommit.APPLIED, vm.repo.commitSession(runtime.action(rendered, ActionKind.EDIT_RESULT, competing, result.id)))
            }
            compose.awaitOrDump("correction concurrente rendue dans le modèle") {
                vm.state.value.sessions.any { it.id == started.id && it.actual.singleOrNull()?.reps == 12 }
            }
            compose.onNodeWithTag("training-correct-save").performScrollTo().performClick()
            compose.awaitOrDump("ancienne révision refusée") { !vm.busy.value && vm.message.value != null }
            val retained = compose.repositoryFixture { Snapshot(vm.repo.current(), true).sessions.single { it.id == started.id } }
            assertEquals(listOf(competing), retained.actual)
            assertEquals(result.id, retained.actual.single().id)
            assertEquals(result.at, retained.actual.single().at)
            assertEquals(1, retained.timelineActions.count { it.kind == ActionKind.EDIT_RESULT })
            compose.onNodeWithTag("training-correction").assertExists()
            compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("9")
        } finally {
            compose.runOnIdle { models.clear() }
        }
    }

    @Test fun aPublishedConcurrentCorrectionPreservesTheDraftThroughRecreationAndReloadRequiresAChoice() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("recap-correction-publication", vm) }
        try {
            val clock = vm.activeSession.runtime.clock.now()
            val step = Step("SYNTHETIC-step", "pushup", Block.MAIN, 2, reps = 8, rest = 60,
                instruction = "Consigne synthétique", purpose = "Correction concurrente synthétique")
            val plan = Plan("SYNTHETIC-plan", "Séance synthétique", "strength", listOf(step))
            val started = SessionReducer.start("SYNTHETIC-recap-publication", plan, clock.wall, clock)
            val original = SetResult("SYNTHETIC-result", step.id, step.exercise, step.block, 1, clock.wall, step.load, reps = 8)
            val runtime = vm.activeSession.runtime
            val source = compose.repositoryFixture {
                vm.repo.reset()
                vm.repo.start(started, Decision("SYNTHETIC-start", clock.wall, plan.id, emptyList()))
                assertEquals(SessionCommit.APPLIED, vm.repo.commitSession(runtime.action(started, ActionKind.VALIDATE, original)))
                val recorded = Snapshot(vm.repo.current(), true).sessions.single { it.id == started.id }
                assertEquals(SessionCommit.APPLIED, vm.repo.commitSession(runtime.action(recorded, ActionKind.ABORT)))
                Snapshot(vm.repo.current(), true).sessions.single { it.id == started.id }
            }
            compose.awaitOrDump("bilan canonique disponible") { vm.state.value.sessions.any { it == source } }
            val restoration = StateRestorationTester(compose)
            restoration.setContent {
                val state by vm.state.collectAsState()
                val busy by vm.busy.collectAsState()
                val session = state.sessions.singleOrNull { it.id == source.id }
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    if (session != null) TrainingRecapHost(vm, state, session, busy, close = {}, exercise = {})
                }
            }
            fun tap(tag: String) {
                val node = compose.onNodeWithTag(tag)
                runCatching { node.performScrollTo() }
                node.performScrollTo().assertIsDisplayed().performClick()
            }
            tap("training-correct-${original.id}")
            tap("training-correct-reps-plus")
            val competing = original.copy(reps = 12)
            compose.repositoryFixture {
                assertEquals(SessionCommit.APPLIED, vm.repo.commitSession(runtime.action(source, ActionKind.EDIT_RESULT, competing, original.id)))
            }
            compose.awaitOrDump("correction concurrente publiée") { vm.state.value.sessions.any { it.id == source.id && it.actual.single().reps == 12 } }
            compose.onNodeWithTag("training-correction-conflict").assertExists()
            compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("9")
            compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("training-correction-conflict").assertExists()
            compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("9")
            compose.onNodeWithTag("training-correct-save").assertIsNotEnabled()
            assertEquals(listOf(competing), compose.repositoryFixture {
                Snapshot(vm.repo.current(), true).sessions.single { it.id == source.id }.actual
            })
            tap("training-correction-reload")
            compose.onNodeWithTag("training-correct-reps-value", useUnmergedTree = true).assertTextEquals("12")
            compose.onNodeWithTag("training-correction-conflict").assertDoesNotExist()
            tap("training-correct-reps-plus")
            tap("training-correct-save")
            compose.awaitOrDump("correction explicitement confirmée depuis la source relue") {
                !vm.busy.value && vm.state.value.sessions.any { it.id == source.id && it.actual.single().reps == 13 }
            }
            compose.onNodeWithTag("training-correction").assertDoesNotExist()
            val retained = compose.repositoryFixture { Snapshot(vm.repo.current(), true).sessions.single { it.id == source.id } }
            assertEquals(original.id, retained.actual.single().id)
            assertEquals(original.at, retained.actual.single().at)
            assertEquals(13, retained.actual.single().reps)
            assertEquals(2, retained.timelineActions.count { it.kind == ActionKind.EDIT_RESULT })
        } finally {
            compose.runOnIdle { models.clear() }
        }
    }
}
