package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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

/** Real MainActivity, disk Room and explicit P4 gestures; SYNTHETIC facts, no process-death claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionRevisionApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    private fun openComparison(vm: AppModel) {
        compose.openAmbitionProgramDetails()
        val button = compose.onNodeWithTag("ambition-detail-review-path").performScrollTo()
        val body = compose.onNodeWithTag("ambition-detail")
        val bounds = body.fetchSemanticsNode().boundsInRoot
        if (button.fetchSemanticsNode().boundsInRoot.center.y > bounds.top + bounds.height * .65f)
            body.performTouchInput { swipeUp(startY = height * .65f, endY = height * .4f, durationMillis = 600) }
        compose.waitForIdle()
        if (button.fetchSemanticsNode().boundsInRoot.height <= 0f) button.performScrollTo()
        button.assertIsDisplayed().performClick()
        compose.awaitOrDump("actual revision comparison", 20_000) {
            !vm.ambitionRevision.busy.value && compose.onAllNodesWithTag("ambition-revision").fetchSemanticsNodes().isNotEmpty()
        }
    }
    private fun prepare(vm: AppModel, tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.awaitOrDump("real path P4 prepared", 20_000) {
            !vm.ambitionRevision.busy.value && vm.ambitionRevision.action.value != null
        }
        assertEquals(vm.ambitionRevision.errorFr.value, ActionPhase.PREPARED, vm.ambitionRevision.action.value!!.phase)
    }
    private fun confirmAndReturn(vm: AppModel, predicate: (Goal) -> Boolean) {
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("canonical path decision and page reread", 20_000) {
            val goal = vm.ambitionPage.value?.goal
            goal != null && predicate(goal) && compose.onAllNodesWithTag("ambition-revision").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test fun legacyAmbitionAdoptsARealDocumentThenKeepsRevisesReopensAndUndoesOnlyThePath() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val phrase = "Je veux courir 10 km sur route en moins de 50 minutes."
        val settings = Settings(easyPace = 390, timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 },
            windows = listOf("00:00", "23:59"))
        val legacy = compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(settings), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            val protocol = vm.pack.tests.single { it.id == "run_10k" }
            val test = TestResult("SYNTHETIC-c7-main-reference", protocol.id, 3600.0, now - 2 * 86_400_000L,
                true, true, context = "standardized", version = protocol.version, attempt = "SYNTHETIC-c7-main-reference",
                conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                    course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0,
                distanceM = 10000.0, lowerIsBetter = true)
            vm.repo.put("test", test.id, Codec.json.encodeToString(test), test.at)
            vm.repo.saveActivity(Activity("SYNTHETIC-c7-main-run", "run", now - 4 * 86_400_000L, "UTC",
                duration = 2700, distanceM = 6000.0, rpe = 4.0,
                sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · réalisé", at = now - 4 * 86_400_000L))))
            val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), vm.repo.ambitionFacts(vm.pack))
            AmbitionAdoption.goal(project, 0, now).copy(notes = "SYNTHETIC · note opaque : ceci n'est ni une configuration ni un chemin tenu.").also {
                vm.repo.createGoals(listOf(it))
            }
        }
        val factsOnly = compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "test", "session", "pain")) }
        compose.awaitOrDump("application loaded", 20_000) { vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-goal-${legacy.id}").performScrollTo().performClick()
        compose.awaitOrDump("legacy goal remains a goal, not a reconstructed document", 20_000) {
            vm.ambitionPage.value?.revision?.stage == AmbitionRevisionStage.NO_HELD_PATH
        }
        assertNull(vm.ambitionPage.value!!.goal.heldPath)
        openComparison(vm)
        val previewId = vm.ambitionRevision.presentation.value!!.proposed!!.sessions.first().candidate.id
        compose.onNodeWithTag("ambition-revision-session-$previewId").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-revision-preview").assertExists()
        compose.onNodeWithTag("training-preview").assertDoesNotExist()
        compose.onNodeWithText("Commencer cette séance").assertDoesNotExist()
        assertEquals(factsOnly, compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "test", "session", "pain")) })
        compose.onNodeWithTag("ambition-revision-preview-close").performClick()
        prepare(vm, "ambition-revision-prepare-adopt")
        assertEquals(legacy, compose.repositoryFixture { vm.repo.readAmbitionPath(legacy.id, vm.pack).goal })
        confirmAndReturn(vm) { it.heldPath != null }
        val adopted = vm.ambitionPage.value!!.goal
        assertEquals(legacy.copy(heldPath = adopted.heldPath), adopted)
        assertEquals(factsOnly, compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "test", "session", "pain")) })

        compose.repositoryFixture { vm.repo.put("settings", "preferences",
            Codec.json.encodeToString(settings.copy(weeklyMinutes = (1..7).associateWith { 90 }))) }
        compose.awaitOrDump("dated budget fact creates a proposal", 20_000) { vm.ambitionPage.value?.revision?.stage == AmbitionRevisionStage.PROPOSAL }
        openComparison(vm)
        assertTrue(vm.ambitionRevision.presentation.value!!.causes.any { it.sourceLabelsFr.isNotEmpty() })
        prepare(vm, "ambition-revision-prepare-keep")
        assertEquals(adopted, compose.repositoryFixture { vm.repo.readAmbitionPath(legacy.id, vm.pack).goal })
        confirmAndReturn(vm) { it.heldPath?.lastDecision?.decision == PathDecision.KEEP_CURRENT }
        val kept = vm.ambitionPage.value!!.goal
        val keptSnapshotId = kept.heldPath!!.snapshotId
        assertEquals(adopted.heldPath!!.snapshotId, keptSnapshotId)
        openComparison(vm)
        assertFalse(vm.ambitionRevision.presentation.value!!.canPrepareAdoption)
        assertFalse(vm.ambitionRevision.presentation.value!!.canPrepareKeep)
        compose.onNodeWithTag("ambition-revision-close").performScrollTo().performClick()

        compose.repositoryFixture { vm.repo.put("settings", "preferences",
            Codec.json.encodeToString(settings.copy(weeklyMinutes = (1..7).associateWith { 60 }))) }
        compose.awaitOrDump("a genuinely new budget fact permits another decision", 20_000) { vm.ambitionPage.value?.revision?.stage == AmbitionRevisionStage.PROPOSAL }
        openComparison(vm)
        prepare(vm, "ambition-revision-prepare-adopt")
        assertEquals(kept, compose.repositoryFixture { vm.repo.readAmbitionPath(legacy.id, vm.pack).goal })
        confirmAndReturn(vm) { it.heldPath?.lastDecision?.decision == PathDecision.ADOPT && it.heldPath?.snapshotId != keptSnapshotId }
        val updated = vm.ambitionPage.value!!.goal
        assertEquals(legacy.copy(heldPath = updated.heldPath), updated)
        assertEquals(factsOnly, compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "test", "session", "pain")) })
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val second = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val reopened = compose.repositoryFixture { Repository(second).readAmbitionPath(legacy.id, vm.pack) }
            assertEquals(updated, reopened.goal)
            assertEquals(legacy.notes, reopened.goal.notes)
            assertTrue(reopened.history.any { it.decision.decision == PathDecision.KEEP_CURRENT })
        } finally { second.close() }
        assertNotNull(vm.journalUndo.value)
        compose.onNodeWithText("Annuler", substring = false).performClick()
        compose.awaitOrDump("undo restores the exact previous held document, not settings or activities", 20_000) {
            vm.state.value.goals.singleOrNull { it.id == legacy.id } == kept
        }
        assertEquals(factsOnly, compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "test", "session", "pain")) })
        assertEquals((1..7).associateWith { 60 }, vm.state.value.settings.weeklyMinutes)
    }
}
