package com.programmesport

import com.programmesport.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeWeekPreparationJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-03-22T10:00:00Z").toEpochMilli()
    private val day=86_400_000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
    private val goal:Goal by lazy {
        val at=now-day
        val configuration=AmbitionProtocols.configure(phrase,pack,emptyList())
        val draft=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",1.0,null,
            GoalStatus.ACTIVE,at,at,ambitionConfiguration=configuration)
        fun entry(kind:String,id:String,payload:String)=Entry("adoption-$kind-$id",id,kind,at,at,zone.id,payload)
        val heads=listOf(entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id,
            coachMaxMinutes=180,weeklyMinutes=(1..7).associateWith{180},windows=listOf("00:00","23:59")))))+
            pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}
        val facts=AmbitionAdoption.facts(pack,heads,at)
        val initial=com.programmesport.chemin.c4.CheminProjector.project(
            com.programmesport.chemin.AmbitionUnderstanding.understand(phrase),facts,AmbitionProtocols.selections(draft,facts))
        val decision=HeldPathDecision("equipment-adoption","equipment-proposal",
            PathDecision.ADOPT,at,"equipment-facts",AmbitionProtocols.packFingerprint(pack),"Programme relu explicitement.")
        val held=com.programmesport.chemin.c6.HeldPathCodec.capture(initial,facts.journal,pack,at,decision)
        AmbitionAdoption.goal(initial,0,at).copy(deadline=now+60*day,ambitionConfiguration=configuration,heldPath=held)
    }
    private val bar=pack.equipment.single{it.id=="bar20"}.copy(confirmed=true,values=listOf(20.0,42.125,60.0),tare=20.0)
    private val settings=Settings(timeZoneId=zone.id,easyPace=null,coachMaxMinutes=45,
        weeklyMinutes=(1..7).associateWith{180},windows=listOf("08:00","22:00"))
    private fun world(child:Goal=goal,programs:List<GoalProgram> = emptyList(),acts:List<Activity> = emptyList(),
        decisions:List<Decision> = emptyList()):Pair<AssistantWorld,SportJournalSnapshot> {
        fun entry(kind:String,id:String,payload:String)=Entry("$kind-$id-${AssistantGateway.digest(payload.toByteArray())}",id,kind,now,now,zone.id,payload)
        val heads=listOf(entry("settings","preferences",Codec.json.encodeToString(settings)),entry("goal",child.id,Codec.json.encodeToString(child)))+
            programs.map{entry("goal_program",it.id,Codec.json.encodeToString(it))}+
            pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(if(it.id==bar.id)bar else it.copy(confirmed=true)))}+
            acts.map{entry("activity",it.id,Codec.json.encodeToString(it))}+
            decisions.map{entry("decision",it.id,Codec.json.encodeToString(it))}
        val snapshot=SportJournalSnapshot.fromCurrent(pack,heads)
        val input=snapshot.input.copy(declined=DayRestDecision.declined(decisions,snapshot.input.activities,now,zone))
        return AssistantWorld(pack,input,listOf(child),programs,acts,settings=settings,now=now,zone=zone,
            journalRevisions=snapshot.revision) to snapshot
    }
    private fun date(at:Long)=Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    private fun assertSixUnchanged(snapshot:SportJournalSnapshot,expected:Goal=goal) {
        val raw=Codec.json.decodeFromString<Goal>(snapshot.entries.single{it.kind=="goal"}.payload)
        assertEquals(expected,raw)
        val facts=AmbitionAdoption.facts(pack,snapshot.entries,now)
        val reading=CanonicalProgramContext.read(raw.id,facts,zone)
        assertEquals(6,reading.view.sheet.goals.size)
        assertEquals(listOf(140.0),reading.view.sheet.goals.single{it.exercise=="bench"}.targets)
        assertEquals(listOf(25.0),reading.view.sheet.goals.single{it.exercise=="pullup"}.targets)
        assertEquals(180,reading.view.sheet.goals.single{it.exercise=="pushup"}.windowSeconds)
        assertEquals(expected.heldPath,reading.view.sourceGoal.heldPath)
    }

    @Test fun restThisSundayNeverBecomesAnUnaskedRestNextMonday() {
        val (baseline,snapshot)=world()
        val rest=DayRestDecision.rest("sunday-rest",now-1000)
        val (resting,restSnapshot)=world(decisions=listOf(rest))
        assertTrue(resting.input.declined)
        val before=WeekActions.prepare(baseline)
        val after=WeekActions.prepare(resting)
        assertEquals(date(before.from),date(before.activities.first().at))
        assertTrue("Today's rest must not relocate next week's proposal",before.activities==after.activities)
        assertTrue(after.activities.all{it.at in after.from until after.until && it.state==ActivityState.PLANNED && it.sets.isEmpty()})
        assertEquals(restSnapshot.revision,after.journalRevisions)
        assertSixUnchanged(snapshot);assertSixUnchanged(restSnapshot)
    }

    @Test fun explicitRestForTheFutureMondayIsStillRespectedSeparatelyFromTodaysFlag() {
        val (base,_)=world();val week=WeekActions.prepare(base)
        val mondayRest=DayRestDecision.rest("monday-rest",week.from+1000)
        val (marked,snapshot)=world(decisions=listOf(DayRestDecision.rest("sunday-rest",now-1000),mondayRest))
        val result=WeekActions.prepare(marked)
        assertTrue(result.activities.all{date(it.at)>date(week.from)})
        assertEquals(1,result.activities.size)
        assertSixUnchanged(snapshot)
    }

    @Test fun nextWeekPlacementCannotPromoteAFuturePerformanceToACurrentVariantReference() {
        val futureAt=now+60_000
        val future=Activity("future-performance","strength",futureAt,zone.id,sources=emptyList(),
            sets=(1..2).map{n->SetResult("future-$n","future-step","pushup",Block.MAIN,n,futureAt,
                Load(LoadKind.BODYWEIGHT),reps=8,rir=4,techniqueOk=true)})
        val (empty,_)=world();val (withFuture,snapshot)=world(acts=listOf(future))
        val expected=WeekActions.prepare(empty)
        val actual=WeekActions.prepare(withFuture)
        assertTrue("An envelope next week is not an observation clock",expected.activities==actual.activities)
        assertTrue(actual.activities.flatMap{it.targets}.none{it.exercise=="pushup" && it.block==Block.MAIN})
        assertTrue(SessionOnDemand.strengthSkeleton(pack,withFuture.input,now+60_000)!!.steps.any{it.exercise=="pushup" && it.block==Block.MAIN})
        assertEquals(future,snapshot.input.activities.single())
        assertSixUnchanged(snapshot)
    }

    @Test fun mixedPartialKeepsKnownFatigueButFutureRowsDoNotUnlockNextWeeksVariant() {
        val past=SetResult("past-bridge","bridge-step","bridge",Block.MAIN,1,now-1000,Load(LoadKind.BODYWEIGHT),reps=8,rir=4,techniqueOk=true)
        val future=SetResult("future-push","push-step","pushup",Block.MAIN,1,now+60_000,Load(LoadKind.BODYWEIGHT),reps=8,rir=4,techniqueOk=true)
        val observed=Activity("partial","strength",now-2000,zone.id,sources=emptyList(),state=ActivityState.PARTIAL,sets=listOf(past))
        val mixed=observed.copy(sets=listOf(past,future))
        val (visible,_)=world(acts=listOf(observed));val (withFuture,snapshot)=world(acts=listOf(mixed))
        assertTrue("Future rows cannot change the prescription from known partial work",WeekActions.prepare(visible).activities==WeekActions.prepare(withFuture).activities)
        assertTrue(Engine(pack,Clock.fixed(Instant.ofEpochMilli(now),zone)).contribution(mixed).fatigue.values.any{it>0})
        assertEquals(mixed,snapshot.input.activities.single())
        assertSixUnchanged(snapshot)
    }

    @Test fun pausedAndMissingParentsCannotReviveTheRawSixAxisGoalDuringWeekPreparation() {
        val parent=GoalProgram("parent","Programme",status=GoalProgramStatus.PAUSED,created=now-day,modified=now)
        val child=goal.copy(programId=parent.id,inheritProgramPriority=true,inheritProgramDeadline=true)
        for(programs in listOf(listOf(parent),emptyList())) {
            val (blocked,snapshot)=world(child,programs)
            assertTrue(blocked.input.goals.isEmpty());assertEquals(listOf(child),blocked.goals)
            assertThrows(IllegalArgumentException::class.java){WeekActions.prepare(blocked)}
            assertSixUnchanged(snapshot,child)
        }
    }

    @Test fun canonicalInputRemainsAdmissibleWhenRawModelParentMetadataIsRedacted() {
        val parent=GoalProgram("parent","Programme",defaultPriority=1.5,defaultDeadline=null,created=now-day,modified=now)
        val child=goal.copy(programId=parent.id,inheritProgramPriority=true,inheritProgramDeadline=true)
        val (local,snapshot)=world(child,listOf(parent))
        assertNull(local.input.goals.single().deadline)
        assertNotNull(local.goals.single().deadline)
        val redacted=local.copy(goals=emptyList(),programs=emptyList())
        assertEquals(WeekActions.prepare(local).activities,WeekActions.prepare(redacted).activities)
        assertSixUnchanged(snapshot,child)
    }

    @Test fun sevenCivilDaysAcrossSpringClockChangeStayTheReviewedWeekAndNeverWriteActivities() {
        val (current,snapshot)=world()
        val inputBefore=current.input;val headsBefore=snapshot.entries.toList()
        val prepared=WeekActions.prepare(current)
        assertEquals(7,java.time.temporal.ChronoUnit.DAYS.between(date(prepared.from),date(prepared.until)))
        assertEquals(167L*3600_000,prepared.until-prepared.from)
        assertEquals(inputBefore,current.input);assertEquals(headsBefore,snapshot.entries)
        assertTrue(snapshot.plannedActivities.isEmpty())
        val replay=WeekActions.prepare(current)
        assertEquals(prepared.activities,replay.activities)
        assertEquals(prepared.from,replay.from);assertEquals(prepared.until,replay.until)
        assertSixUnchanged(snapshot)
    }
    @Test fun anUnconfirmedPastIntentionIsNotARealizationAndNeverCreatesCatchUpDebt() {
        val (baseline,_)=world()
        val expected=WeekActions.prepare(baseline)
        val intention=expected.activities.single().copy(id="missed-intention",at=now-3600_000)
        val (withIntent,snapshot)=world(acts=listOf(intention))
        assertTrue(snapshot.input.activities.isEmpty())
        assertEquals(listOf(intention),snapshot.plannedActivities)
        assertEquals(0,WeekActions.review(withIntent).facts.recordedActivities)
        assertEquals(expected.activities,WeekActions.prepare(withIntent).activities)
        assertEquals(intention,withIntent.activities.single())
        assertSixUnchanged(snapshot)
    }

}
