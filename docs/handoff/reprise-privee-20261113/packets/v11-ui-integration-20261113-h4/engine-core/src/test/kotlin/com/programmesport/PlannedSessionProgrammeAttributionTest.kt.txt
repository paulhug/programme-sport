package com.programmesport

import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PlannedSessionProgrammeAttributionTest {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-03-22T10:00:00Z").toEpochMilli()
    private val zone=ZoneId.of("Europe/Paris")
    private val day=86400000L
    private val settings=Settings(timeZoneId=zone.id,easyPace=null,coachMaxMinutes=45,windows=listOf("08:00","22:00"),weeklyMinutes=(1..7).associateWith{180})
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
    private val programs=listOf("parent-a","parent-b").map{GoalProgram(it,"Programme",defaultPriority=1.0,defaultDeadline=now+60*day,created=now-day,modified=now-day)}
    private fun entry(kind:String,id:String,payload:String,at:Long=now)=Entry("$kind-$id-${AssistantGateway.digest(payload.toByteArray()).take(12)}",id,kind,at,now,zone.id,payload)
    private val seedHeads by lazy {listOf(entry("settings","preferences",Codec.json.encodeToString(settings)))+pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}}
    private val goals:List<Goal> by lazy {
        val at=now-day;val facts=AmbitionAdoption.facts(pack,seedHeads,at)
        val configuration=AmbitionProtocols.configure(phrase,pack,emptyList())
        val draft=Goal("draft",phrase,null,"free",null,"",1.0,null,GoalStatus.ACTIVE,at,at,ambitionConfiguration=configuration)
        val project=CheminProjector.project(AmbitionUnderstanding.understand(phrase),facts,AmbitionProtocols.selections(draft,facts))
        val decision=HeldPathDecision("adopt","proposal",PathDecision.ADOPT,at,"review",AmbitionProtocols.packFingerprint(pack),"Six cibles relues.")
        val adopted=AmbitionAdoption.goal(project,0,at).copy(ambitionConfiguration=configuration,heldPath=HeldPathCodec.capture(project,facts.journal,pack,at,decision))
        programs.mapIndexed{index,p->adopted.copy(id="ambition-00000000-0000-4000-8000-00000000000${index+1}",programId=p.id,inheritProgramDeadline=true,inheritProgramPriority=true)}
    }
    private fun world(selected:List<Goal> = goals,activities:List<Activity> = emptyList(),at:Long=now,withdrawn:Set<String> = emptySet(),settingsOverride:Settings=settings):AssistantWorld {
        val heads=seedHeads.filterNot{it.kind=="settings"}+entry("settings","preferences",Codec.json.encodeToString(settingsOverride))+programs.map{entry("goal_program",it.id,Codec.json.encodeToString(it))}+selected.map{entry("goal",it.id,Codec.json.encodeToString(it))}+
            activities.map{entry("activity",it.id,Codec.json.encodeToString(it),it.at).copy(deleted=it.id in withdrawn)}
        val snapshot=SportJournalSnapshot.fromCurrent(pack,heads)
        val currentActivities=snapshot.entries.filter{it.kind=="activity" && !it.deleted}.map{Codec.json.decodeFromString<Activity>(it.payload)}
        return AssistantWorld(pack,snapshot.input,selected,programs,currentActivities,settings=settingsOverride,now=at,zone=zone,journalRevisions=snapshot.revision)
    }
    private fun again(world:AssistantWorld):List<Activity> = try{WeekActions.prepare(world).activities}catch(error:IllegalArgumentException){
        assertTrue(error.message.orEmpty(),error.message.orEmpty().contains("Aucune proposition datée"));emptyList()
    }
    private fun doses(a:Activity)=a.targets.map{listOf(it.exercise,it.block,it.sets,it.reps,it.seconds,it.distanceM,it.load,it.rest,it.tempo,it.rir,it.perSide,it.paceLow,it.paceHigh,it.hard)}

    @Test fun twoProgrammesWithTheSameRecipeAndInstantKeepDifferentIntentions() {
        val first=WeekActions.prepare(world(listOf(goals[0]))).activities.single()
        val second=WeekActions.prepare(world(listOf(goals[1]))).activities.single()
        assertEquals(first.at,second.at);assertEquals(doses(first),doses(second))
        assertNotEquals("Equal work is not an authority to merge two programmes",first.id,second.id)
        assertNotEquals(first.sources.single().recordId,second.sources.single().recordId)
    }
    @Test fun reviewingAnAlreadyAdoptedMultiProgrammeWeekAddsNoIdenticalCopies() {
        val adoption=WeekActions.prepare(world())
        assertEquals(2,adoption.activities.size)
        assertEquals(doses(adoption.activities[0]),doses(adoption.activities[1]))
        assertTrue("Both original programme intentions remain reserved; no extra copies",again(world(activities=adoption.activities)).isEmpty())
    }
    @Test fun ownerAndParentStayExactAfterCorrectionWithdrawalOrReparenting() {
        val adoption=WeekActions.prepare(world())
        val byGoal=adoption.activities.associateBy{PlannedSessionProvenance.read(it)!!.goalId}
        assertEquals(goals.map{it.id}.toSet(),byGoal.keys)
        goals.forEach{g->val trace=PlannedSessionProvenance.read(byGoal.getValue(g.id))!!;assertEquals(g.programId,trace.programId)}
        assertTrue(again(world(activities=adoption.activities,at=now+60000)).isEmpty())
        val a=byGoal.getValue(goals[0].id);val b=byGoal.getValue(goals[1].id)
        val corrected=a.copy(corrected=true,targets=a.targets.map{if(it.block==Block.MAIN)it.copy(sets=it.sets+1)else it})
        assertEquals(goals[0].id,PlannedSessionProvenance.read(corrected)!!.goalId)
        val revised=again(world(activities=listOf(corrected,b)))
        assertEquals(1,revised.size);assertEquals(goals[0].id,PlannedSessionProvenance.read(revised.single())!!.goalId)
        val withdrawn=world(activities=adoption.activities,withdrawn=setOf(a.id))
        assertFalse(withdrawn.activities.any{it.id==a.id})
        val removed=again(withdrawn)
        assertEquals(1,removed.size);assertEquals(goals[0].id,PlannedSessionProvenance.read(removed.single())!!.goalId)
        val reparented=goals[0].copy(programId=programs[1].id,modified=now+1)
        val moved=again(world(listOf(reparented,goals[1]),adoption.activities))
        assertEquals(1,moved.size);val movedTrace=PlannedSessionProvenance.read(moved.single())!!
        assertEquals(reparented.id,movedTrace.goalId);assertEquals(programs[1].id,movedTrace.programId)
        assertEquals(programs[0].id,PlannedSessionProvenance.read(a)!!.programId)
        goals.forEach{assertEquals(6,ProgramSheet.read(it,Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises,zone).goals.size)}
        assertTrue(world(activities=adoption.activities).input.activities.isEmpty())
        assertEquals(goals[0].heldPath,reparented.heldPath)
    }

    @Test fun eachExplicitOccurrenceHasItsOwnRecordAndOldEventsStayUnattributed() {
        val first=WeekActions.prepare(world(listOf(goals[0]))).activities.single()
        val trace=PlannedSessionProvenance.read(first)!!
        val plan=WeekActions.adoptedPlan(first).copy(id=trace.planId)
        val source=PlannedSessionProvenance.source(plan,goals[0],now,first.at+day)
        val second=first.copy(id=PlannedSessionProvenance.activityId(source.recordId!!),at=first.at+day,sources=listOf(source))
        assertNotEquals(first.id,second.id);assertNotEquals(first.sources.single().recordId,source.recordId)
        assertFalse(Deduplication.sameSource(first,second))
        val originalPayload=Codec.json.encodeToString(first)
        val pending=listOf(first,second)
        assertTrue(again(world(listOf(goals[0]),pending)).isEmpty())
        assertEquals(originalPayload,Codec.json.encodeToString(first));assertEquals(2,pending.size)
        val legacy=first.copy(id="legacy-intention",sources=listOf(Source(Origin.MANUAL,"Ancienne séance","planner:${trace.planId}",now)))
        val before=Codec.json.encodeToString(legacy)
        val old=PlannedSessionProvenance.read(legacy)!!
        assertEquals(trace.planId,old.planId);assertNull(old.goalId);assertNull(old.programId);assertFalse(old.attributed)
        assertEquals(trace.planId,PlannedSessionFollowUp.origin(legacy))
        assertEquals(before,Codec.json.encodeToString(legacy))
    }

    @Test fun canonicalUtf8AndLongOpaqueIdsRoundTripWithoutCreatingAnAuthorityFromAPrefix() {
        val first=WeekActions.prepare(world(listOf(goals[0]))).activities.single()
        val trace=PlannedSessionProvenance.read(first)!!
        val plan=WeekActions.adoptedPlan(first).copy(id=trace.planId)
        val unicode=goals[0].copy(id="objectif:"+"é漢🧗/".repeat(400),programId="parent:"+"é漢🧗/".repeat(300))
        val source=PlannedSessionProvenance.source(plan,unicode,now,first.at)
        val actual=first.copy(id=PlannedSessionProvenance.activityId(source.recordId!!),sources=listOf(source))
        assertEquals(unicode.id,PlannedSessionProvenance.read(actual)!!.goalId)
        assertEquals(unicode.programId,PlannedSessionProvenance.read(actual)!!.programId)
        assertTrue(Journal.validate(listOf(entry("activity",actual.id,Codec.json.encodeToString(actual),actual.at))).isEmpty())
        assertNull(PlannedSessionProvenance.read(actual.copy(id="prefix-alone-is-not-proof")))
        fun malformed(record:String):Activity=actual.copy(id=PlannedSessionProvenance.activityId(record),sources=listOf(source.copy(recordId=record)))
        val fields=source.recordId!!.split(':')
        assertNull(PlannedSessionProvenance.read(malformed(fields.toMutableList().also{it[2]+="="}.joinToString(":"))))
        assertNull(PlannedSessionProvenance.read(malformed(fields.toMutableList().also{it[2]="_w"}.joinToString(":"))))
        assertNull(PlannedSessionProvenance.read(malformed(fields.toMutableList().also{it[5]="0"+it[5]}.joinToString(":"))))
        assertNull(PlannedSessionProvenance.read(malformed(source.recordId!!.replace("planner:v1:","planner:v2:"))))
        assertNull(PlannedSessionProvenance.read(malformed(fields.dropLast(1).joinToString(":"))))
        assertNull(PlannedSessionProvenance.read(malformed(fields.toMutableList().also{it[6]="A".repeat(64)}.joinToString(":"))))
        assertNull(PlannedSessionProvenance.read(first.copy(sources=first.sources+source)))
        assertNull(PlannedSessionProvenance.read(first.copy(sources=first.sources.map{it.copy(origin=Origin.IMPORTED)})))
        assertNull(PlannedSessionProvenance.read(first.copy(sources=first.sources.map{it.copy(dataDomain=SourceDataDomain.HEALTH)})))
    }

    @Test fun canonicalPrivacyDoesNotGrantHealthOrUnknownSourcesAccessBecauseTheyCarryAnOwner() {
        val public=WeekActions.prepare(world(listOf(goals[0]))).activities.single()
        fun context(activity:Activity)=CanonicalActivityProvenance.fromCurrent(listOf(entry("activity",activity.id,Codec.json.encodeToString(activity),activity.at)))
        val current=context(public)
        assertTrue(current.read(public).shareableWithoutHealth)
        assertEquals(listOf(public),AssistantModelPrivacy.modelActivities(listOf(public),false,current))
        val health=public.copy(fieldSources=mapOf("duration" to Source(Origin.IMPORTED,"Santé","hc-record",now,SourceDataDomain.HEALTH)))
        assertNull(PlannedSessionProvenance.read(health))
        assertEquals(CanonicalActivityProvenance.Classification.HEALTH,context(health).read(health).classification)
        assertTrue(AssistantModelPrivacy.modelActivities(listOf(health),false,context(health)).isEmpty())
        assertSame(health,context(health).read(health).modelCopy(true))
        val unknown=public.copy(rawObservationIds=setOf("unknown-transport"))
        assertNull(PlannedSessionProvenance.read(unknown))
        assertEquals(CanonicalActivityProvenance.Classification.UNRESOLVED,context(unknown).read(unknown).classification)
        assertTrue(AssistantModelPrivacy.modelActivities(listOf(unknown),false,context(unknown)).isEmpty())
        assertSame(unknown,context(unknown).read(unknown).modelCopy(true))
        assertTrue(current.modelActivities(listOf(public.copy(duration=public.duration!!+60)),false).isEmpty())
    }

    @Test fun anotherProgrammesUpcomingRecipeIsNotAResponseToThisProgrammesMissedIntention() {
        val adoption=WeekActions.prepare(world())
        val byGoal=adoption.activities.associateBy{PlannedSessionProvenance.read(it)!!.goalId}
        val missed=byGoal.getValue(goals[0].id)
        val other=byGoal.getValue(goals[1].id).copy(at=now+5*day,corrected=true)
        val current=world(activities=listOf(missed,other),at=now+3*day)
        val read=PlannedSessionFollowUp.read(pack,UserTrajectoryFacts(current.input,current.tests,current.engagements,
            plannedActivities=current.activities),current.now)
        assertEquals(listOf(missed.id),read.intentions.map{it.activity.id})
        assertNotNull("Another known owner cannot consume the missing programme's next review",read.next)
        assertEquals(goals[0].id,read.next!!.placedForGoalId)
        assertTrue(read.alreadyPlanned.isEmpty())
        assertTrue(read.requiresPlacementReview)
        assertEquals(ActivityState.PLANNED,missed.state);assertTrue(current.input.activities.isEmpty())

        val pastB=byGoal.getValue(goals[1].id)
        val origin=PlannedSessionProvenance.read(pastB)!!
        val source=PlannedSessionProvenance.source(WeekActions.adoptedPlan(pastB).copy(id=origin.planId),goals[1],now+3*day,now+5*day)
        val futureB=pastB.copy(id=PlannedSessionProvenance.activityId(source.recordId!!),at=now+5*day,sources=listOf(source))
        val mixed=world(activities=listOf(missed,pastB,futureB),at=now+3*day)
        val both=PlannedSessionFollowUp.read(pack,UserTrajectoryFacts(mixed.input,mixed.tests,mixed.engagements,
            plannedActivities=mixed.activities),mixed.now)
        assertEquals(setOf(missed.id,pastB.id),both.intentions.map{it.activity.id}.toSet())
        assertEquals(goals[0].id,both.next!!.placedForGoalId)
        assertEquals(listOf(futureB.id),both.alreadyPlanned.map{it.id})
    }

    @Test fun aChangedBudgetAtTheSameClockDoesNotCoalesceTwoDistinctSourcePrescriptions() {
        val first=WeekActions.prepare(world(listOf(goals[0]))).activities.single()
        val short=WeekActions.prepare(world(listOf(goals[0]),settingsOverride=settings.copy(coachMaxMinutes=20))).activities.single()
        assertEquals(first.at,short.at)
        assertNotEquals("Positive control: the current engine actually changes this prescription",doses(first),doses(short))
        assertEquals(PlannedSessionProvenance.read(first)!!.planId,PlannedSessionProvenance.read(short)!!.planId)
        assertNotEquals("A timestamp plan ID is not a content identity",first.sources.single().recordId,short.sources.single().recordId)
        assertNotEquals(first.id,short.id)
        assertNotEquals(PlannedSessionProvenance.read(first)!!.originalPlanDigest,PlannedSessionProvenance.read(short)!!.originalPlanDigest)
        val replay=WeekActions.prepare(world(listOf(goals[0]))).activities.single()
        assertEquals(first,replay)
    }

}
