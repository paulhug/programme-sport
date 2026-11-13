package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.training.NextSportSessionBinding
import com.programmesport.experience.training.NextSportSessionStart

internal object AssistantNextSession {
    data class Prepared(val source: Session? = null, val scene: NextSportSessionBinding.Scene? = null,
        val unavailable: String? = null)
    private fun binding(session: Session) = AssistantGateway.digest(Codec.json.encodeToString(Session.serializer(), session).toByteArray())

    fun resolve(original: String, world: AssistantWorld, selected: AssistantContextSelection?): AssistantIntentResolution? {
        val clean = AssistantSignals.flatten(original)
        if (!AssistantSessionScope.next(original) ||
            !Regex("\\b(?:prepare|preparer|propose|proposer|adapte|adapter|raccourcis|raccourcir|ecourte|ecourter|reduis|reduire)\\b").containsMatchIn(clean)) return null
        val id = selected?.takeIf { it.kind == "session" }?.id ?: return AssistantIntentResolution(null,
            "Choisis le bilan de la séance source pour préparer une prochaine séance avec ce budget. Aucun programme ni séance ouverte n’est choisi à sa place.")
        val source = world.input.sessions.singleOrNull { it.id == id }
            ?: return AssistantIntentResolution(null, "La séance choisie n’est plus dans le journal courant.")
        if (source.finished == null || source.finished!! > world.now) return AssistantIntentResolution(null,
            "Termine la séance en cours avant de préparer la suivante à partir de son réalisé.")
        val requested = DurationWords.minutes(original)
        if (requested != null && !NextSportSessionStart.validMinutes(requested)) return AssistantIntentResolution(null,
            "Ce budget ne permet pas de préparer cette séance suivante. Choisis un autre temps disponible avant de vérifier la proposition.")
        val required = selected?.reading?.takeIf { it.startsWith("exercise:") }?.removePrefix("exercise:")
        if (required != null && (world.pack.exercises.none { it.id == required } ||
                source.plan.steps.none { it.exercise == required } && source.actual.none { it.exercise == required }))
            return AssistantIntentResolution(null, "Le mouvement choisi ne figure plus dans cette séance. Relis son bilan avant de préparer la suite.")
        val focus = SessionOnDemandConversation.turn(world.pack, world.input, world.now,
            OnDemandConversationState(startedAt = world.now), original, tests = world.tests).first.focus
        return AssistantIntentResolution(AssistantExecutableIntent.NextSession(source.id, binding(source), requested,
            focus = focus, requiredExercise = required),
            "La suite sera calculée à partir du réalisé actuel de cette séance et de tes contraintes. " +
                if (requested == null) "Choisis ton temps disponible avant de vérifier la proposition."
                else "Vérifie le contenu et sa durée estimée avant de commencer.",
            listOf("La séance et ses corrections seront relues avant le calcul et avant tout départ.",
                "Une demande de suite n’enregistre aucun résultat ni hausse de charge automatique."), "Préparer la séance suivante")
    }

    fun prepare(world: AssistantWorld, intent: AssistantExecutableIntent.NextSession, minutes: Int?): Prepared {
        val source = world.input.sessions.singleOrNull { it.id == intent.sourceSessionId }
        if (source == null || binding(source) != intent.sourceBinding) return Prepared(unavailable =
            "La séance source a changé. Demande une nouvelle proposition à partir du bilan actuel.")
        if (minutes == null) return Prepared(source)
        if (!NextSportSessionStart.validMinutes(minutes)) return Prepared(unavailable = "Choisis un autre temps disponible pour cette préparation.")
        val scene = NextSportSessionBinding.of(world.pack, world.input, world.now, source, minutes,
            world.tests, world.zone, focus = intent.focus, requiredExercise = intent.requiredExercise)
        return Prepared(source, scene)
    }
}

internal fun AppModel.startAssistantNextSession(source: Session, minutes: Int, shown: Plan,
    renderedHeads: Set<String>, isCurrent: () -> Boolean, onError: (String) -> Unit, onSaved: () -> Unit,
    focus: SessionFocus? = null, requiredExercise: String? = null) = run(onError) {
    require(isCurrent()) { "Cette demande n’appartient plus au fil ouvert." }
    val current = Snapshot(repo.current(), true)
    val clock = activeSession.runtime.clock.now()
    val world = assistantWorld(current, pack, clock.wall)
    val request = NextSportSessionStart.Request(source, minutes, shown, renderedHeads,
        focus = focus, requiredExercise = requiredExercise)
    val approved = requireNotNull(NextSportSessionStart.approve(pack, world.input, current.tests,
        current.sessions.singleOrNull { it.id == source.id }, actionVisibleHeads(current.entries).toSet(),
        shown, request, clock.wall)) { "La séance source ou la proposition a changé. Vérifie à nouveau la suite." }
    require(isCurrent()) { "Cette demande n’appartient plus au fil ouvert." }
    val session = SessionReducer.start(java.util.UUID.randomUUID().toString(), approved, clock.wall, clock)
    repo.start(session, Decision(java.util.UUID.randomUUID().toString(), clock.wall, approved.id,
        approved.reasons + "Séance suivante issue du réalisé canonique, vérifiée dans l’Assistant puis commencée après confirmation.",
        applied = true), current.entries.map { it.id }.toSet())
    if (!activeSession.startFromVisibleUi(session.id)) message.value = "Séance enregistrée ; service de fond indisponible."
    if (isCurrent()) onSaved()
}
