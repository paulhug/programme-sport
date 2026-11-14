package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Canonical legacy six-axis fixture: checks the real programme/Coach navigation, not a simulated P4. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompositeProgrammeAxesApplicationJourneyTest {
    @get:Rule(order = 0) val restoreOwner = RestoreBackupOwnerRule()
    @get:Rule(order = 1) val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 20_000, predicate)
    private val kinds = setOf("goal", "goal_program", "activity", "session", "test", "observation", "benchmark")
    private fun seed(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("loaded application") { vm.state.value.loaded && has("nav-training") }
        compose.openProductDestination("settings")
        compose.waitForIdle()
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.saveGoalProgram(CompositeAxesFixture.parent, listOf(CompositeAxesFixture.goal),
                mapOf(CompositeAxesFixture.goal.id to null))
        }
        ready("one canonical six-axis ambition") { vm.state.value.goals.size == 1 && vm.state.value.goalPrograms.size == 1 }
        return vm
    }
    @Test fun parentHasSixAxesThenOpensTheActualAmbitionAndReturnsToTheSameExpandedSourceAfterRotation() {
        val vm = seed()
        compose.onNodeWithText("Gérer les programmes d'objectifs").performScrollTo().performClick()
        compose.onNodeWithTag("goal-program-${CompositeAxesFixture.parent.id}").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) /* the card, not a child row under the finger */
        ready("six axes in real parent") { has("composite-program-axis-count") }
        compose.onNodeWithTag("composite-program-axis-count").performScrollTo().assertTextContains("6 axes", substring = true)
        compose.onNodeWithTag("composite-program-all-axes").performScrollTo().performClick()
        compose.activityRule.scenario.recreate()
        ready("all axes stay expanded") { has("composite-program-axis-5") }
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        compose.onNodeWithTag("program-goal-ambition-${CompositeAxesFixture.goal.id}").performScrollTo().performClick()
        ready("actual canonical ambition") { has("ambition-detail") && vm.ambitionPage.value?.goalId == CompositeAxesFixture.goal.id }
        assertEquals(CompositeAxesFixture.goal, vm.state.value.goals.single())
        compose.onNodeWithTag("ambition-detail-back").performClick()
        ready("same expanded parent restored") { has("composite-program-axis-5") }
        compose.onNodeWithTag("composite-program-axis-count").performScrollTo().assertTextContains("6 axes", substring = true)
        assertEquals(listOf(CompositeAxesFixture.goal), vm.state.value.goals)
        assertEquals(listOf(CompositeAxesFixture.parent), vm.state.value.goalPrograms)
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
    }
    @Test fun coachAnalysisUsesEachAxisAndTheRealAmbitionInsteadOfFreeMetricAnalysisWithoutWritingAnotherGoal() {
        val vm = seed()
        compose.openProductDestination("coach")
        compose.onNodeWithTag("choice-Vue du Coach").performScrollTo().performClick()
        compose.onNode(hasText("Analyse et progression") and hasAnyAncestor(isPopup())).performClick()
        ready("typed composite analysis") { has("composite-program-axis-count") }
        compose.onNodeWithTag("composite-program-axis-count").performScrollTo().assertTextContains("6 axes", substring = true)
        compose.onNodeWithTag("composite-program-all-axes").performScrollTo().performClick()
        compose.onNodeWithTag("composite-program-axis-5").performScrollTo().assertExists()
        compose.onAllNodesWithText("Suivi libre", substring = true, ignoreCase = true).assertCountEquals(0)
        compose.onAllNodesWithText("Amélioration générale, sans cible chiffrée").assertCountEquals(0)
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        compose.onNodeWithTag("composite-program-open-ambition").performScrollTo().performClick()
        ready("actual ambition opened from Coach") { has("ambition-detail") && vm.ambitionPage.value?.goalId == CompositeAxesFixture.goal.id }
        compose.onNodeWithTag("ambition-detail-back").assertTextContains("Retour au Coach", substring = true).performClick()
        ready("same analysis restored") { has("composite-program-axis-5") }
        assertEquals(1, vm.state.value.goals.size)
        assertEquals(1, vm.state.value.goalPrograms.size)
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
    }
    @Test fun coachNativeAmbitionSettingsNeverAskForAnInventedNumericMeasureAndPreserveAllSixAxes() {
        val vm = seed()
        compose.openProductDestination("coach")
        compose.onNodeWithTag("choice-Vue du Coach").performScrollTo().performClick()
        compose.onNode(hasText("Tous mes objectifs") and hasAnyAncestor(isPopup())).performClick()
        compose.openGoalSheet(vm, CompositeAxesFixture.goal.name, "goal-action-edit")
        compose.onNodeWithTag("goal-action-edit").performScrollTo().performClick()
        ready("native metadata form") { has("goal-inherited-metadata") }
        compose.onNodeWithText("Unité").assertDoesNotExist()
        compose.onNodeWithText("Mesure suivie").assertDoesNotExist()
        compose.onNodeWithTag("choice-Priorité").performScrollTo().performClick()
        compose.onNode(hasText("MOYENNE") and hasAnyAncestor(isPopup())).performClick()
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        compose.onNodeWithText("Enregistrer les réglages de l’ambition").performScrollTo().performClick()
        ready("one native source saved without made-up unit") {
            !vm.busy.value && vm.state.value.goals.single().priority == 1.0 && !has("goal-inherited-metadata")
        }
        val saved = vm.state.value.goals.single()
        assertEquals(CompositeAxesFixture.goal.copy(priority = 1.0, inheritProgramPriority = false, modified = saved.modified), saved)
        assertEquals("", saved.unit)
        assertNull(saved.target)
        assertEquals(CompositeAxesFixture.goal.name, saved.name)
        assertEquals(CompositeAxesFixture.goal.ambitionConfiguration, saved.ambitionConfiguration)
        assertEquals(CompositeAxesFixture.goal.heldPath, saved.heldPath)
        assertEquals(6, CompositeProgramAxesBinding.read(saved, vm.state.value.goalPrograms, vm.state.value, vm.pack,
            System.currentTimeMillis(), java.time.ZoneOffset.UTC).axes.size)
        assertEquals(before.filter { it.kind != "goal" }, compose.repositoryFixture { vm.repo.currentKinds(kinds) }.filter { it.kind != "goal" })
        assertEquals(1, vm.state.value.goals.size)
        assertEquals(1, vm.state.value.goalPrograms.size)
    }

    @Test fun coachTrajectoryOpensTheRawCanonicalAmbitionEvenWhenItsDisplayedMetadataIsInherited() {
        val vm = seed()
        val raw = vm.state.value.goals.single()
        assertEquals(0.5, raw.priority, 0.0)
        assertEquals(1.5, vm.state.value.input(vm.pack).goals.single().priority, 0.0)
        assertNull(raw.deadline)
        assertNotNull(vm.state.value.input(vm.pack).goals.single().deadline)
        compose.openProductDestination("coach")
        ready("six axes in trajectory") { has("composite-program-axis-count") }
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        compose.onNodeWithTag("composite-program-open-ambition").performScrollTo().performClick()
        ready("raw source accepted by actual navigation guard") {
            has("ambition-detail") && vm.ambitionPage.value?.goalId == raw.id
        }
        compose.onNodeWithTag("ambition-detail-back").assertTextContains("Retour au Coach", substring = true).performClick()
        ready("same six-axis trajectory") { has("composite-program-axis-count") }
        assertEquals(raw, vm.state.value.goals.single())
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
    }

}
