package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.programme.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import java.time.*

/** First real program -> exact measurement preview -> reviewed placement -> program.
 * Preparing a future measurement is deliberately not evidence that the measurement happened.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
open class FirstProgramApplicationJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 20_000, predicate)

    @Test fun firstUnknownProgramOpensItsOwnCalibrationAndSavesOnlyTheExplicitlyConfirmedPlannedSession() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("loaded empty journal") { vm.state.value.loaded && has("nav-training") }
        val now = System.currentTimeMillis()
        compose.repositoryFixture {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", coachMaxMinutes = 180,
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
        }
        compose.waitForIdle()
        if (has("creation-welcome")) {
            compose.onNodeWithTag("creation-welcome-next").performScrollTo().performClick()
            compose.onNodeWithTag("creation-welcome-next").performScrollTo().performClick()
        } else {
            compose.onNodeWithTag("nav-training").performClick()
            ready("single Create entry") { has("training-home-create") }
            compose.onNodeWithTag("training-home-create").performScrollTo().performClick()
        }
        ready("real free phrase") { has("ambition-phrase") }
        val phrase = "Je veux faire 140 kg au développé couché"
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        ready("real program proposal") { vm.ambitionAtelier.presentation.value.path.canRequestAdoption }
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        ready("program P4") { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        ready("adopted program and actual unknown references") { vm.ambitionPage.value?.isCurrent == true && has("first-program-measure") }
        val goal = vm.state.value.goals.single()
        assertEquals(phrase, goal.name)
        val sheet = ProgramSheet.parse(goal.name, LocalDate.now(ZoneOffset.UTC), vm.pack.exercises)
        val references = ProgramReferences.read(sheet, vm.state.value.input(vm.pack), vm.state.value.tests, System.currentTimeMillis(), vm.state.value.observations)
        assertTrue(references.single { it.goal.exercise == "bench" }.toMeasure)
        val page = requireNotNull(vm.ambitionPage.value)
        val reading = FirstProgramReferenceBinding.read(references, page.path.sessions)
        val first = reading.measurementSessions.first().candidate
        val before = compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "session", "test", "observation")) }
        compose.onNodeWithTag("first-program-measure").performScrollTo().performClick()
        ready("real calibration preview") { has("training-preview") }
        val navigation = ViewModelProvider(compose.activity)[CentralNavigationMemory::class.java]
        assertEquals(first.plan, navigation.previewPlan.value)
        assertTrue(first.plan.calibration)
        assertEquals(LoadKind.EQUIPMENT_UNKNOWN, first.plan.steps.single { it.exercise == "bench" }.load.kind)
        assertNull(first.plan.steps.single { it.exercise == "bench" }.load.kg)
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "session", "test", "observation")) })
        compose.onNodeWithTag("training-preview-close").performClick()
        ready("same program after preview") { has("first-program-measure") && !has("training-preview") }
        assertEquals(goal.id, vm.ambitionPage.value!!.goalId)

        // Select a real future envelope. The UI does not manufacture a suggested date from weekdays.
        val selectedIndex = reading.measurementSessions.indexOfFirst { session -> session.candidate.envelope?.let {
            LocalDate.parse(it.civilDay).isAfter(LocalDate.now(ZoneId.of(it.zoneId)))
        } == true }
        assertTrue("The canonical C4 project must offer a future measurement envelope", selectedIndex >= 0)
        val selected = reading.measurementSessions[selectedIndex].candidate
        val envelope = requireNotNull(selected.envelope)
        if (selectedIndex > 0) compose.onNodeWithTag("first-program-alternatives").performScrollTo().performClick()
        compose.onNodeWithTag("first-program-place-$selectedIndex").performScrollTo().performClick()
        ready("exact C4 placement") { has("ambition-placement") && vm.ambitionPlacement.state.value.candidate != null }
        assertEquals(selected, vm.ambitionPlacement.state.value.candidate)
        compose.onNodeWithTag("ambition-placement-confirm-date").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().performTextReplacement("10:17")
        compose.onNodeWithTag("ambition-placement-prepare").performScrollTo().performClick()
        ready("measurement placement reviewed") { vm.ambitionPlacement.state.value.reviewCurrent }
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "session", "test", "observation")) })
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        ready("one planned measurement and program restored") {
            vm.state.value.activities.count { it.state == ActivityState.PLANNED } == 1 && !has("ambition-placement") && has("ambition-detail")
        }
        val planned = vm.state.value.activities.single()
        assertEquals(selected.plan.steps, planned.targets)
        assertEquals("calibration", planned.context)
        assertEquals(LocalDate.parse(envelope.civilDay).atTime(10, 17).atZone(ZoneId.of(envelope.zoneId)).toInstant().toEpochMilli(), planned.at)
        assertTrue(planned.sets.isEmpty())
        assertTrue(vm.state.value.sessions.isEmpty())
        assertTrue(vm.state.value.tests.isEmpty())
        assertTrue(vm.state.value.observations.isEmpty())
        assertEquals(goal, vm.state.value.goals.single())
        ready("a planned session does not manufacture the missing level") { has("first-program-unknown") }
        compose.assertTagShowsText("first-program-unknown", "Niveau encore inconnu")
        compose.onNodeWithTag("first-program-week").performScrollTo().performClick()
        ready("real global week review") { has("week-review-current") }
        assertTrue(planned.sets.isEmpty())
        assertTrue(vm.state.value.tests.isEmpty())
    }
}
