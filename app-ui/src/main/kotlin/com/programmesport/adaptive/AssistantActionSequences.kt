package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.encodeToString

/** Explicit command boundaries only; a conjunction within an ambition is never a batch. */
internal object AssistantActionSequences {
    data class Step(val text: String, val label: String, val binding: String,
        val capability: String, val entity: String?, val effect: String? = null,
        val selector: AssistantContextSelection? = null, val requestText: String? = null, val programSourceStep: Int? = null)


    fun operation(intent: AssistantExecutableIntent): Pair<String, String?>? = when (intent) {
        is AssistantExecutableIntent.RestToday -> "choose_rest_today" to null
        is AssistantExecutableIntent.ActivityMove -> "move_planned_activity" to intent.expected.id
        is AssistantExecutableIntent.GoalTarget -> "adjust_goal_target" to intent.expected.id
        is AssistantExecutableIntent.ProgramChange -> intent.capability to intent.expected.id
        is AssistantExecutableIntent.CompositeTarget -> "adjust_composite_target" to intent.expected.id
        is AssistantExecutableIntent.Capability -> when (val request = intent.request) {
            is CapabilityRequest.CancelPlannedActivity -> "cancel_planned_activity" to request.id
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
        val modes = AssistantRequestModes.clauses(text)
        if (modes.size < 2) return null
        // « via X puis Y » names ordered places, not independent actions. Keep actual
        // commands (including questions, refusals and conditions) on the sequence path.
        if(modes.drop(1).all {it.kind==AssistantRequestModes.Kind.INSTRUCTION && !AssistantRequestModes.startsExplicitInstruction(it.text)} &&
            (AssistantOutdoorRequests.resolve(text)?.intent as? AssistantExecutableIntent.Itinerary)?.request?.stops?.isNotEmpty()==true) return null
        val clauses = modes.filter { it.kind == AssistantRequestModes.Kind.INSTRUCTION }.map { it.text }
        if (clauses.isEmpty()) return null
        val omitted = modes.filter { it.kind != AssistantRequestModes.Kind.INSTRUCTION }
        var preview = world
        var reference: AssistantProgramReferences.Reference? = null
        val resolved = clauses.mapIndexed { index, clause ->
            val source = reference
            val identity = AssistantProgramRequests.identityText(clause)
            val selector = source?.let { AssistantContextSelection("program", it.id) }
            val candidate = selector != null && AssistantProgramRequests.candidate(clause, selector)
            val linked = candidate && source != null && AssistantProgramReferences.accepts(source, identity, preview.programs)
            val ambiguous = candidate && source != null && AssistantProgramReferences.ambiguous(source, identity, preview.programs)
            var resolution = if (ambiguous) AssistantIntentResolution(null,
                "Cette référence peut désigner le programme renommé ou un autre programme. Choisis explicitement son contexte ; aucun alias n’est deviné.")
                else if (linked) AssistantProgramRequests.resolve(clause, preview, selector, source)
                else AssistantIntentOrchestrator.resolve(clause, preview, selected, includeSequence = false)
            val intent = resolution?.intent
            var requestText: String? = null
            if (intent is AssistantExecutableIntent.ProgramChange) {
                val review = AssistantProgramChanges.review(intent.expected, intent.after, preview.goals,
                    preview.settings.assistantHealthAccess, preview.now, preview.zone)
                var sourceAccepted = true
                val parsedBinding = requireNotNull(resolution).actionBinding()
                if (linked) {
                    val canonicalRequest = AssistantProgramReferences.request(review, preview.zone)
                    requestText = canonicalRequest
                    val canonical = AssistantProgramRequests.resolve(canonicalRequest, preview, selector)
                    if (canonical == null || canonical.actionBinding() != parsedBinding || canonical.intent?.let(::effect) != effect(intent)) {
                        resolution = AssistantIntentResolution(null, "Cette référence demande une précision avant de préparer une nouvelle revue.")
                        sourceAccepted = false
                    }
                }
                if (sourceAccepted) {
                    reference = AssistantProgramReferences.from(review, index)
                    // Only a programme proposal is projected here. No engine Input, actual or journal head changes.
                    preview = preview.copy(programs = preview.programs.map { if (it.id == intent.expected.id) intent.after else it })
                }
            }
            Triple(clause, resolution, if (linked) Triple(selector, requestText, source?.sourceStep) else null)
        }
        // Semicolons in quoted descriptions/programmes do not by themselves request multiple actions.
        if (resolved.none { it.second != null }) return null
        if (clauses.size > 4) return AssistantIntentResolution(null,
            "Cette demande contient plus de quatre actions. Précise un premier groupe de quatre au maximum ; rien n’est exécuté.")
        val steps = resolved.map { (clause, resolution, link) ->
            val operation = resolution?.intent?.let(::operation)
            if (operation == null) return AssistantIntentResolution(null,
                "Je ne peux pas enchaîner toutes ces actions avec leurs reçus vérifiés. « $clause » demande un geste séparé ou une précision. " +
                    (resolution?.explanation ?: "Précise cette action.") + " Aucune des actions de cette demande n’est appliquée.")
            val accepted = requireNotNull(resolution)
            Step(clause, requireNotNull(accepted.label), requireNotNull(accepted.actionBinding()), operation.first, operation.second,
                effect(requireNotNull(accepted.intent)), link?.first, link?.second, link?.third)
        }
        return AssistantIntentResolution(AssistantExecutableIntent.Sequence(steps),
            "Je peux préparer ces ${steps.size} actions une par une. Chaque action aura sa propre revue et sa confirmation ; la suivante sera relue après le reçu de la précédente.",
            steps.mapIndexed { index, step -> "${index + 1}. ${step.text}" } + omitted.map {
                when (it.kind) {
                    AssistantRequestModes.Kind.CONDITIONAL -> "Condition à vérifier ou préciser, sans préparation : ${it.text}"
                    AssistantRequestModes.Kind.QUESTION -> "Question conservée, sans préparation d’action : ${it.text}"
                    else -> "Clause sans action préparée : ${it.text}"
                }
            }, "Voir les actions séparées")
    }

    /** Sources an action may depend on. Display markers (an editorial seen today) are written in the
     *  background and never a source: counting them would void every pending choice after a screen refresh. */
    fun heads(rows: List<Entry>) = rows.filterNot { it.kind in setOf("assistant_turn", "conversation_meta", "editorial_shown") }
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
    val requestIdentity: Any? = null,
) {
    data class ReceiptEvidence(val capability: String, val entity: String, val revision: String)
    val done get() = index == steps.size
    val ready get() = !done && stopped == null && !sending && childTurnId == null && !stopAfterReceipt
    fun bindCommittedTurn(identity: Any, turnId: String): AssistantActionQueue {
        if (requestIdentity !== identity || turnId.isBlank() || turnId in beforeTurnIds || childTurnId != null && childTurnId != turnId)
            return stop("L’accusé de préparation n’appartient pas à cette requête. Aucun reçu étranger n’est repris.")
        return copy(childTurnId = turnId)
    }
    fun selector(step: AssistantActionSequences.Step) = step.selector ?: context
    fun request(step: AssistantActionSequences.Step) = step.requestText ?: step.text
    fun referencePending(stepIndex: Int): Boolean {
        val step = steps.getOrNull(stepIndex) ?: return false
        val source = step.programSourceStep ?: return false
        val entity = step.entity ?: return false
        return source >= index && source < stepIndex && steps.getOrNull(source)?.let {
            it.entity == step.entity && it.capability in setOf("pause_program", "resume_program", "edit_program_metadata")
        } == true && step.selector == AssistantContextSelection("program", entity)
    }
    fun referenceCurrent(step: AssistantActionSequences.Step): Boolean {
        val source = step.programSourceStep ?: return true
        val key = "goal_program:${step.entity ?: return false}"
        return source < index && step.selector == AssistantContextSelection("program", step.entity) &&
            receipts.getOrNull(source)?.let { it == ownedRevisions[key] && it == baseline[key] } == true
    }
    /** A fresh preparation may use an own confirmed source, never a changed requested effect. */
    fun acceptsPreparation(step: AssistantActionSequences.Step, resolution: AssistantIntentResolution?, rows: List<Entry>): Boolean {
        if (!ready && !(resumable && stopped != null && !done && !sending && childTurnId == null)) return false
        if (!referenceCurrent(step) || !sourceCurrent(rows) || AssistantActionSequences.heads(rows) != baseline) return false
        val intent = resolution?.intent ?: return false
        if (AssistantActionSequences.operation(intent) != (step.capability to step.entity)) return false
        if (resolution.actionBinding() == step.binding) return true
        if (step.effect == null || AssistantActionSequences.effect(intent) != step.effect) return false
        val kind = when (intent) {
            is AssistantExecutableIntent.GoalTarget, is AssistantExecutableIntent.CompositeTarget -> "goal"
            is AssistantExecutableIntent.ActivityMove -> "activity"
            is AssistantExecutableIntent.Capability -> if (intent.request is CapabilityRequest.CancelPlannedActivity) "activity" else return false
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
        if (ready || stopped != null || done || requestIdentity != null && childTurnId == null) return emptyList()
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
        if (requestIdentity != null && childTurnId == null) return when {
            !sourceValid -> stop("La demande d’origine a changé. Les étapes restantes sont arrêtées.")
            pending == request(step) || writing -> this
            else -> stop("Cette préparation n’a pas produit son propre tour vérifié. Aucun autre reçu n’est repris.")
        }
        if (!referenceCurrent(step)) return stop("Le reçu du programme référencé n’est pas disponible. Aucune étape suivante n’est préparée.")
        val currentHeads = AssistantActionSequences.heads(rows)
        val child = if (childTurnId != null) turns.singleOrNull { it.id == childTurnId && it.conversation == owner }
            else turns.filter { it.id !in beforeTurnIds && it.conversation == owner && it.userText == request(step) && it.selectedContext == selector(step) }.singleOrNull()
        if (child != null && (child.userText != request(step) || child.selectedContext != selector(step)))
            return stop("Le tour de préparation a changé de demande ou de contexte. Les étapes suivantes sont arrêtées.")
        if (child?.confirmed == true) {
            val kind = when (step.capability) {
                "choose_rest_today" -> "decision"
                "move_planned_activity", "cancel_planned_activity" -> "activity"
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
                reviewSeen = false, beforeTurnIds = emptySet(), requestIdentity = null, receipts = receipts + exact.revision,
                ownedRevisions = ownedRevisions + ("$kind:${exact.entity}" to exact.revision))
            if (stopAfterReceipt) return next.stop("File arrêtée après le reçu de la confirmation déjà engagée. Aucune étape suivante ne sera préparée.")
            if (!sourceValid) return next.stop("La demande d’origine a changé. Le reçu confirmé est conservé ; les étapes restantes sont arrêtées.")
            return if (changed.any { currentHeads[it] != exact.revision }) next.stop("Le journal a aussi changé en dehors de cette action. Les étapes restantes sont arrêtées.") else next
        }
        if (writing) return this // canonical publication may precede the UI's receipt acknowledgement
        if (stopAfterReceipt) return stop("File arrêtée. Aucun reçu supplémentaire n’a été confirmé ; les précédents restent conservés.")
        if (!sourceValid) return stop("La demande d’origine a changé ou a été retirée. Les étapes restantes sont arrêtées.")
        if (currentHeads != baseline) return stop("Le journal a changé. Relis la demande restante dans son nouveau contexte.")
        if (pending != null) return if (pending == request(step)) this else stop("Une autre demande est en cours. Cette file est arrêtée.")
        if (child == null) return stop("La préparation a été interrompue ou n’a pas produit de tour vérifiable.")
        if (child.userText != request(step) || child.selectedContext != selector(step) || child.actions.none { it.kind == AssistantActions.REVIEW })
            return stop("Cette action demande une précision ou a été refusée. Les étapes suivantes sont arrêtées.")
        if (draftCapability != null && (draftCapability != step.capability || step.entity != null && draftEntity != step.entity))
            return stop("Une autre revue a été ouverte. Cette file est arrêtée.")
        if ((reviewSeen || reviewDismissed) && draftCapability == null)
            return stop("La revue a été annulée ou refusée. Les étapes suivantes sont arrêtées.")
        return copy(childTurnId = child.id, sending = false, reviewSeen = reviewSeen || draftCapability != null)
    }
}
