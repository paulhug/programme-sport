package com.programmesport.healtharchive

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import kotlinx.serialization.json.*

/** Structured, bounded input for local analysis. Never consumes human display strings or SQL.
 * No cross-effort physiological comparison without an observed speed and explicit activity class. */
object EpisodeEvidenceQuery {
    const val VERSION="episode-evidence-query-3"
    fun points(episodes:List<HealthEpisode>):List<ComparableHealthPoint> {
        require(episodes.size<=10_000)
        return episodes.flatMap { e->
            if(e.identityCandidates.isNotEmpty() || e.activityCorrectionConflict || e.sourceTimeIssues.isNotEmpty())return@flatMap emptyList()
            if(e.kind==HealthEpisodeKind.SLEEP) {
                val sleep=HealthEpisodes.sleep(e)
                // A partial night cannot be turned into a short night's sleep for a trend.
                if(sleep.coveredSeconds!=sleep.windowSeconds || sleep.asleepSeconds==null)return@flatMap emptyList()
                val selected=e.seeds.singleOrNull { it.revision==sleep.phases.firstOrNull()?.revision }
                    ?: return@flatMap emptyList()
                val raw=selected.raw
                val method=MeasurementComparability.key(raw.key,raw.provenance,raw.mapperVersion,sleep.rule)
                return@flatMap listOf(ComparableHealthPoint(e.id,e.start,"sleep_duration",sleep.asleepSeconds,"s",
                    "sleep:complete-stages:$method",sleep.phases.map { it.revision }.distinct(),e.confidence,true))
            }
            val values=e.canonicalMetrics.filter { !it.conflicting }.mapNotNull { r->r.canonical?.let { r.metric to it } }.toMap()
            val speed=values["speed"]?.evidence?.takeIf { it.normalizedUnit=="m/s" }?.normalizedValue?.takeIf { it>BigDecimal.ZERO }
                ?: return@flatMap emptyList()
            val classifications=e.personalActivity?.let { listOf("PERSONAL:${it.name}") } ?: e.seeds.map { r->
                val f=r.raw.fields
                if(r.raw.key.type=="ExerciseType") (f["EXERCISE_TYPE"] as? JsonPrimitive)?.contentOrNull
                else (f["exerciseType"] as? JsonPrimitive)?.contentOrNull?.let { code->when(code) { "56"->"RUNNING";"57"->"TREADMILL";"8"->"BIKING";"9"->"STATIONARY_BIKING";"79"->"WALKING";"37"->"HIKING";else->"HC:$code" } }
            }.distinct()
            if(classifications.size!=1 || classifications.single()==null)return@flatMap emptyList()
            val speedBin=speed.divide(BigDecimal("0.5"),0,RoundingMode.HALF_UP).multiply(BigDecimal("0.5"))
            val durationBin=Duration.between(e.start,e.end).seconds/900 // 15-min effort duration band.
            val context="${classifications.single()}:speed~$speedBin:mps:duration-band$durationBin"
            listOfNotNull(values["heart_rate"]?.let { m->
                if(m.evidence.normalizedUnit!="bpm" || m.evidence.normalizedValue==null)null else
                    ComparableHealthPoint(e.id,e.start,"heart_rate",m.evidence.normalizedValue,"bpm",
                        context+listOf(m,values.getValue("speed")).joinToString(":",prefix=":methods:") { observation->
                            val evidence=observation.evidence
                            MeasurementComparability.key(evidence.source,evidence.provenance,evidence.mapperVersion,evidence.rule)
                        },
                        listOf(m.revision,values.getValue("speed").revision).distinct(),e.confidence)
            })
        }.also { require(it.size<=10_000) }
    }
    fun analyze(episodes:List<HealthEpisode>,from:Instant,until:Instant):HealthEvidenceReport {
        require(from<until && Duration.between(from,until)<=Duration.ofDays(366))
        val split=from.plus(Duration.between(from,until).dividedBy(2))
        return HealthEvidenceAnalysis.analyze(points(episodes),HealthEvidenceQuery(from,until,split,setOf("heart_rate","sleep_duration")))
    }
}
