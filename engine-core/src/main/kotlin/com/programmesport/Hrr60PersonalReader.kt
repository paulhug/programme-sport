package com.programmesport

/** D39 pure personal comparison, fed ONLY by a future admitted protocol adapter.
 * No capture, Health I/O, population norm, prescription, registration or retained state.
 * Identity conditions are resolved metadata, never display names or measurement record IDs.
 */
object Hrr60PersonalReader {
    const val CAPACITY = "energy.cardiac_recovery"
    const val SCOPE = "energy.cardiac_recovery:hrr60_after_steady_effort"
    const val PROTOCOL = "hrr60_personal_v1"
    const val METRIC = "hrr60_bpm"
    private val captureConditions = mapOf(
        "effort_duration_seconds" to "180", "effort_rpe" to "7", "recovery_seconds" to "60",
        "recovery_posture" to "standing_still", "after_prescribed_easy_session" to "true",
        "illness_declared" to "false", "beta_blocker_declared" to "false", "chest_pain_declared" to "false")
    val runtimeEnabled: Boolean get() = false
    val writes: Boolean get() = false

    data class Reading(
        val current: CapacityDatum?, val reference: CapacityDatum?, val change: Double?,
        val comparison: CapacityComparison, val currentAt: Long?, val referenceAt: Long?, val sources: List<SourceRef>,
        val proposalStatus: CapacityMeasureStatus, val limits: List<String>,
    ) {
        val runtimeEnabled: Boolean get() = false
        val writes: Boolean get() = false
        override fun toString() = "Hrr60PersonalReader.Reading(REDACTED)"
    }

    /** These are already declared facts. Null is unknown, never an absence of a contraindication.
     * CANDIDATE_ONLY is not an executable protocol or a medical clearance.
     */
    fun proposalStatus(illnessDeclared: Boolean?, betaBlockerDeclared: Boolean?, chestPainDeclared: Boolean?) =
        if (listOf(illnessDeclared, betaBlockerDeclared, chestPainDeclared).all { it == false })
            CapacityMeasureStatus.CANDIDATE_ONLY else CapacityMeasureStatus.PREREQUISITES_UNMET

    fun read(current: CapacityEvidence, reference: CapacityEvidence?, context: CapacityReadContext,
        protocolVersion: String?, illnessDeclared: Boolean?, betaBlockerDeclared: Boolean?,
        chestPainDeclared: Boolean?): Reading {
        val limits = mutableListOf("PERSONAL_ONLY", "NOT_A_DIAGNOSIS", "NO_NORMS", "NO_PRESCRIPTION", "ADAPTER_NOT_ACTIVATED")
        val status = proposalStatus(illnessDeclared, betaBlockerDeclared, chestPainDeclared)
        val count = listOfNotNull(current, reference).sumOf { it.sources.size.toLong() + it.data.size + it.conditions.size + it.facets.size }
        if (count > context.window.maxRecords || reference != null && context.maxEvidencePerCapacity < 2)
            return Reading(null, null, null, CapacityComparison.UNRESOLVED, null, null, emptyList(),
                CapacityMeasureStatus.PREREQUISITES_UNMET, limits + "RECORD_BOUND_EXCEEDED")
        if (status == CapacityMeasureStatus.PREREQUISITES_UNMET) limits +=
            if (listOf(illnessDeclared, betaBlockerDeclared, chestPainDeclared).any { it == true })
                "DECLARED_MEDICAL_GUARD_MEDICAL_REVIEW_REQUIRED" else "SAFETY_DECLARATIONS_UNKNOWN"
        val nowAt = context.clock.millis()
        fun value(e: CapacityEvidence): CapacityDatum? {
            val at = e.sources.firstOrNull()?.at
            if (e.capacityId != CAPACITY || e.scopeId != SCOPE || !e.direct || e.nature != CapacityNature.MEASUREMENT ||
                at == null || at < context.window.fromInclusive || at >= context.window.untilExclusive || at > nowAt ||
                e.id in context.excludedSourceIds || e.sources.isEmpty() ||
                e.sources.any { it.id.isBlank() || it.id in context.excludedSourceIds } ||
                protocolVersion.isNullOrBlank() || e.conditions["protocol"] != PROTOCOL ||
                e.conditions["protocol_version"] != protocolVersion || identity(e) == null ||
                captureConditions.any { (key, required) -> e.conditions[key] != required }) return null
            // HRR60 is an exact observable supplied by the qualified adapter, never HRV/RHR conversion.
            return e.data.filter { it.metric == METRIC }.singleOrNull()?.takeIf { it.unit == "bpm" && it.value.isFinite() }
        }
        val now = value(current)
        val before = reference?.let(::value)
        var comparison = CapacityComparison.UNRESOLVED
        var change: Double? = null
        if (now == null || reference != null && before == null) limits += "OBSERVABLE_OR_PROTOCOL_OR_IDENTITY_UNRESOLVED"
        else if (reference == null) limits += "NO_PERSONAL_REFERENCE"
        else if (identity(current) != identity(reference) || current.conditions != reference.conditions || current.facets != reference.facets) {
            comparison = CapacityComparison.DIFFERENT; limits += "DIFFERENT_SENSOR_OR_PROTOCOL_CONDITIONS"
        } else if ((reference.id == current.id || reference.sources.first().let { it.kind to it.id } == current.sources.first().let { it.kind to it.id }) || requireNotNull(reference.sources.first().at) >= requireNotNull(current.sources.first().at)) {
            limits += "REFERENCE_NOT_EARLIER_OR_NOT_DISTINCT"
        } else {
            change = (now.value - requireNotNull(before).value).takeIf { it.isFinite() }
            if (change != null) comparison = CapacityComparison.EXACT else limits += "NON_FINITE_DIFFERENCE"
        }
        return Reading(now, if (comparison == CapacityComparison.EXACT) before else null, change, comparison,
            if (now != null) current.sources.first().at else null,
            if (comparison == CapacityComparison.EXACT) reference?.sources?.first()?.at else null,
            ((if (now != null) current.sources else emptyList()) +
                (if (before != null) reference?.sources.orEmpty() else emptyList())).distinct(),
            if (now != null) status else CapacityMeasureStatus.PREREQUISITES_UNMET, limits)
    }

    /** measurement_key is the existing MeasurementComparability key AFTER device identity resolution.
     * A key alone is insufficient: equal unknown devices must not become the same physical sensor.
     */
    private fun identity(e: CapacityEvidence): List<String>? {
        val values = listOf("source_provider", "sensor_id", "measurement_key").map { e.conditions[it] }
        return if (values.any { it.isNullOrBlank() } || values.last()?.matches(Regex("[a-f0-9]{64}")) != true) null else values.map { requireNotNull(it) }
    }
}
