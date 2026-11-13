package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.encodeToString

/** Explicit command boundaries only; a conjunction within an ambition is never a batch. */
internal object AssistantActionSequences {
    data class Step(val text: String, val label: String, val binding: String,
        val capability: String, val entity: String?, val effect: String? = null)
    private val boundary = Regex("\\s*(?:;|\\bet puis\\b|\\bpuis\\b|\\bensuite\\b|(?:\\bet|[+&])\\s+(?=(?:deplace|déplace|reporte|reprends|reprendre|reactive|réactive|renomme|renommer|retire|modifie|change|ajuste|mets|prepare|prépare|remplace|raccourcis|prevois|prévois|prends|veux|ouvre|affiche|envoie|supprime|annule|cree|crée|demarre|démarre|active|desactive|désactive|termine|arrete|arrête|exporte|sauvegarde|reserve|réserve)\\b))\\s*", RegexOption.IGNORE_CASE)

    fun operation(intent: AssistantExecutableIntent): Pair<String, String?>? = when (intent) {
        is AssistantExecutableIntent.RestToday -> "choose_rest_today" to null
        is AssistantExecutableIntent.ActivityMove -> "move_planned_activity" to intent.expected.id
        is AssistantExecutableIntent.GoalTarget -> "adjust_goal_target" to intent.expected.id
        is AssistantExecutableIntent.ProgramChange -> intent.capability to intent.expected.id
        is AssistantExecutableIntent.CompositeTarget -> "adjust_composite_target" to intent.expected.id
        is AssistantExecutableIntent.Capability -> when (val request = intent.request) {
            is CapabilityRequest.PauseGoal -> "pause_goal" to request.id
            is CapabilityRequest.CompleteGoal -> "complete_goal" to request.id
            is CapabilityRequest.ExtendGoalDeadline -> "extend_goal_deadline" to request.id
            else -> null
        }
        else -> null
    }

    /** Absolute requested effect, distinct from the full source binding. No source value is adopted here. */
    fun effect(intent: AssistantExecutableIntent): String? {
        val value = when (intent) {
            is AssistantExecutableIntent.ProgramChange -> {
                val field = AssistantProgramChanges.fields(intent.expected, intent.after).singleOrNull() ?: return null
                val value = when (field) {
                    AssistantProgramChanges.Field.TITLE -> intent.after.title
                    AssistantProgramChanges.Field.DESCRIPTION -> intent.after.description
                    AssistantProgramChanges.Field.PRIORITY -> intent.after.defaultPriority
                    AssistantProgramChanges.Field.DEADLINE -> intent.after.defaultDeadline
                    AssistantProgramChanges.Field.STATUS -> intent.after.status
                }
                listOf("program", intent.expected.id, field, value)
            }
            is AssistantExecutableIntent.GoalTarget -> listOf("target", intent.expected.id, intent.expected.metric,
                intent.expected.unit, intent.target)
            is AssistantExecutableIntent.CompositeTarget -> listOf("composite", intent.expected.id, intent.selection, intent.target)
            is AssistantExecutableIntent.ActivityMove -> listOf("move", intent.expected.id, intent.at, intent.zone)
            is AssistantExecutableIntent.RestToday -> listOf("rest", intent.civilDay, intent.zone)
            is AssistantExecutableIntent.Capability -> operation(intent)?.let { listOf("capability", intent.request) }
            else -> null
        } ?: return null
        return AssistantGateway.digest(value.toString().toByteArray())
    }

    fun resolve(text: String, world: AssistantWorld, selected: AssistantContextSelection?): AssistantIntentResolution? {
        if (AssistantIntentOrchestrator.creation(text, world, selected) != null) return null
        val quoted = Regex("«[^»]*»|\"[^\"]*\"").findAll(text).map { it.range }.toList()
        val separators = boundary.findAll(text).filter { split -> quoted.none { split.range.first in it } }.toList()
        var start = 0
        val clauses = buildList {
            separators.forEach { split -> add(text.substring(start, split.range.first).trim()); start = split.range.last + 1 }
            add(text.substring(start).trim())
        }.filter { it.isNotEmpty() }
        if (clauses.size < 2) return null
        val resolutions = clauses.map { AssistantIntentOrchestrator.resolve(it, world, selected, includeSequence = false) }
        // Semicolons in quoted descriptions/programmes do not by themselves request multiple actions.
        if (resolutions.none { it != null }) return null
        if (clauses.size > 4) return AssistantIntentResolution(null,
            "Cette demande contient plus de quatre actions. Précise un premier groupe de quatre au maximum ; rien n’est exécuté.")
        val steps = clauses.zip(resolutions).map { (clause, resolution) ->
            val operation = resolution?.intent?.let(::operation)
            if (operation == null) return AssistantIntentResolution(null,
                "Je ne peux pas enchaîner toutes ces actions avec leurs reçus vérifiés. « $clause » demande un geste séparé ou une précision. " +
                    (resolution?.explanation ?: "Précise cette action.") + " Aucune des actions de cette demande n’est appliquée.")
            val accepted = requireNotNull(resolution)
            Step(clause, requireNotNull(accepted.label), requireNotNull(accepted.actionBinding()), operation.first, operation.second, effect(requireNotNull(accepted.intent)))
        }
        return AssistantIntentResolution(AssistantExecutableIntent.Sequence(steps),
            "Je peux préparer ces ${steps.size} actions une par une. Chaque action aura sa propre revue et sa confirmation ; la suivante sera relue après le reçu de la précédente.",
            steps.mapIndexed { index, step -> "${index + 1}. ${step.text}" }, "Voir les actions séparées")
    }

