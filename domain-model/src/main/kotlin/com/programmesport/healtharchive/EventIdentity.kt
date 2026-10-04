package com.programmesport.healtharchive

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Duration
import java.time.Instant

/** A channel is not a producer. Unknown provenance is deliberately not repaired by inference. */
data class SourceLineage(
    val producer: String?, val originApplication: String?, val channel: String,
    val device: String?, val externalId: String, val producerRecordId: String?,
    val importedAt: String, val sourceModifiedAt: String?, val sourceVersion: Long?,
    val hops: List<String>, val rule: String = "source-lineage-1",
) {
    override fun toString() = "SourceLineage(REDACTED)"
    companion object {
        fun of(raw: RawHealthRecord): SourceLineage {
            val app=raw.provenance.application?.takeIf { it.isNotBlank() }
            return SourceLineage(app,app,raw.key.provider,raw.provenance.deviceId ?: raw.provenance.model,
                raw.key.externalId,raw.provenance.clientRecordId,raw.importedAt,raw.provenance.modifiedAt,
                raw.provenance.clientRecordVersion,listOfNotNull(app,raw.key.provider).distinct())
        }
    }
}

enum class EventIdentityKind { SAME_SOURCE_DUPLICATE, SAME_REAL_EVENT_HIGH_CONFIDENCE, SAME_REAL_EVENT_CONFIRMED, SAME_REAL_EVENT_PROBABLE, AMBIGUOUS, DISTINCT }
data class IdentityFactor(val code: String, val points: Int, val detail: String)
data class EventIdentityDecision(val left: String, val right: String, val kind: EventIdentityKind,
    val score: Int, val factors: List<IdentityFactor>, val contradictions: List<String>,
    val rule: String = EventIdentityResolver.VERSION) {
    val groupsAutomatically get() = kind in setOf(EventIdentityKind.SAME_SOURCE_DUPLICATE,EventIdentityKind.SAME_REAL_EVENT_HIGH_CONFIDENCE,EventIdentityKind.SAME_REAL_EVENT_CONFIRMED)
    override fun toString() = "EventIdentityDecision(REDACTED)"
}
data class EventObservation(val id: String, val revision: String, val lineage: SourceLineage,
    val start: Instant, val end: Instant, val activity: String,
    val distanceMeters: BigDecimal? = null, val speedMetersPerSecond: BigDecimal? = null,
    val meanHeartRate: BigDecimal? = null, val cadence: BigDecimal? = null,
    val traceFingerprint: String? = null, val parentEvent: String? = null,
    val declaredSegment: String? = null) {
    init { require(end>start);require(id.isNotBlank()) }
    override fun toString() = "EventObservation(REDACTED)"
}
data class ResolvedEvent(val id: String, val observations: List<EventObservation>,
    val decisions: List<EventIdentityDecision>, val rule: String = EventIdentityResolver.VERSION) {
    val start get() = observations.minOf { it.start }
    val end get() = observations.maxOf { it.end }
    override fun toString() = "ResolvedEvent(REDACTED)"
}
data class EventResolution(val events: List<ResolvedEvent>, val candidates: List<EventIdentityDecision>,
    val comparisons: Int, val rule: String = EventIdentityResolver.VERSION,
    val decisions: List<EventIdentityDecision> = emptyList())

/** Explainable bounded complete-link clustering. No transitive A~B~C shortcut, no raw mutation.
 * Scores are rule scores, NOT calibrated probabilities. Similarity never proves transport identity. */
