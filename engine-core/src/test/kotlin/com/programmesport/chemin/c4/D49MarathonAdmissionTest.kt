package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class D49MarathonAdmissionTest {
    private val pack=ContentPack.load()
    private val now=1_800_000_000_000L // Friday 2027-01-15 UTC
    private val day=86_400_000L
    private val zone=ZoneId.of("UTC")
    private val today=Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    private val phrase="Marathon de Paris en 3 h 15 l'an prochain"
    private fun run(id:String,ago:Long,seconds:Long)=Activity(id,"run",now-ago*day,"UTC",duration=seconds,
        distanceM=6000.0,rpe=4.0,sources=listOf(Source(Origin.MANUAL,"SYNTHETIC",at=now-ago*day)))
    private fun facts(runs:List<Activity>):PathFacts=PathFacts(pack,SelfJournal(Input(runs,emptyList(),emptyList(),
        pack.equipment.map {it.copy(confirmed=true)},Settings(easyPace=390,timeZoneId="UTC",
            weeklyMinutes=(1..7).associateWith {180},windows=listOf("00:00","23:59")))),now,"SYNTHETIC-d49-guards",true)
    private fun project(f:PathFacts)=CheminProjector.project(AmbitionUnderstanding.understand(phrase),f)
    private fun offer(f:PathFacts):MethodOffer {
        val r=CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)),pack)
            .single {it.selection.capacityId=="energy.aerobic_base"}
        return PathMethods.evaluate(listOf(r),f).single()
    }
    private fun easy(f:PathFacts)=offer(f).plans.single {it.id.startsWith("custom-running-easy-")}
    @Test fun actualCanonicalThreeRunsKeepEnduranceAndEveryProposedWeekWithinItsRealBudget() {
        val f=facts(listOf(run("r3",3,2700),run("r7",7,2700),run("r11",11,2700)))
        val p=project(f)
        assertTrue(p.sessions.any {it.plan.id.startsWith("custom-running-easy-")})
        assertEquals(emptyList<String>(),PathPrescriptionCritic.violations(p,f))
        val accepted=mutableListOf<Pair<LocalDate,Plan>>()
        p.sessions.forEach {c->val date=LocalDate.parse(c.envelope!!.civilDay)
            assertEquals(emptyList<String>(),D49MarathonAdmission.blockers(c.plan,f,date,accepted))
            accepted+=date to c.plan }
        assertEquals(CapacityNature.UNKNOWN,p.capacities.states.single {it.selection.capacityId=="energy.aerobic_base"}.nature)
    }
    @Test fun fortyFiveMinutesCannotBeAddedToAnAlreadyFullFortyFiveMinuteWeek() {
        val f=facts(listOf(run("previous",7,2700),run("current",1,2700)))
        assertTrue(D49MarathonAdmission.blockers(easy(f),f,today).any {it.contains("+10 %")})
        val p=project(f)
        assertTrue(p.sessions.filter {it.plan.id.startsWith("custom-running-easy-")}.none {
            UltraRunning.week(CivilInstant.startOfDay(LocalDate.parse(it.envelope!!.civilDay),zone),zone)==UltraRunning.week(now,zone) })
        val candidate=p.sessions.first {it.plan.id.startsWith("custom-running-easy-")}
        val forged=p.copy(sessions=listOf(candidate.copy(envelope=candidate.envelope!!.copy(civilDay=today.toString()))))
        assertTrue(PathPrescriptionCritic.violations(forged,f).any {it.contains("+10 %")})
    }
    @Test fun actualLegacyTwoHourPlanCannotExceedFortyPercentOfTheKnownWeek() {
        val f=facts(listOf(run("previous-long",7,7200),run("previous-easy",6,2700),run("recent-easy",1,1200)))
        val original=easy(f)
        assertEquals(7200,original.steps.filter {it.exercise=="run"}.sumOf {it.seconds!!*it.sets})
        assertTrue(D49MarathonAdmission.blockers(original,f,today).any {it.contains("40 %")})
        assertTrue(project(f).sessions.none {it.plan.id.startsWith("custom-running-easy-")})
        assertTrue(project(f).sessions.any {it.plan.id.startsWith("custom-running-support-")})
    }
    @Test fun longProgressionNeverExceedsFifteenMinutesEvenWhenTotalWeeklyBudgetIsAvailable() {
        val f=facts(listOf(run("older-long",14,9000),run("previous-long",7,5400),
            run("previous-support-a",6,3600),run("previous-support-b",5,3600),run("previous-support-c",7,3600),run("current-support",2,3600)))
        // Existing legacy solver chooses the demonstrated 150 min; admission must not resize it.
        assertEquals(9000,easy(f).steps.filter {it.exercise=="run"}.sumOf {it.seconds!!*it.sets})
        assertTrue(D49MarathonAdmission.blockers(easy(f),f,today).any {it.contains("15 min")})
    }
    @Test fun unknownCanonicalPlannedOrActualVolumeNeverSuppliesAMargin() {
        val original=facts(listOf(run("previous",7,2700)))
        val plan=easy(original)
        val unknown=run("unknown",1,2700).copy(duration=null)
        val planned=run("planned",-1,2700).copy(state=ActivityState.PLANNED,duration=null)
        val unverified=planned.copy(duration=2700,reviewState=ReviewState.TO_REVIEW)
        val conflicted=planned.copy(duration=2700,conflicts=mapOf("duration" to listOf(1200.0,2700.0)))
        for(a in listOf(unknown,planned,unverified,conflicted)) {
            val f=original.copy(journal=original.journal.copy(input=original.journal.input.copy(activities=original.journal.input.activities+a)))
            assertTrue(D49MarathonAdmission.blockers(plan,f,today).any {it.contains("inconnu")})
        }
    }
    @Test fun canonicalPlacementConsumesMarginAgainAndOtherSuggestionsNeverBecomeKnownSupport() {
        val f=facts(listOf(run("previous-a",7,2700),run("previous-b",11,2700),run("current",3,2700)))
        val p=easy(f)
        assertTrue(D49MarathonAdmission.blockers(p,f,today).isEmpty())
        val planned=run("placed",-1,2700).copy(state=ActivityState.PLANNED,targets=p.steps)
        val next=f.copy(journal=f.journal.copy(input=f.journal.input.copy(activities=f.journal.input.activities+planned)))
        assertTrue(D49MarathonAdmission.blockers(p,next,today).any {it.contains("+10 %")})
        assertTrue(D49MarathonAdmission.blockers(p,f,today,listOf(today.plusDays(1) to p)).any {it.contains("+10 %")})
    }
    @Test fun criticIndependentlyRejectsAnAuthenticDoseMovedIntoAFullWeek() {
        val f=facts(listOf(run("previous",7,2700),run("current",1,2700)))
        val p=project(f)
        val candidate=p.sessions.first {it.plan.id.startsWith("custom-running-easy-")}
        val forged=p.copy(sessions=listOf(candidate.copy(envelope=candidate.envelope!!.copy(civilDay=today.toString()))))
        assertTrue(PathPrescriptionCritic.violations(forged,f).any {it.contains("+10 %")})
    }
    @Test fun earlierLongSuggestionsConsumeLongMarginButNeverSupplyHypotheticalSupport() {
        val f=facts(listOf(run("previous-long",7,5400))+
            (1..6).map {run("previous-easy-$it",7,3600)}+
            (1L..3L).map {run("current-$it",it,2700)})
        val p=easy(f)
        assertEquals(5400,p.steps.filter {it.exercise=="run"}.sumOf {it.seconds!!*it.sets})
        assertTrue(D49MarathonAdmission.blockers(p,f,today).isEmpty())
        assertTrue(D49MarathonAdmission.blockers(p,f,today,listOf(today.plusDays(1) to p)).any {it.contains("15 min")})
        val projected=project(f)
        assertEquals(1,projected.sessions.count {it.plan.id.startsWith("custom-running-easy-")})
        assertEquals(emptyList<String>(),PathPrescriptionCritic.violations(projected,f))
    }
    @Test fun duplicateIdenticalPlannedRowsNeverInflateKnownSupportingVolume() {
        val f=facts(listOf(run("previous-long",7,7200),run("previous-easy",6,2700),run("recent-easy",1,1200)))
        val planned=run("planned-support",-1,3600).copy(state=ActivityState.PLANNED)
        val withOne=f.copy(journal=f.journal.copy(input=f.journal.input.copy(activities=f.journal.input.activities+planned)))
        val withCopies=f.copy(journal=f.journal.copy(input=f.journal.input.copy(activities=f.journal.input.activities+List(4){planned})))
        assertEquals(D49MarathonAdmission.blockers(easy(f),withOne,today),D49MarathonAdmission.blockers(easy(f),withCopies,today))
    }
    @Test fun futureEnvelopeNeverPromotesTheCurrentIncompleteWeekToAReference() {
        val f=facts(listOf(run("completed",7,2700),run("current-a",1,3600),run("current-b",2,3600),run("current-c",3,3600)))
        val nextMonday=UltraRunning.week(now,zone).plusWeeks(1)
        assertTrue(D49MarathonAdmission.blockers(easy(f),f,nextMonday).any {it.contains("+10 %")})
    }

}
