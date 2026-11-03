package com.programmesport

/** Deterministic read-only C3. No text parser, planner, runtime activation or retained cache. */
object CandidateCapacityReader {
    /** An answer is not a measurement or canonical correction. No journal mutation here. */
    fun readAnswer(question: CapacityQuestion, answer: CapacityAnswer): CapacityAnswerReading {
        require(answer in question.answers)
        return when (answer) {
            CapacityAnswer.I_DO_NOT_KNOW -> CapacityAnswerReading(question.id, answer, "UNKNOWN_RETAINED",
                "D'accord, on laisse ça inconnu. Rien n'est deviné.")
            CapacityAnswer.ANSWERED -> CapacityAnswerReading(question.id, answer, "CANONICAL_UPDATE_AND_REREAD_REQUIRED",
                "Noté comme déclaré. Une mesure le confirmera.")
            CapacityAnswer.MEASURE_INSTEAD -> CapacityAnswerReading(question.id, answer, "QUALIFICATION_AND_PREREQUISITES_REQUIRED",
                "Le test existe ; on vérifie qu'il te convient avant de le proposer.")
        }
    }

    fun read(
        pack: Pack, journal: SelfJournal, registry: CandidateCapacityRegistry,
        selections: List<CapacitySelection>, context: CapacityReadContext,
    ): CandidateCapacityReport {
        require(selections.size <= 256) { "At most 256 explicit selections per read" }
        val now = context.clock.millis()
        val window = context.window
        val limits = mutableListOf("READ_ONLY_CAPACITY_PROJECTION", "NO_RUNTIME_REGISTRATION", "NO_PRESCRIPTION", "NO_FITNESS_SCORE")
        val count = journal.input.activities.size.toLong() + journal.tests.size + journal.observations.size +
            journal.entries.size + journal.input.pain.size + journal.input.activities.sumOf {
                it.sets.size.toLong() + it.sources.size + it.fieldSources.size
            }
        val bounded = count <= window.maxRecords
        if (!bounded) limits += "RECORD_BOUND_EXCEEDED"
        fun admitted(at: Long) = at >= window.fromInclusive && at < window.untilExclusive && at <= now
        val deleted = if (!bounded) emptySet() else journal.entries.groupBy { it.entity }.values.mapNotNull { rows ->
            rows.maxWithOrNull(compareBy<Entry>({ it.recorded }, { it.id }))?.takeIf { it.deleted }?.entity
        }.toSet()
        fun excluded(kind: String, id: String) = id in deleted || "$kind:$id" in deleted ||
            id in context.excludedSourceIds || "$kind:$id" in context.excludedSourceIds
        fun <T> unambiguous(rows: List<T>, id: (T) -> String): List<T> = rows.groupBy(id).toSortedMap().values.mapNotNull { group ->
            val unique = group.distinct()
            if (unique.size == 1) unique.first() else { limits += "AMBIGUOUS_SOURCE_ID"; null }
        }
        // The incoming journal is the current materialized canonical snapshot, never an archive replay.
        val activities = if (!bounded) emptyList() else unambiguous(journal.input.activities.filter {
            admitted(it.at) && !excluded("activity", it.id) && it.sources.none { s ->
                s.recordId != null && s.recordId in context.excludedSourceIds
            }
        }) { it.id }.map { a -> a.copy(sets = a.sets.filter { admitted(it.at) && !excluded("set", it.id) }) }
        val tests = if (!bounded) emptyList() else unambiguous(journal.tests.filter { admitted(it.at) && !excluded("test", it.id) }) { it.id }
        val observations = if (!bounded) emptyList() else unambiguous(journal.observations.filter {
            admitted(it.at) && !excluded("observation", it.id) && it.source.recordId !in context.excludedSourceIds
        }) { it.id }
        val filtered = journal.copy(
            input = journal.input.copy(activities = activities,
                settings = journal.input.settings.copy(timeZoneId = context.zone.id),
                pain = if (!bounded) emptyList() else journal.input.pain.filter { it.at <= now && !excluded("pain", it.id) }),
            tests = tests, observations = observations, engagements = emptyList(),
            entries = if (bounded) journal.entries else emptyList(),
        )
        val prepared = SelfCompute.prepare(pack, filtered, now, coach = false)
        if (prepared.withheldHealth > 0) limits += "HEALTH_NOT_READ"
        if (deleted.isNotEmpty() || context.excludedSourceIds.isNotEmpty()) limits += "EXCLUDED_OR_DELETED_SOURCES"
        val d35 = com.programmesport.chemin.c5.D35ManualProtocols
        val submax = com.programmesport.chemin.c5.D35PushupSubmax.evidence(prepared, registry)
        val representedSubmaxSources = submax.flatMap { it.sources }.map { it.id }.toSet()
        val ordinary = CandidateCapacitySources.collect(prepared, registry).filterNot { evidence ->
            evidence.id.startsWith("test:") && evidence.data.any { it.metric in d35.ids } &&
                registry.tests.values.any { it.metric == evidence.data.firstOrNull()?.metric && it.version == d35.VERSION } ||
                evidence.conditions["protocol"] == com.programmesport.chemin.c5.D35PushupSubmax.ID &&
                    evidence.sources.any { it.id in representedSubmaxSources }
        }
        val byCapacity = (ordinary + d35.evidence(prepared, registry) + submax).groupBy { it.capacityId }
        val states = selections.distinct().sortedBy(::selectionKey).map { selection ->
            state(selection, byCapacity[selection.capacityId].orEmpty(), registry, context, now,
                limits.filter { it in setOf("RECORD_BOUND_EXCEEDED", "AMBIGUOUS_SOURCE_ID", "HEALTH_NOT_READ", "EXCLUDED_OR_DELETED_SOURCES") })
        }
        val questions = CandidateCapacityQuestions.select(states)
        return CandidateCapacityReport(now, context.zone.id, context.canonicalRevision, registry.version, states,
            questions.filter { it.status == CapacityQuestionStatus.USEFUL }.take(3),
            questions.filter { it.status == CapacityQuestionStatus.DEFERRED } +
                questions.filter { it.status == CapacityQuestionStatus.USEFUL }.drop(3).map {
                    it.copy(status = CapacityQuestionStatus.DEFERRED, whyFr = "Limite de trois questions ; ${it.whyFr}")
                },
            measurements(states, registry, pack, prepared), SelfCompute.constraints(prepared), prepared.duplicates,
            limits.distinct().sorted())
    }

