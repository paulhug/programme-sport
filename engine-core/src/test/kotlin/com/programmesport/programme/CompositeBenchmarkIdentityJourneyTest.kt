package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeBenchmarkIdentityJourneyTest {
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
    private fun test(id:String,days:Int,value:Double,protocol:String="pullup_max"):TestResult {
        val at=now-days*day
        return TestResult(id,protocol,value,at,true,true,context="standardized",attempt=id,
            version=pack.tests.single{it.id==protocol}.version,
            conditions=BenchmarkConditions("Pronation stricte",WeightContext(80.0,at-1000,false,"mesuré"),warmupDose=1))
    }
    private val scores get()=listOf(test("a",28,6.0),test("b",14,8.0),test("c",0,30.0))
    private fun heads(tests:List<TestResult>):List<Entry> {
        fun entry(kind:String,id:String,payload:String)=Entry("$kind-$id-${AssistantGateway.digest(payload.toByteArray())}",id,kind,now,now,zone.id,payload)
        return listOf(entry("goal",goal.id,Codec.json.encodeToString(goal)),entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id))))+
            tests.map{entry("test",it.id,Codec.json.encodeToString(it))}
    }
    private fun read(tests:List<TestResult>):List<ProgramProgress.Reading> {
        // The canonical current goal is genuine; tests are a separate public reading argument,
        // so duplicate/contradictory aggregation must be admitted conservatively here too.
        val f=AmbitionAdoption.facts(pack,heads(emptyList()),now)
        val c=CanonicalProgramContext.read(goal.id,f,zone)
        assertEquals(6,c.view.sheet.goals.size);assertEquals(goal,c.view.sourceGoal)
        assertEquals(goal.heldPath,c.view.sourceGoal.heldPath)
        return ProgramProgress.read(c.view.sheet,f.journal.input,tests,now,zone=zone)
    }
    private fun pull(readings:List<ProgramProgress.Reading>)=readings.single{it.goal.exercise=="pullup"}
    private fun canonical(entries:List<Entry>):Pair<ProgramProgress.Reading,List<ProgramProgress.Reading>> {
        val f=AmbitionAdoption.facts(pack,entries,now);val c=CanonicalProgramContext.read(goal.id,f,zone)
        assertEquals(6,c.view.sheet.goals.size);assertEquals(goal.heldPath,c.view.sourceGoal.heldPath)
        val result=ProgramProgress.read(c.view.sheet,f.journal.input,f.journal.tests,now,zone=zone)
        return pull(result) to result
    }

    @Test fun validHistoricalTestsAndIdenticalCopiesKeepTheirExactPointsAndConditionalAchievement() {
        val expected=read(scores);val duplicate=read(scores+scores.last())
        assertEquals(expected,duplicate)
        val r=pull(expected)
        assertEquals(listOf(6.0,8.0,30.0),r.points.map{it.value})
        assertTrue(r.forecastFr,r.forecastFr.contains("Cible atteinte selon le dernier repère comparable"))
        assertEquals(listOf("a","b","c"),r.points.map{it.sourceId})
        assertTrue(r.points.all{it.sourceKind=="test" && !it.estimated && it.sourceParentId==null})
        assertTrue(expected.filter{it.goal.exercise!="pullup"}.all{it.points.isEmpty()})
    }

    @Test fun contradictoryValueCannotKeepAChosenFirstCurveReferenceOrAchievement() {
        val native=scores;val contradiction=native.last().copy(value=10.0)
        val original=read(native)
        for(tests in listOf(native+contradiction,listOf(contradiction)+native)) {
            val result=read(tests);val r=pull(result)
            assertEquals(listOf("a","b"),r.points.map{it.sourceId})
            assertEquals("Pas encore de date estimable.",r.forecastFr)
            assertFalse(r.forecastFr.contains("Cible atteinte"))
            val refs=ProgramReferences.fromReadings(result).single{it.goal.exercise=="pullup"}
            assertEquals(8.0,refs.measured!!,0.0);assertEquals(native[1].at,refs.measuredAt)
            assertEquals(original.filter{it.goal.exercise!="pullup"},result.filter{it.goal.exercise!="pullup"})
        }
        assertEquals(30.0,scores.last().value,0.0)
    }

    @Test fun contradictoryProtocolVersionDateAndConditionsAreNotResolvedByInputOrder() {
        val native=scores.last()
        val conflicts=listOf(native.copy(protocol="pushup_max"),native.copy(version="different-version"),
            native.copy(at=now+day),native.copy(conditions=native.conditions!!.copy(description="Autre prise")))
        for(conflict in conflicts)for(tests in listOf(scores+conflict,listOf(conflict)+scores)) {
            val r=pull(read(tests))
            assertEquals(listOf("a","b"),r.points.map{it.sourceId})
            assertEquals("Pas encore de date estimable.",r.forecastFr)
        }
    }

    @Test fun correctionAndTombstoneUseOnlyCurrentHeadsWithoutRetainingTheSupersededAchievement() {
        val original=heads(scores);val previous=original.single{it.kind=="test" && it.entity=="c"}
        val before=canonical(original).first
        assertTrue(before.forecastFr.contains("Cible atteinte"))
        val corrected=previous.copy(id="corrected-test-c",supersedes=previous.id,payload=Codec.json.encodeToString(scores.last().copy(value=4.0)))
        val current=original.map{if(it==previous)corrected else it}
        val (after,all)=canonical(current)
        assertEquals(listOf(6.0,8.0,4.0),after.points.map{it.value})
        assertEquals("Pas encore de date estimable.",after.forecastFr)
        assertEquals(8.0,ProgramReferences.fromReadings(all).single{it.goal.exercise=="pullup"}.measured!!,0.0)
        val (withdrawn,_)=canonical(current.map{if(it==corrected)it.copy(id="withdrawn-test-c",supersedes=corrected.id,deleted=true)else it})
        assertEquals(listOf("a","b"),withdrawn.points.map{it.sourceId});assertEquals("Pas encore de date estimable.",withdrawn.forecastFr)
        assertEquals(30.0,Codec.json.decodeFromString<TestResult>(previous.payload).value,0.0)
    }

    @Test fun allExistingUntimedRepProtocolsRejectContradictoryIdentitiesWithoutLosingValidCopies() {
        val input=Input(emptyList(),emptyList(),emptyList(),emptyList(),Settings())
        for((exercise,protocol) in listOf("pullup" to "pullup_max","pushup" to "pushup_max","dips" to "dips_max")) {
            val sheet=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.REPS,exercise,targets=listOf(25.0),exercise=exercise)),null,null)
            val native=test("native",0,30.0,protocol)
            assertEquals(1,ProgramProgress.read(sheet,input,listOf(native,native),now).single().points.size)
            for(tests in listOf(listOf(native,native.copy(value=10.0)),listOf(native.copy(value=10.0),native)))
                assertTrue(ProgramProgress.read(sheet,input,tests,now).single().points.isEmpty())
        }
    }

    @Test fun source142GoalFactsRemainExactWhileProgramCurveUsesTheSameContradictionRule() {
        val input=Input(emptyList(),emptyList(),emptyList(),emptyList(),Settings())
        val selected=goal.copy(id=goal.id+"-pullup",name="25 tractions",metric="exercise_pullup_reps",unit="répétitions",target=25.0,
            exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS))
        val valid=GoalProgress.analyze(pack,selected,input,scores,emptyList(),now)
        assertEquals(listOf("a","b","c"),valid.facts.map{it.sourceProof!!.id})
        assertTrue(valid.facts.all{it.sourceProof!!.type==GoalFactSourceType.TEST})
        val conflict=scores+scores.last().copy(value=10.0)
        val invalid=GoalProgress.analyze(pack,selected,input,conflict,emptyList(),now)
        assertTrue(invalid.facts.none{it.sourceProof?.id=="c"})
        assertTrue(invalid.dataIssues.any{it.contains("contradictoires")})
        assertTrue(pull(read(conflict)).points.none{it.sourceId=="c"})
        val native=scores.last();assertEquals(GoalFactSource(GoalFactSourceType.TEST,native.id),valid.facts.last().sourceProof)
    }
}
