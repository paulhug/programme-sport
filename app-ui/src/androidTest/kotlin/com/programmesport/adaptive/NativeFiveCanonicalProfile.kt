package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.encodeToString

/** The authenticated demonstration facts used by continuity, matching the existing Five fixture. */
internal object NativeFiveCanonicalProfile {
    val phrases = listOf("Marathon de Paris en 3 h 15 l'an prochain", "Réussir le grand écart",
        "Terminer la Diagonale des Fous dans deux ans", "Tenir une minute en apnée", "Me mettre au kitesurf cet été")
    private const val DAY = 86_400_000L

    /** Writer only. The original D20 fixture must already be authenticated and durably preserved. */
    suspend fun seed(repo: Repository, pack: Pack, now: Long) {
        repo.reset()
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace=390,timeZoneId="UTC",
            weeklyMinutes=(1..7).associateWith {180},windows=listOf("00:00","23:59"))),now)
        pack.equipment.forEach {repo.put("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)),now)}
        listOf(3L,7L,11L).forEach {ago ->
            repo.saveActivity(Activity("SYNTHETIC-demo-run-$ago","run",now-ago*DAY,"UTC",duration=2700,
                distanceM=6000.0,rpe=4.0,sources=listOf(Source(Origin.MANUAL,"SYNTHETIC · réalisé",at=now-ago*DAY))))
        }
        benchmark(repo,pack,"SYNTHETIC-demo-old-10k","run_10k",3600.0,now-150*DAY,
            BenchmarkConditions("route",warmupDose=1,course=BenchmarkCourse("road",true,true,300,390)))
        benchmark(repo,pack,"SYNTHETIC-demo-pronation40","hang_max",40.0,now-DAY,
            BenchmarkConditions("pronation",warmupDose=1))
        val backup=repo.backup()
        check(BenchmarkReducer.journalIssues(backup.entries).isEmpty())
        check(Journal.inspect(Codec.json.encodeToString(backup)).entries==backup.entries)
    }

    /** Real BenchmarkRun/actions, never an orphan TestResult or invented observed capability. */
    suspend fun benchmark(repo:Repository,pack:Pack,id:String,protocolId:String,value:Double,at:Long,
        conditions:BenchmarkConditions) {
        val protocol=pack.tests.single {it.id==protocolId}
        val running=protocol.guided!!.mode.isRun
        val preparationMs=if(running) 1_080_000L else 600_000L
        val created=at-preparationMs
        fun clock(wall:Long)=BenchmarkClock(wall,10_000+wall-created,"SYNTHETIC-demo-boot")
        val run=BenchmarkRun(id,protocol,conditions,created,
            BenchmarkPlanning.warmup(protocol,conditions.warmupDose,conditions.course),
            "SYNTHETIC-recorded-preparation",warmupClock=clock(created))
        repo.startBenchmark(run,repo.current().map {it.id}.toSet())
        suspend fun apply(action:BenchmarkAction)=repo.actBenchmark(action,repo.current().map {it.id}.toSet())
        var elapsed=0L
        run.warmup.forEachIndexed {index,step ->
            elapsed+=(step.seconds?.toLong()?:step.reps?.let {it*3L}?:20L)*1000
            check(elapsed<preparationMs)
            val current=created+elapsed
            apply(BenchmarkAction("$id-w$index",id,BenchmarkActionKind.WARMUP_DONE,clock(current),
                BenchmarkWarmupFact(step.id,current,step.reps,step.seconds,true,step.distanceM)))
        }
        apply(BenchmarkAction("$id-begin",id,BenchmarkActionKind.BEGIN,clock(at)))
        val stop=at+(value*1000).toLong()
        apply(BenchmarkAction("$id-stop",id,BenchmarkActionKind.STOP,clock(stop)))
        apply(BenchmarkAction("$id-save",id,BenchmarkActionKind.SAVE,clock(stop+1000),value=value,seconds=value,
            distanceM=if(running) protocol.guided!!.distanceM else null,respected=true))
    }
}
