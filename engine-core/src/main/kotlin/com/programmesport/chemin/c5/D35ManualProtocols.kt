package com.programmesport.chemin.c5

import com.programmesport.*

/** Closed typed metadata for the six manual D35 measurements.
 * Ordinary prose never becomes side, segment or terrain.
 */
object D35ManualProtocols {
    const val VERSION = "d35-c5-v1"
    data class Definition(val id: String, val unit: String, val capacityId: String, val facets: Map<String, String>,
        val scopeId: String, val maximum: Double? = null)
    val ids = setOf("split_longitudinal_gap", "split_straddle_gap", "side_plank_hold", "squat_bodyweight_max", "run_continuous_minutes", "ascent_rate_segment")
    val definitions: List<Definition> get() = ids.flatMap { id ->
        if (id == "ascent_rate_segment") listOf("walk", "run").map { definition(ManualProtocolConditions(id, modality = it))!! }
        else listOf(definition(ManualProtocolConditions(id))!!)
    }
    fun supports(protocol: TestProtocol): Boolean = protocol.id in ids && protocol.version == VERSION &&
        protocol.metric == protocol.id && definitions.first { it.id == protocol.id }.unit == protocol.unit &&
        protocol.guided == null && !protocol.audioRequired
    fun offersFor(protocol: TestProtocol, selection: CapacitySelection): Boolean = supports(protocol) && definitions.any { d ->
        d.id == protocol.id && d.capacityId == selection.capacityId && d.facets == selection.facets &&
            (selection.scopeId == null || selection.scopeId == d.scopeId) && (selection.metric == null || selection.metric == d.id) &&
            (protocol.id != "run_continuous_minutes" || selection.scopeId == d.scopeId || selection.metric == d.id)
    }
    fun comparabilityKeys(protocol: TestProtocol): Set<String> = if (!supports(protocol)) emptySet() else when (protocol.id) {
        "split_longitudinal_gap" -> setOf("side", "surface")
        "split_straddle_gap" -> setOf("surface")
        "side_plank_hold" -> setOf("side")
        "run_continuous_minutes" -> setOf("terrain")
        "ascent_rate_segment" -> setOf("segment_id", "modality")
        else -> emptySet()
    }
    /** Builds a request tuple only, never an observation; no weather, height or prose is guessed. */
    fun comparisonSelection(protocol: TestProtocol, fields: Map<String, String>): CapacitySelection? {
        if (!supports(protocol) || fields.keys != comparabilityKeys(protocol) || fields.values.any { it.isBlank() || it.length > 200 }) return null
        val c = ManualProtocolConditions(protocol.id,
            axis = when (protocol.id) { "split_longitudinal_gap" -> "flexion"; "split_straddle_gap" -> "abduction"; else -> null },
            side = fields["side"], surface = fields["surface"], terrain = fields["terrain"], modality = fields["modality"], segmentId = fields["segment_id"])
        if (c.side != null && c.side !in setOf("left", "right")) return null
        val d = definition(c) ?: return null
        return CapacitySelection(d.capacityId, d.facets, d.scopeId, d.id,
            mapOf("protocol" to protocol.id, "protocol_version" to VERSION) + fields +
                if (protocol.id == "squat_bodyweight_max") mapOf("load" to "bodyweight") else emptyMap())
    }
    fun definition(c: ManualProtocolConditions): Definition? = when (c.protocol) {
        "split_longitudinal_gap" -> Definition(c.protocol, "cm", "mechanics.hip_mobility", mapOf("axis" to "flexion"), D35Methods.hipScope("flexion"))
        "split_straddle_gap" -> Definition(c.protocol, "cm", "mechanics.hip_mobility", mapOf("axis" to "abduction"), D35Methods.hipScope("abduction"))
        "side_plank_hold" -> Definition(c.protocol, "s", "muscle.core_stability", emptyMap(), "muscle.core_stability:side_plank_hold", 90.0)
        "squat_bodyweight_max" -> Definition(c.protocol, "répétitions", "muscle.strength_endurance", emptyMap(), "muscle.strength_endurance:squat_bodyweight_repetitions", 100.0)
        "run_continuous_minutes" -> Definition(c.protocol, "min", "energy.aerobic_base", mapOf("modality" to "run"), "energy.aerobic_base:continuous_running_duration:modality_run", 60.0)
        "ascent_rate_segment" -> if (c.modality in setOf("walk", "run")) Definition(c.protocol, "m/h", "terrain.ascent", mapOf("modality" to c.modality!!), "terrain.ascent:segment_ascent_rate:modality_${c.modality}") else null
        else -> null
    }
    fun valid(c: ManualProtocolConditions): Boolean {
        fun text(value: String?) = value?.let { it.isNotBlank() && it.length <= 200 } == true
        val clean = when (c.protocol) {
            "split_longitudinal_gap" -> ManualProtocolConditions(c.protocol, "flexion", c.side, c.surface).takeIf { c.side in setOf("left", "right") && text(c.surface) }
            "split_straddle_gap" -> ManualProtocolConditions(c.protocol, "abduction", surface = c.surface).takeIf { text(c.surface) }
            "side_plank_hold" -> ManualProtocolConditions(c.protocol, side = c.side).takeIf { c.side in setOf("left", "right") }
            "squat_bodyweight_max" -> ManualProtocolConditions(c.protocol)
            "run_continuous_minutes" -> ManualProtocolConditions(c.protocol, terrain = c.terrain).takeIf { text(c.terrain) }
            "ascent_rate_segment" -> ManualProtocolConditions(c.protocol, modality = c.modality, segmentId = c.segmentId, ascentM = c.ascentM, weather = c.weather)
                .takeIf { c.modality in setOf("walk", "run") && text(c.segmentId) && text(c.weather) && c.ascentM?.let { it.isFinite() && it >= 200 } == true }
            else -> null
        }
        return clean == c && definition(c) != null
    }
    fun benchmarkConditions(c: ManualProtocolConditions): BenchmarkConditions {
        require(valid(c))
        return BenchmarkConditions(descriptionFr(c), warmupDose = 0, manual = c)
    }
    fun descriptionFr(c: ManualProtocolConditions): String = when (c.protocol) {
        "split_longitudinal_gap" -> "Grand écart longitudinal · jambe avant ${if (c.side == "left") "gauche" else "droite"} · sol : ${c.surface}"
        "split_straddle_gap" -> "Écart facial · axe abduction · sol : ${c.surface}"
        "side_plank_hold" -> "Planche latérale · côté ${if (c.side == "left") "gauche" else "droit"}"
        "squat_bodyweight_max" -> "Squats au poids du corps · sans lest"
        "run_continuous_minutes" -> "Course continue · terrain : ${c.terrain}"
        "ascent_rate_segment" -> "Montée · ${c.modality} · segment ${c.segmentId} · ${c.ascentM} m de D+ · météo : ${c.weather}"
        else -> "Protocole non qualifié"
    }
    fun evidenceConditions(c: ManualProtocolConditions): Map<String, String> = buildMap {
        put("protocol", c.protocol); put("protocol_version", VERSION); put("measure_description", descriptionFr(c))
        c.side?.let { put("side", it) }; c.surface?.let { put("surface", it) }; c.terrain?.let { put("terrain", it) }
        c.modality?.let { put("modality", it) }; c.segmentId?.let { put("segment_id", it) }; c.ascentM?.let { put("ascent_m", it.toString()) }
        c.weather?.let { put("weather", it) }
        if (c.protocol == "squat_bodyweight_max") put("load", "bodyweight")
    }
    fun selection(c: ManualProtocolConditions): CapacitySelection {
        require(valid(c)); val d = definition(c)!!
        val all = evidenceConditions(c)
        val keys = when (c.protocol) {
            "split_longitudinal_gap" -> setOf("side", "surface")
            "split_straddle_gap" -> setOf("surface")
            "side_plank_hold" -> setOf("side")
            "run_continuous_minutes" -> setOf("terrain")
            "ascent_rate_segment" -> setOf("segment_id", "modality")
            else -> setOf("load")
        }
        return CapacitySelection(d.capacityId, d.facets, d.scopeId, d.id, all.filterKeys { it in keys || it in setOf("protocol", "protocol_version") })
    }
    fun qualified(pack: Pack, test: TestResult): ManualProtocolConditions? {
        val c = test.conditions?.manual?.takeIf(::valid) ?: return null
        val d = definition(c) ?: return null
        val p = pack.tests.singleOrNull { it.id == test.protocol } ?: return null
        if (!supports(p) || c.protocol != p.id || test.version != VERSION || p.metric != d.id || p.unit != d.unit ||
            !test.value.isFinite() || test.value < 0 || d.maximum?.let { test.value > it } == true ||
            c.protocol == "ascent_rate_segment" && test.value <= 0 || c.protocol == "squat_bodyweight_max" && test.value % 1.0 != 0.0 ||
            test.context != "standardized" || !test.warmupDone || !test.respected || test.deviations.isNotEmpty() ||
            (test.attempt != null && test.attempt != test.id) || !BenchmarkReducer.validResult(test)) return null
        return c
    }

