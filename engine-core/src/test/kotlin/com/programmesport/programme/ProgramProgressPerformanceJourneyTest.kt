package com.programmesport.programme

import com.programmesport.*
import java.time.*
import java.security.MessageDigest
import java.lang.management.ManagementFactory
import org.junit.Assert.*
import org.junit.Test

object ProgressCorpus {
    val pack=ContentPack.load()
    val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    val zone=ZoneId.of("Europe/Paris")
    const val day=86_400_000L
    const val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio ; échéance le 20/03/2027"
    val sheet=ProgramSheet.parse(phrase,Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises)
    val activities:List<Activity> = (0..364 step 2).map { ago ->
        val at=now-ago*day-3_600_000L
        fun sets(exercise:String,n:Int,reps:Int?=null,seconds:Int?=null,load:Load=Load(LoadKind.BODYWEIGHT))=(1..n).map { ordinal ->
            SetResult("SYNTHETIC-set-$ago-$exercise-$ordinal","step-$exercise",exercise,Block.MAIN,ordinal,at+ordinal*1000,
                load,reps=reps,seconds=seconds,rir=if(exercise=="pushup")3 else 2,techniqueOk=true) }
        Activity("SYNTHETIC-activity-$ago","strength",at,if(ago%29==0)"UTC" else zone.id,duration=3600,
            sources=listOf(Source(Origin.MANUAL,"SYNTHETIC guided session","SYNTHETIC-revision-$ago-full",at)),
            sets=sets("bench",4,5,load=Load(LoadKind.BAR_TOTAL,60+(364-ago)*0.025,"bar20",20.0))+
                sets("pullup",4,3+(364-ago)%4)+sets("pushup",1,30+(364-ago)%31,180)+
                sets("dead_hang",3,seconds=20+(364-ago)%7)+
                sets("dead_bug",3,8)+sets("bench",1,5,load=Load(LoadKind.BAR_TOTAL,20.0,"bar20",20.0)).map { it.copy(id=it.id+"-warm",block=Block.WARMUP) },
            state=if(ago/2%13==7)ActivityState.PARTIAL else ActivityState.COMPLETED)
    }+(0..364 step 3).map { ago ->
        Activity("SYNTHETIC-run-$ago","run",now-ago*day-3_600_000L,zone.id,duration=2100,distanceM=5000.0,rpe=4.0,
            sources=listOf(Source(Origin.MEASURED,"SYNTHETIC measured run","SYNTHETIC-run-revision-$ago-full",now-ago*day)),
            activeDuration=1800+(ago%3)*60L,effortContinuity=EffortContinuity.CONTINUOUS)
    }+Activity("SYNTHETIC-intention","strength",now+day,zone.id,duration=3600,sources=emptyList(),state=ActivityState.PLANNED)
    val observations=(0..364).map { ago -> Observation("SYNTHETIC-weight-$ago","weight",84-(364-ago)%7*0.025,"kg",now-ago*day,zone.id,
        Source(if(ago%30==7)Origin.ESTIMATED else Origin.MANUAL,"SYNTHETIC scale","SYNTHETIC-weight-revision-$ago-full",now-ago*day)) }
    val tests=(0..364 step 7).map { ago ->
        val id="SYNTHETIC-test-$ago-full"
        val at=now-ago*day
        TestResult(id,"pullup_max",6.0+(364-ago)/182,at,true,true,context="standardized",
            version=pack.tests.single { it.id=="pullup_max" }.version,attempt=id,
            conditions=BenchmarkConditions("SYNTHETIC standardized grip",bodyWeight=WeightContext(84.0,at-1000,false,"measured"),warmupDose=1))
    }
    fun input(activities:List<Activity> = this.activities)=Input(activities,emptyList(),emptyList(),pack.equipment,Settings(timeZoneId=zone.id))
    data class Variant(val input:Input,val tests:List<TestResult>,val observations:List<Observation>)
    fun variants():Map<String,Variant> {
        fun changeLastSet(convert:(SetResult)->SetResult)=input(activities.map { a -> if(a.id=="SYNTHETIC-activity-0")
            a.copy(corrected=true,sets=a.sets.map { if(it.id=="SYNTHETIC-set-0-bench-4") convert(it) else it }) else a })
        val base=Variant(input(),tests,observations)
        return linkedMapOf(
            "base" to base,
            "corrected-set" to base.copy(input=changeLastSet { it.copy(load=it.load.copy(kg=it.load.kg!!+2.5)) }),
            "deleted-session" to base.copy(input=input(activities.filterNot { it.id=="SYNTHETIC-activity-0" })),
            "corrected-test" to base.copy(tests=tests.map { if(it.id=="SYNTHETIC-test-0-full") it.copy(value=it.value+2) else it }),
            "deleted-observation" to base.copy(observations=observations.filterNot { it.id=="SYNTHETIC-weight-0" }),
            "load-convention" to base.copy(input=changeLastSet { it.copy(load=Load(LoadKind.PAIR,20.0,"db")) }),
            "test-version" to base.copy(tests=tests.map { if(it.id=="SYNTHETIC-test-0-full") it.copy(version=it.version+"-revised") else it }),
            "observation-zone" to base.copy(observations=observations.map { if(it.id=="SYNTHETIC-weight-0")it.copy(zone="America/New_York") else it }),
            "partial-not-credited" to base.copy(input=input(activities+activities.first().copy(id="SYNTHETIC-partial-spike",state=ActivityState.PARTIAL,
                sets=activities.first().sets.map { it.copy(id="partial-"+it.id,load=if(it.exercise=="bench")it.load.copy(kg=500.0)else it.load) })))
        )
    }
    fun digest(readings:List<ProgramProgress.Reading>,references:List<ProgramReferences.Reference>):String =
        MessageDigest.getInstance("SHA-256").digest((readings.toString()+"\n"+references).toByteArray()).joinToString("") { "%02x".format(it) }
}