object EventIdentityResolver {
    const val VERSION="event-identity-1"
    const val MAX_OBSERVATIONS=20_000
    const val MAX_COMPARISONS=200_000
    private fun seconds(a: Instant,b: Instant)=Duration.between(a,b).toMillis().toDouble()/1000.0
    private fun relative(a: BigDecimal?, b: BigDecimal?): Double? {
        if(a==null || b==null || a.signum()<=0 || b.signum()<=0)return null
        return a.subtract(b).abs().divide(maxOf(a,b),8,RoundingMode.HALF_UP).toDouble()
    }
    fun compare(a: EventObservation,b: EventObservation): EventIdentityDecision {
        val factors=mutableListOf<IdentityFactor>();val contradictions=mutableListOf<String>()
        fun result(kind: EventIdentityKind)=EventIdentityDecision(a.id,b.id,kind,
            factors.sumOf { it.points }.coerceIn(0,100),factors.toList(),contradictions.toList())
        fun factor(code: String,points: Int,detail: String) { factors.add(IdentityFactor(code,points,detail)) }
        val sameProducer=a.lineage.producer!=null && a.lineage.producer==b.lineage.producer
        val sameChannel=a.lineage.channel==b.lineage.channel
        val directIdentity=sameChannel && a.lineage.externalId==b.lineage.externalId && sameProducer
        val relayIdentity=sameProducer && !sameChannel && (
            a.lineage.producerRecordId?.let { it==b.lineage.externalId || it==b.lineage.producerRecordId }==true ||
            b.lineage.producerRecordId==a.lineage.externalId)
        val overlap=seconds(maxOf(a.start,b.start),minOf(a.end,b.end))
        val longest=maxOf(seconds(a.start,a.end),seconds(b.start,b.end))
        val coverage=(overlap/longest).coerceAtLeast(0.0)
        val offset=maxOf(kotlin.math.abs(seconds(a.start,b.start)),kotlin.math.abs(seconds(a.end,b.end)))
        val compatible=a.activity==b.activity && a.activity!="UNKNOWN"
        val incompatible=a.activity!="UNKNOWN" && b.activity!="UNKNOWN" && a.activity!=b.activity
        // An external identity with contradictory activity/time is audited, never blindly trusted.
        if(directIdentity || relayIdentity) {
            factor("PRODUCER_ID",50,"Identifiant attribué par le même producteur, canal et lignée conservés")
            if(compatible && coverage>=0.8) {
                factor("IDENTITY_INTERVAL",50,"Type et intervalle concordants avec l’identité source")
                return result(EventIdentityKind.SAME_SOURCE_DUPLICATE)
            }
            contradictions.add("Identifiant commun mais intervalle ou type contradictoire")
            return result(EventIdentityKind.AMBIGUOUS)
        }
        if(a.declaredSegment!=null && b.declaredSegment!=null && a.declaredSegment!=b.declaredSegment && a.parentEvent==b.parentEvent) {
            contradictions.add("Segments déclarés distincts d’un parent ; ne pas fusionner les segments")
            return result(EventIdentityKind.DISTINCT)
        }
        if(overlap<=0) {
            contradictions.add("Intervalles disjoints ; une courte pause ne prouve pas une seule activité")
            return result(EventIdentityKind.DISTINCT)
        }
        if(incompatible) {
            contradictions.add("Types source incompatibles ; parent multisport possible, événements conservés")
            return result(EventIdentityKind.DISTINCT)
        }
        factor("OVERLAP",when { coverage>=0.95->40;coverage>=0.8->34;coverage>=0.6->22;else->5 },"Chevauchement / durée maximale : ${"%.3f".format(java.util.Locale.ROOT,coverage)}")
        factor("BOUNDARIES",when { offset<=45->15;offset<=120->10;offset<=300->4;else->0 },"Écart maximal des bornes : ${offset.toLong()} s")
        val durationRatio=minOf(seconds(a.start,a.end),seconds(b.start,b.end))/longest
        factor("DURATION",if(durationRatio>=0.9)10 else if(durationRatio>=0.75)5 else 0,"Rapport des durées : ${"%.3f".format(java.util.Locale.ROOT,durationRatio)}")
        if(compatible)factor("ACTIVITY",15,"Types d’activité compatibles") else contradictions.add("Type précis absent : identité incertaine")
        relative(a.distanceMeters,b.distanceMeters)?.let {
            factor("DISTANCE",if(it<=0.05)10 else if(it<=0.15)5 else 0,"Écart relatif de distance : ${"%.3f".format(java.util.Locale.ROOT,it)}")
            if(it>0.2)contradictions.add("Distances fortement divergentes ; conserver les valeurs concurrentes")
        }
        relative(a.speedMetersPerSecond,b.speedMetersPerSecond)?.let { if(it<=0.08)factor("SPEED",4,"Vitesses proches") }
        relative(a.meanHeartRate,b.meanHeartRate)?.let { if(it<=0.1)factor("HEART_RATE",3,"FC moyennes proches, indice complémentaire seulement") }
        relative(a.cadence,b.cadence)?.let { if(it<=0.08)factor("CADENCE",3,"Cadences proches") }
        if(a.traceFingerprint!=null && a.traceFingerprint==b.traceFingerprint)factor("TRACE",10,"Empreintes de trace identiques explicitement fournies")
        if(sameProducer && sameChannel)contradictions.add("Deux identifiants du même producteur/canal : chevauchement ambigu")
        if(a.lineage.producer==null || b.lineage.producer==null)contradictions.add("Producteur incomplet")
        val score=factors.sumOf { it.points }
        val strong=coverage>=0.8 && compatible && score>=80 && !(sameProducer && sameChannel) &&
            a.lineage.producer!=null && b.lineage.producer!=null && (contradictions.isEmpty() || coverage>=0.98 && offset<=15)
        return result(when {
            strong->EventIdentityKind.SAME_REAL_EVENT_HIGH_CONFIDENCE
            coverage>=0.6 && compatible && score>=60 && !(sameProducer && sameChannel)->EventIdentityKind.SAME_REAL_EVENT_PROBABLE
            coverage<0.2->EventIdentityKind.DISTINCT
            else->EventIdentityKind.AMBIGUOUS
        })
    }
    fun resolve(observations: List<EventObservation>, corrections: HealthCorrections = HealthCorrections()): EventResolution {
        require(observations.size<=MAX_OBSERVATIONS)
        require(observations.map { it.id }.distinct().size==observations.size)
        val ordered=observations.sortedWith(compareBy({it.start},{it.id}))
        val decisions=mutableMapOf<Pair<String,String>,EventIdentityDecision>();var count=0
        fun compareCached(a: EventObservation,b: EventObservation): EventIdentityDecision {
            val key=if(a.id<b.id)a.id to b.id else b.id to a.id
            return decisions.getOrPut(key) {
                check(++count<=MAX_COMPARISONS) { "HEALTH_IDENTITY_COMPARISON_LIMIT" }
                val automatic=compare(a,b)
                val choice=corrections.identity(a.id,b.id)
                when(choice?.kind) {
                    HealthCorrectionKind.SAME_EVENT -> automatic.copy(kind=EventIdentityKind.SAME_REAL_EVENT_CONFIRMED,
                        factors=automatic.factors+IdentityFactor("USER_CONFIRMED",0,"Même événement déclaré par vous ; observations originales conservées"),rule="personal-identity-1")
                    HealthCorrectionKind.DISTINCT_EVENTS -> automatic.copy(kind=EventIdentityKind.DISTINCT,
                        contradictions=automatic.contradictions+"Événements distincts déclarés par vous",rule="personal-identity-1")
                    else -> automatic
                }
            }
        }
        val groups=mutableListOf<MutableList<EventObservation>>()
        val open=mutableListOf<Int>()
        ordered.forEach { current ->
            open.removeAll { groups[it].maxOf { o->o.end }<=current.start }
            val eligible=open.filter { index -> groups[index].all { compareCached(it,current).groupsAutomatically } }
            // Multiple competing complete-link groups are not bridged by a broad third record.
            if(eligible.size==1)groups[eligible.single()].add(current)
            else { groups.add(mutableListOf(current));open.add(groups.lastIndex) }
        }
        val membership=groups.flatMapIndexed { i,g->g.map { it.id to i } }.toMap()
        val internal=decisions.values.filter { membership[it.left]==membership[it.right] }.groupBy { membership[it.left] }
        val events=groups.mapIndexed { i,group -> ResolvedEvent(group.minOf { it.id },group.sortedBy { it.id },internal[i].orEmpty()) }
        val unresolved=decisions.values.filter { membership[it.left]!=membership[it.right] && it.kind!=EventIdentityKind.DISTINCT }.map {
            if(it.groupsAutomatically)it.copy(kind=EventIdentityKind.AMBIGUOUS,contradictions=it.contradictions+"Groupe concurrent : toutes les paires ne concordent pas") else it
        }
        return EventResolution(events,unresolved,count,decisions=decisions.values.toList())
    }
}
