package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeFirstCalibrationVariantJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86_400_000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 50,5 kg) ; " +
        "25 tractions (actuellement 6) ; 20 Wall push-ups (actuellement 12) ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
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
    private val inventory=pack.equipment.map{it.copy(confirmed=true)}
    private fun facts(activities:List<Activity> = emptyList()):com.programmesport.chemin.c4.PathFacts {
        fun entry(kind:String,id:String,payload:String)=Entry("$kind-$id-${AssistantGateway.digest(payload.toByteArray())}",id,kind,now,now,zone.id,payload)
        return AmbitionAdoption.facts(pack,listOf(entry("goal",goal.id,Codec.json.encodeToString(goal)))+
            inventory.map{entry("equipment",it.id,Codec.json.encodeToString(it))}+
            activities.map{entry("activity",it.id,Codec.json.encodeToString(it))},now)
    }
    private fun sheet(activities:List<Activity> = emptyList()):ProgramSheet.Sheet {
        val reading=CanonicalProgramContext.read(goal.id,facts(activities),zone)
        assertEquals(6,reading.view.sheet.goals.size);assertEquals(goal,reading.view.sourceGoal)
        assertEquals(goal.heldPath,reading.view.sourceGoal.heldPath)
        return reading.view.sheet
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

    @Test fun completeCatalogueVariantsBeatTheGenericSynonymInsteadOfChangingTheirPhysicalConvention() {
        for((name,id) in listOf("Wall push-up" to "wall_pushup","Incline push-up" to "incline_pushup",
            "Knee push-up" to "knee_pushup","gainage latéral" to "side_plank","Dumbbell bench press" to "db_bench")) {
            assertEquals(name,id,CatalogMatch.find(name,pack.exercises)?.id)
            assertEquals(id,CatalogMatch.find(name,pack.exercises.reversed())?.id)
        }
        for((name,id) in listOf("gainage" to "front_plank","planche" to "front_plank","push up" to "pushup",
            "bench" to "bench","natation" to "swim_freestyle"))
            assertEquals(name,id,CatalogMatch.find(name,pack.exercises)?.id)
        assertNull("No bicycle exercise is invented from a missing synonym target",CatalogMatch.find("vélo",pack.exercises))
    }

    @Test fun compositePhraseSelectsTheRequestedWallVariantForItsRealFirstMeasurementAndKeepsSixTargets() {
        val sheet=sheet();val requested=sheet.goals.single{it.kind==ProgramSheet.Kind.REPS && it.exercise!="pullup"}
        assertEquals("wall_pushup",requested.exercise);assertEquals(listOf(20.0),requested.targets)
        assertEquals(12.0,requested.start!!,0.0)
        val before=ProgramReferences.read(sheet,facts().journal.input,emptyList(),now).single{it.goal==requested}
        assertNull(before.measured);assertNull(before.measuredAt)
        val plan=planner.create("first-wall",requested.exercise!!,Load(LoadKind.BODYWEIGHT),Load(LoadKind.BODYWEIGHT),inventory,reps=6,acknowledged=true)
        assertTrue(plan.calibration);assertEquals("wall_pushup",plan.steps.single{it.block==Block.MAIN}.exercise)
        assertTrue(plan.steps.none{it.exercise=="pushup" && it.block==Block.MAIN})
        val session=completed(plan);val activity=SessionReducer.activity(session,zone.id)
        assertTrue(CalibrationPlanning.review(plan,activity,now).usable)
        val after=ProgramReferences.read(sheet(listOf(activity)),facts(listOf(activity)).journal.input,emptyList(),now)
        val reference=after.single{it.goal.exercise=="wall_pushup"}
        assertEquals(6.0,reference.measured!!,0.0);assertFalse(reference.improved)
        assertTrue(after.filter{it.goal.exercise!="wall_pushup"}.all{it.measured==null})
        assertTrue(activity.sets.any{it.exercise=="wall_pushup" && it.block==Block.WARMUP})
        assertEquals(2,ExerciseProgress.exposures(listOf(activity),"wall_pushup",now).single().sets.size)
        assertEquals(goal.heldPath,CanonicalProgramContext.read(goal.id,facts(listOf(activity)),zone).view.sourceGoal.heldPath)
    }

    @Test fun explicitVariantWithoutItsEquipmentDoesNotFallBackToTheHarderOrDifferentExercise() {
        val id=CatalogMatch.find("Incline push-up",pack.exercises)!!.id
        assertEquals("incline_pushup",id)
        val missing=inventory.map{if(it.id=="bench")it.copy(confirmed=false)else it}
        assertThrows(IllegalStateException::class.java){planner.create("missing",id,Load(LoadKind.BODYWEIGHT),Load(LoadKind.BODYWEIGHT),missing,acknowledged=true)}
        assertEquals(id,CatalogMatch.find("Incline push-up",pack.exercises)!!.id)
        val available=planner.create("confirmed",id,Load(LoadKind.BODYWEIGHT),Load(LoadKind.BODYWEIGHT),inventory,acknowledged=true)
        assertEquals(id,available.steps.single{it.block==Block.MAIN}.exercise)
    }

    @Test fun exactDumbbellAliasKeepsFractionalPerHandLoadsAndAChangedConventionRequiresNewChoices() {
        val id=CatalogMatch.find("Dumbbell bench press",pack.exercises)!!.id
        assertEquals("db_bench",id)
        val gear=inventory.map{if(it.id=="dumbbells")it.copy(values=listOf(6.125,10.0625),minKg=null,maxKg=null)else it}
        val work=Load(LoadKind.PAIR,10.0625,"dumbbells");val warm=work.copy(kg=6.125)
        val plan=planner.create("first-pair",id,work,warm,gear,acknowledged=true)
        assertEquals(work,plan.steps.single{it.block==Block.MAIN}.load)
        assertEquals(warm,plan.steps.single{it.block==Block.WARMUP && it.exercise==id}.load)
        assertTrue(Validator(pack).errors(plan,gear).isEmpty())
        assertThrows(IllegalArgumentException::class.java){planner.create("changed",id,work,warm,
            gear.map{if(it.id=="dumbbells")it.copy(kind=LoadKind.MACHINE)else it},acknowledged=true)}
    }

    @Test fun correctionWithdrawalAndUnknownConditionsDoNotValidateAReferenceOrRewriteTheAdoptedPath() {
        val selected=CatalogMatch.find("Wall push-up",pack.exercises)!!.id
        val plan=planner.create("first",selected,Load(LoadKind.BODYWEIGHT),Load(LoadKind.BODYWEIGHT),inventory,acknowledged=true)
        val session=completed(plan);val activity=SessionReducer.activity(session,zone.id)
        assertTrue(CalibrationPlanning.review(plan,activity,now).usable)
        assertFalse(PrescriptionPlanning(pack,now).repeat(session,activity).calibration)
        val unknown=activity.copy(corrected=true,sets=activity.sets.map{if(it.block==Block.MAIN)it.copy(rir=null)else it})
        assertFalse(CalibrationPlanning.review(plan,unknown,now).usable)
        assertTrue(PrescriptionPlanning(pack,now).repeat(session,unknown).calibration)
        val partial=activity.copy(state=ActivityState.PARTIAL)
        assertFalse(CalibrationPlanning.review(plan,partial,now).usable)
        val removed=activity.copy(sets=activity.sets.filterNot{it.block==Block.MAIN})
        assertFalse(CalibrationPlanning.review(plan,removed,now).usable)
        val readings=ProgramProgress.read(sheet(listOf(removed)),facts(listOf(removed)).journal.input,emptyList(),now)
        assertTrue(readings.all{it.points.isEmpty()})
        assertEquals(plan,session.plan);assertTrue(session.plan.calibration)
        assertTrue(activity.sets.filter{it.block==Block.MAIN}.all{it.rir==4})
    }

    @Test fun aSideVariantKeepsItsProtocolBoundaryAndCannotBecomeABilateralCalibration() {
        val selected=CatalogMatch.find("gainage latéral",pack.exercises)!!.id
        assertEquals("side_plank",selected)
        assertThrows(IllegalArgumentException::class.java){planner.create("side",selected,Load(LoadKind.BODYWEIGHT),Load(LoadKind.BODYWEIGHT),inventory,acknowledged=true)}
        val unknown=ProgramSheet.parse("Programme de musculation ; 20 Wall push-ups ; améliorer mon grip ; améliorer mon cardio",
            LocalDate.of(2026,11,13),pack.exercises)
        val wall=unknown.goals.single{it.exercise=="wall_pushup"}
        assertNull(wall.start);assertEquals(listOf(20.0),wall.targets)
        assertTrue(ProgramReferences.read(unknown,facts().journal.input,emptyList(),now).filter{it.goal.exercise=="wall_pushup"}.all{it.toMeasure})
    }
}
