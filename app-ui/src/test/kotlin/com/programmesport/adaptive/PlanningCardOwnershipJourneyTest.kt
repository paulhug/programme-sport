package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.planning.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Real planning engine, private screen, VM and Room. Fixed display clock is explicit, not a device claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 1.3f, application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class PlanningCardOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    private val restoration = StateRestorationTester(compose)
    private var now = Instant.parse("2027-11-08T08:00:00Z").toEpochMilli()
    private val parent = GoalProgram("parent", "Programme exact", defaultPriority = 1.0, created = 10, modified = 20,
        goalOrder = listOf("goal"))
    private val goal = Goal("goal", "Poussée déclarée", "push", "general_push", null, "", 0.5, null,
        GoalStatus.ACTIVE, 10, 20, programId = parent.id, inheritProgramPriority = true)
    private val previews = mutableListOf<Plan>()
    private val opened = mutableListOf<Pair<Goal, GoalProgram?>>()
    @After fun dispose() { compose.runOnIdle { models.clear() } }
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 30_000, predicate)
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun action(tag: String) = compose.onNodeWithTag(tag).performScrollTo().captureApplicationClick()
    private fun tap(tag: String) {
        val node = compose.onNodeWithTag(tag); runCatching { node.performScrollTo() }; node.performClick()
    }
    private fun model(course: SportEngagement? = null, activity: Activity? = null): AppModel {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>()); models.put("planning", vm)
        compose.repositoryFixture {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("09:00", "20:00"))), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            vm.repo.saveGoalProgram(parent, listOf(goal), mapOf(goal.id to null))
            if (course != null) vm.repo.saveSportEngagement(course)
            if (activity != null) vm.repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
        }
        restoration.setContent { MaterialTheme {
            SportPlanningScreen(vm, {}, { previews += it }, nowMillis = { now },
                openGoal = { fail("Typed source callback should be used") }, onOpenGoalSource = { child, programme -> opened += child to programme })
        } }
        settled(vm)
        ready("canonical goal in the current planning") { has("planning-goal-${goal.id}") }
        return vm
    }
    private fun settled(vm: AppModel) = ready("current actual planning") { !vm.busy.value && has("sport-planning-live") }
    private fun scene(vm: AppModel): PlanningScene = compose.repositoryFixture {
        val snapshot = vm.repo.sportSnapshot(vm.pack)
        val base = SportPlanningBinding.input(vm.pack, snapshot, now, "UTC").first
        val start = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate().with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        PlanningAgenda.scene(SportPlanningBinding.calendarInput(vm.pack, snapshot, base, start, 7).input, start, 7)
    }
    private fun openProposal(vm: AppModel): ProposedRow {
        val row = scene(vm).days.flatMap { it.rows }.filterIsInstance<ProposedRow>().first { it.startable }
        tap("planning-row-${row.key}"); compose.expandPlanningSheet(compose)
        return row
    }
    private fun course(): SportEngagement {
        val day = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate().plusDays(1)
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        return SportEngagement("course", "Cours déclaré", "swim", SportEngagement.Recurrence.ONE_OFF,
            dayAt = day, startMinute = 18 * 60, minutes = 60, zoneId = "UTC")
    }
    @Test fun closingAProposalRetiresBothItsPreviewAndStartBeforeAnyVmDispatchAndAFreshCardStillOpens() {
        val vm = model(); val row = openProposal(vm)
        val view = action("planning-proposal-view"); val start = action("planning-proposal-start")
        tap("planning-proposal-close")
        val before = compose.repositoryFixture { vm.repo.current() }
        compose.runOnIdle { view(); start(); assertFalse("A closed sheet must not even dispatch VM.startPlannedSession", vm.busy.value) }
        assertTrue(previews.isEmpty())
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        tap("planning-row-${row.key}"); compose.expandPlanningSheet(compose)
        tap("planning-proposal-view")
        assertEquals(1, previews.size)
        assertEquals(row.planId, previews.single().id)
        assertTrue(vm.state.value.sessions.isEmpty()); assertTrue(vm.state.value.activities.isEmpty())
    }
    @Test fun cancelledThenEndedCourseInvalidatesTheOldProposalEvenIfItsPrescriptionWouldStillFit() {
        val source = course(); val vm = model(source); openProposal(vm)
        val view = action("planning-proposal-view"); val start = action("planning-proposal-start")
        val cancelled = source.copy(exceptions = listOf(EngagementException("cancel", requireNotNull(source.dayAt), EngagementException.Kind.CANCELLED)))
        compose.repositoryFixture { vm.repo.replaceSportEngagements(listOf(source), listOf(cancelled), "UTC") }
        ready("cancelled canonical course emitted") { vm.sportState.value?.engagements?.singleOrNull() == cancelled }
        settled(vm)
        compose.onNodeWithTag("planning-selection-stale").assertExists()
        compose.runOnIdle { view(); start(); assertFalse(vm.busy.value) }
        val ended = cancelled.copy(status = SportEngagement.Status.ENDED)
        compose.repositoryFixture { vm.repo.replaceSportEngagements(listOf(cancelled), listOf(ended), "UTC") }
        ready("ended canonical course emitted") { vm.sportState.value?.engagements?.singleOrNull() == ended }
        settled(vm)
        compose.runOnIdle { view(); start(); assertFalse(vm.busy.value) }
        assertTrue(previews.isEmpty())
        assertEquals(ended, compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).engagements.single() })
        assertTrue(vm.state.value.sessions.isEmpty()); assertTrue(vm.state.value.activities.isEmpty())
    }
    @Test fun anEndedCourseCannotReopenItsOldMoveActionOrReplaceTheCurrentSheetAfterRotation() {
        val source = course(); val vm = model(source)
        val row = scene(vm).days.flatMap { it.rows }.filterIsInstance<PlannedRow>().single { it.engagementId == source.id }
        tap("planning-row-${row.key}"); compose.expandPlanningSheet(compose)
        val oldMove = action("planning-action-move_day")
        val ended = source.copy(status = SportEngagement.Status.ENDED)
        compose.repositoryFixture { vm.repo.replaceSportEngagements(listOf(source), listOf(ended), "UTC") }
        ready("ended source emitted") { vm.sportState.value?.engagements?.singleOrNull() == ended }
        settled(vm)
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { oldMove() }
        compose.onNodeWithTag("planning-selection-stale").assertExists()
        compose.onNodeWithTag("planning-move-date").assertDoesNotExist()
        assertEquals(ended, compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).engagements.single() })
    }
    @Test fun movingTheGoalToAHomonymousParentDoesNotRetargetTheOpenGoalSheetOrItsOldNavigation() {
        val vm = model()
        tap("planning-goal-${goal.id}"); compose.expandPlanningSheet(compose)
        val oldOpen = action("planning-goal-sheet-open")
        val other = parent.copy(id = "other-parent", goalOrder = emptyList())
        val detached = goal.copy(programId = null, inheritProgramPriority = false, inheritProgramDeadline = false, modified = 30)
        val attached = detached.copy(programId = other.id, inheritProgramPriority = true, modified = 40)
        val newParent = other.copy(goalOrder = listOf(goal.id), modified = 40)
        compose.repositoryFixture {
            vm.repo.editGoalProgram(parent, parent.copy(goalOrder = emptyList(), modified = 30), listOf(goal), listOf(detached))
            vm.repo.saveGoalProgram(other, emptyList())
            vm.repo.editGoalProgram(other, newParent, listOf(detached), listOf(attached))
        }
        ready("new exact membership emitted") { vm.sportState.value?.entries
            ?.singleOrNull { it.kind == "goal" && it.entity == goal.id }?.let { Codec.json.decodeFromString<Goal>(it.payload) } == attached }
        settled(vm)
        compose.onNodeWithTag("planning-goal-selection-stale").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { oldOpen() }
        assertTrue(opened.isEmpty())
        compose.onNodeWithTag("planning-goal-selection-stale").assertExists()
        tap("planning-goal-selection-close")
        tap("planning-goal-${goal.id}"); compose.expandPlanningSheet(compose)
        tap("planning-goal-sheet-open")
        assertEquals(listOf(attached to newParent), opened)
        assertEquals(2, vm.state.value.goalPrograms.size)
        assertEquals(listOf(attached), vm.state.value.goals)
    }
    @Test fun aFreshDoneCardKeepsItsCourseInstantAndSourceZoneThroughDraftRotationAndAMinutesOnlyCorrection() {
        now = System.currentTimeMillis() // Only this case commits an actual-date correction through the strict API.
        val sourceZone = ZoneId.of("America/New_York")
        val at = now - 2 * 3_600_000L - 123
        val local = Instant.ofEpochMilli(at).atZone(sourceZone)
        val origin = local.toLocalDate().atStartOfDay(sourceZone).toInstant().toEpochMilli()
        val sourceCourse = SportEngagement("course", "Cours enregistré", "swim", SportEngagement.Recurrence.ONE_OFF,
            dayAt = origin, startMinute = local.hour * 60 + local.minute, minutes = 60, zoneId = sourceZone.id)
        val manual = Source(Origin.MANUAL, "SYNTHETIC fixture explicite", at = at)
        val source = Activity("done", "swim", at, sourceZone.id, duration = 1_800,
            sources = listOf(manual), course = ActivityCourseRef(sourceCourse.id, origin))
        val vm = model(sourceCourse, source)
        val monday = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate()
            .with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        if (Instant.ofEpochMilli(at).atZone(ZoneOffset.UTC).toLocalDate().isBefore(monday)) {
            tap("planning-previous-week"); settled(vm)
            ready("previous visible civil week") { has("planning-row-done-${source.id}") }
        }
        tap("planning-row-done-${source.id}")
        compose.onNodeWithText("Durée en minutes · facultatif").performScrollTo().performTextReplacement("40")
        restoration.emulateSavedInstanceStateRestore()
        ready("restored canonical activity editor") { compose.onAllNodesWithText("Durée en minutes · facultatif").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Durée en minutes · facultatif").performScrollTo().assertTextContains("40")
        compose.onNodeWithText("Enregistrer").performScrollTo().performClick()
        ready("exact source correction committed") { !vm.busy.value && vm.state.value.activities.singleOrNull()?.duration == 2_400L }
        val saved = vm.state.value.activities.single()
        assertEquals(source.id, saved.id); assertEquals(source.at, saved.at); assertEquals(source.zone, saved.zone)
        assertEquals(source.course, saved.course); assertEquals(source.sets, saved.sets); assertEquals(source.targets, saved.targets)
        assertTrue(saved.sources.contains(manual))
        assertEquals(ActivityState.COMPLETED, saved.state)
        assertEquals(sourceCourse, compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).engagements.single() })
        assertEquals(listOf(goal), vm.state.value.goals); assertEquals(listOf(parent), vm.state.value.goalPrograms)
        assertTrue(vm.state.value.sessions.isEmpty()); assertTrue(vm.state.value.tests.isEmpty())
    }
}
