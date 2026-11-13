package com.programmesport

import java.time.Instant

/** D51 facts only: no session totals, speed integration, estimated distance or scoring. */
data class BenchmarkHealthSession(val id:String,val source:String,val from:Instant,val until:Instant,val running:Boolean)
data class BenchmarkHealthDistance(val id:String,val source:String,val from:Instant,val until:Instant,val metres:Double)
data class BenchmarkHealthWindow(val from:Instant,val until:Instant)
data class BenchmarkHealthProposal(
    val runId:String,val source:String,val sessionId:String,val distanceRecordIds:List<String>,
    val window:BenchmarkHealthWindow,val distanceM:Double,val heartRate:Int?=null,val watchDeclared:Boolean=false,
) { override fun toString()="BenchmarkHealthProposal(REDACTED)" }
enum class BenchmarkHealthState { WAITING, PROPOSED, INSUFFICIENT, ACCESS_REQUIRED, UNAVAILABLE, PRESERVED }
data class BenchmarkHealthReading(val state:BenchmarkHealthState,val message:String,val proposal:BenchmarkHealthProposal?=null) {
    override fun toString()="BenchmarkHealthReading(state=$state)"
}

object BenchmarkHealthMeasures {
    const val ASSOCIATION_TOLERANCE_MS=120_000L
    const val MAX_CLOCK_SKEW_MS=2_000L
    const val WAITING="Ta montre n'a pas encore transmis cette course. Elle apparaîtra ici dès que Samsung Health l'aura partagée."
    fun window(run:BenchmarkRun):BenchmarkHealthWindow? {
        val guided=run.protocol.guided ?: return null
        if(guided.mode !in setOf(BenchmarkMode.RUN_DISTANCE,BenchmarkMode.RUN_TIME) ||
            run.stage!=BenchmarkStage.REVIEW || run.result!=null || run.interrupted || !run.clockReliable)return null
        val start=run.effortClock ?: return null
        val end=run.effortEndClock ?: return null
        val elapsed=run.elapsedMs ?: return null
        if(start.wall<0 || end.wall<start.wall || start.boot.isBlank() || start.boot=="unknown" ||
            start.boot!=end.boot || end.mono<start.mono || end.mono-start.mono!=elapsed || elapsed !in 1..86_400_000L ||
            kotlin.math.abs((end.wall-start.wall)-elapsed)>MAX_CLOCK_SKEW_MS)return null
        val duration=if(guided.mode==BenchmarkMode.RUN_DISTANCE)guided.capSeconds?.toLong()?.times(1_000) ?: return null else elapsed
        if(duration<=0 || duration>elapsed || start.wall>Long.MAX_VALUE-duration)return null
        return BenchmarkHealthWindow(Instant.ofEpochMilli(start.wall),Instant.ofEpochMilli(start.wall+duration))
    }
    fun assess(run:BenchmarkRun,sessions:List<BenchmarkHealthSession>,distances:List<BenchmarkHealthDistance>):BenchmarkHealthReading {
        if(run.result!=null)return BenchmarkHealthReading(BenchmarkHealthState.PRESERVED,"Ton résultat enregistré ou corrigé reste inchangé.")
        val window=window(run) ?: return BenchmarkHealthReading(BenchmarkHealthState.INSUFFICIENT,
            "L'intervalle chronométré n'est pas suffisamment établi. La saisie manuelle reste disponible.")
        val matches=sessions.filter {it.running && it.id.isNotBlank() && it.source.isNotBlank() && it.from<it.until &&
            it.from<=window.from.plusMillis(ASSOCIATION_TOLERANCE_MS) && it.until>=window.until.minusMillis(ASSOCIATION_TOLERANCE_MS)}.distinct()
        if(matches.isEmpty())return BenchmarkHealthReading(BenchmarkHealthState.WAITING,WAITING)
        if(matches.size!=1)return BenchmarkHealthReading(BenchmarkHealthState.INSUFFICIENT,
            "Plusieurs courses correspondent à ce moment. Saisis ton résultat, ou garde une seule course pour cette période.")
        val session=matches.single()
        // A tolerated session association never moves the exact measurement window.
        val inside=distances.filter {it.source==session.source && it.from>=window.from && it.until<=window.until}.distinct()
            .sortedWith(compareBy<BenchmarkHealthDistance>{it.from}.thenBy {it.until})
        var cursor=window.from
        var total=0.0
        val ids=mutableSetOf<String>()
        for(row in inside) {
            if(row.id.isBlank() || !ids.add(row.id) || row.from!=cursor || row.until<=row.from ||
                !row.metres.isFinite() || row.metres<0)return insufficient()
            total+=row.metres
            if(!total.isFinite() || total>RunningBenchmark.MAX_DISTANCE)return insufficient()
            cursor=row.until
        }
        if(inside.isEmpty() || cursor!=window.until)return insufficient()
        return BenchmarkHealthReading(BenchmarkHealthState.PROPOSED,"Distance mesurée sur l'intervalle du test, à confirmer.",
            BenchmarkHealthProposal(run.id,session.source,session.id,inside.map {it.id},window,total))
    }
    private fun insufficient()=BenchmarkHealthReading(BenchmarkHealthState.INSUFFICIENT,
        "La distance exacte du test n'est pas déterminable avec les données reçues. Aucun total de course plus longue n'est repris.")
}
