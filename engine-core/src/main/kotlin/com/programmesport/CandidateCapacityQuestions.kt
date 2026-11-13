package com.programmesport

/** Rules describe an evaluation consequence. Path/dose value remains explicitly deferred. */
internal object CandidateCapacityQuestions {
    fun select(states: List<CandidateCapacityState>): List<CapacityQuestion> = states.mapNotNull { state ->
        if (state.value != null && state.freshness == CapacityFreshness.CURRENT_BY_RULE &&
            state.comparison == CapacityComparison.EXACT) return@mapNotNull null
        val evidence = state.evidence
        val missing = evidence.flatMap { it.reasons }.filter { it.startsWith("MISSING_") }.distinct().sorted()
        val blocked = state.absentReasons.any { it.startsWith("CAPACITY_UNREGISTERED") || it.startsWith("FACET_") ||
            it.startsWith("SCOPE_") || it.endsWith("BOUND_EXCEEDED") || it == "AMBIGUOUS_SOURCE_ID" }
        val conflict = "CONTRADICTORY_EVIDENCE" in state.absentReasons
        val usefulComparison = missing.isNotEmpty() && evidence.any { row ->
            row.evidence.direct && row.evidence.data.any { it.metric == state.selection.metric } &&
                row.reasons.all { it.startsWith("MISSING_") }
        }
        val rule = when {
            !blocked && conflict -> CapacityQuestionRule.RESOLVE_CONFLICT
            !blocked && usefulComparison -> CapacityQuestionRule.CLARIFY_COMPARISON
            else -> CapacityQuestionRule.PATH_REQUIRES_C4
        }
        val useful = rule != CapacityQuestionRule.PATH_REQUIRES_C4
        val prompt = when (rule) {
            CapacityQuestionRule.RESOLVE_CONFLICT -> "Deux mesures du même jour ne disent pas la même chose. Laquelle corriger dans ton journal ?"
            CapacityQuestionRule.CLARIFY_COMPARISON -> "Dans quelles conditions as-tu fait cette mesure (${missing.map(::conditionFr).distinct().joinToString()}) ?"
            CapacityQuestionRule.PATH_REQUIRES_C4 -> "Information différée : la valeur d'une nouvelle réponse pour le chemin reste à démontrer."
        }
        val why = when (rule) {
            CapacityQuestionRule.RESOLVE_CONFLICT -> "Je ne choisis pas à ta place entre deux valeurs. Corrige-en une et je relis."
            CapacityQuestionRule.CLARIFY_COMPARISON -> "Une observation exacte existe ; ces conditions manquantes empêchent de décider si elle est comparable."
            CapacityQuestionRule.PATH_REQUIRES_C4 -> "Un champ vide ne suffit pas à justifier une question. Ce lecteur n'évalue pas la conséquence d'une réponse sur un chemin ; les décisions de périmètre/validité restent explicites."
        }
        CapacityQuestion("c3q-" + sha256(selectionKey(state.selection) + rule).take(16), state.selection,
            if (conflict) listOf("CANONICAL_CORRECTION") else missing.ifEmpty { listOf("DEMONSTRATED_DECISION_CONSEQUENCE") },
            prompt, why, evidence.map { it.evidence.id }.sorted(),
            if (useful) "Peut permettre ou refuser la comparaison de l'observation ; aucun effet sur une dose ou un chemin n'est établi."
            else "DEFERRED : conséquence sur le chemin non évaluée par ce lecteur.", rule,
            if (conflict) 0 else if (useful) 1 else 2,
            if (conflict) "Intégrité de la preuve avant comparaison." else if (useful) "Condition qui décide de la comparabilité." else "Aucune conséquence sur le chemin évaluée par ce lecteur.",
            if (useful) CapacityQuestionStatus.USEFUL else CapacityQuestionStatus.DEFERRED,
            listOf(CapacityAnswer.ANSWERED, CapacityAnswer.I_DO_NOT_KNOW))
    }.sortedWith(compareBy({ it.priority }, { it.id }))

    /** Presentation of known comparison fields only; the original codes stay in missingInformation. */
    private fun conditionFr(reason: String): String = when (reason.substringAfter(':')) {
        "equipment" -> "matériel"
        "terrain" -> "terrain"
        "grip" -> "prise"
        "load", "loadKind" -> "charge"
        "protocol" -> "test réalisé"
        "protocol_version", "protocolVersion" -> "version du test"
        "course" -> "parcours"
        "axis" -> "mouvement"
        "modality" -> "discipline"
        else -> "conditions de la mesure"
    }
}
