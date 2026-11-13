package com.programmesport

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class PlannedActivityRelocationTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private val target=Instant.parse("2026-11-15T17:00:00Z").toEpochMilli()
    private val plan=pack.templates.first { it.id=="foundation" }
    private val minutes=Coach.estimateMinutes(plan)
    private val settings=Settings(easyPace=390,coachMaxMinutes=180,windows=listOf("06:00","23:00"),
        timeZoneId=zone.id,weeklyMinutes=(1..7).associateWith { 180 })
    private fun activity(id: String="planned", at: Long=target-86_400_000L) = Activity(id,plan.sport,at,zone.id,
        duration=minutes*60L,sources=listOf(Source(Origin.MANUAL,plan.name,at=now,recordId="planner:${plan.id}")),
        targets=plan.steps,state=ActivityState.PLANNED,planned=plan.steps.groupBy { it.exercise }.mapValues { (_,v) -> v.sumOf { it.sets } })
    private fun entry(kind: String,id: String,payload: String,at: Long=now,revision: String="first") =
        Entry("$kind-$id-$revision",id,kind,at,now,zone.id,payload)
    private fun snapshot(a: Activity=activity(),others: List<Activity> = emptyList(),s: Settings=settings,
        engagements: List<SportEngagement> = emptyList(),extra: List<Entry> = emptyList(),revision: String="first") =
        SportJournalSnapshot.fromCurrent(pack,listOf(entry("settings","preferences",Codec.json.encodeToString(s),revision=revision))+
            pack.equipment.map { entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true))) }+
            (listOf(a)+others).map { entry("activity",it.id,Codec.json.encodeToString(it),it.at) }+
            engagements.map { entry("sport_engagement",it.id,Codec.json.encodeToString(it)) }+extra)
    private fun prepare(s: SportJournalSnapshot=snapshot(),at: Long=target,z: ZoneId=zone,n: Long=now) =
        PlannedActivityRelocation.prepare(pack,s,"planned",at,z,n)
    private fun rejected(block: () -> Unit): String {
        try { block(); fail("Le déplacement doit être refusé") } catch(e: IllegalArgumentException) { return e.message.orEmpty() }
        return ""
    }

    @Test fun movingAnAdoptedSessionChangesOnlyItsDateAndZoneAndProducesNoRealizedActivity() {
        val snapshot=snapshot()
        val move=prepare(snapshot)
        assertEquals(activity(),move.before)
        assertEquals(move.before.copy(at=target,zone=zone.id),move.after)
        assertEquals(move.before.sources,move.after.sources)
        assertEquals(move.before.targets,move.after.targets)
        assertTrue(move.after.sets.isEmpty())
        assertEquals(ActivityState.PLANNED,move.after.state)
        assertTrue(snapshot.input.activities.isEmpty())
        assertEquals(snapshot.revision,move.journalRevisions)
        assertEquals(move.after,PlannedActivityRelocation.validate(pack,snapshot,move,now+1000).after)
    }

    @Test fun changesToTheJournalOrTimeRequireANewReview() {
        val move=prepare()
        assertTrue(rejected { PlannedActivityRelocation.validate(pack,snapshot(revision="second"),move,now) }.contains("journal a changé"))
        assertTrue(rejected { PlannedActivityRelocation.validate(pack,snapshot(),move,target+1) }.contains("passé"))
        rejected { prepare(at=now-1) }
        rejected { prepare(at=activity().at) }
        for(state in listOf(ActivityState.COMPLETED,ActivityState.CANCELLED))
            rejected { prepare(snapshot(activity().copy(state=state))) }
    }

    @Test fun windowsPerSessionBudgetDailyBudgetAndOtherAdoptedActivitiesAreAllEnforced() {
        rejected { prepare(s=snapshot(s=settings.copy(windows=listOf("19:00","23:00")))) }
        rejected { prepare(s=snapshot(s=settings.copy(coachMaxMinutes=minutes-1))) }
        val overlap=activity("other",target+60_000)
        rejected { prepare(s=snapshot(others=listOf(overlap))) }
        val earlier=activity("other",target-6*3_600_000L)
        val budget=settings.copy(weeklyMinutes=mapOf(7 to maxOf(10,minutes+1)))
        rejected { prepare(s=snapshot(others=listOf(earlier),s=budget)) }
        val adjacent=activity("other",target+minutes*60_000L)
        assertEquals(target,prepare(s=snapshot(others=listOf(adjacent))).after.at)
    }

    @Test fun commitmentsUseTheirOwnTimeZoneAndCancellationActuallyFreesTheSlot() {
        val date=Instant.ofEpochMilli(target).atZone(ZoneId.of("UTC")).toLocalDate()
        val club=SportEngagement("club","Club","swim",SportEngagement.Recurrence.RECURRENT,
            dayIso=date.dayOfWeek.value,startMinute=17*60,minutes=60,zoneId="UTC")
        assertTrue(rejected { prepare(s=snapshot(engagements=listOf(club))) }.contains("engagement"))
        val cancelled=club.copy(exceptions=listOf(EngagementException("cancel",CivilInstant.startOfDay(date,ZoneId.of("UTC")),
            EngagementException.Kind.CANCELLED)))
        assertEquals(target,prepare(s=snapshot(engagements=listOf(cancelled))).after.at)
    }

    @Test fun movedCommitmentsAndUncertainDaylightSavingOccurrencesRemainOccupied() {
        val date=Instant.ofEpochMilli(target).atZone(zone).toLocalDate()
        val moved=SportEngagement("club","Club","swim",SportEngagement.Recurrence.RECURRENT,
            dayIso=date.minusDays(7).dayOfWeek.value,startMinute=10*60,minutes=60,zoneId=zone.id,
            exceptions=listOf(EngagementException("move",CivilInstant.startOfDay(date.minusDays(7),zone),
                EngagementException.Kind.MOVED,movedStartMinute=18*60,movedDay=CivilInstant.startOfDay(date,zone))))
        rejected { prepare(s=snapshot(engagements=listOf(moved))) }
        val dstNow=Instant.parse("2027-10-30T08:00:00Z").toEpochMilli()
        val dstTarget=Instant.parse("2027-10-31T00:45:00Z").toEpochMilli()
        val dstClub=SportEngagement("dst","Club","swim",SportEngagement.Recurrence.RECURRENT,
            dayIso=7,startMinute=2*60+30,minutes=60,zoneId=zone.id)
        assertTrue(rejected { prepare(snapshot(engagements=listOf(dstClub),s=settings.copy(windows=listOf("00:00","06:00"))),
            dstTarget,n=dstNow) }.contains("ambigu"))
    }

    @Test fun currentPainAndAnActiveSessionCannotBeBypassedByMovingThePlan() {
        val pain=Pain("pain","lower","both",4,now,"test",setOf("zone"),redFlag=true)
        rejected { prepare(snapshot(extra=listOf(entry("pain",pain.id,Codec.json.encodeToString(pain))))) }
        val live=SessionReducer.start("live",plan,now)
        rejected { prepare(snapshot(extra=listOf(entry("session",live.id,Codec.json.encodeToString(live))))) }
    }

    @Test fun aNonOverlappingCommitmentStillConsumesTheDeclaredDailyBudget() {
        val date=Instant.ofEpochMilli(target).atZone(zone).toLocalDate()
        val club=SportEngagement("club","Club","swim",SportEngagement.Recurrence.RECURRENT,
            dayIso=date.dayOfWeek.value,startMinute=10*60,minutes=60,zoneId=zone.id)
        val budget=settings.copy(weeklyMinutes=mapOf(date.dayOfWeek.value to maxOf(60,minutes)))
        assertTrue(rejected { prepare(snapshot(s=budget,engagements=listOf(club))) }.contains("engagements compris"))
    }

    @Test fun futureHardSessionsKeepTheirSpacingWithoutBecomingCompletedEvidence() {
        val main=plan.steps.first { it.block==Block.MAIN }
        fun hard(a: Activity)=a.copy(targets=a.targets.map { if(it.id==main.id) it.copy(hard=true) else it })
        val original=hard(activity())
        val other=hard(activity("other",target-24*3_600_000L))
        val at=now-14*86_400_000L
        val reference=Activity("reference",plan.sport,at,zone.id,sources=listOf(Source(Origin.MANUAL,"fixture",at=at)),
            sets=listOf(SetResult("set",main.id,main.exercise,main.block,1,at,main.load,reps=main.reps,
                seconds=main.seconds,distanceM=main.distanceM,rir=4,techniqueOk=true)))
        val snapshot=snapshot(a=original,others=listOf(other,reference))
        assertTrue(rejected { prepare(snapshot) }.contains("deux travaux difficiles"))
        assertEquals(listOf("reference"),snapshot.input.activities.map { it.id })
    }

    @Test fun restAppliesToItsCivilDateRatherThanCancellingEveryFutureRelocation() {
        val todayRest=DayRestDecision.rest("rest",now)
        val todayHead=entry("decision",todayRest.id,Codec.json.encodeToString(todayRest))
        assertEquals(target,prepare(snapshot(extra=listOf(todayHead))).after.at)
        val day=CivilInstant.startOfDay(Instant.ofEpochMilli(target).atZone(zone).toLocalDate(),zone)
        val rest=DayRestDecision.rest("future-rest",day+1000)
        val head=entry("decision",rest.id,Codec.json.encodeToString(rest),rest.at)
        assertTrue(rejected { prepare(snapshot(extra=listOf(head))) }.contains("repos"))
    }

    @Test fun movingTheActivityCannotSilentlyDetachItsConfirmedCourseOccurrence() {
        val day=CivilInstant.startOfDay(Instant.ofEpochMilli(activity().at).atZone(zone).toLocalDate(),zone)
        val linked=activity().copy(course=ActivityCourseRef("club",day))
        assertTrue(rejected { prepare(snapshot(a=linked)) }.contains("déplace l'engagement"))
        assertEquals(ActivityCourseRef("club",day),linked.course)
    }
}