    private fun state(
        selection: CapacitySelection, candidates: List<CapacityEvidence>, registry: CandidateCapacityRegistry,
        context: CapacityReadContext, now: Long, inputLimits: List<String>,
    ): CandidateCapacityState {
        val reasons = inputLimits.toMutableList()
        val definition = registry.capacities[selection.capacityId]
        if (definition == null) reasons += "CAPACITY_UNREGISTERED"
        else {
            selection.facets.forEach { (key, value) ->
                if (key !in definition.facets || value !in definition.facets[key].orEmpty()) reasons += "FACET_UNREGISTERED:$key=$value"
            }
            definition.facets.keys.filter { it !in selection.facets && it !in definition.optionalFacetKeys }.forEach { reasons += "FACET_UNSPECIFIED:$it" }
        }
        val scope = selection.scopeId?.let { registry.scopes[it] }
        if (selection.scopeId != null) {
            if (scope == null) reasons += "SCOPE_UNREGISTERED"
            else {
                if (scope.status != "APPROVED_BY_CLAUDE") reasons += "SCOPE_NOT_APPROVED"
                if (scope.capacityId != selection.capacityId || scope.facets != selection.facets) reasons += "SCOPE_TUPLE_MISMATCH"
            }
        }
        val rule = context.validityRules[selectionKey(selection)]
        if (rule == null) reasons += "VALIDITY_POLICY_UNDECIDED"
        if (selection.metric == null) reasons += "OBSERVABLE_UNSPECIFIED"
        val truncated = candidates.size > context.maxEvidencePerCapacity
        if (truncated) reasons += "EVIDENCE_BOUND_EXCEEDED"
        // Keep newest observations in bounded detail; never conclude from a truncated set.
        val readings = candidates.sortedWith(compareByDescending<CapacityEvidence> { it.sources.mapNotNull { s -> s.at }.maxOrNull() ?: Long.MIN_VALUE }
            .thenBy { it.id }).take(context.maxEvidencePerCapacity).map { evidence ->
            val differences = mutableListOf<String>()
            var different = false
            selection.facets.forEach { (k, v) ->
                val found = evidence.facets[k]
                if (found == null) differences += "MISSING_FACET:$k"
                else if (found != v) { differences += "DIFFERENT_FACET:$k"; different = true }
            }
            val conditions = scope?.conditions.orEmpty() + selection.conditions
            conditions.forEach { (k, v) ->
                val found = evidence.conditions[k] ?: evidence.facets[k]
                if (found == null) differences += "MISSING_CONDITION:$k"
                else if (found != v) { differences += "DIFFERENT_CONDITION:$k"; different = true }
            }
            if (selection.scopeId != null && evidence.scopeId != selection.scopeId) {
                differences += "DIFFERENT_SCOPE"; different = true
            }
            if (!evidence.direct) differences += "INDICATOR_NOT_CAPACITY_MEASUREMENT"
            if (evidence.data.none { it.metric == selection.metric }) differences += "OBSERVABLE_NOT_MEASURED"
            if ("SOURCE_CONFLICT" in evidence.limits) differences += "SOURCE_CONFLICT"
            val at = evidence.sources.firstOrNull()?.at
            val age = at?.let { now - it }
            val freshness = when {
                age == null || rule == null -> CapacityFreshness.POLICY_UNDECIDED
                age < rule.maximumAgeMs -> CapacityFreshness.CURRENT_BY_RULE
                else -> CapacityFreshness.HISTORICAL_BY_RULE
            }
            CapacityEvidenceReading(evidence,
                if (different) CapacityComparison.DIFFERENT else if (differences.isNotEmpty()) CapacityComparison.UNRESOLVED else CapacityComparison.EXACT,
                freshness, age, differences.sorted())
        }
        val comparable = readings.filter { it.comparison == CapacityComparison.EXACT }
        val latestAt = comparable.maxOfOrNull { it.evidence.sources.first().at ?: Long.MIN_VALUE }
        val latest = comparable.filter { it.evidence.sources.first().at == latestAt }
        val values = latest.flatMap { it.evidence.data.filter { d -> d.metric == selection.metric } }.distinct()
        if (values.size > 1) reasons += "CONTRADICTORY_EVIDENCE"
        if (latest.map { it.evidence.conditions }.distinct().size > 1) reasons += "COMPARISON_CONDITIONS_UNRESOLVED"
        val blocked = reasons.any { it != "VALIDITY_POLICY_UNDECIDED" && it != "HEALTH_NOT_READ" && it != "EXCLUDED_OR_DELETED_SOURCES" }
        val winner = if (!blocked && values.size == 1) latest.firstOrNull() else null
        if (winner == null && reasons.none { it == "CONTRADICTORY_EVIDENCE" }) reasons += "INSUFFICIENT_COMPARABLE_EVIDENCE"
        val sources = winner?.let { latest.flatMap { row -> row.evidence.sources }.distinct().sortedWith(compareBy({ it.kind }, { it.id }, { it.at })) }.orEmpty()
        val freshness = winner?.freshness ?: CapacityFreshness.POLICY_UNDECIDED
        return CandidateCapacityState(selection, if (winner != null) values.single() else null,
            winner?.evidence?.nature ?: CapacityNature.UNKNOWN, winner?.evidence?.sources?.firstOrNull()?.at,
            if (winner != null && rule != null && latestAt != null && latestAt <= Long.MAX_VALUE - rule.maximumAgeMs) latestAt + rule.maximumAgeMs else null,
            freshness, winner?.comparison ?: if (readings.isNotEmpty() && readings.all { it.comparison == CapacityComparison.DIFFERENT }) CapacityComparison.DIFFERENT else CapacityComparison.UNRESOLVED,
            sources, readings,
            (readings.flatMap { it.evidence.limits } + reasons + listOf("NO_READINESS_OR_PATH_INFERENCE")).distinct().sorted(),
            reasons.distinct().sorted(),
            if (winner == null) "Pas assez de mesures comparables pour le dire."
            else "${values.single().value} ${values.single().unit}, observé le ${civilDate(latestAt!!, context.zone)}, source ${sources.joinToString { it.id }}. Grandeur ${values.single().metric} seulement ; validité ${rule?.id ?: "à arbitrer"}. Aucun niveau de préparation déduit.")
    }

