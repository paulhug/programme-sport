package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.ambition.AmbitionRevisionStage
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** MainActivity gestures and real canonical P4. Only the starting journal is SYNTHETIC. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionPathFeedApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    private fun click(tag: String, body: String? = null) {
        val button = compose.onNodeWithTag(tag).performScrollTo()
        if (body != null) {
            val root = compose.onNodeWithTag(body)
            val bounds = root.fetchSemanticsNode().boundsInRoot
            if (button.fetchSemanticsNode().boundsInRoot.center.y > bounds.top + bounds.height * .65f)
                root.performTouchInput { swipeUp(startY = height * .65f, endY = height * .35f, durationMillis = 600) }
        }
        button.assertIsDisplayed().performClick()
    }
    private fun awaitComparison(vm: AppModel, id: String) {
        compose.awaitOrDump("actual C7 for the exact source ambition", 20_000) {
            !vm.ambitionRevision.busy.value && vm.ambitionRevision.presentation.value?.goalId == id &&
                compose.onAllNodesWithTag("ambition-revision").fetchSemanticsNodes().isNotEmpty()
        }
    }
    private fun prepare(vm: AppModel) {
        click("ambition-revision-prepare-adopt")
        compose.awaitOrDump("native path review prepared", 20_000) {
            !vm.ambitionRevision.busy.value && vm.ambitionRevision.action.value?.phase == ActionPhase.PREPARED
        }
    }
    private fun returnToToday() {
        if (compose.onAllNodesWithTag("ambition-detail-back").fetchSemanticsNodes().isNotEmpty()) click("ambition-detail-back")
        compose.onNodeWithTag("nav-today").performClick()
        compose.onNodeWithTag("space-tab-today").performClick()
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("actual Jour", 20_000) { compose.onAllNodesWithTag("today-2027").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun canonicalDecisionsAppearInFilAndASourcedJourNoticeOpensP4ThenUndoRemovesOnlyTheRevisedDecision() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val settings = Settings(easyPace = 390, timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))
        val legacy = compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(settings), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            val protocol = vm.pack.tests.single { it.id == "run_10k" }
            val reference = TestResult("SYNTHETIC-feed-main-test", protocol.id, 3600.0, now - 2 * 86_400_000L, true, true,
                context = "standardized", version = protocol.version, attempt = "SYNTHETIC-feed-main-test",
                conditions = BenchmarkConditions("route mesurée", warmupDose = 1, course = BenchmarkCourse("road", true, true, 300, 390)),
                seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
            vm.repo.put("test", reference.id, Codec.json.encodeToString(reference), reference.at)
            vm.repo.saveActivity(Activity("SYNTHETIC-feed-main-run", "run", now - 4 * 86_400_000L, "UTC", duration = 2700,
                distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · réalisé", at = now - 4 * 86_400_000L))))
            val project = CheminProjector.project(AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes."), vm.repo.ambitionFacts(vm.pack))
            val other = CheminProjector.project(AmbitionUnderstanding.understand("Je veux faire 10 tractions strictes."), vm.repo.ambitionFacts(vm.pack))
            val decoy = AmbitionAdoption.goal(other, 0, now).copy(id = "ambition-00000000-0000-0000-0000-000000000001")
            AmbitionAdoption.goal(project, 0, now).also { vm.repo.createGoals(listOf(decoy, it)) }
        }
        val sports = compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "raw_activity", "session", "test", "pain")) }
        val messages = compose.repositoryFixture { vm.repo.currentKinds(setOf("assistant_turn", "conversation_meta")) }
        compose.awaitOrDump("application loaded", 20_000) { vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-goal-ambition-00000000-0000-0000-0000-000000000001").assertExists()
        click("ambition-goal-${legacy.id}")
        compose.awaitOrDump("initial path document not silently adopted", 20_000) { vm.ambitionPage.value?.revision?.stage == AmbitionRevisionStage.NO_HELD_PATH }
        compose.openAmbitionProgramDetails()
        click("ambition-detail-review-path", "ambition-detail")
        awaitComparison(vm, legacy.id)
        prepare(vm)
        assertNull(compose.repositoryFixture { vm.repo.readAmbitionPath(legacy.id, vm.pack).goal.heldPath })
        click("action-confirm")
        compose.awaitOrDump("actual initial path adoption", 20_000) { vm.ambitionPage.value?.goal?.heldPath != null && compose.onAllNodesWithTag("ambition-revision").fetchSemanticsNodes().isEmpty() }
        val first = compose.repositoryFixture { vm.repo.readAmbitionPath(legacy.id, vm.pack) }
        val initialId = first.history.single().decision.id
        returnToToday()
        compose.onNodeWithTag("path-notice-${legacy.id}").assertDoesNotExist()
        compose.onNodeWithTag("space-tab-thread").performClick()
        compose.awaitOrDump("canonical initial decision visible in real Fil", 20_000) { compose.onAllNodesWithTag("path-event-$initialId").fetchSemanticsNodes().isNotEmpty() }
        click("path-event-$initialId-open", "timeline")
        awaitComparison(vm, legacy.id)
        click("ambition-revision-close")
        compose.onNodeWithTag("timeline").assertExists()
        compose.onNodeWithTag("path-event-$initialId").assertExists()
        compose.onNodeWithTag("space-tab-today").performClick()

        compose.repositoryFixture { vm.repo.put("settings", "preferences", Codec.json.encodeToString(settings.copy(weeklyMinutes = (1..7).associateWith { 90 }))) }
        compose.awaitOrDump("sourced current notice in real Jour", 20_000) { compose.onAllNodesWithTag("path-notice-${legacy.id}").fetchSemanticsNodes().isNotEmpty() }
        val beforeReview = compose.repositoryFixture { vm.repo.backup().entries }
        click("path-notice-${legacy.id}-open", "today-2027")
        awaitComparison(vm, legacy.id)
        assertEquals(AmbitionRevisionStage.PROPOSAL, vm.ambitionRevision.presentation.value!!.stage)
        prepare(vm)
        assertEquals(beforeReview, compose.repositoryFixture { vm.repo.backup().entries })
        click("action-confirm")
        compose.awaitOrDump("revised decision stored only after P4", 20_000) {
            val held = vm.ambitionPage.value?.goal?.heldPath
            held != null && held.lastDecision.id != first.lastDecision!!.id && compose.onAllNodesWithTag("ambition-revision").fetchSemanticsNodes().isEmpty()
        }
        val revisedId = compose.repositoryFixture { vm.repo.readAmbitionPath(legacy.id, vm.pack).lastDecision!!.id }
        returnToToday()
        compose.awaitOrDump("accepted proposal is no longer a current notice", 20_000) { compose.onAllNodesWithTag("path-notice-${legacy.id}").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("space-tab-thread").performClick()
        compose.awaitOrDump("new canonical revision in actual Fil", 20_000) { compose.onAllNodesWithTag("path-event-$revisedId").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Annuler", substring = false).performClick()
        compose.awaitOrDump("undo removes revised decision from the actual Fil", 20_000) {
            vm.state.value.goals.singleOrNull { it.id == legacy.id }?.heldPath?.lastDecision?.id == first.lastDecision!!.id &&
                compose.onAllNodesWithTag("path-event-$revisedId").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithTag("path-event-$initialId").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(sports, compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "raw_activity", "session", "test", "pain")) })
        assertEquals((1..7).associateWith { 90 }, vm.state.value.settings.weeklyMinutes)
        assertEquals(messages, compose.repositoryFixture { vm.repo.currentKinds(setOf("assistant_turn", "conversation_meta")) })
    }
}
