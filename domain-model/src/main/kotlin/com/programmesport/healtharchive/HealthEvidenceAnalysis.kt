package com.programmesport.healtharchive

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Duration
import java.time.Instant

enum class AnalysisActionLevel { INFORMATION, MONITOR, TREND, MINOR_ADAPTATION_REVIEW, STRUCTURAL_ADAPTATION_REVIEW }
data class ComparableHealthPoint(val event: String,val at: Instant,val metric: String,val value: BigDecimal,
    val unit: String,val comparison: String,val references: List<String>,
    val confidence: ContextConfidence=ContextConfidence.OBSERVED,val derived: Boolean=false) {
    override fun toString()="ComparableHealthPoint(REDACTED)"
}
data class PersonalBaseline(val metric: String,val unit: String,val comparison: String,val count: Int,
    val median: BigDecimal,val medianAbsoluteDeviation: BigDecimal,val from: Instant,val until: Instant,
    val rule: String="personal-median-mad-1") {
    override fun toString()="PersonalBaseline(REDACTED)"
}
data class HealthEvidenceFinding(val nature: HealthFindingNature,val text: String,val confidence: ContextConfidence,
    val events: List<String>,val references: List<String>,val actionLevel: AnalysisActionLevel,
    val limitations: List<String>,val causalityEstablished: Boolean=false,val rule: String=HealthEvidenceAnalysis.VERSION) {
    override fun toString()="HealthEvidenceFinding(REDACTED)"
}
data class HealthEvidenceReport(val findings: List<HealthEvidenceFinding>,val baselines: List<PersonalBaseline>,
    val observations: Int,val from: Instant,val until: Instant,val limited: Boolean=false,
    val rule: String=HealthEvidenceAnalysis.VERSION) {
    override fun toString()="HealthEvidenceReport(REDACTED)"
}
data class HealthEvidenceQuery(val from: Instant,val until: Instant,val comparisonSplit: Instant,
    val metrics: Set<String>,val limit: Int=12) {
    init { require(from<comparisonSplit && comparisonSplit<until && Duration.between(from,until)<=Duration.ofDays(366));require(metrics.size<=16 && limit in 1..32) }
}

/** Descriptive local evidence, no clinical threshold, no automatic programme changes. Comparability
 * keys encode effort/environment/method; a trail and a treadmill never share a generic run key. */
