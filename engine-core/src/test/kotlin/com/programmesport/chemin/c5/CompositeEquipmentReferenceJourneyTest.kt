package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeEquipmentReferenceJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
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
    private fun measured(load:Load=Load(LoadKind.BAR_TOTAL,60.0,"bar20",20.0)) = Activity("measured","strength",now-day,zone.id,
        sources=emptyList(),sets=listOf(SetResult("measured-set","bench-work","bench",Block.MAIN,1,now-day+1000,
            load,reps=5,rir=3,techniqueOk=true)))
    private fun project(gear:Equipment,activities:List<Activity> = emptyList(),sourceGoal:Goal=goal):Pair<com.programmesport.chemin.c4.PathProject,com.programmesport.chemin.c4.PathFacts> {
        fun entry(kind:String,id:String,payload:String)=Entry("head-$kind-$id-${AssistantGateway.digest(payload.toByteArray())}",id,kind,now,now,zone.id,payload)
        val settings=Settings(timeZoneId=zone.id,easyPace=null,coachMaxMinutes=180,
            weeklyMinutes=(1..7).associateWith{180},windows=listOf("00:00","23:59"))
        val inventory=pack.equipment.map{if(it.id==gear.id)gear else it.copy(confirmed=true)}
        val heads=listOf(entry("goal",sourceGoal.id,Codec.json.encodeToString(sourceGoal)),entry("settings","preferences",Codec.json.encodeToString(settings)))+
            inventory.map{entry("equipment",it.id,Codec.json.encodeToString(it))}+
            activities.map{entry("activity",it.id,Codec.json.encodeToString(it))}
        val f=AmbitionAdoption.facts(pack,heads,now);val c=CanonicalProgramContext.read(sourceGoal.id,f,zone)
        assertEquals(6,c.view.sheet.goals.size)
        assertEquals(listOf(140.0),c.view.sheet.goals.single{it.exercise=="bench"}.targets)
        assertEquals(listOf(25.0),c.view.sheet.goals.single{it.exercise=="pullup"}.targets)
        val push=c.view.sheet.goals.single{it.exercise=="pushup"}
        assertEquals(listOf(100.0),push.targets);assertEquals(180,push.windowSeconds)
        assertEquals(sourceGoal,c.view.sourceGoal)
        assertEquals(sourceGoal.heldPath,c.view.sourceGoal.heldPath)
        assertTrue(c.view.sourceGoal.notes!!.startsWith(AmbitionAdoption.NOTES_PREFIX))
        val projected=CanonicalProgramContext.project(c,f)
        assertTrue(projected.capacities.states.filter{it.selection.capacityId=="muscle.grip_endurance"}.all{it.value==null})
        val progress=ProgramProgress.read(c.view.sheet,f.journal.input,f.journal.tests,now,zone=zone)
        assertTrue("One bench result never measures the other five goals",progress.filter{it.goal.exercise!="bench"}.all{it.points.isEmpty()})
        return projected to f
    }
    private fun bench(p:com.programmesport.chemin.c4.PathProject)=p.sessions.flatMap{it.plan.steps}.first{it.exercise=="bench" && it.block==Block.MAIN}

    @Test fun currentFractionalPaletteBoundsTheIndicativeWorkWithoutInventingAPrescribedOrActualLoad() {
        val (p,f)=project(bar,listOf(measured()))
        val step=bench(p)
        assertTrue(step.instruction,step.instruction.contains("42.125"))
        assertFalse(step.instruction,step.instruction.contains("52.5 kg"))
        assertEquals(LoadKind.EQUIPMENT_UNKNOWN,step.load.kind);assertNull(step.load.kg)
        assertEquals(bar,f.journal.input.equipment.single{it.id==bar.id})
        assertTrue(p.measurementProtocolIds.contains("hang_max"))
    }

    @Test fun removingTheOldWorkPaletteDoesNotKeepRecommendingItsUnavailableLoad() {
        val (before,_)=project(bar,listOf(measured()))
        val changed=bar.copy(values=listOf(20.0,37.0625,60.0))
        val (after,f)=project(changed,listOf(measured()))
        assertNotEquals(before.canonicalRevision,after.canonicalRevision)
        assertTrue(bench(before).instruction.contains("42.125"))
        assertTrue(bench(after).instruction,bench(after).instruction.contains("37.0625"))
        assertFalse(bench(after).instruction.contains("42.125"))
        assertEquals(measured(),f.journal.input.activities.single())
    }

    @Test fun aChangedTareNeverReinterpretsTheOldMaximumOrTheDeclaredLevelInTheNewConvention() {
        val edited=bar.copy(tare=15.0,values=listOf(15.0,37.0625,60.0))
        val (p,f)=project(edited,listOf(measured()))
        val step=bench(p)
        assertEquals(LoadKind.EQUIPMENT_UNKNOWN,step.load.kind)
        assertTrue(p.sessions.first{step in it.plan.steps}.plan.calibration)
        assertFalse(step.instruction,step.instruction.contains("maximum" ) && step.instruction.contains("75 %"))
        val explanations=p.coverage.flatMap{it.reasonsFr}
        assertTrue(explanations.toString(),explanations.any{it.contains("convention",true)})
        assertEquals(20.0,f.journal.input.activities.single().sets.single().load.tare!!,0.0)
    }

    @Test fun machineDisplayAndUnknownTareNeverBecomeBarTotalsAndBandsNeverAcquireKilograms() {
        val machine=bar.copy(kind=LoadKind.MACHINE,tare=null,values=listOf(7.125,20.0,60.0))
        val fact=measured(Load(LoadKind.MACHINE,20.0,"bar20"))
        val (p,_)=project(machine,listOf(fact))
        assertTrue(bench(p).instruction,bench(p).instruction.contains("7.125 kg affichés sur la machine"))
        assertFalse(bench(p).instruction.contains("barre comprise"))
        for(gear in listOf(bar.copy(kind=LoadKind.BAND,tare=null,values=emptyList(),bands=listOf("jaune","rouge")),
            bar.copy(kind=LoadKind.ADDED_UNKNOWN_TARE,tare=null,values=listOf(0.0,7.125,20.0)))) {
            val (unknown,_)=project(gear,listOf(measured()))
            val step=bench(unknown)
            assertNull(step.load.kg)
            assertTrue(unknown.sessions.first{step in it.plan.steps}.plan.calibration)
            assertFalse(step.instruction.contains("75 %"))
        }
    }

    @Test fun rangesWithoutGraduationsAndUnconfirmedEquipmentDoNotInventAWorkPalette() {
        val ranged=bar.copy(values=emptyList(),minKg=20.0,maxKg=80.0)
        val (p,_)=project(ranged,listOf(measured()))
        val step=bench(p)
        assertTrue(step.instruction,step.instruction.contains("théorique"))
        assertTrue(step.instruction,step.instruction.contains("Paliers du matériel inconnus"))
        assertNull(step.load.kg)
        val (missing,_)=project(bar.copy(confirmed=false),listOf(measured()))
        assertFalse(missing.sessions.flatMap{it.plan.steps}.any{it.exercise=="bench" && it.block==Block.MAIN})
    }
    @Test fun anAmbitiousTargetNeverSuppliesAnUnknownCurrentLoad() {
        val text=phrase.replace("(actuellement 60 kg)","")
        val declared=goal.copy(name=text,ambitionConfiguration=AmbitionProtocols.configure(text,pack,emptyList()))
        val (p,_)=project(bar,sourceGoal=declared)
        val step=bench(p)
        assertNull(step.load.kg)
        assertTrue(p.sessions.first{step in it.plan.steps}.plan.calibration)
        assertFalse(step.instruction.contains("75 %"))
    }

    @Test fun noAvailableLowerStepRequiresAMeasurementInsteadOfRoundingUpToTheOnlyHeavyPalette() {
        val (p,_)=project(bar.copy(values=listOf(60.0,80.0)),listOf(measured()))
        val step=bench(p)
        assertNull(step.load.kg)
        val plan=p.sessions.first{step in it.plan.steps}.plan
        assertTrue(plan.calibration)
        assertTrue(plan.reasons.toString(),plan.reasons.any{it.contains("Aucun palier")})
        assertFalse(step.instruction.contains("75 %"))
    }

}
