package com.programmesport.adaptive

import com.programmesport.*
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * Un tour de l'Assistant tel que l'écran le reçoit : le tour enregistré (réponse, faits du moteur,
 * cartes, diagnostic), et le plan du moteur qui l'a produit.
 */
internal data class AssistantReply(val turn: AssistantTurn, val plan: AssistantTurnPlan, val stopped: Boolean = false) {
    val proposal: AssistantProposal get() = plan.proposal
}

/** Ce que le moteur sait de la personne, construit depuis l'instantané de l'application. */
internal fun assistantWorld(state: Snapshot, pack: Pack, now: Long, zone: ZoneId = ZoneId.systemDefault()) = AssistantWorld(
    pack = pack,
    input = state.input(pack),
    goals = state.goals,
    programs = state.goalPrograms,
    activities = state.activities,
    observations = state.observations,
    pain = state.pain,
    tests = state.tests,
    settings = state.settings,
    now = now,
    zone = zone,
)

/** La description de la conversation que le moteur d'inférence doit tenir pour ce fil. */
internal fun assistantConversation(state: Snapshot, pack: Pack, conversation: String, previous: List<AssistantTurn>, now: Long): ChatConversation {
    val world = assistantWorld(state, pack, now)
    val preface = AssistantConversationPrompt.preface(ContentPack.assistantChatInstructions(), world.sources, now, world.zone)
    return ChatConversation(
        key = AssistantConversationPrompt.key(conversation, preface),
        preface = preface,
        replay = AssistantConversationPrompt.replay(previous),
        turnCount = previous.size,
    )
}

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
    onChunk: (String) -> Unit = {},
): AssistantReply {
    require(text.isNotBlank() && text.length <= 4000)
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val previous = repo.conversation(conversation, 12)
    val outcome = AssistantTurnRunner.run(
        text = text,
        world = assistantWorld(state, pack, now, zone),
        previous = previous,
        conversationId = conversation,
        instructions = ContentPack.assistantChatInstructions(),
        backend = backend,
        modelEnabled = state.settings.localAssistantEnabled,
        onChunk = onChunk,
    )
    val model = if (outcome.report.engine == AssistantEngine.LOCAL_MODEL) backend?.modelId.orEmpty() else "moteur"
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
    )
    withContext(NonCancellable) { repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn), now) }
    return AssistantReply(turn, outcome.plan, outcome.stopped)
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

/**
 * Appelé seulement APRÈS la transaction canonique : le tour garde sa réponse, est marqué
 * confirmé, et sa carte « Enregistrer » disparaît — elle ne doit pas pouvoir rejouer l'écriture.
 */
internal suspend fun completeAssistantTurn(repo: Repository, turn: AssistantTurn) {
    val stored = repo.conversation(turn.conversation, 30).firstOrNull { it.id == turn.id } ?: turn
    val confirmed = stored.copy(
        answer = AssistantReplyComposer.confirmed(turn.answer),
        receipt = "Déclarations confirmées et enregistrées dans le journal local.",
        confirmed = true,
        actions = turn.actions.filterNot { it.kind == AssistantActions.REVIEW },
    )
    withContext(NonCancellable) { repo.put("assistant_turn", confirmed.id, Codec.json.encodeToString(confirmed), confirmed.at) }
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
