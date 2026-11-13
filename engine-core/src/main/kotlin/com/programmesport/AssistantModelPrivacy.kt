package com.programmesport

/** CW-ASSISTANT-006: consent at the model-data boundary, not a presentation policy.
 * Observation provenance is not a typed health/non-health discriminator in the legacy
 * journal. Denial therefore withholds all observation measurements from automatic
 * model context; it never edits the journal or converts an absent value to zero.
 * User-authored text and previously shared conversation history are separate inputs.
 */
object AssistantModelPrivacy {
    /** Same typed body measures as GoalTargetChange; kg alone is not a discriminator
     * (a barbell load remains a sporting performance). */
    val BODY_GOAL_METRICS=setOf("weight","fat","fat_pct","body_fat","muscle","muscle_pct","water","water_pct","waist")
    const val BODY_GOAL_MARKER="Objectif corporel —"

    private fun bodyPhrase(text:String):Boolean=com.programmesport.programme.ProgramSheet.parse(text,
        java.time.LocalDate.ofEpochDay(0)).goals.any {it.kind==com.programmesport.programme.ProgramSheet.Kind.BODY_WEIGHT}

    fun goalContainsHealth(goal:Goal):Boolean {
        if(goal.exerciseTarget?.valid()==true)return false
        return goal.metric in BODY_GOAL_METRICS || goal.metric=="free" && bodyPhrase(goal.name)
    }

    fun modelGoals(goals:List<Goal>,allowed:Boolean):List<Goal> = if(allowed)goals else goals.filterNot(::goalContainsHealth)

    fun modelPrograms(programs:List<GoalProgram>,goals:List<Goal>,allowed:Boolean):List<GoalProgram> {
        if(allowed)return programs
        val privateGoals=goals.filter(::goalContainsHealth)
        val ids=privateGoals.map {it.id}.toSet()
        val linked=privateGoals.mapNotNull {it.programId}.toSet()
        return programs.filterNot {it.id in linked || it.goalOrder.any(ids::contains) || bodyPhrase(it.title+"\n"+it.description.orEmpty())}
    }

    fun modelActivities(activities:List<Activity>,allowed:Boolean,context:CanonicalActivityProvenance.Context?):List<Activity> =
        context?.modelActivities(activities,allowed) ?: if(allowed) activities else activities.filter(::outsideHealth)

    fun activityShareable(activity:Activity,context:CanonicalActivityProvenance.Context?):Boolean =
        modelActivities(listOf(activity),false,context).isNotEmpty()

    /** Model-visible collections. The original Input remains available to safe domain engines. */
    fun modelWorld(world:AssistantWorld):AssistantWorld = this.world(world).let { visible ->
        if(visible.settings.assistantHealthAccess)visible else visible.copy(
            goals=modelGoals(visible.goals,false),programs=modelPrograms(visible.programs,visible.goals,false))
    }

    /** Only trusted read adapters receive this input copy. Never pass it to dose/fatigue engines. */
    fun readerWorld(world:AssistantWorld):AssistantWorld = modelWorld(world).let { visible -> visible.copy(
        input=visible.input.copy(activities=modelActivities(visible.input.activities,visible.settings.assistantHealthAccess,
            visible.activityProvenance),goals=modelGoals(visible.input.goals,visible.settings.assistantHealthAccess),
            pain=if(visible.settings.assistantHealthAccess)visible.input.pain else emptyList(),
            settings=visible.input.settings.copy(assistantHealthAccess=visible.settings.assistantHealthAccess))) }

    fun sources(sources: AthleteSources): AthleteSources =
        if (sources.settings.assistantHealthAccess && sources.activityProvenance==null) sources
        // V1.1 lot 0 : les douleurs déclarées sont une donnée de santé ; accès coupé, elles ne partent pas au modèle.
        else sources.copy(observations = if(sources.settings.assistantHealthAccess)sources.observations else emptyList(),
            pain = if(sources.settings.assistantHealthAccess)sources.pain else emptyList(),
            activities = modelActivities(sources.activities,sources.settings.assistantHealthAccess,sources.activityProvenance),
            goals=modelGoals(sources.goals,sources.settings.assistantHealthAccess),
            programs=modelPrograms(sources.programs,sources.goals,sources.settings.assistantHealthAccess))

