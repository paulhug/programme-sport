package com.programmesport.experience.timeline

import com.programmesport.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class P6ComparisonContinuityTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-02T08:00:00Z").toEpochMilli()
    private fun facts():UserTrajectoryFacts {
        val goal=RunningGoals.timedGoal(pack,RunningGoalRequest(42000.0,null,now+120L*86400000),now,"goal")
        return UserTrajectoryFacts(Input(emptyList(),listOf(goal),emptyList(),pack.equipment,Settings(timeZoneId=zone.id,easyPace=390,
            weeklyMinutes=mapOf(1 to 60,2 to 60,3 to 60),coachMaxMinutes=60)),engagements=listOf(
            SportEngagement("club","SYNTHETIC club","swim",SportEngagement.Recurrence.RECURRENT,dayIso=1,startMinute=1080,minutes=60,zoneId=zone.id)))
    }
    @Test fun budgetAndDeadlineChangesRemainVisibleEvenWithoutABarDifference() {
        val f=facts();val report=TrajectorySimulator.simulate(pack,SimulationRequest(f,listOf(
            ReplaceWeeklyMinutesHypothesis("budget","Budget",mapOf(1 to 30,2 to 30,3 to 30)),
            ShiftDeadlineHypothesis("deadline","Échéance","goal",28)),now,400))
        val arms=SimulationFutureAdapter.read(report,f)
        val budget=FutureComparison.compare(arms.first(),arms[1]);val deadline=FutureComparison.compare(arms.first(),arms[2])
        assertTrue(budget.divergences.any {it.kind==DivergenceKind.BUDGET})
        assertTrue(deadline.divergences.any {it.kind==DivergenceKind.DEADLINE})
        assertFalse(budget.identical);assertFalse(deadline.identical)
        assertEquals(180,arms.first().declaredWeeklyMinutes);assertEquals(90,arms[1].declaredWeeklyMinutes)
        assertEquals(arms.first().dated,arms[1].dated) // budgets do not shorten declared club sessions
    }
    @Test fun movingTheSameDeclaredMinutesToOtherDaysIsNotReportedAsIdentical() {
        val f=facts();val report=TrajectorySimulator.simulate(pack,SimulationRequest(f,listOf(
            ReplaceWeeklyMinutesHypothesis("redistributed","Autres jours",mapOf(4 to 60,5 to 60,6 to 60))),now,400))
        val arms=SimulationFutureAdapter.read(report,f)
        assertEquals(arms[0].dated,arms[1].dated)
        assertEquals(arms[0].declaredWeeklyMinutes,arms[1].declaredWeeklyMinutes)
        val differences=FutureComparison.compare(arms[0],arms[1])
        assertFalse(differences.identical)
        assertTrue(differences.divergences.any {it.kind==DivergenceKind.BUDGET})
    }
    @Test fun aLongHorizonKeepsThePrefixAndUnknownBandWithoutDatingConditionalProposals() {
        val f=facts();val report=TrajectorySimulator.simulate(pack,SimulationRequest(f,listOf(UnchangedHypothesis()),now,2000))
        val arms=SimulationFutureAdapter.read(report,f)
        assertTrue(arms.all {a->a.dated.isNotEmpty() && a.unknown.isNotEmpty() && a.conditional.isNotEmpty()})
        val limit=Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1096)
        assertTrue(arms.flatMap {it.dated}.all {it.day<limit && it.nature==Nature.PLANNED})
        assertTrue(arms.flatMap {it.unknown}.any {it.from==limit})
        assertTrue(FutureComparison.compare(arms[0],arms[1]).identical)
    }
    @Test fun eachArmUsesItsOwnDeclaredDisplayZoneWithoutMovingTheEngagementInstant() {
        val at=Instant.parse("2026-11-01T23:10:00Z").toEpochMilli()
        val f=facts().copy(engagements=listOf(facts().engagements.single().copy(startMinute=30)))
        val report=TrajectorySimulator.simulate(pack,SimulationRequest(f,listOf(DeclareZoneHypothesis("ny","New York","America/New_York")),at,7))
        val arms=SimulationFutureAdapter.read(report,f)
        assertEquals("America/New_York",arms[1].zoneId)
        val base=arms[0].dated.first {it.ref==TimelineRef.PlannedRef("club")}
        val alt=arms[1].dated.first {it.at==base.at && it.ref==base.ref}
        assertEquals(base.day.minusDays(1),alt.day)
        assertEquals(base.at,alt.at)
    }
    @Test fun weeksWithoutADatedEventAreKeptInTheTimeAxisRatherThanCompressedAway() {
        val f=facts();val report=TrajectorySimulator.simulate(pack,SimulationRequest(f,listOf(TravelWeekHypothesis("away","Absent",now+7*86400000L,7)),now,31))
        val arms=SimulationFutureAdapter.read(report,f);val s=FutureComparison.compare(arms[0],arms[1])
        assertEquals(s.weeks.first().plusWeeks((s.weeks.size-1).toLong()),s.weeks.last())
        assertTrue(s.alt.weeks.none {it.start==LocalDate.parse("2026-11-09")})
        assertTrue(LocalDate.parse("2026-11-09") in s.weeks)
    }
}
