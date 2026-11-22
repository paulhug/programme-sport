@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.programmesport.adaptive

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.programmesport.experience.planning.PlanningAgenda
import com.programmesport.experience.planning.PlanningInput2027
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.*

/** The real calendar, reviewed action and repository: opening or preparing never writes the move. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 1.5f, application = TestSportApplication::class)
open class PlannedWorkoutMoveJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    private val restoration = StateRestorationTester(compose)
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2027-11-08T08:00:00Z").toEpochMilli() // Monday, safely after the real runtime clock.
    private val originalAt = LocalDate.of(2027, 11, 9).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
    private lateinit var original: Activity
    @After fun clear() { compose.runOnIdle { models.clear() } }
    private fun model(): AppModel {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("planning", vm)
        val plan = vm.pack.templates.first { it.id == "foundation" }
        original = Activity("synthetic-planned-source", plan.sport, originalAt, zone.id,
            duration = Coach.estimateMinutes(plan) * 60L,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC programme", recordId = "planner:${plan.id}", at = now)),
            targets = plan.steps, state = ActivityState.PLANNED,
            planned = plan.steps.groupBy { it.exercise }.mapValues { (_, steps) -> steps.sumOf { it.sets } })
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, easyPace = 390,
                coachMaxMinutes = 180, windows = listOf("06:00", "23:00"), weeklyMinutes = (1..7).associateWith { 180 })), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            vm.repo.put("activity", original.id, Codec.json.encodeToString(original), original.at)
        }
        restoration.setContent {
            MaterialTheme {
                SportPlanningScreen(vm, {}, {}, nowMillis = { now })
                val action by vm.actionView.collectAsState()
                action?.let { view -> ModalBottomSheet(onDismissRequest = vm::dismissActionDraft) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        ActionCard2027(view, { vm.actionDraft.value?.let(vm::confirmCapabilityAction) }, vm::dismissActionDraft, {})
                    }
                } }
            }
        }
        settled(vm)
        return vm
    }
    private fun settled(vm: AppModel) = compose.awaitOrDump("calendar source read", 20_000) {
        !vm.busy.value && compose.onAllNodesWithTag("sport-planning-live").fetchSemanticsNodes().isNotEmpty()
    }
    private fun current(vm: AppModel) = compose.repositoryFixture { Snapshot(vm.repo.current(), true).activities.single() }
    private fun open() {
        compose.onNodeWithTag("planning-workout-move-${original.id}").performScrollTo().performClick()
        compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-workout-date").performScrollTo().performTextReplacement("2027-11-10")
    }
    @Test fun accessibleDateMoveWritesOnlyAfterTheGlobalConfirmationAndRetainsTheWholePrescription() {
        val vm = model()
        open()
        assertEquals(original, current(vm))
        compose.onNodeWithTag("planning-workout-review").performScrollTo().assertIsEnabled().performClick()
        compose.awaitOrDump("prepared global review", 20_000) { vm.actionDraft.value != null }
        assertEquals(original, current(vm))
        assertEquals("move_planned_activity", vm.actionDraft.value!!.capability)
        compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("confirmed canonical move", 20_000) { vm.actionReceipt.value != null }
        val after = current(vm)
        val target = LocalDate.of(2027, 11, 10).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(original.copy(at = target, zone = zone.id), after)
        assertEquals(original.targets, after.targets)
        assertEquals(original.sources, after.sources)
        assertEquals(ActivityState.PLANNED, after.state)
        assertTrue(after.sets.isEmpty())
        compose.repositoryFixture { assertTrue(vm.repo.current().none { it.kind == "session" }) }
    }
    @Test fun cancellingTheLocalEditorAndChangingTheCanonicalSourceCannotWriteAnOldMove() {
        val vm = model()
        open()
        compose.onNodeWithText("Annuler", useUnmergedTree = true).performScrollTo().performClick()
        assertEquals(original, current(vm))
        assertNull(vm.actionDraft.value)
        open()
        val changed = original.copy(notes = "SYNTHETIC newer canonical source")
        compose.repositoryFixture { vm.repo.put("activity", original.id, Codec.json.encodeToString(changed), changed.at) }
        compose.awaitOrDump("new canonical revision", 20_000) {
            vm.sportState.value?.let(SportPlanningBinding::canonicalActivities)?.singleOrNull()?.notes == changed.notes &&
                compose.onAllNodesWithTag("planning-workout-review").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("planning-workout-review").performScrollTo().performClick()
        compose.onNodeWithTag("planning-workout-stale").assertExists()
        assertEquals(changed, current(vm))
        assertNull(vm.actionDraft.value)
    }
    @Test fun rotationRetainsTheUnconfirmedHourInRamButAReplacementEpochDiscardsTheOldDraft() {
        val vm = model()
        open()
        compose.onNodeWithTag("planning-workout-time").performScrollTo().performTextReplacement("19:23:14.567")
        restoration.emulateSavedInstanceStateRestore()
        compose.awaitOrDump("RAM move draft restored", 20_000) {
            compose.onAllNodesWithTag("planning-workout-time").fetchSemanticsNodes().isNotEmpty()
        }
        compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-workout-time").performScrollTo().assertTextContains("19:23:14.567")
        assertEquals(original, current(vm))
        val replacement = original.copy(notes = "SYNTHETIC replacement generation")
        compose.repositoryFixture { vm.repo.put("activity", original.id, Codec.json.encodeToString(replacement), replacement.at) }
        compose.runOnIdle { vm.dataEpoch.value++ }
        settled(vm)
        compose.onNodeWithTag("planning-workout-move").assertDoesNotExist()
        assertEquals(replacement, current(vm))
        assertNull(vm.actionDraft.value)
    }

    @Test fun longPressDropReportsTheCanonicalSourceAndTargetDayWithoutMovingTheCard() {
        val pack = ContentPack.load()
        val plan = pack.templates.first { it.id == "foundation" }
        val source = Activity("synthetic-drag-source", plan.sport, originalAt, zone.id,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC drag", at = now)), targets = plan.steps, state = ActivityState.PLANNED)
        val day = Instant.ofEpochMilli(source.at).atZone(zone).toLocalDate()
        val scene = PlanningAgenda.scene(PlanningInput2027(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), now, zone.id), day, 2)
        var dropped: Pair<PlanningWorkoutRow, LocalDate>? = null
        compose.setContent { MaterialTheme {
            Planning2027(scene, {}, {}, {}, {}, workouts = PlannedWorkoutPlanning.rows(listOf(source), zone),
                onMoveWorkout = {}, onDropWorkout = { row, target -> dropped = row to target })
        } }
        val sourceNode = compose.onNodeWithTag("planning-workout-${source.id}")
        val sourceBounds = sourceNode.fetchSemanticsNode().boundsInRoot
        val targetBounds = compose.onNodeWithTag("planning-day-${day.plusDays(1)}").fetchSemanticsNode().boundsInRoot
        val targetInSource = targetBounds.center - sourceBounds.topLeft
        sourceNode.performTouchInput {
            down(Offset(center.x, 12f))
            advanceEventTime(700)
            moveTo(targetInSource, delayMillis = 300)
            up()
        }
        compose.runOnIdle {
            assertEquals(source, dropped?.first?.expected)
            assertEquals(day.plusDays(1), dropped?.second)
            assertEquals(originalAt, source.at)
        }
        compose.onAllNodes(hasTestTag("planning-workout-${source.id}") and hasAnyAncestor(hasTestTag("planning-day-$day"))).assertCountEquals(1)
    }

}
