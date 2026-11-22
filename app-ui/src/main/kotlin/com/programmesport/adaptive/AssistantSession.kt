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
internal fun assistantWorld(state: Snapshot, pack: Pack, now: Long, zone: ZoneId = ZoneId.of(state.settings.timeZoneId ?: ZoneId.systemDefault().id),
    /** Têtes servant à prouver l'origine d'une activité ; voir [activityProofHeads]. */
    provenanceEntries: List<Entry> = state.entries) = AssistantWorld(
    pack = pack,
    // Display-only entries (editorial shown, private workout draft) never make a proposal stale.
    journalRevisions = state.entries.filterNot { it.kind == "editorial_shown" || it.kind == "workout_draft" }.map { it.id }.sorted(),
    admittedGuideIds = com.programmesport.visual.guide.Guides.IDS.toSet(),
    input = state.input(pack).copy(activities = state.activities,
        declined = DayRestDecision.declined(state.decisions, state.activities, now, zone)),
    activityProvenance = CanonicalActivityProvenance.fromCurrent(provenanceEntries),
    goals = state.goals,
    programs = state.goalPrograms,
    routes = state.routes,
    objectReader = AssistantSessionEvidence(com.programmesport.experience.copilot.CopilotReadings(TodayAnatomy.shared.catalog)),
    // Same current journal heads as SportJournalSnapshot; no stale UI planning cache.
    engagements = state.values<SportEngagement>("sport_engagement"),
    activities = state.activities,
    observations = state.observations,
    pain = state.pain,
    tests = state.tests,
    settings = state.settings,
    now = now,
    zone = zone,
)

/**
 * Le Snapshot du tableau de bord ne porte jamais les têtes raw_activity (EventDao.observeDashboard).
 * Sans elles, toute activité saisie à la main ou importée d'un fichier restait « non prouvée » et
 * disparaissait de ce que l'assistant lit dès que l'accès Santé est coupé. Les preuves courantes sont
 * relues ici ; une preuve qui ne correspond pas exactement à l'activité affichée reste refusée.
 */
internal suspend fun activityProofHeads(repo: Repository, state: Snapshot): List<Entry> =
    if (state.entries.any { it.kind == "raw_activity" }) state.entries
    else state.entries + repo.currentKinds(setOf("raw_activity"))

/**
 * La description de la conversation que le moteur d'inférence doit tenir pour ce fil — celle que
 * l'écran fait préparer à l'ouverture, identique à celle que le tour suivant enverra.
 */
