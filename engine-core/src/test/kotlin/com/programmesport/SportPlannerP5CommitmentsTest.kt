package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class SportPlannerP5CommitmentsTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private fun at(day:String,minute:Int=0)=LocalDate.parse(day).atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant().toEpochMilli()
    private fun input()=Input(emptyList(),emptyList(),emptyList(),pack.equipment,
        Settings(timeZoneId=zone.id),emptyList(),false,false,emptyList())
    private fun course(exceptions:List<EngagementException> = emptyList(),minute:Int=18*60)=SportEngagement(
        "club","Club déclaré","swim",SportEngagement.Recurrence.RECURRENT,dayIso=7,
        startMinute=minute,minutes=60,zoneId=zone.id,untilAt=at("2027-01-01"),exceptions=exceptions)
    @Test fun aYearOfWeeklyCommitmentsIsReadOnlyFiniteAndNeverCallsTheCoach() {
        val e=course();val before=e.copy()
        val p=SportPlanner.plan(pack,input(),listOf(e),at("2026-01-01"),1096,
            disciplineProvider={error("Coach must not run")},commitmentsOnly=true)
        assertEquals(52,p.occurrences.size);assertTrue(p.proposals.isEmpty());assertEquals(before,e)
        assertTrue(p.occurrences.all {Instant.ofEpochMilli(it.startAt).atZone(zone).hour==18})
        assertTrue(p.occurrences.all {it.startAt<at("2027-01-01")})
    }
    @Test fun holidaysCancelledAndMovedOccurrencesKeepTheirDeclaredIdentity() {
        val exceptions=listOf(EngagementException("holiday",at("2026-07-05"),EngagementException.Kind.CANCELLED),
            EngagementException("move",at("2026-07-12"),EngagementException.Kind.MOVED,movedStartMinute=19*60,movedDay=at("2026-07-13")))
        val p=SportPlanner.plan(pack,input(),listOf(course(exceptions)),at("2026-01-01"),365,commitmentsOnly=true)
        assertTrue(p.occurrences.single {it.startAt==at("2026-07-05",18*60)}.cancelled)
        val moved=p.occurrences.single {it.startAt==at("2026-07-12",18*60)}
        assertEquals(at("2026-07-13",19*60),moved.movedTo!!.startAt)
        assertEquals(moved.engagementId,moved.movedTo!!.engagementId)
        assertTrue(p.proposals.isEmpty())
    }
    @Test fun nonexistentAndAmbiguousCivilTimesStayUnresolved() {
        val p=SportPlanner.plan(pack,input(),listOf(course(minute=150)),at("2026-01-01"),365,commitmentsOnly=true)
        val missing=setOf(LocalDate.parse("2026-03-29"),LocalDate.parse("2026-10-25"))
        assertEquals(missing,p.unresolved.map {it.localDate}.toSet())
        assertTrue(p.occurrences.none {Instant.ofEpochMilli(it.startAt).atZone(zone).toLocalDate() in missing})
    }
    @Test fun aMoveFromBeforeTheWindowIsStillKnownAndBoundIsEnforced() {
        val e=course(listOf(EngagementException("in",at("2026-07-12"),EngagementException.Kind.MOVED,
            movedStartMinute=19*60,movedDay=at("2026-07-20"))))
        val p=SportPlanner.plan(pack,input(),listOf(e),at("2026-07-20"),31,commitmentsOnly=true)
        assertEquals(1,p.occurrences.count {it.movedTo?.startAt==at("2026-07-20",19*60)})
        try {SportPlanner.plan(pack,input(),listOf(e),at("2026-01-01"),1097,commitmentsOnly=true);fail("unbounded")} catch(expected:IllegalArgumentException) {}
    }
}
