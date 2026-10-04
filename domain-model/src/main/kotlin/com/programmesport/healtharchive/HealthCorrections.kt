package com.programmesport.healtharchive

import java.time.Instant
import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable enum class HealthCorrectionKind { SAME_EVENT, DISTINCT_EVENTS, METRIC_SOURCE, AUTOMATIC_IDENTITY, AUTOMATIC_METRIC }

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
) {
    override fun toString() = "HealthCorrection(REDACTED)"
    fun validate() {
        require(id.matches(Regex("[a-zA-Z0-9-]{1,64}"))) { "HEALTH_CORRECTION_ID" }
        Instant.parse(at)
        require(anchors.isNotEmpty() && anchors.size<=32 && anchors.distinct().size==anchors.size && anchors.all(::validSource)) { "HEALTH_CORRECTION_SCOPE" }
        if(kind in setOf(HealthCorrectionKind.SAME_EVENT,HealthCorrectionKind.DISTINCT_EVENTS,HealthCorrectionKind.AUTOMATIC_IDENTITY)) {
            require(anchors.size==2 && target==null && metric==null && path==null) { "HEALTH_CORRECTION_IDENTITY" }
        } else {
            require(metric?.matches(Regex("[a-z_]{1,64}"))==true) { "HEALTH_CORRECTION_METRIC" }
            if(kind==HealthCorrectionKind.METRIC_SOURCE)require(target?.let(::validSource)==true && path!=null && path.length in 1..512 && path.startsWith("fields.")) { "HEALTH_CORRECTION_TARGET" }
            else require(target==null && path==null) { "HEALTH_CORRECTION_RESET" }
        }
    }
    private fun validSource(id: String)=id.matches(Regex("[0-9a-f]{64}"))
}

class HealthCorrections(val history: List<HealthCorrection> = emptyList()) {
    init {
        require(history.size<=MAX_COMMANDS) { "HEALTH_CORRECTION_LIMIT" }
        history.forEach(HealthCorrection::validate)
        require(history.map { it.id }.distinct().size==history.size) { "HEALTH_CORRECTION_DUPLICATE" }
    }
    private val identities=mutableMapOf<Set<String>,HealthCorrection>()
    private val metrics=mutableMapOf<Pair<String,String>,HealthCorrection>()
    init { history.forEach { c->
        if(c.metric==null)identities[c.anchors.toSet()]=c
        else c.anchors.forEach { metrics[it to c.metric]=c }
    } }
    fun identity(a: String,b: String)=identities[setOf(a,b)]?.takeUnless { it.kind==HealthCorrectionKind.AUTOMATIC_IDENTITY }
    fun metric(anchors: Set<String>,metric: String)=anchors.mapNotNull { metrics[it to metric] }
        .filter { it.kind==HealthCorrectionKind.METRIC_SOURCE }.distinctBy { it.target to it.path }
    fun selectedMetrics(anchors: Set<String>)=metrics.filter { it.key.first in anchors && it.value.kind==HealthCorrectionKind.METRIC_SOURCE }.keys.map { it.second }.toSet()
    fun relevant(anchors: Set<String>)=history.filter { it.anchors.any(anchors::contains) }
    companion object { const val MAX_COMMANDS=2000 }
}