    private fun measurements(states: List<CandidateCapacityState>, registry: CandidateCapacityRegistry, pack: Pack, prepared: Prepared): List<CapacityMeasurementProposal> =
        states.filter { it.value == null || it.freshness != CapacityFreshness.CURRENT_BY_RULE }.flatMap { state ->
            registry.tests.values.sortedBy { it.id }.flatMap { binding ->
                binding.links.filter { it.capacityId == state.selection.capacityId && it.facets == state.selection.facets &&
                    (state.selection.scopeId == null || it.scopeId == state.selection.scopeId) &&
                    (state.selection.metric == null || state.selection.metric == binding.metric) }.map { link ->
                    val protocol = pack.tests.find { it.id == binding.id }
                    val scope = registry.scopes[link.scopeId]
                    val manual = protocol?.let { com.programmesport.chemin.c5.D35ManualProtocols.supports(it) ||
                        com.programmesport.chemin.c5.D35PushupSubmax.supports(it) } == true
                    val qualified = link.assessment == "QUALIFIED_PROTOCOL" && (protocol?.guided != null || manual) &&
                        protocol != null &&
                        protocol.version == binding.version && protocol.metric == binding.metric && protocol.unit == binding.unit
                    val canCheck = qualified && scope?.status == "APPROVED_BY_CLAUDE" && binding.id in scope.protocolIds
                    val causes = if (canCheck && protocol != null && !manual) BenchmarkPlanning(pack, prepared.now).causes(protocol,
                        SelfCompute.filteredInput(prepared.journal, prepared.activities), emptyList()).map { it.engineText } else emptyList()
                    val status = when {
                        !qualified -> CapacityMeasureStatus.UNQUALIFIED
                        scope?.status != "APPROVED_BY_CLAUDE" -> CapacityMeasureStatus.CLOSED_SCOPE
                        binding.id !in scope.protocolIds -> CapacityMeasureStatus.UNQUALIFIED
                        causes.isNotEmpty() -> CapacityMeasureStatus.PREREQUISITES_UNMET
                        else -> CapacityMeasureStatus.CANDIDATE_ONLY
                    }
                    CapacityMeasurementProposal(binding.id, protocol?.version, state.selection, binding.metric, binding.unit,
                        if (manual && canCheck) listOf("Résultat manuel : relire les consignes et saisir uniquement une mesure réellement faite, avec ses conditions ; aucun test guidé ni séance n’est lancé.")
                        else if (canCheck) causes.ifEmpty { listOf("BenchmarkPlanning : aucun refus observé dans cette lecture ; revérification nécessaire avant toute exécution.") }
                        else listOf("Prérequis non évalués : qualification et périmètre exigés avant appel de la garde BenchmarkPlanning."),
                        listOf(link.limit, "DOCUMENTARY_ONLY_NO_TEST_EXECUTION", "NO_TEST_SCHEDULING"),
                        if (protocol?.id == com.programmesport.chemin.c5.D35PushupSubmax.ID) "D35 docs/le-chemin/DECISION-CLAUDE-C5-V1.md §1 ; CW-UX27-035 ; pack ${pack.id}@${pack.version}"
                        else if (manual) "D35 docs/le-chemin/DECISION-CLAUDE-C5-V1.md §3 ; pack ${pack.id}@${pack.version}"
                        else "C0 ${registry.version}/bindings.tests/${binding.id}; pack ${pack.id}@${pack.version}",
                        link.assessment, status)
                }
            }
        }
}

internal fun selectionKey(selection: CapacitySelection): String =
    listOf(selection.capacityId, selection.facets.toSortedMap().toString(), selection.scopeId.orEmpty(),
        selection.metric.orEmpty(), selection.conditions.toSortedMap().toString()).joinToString("|")
