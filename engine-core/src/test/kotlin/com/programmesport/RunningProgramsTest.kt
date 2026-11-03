package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class RunningProgramsTest {
    private val pack=ContentPack.load()
    private val now=1800000000000L
    private fun protocol(id:String)=pack.tests.first{it.id==id}
    private fun goal(p:TestProtocol,target:Double?=null,priority:Double=1.0)=Goal("g-${p.id}",p.name,"run",p.metric,target,RunningGoals.unit(p),priority,null,GoalStatus.ACTIVE,now-10000,now-10000)
    private fun input(goal:Goal,activities:List<Activity> = emptyList(),settings:Settings=Settings(easyPace=390),pain:List<Pain> = emptyList())=Input(activities,listOf(goal),pain,pack.equipment,settings)
    private fun result(p:TestProtocol,value:Double,id:String="result-${p.id}"):TestResult {
        val shuttle=if(p.guided!!.mode==BenchmarkMode.SHUTTLE) ShuttleBenchmark.result(value.toInt()) else null
        return TestResult(id,p.id,value,now-3600000,true,true,audio=shuttle?.let{ShuttleBenchmark.VERSION},context="standardized",version=p.version,attempt=id,
            conditions=BenchmarkConditions("Piste mesurée",warmupDose=1,course=BenchmarkCourse("track",true,true,300,420),sound=shuttle!=null,audioVersion=shuttle?.let{ShuttleBenchmark.VERSION}),
            seconds=when(p.guided!!.mode){BenchmarkMode.RUN_TIME->value;BenchmarkMode.RUN_DISTANCE->720.0;else->600.0},
            distanceM=when(p.guided!!.mode){BenchmarkMode.RUN_TIME->p.guided!!.distanceM;BenchmarkMode.RUN_DISTANCE->value;else->shuttle!!.total*20.0},lowerIsBetter=p.guided!!.mode==BenchmarkMode.RUN_TIME,shuttle=shuttle)
    }

    @Test fun MissingFactsExplainWhyNoSessionIsOfferedWithoutInventingDefaults() {
        val empty=RunningPrograms.build(pack,Input(emptyList(),emptyList(),emptyList(),pack.equipment,Settings()),emptyList(),now)
        assertTrue(empty.plans.isEmpty());assertTrue(empty.blockers.any{it.contains("objectif")});assertTrue(empty.blockers.any{it.contains("allure")})
        val p=protocol("run_5k");val noPace=RunningPrograms.build(pack,input(goal(p),settings=Settings()),emptyList(),now)
        assertTrue(noPace.plans.isEmpty());assertTrue(noPace.blockers.any{it.contains("allure")})
    }

    @Test fun EasySessionKeepsTheLastEasyDurationAndIncludesWarmupCoreMobilityAndCooldown() {
        val p=protocol("run_10k")
        val run=Activity("a","run",now-2*86400000,"UTC",duration=2700,distanceM=6000.0,rpe=4.0,sources=emptyList())
        val report=RunningPrograms.build(pack,input(goal(p),listOf(run)),emptyList(),now)
        val easy=report.plans.first{it.id.startsWith("custom-running-easy")}
        assertEquals(2700,easy.steps.filter{it.exercise=="run"}.sumOf{it.seconds!! * it.sets})
        assertTrue(easy.steps.map{it.block}.containsAll(listOf(Block.WARMUP,Block.MAIN,Block.CORE,Block.MOBILITY,Block.COOLDOWN)))
        assertTrue(Validator(pack).errors(easy,pack.equipment).isEmpty())
        assertTrue(report.plans.any{it.id.startsWith("custom-running-support")})
    }

    @Test fun EveryRunningGoalGetsSpecificWorkOnlyFromItsOwnStandardizedResult() {
        val protocols=RunningGoals.protocols(pack)
        assertEquals(10,protocols.size)
        for(p in protocols) {
            val value=when(p.guided!!.mode){BenchmarkMode.RUN_TIME->1800.0;BenchmarkMode.RUN_DISTANCE->2500.0;BenchmarkMode.SHUTTLE->100.0;else->error("mode")}
            val r=result(p,value)
            val report=RunningPrograms.build(pack,input(goal(p,1.0)),listOf(r),now)
            val specific=report.plans.single{it.id.startsWith("custom-running-specific")}
            val main=specific.steps.single{it.block==Block.MAIN}
            assertTrue(p.id,main.hard);assertNotNull(main.paceLow);assertEquals(r,report.reference)
            assertTrue(Validator(pack).errors(specific,pack.equipment).isEmpty())
            val changedTarget=RunningPrograms.build(pack,input(goal(p,99999.0)),listOf(r),now).plans.single{it.id==specific.id}
            assertEquals(main,changedTarget.steps.single{it.block==Block.MAIN})
            assertTrue(RunningPrograms.build(pack,input(goal(p)),listOf(r.copy(context="free")),now).plans.none{it.id.startsWith("custom-running-specific")})
        }
    }

    @Test fun DistancesHaveDistinctDosesAndLucLegerUsesMeasuredFortyMetreRepeatsWithoutAFalseScore() {
        fun main(id:String,value:Double)=RunningPrograms.build(pack,input(goal(protocol(id))),listOf(result(protocol(id),value)),now).plans.single{it.id.startsWith("custom-running-specific")}.steps.single{it.block==Block.MAIN}
        assertEquals(6,main("run_5k",1200.0).sets);assertEquals(120,main("run_5k",1200.0).seconds)
        assertEquals(5,main("run_21k",7200.0).sets);assertEquals(180,main("run_21k",7200.0).seconds)
        assertEquals(4,main("run_42k",14400.0).sets);assertEquals(300,main("run_42k",14400.0).seconds)
        val ll=main("leger_20m",100.0);assertEquals(6,ll.sets);assertEquals(40.0,ll.distanceM!!,0.0);assertNull(ll.seconds)
    }

    @Test fun RestLiveAvailabilityPainAndFatiguePreventNewWorkWithoutCreatingDebt() {
        val p=protocol("cooper_720");val g=goal(p);val r=result(p,2500.0)
        fun blocked(i:Input)=RunningPrograms.build(pack,i,listOf(r),now).plans.isEmpty()
        assertTrue(blocked(input(g).copy(declined=true)))
        assertTrue(blocked(input(g).copy(live=true)))
        assertTrue(blocked(input(g,settings=Settings(easyPace=390,availability=mapOf("run" to "paused")))))
        assertTrue(blocked(input(g,pain=listOf(Pain("p","adducteurs","gauche",3,now-1,"effort",setOf("zone"))))))
        assertEquals(1,input(g).goals.size);assertTrue(input(g).decisions.isEmpty())
    }

    @Test fun HighestPriorityGoalIsDefaultButAnExplicitChoiceIsStable() {
        val a=goal(protocol("run_5k"),priority=.5);val b=goal(protocol("run_42k"),priority=1.5)
        val i=Input(emptyList(),listOf(a,b),emptyList(),pack.equipment,Settings(easyPace=390))
        assertEquals(b.id,RunningPrograms.build(pack,i,emptyList(),now).goal!!.id)
        assertEquals(a.id,RunningPrograms.build(pack,i,emptyList(),now,a.id).goal!!.id)
    }
}
