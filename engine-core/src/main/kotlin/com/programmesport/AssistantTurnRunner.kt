package com.programmesport

/**
 * Une conversation du moteur d'inférence, telle que l'application la décrit.
 *
 * [key] change quand la préface change (profil modifié) : la conversation du moteur doit alors
 * être reconstruite. [turnCount] est le nombre de tours déjà échangés dans ce fil : si le moteur
 * n'en a pas vu autant (processus relancé, application rouverte), il reconstruit sa conversation
 * avec [replay] — et « alors » garde son référent.
 *
 * [correction] n'est envoyée que si la conversation du moteur est REPRISE : elle dit au modèle
 * ce que la personne a réellement lu de sa réponse précédente. Une conversation reconstruite
 * rejoue déjà les réponses telles qu'affichées, et n'en a pas besoin.
 */
data class ChatConversation(
    val key: String,
    val preface: String,
    val replay: List<Pair<String, String>>,
    val turnCount: Int,
    val correction: String = "",
    /**
     * Les résumés que l'outil `chercher_journal` peut rendre à ce tour ([JournalLookup]). Vide :
     * la conversation n'a pas d'outil. Non vide : le modèle peut choisir un tiroir, en lecture seule.
     */
    val library: Map<String, String> = emptyMap(),
    /**
     * Plafond de sortie souhaité pour ce tour, en jetons ([AssistantPromptBudget.outputTokens]) :
     * court par défaut, le profil entier quand la personne demande le détail. null = profil.
     * Le moteur prend le plus petit des deux ; l'ignorer reste sûr, le texte est borné après coup.
     */
    val outputTokens: Int? = null,
    /**
     * D-27 : le tour demande le meilleur raisonnement (santé, plan, analyse des données, objectif, Chemin).
     * L'aiguillage en ligne s'en sert pour choisir le modèle ; le modèle local l'ignore.
     */
    val demanding: Boolean = false,
    /** D-25 (IA-3) : la réponse exige une information actuelle (météo, actualité, horaires) ; recherche web si le fournisseur l'offre. */
    val webSearch: Boolean = false,
    /** D-25 (IA-2) : les connecteurs de l'application offerts à l'IA en ligne ; null pour le modèle local. */
    val toolbox: AssistantToolbox? = null,
    /**
     * DIRECTION-IA §10 : le message tel que le modèle du téléphone doit le recevoir si l'IA en ligne lâche
     * en cours de tour (consigne de longueur locale, sans mention d'outils). null = identique au message en ligne.
     */
    val offlineMessage: String? = null,
    /** D43: evaluated only at an actual handover to the phone backend. */
    val offlineMessageProvider: (suspend () -> String)? = null,
)

/** Ce que le moteur d'inférence a mesuré pendant un tour, tel qu'il le compte lui-même. */
data class ChatStats(
    val backend: String = "",
    val firstTokenMs: Long = 0,
    val totalMs: Long = 0,
    val prefillTokens: Int = 0,
    val prefillTokensPerSecond: Double = 0.0,
    val decodeTokens: Int = 0,
    val decodeTokensPerSecond: Double = 0.0,
    val contextTokens: Int = 0,
    val conversationReused: Boolean = false,
    val hitOutputLimit: Boolean = false,
    /** Temps passé à ouvrir le moteur pour ce tour (0 s'il était déjà ouvert). */
    val engineStartMs: Long = 0,
    /** Raw candidate sentence boundary, not a validated/displayed sentence. */
    val rawFirstSentenceMs: Long? = null,
)

/**
 * Le texte produit, et [stopped] quand la personne a interrompu la génération. [searches] sont les
 * recherches que le modèle a faites pendant le tour, chacune avec ce qu'elle a rendu.
 */
data class ChatReply(val text: String, val stats: ChatStats = ChatStats(), val stopped: Boolean = false,
    val searches: List<String> = emptyList(),
    /** Identity attested by the backend for this reply, not its later mutable selection. */
    val modelId: String? = null)

/**
 * Le modèle local vu par le pipeline : il reçoit une conversation et un message, il diffuse du
 * texte. Il ne voit ni le journal, ni les permissions, ni aucune écriture.
 */
interface LocalChatBackend {
    val modelId: String

    /**
     * Envoie [message] dans [conversation] ; [onChunk] reçoit chaque fragment dès qu'il existe.
     * Lève [LocalInferenceUnavailable] quand le modèle ne peut pas répondre, avec la cause.
     */
    suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply

    /**
     * Abandonne la conversation en cours du moteur : elle sera reconstruite au prochain tour
     * depuis l'historique enregistré. Pour un fil supprimé ou vidé ; une réponse corrigée par le
     * garde-fou, elle, passe par [ChatConversation.correction], bien moins coûteuse.
     */
    fun forget() {}

    /** D-25 (IA-2) : le fournisseur sait appeler des outils (IA en ligne). Le modèle local répond sans. */
    val supportsTools: Boolean get() = false
}