class CountedList<T>(private val values:List<T>):AbstractList<T>() {
    var reads=0L
    override val size get()=values.size
    override fun get(index:Int):T { reads++;return values[index] }
}

/** Host JVM diagnostics only: no timing assertion and no handset latency claim. */
@Suppress("DEPRECATION")
object ProgressProfileRunner {
    @Volatile private var blackHole:Any?=null
    private fun consume(value:Any):Int { blackHole=value;return System.identityHashCode(value) }
    @JvmStatic fun main(args:Array<String>) {
        val c=ProgressCorpus
        val input=c.input()
        val readings=ProgramProgress.read(c.sheet,input,c.tests,c.now,c.observations,c.zone)
        val refs=ProgramReferences.read(c.sheet,input,c.tests,c.now,c.observations)
        if(args.firstOrNull()=="goldens") {
            for((name,v) in c.variants()) {
                val rows=ProgramProgress.read(c.sheet,v.input,v.tests,c.now,v.observations,c.zone)
                val references=ProgramReferences.read(c.sheet,v.input,v.tests,c.now,v.observations)
                println("GOLDEN $name ${c.digest(rows,references)} ${rows.map { it.points.size }}")
            }
            return
        }
        println("CORPUS goals=${c.sheet.goals.size} activities=${c.activities.size} sets=${c.activities.sumOf { it.sets.size }} tests=${c.tests.size} observations=${c.observations.size} points=${readings.map { it.points.size }} digest=${c.digest(readings,refs)}")
        val bean=ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        if(!bean.isThreadAllocatedMemoryEnabled) bean.isThreadAllocatedMemoryEnabled=true
        var sink=0
        val actions=linkedMapOf<String,()->Any>(
            "parse" to { ProgramSheet.parse(c.phrase,Instant.ofEpochMilli(c.now).atZone(c.zone).toLocalDate(),c.pack.exercises) },
            "progress" to { ProgramProgress.read(c.sheet,input,c.tests,c.now,c.observations,c.zone) },
            "references" to { ProgramReferences.read(c.sheet,input,c.tests,c.now,c.observations) },
            "paired" to { ProgramProgress.read(c.sheet,input,c.tests,c.now,c.observations,c.zone) to ProgramReferences.read(c.sheet,input,c.tests,c.now,c.observations) },
            "page" to { val a=ProgramSheet.parse(c.phrase,Instant.ofEpochMilli(c.now).atZone(c.zone).toLocalDate(),c.pack.exercises)
                val r=ProgramProgress.read(a,input,c.tests,c.now,c.observations,c.zone)
                val b=ProgramSheet.parse(c.phrase,Instant.ofEpochMilli(c.now).atZone(c.zone).toLocalDate(),c.pack.exercises)
                r to ProgramReferences.read(b,input,c.tests,c.now,c.observations) })
        val fromReadings=ProgramReferences::class.java.methods.firstOrNull { it.name=="fromReadings" }
        if(fromReadings!=null) actions["shared-page"]={
            val a=ProgramSheet.parse(c.phrase,Instant.ofEpochMilli(c.now).atZone(c.zone).toLocalDate(),c.pack.exercises)
            val r=ProgramProgress.read(a,input,c.tests,c.now,c.observations,c.zone)
            r to fromReadings.invoke(ProgramReferences,r)
        }
        repeat(200) { sink+=consume(actions.getValue("page")()) }
        repeat(100) { sink+=consume(actions.getValue("paired")()) }
        for((name,action) in actions) {
            repeat(40) { sink+=consume(action()) }
            val samples=(1..15).map {
                val alloc=bean.getThreadAllocatedBytes(Thread.currentThread().id);val cpu=bean.currentThreadCpuTime;val start=System.nanoTime()
                repeat(10) { sink+=consume(action()) }
                Triple((System.nanoTime()-start)/10.0/1e6,(bean.getThreadAllocatedBytes(Thread.currentThread().id)-alloc)/10,(bean.currentThreadCpuTime-cpu)/10.0/1e6)
            }
            println("METRIC $name msMedian=${samples.map { it.first }.sorted()[7]} allocatedBytesMedian=${samples.map { it.second }.sorted()[7]} cpuMsMedian=${samples.map { it.third }.sorted()[7]}")
        }
        val acts=CountedList(c.activities);val tests=CountedList(c.tests);val observations=CountedList(c.observations)
        ProgramProgress.read(c.sheet,c.input(acts),tests,c.now,observations,c.zone)
        ProgramReferences.read(c.sheet,c.input(acts),tests,c.now,observations)
        val catalog=CountedList(c.pack.exercises)
        ProgramSheet.parse(c.phrase,Instant.ofEpochMilli(c.now).atZone(c.zone).toLocalDate(),catalog)
        if(fromReadings!=null) {
            val a=CountedList(c.activities);val t=CountedList(c.tests);val o=CountedList(c.observations)
            val r=ProgramProgress.read(c.sheet,c.input(a),t,c.now,o,c.zone)
            fromReadings.invoke(ProgramReferences,r)
            println("SCANS shared activities=${a.reads} tests=${t.reads} observations=${o.reads}")
        }
        println("CATALOG scans=${catalog.reads} exercises=${catalog.size}")
        println("SCANS paired activities=${acts.reads} tests=${tests.reads} observations=${observations.reads} sink=$sink")
    }
}

