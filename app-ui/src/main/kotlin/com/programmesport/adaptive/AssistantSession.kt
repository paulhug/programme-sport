package com.programmesport.adaptive

import com.programmesport.*
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/**
 * Un tour de l'Assistant tel que l'écran le reçoit : le tour enregistré (réponse, faits du moteur,
 * cartes, diagnostic), et le plan du moteur qui l'a produit.
 */
internal data class AssistantReply(val turn: AssistantTurn, val plan: AssistantTurnPlan, val stopped: Boolean = false,
    /** Fil effacé pendant la réponse (C04) : le tour n'a pas été écrit et ne doit rien déclencher. */
    val discarded: Boolean = false) {
    val proposal: AssistantProposal get() = plan.proposal
}

/** Ce que le moteur sait de la personne, construit depuis l'instantané de l'application. */
internal fun assistantWorld(state: Snapshot, pack: Pack, now: Long, zone: ZoneId = ZoneId.of(state.settings.timeZoneId ?: ZoneId.systemDefault().id)) = AssistantWorld(
    pack = pack,
    journalRevisions = state.entries.map { it.id }.sorted(),
    admittedGuideIds = com.programmesport.visual.guide.Guides.IDS.toSet(),
    input = state.input(pack).copy(activities = assistantActivities(state),
        declined = DayRestDecision.declined(state.decisions, assistantActivities(state), now, zone)),
    goals = state.goals,
    programs = state.goalPrograms,
    routes = state.routes,
    objectReader = AssistantSessionEvidence(com.programmesport.experience.copilot.CopilotReadings(TodayAnatomy.shared.catalog)),
    // Same current journal heads as SportJournalSnapshot; no stale UI planning cache.
    engagements = state.values<SportEngagement>("sport_engagement"),
    activities = assistantActivities(state),
    observations = state.observations,
    pain = state.pain,
    tests = state.tests,
    settings = state.settings,
    now = now,
    zone = zone,
)

/** Legacy voluntary file records are classified by journal transport metadata, never display names. */
private fun assistantActivities(state: Snapshot): List<Activity> {
    val files = state.entries.filter { it.kind == "raw_activity" && it.source == "tcx" }.map { it.entity }.toSet()
    fun onlyManual(a: Activity) = a.sources.isNotEmpty() &&
        (a.sources + a.fieldSources.values).all { it.origin == Origin.MANUAL && it.dataDomain == null }
    val manual = state.entries.filter { it.kind == "raw_activity" && it.source == "manual" }.mapNotNull { entry ->
        runCatching { Codec.json.decodeFromString<RawActivityObservation>(entry.payload) }.getOrNull()?.takeIf {
            it.id == entry.entity && it.id == entry.sourceId && it.activity.rawObservationIds.isEmpty() && onlyManual(it.activity)
        }
    }.associateBy { it.id }
    fun typed(source: Source) = if (source.dataDomain == null && source.recordId in files)
        source.copy(dataDomain = SourceDataDomain.USER_FILE) else source
    return state.activities.map { activity ->
        // A repository-created manual observation is transport provenance, not a Health grant.
        // Remove only that proven marker from the ephemeral model copy; canonical entries,
        // source fields and the drill-down to the original activity remain unchanged.
        // Identity survives explicit corrections of date, discipline and dose.
        val provenManual = if (onlyManual(activity)) activity.rawObservationIds.filter { id ->
            manual[id]?.activity?.let { raw -> raw.id == activity.id } == true
        }.toSet() else emptySet()
        activity.copy(sources = activity.sources.map(::typed), fieldSources = activity.fieldSources.mapValues { (_, v) -> typed(v) },
            rawObservationIds = activity.rawObservationIds - provenManual)
    }
}

/**
 * La description de la conversation que le moteur d'inférence doit tenir pour ce fil — celle que
 * l'écran fait préparer à l'ouverture, identique à celle que le tour suivant enverra.
 */
