package com.programmesport

/** Projection of P8's already gated, deduplicated canonical facts, once per read. */
internal object CandidateCapacitySources {
    fun collect(prepared: Prepared, registry: CandidateCapacityRegistry): List<CapacityEvidence> = buildList {
        // A guided attempt deliberately shares an entity across benchmark, activity and test.
        // Select the revision within the source's canonical kind before looking up its entity.
        val revisionsByKind = prepared.entries.groupBy { it.kind }.mapValues { revisionIndex(it.value) }
        fun source(kind: String, id: String, at: Long) =
            SourceRef(kind, id, revisionsByKind[kind]?.get(id), at)
        prepared.activities.filter { it.state == ActivityState.COMPLETED }.forEach { a ->
            val nature = sourceNature(a.sources)
            val data = buildList {
                a.distanceM?.takeIf { it.isFinite() && it >= 0 }?.let { add(CapacityDatum("distance_m", it, "m")) }
                a.duration?.takeIf { it >= 0 }?.let { add(CapacityDatum("duration_s", it.toDouble(), "s")) }
                a.carriedKg?.takeIf { it.isFinite() && it >= 0 }?.let { add(CapacityDatum("carried_kg", it, "kg")) }
            }
            val refs = listOf(source("activity", a.id, a.at)) + a.sources.map { s ->
                SourceRef("source:${s.name}", s.recordId ?: a.id, null, s.at)
            }
            registry.sports[a.sport].orEmpty().forEach { link ->
                add(CapacityEvidence("activity:${a.id}:${link.capacityId}", link.capacityId, link.facets,
                    link.scopeId, data, nature, refs, mapOf("modality" to a.sport, "context" to a.context), false,
                    listOf(link.limit, "ACTIVITY_IS_NOT_A_CAPACITY_TEST") +
                        (if (a.conflicts.isNotEmpty() || a.reviewState != ReviewState.VERIFIED) listOf("SOURCE_CONFLICT") else emptyList()),
                    "journal/P8"))
            }
            a.sets.filter { it.at <= prepared.now }.forEach { set ->
                val setData = buildList {
                    set.reps?.takeIf { it >= 0 }?.let { add(CapacityDatum("reps", it.toDouble(), "répétitions")) }
                    set.seconds?.takeIf { it >= 0 }?.let { add(CapacityDatum("hold_s", it.toDouble(), "s")) }
                    set.distanceM?.takeIf { it.isFinite() && it >= 0 }?.let { add(CapacityDatum("distance_m", it, "m")) }
                    set.load.kg?.takeIf { it.isFinite() && it >= 0 }?.let {
                        add(CapacityDatum(if (set.load.kind == LoadKind.PAIR) "load_per_hand_kg" else "load_kg", it, "kg"))
                    }
                }
                val conditions = buildMap {
                    put("exercise", set.exercise); put("loadKind", set.load.kind.name)
                    put("perSide", set.perSide.toString()); put("context", set.context)
                    set.load.equipment?.let { put("equipment", it) }
                    set.load.tare?.let { put("tareKg", it.toString()) }
                    set.load.band?.let { put("band", it) }
                }
                registry.exercises[set.exercise].orEmpty().forEach { link ->
                    add(CapacityEvidence("set:${a.id}:${set.id}:${link.capacityId}", link.capacityId, link.facets,
                        link.scopeId, setData, CapacityNature.DECLARATION,
                        listOf(source("activity", a.id, a.at), source("set", set.id, set.at)), conditions, false,
                        listOf(link.limit, "DECLARED_SERIES_NOT_MAXIMUM_CAPACITY") +
                            (if (!set.load.valid()) listOf("LOAD_INVALID") else emptyList()), "journal/P8"))
                }
            }
        }
        val protocols = prepared.pack.tests.associateBy { it.id }
        prepared.tests.forEach { test ->
            val binding = registry.tests[test.protocol] ?: return@forEach
            val protocol = protocols[test.protocol]
            val course = test.conditions?.course
            val valid = protocol != null && binding.version != null && test.version == binding.version &&
                protocol.version == test.version && protocol.metric == binding.metric && protocol.unit == binding.unit &&
                BenchmarkReducer.validResult(test) && test.value >= 0 && test.respected && test.warmupDone &&
                test.context == "standardized" && test.attempt == test.id && test.deviations.isEmpty() && test.conditions != null &&
                (protocol.guided?.mode?.isRun != true ||
                    (course?.flat == true && course.measured)) &&
                // D42 named distances are new protocols, never labels for historical 21/42 km results.
                (protocol.id !in setOf("run_half_marathon_21097p5", "run_marathon_42195") ||
                    RunningGoals.eligible(protocol, test, prepared.now)) &&
                (com.programmesport.chemin.c5.D35LegacyMethods.bindings.none { it.id == test.protocol } ||
                    com.programmesport.chemin.c5.D35LegacyMethods.qualified(protocol, test, prepared.now))
            val conditions = buildMap {
                put("protocol", test.protocol); put("protocolVersion", test.version)
                put("protocol_version", test.version)
                test.context?.let { put("context", it) }
                test.conditions?.let {
                    put("description", it.description)
                    // Preserve the declared identity verbatim: no grip interpretation or default.
                    if (test.protocol == "hang_max") put("grip", it.description)
                }
                // This is the canonical protocol's load condition, not a measured body mass.
                if (test.protocol == "hang_max" && protocol?.guided?.mode == BenchmarkMode.HOLD &&
                    protocol.guided?.exercise == "dead_hang" && binding.version != null &&
                    test.version == binding.version && protocol.version == test.version) {
                    put("load", "bodyweight")
                }
                test.conditions?.course?.let { c ->
                    put("terrain", c.surface); put("flat", c.flat.toString()); put("measured", c.measured.toString())
                }
            }
            binding.links.forEach { link ->
                add(CapacityEvidence("test:${test.id}:${link.capacityId}", link.capacityId, link.facets, link.scopeId,
                    if (test.value.isFinite()) listOf(CapacityDatum(binding.metric, test.value, binding.unit)) else emptyList(),
                    CapacityNature.MEASUREMENT, listOf(source("test", test.id, test.at)), conditions,
                    valid && link.assessment == "QUALIFIED_PROTOCOL",
                    listOf(link.limit) + (if (!valid) listOf("TEST_CONDITIONS_OR_VERSION_UNMET") else emptyList()) +
                        (if (link.assessment != "QUALIFIED_PROTOCOL") listOf("PROXY_ONLY") else emptyList()), "BenchmarkReducer/P8"))
            }
        }
        // Observations are exact metrics, not inferred via display names or broad quality transfers.
        // C0 currently binds no Health metric to a capacity; HRV cannot become HRR.
        prepared.observations.forEach { o ->
            registry.tests.values.filter { it.metric == o.metric && it.unit == o.unit }.forEach { binding ->
                binding.links.forEach { link ->
                    add(CapacityEvidence("observation:${o.id}:${link.capacityId}", link.capacityId, emptyMap(), null,
                        if (o.value.isFinite()) listOf(CapacityDatum(o.metric, o.value, o.unit)) else emptyList(),
                        sourceNature(listOf(o.source)),
                        listOf(source("observation", o.id, o.at), SourceRef("source:${o.source.name}", o.source.recordId ?: o.id, null, o.source.at)),
                        emptyMap(), false, listOf("OBSERVATION_HAS_NO_PROTOCOL_CONDITIONS"), "HealthGate/P8"))
                }
            }
        }
    }.distinct().sortedBy { it.id }

    private fun sourceNature(sources: List<Source>): CapacityNature = when {
        sources.isEmpty() -> CapacityNature.UNKNOWN
        sources.any { it.origin == Origin.ESTIMATED } -> CapacityNature.ESTIMATION
        sources.all { it.origin == Origin.MEASURED } -> CapacityNature.MEASUREMENT
        sources.all { it.origin in setOf(Origin.MANUAL, Origin.ASSISTANT) } -> CapacityNature.DECLARATION
        else -> CapacityNature.UNKNOWN // An import or calculation alone does not establish measurement nature.
    }
}
