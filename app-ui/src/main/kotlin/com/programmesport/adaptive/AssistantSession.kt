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
    val isGreeting = AssistantIntake.isGreetingOrHelp(text)
    val interpretation = if (isGreeting) {
        val greeting = AssistantIntake.greetingResponse(text)
        AssistantInterpretation(
            proposal = AssistantProposal(text, emptyList(), emptyList()),
            questions = listOf(greeting),
            explanation = greeting,
            model = "assistant-greeter"
        )
    } else if (backend == null) {
        AssistantInterpretation(AssistantIntake.parse(text,now,zone,state.goals))
    } else {
        val request = AssistantOrchestrator.request(text,state.goals,state.goalPrograms,initialEvidence,recent,now,zone)
        try {
            val plan = AssistantOrchestrator.decode(backend.interpret(ContentPack.assistantInstructions(),request))
            AssistantOrchestrator.bind(text,plan,now,zone,state.goals,state.goalPrograms,state.activities,backend.modelId,recent)
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            val deterministic = AssistantIntake.parse(text, now, zone, state.goals)
            val fallbackNotice = "Délai de réflexion dépassé (25 s). Compréhension déterministe locale appliquée."
            AssistantInterpretation(
                proposal = deterministic.copy(issues = deterministic.issues + fallbackNotice),
                explanation = fallbackNotice,
                model = "${backend.modelId}-timeout-fallback"
            )
        } catch (e: CancellationException) { throw e }
        catch (_: Throwable) {
            // Never crash, never leave the user without an answer: deterministic fallback
            val deterministic = AssistantIntake.parse(text, now, zone, state.goals)
            val fallbackNotice = "Compréhension déterministe utilisée (modèle local indisponible ou différé)."
            AssistantInterpretation(
                proposal = deterministic.copy(issues = deterministic.issues + fallbackNotice),
                explanation = fallbackNotice,
                model = "${backend.modelId}-fallback"
            )
        }
    }
    val evidence = interpretation.retrieval.flatMap { repo.retrieveMemory(it) }.distinctBy { it.id }.take(30)
    // New pain/activities must be confirmed before they can influence a prescription.
    val analysis = if(interpretation.analyses.isNotEmpty() && interpretation.proposal.intents.isEmpty())
        withContext(Dispatchers.Default) { Coach.build(pack,state.input(pack),state.tests,now) } else null
    val knowledge = interpretation.knowledgeQueries.flatMap { KnowledgePacks.search(KnowledgePacks.embedded(),it) }.distinctBy {it.document.id}.take(8)
    val receipt = if (isGreeting) {
        AssistantIntake.greetingResponse(text)
    } else buildString {
        append("${interpretation.proposal.intents.size} modification(s) proposée(s), sans enregistrement automatique. ")
        if(interpretation.navigation.isNotEmpty()) append("${interpretation.navigation.size} destination(s) trouvée(s). ")
        if(interpretation.retrieval.isNotEmpty()) append("${evidence.size} premier(s) fait(s) retrouvé(s) ; pages supplémentaires consultables. ")
        if(interpretation.analyses.isNotEmpty()) append(if(analysis==null) "Confirmez les déclarations avant de recalculer la séance." else "Analyse du moteur local disponible.")
    }
    val turn = AssistantTurn(UUID.randomUUID().toString(),conversation,now,text,receipt,interpretation.model,evidence.map {it.id})
    repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),now)
    return AssistantReply(interpretation,evidence,analysis,receipt,knowledge,turn,
        withContext(Dispatchers.Default) {assistantInsights(state,pack,interpretation,analysis,now)})
}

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
    val turn=reply.turn.copy(answer=receipt,confirmed=true)
    repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),turn.at)
    return reply.copy(receipt=receipt,analysis=analysis,turn=turn,
        insights=withContext(Dispatchers.Default) {assistantInsights(current,pack,reply.interpretation,analysis,now)},
        interpretation=reply.interpretation.copy(proposal=reply.interpretation.proposal.copy(intents=emptyList())))
}
