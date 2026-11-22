package com.programmesport

import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.programme.CanonicalProgramContext
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CanonicalWeekInheritanceJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-03-29T07:00:00Z").toEpochMilli()
    private val day=86400000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio ; échéance le 20/03/2027"
    private val parent=GoalProgram("programme","Préparation",defaultPriority=1.5,
        defaultDeadline=LocalDate.of(2026,4,11).atStartOfDay(zone).toInstant().toEpochMilli(),created=now-day,modified=now-day)
    private val raw=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",0.5,
        LocalDate.of(2027,1,15).atStartOfDay(zone).toInstant().toEpochMilli(),GoalStatus.ACTIVE,now-day,now-day,
        programId=parent.id,inheritProgramPriority=true,inheritProgramDeadline=true,
        ambitionConfiguration=AmbitionProtocols.configure(phrase,pack,emptyList()))
    private fun heads(p:GoalProgram?=parent,g:Goal=raw,deletedParent:Boolean=false,activities:List<Activity> = emptyList()):List<Entry> {
        fun e(kind:String,id:String,payload:String,deleted:Boolean=false)=Entry("head-$kind-$id",id,kind,now,now,zone.id,payload,deleted=deleted)
        return listOf(e("goal",g.id,Codec.json.encodeToString(g)),e("settings","preferences",Codec.json.encodeToString(
            Settings(timeZoneId=zone.id,windows=listOf("15:00","22:00"),easyPace=390,coachMaxMinutes=45))))+
            listOfNotNull(p?.let {e("goal_program",it.id,if(deletedParent) "null" else Codec.json.encodeToString(it),deletedParent)})+
            pack.equipment.map {e("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}+
            activities.map {e("activity",it.id,Codec.json.encodeToString(it))}
    }
    private fun planning(entries:List<Entry>):SportPlanner.Plan {
        val snapshot=SportJournalSnapshot.fromCurrent(pack,entries)
        return SportPlanner.plan(pack,snapshot.input,snapshot.engagements,now,7,
            weeklyAvailability=StructuredAvailability.WeeklyAvailability((1..7).associateWith {45}),plannedActivities=snapshot.plannedActivities)
    }
    @Test fun absentOrRetractedParentNeverReactivatesTheRawChildInTheWeek() {
        for(inheritPriority in listOf(false,true)) for(inheritDeadline in listOf(false,true)) {
            val child=raw.copy(inheritProgramPriority=inheritPriority,inheritProgramDeadline=inheritDeadline)
            for(entries in listOf(heads(null,child),heads(g=child,deletedParent=true))) {
                val snapshot=SportJournalSnapshot.fromCurrent(pack,entries)
                assertTrue("Parent absent : aucune valeur propre ne doit redevenir une intention d’entraînement.",snapshot.input.goals.isEmpty())
                assertTrue(planning(entries).examinedGoalIds.isEmpty());assertTrue(planning(entries).proposals.isEmpty())
                assertEquals(child,Codec.json.decodeFromString<Goal>(entries.single {it.kind=="goal"}.payload))
            }
        }
    }
    @Test fun aMissingParentKeepsReadableRawMetadataWithAnExplicitTrainingBlocker() {
        val f=AmbitionAdoption.facts(pack,heads(null),now)
        val context=CanonicalProgramContext.read(raw.id,f,zone)
        assertFalse(context.view.trainingEnabled)
        assertEquals(raw,context.view.sourceGoal)
        assertEquals(raw.priority,context.view.resolved.priority,0.0)
        assertEquals(raw.deadline,context.view.resolved.deadline)
        assertTrue(context.view.factsFr.any {it.contains("programme associé",true) && it.contains("absent",true)})
        try {CanonicalProgramContext.project(context,f);fail("Aucune projection d’entraînement sans parent résolu.")}
        catch(_:IllegalArgumentException) {}
    }
    @Test fun parentPauseAndExplicitDetachmentRemainDifferentAndReversible() {
        val actual=Activity("partial","strength",now-day,zone.id,sources=emptyList(),state=ActivityState.PARTIAL,
            sets=listOf(SetResult("partial-set","work","bench",Block.MAIN,1,now-day,Load(LoadKind.BAR_TOTAL,60.0,"bar20",20.0),reps=1,rir=1,rpe=9.0,techniqueOk=true)))
        val paused=heads(parent.copy(status=GoalProgramStatus.PAUSED),activities=listOf(actual))
        assertTrue(planning(paused).proposals.isEmpty())
        val pausedInput=SportJournalSnapshot.fromCurrent(pack,paused).input
        assertTrue(pausedInput.goals.isEmpty());assertEquals(actual,pausedInput.activities.single())
        val active=SportJournalSnapshot.fromCurrent(pack,heads()).input.goals.single()
        assertEquals(1.5,active.priority,0.0);assertEquals(parent.defaultDeadline,active.deadline)
        val detached=GoalLifecycle.deletingProgram(parent.id,listOf(raw),now).goals.single()
        assertNull(detached.programId);assertFalse(detached.inheritProgramDeadline);assertFalse(detached.inheritProgramPriority)
        assertEquals(raw.deadline,detached.deadline);assertEquals(raw.priority,detached.priority,0.0)
        assertEquals(detached,SportJournalSnapshot.fromCurrent(pack,heads(null,detached)).input.goals.single())
        assertTrue(planning(heads(null,detached)).examinedGoalIds.contains(detached.id))
    }
    @Test fun canonicalNullDeadlineWinsOverThePhraseAndTheRawChildAcrossTheDstWeek() {
        val entries=heads(parent.copy(defaultDeadline=null))
        val f=AmbitionAdoption.facts(pack,entries,now)
        val context=CanonicalProgramContext.read(raw.id,f,zone)
        assertEquals(6,context.view.sheet.goals.size)
        assertNull(context.view.resolved.deadline);assertNull(context.view.sheet.deadline)
        assertEquals(listOf(LocalDate.of(2027,3,20)),context.view.citedDates)
        assertEquals(CoachPhase.CONTINUOUS,CoachPeriodization.review(f.journal.input.goals.single(),now,zone).phase)
        assertEquals(23*3600000L,LocalDate.of(2026,3,30).atStartOfDay(zone).toInstant().toEpochMilli()-
            LocalDate.of(2026,3,29).atStartOfDay(zone).toInstant().toEpochMilli())
        assertEquals(planning(entries).proposals.size,planning(entries).proposals.map {it.slot.startAt}.distinct().size)
    }
    @Test fun inheritedPriorityAndDeadlineFeedExistingArbitrationWithoutChangingPlannerIdOrder() {
        val effective=SportJournalSnapshot.fromCurrent(pack,heads()).input.goals.single()
        val independent=raw.copy(id="a-independent",programId=null,priority=0.5,deadline=effective.deadline)
        val arbitration=CoachPeriodization.arbitrate(CoachPeriodization.review(independent,now,zone),
            CoachPeriodization.review(effective,now,zone),false)
        assertEquals(effective.id,arbitration.leadingGoalId)
        assertEquals(1.5,arbitration.second.priority,0.0)
        val entries=heads()+Entry("independent",independent.id,"goal",now,now,zone.id,Codec.json.encodeToString(independent))
        assertEquals(listOf(independent.id,effective.id).sorted(),planning(entries).examinedGoalIds)
    }
}