/**
 * Un tour complet de l'Assistant : le moteur comprend et calcule, le modèle explique, le
 * garde-fou contrôle, et rien ne se perd entre les trois.
 *
 * ## Les trois issues, toutes nommées
 *
 *  1. Le modèle a répondu et sa réponse passe les contrôles → elle est affichée ; chaque
 *     correction locale reste lisible dans les Diagnostics.
 *  2. Le modèle a répondu mais il ne reste rien après contrôle → la phrase du moteur est
 *     affichée, et le contrôle bloquant dit lequel a tout retiré, sur quelle sortie brute.
 *  3. Le modèle n'a pas pu répondre (absent, désactivé, délai, processus perdu) → la phrase du
 *     moteur, et la cause exacte.
 *
 * Dans les trois cas les cartes d'action et les propositions d'écriture sont celles du moteur :
 * elles ne dépendent pas de la réussite du modèle.
 */
object AssistantTurnRunner {
    /** D-24 : les tours où les chiffres adressés à la personne appartiennent au moteur. */
    /** D-27 : les tours confiés au modèle le plus juste quand deux fournisseurs sont disponibles. */
    internal val DEMANDING_TOPICS = setOf(AssistantTopic.PAIN, AssistantTopic.ANALYSIS, AssistantTopic.PLAN_REQUEST, AssistantTopic.RUNNING_GOAL,
        AssistantTopic.GOAL_FOLLOW_UP, AssistantTopic.INTEGRATE, AssistantTopic.COMEBACK, AssistantTopic.WHY, AssistantTopic.HISTORY)
    internal val COACHING_TOPICS = setOf(AssistantTopic.PLAN_REQUEST, AssistantTopic.TODAY_ADVICE, AssistantTopic.ADAPT_SESSION,
        AssistantTopic.RUNNING_GOAL, AssistantTopic.GOAL_FOLLOW_UP, AssistantTopic.RECALIBRATION, AssistantTopic.PACE_CALC,
        AssistantTopic.INTEGRATE, AssistantTopic.COMEBACK, AssistantTopic.PAIN)


    data class Outcome(
        val answer: String,
        val plan: AssistantTurnPlan,
        val report: AssistantEngineReport,
        /** La réponse a été interrompue par la personne : le texte affiché est partiel. */
        val stopped: Boolean = false,
    )

    const val STOPPED_SUFFIX = " (réponse interrompue)"

