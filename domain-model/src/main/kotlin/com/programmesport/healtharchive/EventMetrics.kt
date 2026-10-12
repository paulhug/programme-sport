package com.programmesport.healtharchive

import com.programmesport.healtharchive.presentation.DisplayEvidence
import java.math.BigDecimal
import java.math.RoundingMode

enum class MetricSourceRole { UNKNOWN, WATCH, CHEST_STRAP, MACHINE, CONFIRMED_USER, PROGRAMME_SPORT }
enum class MetricConfidence { PREFERRED_FOR_CONTEXT, PERSONAL_CHOICE, CONCORDANT, UNCERTAIN, CONFLICT }
data class MetricObservation(val metric: String, val revision: String, val evidence: DisplayEvidence,
    val role: MetricSourceRole = MetricSourceRole.UNKNOWN, val roleEvidence: String? = null,
    val confirmed: Boolean = false) {
    override fun toString() = "MetricObservation(REDACTED)"
}
data class MetricContext(val activity: String, val indoorMachineConfirmed: Boolean = false)
data class MetricResolution(val metric: String, val canonical: MetricObservation?,
    val alternatives: List<MetricObservation>, val confidence: MetricConfidence,
    val reason: String, val conflicting: Boolean, val rule: String = EventMetricResolver.VERSION) {
    override fun toString() = "MetricResolution(REDACTED)"
}

/** Chooses a value, never averages disagreements or deletes alternatives. A supplier name alone
 * gives no quality points. Roles require a device/source declaration, not a guessed package name. */
