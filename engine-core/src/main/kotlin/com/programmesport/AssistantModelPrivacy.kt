package com.programmesport

/** CW-ASSISTANT-006: consent at the model-data boundary, not a presentation policy.
 * Observation provenance is not a typed health/non-health discriminator in the legacy
 * journal. Denial therefore withholds all observation measurements from automatic
 * model context; it never edits the journal or converts an absent value to zero.
 * User-authored text and previously shared conversation history are separate inputs.
 */
object AssistantModelPrivacy {
    fun sources(sources: AthleteSources): AthleteSources =
        if (sources.settings.assistantHealthAccess) sources
        // V1.1 lot 0 : les douleurs déclarées sont une donnée de santé ; accès coupé, elles ne partent pas au modèle.
        else sources.copy(observations = emptyList(), pain = emptyList(), activities = sources.activities.filter(::outsideHealth))

    fun world(world: AssistantWorld): AssistantWorld =
        if (world.settings.assistantHealthAccess) world else world.copy(observations = emptyList(), activities = world.activities.filter(::outsideHealth),
            input = world.input.copy(activities = world.input.activities.filter(::outsideHealth),
                settings = world.input.settings.copy(assistantHealthAccess = false)))

    fun containsHealth(activity: Activity): Boolean {
        val provenance = activity.sources + activity.fieldSources.values
        return provenance.any { it.dataDomain == SourceDataDomain.HEALTH ||
            it.origin in setOf(Origin.IMPORTED, Origin.MEASURED) && it.dataDomain != SourceDataDomain.USER_FILE } ||
            activity.rawObservationIds.isNotEmpty() && provenance.none { it.dataDomain == SourceDataDomain.USER_FILE }
    }
    private fun outsideHealth(activity: Activity) = !containsHealth(activity)

    fun automaticallyContainsHealth(turn: AssistantTurn): Boolean = turn.healthContextUsed == true ||
        turn.selectedContext?.kind == "health_metric" || turn.engineFacts.any { AssistantHealthAnalysis.VERSION in it } ||
        turn.engineFacts.any(::containsHealthFacts) || AssistantPrivacyPolicy.privateTurn(turn) ||
        turn.healthContextUsed == null && turn.engineReport.engine == AssistantEngine.LOCAL_MODEL

    /** These are automatic domain facts, not the person's voluntary message. Keep the safe
     * computation local instead of pretending that a rewritten preface redacted its result. */
    fun planContainsHealth(plan: AssistantTurnPlan): Boolean = plan.topic == AssistantTopic.PAIN ||
        plan.facts.any(::containsHealthFacts)

    fun containsHealthFacts(text: String): Boolean = listOf(
        "Douleur ouverte prise en compte", "Douleurs ouvertes", "douleur ouverte dans le journal",
        "douleur déjà connue", "Contraintes prises en compte", "Consigne — niveau",
        "Récupération —", "Récupération disponible", "Dernières mesures",
        "Objectif corporel —",
        AssistantHealthAnalysis.VERSION, AssistantHealthMetricAnalysis.VERSION,
    ).any { text.contains(it, ignoreCase = true) }

    /** A provider cannot request a fresh prescription that silently consumes hidden pain.
     * The normal local intent route still computes the safe prescription with those constraints. */
    fun toolAllowed(name: String, world: AssistantWorld): Boolean = world.settings.assistantHealthAccess ||
        world.input.pain.none { it.status != "resolved" && (it.until?.let { until -> until > world.now } != false) } ||
        name !in setOf("preparer_seance", "preparer_semaine", "lire_semaine")

    /** User text remains voluntary; only automatically supplied health replies/notes are withheld. */
    fun history(previous: List<AssistantTurn>, allowed: Boolean): List<AssistantTurn> = if (allowed) previous else previous.map { turn ->
        if (automaticallyContainsHealth(turn)) turn.copy(answer = "Contexte Santé précédent non transmis : accès désactivé.",
            engineFacts = emptyList(), actions = emptyList(), recalibration = null, engineReport = AssistantEngineReport()) else turn
    }
}
