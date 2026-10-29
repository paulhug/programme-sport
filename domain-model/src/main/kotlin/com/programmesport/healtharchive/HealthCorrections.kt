package com.programmesport.healtharchive

import java.time.Instant
import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable enum class HealthCorrectionKind { SAME_EVENT, DISTINCT_EVENTS, METRIC_SOURCE, AUTOMATIC_IDENTITY, AUTOMATIC_METRIC, ACTIVITY_TYPE, AUTOMATIC_ACTIVITY, EXCLUDE_POINT, RESTORE_POINT }

/** Personal decisions reference stable source identities, never a disposable derived event or a
 * revision. Append-only commands preserve history; an AUTOMATIC command reverses a choice. */
@Serializable data class HealthCorrection(
    val id: String = UUID.randomUUID().toString(),
    val at: String = Instant.now().toString(),
    val kind: HealthCorrectionKind,
    val anchors: List<String>,
    val target: String? = null,
    val metric: String? = null,
    val path: String? = null,
    val activity: HealthEpisodeKind? = null,
    val point: String? = null,
) {
    override fun toString() = "HealthCorrection(REDACTED)"
    fun validate() {
        require(id.matches(Regex("[a-zA-Z0-9-]{1,64}"))) { "HEALTH_CORRECTION_ID" }
        Instant.parse(at)
        require(anchors.isNotEmpty() && anchors.size<=32 && anchors.distinct().size==anchors.size && anchors.all(::validSource)) { "HEALTH_CORRECTION_SCOPE" }
        when(kind) {
            HealthCorrectionKind.SAME_EVENT,HealthCorrectionKind.DISTINCT_EVENTS,HealthCorrectionKind.AUTOMATIC_IDENTITY ->
                require(anchors.size==2 && target==null && metric==null && path==null && activity==null && point==null) { "HEALTH_CORRECTION_IDENTITY" }
            HealthCorrectionKind.ACTIVITY_TYPE,HealthCorrectionKind.AUTOMATIC_ACTIVITY ->
                require(target==null && metric==null && path==null && point==null &&
                    (if(kind==HealthCorrectionKind.ACTIVITY_TYPE)activity in PERSONAL_ACTIVITIES else activity==null)) { "HEALTH_CORRECTION_ACTIVITY" }
            HealthCorrectionKind.EXCLUDE_POINT,HealthCorrectionKind.RESTORE_POINT ->
                require(anchors.size==1 && target==null && path==null && activity==null && point?.let(::validSource)==true &&
                    metric?.let(::validMetric)==true) { "HEALTH_CORRECTION_POINT" }
            HealthCorrectionKind.METRIC_SOURCE,HealthCorrectionKind.AUTOMATIC_METRIC -> {
                require(activity==null && point==null && metric?.let(::validMetric)==true) { "HEALTH_CORRECTION_METRIC" }
                if(kind==HealthCorrectionKind.METRIC_SOURCE)require(target?.let(::validSource)==true && path!=null && path.length in 1..512 && path.startsWith("fields.")) { "HEALTH_CORRECTION_TARGET" }
                else require(target==null && path==null) { "HEALTH_CORRECTION_RESET" }
            }
        }
    }
    companion object {
        val PERSONAL_ACTIVITIES=setOf(HealthEpisodeKind.RUN,HealthEpisodeKind.TRAIL,HealthEpisodeKind.BIKE,HealthEpisodeKind.WALK,HealthEpisodeKind.TRAINING,HealthEpisodeKind.SPORT)
        /** A source point remains the same across reordering or metadata-only revisions.
         * Changed value/unit/time yields a different fingerprint and is not silently excluded. */
        fun pointId(p:EpisodeMetricPoint,source:String=HealthEpisodes.stableId(p.key)):String {
            fun canonical(v:kotlinx.serialization.json.JsonElement):kotlinx.serialization.json.JsonElement=when(v) {
                is kotlinx.serialization.json.JsonObject->kotlinx.serialization.json.JsonObject(v.toSortedMap().mapValues { canonical(it.value) })
                is kotlinx.serialization.json.JsonArray->kotlinx.serialization.json.JsonArray(v.map(::canonical))
                else->v
            }
            val parts=listOf(source,p.start.toString(),p.end.toString(),p.metric,canonical(p.evidence.raw).toString())
            val text=kotlinx.serialization.json.JsonArray(parts.map { kotlinx.serialization.json.JsonPrimitive(it) }).toString()
            val bytes=java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            return CharArray(bytes.size*2) { i->"0123456789abcdef"[if(i%2==0)(bytes[i/2].toInt() ushr 4) and 15 else bytes[i/2].toInt() and 15] }.concatToString()
        }
        fun exclude(p:EpisodeMetricPoint,restore:Boolean=false)=HealthCorrection(
            kind=if(restore)HealthCorrectionKind.RESTORE_POINT else HealthCorrectionKind.EXCLUDE_POINT,
            anchors=listOf(HealthEpisodes.stableId(p.key)),metric=p.metric,point=pointId(p))
    }

    private fun validSource(id: String)=id.matches(Regex("[0-9a-f]{64}"))
    // The original physiological identifier includes a digit. Preserve its fingerprint;
    // do not broaden commands to arbitrary numeric identifiers, paths or provider text.
    private fun validMetric(id: String)=id=="spo2" || id.matches(Regex("[a-z_]{1,64}"))
}

