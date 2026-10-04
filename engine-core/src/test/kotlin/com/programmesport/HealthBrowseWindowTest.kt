package com.programmesport
import java.time.*
import org.junit.Assert.*
import org.junit.Test
class HealthBrowseWindowTest {
    @Test fun denseDayCanBeReadInQuartersWithoutChangingTheDateOrMissingBoundaries() {
        val zone=ZoneOffset.UTC;var w=HealthBrowseWindow("2026-03-12",1,0,15);val start=w.range(zone).first
        repeat(96) { n->val (a,b)=w.range(zone);assertEquals(start.plusSeconds(n*900L),a);assertEquals(a.plusSeconds(900),b);w=w.move(1,zone)}
        assertEquals("2026-03-13",w.day);assertEquals(0,w.offsetMinutes)
        assertEquals("2026-03-12",w.move(-1,zone).day);assertEquals(1425,w.move(-1,zone).offsetMinutes)
    }
    @Test fun repeatedAutumnHourAndMissingSpringHourAreNavigableWithoutGuessingDates() {
        val zone=ZoneId.of("Europe/Paris")
        for((day,count) in listOf("2026-10-25" to 25,"2026-03-29" to 23)) {
            var w=HealthBrowseWindow(day,1,0,60);val instants=mutableListOf<Instant>()
            repeat(count) {instants+=w.range(zone).first;w=w.move(1,zone)}
            assertEquals(count,instants.distinct().size);assertEquals(LocalDate.parse(day).plusDays(1).toString(),w.day)
            assertEquals(0,w.offsetMinutes)
        }
        val a=HealthBrowseWindow("2026-10-25",1,120,60).range(zone).first.atZone(zone)
        val b=HealthBrowseWindow("2026-10-25",1,180,60).range(zone).first.atZone(zone)
        assertEquals(2,a.hour);assertEquals(2,b.hour);assertNotEquals(a.offset,b.offset)
    }
}
