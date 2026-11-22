package com.programmesport.experience.planning

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PlanningCalendarWeekTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 11, 13)
    private val monday = LocalDate.of(2026, 11, 9)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun input(activities: List<DoneActivity2027> = emptyList()) = PlanningInput2027(emptyList(), emptyList(), emptyList(), emptyList(), activities, now, zone.id)

    @Test fun civilWeekHasAllSevenDaysIncludingRecordedPastDaysAndTheRealToday() {
        val done = DoneActivity2027("synthetic-source", "swim", "SYNTHETIC natation", monday.atTime(18, 0).atZone(zone).toInstant().toEpochMilli(), 900)
        val scene = PlanningAgenda.scene(input(listOf(done)), monday, 7)
        assertEquals((0L..6L).map(monday::plusDays), scene.days.map { it.date })
        assertEquals(today, scene.days.single { it.isToday }.date)
        val row = scene.days.first().rows.single() as DoneRow
        assertEquals("done-${done.id}", row.key)
        assertEquals(done.at, row.startAt)
        assertNull(row.engagementId)
    }

    @Test fun browsingAnotherWeekDoesNotInventTodayOrChangeTheRealInputTime() {
        val original = input()
        val scene = PlanningAgenda.scene(original, monday.plusWeeks(1), 7)
        assertEquals(7, scene.days.size)
        assertTrue(scene.days.none { it.isToday })
        assertEquals(now, original.nowAt)
        assertTrue(scene.days.all { it.rows.isEmpty() })
        assertTrue(PlanningAgenda.scene(original).days.isEmpty()) // Original default retained.
    }
    @Test fun overnightCourseFromPriorSundayKeepsItsExactOccurrenceAndCanonicalStart() {
        val sunday = monday.minusDays(1)
        val start = sunday.atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
        val course = Engagement2027("synthetic-course", "SYNTHETIC cours", "swim", Engagement2027.Recurrence.RECURRENT,
            dayIso = 7, startMinute = 23 * 60 + 30, minutes = 90, zoneId = zone.id)
        val occurrence = Occurrence2027(course.id, course.label, course.sport, start, 90)
        val scene = PlanningAgenda.scene(input().copy(engagements = listOf(course), occurrences = listOf(occurrence)), monday, 7)
        val continuation = scene.days.first().rows.single() as PlannedRow
        assertEquals(course.id, continuation.engagementId)
        assertEquals(start, continuation.startAt)
        assertEquals(sunday.atStartOfDay(zone).toInstant().toEpochMilli(), continuation.occurrenceDay)
        assertTrue(continuation.timeFr.contains("01:00"))
        assertEquals(PlannedState.ON, continuation.state)
        assertTrue(scene.days.drop(1).all { it.rows.isEmpty() })
    }

}
