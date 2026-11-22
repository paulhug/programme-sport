package com.programmesport

import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class PlannedSessionFollowUpTest {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private val zone=ZoneId.of("Europe/Paris")
    private val day=86_400_000L
    private val settings=Settings(easyPace=390,timeZoneId=zone.id,coachMaxMinutes=45,
        weeklyMinutes=(1..7).associateWith {120},windows=listOf("10:00","22:00"))
    private val goal=Goal("run","Courir","run","run_5k_seconds",1500.0,"s",1.0,null,GoalStatus.ACTIVE,now-1000,now-1000)
    private fun input(s:Settings=settings)=Input(emptyList(),listOf(goal),emptyList(),pack.equipment.map {it.copy(confirmed=true)},s)
    private fun planner(i:Input=input(),plans:List<Activity> = emptyList(),at:Long=now)=SportPlanner.plan(pack,i,emptyList(),at,7,
        WeeklyBudgets.availability(i.settings),plannedActivities=plans)
    private fun adopted(p:SportPlanner.ProposedSession,id:String="planned",at:Long=p.slot.startAt):Activity {
        val plan=p.proposal.plan!!.plan
        return Activity(id,plan.sport,at,zone.id,duration=p.proposal.plan!!.estimatedMinutes*60L,
            sources=listOf(Source(Origin.MANUAL,plan.name,at=now,recordId="planner:${plan.id}")),targets=plan.steps,state=ActivityState.PLANNED)
    }
    private fun facts(plans:List<Activity>,i:Input=input())=UserTrajectoryFacts(i,plannedActivities=plans)
    private fun reading(plans:List<Activity>,i:Input=input(),at:Long=now)=PlannedSessionFollowUp.read(pack,facts(plans,i),at)

    @Test fun anAlreadyAdoptedUpcomingRecipeIsNotAutomaticallyPlannedAgain() {
        val p=planner().proposals.first()
        val upcoming=adopted(p,at=p.slot.startAt+day)
        val plan=planner(plans=listOf(upcoming))
        assertTrue("Une même proposition moteur déjà adoptée ne doit pas être doublée : ${plan.proposals}",plan.proposals.isEmpty())
        assertTrue(plan.discarded.any {it.contains("déjà prévue")})
        val olderReview=upcoming.copy(sources=upcoming.sources.map {it.copy(recordId=it.recordId!!.replace(now.toString(),(now-day).toString()))})
        assertTrue(planner(plans=listOf(olderReview)).proposals.isEmpty())
    }
    @Test fun yesterdayWithoutAResultProducesOneFreshNormalProposalAndNoCatchUpDebt() {
        val original=planner().proposals.first();val yesterday=adopted(original,at=now-day)
        val twoWeeks=(1..14).map {adopted(original,"old-$it",now-it*day)}
        val one=reading(listOf(yesterday));val many=reading(twoWeeks)
        assertEquals(1,one.intentions.size);assertEquals(14,many.intentions.size)
        assertNotNull(one.next);assertEquals(one.next,many.next)
        assertEquals(planner().proposals.first(),one.next)
        assertEquals(original.proposal.plan!!.plan.steps,one.next!!.proposal.plan!!.plan.steps)
        assertTrue(one.requiresPlacementReview)
        assertEquals(ActivityState.PLANNED,yesterday.state);assertTrue(yesterday.sets.isEmpty())
        assertTrue(one.reasonsFr.any {it.contains("pas une preuve d’inactivité")})
    }
    @Test fun cancelledPartialStartedAndSameIdentityRealizedFactsAreNeverMissedIntentions() {
        val p=adopted(planner().proposals.first(),at=now-day)
        for(state in listOf(ActivityState.CANCELLED,ActivityState.PARTIAL,ActivityState.COMPLETED,ActivityState.STARTED,ActivityState.ABANDONED))
            assertTrue(reading(listOf(p.copy(state=state))).intentions.isEmpty())
        val actual=p.copy(state=ActivityState.COMPLETED,sets=emptyList(),duration=1200,distanceM=3000.0,rpe=4.0)
        assertTrue(reading(listOf(p),input().copy(activities=listOf(actual))).intentions.isEmpty())
        assertTrue(reading(listOf(p),input().copy(activities=listOf(p.copy(state=ActivityState.CANCELLED)))).intentions.isEmpty())
        val future=p.copy(at=now+day)
        val current=planner(input().copy(activities=listOf(actual)),listOf(future))
        assertEquals(planner(input().copy(activities=listOf(actual))),current)
    }
    @Test fun aFutureReplanningBlocksASecondCatchUpAndLowBudgetNeverExpandsTheDose() {
        val p=planner().proposals.first();val old=adopted(p,"old",now-day);val future=adopted(p,"next",now+day)
        val r=reading(listOf(old,future))
        assertNull(r.next);assertEquals(listOf("next"),r.alreadyPlanned.map {it.id})
        val low=input(settings.copy(weeklyMinutes=(1..7).associateWith {10}))
        assertNull(reading(listOf(old),low).next)
        assertTrue(reading(listOf(old),low).reasonsFr.size>2)
    }
    @Test fun painAndLiveSessionsRemainBlockingAndUncertainSourcesAreNotChosen() {
        val p=adopted(planner().proposals.first(),at=now-day)
        val pain=Pain("pain","lower","both",4,now,"test",setOf("zone"),redFlag=true)
        assertNull(reading(listOf(p),input().copy(pain=listOf(pain))).next)
        assertNull(reading(listOf(p),input().copy(live=true)).next)
        assertNull(reading(listOf(p,p.copy(duration=p.duration!!+60))).next)
    }
    @Test fun expiredIntentionUsesItsOwnCivilZoneAndRealDaylightSavingBoundaries() {
        val p=adopted(planner().proposals.first(),at=Instant.parse("2027-10-30T21:30:00Z").toEpochMilli()).copy(duration=null,targets=emptyList())
        val justBefore=Instant.parse("2027-10-30T21:59:00Z").toEpochMilli()
        val justAfter=Instant.parse("2027-10-30T22:01:00Z").toEpochMilli()
        assertTrue(reading(listOf(p),at=justBefore).intentions.isEmpty())
        assertEquals(LocalDate.of(2027,10,30),reading(listOf(p),at=justAfter).intentions.single().civilDate)
        val midnight=LocalDate.of(2027,10,31).atStartOfDay(zone).toInstant().toEpochMilli()
        val nextMidnight=LocalDate.of(2027,11,1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(25*3_600_000L,nextMidnight-midnight)
        val q=p.copy(at=midnight+3600000)
        assertTrue(reading(listOf(q),at=nextMidnight-1).intentions.isEmpty())
        assertEquals(1,reading(listOf(q),at=nextMidnight).intentions.size)
    }
    @Test fun canonicalSourcesRemainExactAndPartialWorkStillContributesToSafety() {
        val p=adopted(planner().proposals.first(),at=now-day)
        fun e(kind:String,id:String,payload:String)=Entry("head-$id",id,kind,now,now,zone.id,payload)
        val snapshot=SportJournalSnapshot.fromCurrent(pack,listOf(e("goal",goal.id,Codec.json.encodeToString(goal)),
            e("settings","preferences",Codec.json.encodeToString(settings)),e("activity",p.id,Codec.json.encodeToString(p))))
        val r=PlannedSessionFollowUp.read(pack,snapshot,now)
        assertEquals("head-planned",r.intentions.single().source.revision)
        assertEquals(snapshot.revision,r.journalRevisions)
        assertTrue(snapshot.input.activities.isEmpty())
        assertEquals(p,snapshot.plannedActivities.single())
        val partial=Activity("partial","run",now-3600000,zone.id,duration=3600,distanceM=10000.0,rpe=9.0,
            sources=emptyList(),state=ActivityState.PARTIAL)
        val state=Engine(pack,java.time.Clock.fixed(Instant.ofEpochMilli(now),zone)).replay(input().copy(activities=listOf(partial)))
        assertTrue(state.values.any {it.fatigue>0})
        val f=input().copy(activities=listOf(partial))
        val next=reading(listOf(p),f).next
        assertEquals(planner(f).proposals.firstOrNull(),next)
        assertFalse(ActivityFacts.isCompleted(partial));assertEquals(1,f.activities.size)
    }
    @Test fun relocatingAPlannedHardSessionCannotDropTheFatigueOfAnActualPartial() {
        val base=pack.templates.first {it.id=="foundation"}
        val walk=Step("hard-walk","walk",Block.MAIN,1,seconds=600,rest=0,hard=true,
            instruction="Marche soutenue déclarée.",purpose="Prescription existante à relire.")
        val plan=base.copy(id="hard-walk-plan",steps=base.steps.filter {it.block==Block.WARMUP}+walk+
            base.steps.filter {it.block==Block.COOLDOWN})
        val scheduled=Activity("to-move",plan.sport,now-day,zone.id,duration=Coach.estimateMinutes(plan)*60L,
            sources=listOf(Source(Origin.MANUAL,plan.name,at=now,recordId="planner:${plan.id}")),
            targets=plan.steps,state=ActivityState.PLANNED)
        val partial=Activity("partial-fatigue","run",now-3600000,zone.id,duration=3600,distanceM=10000.0,rpe=10.0,
            sources=emptyList(),state=ActivityState.PARTIAL)
        fun snapshot(actual:List<Activity>):SportJournalSnapshot {
            fun e(kind:String,id:String,payload:String)=Entry("$kind-$id",id,kind,now,now,zone.id,payload)
            return SportJournalSnapshot.fromCurrent(pack,listOf(e("settings","preferences",Codec.json.encodeToString(settings)))+
                pack.equipment.map {e("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}+
                (listOf(scheduled,Activity("reference","strength",now-7*day,zone.id,sources=emptyList(),
                    sets=listOf(SetResult("reference-walk",walk.id,"walk",Block.MAIN,1,now-7*day,
                        Load(LoadKind.BODYWEIGHT),seconds=600,rir=4,techniqueOk=true))))+actual).map {e("activity",it.id,Codec.json.encodeToString(it))})
        }
        val target=Instant.ofEpochMilli(now).atZone(zone).withHour(14).withMinute(0).toInstant().toEpochMilli()
        assertEquals(target,PlannedActivityRelocation.prepare(pack,snapshot(emptyList()),scheduled.id,target,zone,now).after.at)
        try {
            PlannedActivityRelocation.prepare(pack,snapshot(listOf(partial)),scheduled.id,target,zone,now)
            fail("La fatigue réellement observée du partiel doit bloquer le travail difficile rapproché")
        } catch(e:IllegalArgumentException) {assertTrue(e.message.orEmpty(),e.message.orEmpty().contains("fatigue"))}
        assertFalse(ActivityFacts.isCompleted(partial))
    }

}
