package com.programmesport.adaptive

import com.programmesport.*
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

internal data class AssistantReply(val interpretation: AssistantInterpretation, val evidence: List<Entry>,
    val analysis: CoachTrajectory?, val receipt: String, val knowledge: List<KnowledgeHit>, val turn: AssistantTurn, val insights: List<AssistantInsight> = emptyList())

/** All side effects stay in trusted application code. Model prose is never an execution receipt. */
internal suspend fun interpretAssistant(repo: Repository, state: Snapshot, pack: Pack,
    backend: LocalLanguageBackend?, text: String, conversation: String): AssistantReply {
    require(text.isNotBlank() && text.length <= 4000)
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val recent = repo.conversation(conversation,4)
    val initialEvidence = repo.retrieveMemory(MemoryQuery.fromNaturalText(text.take(1000),zone))
    val greeting = if (AssistantIntake.isGreetingOrHelp(text)) AssistantIntake.greetingResponse(text) else null
    // Resolved from domain state (the goal itself), not from re-reading past turns: a follow-up
    // like "à ce rythme, combien de temps pour atteindre cet objectif ?" is answerable without
    // the model, and must stay answerable when the model does not (docs/DIAGNOSTIC-RECETTE-0.33.md
    // and the 0.34 recette, where the local engine did not produce a usable reply on device).
    val followUp = if (greeting == null) FollowUpQueries.resolve(text, pack, state.goals) else null
    // Distance, duree, allure : deux grandeurs et une question. Le calcul appartient au moteur,
    // comme tous les calculs de ce produit. Quand le modele repond, ce resultat lui est donne
    // comme un fait verifie — il explique un bon chiffre au lieu d'en inventer un. Quand le
    // modele n'est pas la, c'est la reponse. FollowUpQueries garde la priorite : il connait
    // les objectifs enregistres, donc il en sait plus sur la meme question.
    val computed = if (greeting == null && followUp == null) PaceQuestions.resolve(text) else null

    var report = AssistantEngineReport(AssistantEngine.DETERMINISTIC, backend?.modelId.orEmpty())
    val modelUsable = backend != null && state.settings.localAssistantEnabled
    // Analyse deterministe faite d'emblee, et pas seulement en cas d'echec : c'est elle qui
    // porte les ecritures proposees, et c'est elle qui decide du mode envoye au modele
    // (AssistantPromptRouting). Le modele n'est plus une alternative au moteur, il en est la
    // couche de langage — la repartition que la recette 0.37 a demandee explicitement.
    val deterministic = AssistantIntake.parse(text, now, zone, state.goals)
    val interpretation = when {
        !modelUsable -> {
            // Audit (retour de recette 0.34) : desactiver l'IA locale est un choix de premier
            // ordre, pas un contournement. Aucune tentative de demarrage n'a lieu, le moteur
            // deterministe repond seul, et la raison exacte reste visible dans le diagnostic.
            // Le diagnostic nomme la voie qui a REPONDU, pas seulement l'absence de modele :
            // une salutation rendue sans modele reste une reponse directe, pas un repli. Les
            // confondre ferait lire « repli deterministe » sur un tour qui n'a rien tente.
            val reason = when {
                followUp != null -> AssistantFallbackReason.FOLLOW_UP_FAST_PATH
                computed != null -> AssistantFallbackReason.COMPUTED_ANSWER
                greeting != null -> AssistantFallbackReason.GREETING_FAST_PATH
                backend == null -> AssistantFallbackReason.MODEL_NOT_INSTALLED
                else -> AssistantFallbackReason.LOCAL_MODEL_DISABLED
            }
            val engine = if (followUp != null || greeting != null || computed != null)
                AssistantEngine.GREETING else AssistantEngine.DETERMINISTIC
            report = AssistantEngineReport(
                engine, backend?.modelId.orEmpty(), reason,
                AssistantEngineDiagnosis.explanation(reason),
            )
            // Les voies rapides ne servent plus qu'ici : sans modele, une salutation ou un
            // suivi merite toujours une phrase, mais ce n'est plus une raison de priver
            // l'utilisateur du modele quand celui-ci fonctionne (critere 12 de la recette).
            when {
                followUp != null -> AssistantInterpretation(
                    proposal = AssistantProposal(text, emptyList(), emptyList()),
                    navigation = followUp.goalId?.let { listOf(AssistantNavigation("goal", it)) } ?: emptyList(),
                    explanation = followUp.sentence,
                    model = "assistant-followup",
                )
                computed != null -> AssistantInterpretation(
                    proposal = AssistantProposal(text, emptyList(), emptyList()),
                    explanation = computed.sentence,
                    model = "assistant-calcul",
                )
                greeting != null -> AssistantInterpretation(
                    proposal = AssistantProposal(text, emptyList(), emptyList()),
                    explanation = greeting,
                    model = "assistant-greeter",
                )
                // Le moteur repond seul, et il dit pourquoi il est seul : renvoyer la
                // personne a sa formulation quand la cause est « aucun modele installe » lui
                // fait perdre son temps sur la seule chose qu'elle ne peut pas corriger.
                else -> AssistantInterpretation(
                    deterministic,
                    explanation = AssistantReplyComposer.withoutModel(
                        AssistantInterpretation(deterministic), reason,
                    ),
                )
            }
        }
        else -> {
            val model = requireNotNull(backend)
            val budget = model.contextBudget
            val requested = AssistantPromptRouting.modeFor(text, deterministic.intents.size)
            val toolInstructions = ContentPack.assistantInstructions()
            val toolBudget = AssistantPromptBudget.requestCharacterBudget(budget, toolInstructions.length)
            // Le profil sportif permanent : ce que l'application sait deja de la personne,
            // choisi pour CETTE question et borne. Construit une fois pour les deux modes.
            // Voir AthleteContext — jusqu'a la 0.38 incluse, le mode conversation ne portait
            // ni objectif, ni seance, ni douleur, et il fallait donc tout redire a chaque tour.
            val athleteSources = AthleteSources(
                goals = state.goals,
                programs = state.goalPrograms,
                activities = state.activities,
                observations = state.observations,
                pain = state.pain,
                tests = state.tests,
                settings = state.settings,
            )
            fun athleteFor(share: Int): String =
                runCatching { AthleteContext.compose(text, athleteSources, share, now, zone) }
                    .getOrDefault("")
            // Un profil trop etroit pour les instructions d'outils ne produit plus un delai
            // depasse : il produit un tour de conversation, une extraction deterministe et une
            // cause nommee. Voir AssistantFallbackReason.CONTEXT_TOO_SMALL.
            val downgraded = requested == AssistantPromptMode.EXTRACTION &&
                !AssistantPromptBudget.fits(budget, toolInstructions.length)
            val mode = if (downgraded) AssistantPromptMode.CONVERSATION else requested
            val startedAt = System.currentTimeMillis()
            try {
                if (mode == AssistantPromptMode.CONVERSATION) {
                    val instructions = ContentPack.assistantConversationInstructions()
                    val conversationBudget =
                        AssistantPromptBudget.requestCharacterBudget(budget, instructions.length)
                    val request = assistantConversationRequest(
                        text, recent, now, zone, conversationBudget,
                        // Un peu plus de la moitie du budget de requete : assez pour un profil
                        // utile, pas au point d'evincer le message et les tours precedents.
                        athlete = athleteFor((conversationBudget * 55) / 100),
                        // Le calcul est deja fait, exactement. Le modele explique ce chiffre ;
                        // il n'a pas a le retrouver, et il n'a pas le droit d'en proposer un
                        // autre. C'est la repartition que ce produit s'est donnee : le moteur
                        // calcule, le modele parle.
                        computed = computed?.sentence,
                    )
                    val spoken = model.interpret(instructions, request)
                    // Le modele parle ; il n'ecrit pas. Les intentions restent celles du moteur
                    // deterministe, donc une phrase ne peut jamais devenir une ecriture — et
                    // c'est pourquoi un plan rendu ici n'est jamais lie : seule sa phrase est
                    // reprise, jamais ses outils.
                    val spokenPlan = runCatching { AssistantOrchestrator.decodeOrNull(spoken) }.getOrNull()
                    val prose = spokenPlan?.answer?.takeIf { it.isNotBlank() }
                        ?: AssistantPlanEnvelope.prose(spoken)
                        ?: throw LocalInferenceUnavailable(
                            AssistantFallbackReason.MODEL_OUTPUT_REJECTED,
                            "Le modèle local n'a produit aucun texte exploitable.",
                        )
                    report = AssistantEngineReport(
                        AssistantEngine.LOCAL_MODEL, model.modelId,
                        if (downgraded) AssistantFallbackReason.CONTEXT_TOO_SMALL else AssistantFallbackReason.NONE,
                        AssistantEngineDiagnosis.explanation(
                            if (downgraded) AssistantFallbackReason.CONTEXT_TOO_SMALL else AssistantFallbackReason.NONE),
                        latencyMs = System.currentTimeMillis() - startedAt,
                    )
                    AssistantInterpretation(
                        proposal = spokenProposal(text, deterministic),
                        explanation = prose.take(4000),
                        model = model.modelId,
                    )
                } else {
                    val request = AssistantOrchestrator.request(
                        text, state.goals, state.goalPrograms, initialEvidence, recent, now, zone, toolBudget,
                        // Part plus modeste en extraction : les identifiants canoniques y sont
                        // indispensables pour lier une proposition d'ecriture a un objet reel.
                        athlete = athleteFor((toolBudget * 30) / 100))
                    val raw = model.interpret(toolInstructions, request)
                    val plan = AssistantOrchestrator.decodeOrNull(raw)
                    report = AssistantEngineReport(
                        AssistantEngine.LOCAL_MODEL, model.modelId, AssistantFallbackReason.NONE,
                        AssistantEngineDiagnosis.explanation(AssistantFallbackReason.NONE),
                        latencyMs = System.currentTimeMillis() - startedAt,
                    )
                    if (plan == null) {
                        // Le modele a repondu en prose alors qu'un plan etait demande. Sa phrase
                        // vaut mieux qu'une description generee : elle est affichee, et les
                        // ecritures proposees restent celles du moteur deterministe.
                        val prose = AssistantPlanEnvelope.prose(raw)
                            ?: throw LocalInferenceUnavailable(
                                AssistantFallbackReason.MODEL_OUTPUT_REJECTED,
                                "Le modèle local n'a produit aucun texte exploitable.",
                            )
                        AssistantInterpretation(
                            proposal = spokenProposal(text, deterministic),
                            explanation = prose.take(4000),
                            model = model.modelId,
                        )
                    } else {
                        AssistantOrchestrator.bind(
                            text, plan, now, zone, state.goals, state.goalPrograms, state.activities,
                            model.modelId, recent)
                    }
                }
            } catch (e: CancellationException) {
                // Une vraie annulation (l'utilisateur a appuye sur Arreter) doit remonter ;
                // seul un depassement de notre propre withTimeout devient un repli.
                if (e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                report = fallbackReport(model.modelId, AssistantFallbackReason.TIMEOUT,
                    System.currentTimeMillis() - startedAt)
                deterministicOrFastPath(text, deterministic, greeting, followUp, computed, model.modelId)
            } catch (t: Throwable) {
                // Ne jamais planter et ne jamais laisser l'utilisateur sans reponse — mais ne
                // jamais masquer la cause non plus : chaque condition est classee, stockee sur
                // le tour et visible dans le fil.
                report = fallbackReport(model.modelId, AssistantEngineDiagnosis.classify(t),
                    System.currentTimeMillis() - startedAt)
                deterministicOrFastPath(text, deterministic, greeting, followUp, computed, model.modelId)
            }
        }
    }

    val evidence = interpretation.retrieval.flatMap { repo.retrieveMemory(it) }.distinctBy { it.id }.take(30)
    // New pain/activities must be confirmed before they can influence a prescription.
    val analysis = if(interpretation.analyses.isNotEmpty() && interpretation.proposal.intents.isEmpty())
        withContext(Dispatchers.Default) { Coach.build(pack,state.input(pack),state.tests,now) } else null
    val knowledge = interpretation.knowledgeQueries.flatMap { KnowledgePacks.search(KnowledgePacks.embedded(),it) }.distinctBy {it.document.id}.take(8)

    // Two distinct texts, stored separately: `answer` is the sentence the thread shows,
    // `receipt` the technical summary rendered under it and collapsed by default.
    // `greeting` n'est plus passe ici : il ecraserait la phrase du modele quand celui-ci a
    // repondu a « Bonjour, comment vas-tu ? », ce que la recette 0.37 demande explicitement
    // d'obtenir. Les voies rapides posent deja leur texte dans `explanation` quand elles
    // servent, c'est-a-dire quand le modele n'a pas abouti.
    val answer = AssistantReplyComposer.reply(interpretation)
    // Un accuse technique ne s'affiche que s'il y a quelque chose a acquitter. Une reponse
    // directe n'en a pas : c'est une phrase, pas une proposition. Le critere est le moteur
    // qui a repondu, et non plus « est-ce que l'une des deux voies rapides existait » — un
    // tour rendu par le modele peut desormais porter une salutation resolue en parallele.
    val receipt = if (report.engine == AssistantEngine.GREETING) "" else
        AssistantReplyComposer.receipt(interpretation, evidence.size, analysis != null)
    val turn = AssistantTurn(UUID.randomUUID().toString(),conversation,now,text,answer,interpretation.model,
        evidence.map {it.id},receipt=receipt,engineReport=report)
    repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),now)
    return AssistantReply(interpretation,evidence,analysis,receipt,knowledge,turn,
        withContext(Dispatchers.Default) {assistantInsights(state,pack,interpretation,analysis,now)})
}