    fun heads(rows: List<Entry>) = rows.filterNot { it.kind in setOf("assistant_turn", "conversation_meta") }
        .associate { "${it.kind}:${it.entity}" to it.id }
    fun fingerprint(turn: AssistantTurn) = AssistantGateway.digest(Codec.json.encodeToString(turn).toByteArray())
}

/** RAM only. No permit, draft or adopted object is retained by the queue. */
internal data class AssistantActionQueue(
    val owner: String, val sourceTurnId: String, val sourceFingerprint: String, val context: AssistantContextSelection?,
    val contextRequest: Long, val presentationEpoch: Long, val dataEpoch: Long, val lifecycleEpoch: Long,
    val screenContext: String?,
    val requestToken: Any?,
    val steps: List<AssistantActionSequences.Step>, val baseline: Map<String, String>,
    val index: Int = 0, val beforeTurnIds: Set<String> = emptySet(), val childTurnId: String? = null,
    val sending: Boolean = false, val reviewSeen: Boolean = false,
    val receipts: List<String> = emptyList(), val stopped: String? = null, val resumable: Boolean = false,
    val stopAfterReceipt: Boolean = false,
    val ownedRevisions: Map<String, String> = emptyMap(),
) {
    data class ReceiptEvidence(val capability: String, val entity: String, val revision: String)
    val done get() = index == steps.size
    val ready get() = !done && stopped == null && !sending && childTurnId == null && !stopAfterReceipt
    /** A fresh preparation may use an own confirmed source, never a changed requested effect. */
    fun acceptsPreparation(step: AssistantActionSequences.Step, resolution: AssistantIntentResolution?, rows: List<Entry>): Boolean {
        if (!ready && !(resumable && stopped != null && !done && !sending && childTurnId == null)) return false
        if (!sourceCurrent(rows) || AssistantActionSequences.heads(rows) != baseline) return false
        val intent = resolution?.intent ?: return false
        if (AssistantActionSequences.operation(intent) != (step.capability to step.entity)) return false
        if (resolution.actionBinding() == step.binding) return true
        if (step.effect == null || AssistantActionSequences.effect(intent) != step.effect) return false
        val kind = when (intent) {
            is AssistantExecutableIntent.GoalTarget, is AssistantExecutableIntent.CompositeTarget -> "goal"
            is AssistantExecutableIntent.ActivityMove -> "activity"
            is AssistantExecutableIntent.ProgramChange -> "goal_program"
            else -> return false
        }
        val key = "$kind:${step.entity ?: return false}"
        return ownedRevisions[key]?.let { it == baseline[key] } == true
    }
    fun stop(reason: String) = copy(stopped = reason, resumable = false, stopAfterReceipt = false)
    fun stopManually(writing: Boolean = false) = if (writing) copy(stopAfterReceipt = true) else copy(stopped = "File arrêtée. Les confirmations déjà enregistrées restent conservées ; aucune étape suivante ne sera préparée.",
        resumable = ready)
    fun resume(rows: List<Entry>): AssistantActionQueue {
        require(resumable && stopped != null && !done && !sending && childTurnId == null) { "Cette file doit être reformulée dans son contexte actuel." }
        require(sourceCurrent(rows) && AssistantActionSequences.heads(rows) == baseline) { "La demande ou le journal a changé ; reprends avec une nouvelle demande." }
        return copy(stopped = null, resumable = false)
    }
    fun sourceCurrent(rows: List<Entry>): Boolean {
        val source = rows.singleOrNull { it.kind == "assistant_turn" && it.entity == sourceTurnId && !it.deleted }
            ?.let { runCatching { Codec.json.decodeFromString<AssistantTurn>(it.payload) }.getOrNull() } ?: return false
        return source.conversation == owner && !source.confirmed && source.actions.any { it.kind == AssistantActions.REVIEW } &&
            AssistantActionSequences.fingerprint(source) == sourceFingerprint
    }
    /** All child and domain facts come from the SAME immutable current-heads query. */
    fun canonicalTurns(rows: List<Entry>): List<AssistantTurn> {
        if (ready || stopped != null || done) return emptyList()
        return rows.asSequence().filter { it.kind == "assistant_turn" && !it.deleted &&
            if (childTurnId != null) it.entity == childTurnId else it.entity !in beforeTurnIds }
            .mapNotNull { runCatching { Codec.json.decodeFromString<AssistantTurn>(it.payload) }.getOrNull() }
            .filter { it.conversation == owner }.toList()
    }

    /** Receipt identity is grounded in the exact canonical child turn, never message text alone. */
    fun reconcile(rows: List<Entry>, turns: List<AssistantTurn>, pending: String?, receipt: ReceiptEvidence?,
        draftCapability: String?, draftEntity: String?, writing: Boolean, reviewDismissed: Boolean): AssistantActionQueue {
        if (stopped != null || done) return this
        val sourceValid = sourceCurrent(rows)
        if (ready) return when {
            !sourceValid -> stop("La demande d’origine a changé ou a été retirée. Les étapes restantes sont arrêtées.")
            AssistantActionSequences.heads(rows) != baseline -> stop("Le journal a changé. Relis la demande restante dans son nouveau contexte.")
            else -> this
        }
        val step = steps[index]
        val currentHeads = AssistantActionSequences.heads(rows)
        val child = if (childTurnId != null) turns.singleOrNull { it.id == childTurnId && it.conversation == owner }
            else turns.filter { it.id !in beforeTurnIds && it.conversation == owner && it.userText == step.text && it.selectedContext == context }.singleOrNull()
        if (child != null && (child.userText != step.text || child.selectedContext != context))
            return stop("Le tour de préparation a changé de demande ou de contexte. Les étapes suivantes sont arrêtées.")
        if (child?.confirmed == true) {
            val kind = when (step.capability) {
                "choose_rest_today" -> "decision"
                "move_planned_activity" -> "activity"
                "pause_program", "resume_program", "edit_program_metadata" -> "goal_program"
                else -> "goal"
            }
            val canonicalRevision = child.receipt.substringAfterLast(" · révision ", "")
            val canonicalRow = rows.singleOrNull { it.id == canonicalRevision && it.kind == kind &&
                (step.entity == null || it.entity == step.entity) }
            val published = receipt ?: canonicalRow?.takeIf { !writing }?.let { ReceiptEvidence(step.capability, it.entity, it.id) }
            val exact = published?.takeIf { it.capability == step.capability && (step.entity == null || it.entity == step.entity) &&
                child.receipt.substringAfterLast(" · révision ", "") == it.revision &&
                rows.any { row -> row.id == it.revision && row.kind == kind && row.entity == it.entity } }
            if (exact == null) return if (writing) this else stop("Le reçu exact de cette action n’est pas disponible. Relis le résultat avant de poursuivre.")
            val changed = (baseline.keys + currentHeads.keys).filter { baseline[it] != currentHeads[it] }
            val next = copy(index = index + 1, baseline = currentHeads, sending = false, childTurnId = null,
                reviewSeen = false, beforeTurnIds = emptySet(), receipts = receipts + exact.revision,
                ownedRevisions = ownedRevisions + ("$kind:${exact.entity}" to exact.revision))
            if (stopAfterReceipt) return next.stop("File arrêtée après le reçu de la confirmation déjà engagée. Aucune étape suivante ne sera préparée.")
            if (!sourceValid) return next.stop("La demande d’origine a changé. Le reçu confirmé est conservé ; les étapes restantes sont arrêtées.")
            return if (changed.any { currentHeads[it] != exact.revision }) next.stop("Le journal a aussi changé en dehors de cette action. Les étapes restantes sont arrêtées.") else next
        }
        if (writing) return this // canonical publication may precede the UI's receipt acknowledgement
        if (stopAfterReceipt) return stop("File arrêtée. Aucun reçu supplémentaire n’a été confirmé ; les précédents restent conservés.")
        if (!sourceValid) return stop("La demande d’origine a changé ou a été retirée. Les étapes restantes sont arrêtées.")
        if (currentHeads != baseline) return stop("Le journal a changé. Relis la demande restante dans son nouveau contexte.")
        if (pending != null) return if (pending == step.text) this else stop("Une autre demande est en cours. Cette file est arrêtée.")
        if (child == null) return stop("La préparation a été interrompue ou n’a pas produit de tour vérifiable.")
        if (child.userText != step.text || child.selectedContext != context || child.actions.none { it.kind == AssistantActions.REVIEW })
            return stop("Cette action demande une précision ou a été refusée. Les étapes suivantes sont arrêtées.")
        if (draftCapability != null && (draftCapability != step.capability || step.entity != null && draftEntity != step.entity))
            return stop("Une autre revue a été ouverte. Cette file est arrêtée.")
        if ((reviewSeen || reviewDismissed) && draftCapability == null)
            return stop("La revue a été annulée ou refusée. Les étapes suivantes sont arrêtées.")
        return copy(childTurnId = child.id, sending = false, reviewSeen = reviewSeen || draftCapability != null)
    }
}
