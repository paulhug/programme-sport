package com.programmesport

import com.programmesport.programme.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class ExerciseSourceTimeContinuityJourneyTest {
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
    private val load=Load(LoadKind.BAR_TOTAL,60.0,"bar20",20.0)
    private val target=Step("bench-work","bench",Block.MAIN,2,reps=10,load=load,rest=90,tempo="2/0/1",rir=3,instruction="Travail",purpose="Réalisation comparable")
    private val inventory=Equipment("bar20","Barre",LoadKind.BAR_TOTAL,listOf(60.0,62.5,65.0),20.0,confirmed=true)
    private fun activity(id:String,days:Int,step:Step=target)=Activity(id,"strength",now-days*day,zone.id,
        sources=listOf(Source(Origin.MANUAL,"Saisie synthétique",id,now-days*day)),targets=listOf(step),
        sets=(1..step.sets).map{n->SetResult("$id-set-$n",step.id,step.exercise,step.block,n,now-days*day+n*1000,
            step.load,reps=step.reps,rir=3,techniqueOk=true,perSide=step.perSide)})
    private val pair get()=listOf(activity("a",4),activity("b",1))
    private fun advise(history:List<Activity>,step:Step=target,gear:Equipment=inventory)=Progression.advise(step,history,gear,now,false,pack.policy)
    private fun exposure(history:List<Activity>)=ExerciseProgress.exposures(history,"bench",now)
    private fun entry(value:Activity,id:String=value.id,deleted:Boolean=false)=Entry(id,value.id,"activity",value.at,now,zone.id,Codec.json.encodeToString(value),deleted=deleted)
    private fun snapshot(rows:List<Entry>):SportJournalSnapshot {
        val entries=rows+Entry("goal-head",goal.id,"goal",goal.created,now,zone.id,Codec.json.encodeToString(goal))
        val facts=AmbitionAdoption.facts(pack,entries,now);val context=CanonicalProgramContext.read(goal.id,facts,zone)
        assertEquals(6,context.view.sheet.goals.size);assertEquals(goal,context.view.sourceGoal)
        assertEquals(goal.heldPath,context.view.sourceGoal.heldPath)
        return SportJournalSnapshot.fromCurrent(pack,entries)
    }
    private fun goalAnalysis(history:List<Activity>):GoalAnalysis {
        val axis=goal.copy(id=goal.id+"-bench",name="Développé couché",target=62.5,metric="exercise_bench_load",unit="kg",
            exerciseTarget=ExerciseGoalSpec("bench",GoalMeasure.LOAD,load=load,reps=10))
        return GoalProgress.analyze(pack,axis,Input(history,emptyList(),emptyList(),emptyList(),Settings()),emptyList(),emptyList(),now)
    }

    @Test fun setsBeforeBothParentStartsCannotSupplyTwoSuccessesOrAnIncrease() {
        val invalid=pair.map{it.copy(sets=it.sets.map{s->s.copy(at=it.at-1000)})}
        val canonical=snapshot(invalid.map(::entry))
        assertEquals(invalid,canonical.input.activities)
        assertTrue(goalAnalysis(invalid).facts.isEmpty()) // source142 already enforces the parent boundary
        assertTrue(exposure(invalid).isEmpty())
        assertFalse(advise(invalid).changed);assertEquals(load,advise(invalid).load)
        val valid=advise(pair)
        assertTrue(valid.changed);assertEquals(62.5,valid.load.kg!!,0.0)
        assertEquals(listOf("a","b"),valid.evidence)
    }

    @Test fun aDateCorrectionCannotBorrowTheEarlierRowsAsItsSecondSuccessfulSession() {
        val original=pair
        for(index in original.indices) {
            val changed=original.mapIndexed{i,a->if(i==index)a.copy(at=a.sets.maxOf{it.at}+1,corrected=true)else a}
            val canonical=snapshot(changed.map(::entry))
            assertEquals(1,exposure(canonical.input.activities).size)
            assertFalse(advise(canonical.input.activities).changed)
            assertEquals(load,advise(canonical.input.activities).load)
            assertEquals(1,goalAnalysis(changed).facts.size)
        }
        assertEquals(original,pair)
    }

    @Test fun invalidParentTimeCannotCreateThreeExposuresForTheDescriptiveMedian() {
        val invalid=(1..3).map{activity("invalid-$it",it).let{a->a.copy(sets=a.sets.map{s->s.copy(at=a.at-1)})}}
        val rows=exposure(invalid)
        assertTrue(rows.isEmpty());assertNull(ExerciseProgress.recentMedian(rows){it.totalReps?.toDouble()})
        val valid=(1..3).map{activity("valid-$it",it)}
        assertEquals(20.0 to 3,ExerciseProgress.recentMedian(exposure(valid)){it.totalReps?.toDouble()})
    }

    @Test fun currentHeadsCorrectionRepairAndWithdrawalRecomputeWithoutDoubleCountingTheOldRevision() {
        val original=pair;val before=original.map(::entry);val old=before.last()
        assertTrue(advise(snapshot(before).input.activities).changed)
        val wrongDate=original.last().copy(at=original.last().sets.last().at+1,corrected=true)
        val corrected=entry(wrongDate,"corrected-date").copy(supersedes=old.id)
        val after=before.dropLast(1)+corrected
        assertFalse(advise(snapshot(after).input.activities).changed)
        val repaired=entry(original.last().copy(corrected=true),"repaired-date").copy(supersedes=corrected.id)
        val current=snapshot(after.dropLast(1)+repaired)
        val advice=advise(current.input.activities)
        assertTrue(advice.changed);assertEquals(listOf("a","b"),advice.evidence)
        assertEquals(2,exposure(current.input.activities).size)
        val facts=goalAnalysis(current.input.activities).facts
        assertTrue(facts.all{it.sourceProof?.type==GoalFactSourceType.SET && it.sourceProof!!.parentId in setOf("a","b")})
        val removed=snapshot(after.dropLast(1)+repaired.copy(id="removed",supersedes=repaired.id,deleted=true))
        assertFalse(advise(removed.input.activities).changed);assertEquals(1,exposure(removed.input.activities).size)
        assertEquals(original.last(),Codec.json.decodeFromString<Activity>(old.payload))
    }

    @Test fun validPerHandFractionalLoadsAndSideConventionsStayExactAndSeparate() {
        val pairLoad=Load(LoadKind.PAIR,45.125,"dbpair")
        val step=target.copy(load=pairLoad,perSide=true)
        val gear=Equipment("dbpair","Paire",LoadKind.PAIR,listOf(45.125,47.0625,50.5),confirmed=true)
        val history=listOf(activity("a",4,step),activity("b",1,step))
        val advice=advise(history,step,gear)
        assertTrue(advice.changed);assertEquals(47.0625,advice.load.kg!!,0.0)
        assertEquals(LoadKind.PAIR,advice.load.kind);assertEquals("dbpair",advice.load.equipment)
        for(changed in listOf(step.copy(perSide=false),step.copy(load=pairLoad.copy(equipment="other")),
            step.copy(load=Load(LoadKind.BAR_TOTAL,45.125,"bar20",20.0)))) {
            assertFalse(advise(listOf(activity("a",4,changed),history.last()),step,gear).changed)
        }
        assertEquals(45.125,history.last().sets.single{it.ordinal==1}.load.kg!!,0.0)
    }

    @Test fun preparationPrescriptionUnknownEffortPartialAndFutureRemainFactsWithoutAutomaticLoadCredit() {
        val noWork=pair.map{it.copy(sets=emptyList())}
        val warm=pair.map{it.copy(sets=it.sets.map{s->s.copy(block=Block.WARMUP)})}
        assertTrue(exposure(noWork).isEmpty());assertTrue(exposure(warm).isEmpty())
        assertFalse(advise(noWork).changed);assertFalse(advise(warm).changed)
        for(last in listOf(pair.last().copy(state=ActivityState.PARTIAL),
            pair.last().copy(sets=pair.last().sets.map{it.copy(rir=null)}),
            pair.last().copy(sets=pair.last().sets.map{it.copy(techniqueOk=null)}),
            pair.last().copy(at=now+day)))
            assertFalse(advise(listOf(pair.first(),last)).changed)
        for(kind in listOf(LoadKind.BODYWEIGHT,LoadKind.BAND,LoadKind.EQUIPMENT_UNKNOWN)) {
            val step=target.copy(load=Load(kind))
            assertFalse(advise(listOf(activity("a",4,step),activity("b",1,step)),step).changed)
        }
    }
}