    suspend fun run(
        text: String,
        world: AssistantWorld,
        previous: List<AssistantTurn>,
        conversationId: String,
        instructions: String,
        backend: LocalChatBackend?,
        modelEnabled: Boolean,
        onChunk: (String) -> Unit = {},
        clock: () -> Long = System::currentTimeMillis,
        /** Tours déjà échangés dans le fil, au total — [previous] n'en est que la fin. */
        turnCount: Int = previous.size,
        healthAnswer:AssistantHealthAnswer?=null,
        selectedContext:AssistantContextSelection?=null,
        resumeNote: String? = null,
        /** Explicit diagnostic hook; never enabled by default or written to a log. */
        onReview: ((String, String, AssistantReplyGuard.Result) -> Unit)? = null,
        /** D-25 (IA-3) : en ligne, un modèle rapide lit la phrase avant l'aiguillage ; null hors ligne. */
        arbiter: (suspend (String, String?) -> IntentVerdict?)? = null,
        /** D-25 (IA-2) : connecteurs fournis par l'application (météo, archive Santé…), en plus de ceux du moteur. */
        externalTools: List<ExternalTool> = emptyList(),
        /** La dernière demande d'itinéraire du fil (outil et arguments, sans coordonnées), pour « ce parcours ». */
        routeContext: String? = null,
        /** Mode Auto : l'IA en ligne qui reprend une réponse locale écartée par le garde-fou, au lieu du repli du moteur. */
        relay: LocalChatBackend? = null,
    ): Outcome {
        AssistantSelectedContext.missing(selectedContext, world)?.let { reason ->
            val unavailable = AssistantTurnPlan(AssistantTopic.ANALYSIS,
                AssistantProposal(text, emptyList(), emptyList()), emptyList(), emptyList(), reason)
            return Outcome(reason, unavailable, AssistantEngineReport(engine = AssistantEngine.DETERMINISTIC,
                reason = AssistantFallbackReason.COMPUTED_ANSWER,
                detail = "Source choisie indisponible ; aucun autre objet, outil ou modèle sollicité.", intent = unavailable.topic.label))
        }
        val permittedWorld = AssistantModelPrivacy.world(world)
        val permittedHealthAnswer = healthAnswer?.let { if (world.settings.assistantHealthAccess) {
            if (!AssistantHealthMetricAnalysis.detailRequested(text) && it.briefText != null) it.copy(text = it.briefText) else it
        }
            else AssistantHealthAnalysis.unavailable("L’accès aux archives est désactivé dans Paramètres → Assistant / IA.") }
        val permittedPrevious = AssistantModelPrivacy.history(previous, world.settings.assistantHealthAccess,world.goals)
        if (identityQuestion(text)) {
            val answer="Je suis l’assistant de Programme Sport. Pour cette réponse, l’application répond directement, sans solliciter de modèle."
            val identityPlan=AssistantTurnPlan(AssistantTopic.SMALL_TALK,
                AssistantProposal(text,emptyList(),emptyList()),emptyList(),emptyList(),answer)
            return Outcome(answer,identityPlan,AssistantEngineReport(
                engine=AssistantEngine.DETERMINISTIC,reason=AssistantFallbackReason.COMPUTED_ANSWER,
                detail="Présentation de l’assistant par l’application ; aucun modèle sollicité.",intent=identityPlan.topic.label))
        }
        val instructionText = AssistantRequestModes.instructions(text)
        val planningText = if (AssistantHealthRequests.safetyQuestion(text)) text else instructionText ?: text
        val basePlan = permittedHealthAnswer?.let { answer->AssistantTurnPlan(AssistantTopic.ANALYSIS,
            AssistantProposal(text,emptyList(),emptyList()),answer.facts,
            answer.choices.map { (label,question)->AssistantActions.ask(label,question) },answer.text) }
            ?: selectedContext?.takeIf { it.reading != null && it.kind in setOf("exercise","muscle","set","session","test","route","period") }?.let {
                CapabilityCatalog.execute(CapabilityRequest.ReadObject(it),CapabilityContext(permittedWorld,CapabilityCaller.COPILOT,text,permittedPrevious))
                    .takeIf { result -> !result.succeeded || (result.value as? CapabilityValue.ObjectCalculation)?.reading?.question == text }?.plan(text)
            } ?: AssistantTurnPlanner.plan(planningText, permittedWorld, permittedPrevious)
        // L'arbitre ne s'applique ni à une réponse santé, ni à un objet choisi à l'écran : ce sont des demandes explicites.
        val verdict = if (arbiter == null || permittedHealthAnswer != null || selectedContext != null ||
            !world.settings.assistantHealthAccess && AssistantModelPrivacy.planContainsHealth(basePlan)) null
            else runCatching { arbiter(text, permittedPrevious.lastOrNull()?.answer) }.getOrElse { if (it is kotlin.coroutines.cancellation.CancellationException) throw it; null }
        val contextualPlan = AssistantConversationPrompt.contextualize(text,
            AssistantSelectedContext.attach(IntentArbiter.arbitrate(basePlan, verdict),selectedContext,permittedWorld), permittedWorld).let { p ->
            // Run51 : « As-tu accès à mes données ? » doit dire exactement ce qui est vrai, en ligne comme hors ligne.
            if (backend?.supportsTools == true && AssistantSignals.asksDataAccess(text))
                DataAccessAnswer.online(p, healthOffered = externalTools.any { it.spec.name == "lire_sante" })
            else p
        }
        val plan = if (instructionText == null) AssistantRequestModes.readOnly(contextualPlan) else contextualPlan
        val intent = plan.topic.label
        val detail = AssistantBrevity.detailRequested(text)

        if (!world.settings.assistantHealthAccess && AssistantModelPrivacy.planContainsHealth(plan)) {
            return Outcome(plan.fallback, plan, AssistantEngineReport(
                engine = AssistantEngine.DETERMINISTIC, reason = AssistantFallbackReason.COMPUTED_ANSWER,
                detail = "Calcul local conservé : les faits de santé ne sont pas transmis au modèle sans accord.", intent = intent))
        }

        // D-36 : une question sur le Chemin d'ambitions va aux outils du Chemin, pas au catalogue générique.
        val cheminAsked = CheminQuestion.matches(text) && externalTools.any { it.spec.name == "composer_chemin" || it.spec.name == "pourquoi_chemin_change" }
        if (plan.capability != null && !cheminAsked) {
            return Outcome(plan.fallback, plan, AssistantEngineReport(
                engine=AssistantEngine.DETERMINISTIC, reason=if(plan.capability.succeeded)AssistantFallbackReason.COMPUTED_ANSWER else AssistantFallbackReason.NONE,
                detail="Catalogue : ${plan.capability.capability} ; ${plan.capability.error?.name ?: "résultat du moteur"}. Aucune écriture.", intent=intent))
        }
        if (plan.topic == AssistantTopic.PACE_CALC) {
            return Outcome(plan.fallback, plan, AssistantEngineReport(
                engine=AssistantEngine.DETERMINISTIC, reason=AssistantFallbackReason.COMPUTED_ANSWER,
                detail="Calcul distance/durée/allure par le moteur ; aucune génération ni écriture.", intent=intent))
        }
        if (plan.actions.any { it.kind == AssistantActions.OPEN_ON_DEMAND }) {
            // Exact prescription, including unknown loads, never rewritten by a language model.
            return Outcome(plan.fallback, plan, AssistantEngineReport(
                engine = AssistantEngine.DETERMINISTIC, reason = AssistantFallbackReason.COMPUTED_ANSWER,
                detail = "Séance calculée par le moteur sportif ; aucune écriture avant confirmation.", intent = intent,
            ))
        }

        if (backend == null || !modelEnabled) {
            val reason = if (backend == null) AssistantFallbackReason.MODEL_NOT_INSTALLED else AssistantFallbackReason.LOCAL_MODEL_DISABLED
            // D-36 : sans modèle, une question sur le Chemin reçoit la phrase cadre et le résumé, lus par l'app.
            cheminOffline(text, externalTools, raw = true)?.let { summary ->
                return Outcome(com.programmesport.chemin.c4.CheminVoice.forPerson(summary), plan, AssistantEngineReport(
                    engine = AssistantEngine.DETERMINISTIC, modelId = backend?.modelId.orEmpty(), reason = reason,
                    detail = "Chemin composé par le moteur (composer_chemin) ; aucune écriture.", intent = intent))
            }
            return Outcome(plan.fallback, plan, AssistantEngineReport(
                engine = AssistantEngine.DETERMINISTIC, modelId = backend?.modelId.orEmpty(), reason = reason,
                detail = AssistantEngineDiagnosis.explanation(reason), intent = intent,
            ))
        }

        // Avec des outils (cloud), l'assistant planifie : il enchaîne les outils et anticipe (refuges, eau, nuit, météo).
        val toolInstructions = if (backend.supportsTools) instructions + "\n" + AssistantPlannerPrompt.TEXT else instructions
        val preface = AssistantConversationPrompt.preface(toolInstructions, permittedWorld.sources, permittedWorld.now, permittedWorld.zone)
        val toolbox = if (backend.supportsTools) AssistantToolbox(CapabilityContext(permittedWorld, CapabilityCaller.COPILOT, text, permittedPrevious), externalTools) else null
        val conversation = ChatConversation(
            key = AssistantConversationPrompt.key(conversationId, preface),
            preface = preface,
            replay = AssistantConversationPrompt.replay(permittedPrevious, online = backend.supportsTools),
            turnCount = turnCount,
            correction = AssistantConversationPrompt.correction(permittedPrevious),
            outputTokens = if (detail || permittedHealthAnswer != null) null else AssistantPromptBudget.BRIEF_OUTPUT_TOKENS,
            library = if (permittedHealthAnswer!=null || !JournalLookup.OFFERED_TO_MODEL) emptyMap() else runCatching { JournalLookup.library(permittedWorld) }.getOrDefault(emptyMap()),
            demanding = permittedHealthAnswer != null || plan.topic in DEMANDING_TOPICS || verdict?.needsWeb == true,
            // Sans arbitre (cas de l'application), une demande de parcours ou de lieu consulte aussi les parcours publiés.
            webSearch = verdict?.needsWeb == true || backend.supportsTools && AssistantPlannerPrompt.wantsPublishedRoutes(text),
            toolbox = toolbox,
        )
        // « détaille », « continue », « et ensuite ? » : la suite de l'échange, jamais le catalogue de capacités (campagne S25+, 01/11).
        val continuation = permittedPrevious.isNotEmpty() && AssistantBrevity.isContinuation(text)
        // V1.1 lot 3 : « détaille » après une réponse raccourcie sert la suite déjà écrite et contrôlée,
        // sans nouvel appel au modèle (la suite n'arrivait pas : le modèle recommençait).
        val shortened = permittedPrevious.lastOrNull()?.takeIf { continuation && it.answer.trimEnd().endsWith(AssistantBrevity.MORE_HINT) &&
            it.engineReport.engine == AssistantEngine.LOCAL_MODEL && it.engineReport.rawOutput.isNotBlank() }
        if (shortened != null) {
            val earlier = permittedPrevious.dropLast(1)
            val lastPlan = AssistantTurnPlan(plan.topic, plan.proposal, shortened.engineFacts, shortened.actions, plan.fallback)
            val grounding = AssistantConversationPrompt.grounding(preface, earlier, shortened.userText, lastPlan)
            val review = AssistantReplyGuard.review(shortened.engineReport.rawOutput, grounding, false, shortened.actions.map { it.label },
                false, plan.topic in COACHING_TOPICS)
            val rest = if (review.usable) AssistantBrevity.rest(review.text) else null
            if (rest != null) return Outcome(rest, plan.copy(actions = shortened.actions), AssistantEngineReport(
                engine = AssistantEngine.LOCAL_MODEL, modelId = shortened.engineReport.modelId, reason = AssistantFallbackReason.NONE,
                detail = "Suite de la réponse précédente, déjà contrôlée ; aucun nouvel appel au modèle.", intent = intent,
                backend = shortened.engineReport.backend, rawOutput = shortened.engineReport.rawOutput, checks = review.checks))
        }
        val capabilityMode=instructionText!=null && plan.topic==AssistantTopic.OTHER && plan.proposal.intents.isEmpty() && permittedHealthAnswer==null && selectedContext==null && !continuation && !cheminAsked
        val capabilityPrompt=if(capabilityMode) try {
            "\n\n"+CapabilityCatalog.modelInstruction()+"\n"+
                AssistantOrchestrator.request(text,permittedWorld.goals,permittedWorld.programs,emptyList(),permittedPrevious,
                    permittedWorld.now,permittedWorld.zone,characterBudget=4000)
        } catch(_:IllegalArgumentException) {
            return failed(plan,backend.modelId,intent,AssistantFallbackReason.CONTEXT_TOO_SMALL,
                "La sélection de capacité ne tient pas dans le contexte local ; aucune demande tronquée ni action exécutée.",0)
        } catch(_:IllegalStateException) {
            return failed(plan,backend.modelId,intent,AssistantFallbackReason.CONTEXT_TOO_SMALL,
                "La sélection de capacité ne tient pas dans le contexte local ; aucune demande tronquée ni action exécutée.",0)
        } else ""
        val head = capabilityPrompt + AssistantConversationPrompt.turn(text, plan) + (resumeNote?.let { "\n\nReprise temporelle : $it" } ?: "") +
            (routeContext?.let { "\n\nDernière demande d'itinéraire de ce fil (« ce parcours », « ce trek ») : $it. Réutilise ces arguments en changeant seulement ce qui est demandé." } ?: "")
            // V1.1 lot 3 : « Salut » à chaque message. Après le premier échange, on ne salue plus.
            .let { if (permittedPrevious.any { it.answer.isNotBlank() }) "$it\n\nConversation déjà engagée : ne salue pas, réponds directement." else it }
        // D-30 : le modèle du téléphone n'a pas d'outils ; sur un sujet de terrain, il reçoit la fiche vérifiée et s'appuie dessus.
        val offlineGuide = if (permittedHealthAnswer == null) FieldGuides.forOfflineQuestion(text)?.let { FieldGuides.excerptFr(it) } else null
        val guideNote = offlineGuide?.let { "\n\n$it\nAppuie-toi sur cette fiche plutôt que sur ta mémoire, et dis qu'elle est dans Fiches terrain." }.orEmpty()
        // D-36 : hors ligne, une question sur le Chemin reçoit le résumé fermé de composer_chemin (même sortie qu'en ligne).
        val cheminNote = if (!backend.supportsTools && permittedHealthAnswer == null) cheminOffline(text, externalTools) else null
        val healthTail = if(permittedHealthAnswer!=null)
            "\nLe résultat calculé sera affiché tel quel. Choisis au plus deux paragraphes explicatifs pertinents parmi les suivants, recopiés exactement et séparés par une ligne. N’ajoute aucune autre phrase :\n"+
                AssistantHealthExplanation.paragraphs.joinToString("\n") else ""
        val message = head + (if (backend.supportsTools) "" else guideNote + cheminNote.orEmpty()) + (if (permittedHealthAnswer == null) "\n\n" + (if (backend.supportsTools) AssistantBrevity.onlineInstruction(detail) else AssistantBrevity.instruction(detail)) else "") + healthTail
        val offlineMessage = if (backend.supportsTools && permittedHealthAnswer == null) head + guideNote + cheminNote.orEmpty() + "\n\n" + AssistantBrevity.instruction(detail) else null
        val offlineProvider: (suspend () -> String)? = if (backend.supportsTools && permittedHealthAnswer == null) {
            { head + guideNote + cheminOffline(text, externalTools).orEmpty() + "\n\n" + AssistantBrevity.instruction(detail) }
        } else null
        val started = clock()
        val requestedModelId = backend.modelId
        val mayReadHealth=toolbox!=null&&externalTools.any {tool->runCatching {
            tool.requiresHealthAccess(kotlinx.serialization.json.JsonObject(emptyMap()))
        }.getOrDefault(false)}
        val previousHealth=permittedPrevious.lastOrNull()?.let {turn->
            turn.healthContextUsed==true||turn.engineFacts.any(AssistantModelPrivacy::containsHealthFacts)
        }==true
        val healthPreview=AssistantHealthPreviewGuard(text,mayReadHealth||previousHealth||AssistantModelPrivacy.planContainsHealth(plan))
        val actionSafeStream=AssistantActionClaimStream(onChunk,healthPreview::clauses)
        val rawReply = try {
            if(permittedHealthAnswer!=null)onChunk(permittedHealthAnswer.text)
            backend.chat(conversation.copy(offlineMessage = offlineMessage, offlineMessageProvider = offlineProvider), message, if(permittedHealthAnswer==null && !capabilityMode) { chunk:String ->
                if(toolbox?.healthNarration==null)actionSafeStream.accept(chunk)
            } else { _:String -> })
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            // Seul un délai dépassé devient un repli ; une vraie annulation remonte.
            if (!e.javaClass.name.endsWith("TimeoutCancellationException")) throw e
            return failed(plan, requestedModelId, intent, AssistantFallbackReason.TIMEOUT, e.message, clock() - started, online = backend.supportsTools)
        } catch (t: Throwable) {
            if (ScreenFailures.fatal(t)) throw t
            return failed(plan, requestedModelId, intent, AssistantEngineDiagnosis.classify(t), t.message, clock() - started, online = backend.supportsTools)
        }

        if(permittedHealthAnswer==null && !capabilityMode && toolbox?.healthNarration==null)actionSafeStream.finish()
        // Filtre dur : un lien absent des résultats web et des outils du tour n'est jamais publié (banc réel du 19/11).
        val reply = rawReply.copy(text = AssistantLinks.scrub(rawReply.text, (rawReply.searches + toolbox?.results.orEmpty()).joinToString("\n")))

        if(capabilityMode && toolbox?.healthNarration==null && !reply.stopped && reply.text.trimStart().startsWith("{")) {
            val result=CapabilityCatalog.fromModel(reply.text,CapabilityContext(permittedWorld,CapabilityCaller.COPILOT,text,permittedPrevious))
            val resolved=result.plan(text)
            return Outcome(resolved.fallback,resolved,AssistantEngineReport(
                engine=AssistantEngine.DETERMINISTIC,modelId=reply.modelId ?: requestedModelId,
                reason=if(result.succeeded)AssistantFallbackReason.COMPUTED_ANSWER else AssistantFallbackReason.MODEL_OUTPUT_REJECTED,detail="Sélection locale ; ${result.error?.name ?: result.capability}. Aucune écriture.",
                latencyMs=clock()-started,firstTokenMs=reply.stats.firstTokenMs,rawFirstSentenceMs=reply.stats.rawFirstSentenceMs,
                backend=reply.stats.backend,engineStartMs=reply.stats.engineStartMs,rawOutput=reply.text.take(4000),intent=resolved.topic.label))
        }

        // Ce que le modèle a lui-même cherché fait partie de ce qu'il avait le droit de citer, et de
        // ce que « Voir pourquoi » doit montrer.
        val toolResults = toolbox?.results.orEmpty()
        val grounding = AssistantConversationPrompt.grounding(preface, permittedPrevious, text, plan) + (reply.searches + toolResults + listOfNotNull(offlineGuide)).joinToString("\n", "\n")
        // Les cartes et la navigation choisies par l'IA via les outils rejoignent celles du moteur, sous la réponse.
        val combinedTools = if (toolbox == null) plan else plan.copy(actions = (plan.actions + toolbox.actions).distinctBy { it.kind to it.target },
            navigation = toolbox.navigation ?: plan.navigation, routes = plan.routes + toolbox.routes)
        val withTools = if (instructionText == null) AssistantRequestModes.readOnly(combinedTools) else combinedTools
        val searched = if (reply.searches.isEmpty() && toolResults.isEmpty()) withTools
            else withTools.copy(facts = withTools.facts + reply.searches.map { "Recherche du modèle — $it" } + toolResults)
        val canonicalHealth = permittedHealthAnswer?.text ?: toolbox?.healthNarration
        val health = canonicalHealth!=null || plan.topic == AssistantTopic.PAIN || plan.facts.any { it.startsWith("Consigne — niveau") }
        val coaching = plan.topic in COACHING_TOPICS
        val review = AssistantReplyGuard.review(reply.text, grounding, reply.stats.hitOutputLimit, searched.actions.map { it.label }, health, coaching)
        onReview?.invoke(reply.text, grounding, review)
        val stats = reply.stats
        fun report(engine: AssistantEngine, reason: AssistantFallbackReason, detail: String) = AssistantEngineReport(
            engine = engine, modelId = reply.modelId ?: requestedModelId, reason = reason, detail = detail,
            latencyMs = clock() - started, backend = stats.backend, firstTokenMs = stats.firstTokenMs,
            prefillTokens = stats.prefillTokens, prefillTokensPerSecond = stats.prefillTokensPerSecond,
            decodeTokens = stats.decodeTokens, decodeTokensPerSecond = stats.decodeTokensPerSecond,
            contextTokens = stats.contextTokens, conversationReused = stats.conversationReused,
            engineStartMs = stats.engineStartMs, rawFirstSentenceMs = stats.rawFirstSentenceMs,
            intent = intent, rawOutput = reply.text.take(4000), checks = review.checks,
        )

        if (reply.stopped) {
            val partial = canonicalHealth ?: if (review.usable) review.text + STOPPED_SUFFIX else plan.fallback
            return Outcome(partial, searched, report(
                if (review.usable && canonicalHealth==null) AssistantEngine.LOCAL_MODEL else AssistantEngine.DETERMINISTIC,
                AssistantFallbackReason.NONE, "Génération interrompue par la personne.",
            ), stopped = true)
        }
        if (!review.usable && relay != null && !backend.supportsTools && canonicalHealth == null && permittedHealthAnswer == null) {
            // « Plutôt plus d'IA en ligne qu'une IA locale qui invente » : la réponse locale écartée n'est pas publiée.
            val relayed = runCatching { relay.chat(conversation.copy(offlineMessage = offlineMessage), message) {} }.getOrNull()
            if (relayed != null) {
                val clean = AssistantLinks.scrub(relayed.text, relayed.searches.joinToString("\n"))
                val second = AssistantReplyGuard.review(clean, grounding + relayed.searches.joinToString("\n", "\n"), relayed.stats.hitOutputLimit,
                    searched.actions.map { it.label }, health, coaching)
                if (second.usable) return Outcome(second.text + "\n\n(Réponse complétée par l'IA en ligne.)", searched, AssistantEngineReport(
                    engine = AssistantEngine.LOCAL_MODEL, modelId = relayed.modelId ?: "", reason = AssistantFallbackReason.NONE,
                    detail = "Réponse du modèle du téléphone écartée par le garde-fou ; reprise par l'IA en ligne (relais).",
                    latencyMs = clock() - started, backend = relayed.stats.backend, intent = intent, checks = review.checks + second.checks))
            }
        }
        if (!review.usable) {
            val blocking = review.checks.lastOrNull { it.blocking }
            return Outcome(canonicalHealth ?: plan.fallback, searched, report(
                AssistantEngine.DETERMINISTIC, AssistantFallbackReason.MODEL_OUTPUT_REJECTED,
                "Réponse du modèle écartée — ${blocking?.cause?.let(::causeLabel) ?: "cause inconnue"} : " +
                    (blocking?.detail ?: "aucun détail") + " La réponse du moteur est affichée à la place.",
            ))
        }
        if(canonicalHealth!=null && !AssistantHealthExplanation.allowed(review.text)) {
            val check=AssistantCheck("contrôle santé","reply.health-deterministic",AssistantCheckCause.BUSINESS_HALLUCINATION,
                "Le commentaire ne respecte pas le périmètre explicatif sans réécriture des valeurs, dates ou conclusions personnelles.",blocking=true)
            return Outcome(canonicalHealth,searched,report(AssistantEngine.DETERMINISTIC,AssistantFallbackReason.MODEL_OUTPUT_REJECTED,
                "Calcul local conservé intégralement ; commentaire du modèle écarté par le contrôle santé.").let { it.copy(checks=it.checks+check) })
        }
        // Trois phrases par défaut ; jamais pour un résultat Santé, une douleur ou un triage, affichés en entier.
        // D-24 : l'IA en ligne répond à la longueur que demande la question ; le résumé en trois phrases reste pour le modèle local.
        val answer=if(canonicalHealth==null) (if (health || backend.supportsTools) review.text else AssistantReplyComposer.brief(review.text, text))
            else canonicalHealth+"\n\n"+review.text
        return Outcome(answer, searched, report(
            AssistantEngine.LOCAL_MODEL, AssistantFallbackReason.NONE,
            AssistantEngineDiagnosis.explanation(AssistantFallbackReason.NONE),
        ))
    }

