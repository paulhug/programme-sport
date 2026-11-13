package com.programmesport

import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Canonical calendar reservations constrain placement without becoming realized training. */
class PlannedActivityReservationsTest {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private val settings=Settings(easyPace=390,timeZoneId="UTC",coachMaxMinutes=45,
        weeklyMinutes=(1..7).associateWith { 180 },windows=listOf("10:00","23:00"))
    private val goal=Goal("run-goal","Course","run","run_5k_seconds",1500.0,"s",1.0,now+90*86_400_000L,
        GoalStatus.ACTIVE,now-1000,now-1000)
    private fun planned(at:Long=now+2*3600000,duration:Long?=3600,id:String="planned")=
        Activity(id,"run",at,"UTC",duration=duration,sources=listOf(Source(Origin.MANUAL,"Séance prévue",at=now)),state=ActivityState.PLANNED)
    private fun input(s:Settings=settings)=Input(emptyList(),listOf(goal),emptyList(),pack.equipment.map { it.copy(confirmed=true) },s)
    private fun overview(i:Input,reservations:List<Activity>,at:Long=now,horizon:Int=2)=
        SportDirector.overview(pack,i,emptyList(),at,horizonDays=horizon,plannedActivities=reservations)
    private fun noOverlap(proposal:SportPlanner.ProposedSession,reservation:Activity):Boolean {
        val begin=proposal.slot.startAt
        val end=begin+proposal.proposal.plan!!.estimatedMinutes*60_000L
        return end<=reservation.at || begin>=reservation.at+reservation.duration!!*1000L
    }

