package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.planning.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.*

/** Real recurrence/exception engine behind calendar browsing; derived proposals retain the real clock. */
class PlanningCalendarBindingTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private val monday = LocalDate.of(2026, 11, 9)
    private fun day(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()
    private fun snapshot(course: SportEngagement, activities: List<Activity> = emptyList()) = SportJournalSnapshot.fromCurrent(pack,
        listOf(Entry("settings-revision", "preferences", "settings", now, now, zone.id, Codec.json.encodeToString(Settings(timeZoneId = zone.id))),
            Entry("course-revision", course.id, "sport_engagement", now, now, zone.id, Codec.json.encodeToString(course))) +
            activities.map { Entry("activity-${it.id}-revision", it.id, "activity", it.at, now, zone.id, Codec.json.encodeToString(it)) })
    private fun base(snapshot: SportJournalSnapshot, at: Long = now) = PlanningInput2027(snapshot.engagements.map(SportPlanningBinding::experience),
        emptyList(), emptyList(), emptyList(), snapshot.input.activities.filter(ActivityFacts::isCompleted).map {
            DoneActivity2027(it.id, it.sport, "SYNTHETIC réalisation", it.at, it.duration,
                engagementId = it.course?.engagementId, occurrenceDay = it.course?.occurrenceDay)
        }, at, zone.id)

    @Test fun historicalOccurrenceAndItsExactCompletedLinkSurviveBrowsingWithoutTurningTheClockBack() {
        val course = SportEngagement("synthetic-ended-validity", "SYNTHETIC cours", "swim", SportEngagement.Recurrence.RECURRENT,
            dayIso = 1, startMinute = 18 * 60, minutes = 60, zoneId = zone.id, untilAt = day(monday.plusDays(2)))
        val doneAt = monday.atTime(18, 5).atZone(zone).toInstant().toEpochMilli()
        val done = Activity("synthetic-done", "swim", doneAt, zone.id, duration = 3_300,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC réalisé", at = doneAt)), course = ActivityCourseRef(course.id, day(monday)))
        val snapshot = snapshot(course, listOf(done))
        val original = base(snapshot)
        val calendar = SportPlanningBinding.calendarInput(pack, snapshot, original, monday, 7)
        assertEquals(now, calendar.input.nowAt)
        assertEquals(original.proposals, calendar.input.proposals)
        assertEquals(original.activities, calendar.input.activities)
        assertEquals(1, calendar.input.occurrences.size)
        val row = PlanningAgenda.scene(calendar.input, monday, 7).days.first().rows.single() as DoneRow
        assertEquals("done-${done.id}", row.key)
        assertEquals(course.id, row.engagementId)
        assertEquals(done.at, row.startAt)
    }

    @Test fun movedOccurrenceOutsideTheOriginWeekRetainsItsRealOriginAndAppearsAtTheRealDestination() {
        val origin = monday.minusWeeks(1)
        val course = SportEngagement("synthetic-moved-course", "SYNTHETIC cours", "swim", SportEngagement.Recurrence.ONE_OFF,
            dayAt = day(origin), startMinute = 18 * 60, minutes = 60, zoneId = zone.id,
            exceptions = listOf(EngagementException("synthetic-move", day(origin), EngagementException.Kind.MOVED,
                movedStartMinute = 19 * 60, movedDay = day(monday))))
        val snapshot = snapshot(course)
        val calendar = SportPlanningBinding.calendarInput(pack, snapshot, base(snapshot), monday, 7)
        val source = calendar.input.occurrences.single()
        assertEquals(origin.atTime(18, 0).atZone(zone).toInstant().toEpochMilli(), source.startAt)
        assertEquals(monday.atTime(19, 0).atZone(zone).toInstant().toEpochMilli(), source.movedTo!!.startAt)
        val row = PlanningAgenda.scene(calendar.input, monday, 7).days.first().rows.single() as PlannedRow
        assertEquals(day(origin), row.occurrenceDay)
        assertEquals(course.id, row.engagementId)
        assertEquals(PlannedState.MOVED, row.state)
        assertEquals(now, calendar.input.nowAt)
    }

    @Test fun aSpringGapInTheBrowsedWeekIsReportedWithoutInventingAnOccurrence() {
        val springMonday = LocalDate.of(2027, 3, 22)
        val course = SportEngagement("synthetic-gap-course", "SYNTHETIC cours", "swim", SportEngagement.Recurrence.RECURRENT,
            dayIso = 7, startMinute = 2 * 60 + 30, minutes = 60, zoneId = zone.id)
        val snapshot = snapshot(course)
        val original = base(snapshot)
        val calendar = SportPlanningBinding.calendarInput(pack, snapshot, original, springMonday, 7)
        assertTrue(calendar.input.occurrences.isEmpty())
        val unresolved = calendar.unresolved.single()
        assertEquals(course.id, unresolved.engagementId)
        assertEquals(LocalDate.of(2027, 3, 28), unresolved.localDate)
        assertEquals(150, unresolved.localStartMinute)
        assertEquals(zone.id, unresolved.zoneId)
        assertEquals(now, calendar.input.nowAt)
    }
}