    /** Identity is an application fact, not a claim generated by whichever model is configured. */
    private fun identityQuestion(text:String):Boolean {
        val flat=AssistantSignals.flatten(text).replace(Regex("[^a-z0-9 ]")," ").replace(Regex("\\s+")," ").trim()
        val engine="(?:modele|moteur|ia)"
        val named="(?:gemma(?: [0-9a-z]+)?|gemini(?: nano)?|nano|local n)"
        return Regex("^(?:qui es tu|tu es qui|qui(?: me)? repond|quel(?:le)? $engine (?:repond|utilises tu|es tu)|"+
            "tu utilises quel(?:le)? $engine|quel(?:le)? est ton $engine|"+
            "(?:(?:tu es|es tu|est ce que tu es) )?$named(?: ou $named)+|(?:tu es|es tu) $named)$").matches(flat)
    }

    private suspend fun cheminOffline(text: String, tools: List<ExternalTool>, raw: Boolean = false): String? {
        if (!CheminQuestion.matches(text)) return null
        val wanted = if (CheminQuestion.asksWhyChanged(text)) "pourquoi_chemin_change" else "composer_chemin"
        val tool = tools.firstOrNull { it.spec.name == wanted } ?: tools.firstOrNull { it.spec.name == "composer_chemin" } ?: return null
        val out = runCatching { tool.run(kotlinx.serialization.json.JsonObject(emptyMap())).text }
            .getOrElse { if (it is kotlin.coroutines.cancellation.CancellationException) throw it; return null }
        if (raw) return out
        return "\n\nRésultat de ${tool.spec.name} (vérifié par l'app) :\n$out\nRéponds à partir de ce résultat seulement, en commençant par sa phrase cadre."
    }