/**
 * La proposition a soumettre a la revue quand c'est le MODELE qui a repondu.
 *
 * [AssistantIntake.NOTHING_RECOGNISED] est la facon dont le moteur deterministe dit qu'il n'a
 * rien trouve. C'est une information utile quand c'est LUI qui repond ; ce n'en est pas une
 * derriere « Quelle est la capitale de la France ? ». La laisser passer ferait apparaitre une
 * revue de confirmation sur un message de conversation, puisque `requiresConfirmation` se
 * declenche sur la moindre remarque.
 *
 * **Seule celle-la est retiree.** Un RPE hors bornes, un objectif introuvable ou un chrono
 * invraisemblable restent vrais quel que soit le repondant : les filtrer ferait disparaitre
 * un avertissement legitime derriere une phrase du modele. Les intentions reconnues sont
 * conservees telles quelles — elles restent la seule voie d'ecriture.
 */
private fun spokenProposal(text: String, deterministic: AssistantProposal): AssistantProposal {
    val issues = deterministic.issues.filterNot { it == AssistantIntake.NOTHING_RECOGNISED }
    return if (issues == deterministic.issues) deterministic
    else deterministic.copy(original = text, issues = issues)
}

/**
 * Ce que l'Assistant repond quand le modele n'a pas abouti : la voie rapide si elle
 * s'applique, l'analyse deterministe sinon. Le modele reste nomme dans l'identifiant afin que
 * le fil distingue « pas de modele » de « le modele a echoue ».
 */
