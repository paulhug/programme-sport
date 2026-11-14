package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.experience.actions.ActionPhase
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real adopted ambition → native condition editor/P4 → real BenchmarkHub → same ambition. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FirstGripReferenceApplicationJourneyTest {
    @get:Rule(order = 0) val restoreOwner = RestoreBackupOwnerRule()
    @get:Rule(order = 1) val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val phrase = "Améliorer mon grip"
    private val id = "ambition-123e4567-e89b-12d3-a456-426614174020"
    private val sports = setOf("activity", "session", "test", "observation", "benchmark")
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 20_000, predicate)
    private fun setup(chosen: Boolean): Triple<AppModel, Goal, String> {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("journal loaded") { vm.state.value.loaded && has("nav-training") }
        compose.openProductDestination("settings") // Leave Today before the fixture's own writes.
        compose.waitForIdle()
        val now = System.currentTimeMillis()
        val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), vm.pack)
            .single { it.selection.capacityId == "muscle.grip_endurance" }
        val protocol = vm.pack.tests.single { it.id == "hang_max" }
        val choice = AmbitionProtocolChoice(requirement.id, protocol.id, protocol.version,
            mapOf("grip" to "pronation", "load" to "bodyweight"))
        val goal = Goal(id, phrase, null, "free", null, "", 1.0, null, GoalStatus.ACTIVE, now, now,
            ambitionConfiguration = if (chosen) AmbitionProtocols.configure(phrase, vm.pack, listOf(choice)) else null)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                easyPace = null, weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            vm.repo.saveGoal(null, goal)
        }
        ready("exact goal loaded") { vm.state.value.goals.singleOrNull()?.id == goal.id }
        compose.onNodeWithTag("find-feature").performClick()
        ready("actual personal finder") { has("global-search") }
        compose.onNode(hasText("Que cherches-tu ?") and hasSetTextAction()).performTextReplacement(phrase)
        compose.onNodeWithTag("global-search-personal").performClick()
        ready("actual goal result") { has("global-search-hit-goal-$id") }
        compose.onNodeWithTag("global-search-hit-goal-$id").performScrollTo().performClick()
        ready("current ambition and its native measurement need") {
            vm.ambitionPage.value?.goalId == id && vm.ambitionPage.value?.isCurrent == true && has("first-reference-conditions-${requirement.id}")
        }
        return Triple(vm, goal, requirement.id)
    }
    @Test fun anAlreadyAdoptedGoalOpensTheActualBlockedTestEvenWhenNoCreationPhraseCanConfirm() {
        val (vm, goal, requirement) = setup(chosen = true)
        val before = compose.repositoryFixture { vm.repo.currentKinds(sports) }
        compose.runOnIdle { assertFalse(vm.ambitionAtelier.presentation.value.understanding.canConfirm) }
        compose.onNodeWithTag("first-reference-test-$requirement-hang_max").performScrollTo().performClick()
        ready("native hang preparation page") { compose.onAllNodesWithText("D'abord, un repère facile").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Commencer la préparation").assertDoesNotExist()
        compose.onNodeWithTag("benchmark-ready").assertDoesNotExist()
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(sports) })
        assertTrue(vm.state.value.tests.isEmpty())
        assertTrue(vm.state.value.benchmarks.isEmpty())
        compose.onNodeWithText("Retour à Programmes").performScrollTo().performClick()
        ready("return to the exact adopted ambition") { has("ambition-detail") && vm.ambitionPage.value?.goalId == goal.id && has("first-reference-test-$requirement-hang_max") }
        assertEquals(goal, vm.state.value.goals.single())
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(sports) })
    }
    @Test fun missingGripChoosesActualProtocolAndConditionsThenWritesOnlyAfterExistingP4() {
        val (vm, original, requirement) = setup(chosen = false)
        val before = compose.repositoryFixture { vm.repo.currentKinds(sports) }
        compose.onNodeWithTag("first-reference-test-$requirement-hang_max").assertDoesNotExist()
        compose.onNodeWithTag("first-reference-conditions-$requirement").performScrollTo().performClick()
        ready("targeted native condition editor") { has("first-reference-targeted-editor") && vm.ambitionAtelier.editingGoalId.value == original.id }
        compose.onNodeWithTag("ambition-protocol-option-$requirement-hang_max").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-save-$requirement").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-protocol-field-$requirement-grip").performScrollTo().performTextReplacement("pronation")
        compose.onNodeWithTag("ambition-protocol-condition-$requirement-load-bodyweight").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-save-$requirement").performScrollTo().performClick()
        ready("native choice belongs only to the preview") {
            vm.ambitionAtelier.configuration.value?.choices?.singleOrNull { it.requirementId == requirement }?.conditions?.get("grip") == "pronation"
        }
        assertNull(vm.state.value.goals.single().ambitionConfiguration)
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(sports) })
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.onNodeWithTag("ambition-step-path").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        ready("actual configuration P4") { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertNull(vm.state.value.goals.single().ambitionConfiguration)
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        ready("same ambition updated and first test now accessible") {
            vm.state.value.goals.single().ambitionConfiguration?.choices?.any { it.requirementId == requirement && it.protocolId == "hang_max" } == true &&
                has("first-reference-test-$requirement-hang_max") && !has("first-reference-targeted-editor")
        }
        val saved = vm.state.value.goals.single()
        assertEquals(original.id, saved.id)
        assertEquals(original.name, saved.name)
        assertNull(saved.baseline)
        assertNull(saved.target)
        assertEquals(mapOf("grip" to "pronation", "load" to "bodyweight"), saved.ambitionConfiguration!!.choices.single { it.requirementId == requirement }.conditions)
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(sports) })
        assertTrue(vm.state.value.tests.isEmpty())
        assertTrue(vm.state.value.benchmarks.isEmpty())
    }
}