    internal fun evidence(prepared: Prepared, registry: CandidateCapacityRegistry): List<CapacityEvidence> {
        val testRevisions = revisionIndex(prepared.entries.filter { it.kind == "test" })
        return prepared.tests.flatMap { test ->
            val binding = registry.tests[test.protocol]?.takeIf { it.id in ids && it.version == VERSION } ?: return@flatMap emptyList()
            val context = qualified(prepared.pack, test)
            binding.links.filter { context == null || it.scopeId == definition(context)?.scopeId }.map { link ->
                CapacityEvidence("d35-test:${test.id}:${link.scopeId}", link.capacityId, link.facets, link.scopeId,
                    if (test.value.isFinite()) listOf(CapacityDatum(binding.metric, test.value, binding.unit)) else emptyList(),
                    if (test.context == "standardized") CapacityNature.MEASUREMENT else CapacityNature.DECLARATION,
                    listOf(SourceRef("test", test.id, testRevisions[test.id], test.at)),
                    if (context != null) evidenceConditions(context) else mapOf("protocol" to test.protocol, "protocol_version" to test.version),
                    context != null, listOf(link.limit) + if (context == null) listOf("D35_MANUAL_CONDITIONS_UNMET") else emptyList(),
                    "D35 manual protocol / BenchmarkReducer")
            }
        }
    }
}
