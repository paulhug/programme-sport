package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Requires the separate Root Main typed planning-source patch. All navigation uses actual controls. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class PlanningGoalReturnApplicationJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 30_000, predicate)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag); runCatching { node.performScrollTo() }; node.performClick()
    }
    @Test fun dayWeekPlanningOpensTheActualCompositeAmbitionThenReturnsToItsExactParentAfterRotationWithoutWrites() {
        var vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("actual application loaded") { vm.state.value.loaded && has("nav-today") }
        if (has("creation-welcome")) tap("creation-welcome-later")
        val parent = CompositeAxesFixture.parent
        val goal = CompositeAxesFixture.goal
        val homonym = parent.copy(id = "SYNTHETIC-other-parent", goalOrder = emptyList())
        compose.repositoryFixture {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))))
            vm.repo.saveGoalProgram(parent, listOf(goal), mapOf(goal.id to null))
            vm.repo.saveGoalProgram(homonym, emptyList())
        }
        ready("exact source parent and homonym loaded") { vm.state.value.goalPrograms.size == 2 && vm.state.value.goals.singleOrNull() == goal }
        val kinds = setOf("goal", "goal_program", "activity", "session", "test", "observation", "benchmark")
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        tap("nav-today")
        tap("open-week-review")
        tap("week-review-section-2")
        compose.onNodeWithText("Examiner le planning et les disponibilités").performScrollTo().performClick()
        ready("actual Main planning source") { has("planning-goal-${goal.id}") }
        tap("planning-goal-${goal.id}"); compose.expandPlanningSheet(compose)
        tap("planning-goal-sheet-open")
        ready("canonical child ambition opened by actual planning callback") { has("ambition-detail") && vm.ambitionPage.value?.goal == goal }
        compose.assertTagShowsText("ambition-detail-back", "Retour au programme")
        compose.activityRule.scenario.recreate()
        vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("same child after rotation") { has("ambition-detail") && vm.ambitionPage.value?.goal == goal }
        tap("ambition-detail-back")
        ready("exact parent contains the actual child") { has("program-child-participation-${goal.id}") && has("composite-program-axis-count") }
        compose.onNodeWithTag("composite-program-axis-count").performScrollTo().assertTextEquals("6 axes · une seule ambition conservée")
        compose.onNodeWithText("Retour aux programmes").assertExists()
        assertEquals(listOf(goal), vm.state.value.goals)
        assertEquals(setOf(parent, homonym), vm.state.value.goalPrograms.toSet())
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
    }
    @Test fun choosingFromPlanningOverridesThePreviousAnalysisViewAndOpensTheActualGoalSelectorWithoutWritingUntilToggle() {
        var vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("application loaded") { vm.state.value.loaded && has("nav-today") }
        if (has("creation-welcome")) tap("creation-welcome-later")
        val goal = Goal("SYNTHETIC-selection", "Poussée source", "push", "general_push", null, "", 1.0,
            null, GoalStatus.ACTIVE, 10, 20)
        compose.repositoryFixture {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))))
            vm.repo.saveGoal(null, goal)
        }
        ready("actual goal loaded") { vm.state.value.goals.singleOrNull() == goal }
        compose.openProductDestination("coach")
        compose.onNodeWithTag("choice-Vue du Coach").performScrollTo().performClick()
        compose.onNodeWithText("Analyse et progression").performClick()
        compose.assertTagShowsText("choice-Vue du Coach", "Analyse et progression")
        tap("nav-today"); tap("open-week-review"); tap("week-review-section-2")
        compose.onNodeWithText("Examiner le planning et les disponibilités").performScrollTo().performClick()
        ready("actual planning goal chooser") { has("planning-goals-choose") }
        val settingsBefore = compose.repositoryFixture { vm.repo.currentKinds(setOf("settings")) }
        val factsBefore = compose.repositoryFixture { vm.repo.currentKinds(setOf("goal", "goal_program", "activity", "session", "test", "observation")) }
        tap("planning-goals-choose")
        ready("real selector visible rather than restored analysis") { has("coach-goal-summary-${goal.id}") &&
            compose.onNodeWithTag("coach-goal-summary-${goal.id}").isDisplayed() }
        compose.assertTagShowsText("choice-Vue du Coach", "Trajectoire actuelle")
        assertEquals(settingsBefore, compose.repositoryFixture { vm.repo.currentKinds(setOf("settings")) })
        compose.onNodeWithTag("coach-goal-summary-${goal.id}").performScrollTo().assertIsDisplayed().performClick()
        ready("explicit user toggle changes the actual selection") { !vm.busy.value && vm.state.value.settings.coachGoalIds == emptySet<String>() }
        compose.onNodeWithTag("coach-goal-summary-${goal.id}").assert(
            SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "Objectif non suivi"))
        assertEquals(factsBefore, compose.repositoryFixture { vm.repo.currentKinds(setOf("goal", "goal_program", "activity", "session", "test", "observation")) })
        compose.onNodeWithTag("choice-Vue du Coach").performScrollTo().performClick()
        compose.onNodeWithText("Analyse et progression").performClick()
        compose.activityRule.scenario.recreate()
        vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("consumed navigation request preserves the later user view after rotation") { has("choice-Vue du Coach") }
        compose.assertTagShowsText("choice-Vue du Coach", "Analyse et progression")
        assertEquals(emptySet<String>(), vm.state.value.settings.coachGoalIds)
        assertEquals(listOf(goal), vm.state.value.goals)
    }
}