internal suspend fun assistantConversation(repo: Repository, state: Snapshot, pack: Pack, conversation: String, now: Long): ChatConversation {
    val domainWorld = assistantWorld(state, pack, now)
    val world = AssistantModelPrivacy.modelWorld(AssistantModelPrivacy.world(domainWorld))
    val preface = AssistantConversationPrompt.preface(ContentPack.assistantChatInstructions(), world.sources, now, world.zone)
    val previous = repo.conversation(conversation, PREVIOUS_TURNS)
    return ChatConversation(
        key = AssistantConversationPrompt.key(conversation, preface),
        preface = preface,
        replay = AssistantConversationPrompt.replay(AssistantModelPrivacy.history(previous, state.settings.assistantHealthAccess, domainWorld.goals)),
        turnCount = repo.conversationTurnCount(conversation),
        outputTokens = AssistantPromptBudget.BRIEF_OUTPUT_TOKENS,
        correction = AssistantConversationPrompt.correction(AssistantModelPrivacy.history(previous, state.settings.assistantHealthAccess, domainWorld.goals)),
        // La même bibliothèque que le tour enverra : la conversation préparée a donc l'outil.
        library = if (!JournalLookup.OFFERED_TO_MODEL) emptyMap() else runCatching { JournalLookup.library(world) }.getOrDefault(emptyMap()),
    )
}

/** Ce que le moteur relit d'un fil : assez pour les référents, sans tout relire. */
private const val PREVIOUS_TURNS = 12

/**
 * Un tour complet. Tous les effets restent dans le code de confiance de l'application : la prose
 * du modèle n'est jamais un reçu d'exécution, et rien n'est écrit au journal sans la revue.
 *
 * L'enregistrement du tour est fait hors annulation : une réponse déjà affichée, même
 * interrompue, doit survivre à la fermeture de l'écran — sinon le fil rouvert ne la montre plus.
 */
