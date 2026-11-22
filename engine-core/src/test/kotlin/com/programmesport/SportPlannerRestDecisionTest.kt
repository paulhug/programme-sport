package com.programmesport

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class SportPlannerRestDecisionTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private fun input(at: Long=now, decisions: List<Decision> = listOf(DayRestDecision.rest("rest",at))) = Input(
        emptyList(),listOf(Goal("run","Course","run","run_5k_seconds",null,"s",1.0,
            at+60*86_400_000L,GoalStatus.ACTIVE,at,at)),emptyList(),pack.equipment.map { it.copy(confirmed=true) },
        Settings(easyPace=390,coachMaxMinutes=45,windows=listOf("06:00","23:00"),timeZoneId=zone.id),
        decisions=decisions,declined=true)
    private fun date(at: Long)=Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    @Test fun restTodayDoesNotCancelProposalsForTheFollowingCivilDays() {
        val result=SportPlanner.plan(pack,input(),emptyList(),now,3)
        assertTrue(result.discarded.toString(),result.proposals.isNotEmpty())
        assertTrue(result.proposals.all { date(it.slot.startAt)>date(now) })
        assertEquals(date(now).plusDays(1),date(result.proposals.first().slot.startAt))
        assertTrue(result.refusals.any { it.facts.declaredRest==true && it.facts.slotDay==date(now) && it.terminal==false })
    }

    @Test fun anExplicitRestOnAnotherDateIsNotErasedByClearingTodaysFlag() {
        val tomorrow=CivilInstant.startOfDay(date(now).plusDays(1),zone)
        val decisions=listOf(DayRestDecision.rest("today",now),DayRestDecision.rest("tomorrow",tomorrow+1000))
        val result=SportPlanner.plan(pack,input(decisions=decisions),emptyList(),now,3)
        assertTrue(result.discarded.toString(),result.proposals.isNotEmpty())
        assertEquals(date(now).plusDays(2),date(result.proposals.first().slot.startAt))
        assertTrue(result.refusals.any { it.facts.declaredRest==true && it.facts.slotDay==date(now).plusDays(1) })
    }

    @Test fun restoringProposalsForThatDateUsesTheExistingResumeMarker() {
        val tomorrow=CivilInstant.startOfDay(date(now).plusDays(1),zone)
        val decisions=listOf(DayRestDecision.rest("today",now),DayRestDecision.rest("tomorrow",tomorrow+1000),
            Decision("resume",tomorrow+2000,null,listOf(DayRestDecision.RESUME_REASON)))
        val result=SportPlanner.plan(pack,input(decisions=decisions),emptyList(),now,3)
        assertTrue(result.proposals.isNotEmpty())
        assertEquals(date(now).plusDays(1),date(result.proposals.first().slot.startAt))
    }

    @Test fun restNeverSilentlyCancelsAClubAndAnEntireRestHorizonIsExplained() {
        val club=SportEngagement("club","Club","swim",SportEngagement.Recurrence.RECURRENT,
            dayIso=date(now).dayOfWeek.value,startMinute=18*60,minutes=60,zoneId=zone.id)
        val result=SportPlanner.plan(pack,input(),listOf(club),now,1)
        assertTrue(result.proposals.isEmpty())
        assertTrue(result.occurrences.any { it.engagementId=="club" && !it.cancelled })
        assertTrue(result.refusals.any { it.facts.declaredRest==true && it.terminal==true })
        assertTrue(result.discarded.any { it.contains("repos choisi") })
    }

    @Test fun theNextCivilDayAfterClockChangeDoesNotWaitTwentyFourHours() {
        val late=Instant.parse("2026-10-25T22:50:00Z").toEpochMilli()
        val source=input(at=late,decisions=listOf(DayRestDecision.rest("late",late-10*60_000)))
        val result=SportPlanner.plan(pack,source,emptyList(),late,2)
        assertTrue(result.discarded.toString(),result.proposals.isNotEmpty())
        assertEquals(date(late).plusDays(1),date(result.proposals.first().slot.startAt))
        assertTrue(result.proposals.first().slot.startAt-late<24*3_600_000)
    }
}