    /**
     * L'IA en ligne n'a pas répondu : le fil dit pourquoi (plafond, réseau, délai…) et ce qu'on peut faire, au lieu d'une
     * phrase du moteur qui ne répondrait pas à la question. Le message vient du transport, déjà rédigé pour la personne.
     */
    internal fun onlineFailureFr(reason: AssistantFallbackReason, message: String?): String {
        val why = message?.trim()?.takeIf { it.isNotEmpty() && it.length <= 200 && !it.contains("Exception") }?.trimEnd('.')
            ?: if (reason == AssistantFallbackReason.TIMEOUT) "elle n'a pas répondu à temps" else "elle est injoignable pour l'instant"
        val next = when {
            why.contains("Plafond", ignoreCase = true) || why.contains("plafond") -> "Relève le plafond dans Réglages de l'Assistant, ou passe sur le modèle du téléphone."
            reason == AssistantFallbackReason.TIMEOUT -> "Réessaie dans un instant, ou pose une question plus courte."
            else -> "Vérifie la connexion puis réessaie ; le modèle du téléphone peut aussi répondre."
        }
        return "Je n'ai pas pu obtenir la réponse de l'IA en ligne : $why. $next"
    }

    private fun failed(
        plan: AssistantTurnPlan, modelId: String, intent: String,
        reason: AssistantFallbackReason, message: String?, latency: Long, online: Boolean = false,
    ) = Outcome(if (online) onlineFailureFr(reason, message) else plan.fallback, plan, AssistantEngineReport(
        engine = AssistantEngine.DETERMINISTIC, modelId = modelId, reason = reason,
        detail = AssistantEngineDiagnosis.explanation(reason) + (message?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()),
        latencyMs = latency, intent = intent,
        checks = listOf(AssistantCheck(
            stage = "génération", rule = "engine.${reason.name.lowercase()}",
            cause = if (reason == AssistantFallbackReason.MODEL_OUTPUT_REJECTED) AssistantCheckCause.INVALID_OUTPUT else AssistantCheckCause.EMPTY_OUTPUT,
            detail = message ?: AssistantEngineDiagnosis.label(reason), blocking = true,
        )),
    ))