    @Test fun canonicalHeadsReachTheFacadeAndWeekAdoptionWithoutEnteringFatigueOrRecordedHistory() {
        val reservation=planned()
        fun entry(kind:String,id:String,payload:String)=Entry("revision-$kind-$id",id,kind,now-1000,now,"UTC",payload)
        val entries=listOf(entry("settings","preferences",Codec.json.encodeToString(settings)),
            entry("goal",goal.id,Codec.json.encodeToString(goal)),entry("activity",reservation.id,Codec.json.encodeToString(reservation)))+
            pack.equipment.map { entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true))) }
        val snapshot=SportJournalSnapshot.fromCurrent(pack,entries)
        assertTrue(snapshot.input.activities.isEmpty())
        assertEquals(listOf(reservation),snapshot.plannedActivities)
        val facade=snapshot.overview(pack,now,horizonDays=2)
        assertNotNull(facade.planning)
        assertTrue(facade.planning!!.proposals.isNotEmpty())
        assertTrue(facade.planning!!.proposals.all { noOverlap(it,reservation) })
        val world=AssistantWorld(pack,snapshot.input,listOf(goal),activities=listOf(reservation),settings=settings,
            now=now,zone=ZoneOffset.UTC,journalRevisions=snapshot.revision)
        val adoption=WeekActions.prepare(world)
        assertTrue(adoption.activities.isNotEmpty())
        assertTrue(adoption.activities.all { it.state==ActivityState.PLANNED && it.sets.isEmpty() &&
            (it.at+it.duration!!*1000L<=reservation.at || it.at>=reservation.at+reservation.duration!!*1000L) })
        assertEquals(snapshot.revision,adoption.journalRevisions)
        val baseline=SportDirector.overview(pack,snapshot.input,snapshot.tests,now)
        assertEquals(baseline.trajectory,facade.trajectory)
        assertTrue(snapshot.input.activities.isEmpty())
        assertEquals(reservation,snapshot.plannedActivities.single())
    }

    @Test fun reservedBudgetIsSubtractedOnceAndAFullDayMovesOnlyTheNewProposalToAnotherDate() {
        val i=input(settings.copy(weeklyMinutes=(1..7).associateWith { 60 }))
        val full=planned(duration=3600)
        val todayOnly=overview(i,listOf(full,full),horizon=1).planning!!
        assertTrue(todayOnly.proposals.isEmpty())
        assertTrue(todayOnly.discarded.any { it.contains("0 min") })
        val next=overview(i,listOf(full,full)).planning!!
        assertTrue(next.proposals.isNotEmpty())
        assertTrue(next.proposals.all { Instant.ofEpochMilli(it.slot.startAt).atZone(ZoneOffset.UTC).toLocalDate()==LocalDate.of(2026,11,14) })
        assertEquals(60,next.proposals.first().declaredDayBudgetMinutes)
        val partial=planned(duration=1800)
        val available=overview(input(),listOf(partial,partial)).planning!!.proposals.first()
        assertTrue(available.reason,available.reason.contains("30 min déjà réservées"))
        assertEquals(180,available.declaredDayBudgetMinutes)
        assertTrue(noOverlap(available,partial))
    }

    @Test fun unknownDurationNeverInventsAnEndAndAnExpiredIntentionNeverCreatesCatchUpDebt() {
        val unknown=planned(duration=null)
        val uncertain=overview(input(),listOf(unknown)).planning!!
        assertTrue(uncertain.discarded.any { it.contains("durée inconnue") })
        assertTrue(uncertain.proposals.all { Instant.ofEpochMilli(it.slot.startAt).atZone(ZoneOffset.UTC).toLocalDate()>LocalDate.of(2026,11,13) })
        val expired=planned(at=now-3*3600000,duration=3600)
        val noReservation=SportPlanner.plan(pack,input(),emptyList(),now,2,WeeklyBudgets.availability(settings))
        val old=SportPlanner.plan(pack,input(),emptyList(),now,2,WeeklyBudgets.availability(settings),plannedActivities=listOf(expired))
        assertEquals(noReservation,old)
        val proposed=planned().copy(state=ActivityState.PROPOSED)
        assertEquals(noReservation,SportPlanner.plan(pack,input(),emptyList(),now,2,
            WeeklyBudgets.availability(settings),plannedActivities=listOf(proposed)))
    }

    @Test fun fallBackClockChangeDebitsRealElapsedMinutesAcrossTheCivilDay() {
        val zone=ZoneId.of("Europe/Paris")
        val at=Instant.parse("2026-10-24T22:00:00Z").toEpochMilli()
        val reservation=planned(at=at+30*60_000L,duration=180*60L).copy(zone=zone.id)
        val s=settings.copy(timeZoneId=zone.id,windows=listOf("00:00","23:59"),weeklyMinutes=(1..7).associateWith { 180 })
        val result=overview(input(s),listOf(reservation),at=at).planning!!
        assertTrue(result.proposals.isNotEmpty())
        assertTrue(result.proposals.all { Instant.ofEpochMilli(it.slot.startAt).atZone(zone).toLocalDate()==LocalDate.of(2026,10,26) })
        assertEquals(180,result.proposals.first().declaredDayBudgetMinutes)
    }
    @Test fun assistantWeekReadingAndSimulationUseTheSameCanonicalReservationsAsTheCalendar() {
        val full=planned(duration=3600)
        val i=input(settings.copy(weeklyMinutes=(1..7).associateWith { 60 }))
        val club=SportEngagement("club","Club", "swim",SportEngagement.Recurrence.ONE_OFF,
            dayAt=now,startMinute=21*60,minutes=30,zoneId="UTC")
        val world=AssistantWorld(pack,i,listOf(goal),activities=listOf(full),settings=i.settings,now=now,
            zone=ZoneOffset.UTC,engagements=listOf(club),journalRevisions=listOf("current-journal"))
        val text="Mon planning ?"
        val reading=requireNotNull(AssistantJournalReads.read(text,world,AssistantIntake.parse(text,now,ZoneOffset.UTC)))
        val week=reading.facts.single { it.startsWith("Planning des 7 prochains jours") }
        assertTrue(week,week.contains("samedi 14/11 10:00"))
        assertFalse(week,Regex("vendredi 13/11[^;]*\\(proposée\\)").containsMatchIn(week))
        assertTrue(reading.facts.any { it.contains("0 séance") })
        val facts=UserTrajectoryFacts(i,engagements=listOf(club),plannedActivities=listOf(full))
        val request=SimulationRequest(facts,listOf(UnchangedHypothesis()),now,2)
        val report=TrajectorySimulator.simulate(pack,request)
        val card=TrajectoryAdoption.card(request,report,"inchangee")
        assertTrue(TrajectoryAdoption.verify(card,facts,now,2).matches)
        for(changed in listOf(full.copy(at=full.at+86_400_000L),full.copy(duration=7200),
                full.copy(targets=pack.templates.first { it.id=="foundation" }.steps))) {
            val fresh=facts.copy(plannedActivities=listOf(changed))
            val verification=TrajectoryAdoption.verify(card,fresh,now,2)
            assertFalse(verification.matches)
            assertTrue(FactSource.ACTIVITIES in verification.relevantChanges)
        }
        val proposals=requireNotNull(report.baseline.planning).proposals
        assertTrue(proposals.isNotEmpty())
        assertTrue(proposals.all { noOverlap(it,full) })
        assertTrue(proposals.all { Instant.ofEpochMilli(it.slot.startAt).atZone(ZoneOffset.UTC).toLocalDate()==LocalDate.of(2026,11,14) })
        assertEquals(facts.plannedActivities,listOf(full))
        assertTrue(facts.input.activities.isEmpty())
    }

}
