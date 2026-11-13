package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeProgramReferenceRevisionTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86_400_000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 50,5 kg) ; " +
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
    private fun activity(load:Load=Load(LoadKind.BAR_TOTAL,42.125,"bar20",20.0), reps:Int=6,
        at:Long=now-day, state:ActivityState=ActivityState.COMPLETED) =
        Activity("measured","strength",at,zone.id,sources=emptyList(),state=state,
            sets=listOf(SetResult("measured-set","bench-work","bench",Block.MAIN,1,at+1000,load,reps=reps,rir=3,techniqueOk=true)))
    private fun activityHead(value:Activity,revision:String="original",deleted:Boolean=false,supersedes:String?=null) =
        Entry(revision,value.id,"activity",value.at,now,zone.id,Codec.json.encodeToString(value),supersedes=supersedes,deleted=deleted)
    private fun facts(heads:List<Entry>):com.programmesport.chemin.c4.PathFacts {
        fun entry(kind:String,id:String,payload:String)=Entry("$kind-$id",id,kind,now,now,zone.id,payload)
        val entries=listOf(entry("goal",goal.id,Codec.json.encodeToString(goal)),
            entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id))))+
            pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(if(it.id==bar.id)bar else it.copy(confirmed=true)))}+heads
        return AmbitionAdoption.facts(pack,entries,now)
    }
    private fun read(heads:List<Entry>):Pair<ProgramReferences.Reference,List<ProgramProgress.Reading>> {
        val f=facts(heads);val context=CanonicalProgramContext.read(goal.id,f,zone)
        assertEquals(goal,context.view.sourceGoal);assertEquals(goal.heldPath,context.view.sourceGoal.heldPath)
        assertEquals(6,context.view.sheet.goals.size)
        assertEquals(listOf(140.0),context.view.sheet.goals.single{it.exercise=="bench"}.targets)
        assertEquals(180,context.view.sheet.goals.single{it.exercise=="pushup"}.windowSeconds)
        val readings=ProgramProgress.read(context.view.sheet,f.journal.input,f.journal.tests,now,zone=zone)
        assertTrue("A bench set never measures the other five ambitions",readings.filter{it.goal.exercise!="bench"}.all{it.points.isEmpty()})
        val refs=ProgramReferences.read(context.view.sheet,f.journal.input,f.journal.tests,now)
        assertEquals(refs,ProgramReferences.fromReadings(readings))
        return refs.single{it.goal.exercise=="bench"} to readings
    }

    @Test fun fractionalRealLoadKeepsTheExactExistingEstimateAndItsComparisonWithTheDeclaredLevel() {
        val measured=activity();val (reference,readings)=read(listOf(activityHead(measured)))
        val point=readings.single{it.goal.exercise=="bench"}.points.single()
        assertEquals(42.125,measured.sets.single().load.kg!!,0.0)
        assertEquals(50.55,point.value,0.0)
        assertEquals("measured-set",point.sourceId);assertEquals("measured",point.sourceParentId)
        assertEquals(point.value,reference.measured!!,0.0)
        assertEquals(50.5,reference.declared!!,0.0)
        assertTrue("The rounding must not hide a recorded estimate above the declaration",reference.improved)
        assertEquals(measured.sets.single().at,reference.measuredAt)
        assertTrue(ProgramReferences.lineFr(reference).contains("50.55"))
    }

    @Test fun correctionReplacesTheReferenceAndTombstoneRestoresOnlyTheUndatedDeclaration() {
        val original=activity();val corrected=original.copy(sets=listOf(original.sets.single().copy(reps=5)))
        val (before,_)=read(listOf(activityHead(original)))
        val correctedHead=activityHead(corrected,"correction",supersedes="original")
        val (after,points)=read(listOf(correctedHead))
        assertNotEquals(before.measured,after.measured)
        assertEquals(42.125*(1+5/30.0),after.measured!!,0.0)
        assertFalse(after.improved)
        assertEquals(after.measured!!,points.single{it.goal.exercise=="bench"}.points.single().value,0.0)
        val (removed,empty)=read(listOf(correctedHead.copy(id="removed",supersedes="correction",deleted=true)))
        assertNull(removed.measured);assertNull(removed.measuredAt);assertEquals(50.5,removed.current!!,0.0)
        assertTrue(ProgramReferences.lineFr(removed).contains("déclaré"))
        assertTrue(empty.all{it.points.isEmpty()})
        assertEquals(original,facts(listOf(activityHead(original))).journal.input.activities.single())
    }

    @Test fun aFutureActivityAndFutureRowsNeverTurnTheTargetOrPrescriptionIntoAMeasurement() {
        val old=activity();val future=activity(at=now+1)
        val (futureOnly,empty)=read(listOf(activityHead(future)))
        assertNull(futureOnly.measured);assertNull(futureOnly.measuredAt);assertTrue(empty.all{it.points.isEmpty()})
        val withFutureRow=old.copy(sets=old.sets+old.sets.single().copy(id="future-row",at=now+1,load=old.sets.single().load.copy(kg=140.0)))
        assertEquals(read(listOf(activityHead(old))).first,read(listOf(activityHead(withFutureRow))).first)
        assertEquals(50.5,futureOnly.declared!!,0.0)
        val planned=old.copy(state=ActivityState.PLANNED,sets=emptyList(),targets=listOf(Step("planned-bench","bench",Block.MAIN,sets=3,reps=6,rest=60,instruction="Prescription",purpose="Travail",load=Load(LoadKind.BAR_TOTAL,140.0,"bar20",20.0))))
        val (prescribed,_)=read(listOf(activityHead(planned)))
        assertNull(prescribed.measured);assertNull(prescribed.measuredAt)
        assertEquals(listOf(planned),SportJournalSnapshot.fromCurrent(pack,facts(listOf(activityHead(planned))).journal.entries).plannedActivities)
    }

    @Test fun partialWarmupAndInvalidTechniqueStayOutOfTheValidatedReference() {
        val recorded=activity()
        val variants=listOf(recorded.copy(state=ActivityState.PARTIAL),
            recorded.copy(sets=listOf(recorded.sets.single().copy(block=Block.WARMUP))),
            recorded.copy(sets=listOf(recorded.sets.single().copy(techniqueOk=false))))
        for(value in variants) {
            val (reference,readings)=read(listOf(activityHead(value)))
            assertNull(reference.measured);assertNull(reference.measuredAt)
            assertEquals(50.5,reference.current!!,0.0);assertTrue(readings.all{it.points.isEmpty()})
            assertEquals(value,facts(listOf(activityHead(value))).journal.input.activities.single())
        }
    }

    @Test fun latestConventionKeepsPerHandMachineAndTareReferencesSeparateAndExact() {
        val original=activity(load=Load(LoadKind.BAR_TOTAL,100.0,"bar20",20.0))
        val old=original.copy(id="old",sets=listOf(original.sets.single().copy(id="old-set")))
        val conventions=listOf(Load(LoadKind.PAIR,20.125,"dbpair"),Load(LoadKind.MACHINE,20.125,"machine"),Load(LoadKind.BAR_TOTAL,37.0625,"bar20",15.0))
        for(load in conventions) {
            val current=activity(load=load,at=now-10_000)
            val (reference,readings)=read(listOf(activityHead(old,"older"),activityHead(current,"newer")))
            assertEquals(load.kg!!*1.2,reference.measured!!,0.0)
            assertEquals(current.sets.single().at,reference.measuredAt)
            val points=readings.single{it.goal.exercise=="bench"}.points
            assertEquals(2,points.map{it.comparisonKey}.distinct().size)
            assertEquals(load.kind,points.last().loadKind)
            assertFalse(reference.improved)
            if(load.kind==LoadKind.PAIR)assertTrue(reference.unitFr.contains("par main"))
            if(load.kind==LoadKind.MACHINE)assertTrue(reference.unitFr.contains("affichés"))
        }
        val band=activity(load=Load(LoadKind.BAND,equipment="band",band="rouge"))
        assertNull(read(listOf(activityHead(band))).first.measured)
    }

    @Test fun corruptedCurrentPayloadIsRejectedRatherThanFallingBackToAnEarlierMaximum() {
        val head=activityHead(activity()).copy(id="bad-correction",payload="{",supersedes="original")
        assertThrows(IllegalArgumentException::class.java){facts(listOf(head))}
    }
    @Test fun explicitFractionalDeclaredTargetsRangesAndPeaksRemainDistinctFromMeasuredReferences() {
        val variants=listOf("140,125 kg au développé couché (actuellement 42,125-50,55 kg avec record 80,0625 kg)",
            "140.125 kg au développé couché (42.125-50.55 kg actuellement avec pointe 80.0625 kg)")
        for(text in variants) {
            val sheet=ProgramSheet.parse(text,LocalDate.of(2026,11,13))
            val bench=sheet.goals.single()
            assertEquals(listOf(140.125),bench.targets);assertEquals(50.55,bench.start!!,0.0)
            assertEquals(80.0625,bench.peak!!,0.0)
            val reference=ProgramReferences.read(sheet,Input(emptyList(),emptyList(),emptyList(),emptyList(),Settings()),emptyList(),now).single()
            assertEquals(80.0625,reference.declared!!,0.0);assertNull(reference.measured);assertNull(reference.measuredAt)
            assertFalse(reference.improved)
        }
    }

}
