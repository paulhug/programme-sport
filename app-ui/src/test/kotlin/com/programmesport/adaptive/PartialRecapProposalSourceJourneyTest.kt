package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.experience.copilot.CopilotReadings
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.training.SessionContributionScenes
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SDK written only: real reducer/runtime commands, Room heads, contribution scenes, recap and Assistant reader. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PartialRecapProposalSourceJourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun action(tag: String): () -> Boolean {
        val raw = requireNotNull(compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        return { try { raw() } catch (_: IllegalStateException) { false } }
    }

    @Test fun changedTargetThenCorrectedAndWithdrawnSetRetireTheActualRecapProposalWithoutCreditingPrescribedWork() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("partial-recap-source", vm) }
        try {
            val clock = vm.activeSession.runtime.clock.now()
            val phrase = "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
            val goal = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", phrase,
                null, "free", null, "", 1.0, null, GoalStatus.ACTIVE, clock.wall - 10000, clock.wall - 10000,
                ambitionConfiguration = AmbitionProtocols.configure(phrase, vm.pack, emptyList()))
            val step = Step("SYNTHETIC-partial-step", "wall_pushup", Block.MAIN, 3, reps = 8, rest = 90,
                instruction = "", purpose = "")
            val plan = Plan("SYNTHETIC-partial-plan", "Bilan partiel synthétique", "strength", listOf(step))
            val started = SessionReducer.start("SYNTHETIC-partial-source", plan, clock.wall, clock)
            val result = SetResult("SYNTHETIC-partial-result", step.id, step.exercise, step.block, 1,
                clock.wall, step.load, reps = 6, rpe = 7.125)
            val runtime = vm.activeSession.runtime
            fun canonical() = vm.state.value.sessions.single { it.id == started.id }
            var frozen = compose.repositoryFixture {
                vm.repo.reset()
                vm.repo.saveGoal(null, goal)
                vm.repo.start(started, Decision("SYNTHETIC-partial-start", clock.wall, plan.id, emptyList()))
                assertEquals(SessionCommit.APPLIED, vm.repo.commitSession(runtime.action(started, ActionKind.VALIDATE, result)))
                val recorded = Snapshot(vm.repo.current(), true).sessions.single { it.id == started.id }
                assertEquals(SessionCommit.APPLIED, vm.repo.commitSession(runtime.action(recorded, ActionKind.ABORT)))
                Snapshot(vm.repo.current(), true)
            }
            val displayed = mutableStateOf(frozen)
            var opened = 0
            compose.setContent {
                val state = displayed.value
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    TrainingRecapHost(vm, state, state.sessions.single { it.id == started.id }, false,
                        close = {}, exercise = {}, previewPlan = { opened++ })
                }
            }
            compose.awaitOrDump("source partielle publiée") { vm.state.value.sessions.any { it.id == started.id && it.finished != null } }
            fun preview(): () -> Boolean {
                compose.awaitOrDump("proposition calculée depuis le journal", 60000) {
                    compose.onAllNodesWithTag("next-sport-session-preview").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithTag("next-sport-session-preview").performScrollTo()
                return action("next-sport-session-preview")
            }
            val oldTargetPreview = preview()
            val beforeTarget = canonical()
            val phrase2 = phrase.replace("140 kg", "145 kg")
            val changed = goal.copy(name = phrase2, modified = clock.wall + 1,
                ambitionConfiguration = AmbitionProtocols.configure(phrase2, vm.pack, emptyList()))
            compose.repositoryFixture { vm.repo.saveGoal(goal, changed) }
            compose.awaitOrDump("nouvelle cible canonique") { vm.state.value.goals.any { it == changed } }
            assertEquals(beforeTarget, canonical()) // The source guard alone cannot detect this change.
            compose.runOnIdle { oldTargetPreview() }
            assertEquals(0, opened)
            frozen = compose.repositoryFixture { Snapshot(vm.repo.current(), true) }
            compose.runOnIdle { displayed.value = frozen }
            val beforeCorrectionPreview = preview()
            val corrected = result.copy(reps = 5, rpe = 8.125)
            compose.repositoryFixture {
                assertEquals(SessionCommit.APPLIED, vm.repo.commitSession(runtime.action(canonical(), ActionKind.EDIT_RESULT, corrected, result.id)))
            }
            compose.awaitOrDump("mesure corrigée publiée") { canonical().actual.singleOrNull() == corrected }
            compose.runOnIdle { beforeCorrectionPreview() }
            assertEquals(0, opened)
            val correctedSnapshot = compose.repositoryFixture { Snapshot(vm.repo.current(), true) }
            val source = correctedSnapshot.sessions.single { it.id == started.id }
            assertEquals(Stage.ABORTED, source.stage)
            assertEquals(1, source.actual.size)
            assertEquals(3, source.plan.steps.single().sets)
            assertNull(source.actual.single().seconds)
            assertNull(source.actual.single().realRest)
            val world = assistantWorld(correctedSnapshot, vm.pack, clock.wall + 1000, ZoneOffset.UTC)
            val selected = requireNotNull(CopilotReadings.selection(SelfNode.SetRecord(source.id, result.id), "set-load"))
            val evidence = requireNotNull(requireNotNull(world.objectReader).read(selected, world))
            val actual = evidence.facts.single { it.startsWith("Réalisé —") }
            assertTrue(actual, actual.contains("RPE 8,125/10 déclaré"))
            assertTrue(actual, actual.contains("repos réel inconnu"))
            val contributions = compose.repositoryFixture { vm.repo.sessionAmbitionContributions(source.id, vm.pack) }
            val scene = SessionContributionScenes.read(contributions)
            assertEquals(6, scene.sections.single().rows.size)
            assertTrue(scene.outcomeFr.contains("partielles"))
            assertTrue(scene.sections.single().rows.none { it.afterFr.startsWith("Après, repère de cette source") })
            compose.runOnIdle { displayed.value = correctedSnapshot }
            val beforeWithdrawalPreview = preview()
            compose.repositoryFixture {
                assertEquals(SessionCommit.APPLIED, vm.repo.commitSession(runtime.action(source, ActionKind.RESET_STEP, target = step.id)))
            }
            compose.awaitOrDump("retrait de la série publié") { canonical().actual.isEmpty() }
            compose.runOnIdle { beforeWithdrawalPreview() }
            assertEquals(0, opened)
            val withdrawn = compose.repositoryFixture { Snapshot(vm.repo.current(), true) }
            val newWorld = assistantWorld(withdrawn, vm.pack, clock.wall + 2000, ZoneOffset.UTC)
            assertNull(requireNotNull(newWorld.objectReader).read(selected, newWorld))
            assertEquals(listOf(corrected), source.actual) // No mutation of a retained historical snapshot.
            val after = compose.repositoryFixture { SessionContributionScenes.read(vm.repo.sessionAmbitionContributions(source.id, vm.pack)) }
            assertTrue(after.sections.flatMap { it.rows }.none { it.afterFr.startsWith("Après, repère de cette source") })
            compose.runOnIdle { displayed.value = withdrawn }
            val freshPreview = preview()
            val heads = compose.repositoryFixture { vm.repo.backup().entries }
            compose.runOnIdle { freshPreview() }
            assertEquals(1, opened)
            assertEquals(heads, compose.repositoryFixture { vm.repo.backup().entries }) // Preview has no domain write.
        } finally {
            compose.runOnIdle { models.clear() }
        }
    }
}