object EventMetricResolver {
    const val VERSION="metric-context-1"
    fun eligible(o: MetricObservation)=o.evidence.interpreted && o.evidence.normalizedValue?.let { compatible(o.metric,o.evidence.normalizedUnit) && valid(o.metric,it) }==true
    /** A missing/revised source never silently transfers the personal preference to another source. */
    fun applyCorrections(resolutions: List<MetricResolution>, anchors: Set<String>,
        revisionSources: Map<String,String>, corrections: HealthCorrections): List<MetricResolution> {
        val missing=corrections.selectedMetrics(anchors)-resolutions.map { it.metric }.toSet()
        return (resolutions+missing.map { MetricResolution(it,null,emptyList(),MetricConfidence.UNCERTAIN,"Source personnelle absente",false) }).map { r->
        val choices=corrections.metric(anchors,r.metric)
        if(choices.isEmpty())r else {
            val all=listOfNotNull(r.canonical)+r.alternatives
            val choice=choices.singleOrNull()
            val selected=choice?.let { c->all.singleOrNull { revisionSources[it.revision]==c.target && it.evidence.path==c.path && eligible(it) } }
            r.copy(canonical=selected,alternatives=all.filter { it!==selected },confidence=if(selected!=null)MetricConfidence.PERSONAL_CHOICE else MetricConfidence.UNCERTAIN,
                reason=when { choices.size>1->"Choix personnels concurrents après rapprochement ; choisissez à nouveau une source."
                    selected==null->"Votre source choisie est absente ou sa valeur n’est plus interprétable ; choix conservé, sans remplacement automatique."
                    else->"Source choisie par vous pour cette métrique. Ce choix suit ses révisions ; alternatives originales conservées." },rule="personal-metric-1")
        }
      }
    }
    private fun compatible(metric: String,unit: String?)=unit in when(metric) {
        "distance","elevation","descent","altitude","min_altitude","max_altitude"->setOf("m")
        "duration","planned_rest","observed_rest"->setOf("s")
        "calories"->setOf("kcal")
        "heart_rate","max_heart_rate","resting_heart_rate"->setOf("bpm")
        "speed","max_speed"->setOf("m/s","km/h")
        "cadence","max_cadence"->setOf("movement/min","steps/min","rev/min")
        "power","max_power"->setOf("W")
        "skin_temperature"->setOf("degC")
        "spo2"->setOf("%")
        "hrv_rmssd"->setOf("ms")
        "load"->setOf("kg")
        "repetitions","sets","rpe"->setOf("count")
        else->emptySet()
    }
    private fun valid(metric: String,value: BigDecimal): Boolean = when(metric) {
        // Physical impossibilities are preserved as alternatives, never silently repaired.
        "distance","duration","calories","speed","max_speed","cadence","max_cadence","power","max_power","elevation","descent","hrv_rmssd","load","repetitions","sets","planned_rest","observed_rest"->value.signum()>=0
        "heart_rate","max_heart_rate","resting_heart_rate"->value.signum()>0
        "spo2"->value>=BigDecimal.ZERO && value<=BigDecimal(100)
        "rpe"->value>=BigDecimal.ZERO && value<=BigDecimal(10)
        else->true // Negative altitude and temperature are possible; no clinical threshold guessed.
    }
    private fun rank(o: MetricObservation, context: MetricContext): Int {
        if(o.roleEvidence==null)return 0
        return when {
            o.confirmed && o.role==MetricSourceRole.CONFIRMED_USER && o.metric in setOf("load","repetitions","sets","rpe")->100
            o.role==MetricSourceRole.PROGRAMME_SPORT && o.metric.startsWith("planned_")->100
            context.indoorMachineConfirmed && o.role==MetricSourceRole.MACHINE && o.metric in setOf("distance","speed","incline")->90
            o.role==MetricSourceRole.CHEST_STRAP && o.metric in setOf("heart_rate","max_heart_rate","hrv_rmssd")->90
            o.role==MetricSourceRole.WATCH && o.metric in setOf("heart_rate","max_heart_rate","cadence","skin_temperature","spo2")->80
            else->0
        }
    }
    fun resolve(values: List<MetricObservation>, context: MetricContext): List<MetricResolution> =
        values.groupBy { it.metric }.toSortedMap().map { (metric,all) ->
            // Keeping an unknown unit is mandatory; it is not eligible for numerical selection.
            val eligible=all.filter { it.evidence.interpreted && it.evidence.normalizedValue!=null && compatible(metric,it.evidence.normalizedUnit) && valid(metric,it.evidence.normalizedValue) }
            val units=eligible.map { it.evidence.normalizedUnit }.distinct()
            if(eligible.isEmpty() || units.size!=1) return@map MetricResolution(metric,null,all,MetricConfidence.UNCERTAIN,
                "Valeur absente, non interprétée, hors domaine physique ou unités incompatibles ; aucun choix numérique",units.size>1)
            val ranked=eligible.sortedWith(compareByDescending<MetricObservation> { rank(it,context) }.thenBy { it.revision }.thenBy { it.evidence.path })
            val first=ranked.first();val minimum=eligible.minOf { it.evidence.normalizedValue!! };val maximum=eligible.maxOf { it.evidence.normalizedValue!! }
            val spread=if(maximum.abs().max(minimum.abs()).signum()==0)BigDecimal.ZERO else
                maximum.subtract(minimum).abs().divide(maximum.abs().max(minimum.abs()),8,RoundingMode.HALF_UP)
            val conflict=spread>BigDecimal("0.15")
            val preference=rank(first,context)>0 && (ranked.size==1 || rank(first,context)>rank(ranked[1],context))
            // Equal-ranked contradictory values remain unresolved. A deterministic tie is only
            // acceptable within the documented concordance tolerance, never a hidden global priority.
            val selected=if(conflict && !preference)null else first
            MetricResolution(metric,selected,all.filter { it!==selected },when {
                conflict->MetricConfidence.CONFLICT
                preference->MetricConfidence.PREFERRED_FOR_CONTEXT
                eligible.size>1->MetricConfidence.CONCORDANT
                else->MetricConfidence.UNCERTAIN
            },when {
                preference->"Source adaptée à cette métrique et à ce contexte : ${first.roleEvidence}. Alternatives conservées."
                conflict->"Valeurs crédibles divergentes de plus de 15 % ; aucune moyenne ni priorité fournisseur"
                eligible.size>1->"Valeurs concordantes ; référence déterministe par identifiant local, sans supériorité fournisseur"
                else->"Seule observation interprétable disponible ; qualité non établie"
            },conflict)
        }
}

data class EventTotals(val eventCount: Int, val values: Map<String,BigDecimal>,
    val units: Map<String,String>, val unavailableMetrics: Set<String>, val unresolvedIdentity: Boolean,
    val rule: String = "event-totals-1")

object EventAccounting {
    /** At most one canonical contribution per real event. Ambiguous identity blocks totals instead
     * of silently counting the competing observations twice. Per-event views stay available. */
    fun totals(events: EventResolution, resolutions: Map<String,List<MetricResolution>>, metrics: Set<String>): EventTotals {
        if(events.candidates.isNotEmpty())return EventTotals(events.events.size,emptyMap(),emptyMap(),metrics,true)
        val values=mutableMapOf<String,BigDecimal>();val units=mutableMapOf<String,String>();val missing=mutableSetOf<String>()
        metrics.forEach { metric ->
            val selected=events.events.map { resolutions[it.id].orEmpty().singleOrNull { r->r.metric==metric }?.canonical?.evidence }
            val known=selected.filterNotNull()
            if(known.size!=events.events.size || known.map { it.normalizedUnit }.distinct().size!=1 || known.any { it.normalizedValue==null })missing.add(metric)
            else if(known.isNotEmpty()) {
                values[metric]=known.map { it.normalizedValue!! }.fold(BigDecimal.ZERO,BigDecimal::add)
                units[metric]=known.first().normalizedUnit!!
            }
        }
        return EventTotals(events.events.size,values,units,missing,false)
    }
}