    /** Les sept familles, dites comme la directive du cycle 0.42 les nomme. */
    fun causeLabel(cause: AssistantCheckCause): String = when (cause) {
        AssistantCheckCause.SAFETY -> "sécurité"
        AssistantCheckCause.INVALID_OUTPUT -> "sortie invalide"
        AssistantCheckCause.JSON_SCHEMA -> "JSON/schéma"
        AssistantCheckCause.BUSINESS_HALLUCINATION -> "hallucination métier"
        AssistantCheckCause.EMPTY_OUTPUT -> "sortie vide"
        AssistantCheckCause.PARSER_TOO_STRICT -> "analyseur trop strict"
        AssistantCheckCause.PROMPT_INADEQUATE -> "prompt inadéquat"
    }
}


/** Run51 — la réponse exacte à « As-tu accès à mes données ? » quand l'IA répond en ligne (D-25 à D-28). */
object DataAccessAnswer {
    fun online(plan: AssistantTurnPlan, healthOffered: Boolean): AssistantTurnPlan {
        val health = if (healthOffered) "Santé : je peux lire tes nuits (durée fournie par la source, score), ton poids et tes pas, chaque source à part, ainsi que les analyses locales prises en charge (distance courue, vélo, FC au repos, comparaison de 5 km, difficulté de séance). Les autres métriques se consultent dans Santé. " +
            "Seul le résumé utile part en ligne, parce que tu as activé l'accès Santé de l'Assistant et la Santé en ligne."
        else "Santé : je n'y ai pas accès en ligne. Il faut l'accès Santé de l'Assistant ET le consentement « Santé avec l'Assistant en ligne »."
        val facts = listOf(
            "Capacité en ligne — je réponds via Mistral (conversation courante) et Claude (questions exigeantes) ; seuls ton message, la conversation et ce que je lis pour te répondre partent, chiffrés.",
            "Capacité par outils — objectifs, programmes, semaine, journal (séance par séance), parcours enregistrés, calculs du moteur, séance à la demande, Le Chemin, météo publique d'un lieu nommé, recherche web pour l'information actuelle.",
            "Capacité santé — $health",
            "Limite — jamais la base brute, le GPS brut, les notes des fournisseurs ni ta position ; aucune écriture sans ta validation ; tes clés restent chiffrées sur le téléphone.",
            "Consigne — réponds directement et exactement à partir de ces lignes, en quelques phrases. Ne propose ni programme ni séance.",
        )
        val fallback = "Oui, en partie. En ligne, je lis à ta demande tes objectifs, ton journal, tes parcours et les calculs du moteur. " +
            health + " Je ne vois jamais la base brute, le GPS brut ni ta position, et je n'enregistre rien sans ta validation."
        return plan.copy(facts = facts, actions = emptyList(), fallback = fallback)
    }
}