private fun deterministicOrFastPath(
    text: String,
    deterministic: AssistantProposal,
    greeting: String?,
    followUp: FollowUpQueries.Answer?,
    computed: PaceQuestions.Answer?,
    modelId: String,
): AssistantInterpretation = when {
    followUp != null -> AssistantInterpretation(
        proposal = AssistantProposal(text, emptyList(), emptyList()),
        navigation = followUp.goalId?.let { listOf(AssistantNavigation("goal", it)) } ?: emptyList(),
        explanation = followUp.sentence,
        model = "$modelId-fallback",
    )
    computed != null -> AssistantInterpretation(
        proposal = AssistantProposal(text, emptyList(), emptyList()),
        explanation = computed.sentence,
        model = "$modelId-fallback",
    )
    greeting != null -> AssistantInterpretation(
        proposal = AssistantProposal(text, emptyList(), emptyList()),
        explanation = greeting,
        model = "$modelId-fallback",
    )
    else -> AssistantInterpretation(deterministic, model = "$modelId-fallback")
}

private fun fallbackReport(modelId: String, reason: AssistantFallbackReason, latencyMs: Long) =
    AssistantEngineReport(
        AssistantEngine.DETERMINISTIC, modelId, reason,
        AssistantEngineDiagnosis.explanation(reason), latencyMs,
    )