/** Full-result SHA-256 goldens were captured from the original validated 626-test engine.
 * They include every point, number, source identity, convention, date and explanation. */
class ProgramProgressPerformanceJourneyTest {
    private val expected=linkedMapOf(
        "base" to "a3e6c160ef4a7e37adf9c6f3ff9053c38cd380f1d44cfecef76812742594eafe",
        "corrected-set" to "4a3a7f41edd53681490b764958d0e4f76f6b1302eb327532689275d5cd412620",
        "deleted-session" to "3649e4c43976cf95dbcf424391f501dbd3841025f3884b7b7638638fd0ee9769",
        "corrected-test" to "2567786ff2754cd09fedc03c85958c07d84e0376a04fcd76d5bba8ef31ac9fec",
        "deleted-observation" to "648905fb139a5641c5c905278f1f689c5510bdf1f44736ffa490243dcafa6f29",
        "load-convention" to "c0113f2675eee2a52c02d0ace4312eb121a5048cd3a78cb2d438b530adb2ee06",
        "test-version" to "4560633b2b3ea3a91d761e967975488ee36bb8ca9801fadb522ec997a2765444",
        "observation-zone" to "e92022fe439e42d40eb8085cb17a1ef5f6978cf551a897b9e14a9d2c06b4d845",
        "partial-not-credited" to "a3e6c160ef4a7e37adf9c6f3ff9053c38cd380f1d44cfecef76812742594eafe")

    @Test fun oneYearAndItsCorrectionsKeepTheCompleteOriginalResultsWithoutCrossRequestMemoization() {
        val c=ProgressCorpus
        assertEquals(6,c.sheet.goals.size)
        for((name,v) in c.variants()) {
            val before=v.toString()
            val rows=ProgramProgress.read(c.sheet,v.input,v.tests,c.now,v.observations,c.zone)
            val refs=ProgramReferences.read(c.sheet,v.input,v.tests,c.now,v.observations)
            assertEquals(name,expected.getValue(name),c.digest(rows,refs))
            assertEquals(name,refs,ProgramReferences.fromReadings(rows))
            assertEquals(name,before,v.toString())
        }
        val fresh=ProgramProgress.read(c.sheet,c.input(),c.tests,c.now,c.observations,c.zone)
        assertEquals(expected.getValue("base"),c.digest(fresh,ProgramReferences.fromReadings(fresh)))
    }

    @Test fun sharedViewsReadTheJournalOnceAndKeepOldPointsWhilePartialSpikesStayUncredited() {
        val c=ProgressCorpus
        val activities=CountedList(c.activities);val tests=CountedList(c.tests);val observations=CountedList(c.observations)
        val rows=ProgramProgress.read(c.sheet,c.input(activities),tests,c.now,observations,c.zone)
        val refs=ProgramReferences.fromReadings(rows)
        assertEquals(expected.getValue("base"),c.digest(rows,refs))
        assertEquals(c.activities.size.toLong(),activities.reads)
        assertEquals(c.tests.size.toLong(),tests.reads)
        assertEquals(c.observations.size.toLong(),observations.reads)
        assertEquals(listOf(169,222,169,169,353,0),rows.map { it.points.size })
        assertTrue(rows.filter { it.points.isNotEmpty() }.all { it.points.first().at<=c.now-364*c.day })
        val removed=c.variants().getValue("deleted-session")
        assertTrue(ProgramProgress.read(c.sheet,removed.input,removed.tests,c.now,removed.observations,c.zone)
            .all { r -> r.points.none { it.sourceParentId=="SYNTHETIC-activity-0" } })
        val partial=c.variants().getValue("partial-not-credited")
        assertTrue(ProgramProgress.read(c.sheet,partial.input,partial.tests,c.now,partial.observations,c.zone)
            .all { r -> r.points.none { it.sourceId.startsWith("partial-") } })
    }
}