    fun world(world: AssistantWorld): AssistantWorld =
        if (world.settings.assistantHealthAccess && world.activityProvenance==null) world else world.copy(
            observations = if(world.settings.assistantHealthAccess)world.observations else emptyList(),
            activities = modelActivities(world.activities,world.settings.assistantHealthAccess,world.activityProvenance),
            // A destination-specific denial must also reach nested readers. Keep the
            // original clinical constraints available to safe local dose calculations.
            input = if(world.settings.assistantHealthAccess)world.input else world.input.copy(
                settings=world.input.settings.copy(assistantHealthAccess=false)))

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
        "Santé — ",
        BODY_GOAL_MARKER,
        AssistantHealthAnalysis.VERSION, AssistantHealthMetricAnalysis.VERSION,
    ).any { text.contains(it, ignoreCase = true) }

    /** A provider cannot request a fresh prescription that silently consumes hidden pain.
     * The normal local intent route still computes the safe prescription with those constraints. */
    fun toolAllowed(name: String, world: AssistantWorld): Boolean {
        if(world.settings.assistantHealthAccess)return true
        val privateGoals=(world.goals+world.input.goals).any(::goalContainsHealth)
        if(privateGoals && name in setOf("composer_chemin","pourquoi_chemin_change"))return false
        val pain=world.input.pain.any {it.status!="resolved" && (it.until?.let {until->until>world.now}!=false)}
        val privateActivities=world.input.activities.any { !activityShareable(it,world.activityProvenance) }
        return !(privateGoals || pain || privateActivities) || name !in setOf("preparer_seance","preparer_semaine","lire_semaine")
    }

    /** Relevance hints can cite an excluded goal; typed capability results can contain
     * a body goal even when no profile was requested. Keep those computed plans local. */
    fun markGoalFacts(plan:AssistantTurnPlan,world:AssistantWorld):AssistantTurnPlan {
        val privateGoals=world.goals.filter(::goalContainsHealth)
        val ids=privateGoals.map {it.id}.toSet()
        val value=plan.capability?.value
        val privateValue=when(value) {
            is CapabilityValue.Goals->value.rows.any(::goalContainsHealth)
            is CapabilityValue.GoalChange->goalContainsHealth(value.before)
            is CapabilityValue.Programs->modelPrograms(value.rows,world.goals,false).size!=value.rows.size
            else->false
        }
        val cited=plan.actions.any {it.target in ids} || plan.facts.any {fact->privateGoals.any {
            fact.contains("« ${it.name} »") || fact.startsWith("${it.name.take(160)} · ")
        }}
        if(!privateValue && !cited || plan.facts.any {it.startsWith(BODY_GOAL_MARKER)})return plan
        return plan.copy(facts=plan.facts+"$BODY_GOAL_MARKER contexte issu d’un objectif corporel enregistré, conservé localement sans accord Santé.")
    }

    /** User text remains voluntary; only automatically supplied health replies/notes are withheld. */
    fun history(previous:List<AssistantTurn>,allowed:Boolean)=history(previous,allowed,emptyList())
    fun history(previous: List<AssistantTurn>, allowed: Boolean,goals:List<Goal>): List<AssistantTurn> = if (allowed) previous else previous.map { turn ->
        val privateGoals=goals.filter(::goalContainsHealth)
        // Older automatic profiles carried no typed goal sensitivity. Their target /
        // baseline cannot be certified public after deletion or a renamed goal.
        val legacyProfile=turn.engineFacts.any {"Objectifs enregistrés" in it && (" · repère " in it || " · cible " in it)}
        val privateReference=turn.selectedContext?.takeIf {it.kind=="goal"}?.id?.let {id->privateGoals.any {it.id==id}}==true ||
            privateGoals.any {it.name.isNotBlank() && (turn.userText.contains(it.name) || turn.answer.contains(it.name) || turn.engineFacts.any {f->f.contains(it.name)})}
        val privateBodyHistory=privateReference || turn.engineFacts.any {BODY_GOAL_MARKER in it} ||
            legacyProfile && bodyPhrase(turn.userText+"\n"+turn.engineFacts.joinToString("\n"))
        if (automaticallyContainsHealth(turn) || legacyProfile || privateReference) turn.copy(answer = "Contexte Santé précédent non transmis : accès désactivé.",
            userText=if(privateBodyHistory)"Message corporel précédent non transmis : accès désactivé." else turn.userText,
            selectedContext=if(privateBodyHistory)null else turn.selectedContext,
            engineFacts = emptyList(), actions = emptyList(), recalibration = null, engineReport = AssistantEngineReport()) else turn
    }
}
