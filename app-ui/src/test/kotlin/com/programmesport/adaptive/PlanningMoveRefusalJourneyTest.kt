package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Actual move form and Room: civil-time rejection must be readable inside the active sheet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PlanningMoveRefusalJourneyTest {
    @get:Rule(order = 0) val owner = RestoreBackupOwnerRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test fun aSkippedCivilHourIsExplainedInTheMoveSheetBeforeAnyWriteAndCanBeCorrected() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val vm = AppModel(app)
        val models = ViewModelStore().apply { put("planning-move-refusal", vm) }
        val database = app.fixtureJournalDatabase
        val zone = ZoneId.of("Europe/Paris")
        val now = LocalDate.of(2027, 3, 22).atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
        val day = LocalDate.of(2027, 3, 24).atStartOfDay(zone).toInstant().toEpochMilli()
        val original = SportEngagement("synthetic-civil-move", "SYNTHETIC cours", "swim",
            SportEngagement.Recurrence.ONE_OFF, dayAt = day, startMinute = 18 * 60 + 30,
            minutes = 60, zoneId = zone.id)
        try {
            compose.repositoryFixture {
                owner.attach(database)
                vm.repo.reset()
                vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id)), now)
                vm.repo.saveSportEngagement(original)
            }
            compose.setContent { MaterialTheme { SportPlanningScreen(vm, {}, {}, nowMillis = { now }) } }
            val row = "planning-row-course-${original.id}-$day"
            compose.awaitOrDump("actual course ready before moving") {
                !vm.busy.value && compose.onAllNodesWithTag(row).fetchSemanticsNodes().size == 1
            }
            val before = compose.repositoryFixture { vm.repo.backup().entries }
            compose.onNodeWithTag(row).performScrollTo().performClick()
            compose.awaitOrDump("actual course actions") {
                compose.onAllNodesWithTag("planning-course-sheet").fetchSemanticsNodes().isNotEmpty()
            }
            compose.expandPlanningSheet(compose)
            compose.onNodeWithTag("planning-action-move_day").performScrollTo().assertIsDisplayed().performClick()
            compose.expandPlanningSheet(compose)
            compose.onNodeWithTag("planning-move-date").performScrollTo().assertIsDisplayed().performTextReplacement("28/03/2027")
            compose.onNodeWithTag("planning-move-time").performScrollTo().assertIsDisplayed().performTextReplacement("02:30")
            compose.onNodeWithTag("planning-move-submit").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("civil rejection is in the actual move sheet") {
                compose.onAllNodesWithTag("planning-move-error").fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithTag("planning-move-error").performScrollTo().assertIsDisplayed()
                .assertTextContains("heure sautée", substring = true)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            assertEquals(before, compose.repositoryFixture { vm.repo.backup().entries })
            assertEquals(listOf(original), compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).engagements })
            compose.onNodeWithTag("planning-move-time").performScrollTo().performTextReplacement("03:30")
            compose.onNodeWithTag("planning-move-submit").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("the explicitly corrected civil hour is saved") {
                !vm.busy.value && vm.sportState.value?.engagements?.singleOrNull()?.exceptions?.singleOrNull()?.movedStartMinute == 210 &&
                    compose.onAllNodesWithTag("planning-receipt").fetchSemanticsNodes().isNotEmpty()
            }
            val after = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
            val saved = after.engagements.single()
            assertEquals(original.id, saved.id)
            assertEquals(original.zoneId, saved.zoneId)
            assertEquals(210, saved.exceptions.single().movedStartMinute)
            val plan = SportPlanningBinding.input(vm.pack, after, now, zone.id).second
            assertTrue(plan.unresolved.isEmpty())
            assertEquals(Instant.parse("2027-03-28T01:30:00Z").toEpochMilli(), plan.occurrences.single().movedTo!!.startAt)
            assertTrue(after.input.activities.isEmpty())
            assertTrue(compose.repositoryFixture { vm.repo.current().none { it.kind in setOf("session", "activity") } })
        } finally { compose.runOnIdle { models.clear() } }
    }
}