internal fun memoryLabel(entry: Entry): String = runCatching {
    when(entry.kind) {
        "pain" -> Codec.json.decodeFromString<Pain>(entry.payload).let { "${it.zone} · ${it.side} · ${if(it.status=="resolved") "résolue" else "signalée"} · ${it.intensity?.let { n -> "$n/10" } ?: "intensité inconnue"}" }
        "goal" -> Codec.json.decodeFromString<Goal>(entry.payload).let { "${it.name} · ${goalLabel(it.status)}" }
        "goal_program" -> Codec.json.decodeFromString<GoalProgram>(entry.payload).title
        "activity" -> Codec.json.decodeFromString<Activity>(entry.payload).let { "${it.sport} · ${it.distanceM?.let { n -> "$n m" } ?: "distance inconnue"} · ${if(it.state==ActivityState.COMPLETED) "réalisée" else "non réalisée"}" }
        else -> "${entry.kind} · donnée du journal"
    }
}.getOrDefault("Donnée historique")

/** Called only after the canonical transaction succeeded, never on a model's assertion. */
internal suspend fun completeAssistantReply(repo: Repository, pack: Pack, reply: AssistantReply): AssistantReply {
    val now=System.currentTimeMillis()
    val current=Snapshot(repo.current(),true)
    val analysis=if(reply.interpretation.analyses.isNotEmpty()) {
        withContext(Dispatchers.Default) {Coach.build(pack,current.input(pack),current.tests,now)}
    } else null
    val receipt="Déclarations confirmées et enregistrées dans le journal local."+
        if(analysis!=null) " Analyse recalculée avec ces déclarations." else ""
    // Keep the natural-language reply: confirming must not replace what the assistant said with
    // a receipt, otherwise re-opening the conversation shows receipts again (defect D). But the
    // sentence itself may end on "rien n'est enregistré tant que vous n'avez pas confirmé" — now
    // false — which contradicted this very receipt when both were shown together (defect
    // reported after 0.34). Only that trailing clause is swapped; the rest of the answer stands.
    val answer=AssistantReplyComposer.confirmed(reply.turn.answer)
    val turn=reply.turn.copy(answer=answer,receipt=receipt,confirmed=true)
    repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),turn.at)
    return reply.copy(receipt=receipt,analysis=analysis,turn=turn,
        insights=withContext(Dispatchers.Default) {assistantInsights(current,pack,reply.interpretation,analysis,now)},
        interpretation=reply.interpretation.copy(proposal=reply.interpretation.proposal.copy(intents=emptyList())))
}
