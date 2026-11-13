package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeBenchVariantAdoptionJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86_400_000L
    private val phrase="Programme de musculation : Dumbbell bench press 45,125 kg (actuellement 20,125 kg) ; " +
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
    private val planner=CalibrationPlanning(pack)
    private val inventory=pack.equipment.map{e->when(e.id){"dumbbells"->e.copy(confirmed=true,values=listOf(10.0625,20.125),minKg=null,maxKg=null)
        "bar20"->e.copy(confirmed=true,values=listOf(20.0,42.125,60.0),tare=20.0,minKg=null,maxKg=null)
        else->e.copy(confirmed=true)}}
    private val pair=Load(LoadKind.PAIR,20.125,"dumbbells")
    private fun heads(activities:List<Activity> = emptyList(),sourceGoal:Goal=goal,gear:List<Equipment> = inventory):List<Entry> {
        fun entry(kind:String,id:String,payload:String)=Entry("$kind-$id-${AssistantGateway.digest(payload.toByteArray())}",id,kind,now,now,zone.id,payload)
        return listOf(entry("goal",sourceGoal.id,Codec.json.encodeToString(sourceGoal)))+gear.map{entry("equipment",it.id,Codec.json.encodeToString(it))}+
            activities.map{entry("activity",it.id,Codec.json.encodeToString(it))}
    }
    private fun context(entries:List<Entry>):Pair<CanonicalProgramContext.Reading,com.programmesport.chemin.c4.PathFacts> {
        val f=AmbitionAdoption.facts(pack,entries,now);val c=CanonicalProgramContext.read(goal.id,f,zone)
        assertEquals(6,c.view.sheet.goals.size);assertEquals(goal,c.view.sourceGoal)
        assertEquals(goal.heldPath,c.view.sourceGoal.heldPath)
        return c to f
    }

    private fun completed(plan:Plan):Session {
        val at=now-600000;var session=SessionReducer.start("first-measurement",plan,at);var tick=0
        fun apply(kind:ActionKind,result:SetResult?=null){tick++;session=SessionReducer.apply(session,Action("action-$tick",session.id,kind,at+tick*1000,tick*1000L,"synthetic-boot",result))}
        while(session.current!=null) {
            val step=session.plan.steps.single{it.id==session.current}
            apply(ActionKind.VALIDATE,SetResult("result-$tick",step.id,step.exercise,step.block,
                session.actual.count{it.step==step.id}+1,at+tick*1000,step.load,reps=step.reps,seconds=step.seconds,
                distanceM=step.distanceM,rir=4,techniqueOk=true,perSide=step.perSide))
            apply(ActionKind.READY)
        }
        apply(ActionKind.FINISH);return session
    }

    @Test fun exactEnglishAndFrenchDumbbellNamesKeepTheirExerciseAndDecimalTokens() {
        for(text in listOf("Dumbbell bench press 45,125 kg (actuellement 20,125 kg ; record 30,0625 kg)",
            "Développé couché avec haltères 45.125 kg (actuellement 20.125 kg avec pointe 30.0625 kg)")) {
            val fixed=text.replace(" ; record"," avec record")
            val sheet=ProgramSheet.parse(fixed,LocalDate.of(2026,11,13),pack.exercises)
            val lift=sheet.goals.single()
            assertEquals("db_bench",lift.exercise);assertEquals(ProgramSheet.Kind.LIFT,lift.kind)
            assertEquals(listOf(45.125),lift.targets);assertEquals(20.125,lift.start!!,0.0)
            assertEquals(30.0625,lift.peak!!,0.0)
            assertTrue(lift.labelFr,lift.labelFr.contains("haltères"))
        }
    }

    @Test fun genericAndExplicitBarbellBenchRemainExactlyTheExistingBarreInterpretation() {
        for(text in listOf("140,125 kg au bench (actuellement 42,125 kg)",
            "Barbell bench press 140.125 kg (actuellement 42.125 kg)",
            "Développé couché à la barre 140,125 kg (actuellement 42,125 kg)")) {
            val item=ProgramSheet.parse(text,LocalDate.of(2026,11,13),pack.exercises).goals.single()
            assertEquals("bench",item.exercise);assertEquals("Développé couché",item.labelFr)
            assertEquals(listOf(140.125),item.targets);assertEquals(42.125,item.start!!,0.0)
        }
        val legacy=ProgramSheet.parse("Dumbbell bench press 45 kg",LocalDate.of(2026,11,13))
        assertEquals("bench",legacy.goals.single().exercise) // No catalogue: old API interpretation is retained.
        val squat=ProgramSheet.parse("120 kg au squat (actuellement 80 kg)",LocalDate.of(2026,11,13),pack.exercises)
        assertEquals("back_squat",squat.goals.single().exercise)
    }

    @Test fun canonicalSixAxisAdoptionBuildsTheFirstMeasurementInThePairConventionOnly() {
        val (c,f)=context(heads())
        val lift=c.view.sheet.goals.single{it.kind==ProgramSheet.Kind.LIFT}
        assertEquals("db_bench",lift.exercise);assertEquals(listOf(45.125),lift.targets)
        assertTrue(c.view.sheet.goals.none{it.exercise=="bench"})
        assertEquals(180,c.view.sheet.goals.single{it.exercise=="pushup"}.windowSeconds)
        val declared=ProgramReferences.read(c.view.sheet,f.journal.input,emptyList(),now).single{it.goal==lift}
        assertNull(declared.measured);assertNull(declared.measuredAt);assertEquals(20.125,declared.current!!,0.0)
        val projected=CanonicalProgramContext.project(c,f)
        assertTrue(projected.sessions.flatMap{it.plan.steps}.none{it.block==Block.MAIN && it.exercise=="bench"})
        val plan=planner.create("db-first",lift.exercise!!,pair,pair.copy(kg=10.0625),inventory,acknowledged=true)
        assertEquals(pair,plan.steps.single{it.block==Block.MAIN}.load)
        assertEquals(LoadKind.PAIR,plan.steps.single{it.block==Block.MAIN}.load.kind)
        val session=completed(plan);val activity=SessionReducer.activity(session,zone.id)
        assertTrue(CalibrationPlanning.review(plan,activity,now).usable)
        val (after,af)=context(heads(listOf(activity)))
        val readings=ProgramProgress.read(after.view.sheet,af.journal.input,emptyList(),now)
        val point=readings.single{it.goal.exercise=="db_bench"}.points.single()
        assertEquals(LoadKind.PAIR,point.loadKind);assertEquals(activity.id,point.sourceParentId)
        assertEquals(20.125*1.2,point.value,0.0)
        val ref=ProgramReferences.fromReadings(readings).single{it.goal.exercise=="db_bench"}
        assertEquals(point.value,ref.measured!!,0.0);assertTrue(ref.unitFr.contains("par main"))
        assertTrue(readings.filter{it.goal.exercise!="db_bench"}.all{it.points.isEmpty()})
        val next=PrescriptionPlanning(pack,now).repeat(session,activity)
        assertFalse(next.calibration);assertEquals(pair,next.steps.single{it.block==Block.MAIN}.load)
        assertTrue(activity.sets.filter{it.block==Block.MAIN}.all{it.load==pair})
        assertTrue(session.plan.calibration);assertEquals(goal.heldPath,after.view.sourceGoal.heldPath)
    }

    @Test fun missingOrChangedDumbbellEquipmentNeverTurnsThePairGoalIntoABarOrInventsAKnownLoad() {
        val (c,_)=context(heads());val id=c.view.sheet.goals.single{it.kind==ProgramSheet.Kind.LIFT}.exercise!!
        assertEquals("db_bench",id)
        assertThrows(IllegalStateException::class.java){planner.create("missing",id,pair,pair.copy(kg=10.0625),
            inventory.map{if(it.id=="dumbbells")it.copy(confirmed=false)else it},acknowledged=true)}
        assertThrows(IllegalArgumentException::class.java){planner.create("changed",id,pair,pair.copy(kg=10.0625),
            inventory.map{if(it.id=="dumbbells")it.copy(kind=LoadKind.MACHINE)else it},acknowledged=true)}
        val plan=planner.create("current",id,pair,pair.copy(kg=10.0625),inventory,acknowledged=true)
        assertEquals("db_bench",plan.steps.single{it.block==Block.MAIN}.exercise)
        assertTrue(inventory.single{it.id=="dumbbells"}.values.none{it==45.125})
    }

    @Test fun correctedAndWithdrawnPairResultsReplaceOnlyTheirOwnReferenceWithoutConvertingToBarTotals() {
        val (c,_)=context(heads());val id=c.view.sheet.goals.single{it.kind==ProgramSheet.Kind.LIFT}.exercise!!
        assertEquals("db_bench",id)
        val plan=planner.create("record",id,pair,pair.copy(kg=10.0625),inventory,acknowledged=true)
        val session=completed(plan);val original=SessionReducer.activity(session,zone.id)
        val before=heads(listOf(original));val previous=before.single{it.kind=="activity"}
        val corrected=original.copy(corrected=true,sets=original.sets.map{if(it.block==Block.MAIN)it.copy(load=pair.copy(kg=18.0625))else it})
        val changed=before.map{if(it==previous)it.copy(id="corrected-head",supersedes=previous.id,payload=Codec.json.encodeToString(corrected))else it}
        val (after,f)=context(changed)
        val refs=ProgramReferences.read(after.view.sheet,f.journal.input,emptyList(),now)
        val ref=refs.single{it.goal.exercise=="db_bench"}
        assertEquals(18.0625*1.2,ref.measured!!,0.0);assertTrue(ref.unitFr.contains("par main"))
        assertFalse(CalibrationPlanning.review(plan,corrected,now).usable)
        val removed=changed.map{if(it.kind=="activity")it.copy(id="withdrawn-head",deleted=true)else it}
        val (without,wf)=context(removed)
        val unknown=ProgramReferences.read(without.view.sheet,wf.journal.input,emptyList(),now).single{it.goal.exercise=="db_bench"}
        assertNull(unknown.measured);assertNull(unknown.measuredAt);assertEquals(20.125,unknown.declared!!,0.0)
        assertEquals(original,Codec.json.decodeFromString<Activity>(previous.payload))
    }
    @Test fun actualBarbellCounterpartRemainsTotalLoadWithItsRealTareAndNoPerHandConversion() {
        val text=phrase.replace("Dumbbell bench press 45,125 kg (actuellement 20,125 kg)",
            "Barbell bench press 140,125 kg (actuellement 42,125 kg)")
        val sheet=ProgramSheet.parse(text,LocalDate.of(2026,11,13),pack.exercises)
        assertEquals(6,sheet.goals.size)
        val lift=sheet.goals.single{it.kind==ProgramSheet.Kind.LIFT}
        assertEquals("bench",lift.exercise)
        val total=Load(LoadKind.BAR_TOTAL,42.125,"bar20",20.0)
        val plan=planner.create("bar-first",lift.exercise!!,total,total.copy(kg=20.0),inventory,acknowledged=true)
        val session=completed(plan);val activity=SessionReducer.activity(session,zone.id)
        assertTrue(CalibrationPlanning.review(plan,activity,now).usable)
        val input=Input(listOf(activity),emptyList(),emptyList(),inventory,Settings())
        val point=ProgramProgress.read(sheet,input,emptyList(),now).single{it.goal.exercise=="bench"}.points.single()
        assertEquals(LoadKind.BAR_TOTAL,point.loadKind);assertEquals(42.125*1.2,point.value,0.0)
        val reference=ProgramReferences.read(sheet,input,emptyList(),now).single{it.goal.exercise=="bench"}
        assertTrue(reference.unitFr.contains("au total"));assertFalse(reference.unitFr.contains("par main"))
        assertEquals(point.value,reference.measured!!,0.0)
        assertTrue(activity.sets.filter{it.block==Block.MAIN}.all{it.load==total && it.load.tare==20.0})
    }

}
