package com.programmesport.adaptive

import com.programmesport.*

internal object AssistantShortSession {
    private fun binding(plan: Plan) = AssistantGateway.digest(Codec.json.encodeToString(Plan.serializer(), plan).toByteArray())

    fun resolve(text: String, world: AssistantWorld, selected: AssistantContextSelection?): AssistantIntentResolution? {
        val clean = AssistantSignals.flatten(text)
        if (!Regex("\\b(?:raccourcis|raccourcir|ecourte|ecourter|reduis|reduire)\\b").containsMatchIn(clean) ||
            !Regex("\\b(?:seance|entrainement)\\b").containsMatchIn(clean)) return null
        if (AssistantSessionScope.next(text)) return AssistantNextSession.resolve(text,world,selected)
            ?: AssistantIntentResolution(null,"Choisis la proposition de prochaine séance à relire. La séance actuellement ouverte reste inchangée.")
        if (world.input.live || world.input.sessions.any { it.finished == null }) return AssistantLiveBudget.resolve(text, world, selected)
            ?: AssistantIntentResolution(null, "Choisis la séance ouverte et précise un temps total depuis le début, ou le temps qu’il te reste, pour vérifier une réduction de la suite.")
        val durations = Regex("\\b\\d+\\s*(?:h(?:eures?)?|min(?:utes?)?)\\b").findAll(clean).count()
        val minutes = DurationWords.minutes(text)?.takeIf { it in 1..1440 && durations <= 1 }
            ?: return AssistantIntentResolution(null, "Indique un seul budget disponible, par exemple « Raccourcis ma séance à 20 minutes ». Rien n’est modifié.")
        val sourceSession = selected?.takeIf { it.kind == "session" }?.id
        val source = if (sourceSession != null) world.input.sessions.singleOrNull { it.id == sourceSession }?.plan
            else Coach.build(world.pack, world.input, world.tests, world.now).sessions.firstOrNull()?.plan
        if (source == null) return AssistantIntentResolution(null,
            "Je n’ai pas de séance compatible à raccourcir. Demande une séance avec ta discipline et ton temps disponible.")
        val proposed = PlanBudgetAdaptation.prepare(world.pack, world.input, source, minutes, world.now)
        val intent = proposed.plan?.let { AssistantExecutableIntent.ShortSession(source.id, binding(source), minutes, sourceSession) }
        return AssistantIntentResolution(intent, proposed.unavailableFr ?: if (sourceSession == null)
            "Voici une version de la séance proposée qui tient dans ton budget. Vérifie-la avant de commencer."
            else "Voici une nouvelle version courte de cette séance, à commencer après vérification. La séance passée reste conservée.",
            proposed.reasonsFr + listOfNotNull(proposed.plan?.let { SessionDigest.describe(it, world.pack) }),
            "Vérifier la version courte".takeIf { intent != null })
    }

    fun prepare(world: AssistantWorld, intent: AssistantExecutableIntent.ShortSession): PlanBudgetProposal {
        val source = if (intent.sourceSessionId != null)
            world.input.sessions.singleOrNull { it.id == intent.sourceSessionId }?.plan
        else Coach.build(world.pack, world.input, world.tests, world.now).sessions.firstOrNull()?.plan
        if (source == null || source.id != intent.planId || binding(source) != intent.planBinding)
            return PlanBudgetProposal(unavailableFr = "La proposition a changé. Demande une nouvelle version courte.")
        return PlanBudgetAdaptation.prepare(world.pack, world.input, source, intent.minutes, world.now)
    }
}

/** Preview, reread, exact domain replay, then the existing atomic start with current revisions. */
internal fun AppModel.startAssistantShortSession(
    intent: AssistantExecutableIntent.ShortSession,
    shown: Plan,
    renderedHeads: Set<String>,
    onError: (String) -> Unit,
    onSaved: () -> Unit,
    isCurrent: () -> Boolean = { true },
) = run(onError) {
    require(isCurrent()) { "Cette demande n’appartient plus au fil ouvert." }
    val current = Snapshot(repo.current(), true)
    require(actionVisibleHeads(current.entries).toSet() == renderedHeads) {
        "Le journal a changé. Relis la version courte avant de commencer."
    }
    val clock = activeSession.runtime.clock.now()
    val prepared = AssistantShortSession.prepare(assistantWorld(current, pack, clock.wall), intent)
    val approved = requireNotNull(prepared.plan) { prepared.unavailableFr ?: "Cette séance n’est plus disponible." }
    require(approved.id == shown.id && approved.steps == shown.steps && approved.calibration == shown.calibration) {
        "La prescription a changé. Relis la version courte avant de commencer."
    }
    val session = SessionReducer.start(java.util.UUID.randomUUID().toString(), approved, clock.wall, clock)
    require(isCurrent()) { "Cette demande n’appartient plus au fil ouvert." }
    repo.start(session, Decision(java.util.UUID.randomUUID().toString(), clock.wall, approved.id,
        approved.reasons + "Version courte demandée dans l’Assistant, vérifiée puis commencée après confirmation.",
        applied = true), current.entries.map { it.id }.toSet())
    if (!activeSession.startFromVisibleUi(session.id)) message.value = "Séance enregistrée ; service de fond indisponible."
    if (isCurrent()) onSaved()
}