object HealthEvidenceAnalysis {
    const val VERSION="health-evidence-1"
    private fun median(values: List<BigDecimal>): BigDecimal {
        require(values.isNotEmpty());val sorted=values.sorted();val n=sorted.size
        return if(n%2==1)sorted[n/2] else (sorted[n/2-1]+sorted[n/2]).divide(BigDecimal(2))
    }
    fun analyze(points: List<ComparableHealthPoint>,request: HealthEvidenceQuery): HealthEvidenceReport {
        require(points.size<=10_000)
        val selected=points.filter { it.at>=request.from && it.at<request.until && it.metric in request.metrics }
        val findings=mutableListOf<HealthEvidenceFinding>();val baselines=mutableListOf<PersonalBaseline>()
        // A transport replay cannot inflate sample size. Two conflicting canonical values for one
        // event/metric are excluded, not averaged. Multiple providers belong upstream in resolution.
        val unique=selected.groupBy { Triple(it.event,it.metric,it.comparison) }.values.mapNotNull { group->
            if(group.map { it.value.stripTrailingZeros() to it.unit }.distinct().size==1)group.first() else null
        }
        val effects=mutableMapOf<String,MutableSet<Int>>()
        unique.groupBy { Triple(it.metric,it.unit,it.comparison) }.forEach { (key,values)->
            val old=values.filter { it.at<request.comparisonSplit };val recent=values.filter { it.at>=request.comparisonSplit }
            if(recent.isEmpty())return@forEach
            val latest=recent.maxBy { it.at }
            fun finding(kind: HealthFindingNature,text: String,confidence: ContextConfidence,scope: AnalysisActionLevel,
                evidence: List<ComparableHealthPoint>,limits: List<String>) {
                findings.add(HealthEvidenceFinding(kind,text,confidence,evidence.map { it.event }.distinct().take(32),
                    evidence.flatMap { it.references }.distinct().take(32),scope,limits))
            }
            if(old.size<3) {
                finding(HealthFindingNature.OBSERVATION,"${label(key.first)} : ${recent.size} observation(s) comparable(s) reçue(s). Cette observation peut être examinée sans en faire une tendance.",
                    latest.confidence,AnalysisActionLevel.INFORMATION,recent,listOf("Moins de trois références antérieures comparables","Aucune causalité établie"))
                return@forEach
            }
            val centre=median(old.map { it.value });val mad=median(old.map { (it.value-centre).abs() })
            baselines.add(PersonalBaseline(key.first,key.second,key.third,old.size,centre,mad,old.minOf { it.at },old.maxOf { it.at }))
            val newCentre=median(recent.map { it.value });val delta=newCentre-centre
            // Relative floor limits claims from arithmetic noise; MAD uses this person's own data.
            val noise=maxOf(mad.multiply(BigDecimal("1.5")),centre.abs().multiply(BigDecimal("0.03")),BigDecimal("0.000001"))
            val sign=delta.signum();val agreeing=recent.count { (it.value-centre).signum()==sign && (it.value-centre).abs()>=noise }
            val independentDays=recent.map { it.at.atZone(java.time.ZoneOffset.UTC).toLocalDate() }.distinct().size
            if(recent.size>=3 && independentDays>=3 && agreeing*4>=recent.size*3 && delta.abs()>=noise) {
                effects.getOrPut(key.first) { mutableSetOf() }.add(sign)
                finding(HealthFindingNature.TREND,"${label(key.first)} répétitivement ${if(sign>0)"plus élevée" else "plus basse"} dans des événements comparables (${old.size} références, ${recent.size} récents).",
                    ContextConfidence.STRONG_CONCORDANCE,AnalysisActionLevel.TREND,old+recent,
                    listOf("Comparaison descriptive selon les conditions disponibles, pas un test causal","Les conditions non mesurées peuvent expliquer une partie de l’écart"))
            } else {
                finding(HealthFindingNature.OBSERVATION,"${label(key.first)} : ${if(delta.abs()>=noise)"écart ponctuel à la référence personnelle" else "variation compatible avec la dispersion de ces références"}. Un événement isolé ne devient pas un changement durable.",
                    ContextConfidence.OBSERVED,AnalysisActionLevel.INFORMATION,listOf(latest),listOf("Référence personnelle : ${old.size} événements comparables","Aucune modification automatique du programme"))
            }
        }
        // Convergent signals support an explicitly tentative interpretation, even with one event.
        val recentByEvent=unique.filter { it.at>=request.comparisonSplit }.groupBy { it.event }
        recentByEvent.forEach { (event,values)->
            val hr=values.singleOrNull { it.metric=="heart_rate" } ?: return@forEach
            val rpe=values.singleOrNull { it.metric=="rpe" } ?: return@forEach
            fun above(p: ComparableHealthPoint): Boolean {
                val baseline=unique.filter { it.metric==p.metric && it.unit==p.unit && it.comparison==p.comparison && it.at<request.comparisonSplit }
                return baseline.size>=3 && p.value>median(baseline.map { it.value }).multiply(BigDecimal("1.05"))
            }
            if(above(hr) && above(rpe))findings.add(HealthEvidenceFinding(HealthFindingNature.HYPOTHESIS,
                "FC et effort ressenti plus élevés à effort comparable : cela peut être compatible avec une récupération moindre ce jour-là. Les conditions ou une séance simplement moins bonne restent possibles.",
                ContextConfidence.PROBABLE,listOf(event),(hr.references+rpe.references).distinct().take(32),AnalysisActionLevel.MONITOR,
                listOf("Hypothèse, pas une cause établie","Une séance ne suffit pas à caractériser une tendance durable")))
        }
        if(effects["performance"]==setOf(-1) && effects["rpe"]==setOf(1) || effects["sleep_duration"]==setOf(-1) && effects["heart_rate"]==setOf(1)) {
            findings.add(HealthEvidenceFinding(HealthFindingNature.HYPOTHESIS,
                "Plusieurs évolutions répétées concordent. Une récupération moins favorable est une hypothèse à examiner avec les conditions des séances et le ressenti, sans conclure à une cause unique.",
                ContextConfidence.PROBABLE,unique.map { it.event }.distinct().take(32),unique.flatMap { it.references }.distinct().take(32),AnalysisActionLevel.MINOR_ADAPTATION_REVIEW,
                listOf("Aucune adaptation appliquée","Une adaptation structurante demande une convergence et une revue supplémentaires")))
        }
        if(findings.isEmpty())findings.add(HealthEvidenceFinding(HealthFindingNature.INSUFFICIENT_DATA,
            "Aucune observation comparable reçue pour cette requête ; cela ne prouve pas une absence d’activité.",ContextConfidence.UNKNOWN,emptyList(),emptyList(),AnalysisActionLevel.INFORMATION,emptyList()))
        val ordered=findings.sortedBy { when(it.nature) { HealthFindingNature.HYPOTHESIS->0;HealthFindingNature.TREND->1;else->2 } }
        return HealthEvidenceReport(ordered.take(request.limit),baselines.take(32),unique.size,request.from,request.until,ordered.size>request.limit || baselines.size>32)
    }
    private fun label(metric: String)=when(metric) {
        "heart_rate"->"Fréquence cardiaque";"hrv_rmssd"->"HRV";"rpe"->"Effort ressenti";"performance"->"Performance"
        "sleep_duration"->"Durée du sommeil";"weight"->"Masse corporelle";"observed_rest"->"Durée de l’intervalle entre actions";else->metric
    }
}