class HealthCorrections(val history: List<HealthCorrection> = emptyList()) {
    init {
        require(history.size<=MAX_COMMANDS) { "HEALTH_CORRECTION_LIMIT" }
        history.forEach(HealthCorrection::validate)
        require(history.map { it.id }.distinct().size==history.size) { "HEALTH_CORRECTION_DUPLICATE" }
    }
    private val identities=mutableMapOf<Set<String>,HealthCorrection>()
    private val metrics=mutableMapOf<Pair<String,String>,HealthCorrection>()
    private val activities=mutableMapOf<String,HealthCorrection>()
    private val points=mutableMapOf<String,MutableMap<String,HealthCorrection>>()
    private val restoredPoints=mutableSetOf<Pair<String,String>>()
    init { history.forEach { c->when(c.kind) {
        HealthCorrectionKind.SAME_EVENT,HealthCorrectionKind.DISTINCT_EVENTS,HealthCorrectionKind.AUTOMATIC_IDENTITY->identities[c.anchors.toSet()]=c
        HealthCorrectionKind.METRIC_SOURCE,HealthCorrectionKind.AUTOMATIC_METRIC->c.anchors.forEach { metrics[it to c.metric!!]=c }
        HealthCorrectionKind.ACTIVITY_TYPE,HealthCorrectionKind.AUTOMATIC_ACTIVITY->c.anchors.forEach { activities[it]=c }
        HealthCorrectionKind.EXCLUDE_POINT,HealthCorrectionKind.RESTORE_POINT->{
            val source=c.anchors.single();val point=c.point!!;val choices=points.getOrPut(source) { mutableMapOf() }
            if(c.kind==HealthCorrectionKind.EXCLUDE_POINT)restoredPoints.remove(source to point)
            else if(choices[point]?.kind==HealthCorrectionKind.EXCLUDE_POINT)restoredPoints.add(source to point)
            choices[point]=c
        }
    } } }
    fun activities(anchors:Set<String>)=anchors.mapNotNull { activities[it] }.filter { it.kind==HealthCorrectionKind.ACTIVITY_TYPE }.mapNotNull { it.activity }.distinct()
    fun markPoints(source:String,values:List<EpisodeMetricPoint>):List<EpisodeMetricPoint> {
        val choices=points[source] ?: return values
        return values.map { p->p.copy(excludedByUser=choices[HealthCorrection.pointId(p,source)]?.kind==HealthCorrectionKind.EXCLUDE_POINT) }
    }
    /** Source-scoped fast path; restored choices also remain in this map. */
    fun hasPointCorrections(source:String)=points[source]!=null
    fun pointDecision(p:EpisodeMetricPoint,anchor:String?=null):HealthPointDecision {
        if(points.isEmpty())return HealthPointDecision.INCLUDED
        val source=anchor ?: HealthEpisodes.stableId(p.key)
        if(points[source]==null)return HealthPointDecision.INCLUDED
        val point=HealthCorrection.pointId(p,source)
        return when {
            points[source]?.get(point)?.kind==HealthCorrectionKind.EXCLUDE_POINT->HealthPointDecision.EXCLUDED
            source to point in restoredPoints->HealthPointDecision.RESTORED
            else->HealthPointDecision.INCLUDED
        }
    }
    fun identity(a: String,b: String)=identities[setOf(a,b)]?.takeUnless { it.kind==HealthCorrectionKind.AUTOMATIC_IDENTITY }
    fun metric(anchors: Set<String>,metric: String)=anchors.mapNotNull { metrics[it to metric] }
        .filter { it.kind==HealthCorrectionKind.METRIC_SOURCE }.distinctBy { it.target to it.path }
    fun selectedMetrics(anchors: Set<String>)=metrics.filter { it.key.first in anchors && it.value.kind==HealthCorrectionKind.METRIC_SOURCE }.keys.map { it.second }.toSet()
    fun relevant(anchors: Set<String>)=history.filter { it.anchors.any(anchors::contains) }
    companion object { const val MAX_COMMANDS=2000 }
}