internal suspend fun assistantConversation(repo: Repository, state: Snapshot, pack: Pack, conversation: String, now: Long): ChatConversation {
    val domainWorld = assistantWorld(state, pack, now, provenanceEntries = activityProofHeads(repo, state))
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
private const val PREVIOUS_TURNS = 24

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
    clarificationSource: AssistantTurn? = null,
    persistedText: String? = null,
    /** Sans IA en ligne : parcours, lieux et treks calculés directement par les outils, sans modèle ; null = pas une telle demande. */
    localPlanner: (suspend (String) -> ToolOutput?)? = null,
    routeContext: String? = null,
    relay: LocalChatBackend? = null,
    onChunk: (String) -> Unit = {},
): AssistantReply {
    require(text.isNotBlank() && text.length <= 4000)
    require(persistedText==null || clarificationSource!=null && persistedText.isNotBlank() && persistedText.length<=4000)
    val manualHandoff = AssistantManualHandoffs.resolve(text, selectedContext)
    val requestText = manualHandoff?.let { AssistantManualHandoffs.canonicalText(text, it) } ?: text
    val requestContext = if (manualHandoff == null) selectedContext else selectedContext
        ?.takeIf { (manualHandoff.intent as? AssistantExecutableIntent.Destination)?.navigation?.kind == "route" && it.kind == "route" }
        ?.let { AssistantContextSelection("route", it.id) }
    var healthAccess = state.settings.assistantHealthAccess && !forbidHealth
    val commitLease = lease ?: repo.beginAssistantCommit(conversation)
    try {
    // A turn is dated by the repository clock, the same authority that timestamps journal
    // rows: an injected frozen clock keeps proposals reviewable, the wall clock would make
    // any dated request expire as soon as real time passes it.
    val now = repo.nowMillis()
    val zone = ZoneId.of(state.settings.timeZoneId ?: ZoneId.systemDefault().id)
    val previous = repo.conversation(conversation, PREVIOUS_TURNS)
    val contributionsRequested = manualHandoff == null && AssistantSessionContributions.requested(text, selectedContext)
    // Health follows the current device civil zone; sporting plans keep their declared zone.
    val healthZone = ZoneId.systemDefault()
    var contextRefusal = clarificationSource?.let {
        AssistantEntityClarificationPending.refusal(repo,it,commitLease,conversation)
    } ?: if (manualHandoff != null) null else AssistantScreenContextSource.refusal(repo, state, selectedContext, commitLease)
    val selectedMetric=selectedContext?.healthMetric
    // An explicit selector carries identity only. Consent precedes opening the archive, and the
    // current archive/corrections are read at Send. Safety questions retain the triage pipeline.
    val healthAnswer=if(manualHandoff != null || contextRefusal != null || contributionsRequested || AssistantHealthRequests.safetyQuestion(text))null else if(selectedMetric!=null) {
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
    var world = assistantWorld(state, pack, now, zone, activityProofHeads(repo, state)).let { w ->
        if (forbidHealth) w.copy(settings = w.settings.copy(assistantHealthAccess = false)) else w
    }
    if (manualHandoff == null && contextRefusal == null) contextRefusal = AssistantSelectedContext.missing(selectedContext, world)
    var permittedWorld = AssistantModelPrivacy.world(world)
    val correction = if (manualHandoff == null && contextRefusal == null && healthAnswer == null) AssistantProposalCorrections.resolve(text,
        permittedWorld, selectedContext, previous, state.entries) else null
    var executable = contextRefusal?.let { AssistantIntentResolution(null, it) } ?: manualHandoff?.let { resolved ->
        if (!AssistantManualHandoffs.sensitive(text)) resolved else resolved.copy(
            explanation = resolved.explanation + " Saisis les informations sensibles uniquement dans le formulaire propriétaire ; elles ne sont pas reprises dans ce fil ni envoyées à un modèle.",
            facts = resolved.facts + "Texte sensible remplacé par la demande de navigation canonique, sans secret, chemin ou valeur personnelle.")
    } ?: correction?.resolution ?: if (healthAnswer == null) AssistantIntentOrchestrator.resolve(
        AssistantOutdoorRequests.followUp(text, previous.lastOrNull()?.userText) ?: text,
        permittedWorld, selectedContext)?.takeUnless { resolved ->
            // Recette du 20/11 : avec l'IA en ligne choisie, une demande de parcours, de lieu ou une relance (« plus court »)
            // que le moteur sans IA ne sait pas exécuter va à l'IA et à ses outils, au lieu d'une demande de précision.
            cloudEnabled && backend?.supportsTools == true && resolved.intent == null &&
                (com.programmesport.AssistantPlannerPrompt.wantsPublishedRoutes(text) || LocalPlannerRequests.refersToPrevious(text))
        } else null
    if (executable == null && healthAnswer == null && selectedContext?.kind == "program" &&
        (!AssistantStructuredActions.localCandidate(text, selectedContext) ||
            !world.settings.assistantHealthAccess && world.programs.singleOrNull { it.id == selectedContext.id }?.let {
                AssistantProgramChanges.privateProgram(it, world.goals)
            } == true)) {
        val evidence = AssistantSelectedContext.resolve(selectedContext, world)
        executable = AssistantIntentResolution(null, evidence.facts.joinToString("\n"), evidence.facts, followUps = evidence.actions)
    }
    var structured: JsonObject? = null
    var translation: ChatReply? = null
    if (executable == null && !contributionsRequested && healthAnswer == null && backend != null && !cloudEnabled &&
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
    if (executable == null && contributionsRequested) {
        try {
            val source = requireNotNull(AssistantSessionContributions.source(text, selectedContext)) { "Choisis une séance ou activité exacte avant de relire ses contributions." }
            val prepared = AssistantSessionContributions.read(repo, pack, source.first, source.second, commitLease, forbidHealth)
            val freshWorld = assistantWorld(prepared.snapshot, pack, now).let { fresh ->
                if (forbidHealth) fresh.copy(settings = fresh.settings.copy(assistantHealthAccess = false)) else fresh
            }
            world = freshWorld.copy(objectReader = AssistantSessionContributions.reader(freshWorld.objectReader, prepared))
            permittedWorld = AssistantModelPrivacy.world(world)
            healthAccess = prepared.healthAllowed
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: IllegalArgumentException) { executable = AssistantIntentResolution(null,
            "Les sources du bilan ou l’autorisation ont changé ou sont indisponibles. Relis le bilan courant ; aucune contribution ni historique n’est inventé.") }
        catch (_: Exception) { executable = AssistantIntentResolution(null,
            "Les sources du bilan ne sont pas disponibles. Aucun avant/après ni contribution n’est inventé.") }
    }
    if (executable == null) {
        try {
            world = world.copy(routes = AssistantOutdoorModelScope.read(repo, state, text, selectedContext, commitLease))
            permittedWorld = AssistantModelPrivacy.world(world)
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: IllegalArgumentException) { executable = AssistantIntentResolution(null,
            "Le parcours choisi n’est plus disponible dans cet état. Rouvre son contexte courant ; aucun ancien trajet ni position n’est transmis.") }
    }
    // Une demande que le moteur local sait déjà préparer (lieu nommé, carte à valider) garde son chemin ; les outils
    // directs prennent ce qu'il refusait (« ma position », lieux, trek).
    val localPlanned = if (!cloudEnabled && manualHandoff == null && clarificationSource == null && localPlanner != null &&
        executable?.intent == null && structured == null && correction == null)
        localPlanner.invoke(requestText) else null
    var outcome = if (localPlanned != null) {
        val answer = LocalPlannerRequests.answerFr(localPlanned.text)
        val plan = AssistantIntentResolution(null, answer).plan(requestText).copy(actions = localPlanned.actions, routes = localPlanned.routes)
        AssistantTurnRunner.Outcome(answer, plan, AssistantEngineReport(engine = AssistantEngine.DETERMINISTIC, modelId = "",
            reason = AssistantFallbackReason.COMPUTED_ANSWER,
            detail = "Calcul direct par les outils de l'application (itinéraire, lieux, trek), sans modèle.", latencyMs = 0L, intent = plan.topic.label))
    } else if (executable != null) {
        val resolved = requireNotNull(executable)
        val structuredArgs = structured
        val plan = resolved.plan(requestText).let { plan ->
            if (correction != null) plan.copy(actions = listOfNotNull(AssistantProposalCorrections.action(correction)) + resolved.followUps)
            else if (structuredArgs == null) plan else plan.copy(actions = listOfNotNull(AssistantStructuredActions.action(structuredArgs, resolved)) + resolved.followUps)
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
        routeContext = routeContext,
        relay = relay,
        externalTools = externalTools.filter { healthAccess || it.spec.name !in setOf("lire_sante", "lire_sante_mesures") } +
            listOf(AssistantIntentTool(text, permittedWorld, selectedContext),
                AssistantSessionContributionsTool(repo, pack, text, selectedContext, commitLease, forbidHealth)),
    )
    if (manualHandoff == null && contextRefusal == null) {
        AssistantScreenContextSource.refusal(repo, state, selectedContext, commitLease)?.let { reason ->
            outcome = AssistantScreenContextSource.outcome(requestText, reason)
        }
    }
    clarificationSource?.let { source ->
        AssistantEntityClarificationPending.refusal(repo,source,commitLease,conversation)?.let { reason ->
            outcome = AssistantScreenContextSource.outcome(requestText,reason)
        }
    }
    val model = if (outcome.report.engine == AssistantEngine.LOCAL_MODEL) outcome.report.modelId else "moteur"
    // The stable preface contains no measurements. An unrelated conversation must not be
    // marked private merely because the journal contains Health records. Conversely, carry
    // forward an earlier private context: a reused native conversation can still contain it.
    val generalWithoutPersonalContext = healthAnswer == null && selectedContext == null &&
        outcome.plan.topic in setOf(AssistantTopic.KNOWLEDGE, AssistantTopic.OTHER, AssistantTopic.SMALL_TALK, AssistantTopic.THANKS) &&
        outcome.plan.facts.isEmpty() && outcome.plan.actions.isEmpty() && !JournalLookup.OFFERED_TO_MODEL
    val healthContextUsed = manualHandoff == null && healthAccess &&
        (previous.any(AssistantModelPrivacy::automaticallyContainsHealth) || healthAnswer != null ||
            !generalWithoutPersonalContext && (state.observations.isNotEmpty() || state.pain.isNotEmpty() ||
                AssistantModelPrivacy.planContainsHealth(outcome.plan) || state.activities.any { !AssistantModelPrivacy.activityShareable(it, world.activityProvenance) }))
    val turn = AssistantTurn(
        id = UUID.randomUUID().toString(),
        conversation = conversation,
        // A frozen or coarse repository clock must not tie two turns of one conversation:
        // the newest turn always sorts after the one it answers.
        at = maxOf(now, (previous.maxOfOrNull { it.at } ?: Long.MIN_VALUE) + 1),
        userText = persistedText ?: requestText,
        answer = outcome.answer,
        model = model,
        // La ligne de temps des outils (nom, durée, issue) rejoint le diagnostic du tour : jamais d'argument ni de lieu.
        engineReport = AssistantToolProgress.timeline().takeIf { it.isNotEmpty() }?.let { t ->
            outcome.report.copy(detail = (outcome.report.detail + " Outils : " + t.joinToString(" ; ")).trim().take(1_000)) } ?: outcome.report,
        engineFacts = outcome.plan.facts,
        actions = outcome.plan.actions,
        recalibration = outcome.plan.recalibration,
        selectedContext = requestContext,
        healthContextUsed = healthContextUsed,
    )
    val written = withContext(NonCancellable) {
        try { repo.commitAssistantTurn(commitLease, turn, replaces = correction?.source); true }
        catch (c: kotlinx.coroutines.CancellationException) {
            if (repo.assistantCommitCurrent(commitLease)) throw c
            false
        }
    }
    if (written) AssistantRouteMemory.remember(turn.id, outcome.plan.routes)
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
