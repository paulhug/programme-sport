package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import java.time.*
import java.util.TimeZone
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real navigation, production forms/host and canonical repository. No replacement calendar or writer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PlanningJournalCourseJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val originalZone = TimeZone.getDefault()
    private val zone = ZoneId.of("Europe/Paris")
    @Before fun setZone() { TimeZone.setDefault(TimeZone.getTimeZone(zone)) }
    @After fun resetZone() { TimeZone.setDefault(originalZone) }
    private fun model() = ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun settled(vm: AppModel) {
        compose.awaitOrDump("journal et planning à la même révision", 20_000) {
            !vm.busy.value && vm.sportState.value?.revision == compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).revision } &&
                compose.onAllNodesWithTag("planning-add").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }
    private fun courses(vm: AppModel) = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).engagements }
    private fun activities(vm: AppModel) = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).input.activities }
    private fun openPlanning() {
        if (compose.onAllNodesWithTag("planning-add").fetchSemanticsNodes().isNotEmpty()) return
        compose.openProductDestination("coach")
        compose.onNodeWithTag("coach-planning").performScrollTo().performClick()
        compose.awaitOrDump("planning réel ouvert", 20_000) { compose.onAllNodesWithTag("planning-add").fetchSemanticsNodes().isNotEmpty() }
    }
    private fun addCourse(vm: AppModel, name: String, today: LocalDate) {
        compose.onNodeWithTag("planning-add").performScrollTo().performClick(); compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-form-name").performScrollTo().performTextReplacement(name)
        compose.onNodeWithTag("planning-form-sport-swim").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-day-${today.dayOfWeek.value}").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("00:00")
        compose.onNodeWithTag("planning-form-minutes-60").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-submit").performScrollTo().performClick(); settled(vm)
    }
    private fun planned(id: String, day: Long) = compose.onNodeWithTag("planning-row-course-$id-$day")
    /** « Ma semaine » shows one ISO week; the following week is reached with its real « Semaine suivante » button. */
    private fun showWeek(tag: String, monday: LocalDate) {
        compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().performClick()
        val label = java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.FRENCH)
        val range = "Du ${monday.format(label)} au ${monday.plusDays(6).format(label)} · $zone"
        compose.awaitOrDump("semaine affichée : $range", 10_000) {
            compose.onAllNodes(hasTestTag("planning-week-range") and hasText(range)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }
    private fun monday(day: LocalDate) = day.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    @Test fun explicitCourseChoicePersistsThenCorrectionAndDeletionRestoreBothCourses() {
        var vm = model()
        compose.awaitOrDump("application chargée", 20_000) { vm.state.value.loaded }
        compose.openProductDestination("coach")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, localAssistantEnabled = false)), System.currentTimeMillis())
        }
        compose.onNodeWithTag("coach-planning").performScrollTo().performClick(); settled(vm)
        val today = LocalDate.now(zone)
        val day = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val next = today.plusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli()
        addCourse(vm, "CLUB A", today); addCourse(vm, "CLUB B", today)
        val a = courses(vm).single { it.label == "CLUB A" }.id
        val b = courses(vm).single { it.label == "CLUB B" }.id
        planned(a, day).assertExists(); planned(b, day).assertExists()

        compose.onNodeWithTag("planning-record-activity").performScrollTo().performClick()
        compose.onNodeWithTag("choice-Discipline").performScrollTo().performClick()
        compose.onNodeWithText("Natation").performClick()
        val at = today.atTime(0, 5).atZone(zone).toInstant().toEpochMilli()
        compose.onNodeWithText("Date et heure locales").performScrollTo().performTextReplacement(inputDate(at))
        compose.onNodeWithText("Durée en minutes · facultatif").performScrollTo().performTextReplacement("55")
        compose.onNodeWithTag("choice-Cours réalisé").performScrollTo().assertTextContains("Aucun cours confirmé", substring = true).performClick()
        val choices = compose.runOnIdle { vm.activityCourseChoices("swim", at, null) }
        assertEquals("deux cours possibles, aucun choix automatique", 2, choices.size)
        compose.onNodeWithText(choices.single { it.ref.engagementId == b }.labelFr).performClick()
        compose.onNodeWithText("Enregistrer", useUnmergedTree = true).performScrollTo().performClick(); settled(vm)
        val saved = activities(vm).single()
        assertEquals(ActivityCourseRef(b, day), saved.course)
        assertEquals(Origin.MANUAL, saved.fieldSources["course"]?.origin)
        planned(a, day).assertExists()
        compose.onAllNodesWithTag("planning-row-course-$b-$day").assertCountEquals(0)
        showWeek("planning-next-week", monday(today).plusWeeks(1))
        planned(a, next).assertExists(); planned(b, next).assertExists()
        showWeek("planning-current-week", monday(today))
        compose.onNodeWithTag("planning-title-done-${saved.id}", useUnmergedTree = true).assertTextContains("CLUB B", substring = true)

        compose.activityRule.scenario.recreate(); vm = model(); openPlanning(); settled(vm)
        assertEquals(ActivityCourseRef(b, day), activities(vm).single().course)
        compose.onNodeWithTag("planning-row-done-${saved.id}").performScrollTo().performClick()
        compose.onNodeWithTag("choice-Cours réalisé").performScrollTo().assertTextContains("CLUB B", substring = true)
        val earlier = today.minusDays(1).atTime(0, 5).atZone(zone).toInstant().toEpochMilli()
        compose.onNodeWithText("Date et heure locales").performScrollTo().performTextReplacement(inputDate(earlier))
        compose.onNodeWithTag("choice-Cours réalisé").performScrollTo().assertTextContains("Aucun cours confirmé", substring = true)
        compose.onNodeWithText("Enregistrer", useUnmergedTree = true).performScrollTo().performClick(); settled(vm)
        assertNull(activities(vm).single().course)
        assertEquals(saved.id, activities(vm).single().id)
        planned(a, day).assertExists(); planned(b, day).assertExists()

        // « Yesterday » is in the previous ISO week on a Monday: open the week that really contains the corrected activity.
        val movedToPreviousWeek = monday(today.minusDays(1)) != monday(today)
        if (movedToPreviousWeek) showWeek("planning-previous-week", monday(today.minusDays(1)))
        compose.onNodeWithTag("planning-row-done-${saved.id}").performScrollTo().performClick()
        compose.onNodeWithTag("activity-remove").performScrollTo().performClick()
        compose.onAllNodesWithText("Retirer").onLast().performClick(); settled(vm)
        assertTrue(activities(vm).isEmpty())
        compose.activityRule.scenario.recreate(); vm = model(); openPlanning(); settled(vm)
        assertTrue(activities(vm).isEmpty())
        if (movedToPreviousWeek) showWeek("planning-current-week", monday(today))
        planned(a, day).assertExists(); planned(b, day).assertExists()
        showWeek("planning-next-week", monday(today).plusWeeks(1))
        planned(a, next).assertExists(); planned(b, next).assertExists()
        val revisions = compose.repositoryFixture { vm.repo.backup().entries.filter { it.kind == "activity" && it.entity == saved.id } }
        assertEquals("un enregistrement, une correction, une suppression", 3, revisions.size)
        assertTrue(revisions.last().deleted)
        assertEquals(setOf(saved.id), revisions.map { it.entity }.toSet())
    }

    @Test fun journalDetailsReadTheCanonicalCourseName() {
        val vm = model()
        compose.awaitOrDump("application chargée", 20_000) { vm.state.value.loaded }
        compose.openProductDestination("coach")
        val day = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val course = SportEngagement("journal-club", "CLUB DU JOURNAL", "swim", SportEngagement.Recurrence.RECURRENT,
            dayIso = LocalDate.now(zone).dayOfWeek.value, startMinute = 0, minutes = 60, zoneId = zone.id)
        val manual = Source(Origin.MANUAL, "Choix explicite", at = System.currentTimeMillis())
        val saved = Activity("journal-realization", "swim", day + 5 * 60_000, zone.id, duration = 3300,
            sources = listOf(manual), course = ActivityCourseRef(course.id, day), fieldSources = mapOf("course" to manual))
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id)), day)
            vm.repo.saveSportEngagement(course)
            vm.repo.saveActivity(saved, vm.pack)
        }
        compose.activity.setContent { MaterialTheme { ActivityRecordDetails(saved, vm.pack, dismiss = {}) } }
        compose.awaitOrDump("association du journal relue") {
            compose.onAllNodes(hasTestTag("activity-course-summary") and hasText("CLUB DU JOURNAL", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("activity-course-summary").assertTextContains("Cours associé", substring = true)
    }
}