internal suspend fun interpretAssistant(
    repo: Repository,
    state: Snapshot,
    pack: Pack,
    backend: LocalChatBackend?,
    text: String,
    conversation: String,
    health:AssistantHealthPort?=null,
    selectedContext:AssistantContextSelection?=null,
    /** Ticket opened synchronously at Send; the repository is the sole commit/erasure boundary. */
    lease: AssistantCommitLease? = null,
    resumeNote: String? = null,
    /** D-25 : l'Assistant en ligne est actif ; le modèle peut répondre même si le modèle local est désactivé. */
    cloudEnabled: Boolean = false,
    /** D-25 : l'Assistant en ligne sans consentement Santé : aucune donnée de santé dans ce tour. */
    forbidHealth: Boolean = false,
    /** D-25 (IA-3) : l'arbitre en ligne, null hors ligne. */
    arbiter: (suspend (String, String?) -> IntentVerdict?)? = null,
    /** D-25 (IA-2) : connecteurs de l'application (météo, Santé) pour l'IA en ligne. */
    externalTools: List<ExternalTool> = emptyList(),
    onChunk: (String) -> Unit = {},
): AssistantReply {
    require(text.isNotBlank() && text.length <= 4000)
    val healthAccess = state.settings.assistantHealthAccess && !forbidHealth
    val commitLease = lease ?: repo.beginAssistantCommit(conversation)
    try {
    val now = System.currentTimeMillis()
    val zone = ZoneId.of(state.settings.timeZoneId ?: ZoneId.systemDefault().id)
    val previous = repo.conversation(conversation, PREVIOUS_TURNS)
    // Health follows the current device civil zone; sporting plans keep their declared zone.
    val healthZone = ZoneId.systemDefault()
    val selectedMetric=selectedContext?.healthMetric
    // An explicit selector carries identity only. Consent precedes opening the archive, and the
    // current archive/corrections are read at Send. Safety questions retain the triage pipeline.
    val healthAnswer=if(AssistantHealthRequests.safetyQuestion(text))null else if(selectedMetric!=null) {
        val from=java.time.Instant.ofEpochMilli(selectedMetric.from)
        val until=java.time.Instant.ofEpochMilli(selectedMetric.until)
        when {
            !healthAccess -> AssistantHealthAnalysis.unavailable("L’accès aux archives est désactivé dans Paramètres → Assistant / IA.")
            java.time.Duration.between(from,until)>java.time.Duration.ofDays(3661) ->
                AssistantHealthAnalysis.unavailable("La période choisie est trop longue ; choisissez au plus dix ans dans Santé.")
            health==null -> AssistantHealthAnalysis.unavailable("La lecture de l’archive choisie n’est pas disponible.")
            else -> health.read(AssistantHealthScope(AssistantHealthNeed.METRIC,from,until,healthZone,true,metric=selectedMetric))
        }
    } else {
        val healthScope=AssistantHealthRequests.parse(text,java.time.Instant.ofEpochMilli(now),healthZone)
        if(healthScope==null || health==null)null else if(!healthAccess)
            AssistantHealthAnalysis.unavailable("L’accès aux archives est désactivé dans Paramètres → Assistant / IA.") else health.read(healthScope)
    }
    val world = assistantWorld(state, pack, now, zone).let { w ->
        if (forbidHealth) w.copy(settings = w.settings.copy(assistantHealthAccess = false)) else w
    }
    val permittedWorld = AssistantModelPrivacy.world(world)
    var executable = if (healthAnswer == null) AssistantIntentOrchestrator.resolve(text,
        permittedWorld, selectedContext) else null
    var structured: JsonObject? = null
    var translation: ChatReply? = null
    if (executable == null && healthAnswer == null && backend != null && !cloudEnabled &&
        !backend.supportsTools && state.settings.localAssistantEnabled &&
        AssistantStructuredActions.localCandidate(text, selectedContext) && repo.assistantCommitCurrent(commitLease)) {
        translation = try {
            kotlinx.coroutines.withTimeout(25_000) {
                backend.chat(ChatConversation("app-action-$conversation-$now", AssistantStructuredActions.SYSTEM,
                    emptyList(), 0, outputTokens = 280), AssistantStructuredActions.message(text, permittedWorld, selectedContext)) {}
            }
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) { null }
          catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
          catch (_: Exception) { null }
        if (translation?.stopped != true && repo.assistantCommitCurrent(commitLease)) {
            structured = translation?.text?.takeIf { it.length <= 2000 }?.let {
                runCatching { Json.parseToJsonElement(it.trim()).jsonObject }.getOrNull()
            }
            executable = structured?.let { AssistantStructuredActions.resolve(it, text, permittedWorld, selectedContext) }
        }
    }
    if (translation?.stopped == true) executable = AssistantIntentResolution(null,
        "Demande interrompue. Aucune action n’a été préparée.")
    val outcome = if (executable != null) {
        val resolved = requireNotNull(executable)
        val structuredArgs = structured
        val plan = resolved.plan(text).let { plan ->
            if (structuredArgs == null) plan else plan.copy(actions = listOfNotNull(AssistantStructuredActions.action(structuredArgs, resolved)) + resolved.followUps)
        }
        AssistantTurnRunner.Outcome(plan.fallback, plan, AssistantEngineReport(
            engine = if (translation == null) AssistantEngine.DETERMINISTIC else AssistantEngine.LOCAL_MODEL,
            modelId = translation?.modelId ?: if (translation == null) "" else backend?.modelId.orEmpty(),
            reason = AssistantFallbackReason.COMPUTED_ANSWER,
            detail = if (translation == null) "Intention locale vérifiée ; aucun effet avant le geste de validation."
                else "Demande comprise par le modèle du téléphone ; paramètres vérifiés et proposition du moteur, aucun effet avant validation.",
            latencyMs = translation?.stats?.totalMs ?: 0L, intent = plan.topic.label), stopped = translation?.stopped == true)
    } else AssistantTurnRunner.run(
        text = text,
        world = world,
        previous = previous,
        conversationId = conversation,
        instructions = ContentPack.assistantChatInstructions(),
        backend = backend,
        modelEnabled = state.settings.localAssistantEnabled || cloudEnabled,
        onChunk = { chunk -> if (repo.assistantCommitCurrent(commitLease)) onChunk(chunk) },
        turnCount = repo.conversationTurnCount(conversation),
        healthAnswer = healthAnswer,
        selectedContext = selectedContext,
        resumeNote = resumeNote,
        arbiter = arbiter,
        externalTools = externalTools.filter { healthAccess || it.spec.name !in setOf("lire_sante", "lire_sante_mesures") } +
            AssistantIntentTool(text, permittedWorld, selectedContext),
    )
    val model = if (outcome.report.engine == AssistantEngine.LOCAL_MODEL) outcome.report.modelId else "moteur"
    // The stable preface contains no measurements. An unrelated conversation must not be
    // marked private merely because the journal contains Health records. Conversely, carry
    // forward an earlier private context: a reused native conversation can still contain it.
    val generalWithoutPersonalContext = healthAnswer == null && selectedContext == null &&
        outcome.plan.topic in setOf(AssistantTopic.KNOWLEDGE, AssistantTopic.OTHER, AssistantTopic.SMALL_TALK, AssistantTopic.THANKS) &&
        outcome.plan.facts.isEmpty() && outcome.plan.actions.isEmpty() && !JournalLookup.OFFERED_TO_MODEL
    val healthContextUsed = healthAccess &&
        (previous.any(AssistantModelPrivacy::automaticallyContainsHealth) || healthAnswer != null ||
            !generalWithoutPersonalContext && (state.observations.isNotEmpty() || state.pain.isNotEmpty() ||
                AssistantModelPrivacy.planContainsHealth(outcome.plan) || assistantActivities(state).any(AssistantModelPrivacy::containsHealth)))
    val turn = AssistantTurn(
        id = UUID.randomUUID().toString(),
        conversation = conversation,
        at = now,
        userText = text,
        answer = outcome.answer,
        model = model,
        engineReport = outcome.report,
        engineFacts = outcome.plan.facts,
        actions = outcome.plan.actions,
        recalibration = outcome.plan.recalibration,
        selectedContext = selectedContext,
        healthContextUsed = healthContextUsed,
    )
    val written = withContext(NonCancellable) {
        try { repo.commitAssistantTurn(commitLease, turn); true }
        catch (c: kotlinx.coroutines.CancellationException) {
            if (repo.assistantCommitCurrent(commitLease)) throw c
            false
        }
    }
    return AssistantReply(turn, outcome.plan, outcome.stopped, discarded = !written)
    } finally { repo.closeAssistantCommit(commitLease) }
}

