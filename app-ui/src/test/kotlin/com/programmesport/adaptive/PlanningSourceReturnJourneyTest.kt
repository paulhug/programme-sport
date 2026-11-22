package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", fontScale = 1.3f, application = TestSportApplication::class)
class PlanningSourceReturnJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    private val restoration = StateRestorationTester(compose)
    @After fun close() { compose.runOnIdle { models.clear() } }
    private val now = Instant.parse("2027-11-08T08:00:00Z").toEpochMilli()
    private val venueZone = ZoneId.of("America/New_York")
    private val originDay = LocalDate.of(2027, 11, 9).atStartOfDay(venueZone).toInstant().toEpochMilli()
    private val course = SportEngagement("SYNTHETIC-course", "SYNTHETIC cours NY", "swim", SportEngagement.Recurrence.ONE_OFF,
        dayAt = originDay, startMinute = 18 * 60 + 30, minutes = 60, zoneId = venueZone.id)
    private val previews = mutableListOf<Plan>()
    private fun model(planned: Boolean = false): Pair<AppModel, Activity?> {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        models.put("SYNTHETIC-planning", vm)
        val template = vm.pack.templates.first { it.id == "foundation" }
        val activity = if (planned) Activity("SYNTHETIC-planned", template.sport,
            LocalDate.of(2027, 11, 9).atTime(18, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), "UTC",
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC programme", "planner:${template.id}", now)),
            targets = template.steps, planned = template.steps.groupBy { it.exercise }.mapValues { it.value.sumOf { step -> step.sets } },
            state = ActivityState.PLANNED) else null
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", easyPace = 390,
                windows = listOf("06:00", "23:00"), weeklyMinutes = (1..7).associateWith { 180 })), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            if (activity == null) vm.repo.saveSportEngagement(course)
            else vm.repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
        }
        restoration.setContent { MaterialTheme { SportPlanningScreen(vm, {}, { previews += it }, nowMillis = { now }) } }
        settled(vm)
        return vm to activity
    }
    private fun settled(vm: AppModel) = compose.awaitOrDump("actual current planning", 25_000) {
        !vm.busy.value && compose.onAllNodesWithTag("sport-planning-live").fetchSemanticsNodes().isNotEmpty()
    }
    private fun openCourse() {
        compose.onNodeWithTag("planning-row-course-${course.id}-$originDay").performScrollTo().performClick()
        compose.expandPlanningSheet(compose)
    }
    private fun openMove() {
        openCourse(); compose.onNodeWithTag("planning-action-move_day").performScrollTo().performClick()
        compose.expandPlanningSheet(compose)
    }
    private fun savedCourse(vm: AppModel) = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).engagements.single() }

    @Test fun courseDateMoveUsesTheVenueWallTimeInsteadOfReinterpretingTheDisplayedUtcTimeAfterRotation() {
        val (vm, _) = model()
        openMove()
        compose.onNodeWithTag("planning-move-time").performScrollTo().assertTextContains("18:30")
        compose.onNodeWithTag("planning-move-zone").performScrollTo().assertTextContains(venueZone.id, substring = true)
        compose.onNodeWithTag("planning-move-date").performScrollTo().performTextReplacement("10/11/2027")
        restoration.emulateSavedInstanceStateRestore()
        compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-move-time").performScrollTo().assertTextContains("18:30")
        compose.onNodeWithTag("planning-move-submit").performScrollTo().performClick()
        compose.awaitOrDump("one exact moved course") { !vm.busy.value && vm.sportState.value?.engagements?.singleOrNull()?.exceptions?.size == 1 }
        settled(vm)
        val saved = savedCourse(vm)
        assertEquals(course.id, saved.id); assertEquals(course.startMinute, saved.startMinute); assertEquals(course.zoneId, saved.zoneId)
        val exception = saved.exceptions.single()
        assertEquals(18 * 60 + 30, exception.movedStartMinute)
        assertEquals(LocalDate.of(2027, 11, 10), Instant.ofEpochMilli(exception.movedDay!!).atZone(venueZone).toLocalDate())
        assertEquals(originDay, exception.day)
        assertTrue(compose.repositoryFixture { vm.repo.current().none { it.kind in setOf("activity", "session", "test") } })
        compose.onNodeWithTag("planning-receipt").performScrollTo().assertExists()
    }
    @Test fun cancellingOneOccurrenceHasOneExplicitConfirmationAndItsActualReceiptSurvivesRotation() {
        val (vm, _) = model()
        openCourse()
        val before = compose.repositoryFixture { vm.repo.current() }
        compose.onNodeWithTag("planning-action-cancel_day").performScrollTo().performClick()
        compose.onNodeWithTag("planning-cancel-confirmation").assertExists()
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        restoration.emulateSavedInstanceStateRestore(); compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-cancel-keep").performScrollTo().performClick()
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        compose.onNodeWithTag("planning-action-cancel_day").performScrollTo().performClick()
        val gate = ReflectionHelpers.getField<Mutex>(vm.repo, "mutex"); val owner = Any(); var held = false
        try {
            compose.repositoryFixture { gate.lock(owner); held = true }
            val confirm = compose.onNodeWithTag("planning-cancel-confirm").performScrollTo().capturedClick()
            compose.runOnIdle { confirm(); confirm() }
            compose.awaitOrDump("actual cancellation queued") { vm.busy.value }
            restoration.emulateSavedInstanceStateRestore()
            gate.unlock(owner); held = false
            settled(vm)
            compose.onNodeWithTag("planning-receipt").performScrollTo().assertExists()
            compose.onNodeWithText("Annuler la modification").performScrollTo().assertExists()
            val saved = savedCourse(vm)
            assertEquals(EngagementException.Kind.CANCELLED, saved.exceptions.single().kind)
            assertEquals(originDay, saved.exceptions.single().day)
            assertEquals(2, compose.repositoryFixture { vm.repo.backup().entries.count { it.kind == "sport_engagement" } })
            assertTrue(compose.repositoryFixture { vm.repo.current().none { it.kind in setOf("activity", "session", "test") } })
        } finally { if (held) gate.unlock(owner) }
    }
    @Test fun aChangedCourseCannotRebaseAnOpenMoveTargetOntoTheNewSource() {
        val (vm, _) = model()
        openMove()
        compose.onNodeWithTag("planning-move-date").performScrollTo().performTextReplacement("10/11/2027")
        val changed = course.copy(minutes = 90)
        compose.repositoryFixture { vm.repo.replaceSportEngagements(listOf(course), listOf(changed), "UTC") }
        settled(vm)
        compose.expandPlanningSheet(compose)
        // The open move sheet is recomposed for the new source; wait until its real button is reachable again.
        compose.awaitOrDump("move sheet still open on the changed source", 10_000) {
            compose.onAllNodesWithTag("planning-move-submit").fetchSemanticsNodes().isNotEmpty()
        }
        val before = compose.repositoryFixture { vm.repo.current() }
        compose.onNodeWithTag("planning-move-submit").performScrollTo().performClick()
        compose.onNodeWithTag("planning-move-error").performScrollTo().assertTextEquals(
            "Ce cours ou son contexte civil a changé. Tes champs restent conservés ; ferme puis rouvre sa source avant de confirmer.")
        compose.onNodeWithTag("planning-move-date").performScrollTo().assertTextContains("10/11/2027")
        compose.onNodeWithTag("planning-move-time").performScrollTo().assertTextContains("18:30")
        assertEquals(changed, savedCourse(vm)); assertEquals(before, compose.repositoryFixture { vm.repo.current() })
    }
    @Test fun anOlderPlannedCardCannotOpenADifferentPrescriptionWithTheSameIdentity() {
        val (vm, originalOrNull) = model(planned = true); val original = requireNotNull(originalOrNull)
        val old = compose.onNodeWithTag("planning-workout-${original.id}").performScrollTo().capturedClick()
        val targets = original.targets.mapIndexed { index, step -> if (index == 0) step.copy(sets = step.sets + 1) else step }
        val changed = original.copy(targets = targets, planned = targets.groupBy { it.exercise }.mapValues { it.value.sumOf { step -> step.sets } })
        compose.repositoryFixture { vm.repo.put("activity", changed.id, Codec.json.encodeToString(changed), changed.at) }
        compose.awaitOrDump("canonical changed prescription") {
            vm.sportState.value?.let(SportPlanningBinding::canonicalActivities)?.singleOrNull() == changed
        }
        compose.runOnIdle { old() }
        assertTrue(previews.isEmpty()); assertTrue(vm.message.value.orEmpty().contains("a changé"))
        assertEquals(ActivityState.PLANNED, changed.state); assertTrue(changed.sets.isEmpty())
        assertTrue(vm.sportState.value!!.input.activities.none { it.id == changed.id })
        compose.onAllNodesWithTag("planning-row-done-${changed.id}").assertCountEquals(0)
    }
    @Test fun aRefusedWorkoutReviewKeepsItsTargetAndClosesOnlyAfterAnActualP4IsPrepared() {
        val (vm, initial) = model(planned = true); val source = requireNotNull(initial)
        val blocker = source.copy(id = "SYNTHETIC-blocker", at = LocalDate.of(2027, 11, 10).atTime(18, 0).toInstant(ZoneOffset.UTC).toEpochMilli())
        compose.repositoryFixture { vm.repo.put("activity", blocker.id, Codec.json.encodeToString(blocker), blocker.at) }
        compose.awaitOrDump("both actual calendar reservations") { vm.sportState.value?.plannedActivities?.size == 2 }
        settled(vm)
        compose.onNodeWithTag("planning-workout-move-${source.id}").performScrollTo().performClick()
        compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-workout-date").performScrollTo().performTextReplacement("2027-11-10")
        compose.onNodeWithTag("planning-workout-review").performScrollTo().performClick()
        compose.awaitOrDump("actual conflicting target refused") { compose.onAllNodesWithTag("planning-workout-stale").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("planning-workout-date").performScrollTo().assertTextContains("2027-11-10")
        assertNull(vm.actionDraft.value)
        assertEquals(source, compose.repositoryFixture { Snapshot(vm.repo.current(), true).activities.single { it.id == source.id } })
        compose.repositoryFixture { vm.repo.delete("activity", blocker.id) }
        compose.awaitOrDump("conflict removed explicitly") { vm.sportState.value?.plannedActivities?.size == 1 }
        settled(vm); compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-workout-review").performScrollTo().performClick()
        compose.awaitOrDump("real P4 published") { vm.actionDraft.value != null }
        compose.onNodeWithTag("planning-workout-move").assertDoesNotExist()
        assertEquals(source, compose.repositoryFixture { Snapshot(vm.repo.current(), true).activities.single() })
        assertTrue(vm.sportState.value!!.input.activities.none { it.id == source.id })
    }
    @Test fun endingACourseRequiresOneConfirmationRatherThanRepeatingTheSameQuestionInTheHost() {
        val (vm, _) = model(); openCourse()
        val before = compose.repositoryFixture { vm.repo.current() }
        compose.onNodeWithTag("planning-action-end").performScrollTo().performClick()
        compose.onNodeWithTag("planning-end-confirmation").assertExists()
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        compose.onNodeWithTag("planning-end-confirm").performScrollTo().performClick()
        compose.awaitOrDump("single explicit end confirmation committed") {
            !vm.busy.value && vm.sportState.value?.engagements?.singleOrNull()?.status == SportEngagement.Status.ENDED
        }
        settled(vm)
        assertEquals(2, compose.repositoryFixture { vm.repo.backup().entries.count { it.kind == "sport_engagement" } })
        assertTrue(compose.repositoryFixture { vm.repo.current().none { it.kind in setOf("activity", "session", "test") } })
    }

}
