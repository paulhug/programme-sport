package com.programmesport

/** D39: descriptive personal endpoints over >=4 weeks, never a target, diet or body score.
 * Receives current, permission-gated, deduplicated CapacityEvidence from a future adapter.
 * No registry/Health reader is connected here, and no source identity is inferred from prose.
 */
object BodyCompositionPersonalReader {
    const val CAPACITY = "composition_respiration.body_composition"
    const val SCOPE = "composition_respiration.body_composition:tracked_measures"
    const val WAIST_PROTOCOL = "waist_personal_v1"
    const val FOUR_WEEKS_MS = 28L * 86_400_000L
    val runtimeEnabled: Boolean get() = false
    val writes: Boolean get() = false

    data class Reading(
        val current: CapacityDatum?, val reference: CapacityDatum?, val change: Double?,
        val comparison: CapacityComparison, val nature: CapacityNature, val changeUnit: String?,
        val currentAt: Long?, val referenceAt: Long?, val sources: List<SourceRef>, val spanMillis: Long?, val limits: List<String>,
    ) {
        val runtimeEnabled: Boolean get() = false
        val writes: Boolean get() = false
        override fun toString() = "BodyCompositionPersonalReader.Reading(REDACTED)"
    }

    /** waistVersion comes from the real future protocol; no version is fabricated here.
     * Values are already captured: the waist adapter must retain two reads and their mean.
     */
    fun read(metric: String, current: CapacityEvidence, reference: CapacityEvidence?,
        context: CapacityReadContext, waistVersion: String? = null): Reading {
        val limits = mutableListOf("PERSONAL_ONLY", "NOT_A_DIAGNOSIS", "NO_NORMS", "NO_WEIGHT_TARGET", "NO_DIET", "ADAPTER_NOT_ACTIVATED")
        val unit = when (metric) { "weight", "fat" -> "kg"; "fat_pct" -> "%"; "waist" -> "cm"; else -> null }
        val count = listOfNotNull(current, reference).sumOf { it.sources.size.toLong() + it.data.size + it.conditions.size + it.facets.size }
        if (count > context.window.maxRecords || reference != null && context.maxEvidencePerCapacity < 2)
            return Reading(null, null, null, CapacityComparison.UNRESOLVED, CapacityNature.UNKNOWN, null,
                null, null, emptyList(), null, limits + "RECORD_BOUND_EXCEEDED")
        val nowAt = context.clock.millis()
        fun value(e: CapacityEvidence): CapacityDatum? {
            val at = e.sources.firstOrNull()?.at
            if (unit == null || e.capacityId != CAPACITY || e.scopeId != SCOPE || !e.direct ||
                (e.nature !in setOf(CapacityNature.MEASUREMENT, CapacityNature.DECLARATION) &&
                    !(metric in setOf("fat", "fat_pct") && e.nature == CapacityNature.ESTIMATION && e.conditions["device_declared"] == "true")) ||
                at == null || at < context.window.fromInclusive || at >= context.window.untilExclusive || at > nowAt ||
                e.id in context.excludedSourceIds || e.sources.isEmpty() ||
                e.sources.any { it.id.isBlank() || it.id in context.excludedSourceIds } || identity(e) == null) return null
            when (metric) {
                "weight" -> if (e.conditions["morning"] != "true") return null
                "waist" -> if (waistVersion.isNullOrBlank() || e.conditions["protocol"] != WAIST_PROTOCOL ||
                    e.conditions["protocol_version"] != waistVersion ||
                    listOf("morning", "fasted", "navel", "standing_relaxed", "two_readings_averaged").any { e.conditions[it] != "true" }) return null
                "fat", "fat_pct" -> if (e.conditions["device_declared"] != "true") return null
            }
            return e.data.filter { it.metric == metric }.singleOrNull()?.takeIf { it.unit == unit && it.value.isFinite() && it.value >= 0 && (metric != "fat_pct" || it.value <= 100) }
        }
        val now = value(current)
        val before = reference?.let(::value)
        var comparison = CapacityComparison.UNRESOLVED
        var span: Long? = null
        var change: Double? = null
        if (now == null || reference != null && before == null) limits += "OBSERVABLE_OR_CONDITIONS_OR_IDENTITY_UNRESOLVED"
        else if (reference == null) limits += "NO_PERSONAL_REFERENCE"
        else if (identity(current) != identity(reference) || current.conditions != reference.conditions || current.facets != reference.facets || current.nature != reference.nature) {
            comparison = CapacityComparison.DIFFERENT; limits += "DIFFERENT_SOURCE_OR_MEASUREMENT_CONDITIONS"
        } else if ((reference.id == current.id || reference.sources.first().let { it.kind to it.id } == current.sources.first().let { it.kind to it.id }) || requireNotNull(reference.sources.first().at) >= requireNotNull(current.sources.first().at)) {
            limits += "REFERENCE_NOT_EARLIER_OR_NOT_DISTINCT"
        } else {
            span = try { Math.subtractExact(requireNotNull(current.sources.first().at), requireNotNull(reference.sources.first().at)) }
                catch (_: ArithmeticException) { null }
            if (span == null || span < FOUR_WEEKS_MS) limits += "FOUR_WEEKS_REQUIRED_NO_DAILY_CONCLUSION"
            else {
                change = (now.value - requireNotNull(before).value).takeIf { it.isFinite() }
                if (change != null) comparison = CapacityComparison.EXACT else limits += "NON_FINITE_DIFFERENCE"
            }
        }
        return Reading(now, if (comparison == CapacityComparison.EXACT) before else null, change, comparison,
            if (now == null) CapacityNature.UNKNOWN else current.nature,
            if (change != null) { if (metric == "fat_pct") "points" else unit } else null,
            if (now != null) current.sources.first().at else null,
            if (comparison == CapacityComparison.EXACT) reference?.sources?.first()?.at else null,
            ((if (now != null) current.sources else emptyList()) +
                (if (before != null) reference?.sources.orEmpty() else emptyList())).distinct(), span, limits)
    }

    private fun identity(e: CapacityEvidence): List<String>? {
        val values = listOf("source_provider", "sensor_id", "measurement_key").map { e.conditions[it] }
        return if (values.any { it.isNullOrBlank() } || values.last()?.matches(Regex("[a-f0-9]{64}")) != true) null else values.map { requireNotNull(it) }
    }
}