/**
 * La proposition d'écriture d'un tour passé, reconstruite par le moteur à partir de ce qui a été
 * dit — ce qui permet à la carte « Enregistrer » de survivre à la fermeture de l'application sans
 * stocker une intention à côté du journal. Le moteur est déterministe : même phrase, même
 * contexte, même proposition.
 */
internal suspend fun assistantProposalFor(repo: Repository, state: Snapshot, pack: Pack, turn: AssistantTurn): AssistantProposal {
    val previous = repo.conversation(turn.conversation, 13).filter { it.at < turn.at && it.id != turn.id }
    return AssistantTurnPlanner.plan(turn.userText, assistantWorld(state, pack, turn.at), previous).proposal
}

internal fun memoryLabel(entry: Entry): String = runCatching {
    when(entry.kind) {
        "pain" -> Codec.json.decodeFromString<Pain>(entry.payload).let { "${it.zone} · ${it.side} · ${if(it.status=="resolved") "résolue" else "signalée"} · ${it.intensity?.let { n -> "$n/10" } ?: "intensité inconnue"}" }
        "goal" -> Codec.json.decodeFromString<Goal>(entry.payload).let { "${it.name} · ${goalLabel(it.status)}" }
        "goal_program" -> Codec.json.decodeFromString<GoalProgram>(entry.payload).title
        "activity" -> Codec.json.decodeFromString<Activity>(entry.payload).let { "${it.sport} · ${it.distanceM?.let { n -> "$n m" } ?: "distance inconnue"} · ${ActivityFacts.sentenceFr(it.state)}" }
        else -> "${entry.kind} · donnée du journal"
    }
}.getOrDefault("Donnée historique")
