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

    var report = AssistantEngineReport(AssistantEngine.DETERMINISTIC, backend?.modelId.orEmpty())
    val interpretation = when {
        followUp != null -> {
            report = AssistantEngineReport(
                AssistantEngine.GREETING, backend?.modelId.orEmpty(), AssistantFallbackReason.FOLLOW_UP_FAST_PATH,
                AssistantEngineDiagnosis.explanation(AssistantFallbackReason.FOLLOW_UP_FAST_PATH),
            )
            AssistantInterpretation(
                proposal = AssistantProposal(text, emptyList(), emptyList()),
                navigation = followUp.goalId?.let { listOf(AssistantNavigation("goal", it)) } ?: emptyList(),
                explanation = followUp.sentence,
                model = "assistant-followup",
            )
        }
        greeting != null -> {
            report = AssistantEngineReport(
                AssistantEngine.GREETING, backend?.modelId.orEmpty(), AssistantFallbackReason.GREETING_FAST_PATH,
                AssistantEngineDiagnosis.explanation(AssistantFallbackReason.GREETING_FAST_PATH),
            )
            // The greeting is carried once, by the reply. Until 0.33 it was ALSO pushed into
            // `questions`, which the thread renders under the bubble — hence the duplicated
            // "Bonjour ! Je suis votre assistant…" reported during the recette.
            AssistantInterpretation(
                proposal = AssistantProposal(text, emptyList(), emptyList()),
                explanation = greeting,
                model = "assistant-greeter",
            )
        }
        backend == null || !state.settings.localAssistantEnabled -> {
            // Audit (retour de recette 0.34) : un modèle de plusieurs Go qui n'apporte, sur cet
            // appareil, que ce que le moteur déterministe sait déjà faire — au prix d'un
            // processus qui meurt ou dépasse son délai — ne justifie pas d'être maintenu coûte
            // que coûte. Désactiver l'IA locale est un choix de premier ordre, pas un
            // contournement : aucune tentative de démarrage du moteur n'a lieu, le moteur
            // déterministe répond seul, et la raison exacte reste visible dans le diagnostic.
            val reason = if (backend == null) AssistantFallbackReason.MODEL_NOT_INSTALLED
                else AssistantFallbackReason.LOCAL_MODEL_DISABLED
            report = AssistantEngineReport(
                AssistantEngine.DETERMINISTIC, backend?.modelId.orEmpty(), reason,
                AssistantEngineDiagnosis.explanation(reason),
            )
            AssistantInterpretation(AssistantIntake.parse(text,now,zone,state.goals))
        }
        else -> {
            val request = AssistantOrchestrator.request(text,state.goals,state.goalPrograms,initialEvidence,recent,now,zone)
            val startedAt = System.currentTimeMillis()
            try {
                val plan = AssistantOrchestrator.decode(backend.interpret(ContentPack.assistantInstructions(),request))
                val bound = AssistantOrchestrator.bind(
                    text,plan,now,zone,state.goals,state.goalPrograms,state.activities,backend.modelId,recent)
                report = AssistantEngineReport(
                    AssistantEngine.LOCAL_MODEL, backend.modelId, AssistantFallbackReason.NONE,
                    AssistantEngineDiagnosis.explanation(AssistantFallbackReason.NONE),
                    latencyMs = System.currentTimeMillis() - startedAt,
                )
                bound
            } catch (e: CancellationException) {
                // A real cancellation (the user pressed Arrêter) must propagate; only a timeout
                // of our own withTimeout is treated as a fallback.
                if (e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                val reason = AssistantFallbackReason.TIMEOUT
                report = fallbackReport(backend.modelId, reason, System.currentTimeMillis() - startedAt)
                AssistantInterpretation(
                    proposal = AssistantIntake.parse(text,now,zone,state.goals),
                    model = "${backend.modelId}-fallback",
                )
            } catch (t: Throwable) {
                // Never crash and never leave the user without an answer — but never hide the
                // cause either. Seven distinct conditions used to collapse into one opaque
                // sentence; each is now classified, stored on the turn and shown in the thread.
                val reason = AssistantEngineDiagnosis.classify(t)
                report = fallbackReport(backend.modelId, reason, System.currentTimeMillis() - startedAt)
                AssistantInterpretation(
                    proposal = AssistantIntake.parse(text,now,zone,state.goals),
                    model = "${backend.modelId}-fallback",
                )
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
    val answer = AssistantReplyComposer.reply(interpretation, greeting)
    val receipt = if (greeting != null || followUp != null) "" else
        AssistantReplyComposer.receipt(interpretation, evidence.size, analysis != null)
    val turn = AssistantTurn(UUID.randomUUID().toString(),conversation,now,text,answer,interpretation.model,
        evidence.map {it.id},receipt=receipt,engineReport=report)
    repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),now)
    return AssistantReply(interpretation,evidence,analysis,receipt,knowledge,turn,
        withContext(Dispatchers.Default) {assistantInsights(state,pack,interpretation,analysis,now)})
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
