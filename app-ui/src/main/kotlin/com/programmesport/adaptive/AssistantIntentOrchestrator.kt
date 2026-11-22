package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.encodeToString

/** Shared by chat, contextual entries and proactive cards. The model never supplies a mutator. */
internal sealed interface AssistantExecutableIntent {
    data class Sequence(val steps: List<AssistantActionSequences.Step>) : AssistantExecutableIntent
    data class Capability(val request: CapabilityRequest, val readScope: String? = null) : AssistantExecutableIntent
    data class Destination(val navigation: AssistantNavigation) : AssistantExecutableIntent
    data class Itinerary(val request: AssistantItineraryRequest) : AssistantExecutableIntent
    data class Outdoor(val distanceM: Double?, val place: String, val travel: TravelMode,
        val durationSeconds: Int? = null, val preferences: AssistantRoutePreferences = AssistantRoutePreferences()) : AssistantExecutableIntent {
        fun route(origin: GeoPoint): RouteRequest = preferences.apply(RouteRequest(origin = origin,
            distanceM = distanceM, durationSeconds = durationSeconds, travel = travel)).also { RouteMath.target(it) }
    }
    data class LiveBudget(val sessionId: String, val sessionBinding: String, val minutes: Int, val basis: LiveBudgetBasis) : AssistantExecutableIntent
    data class LiveAdaptation(val sessionId: String, val signal: LiveAdaptationSignal,
        val sessionBinding: String) : AssistantExecutableIntent
    data class LiveReplacement(val sessionId: String, val targetStepId: String, val exerciseId: String, val sourceBinding: String) : AssistantExecutableIntent
    data class ShortSession(val planId: String, val planBinding: String, val minutes: Int,
        val sourceSessionId: String? = null) : AssistantExecutableIntent
    data class GoalTarget(val expected: Goal, val target: Double) : AssistantExecutableIntent
    data class ProgramChange(val expected: GoalProgram, val after: GoalProgram) : AssistantExecutableIntent {
        val capability: String get() = if (expected.status == after.status) "edit_program_metadata"
            else if (after.status == GoalProgramStatus.PAUSED) "pause_program" else "resume_program"
    }
    data class CompositeTarget(val expected: Goal,
        val selection: com.programmesport.programme.CompositeTargetRevision.Selection,
        val target: Double) : AssistantExecutableIntent
    data class ActivityMove(val expected: Activity, val at: Long, val zone: String) : AssistantExecutableIntent
    data class NextSession(val sourceSessionId: String, val sourceBinding: String,
        val requestedMinutes: Int? = null, val focus: SessionFocus? = null,
        val requiredExercise: String? = null) : AssistantExecutableIntent
    data class RestToday(val civilDay: String, val zone: String) : AssistantExecutableIntent
}

internal data class AssistantIntentResolution(
    val intent: AssistantExecutableIntent?,
    val explanation: String,
    val facts: List<String> = emptyList(),
    val label: String? = null,
    val followUps: List<AssistantAction> = emptyList(),
) {
    fun actionBinding(): String? = intent?.let {
        val source = when (it) {
            is AssistantExecutableIntent.CompositeTarget -> Codec.json.encodeToString(it.expected) + "\n${it.selection}\n${it.target}"
            is AssistantExecutableIntent.ProgramChange -> Codec.json.encodeToString(it.expected) + "\n" + Codec.json.encodeToString(it.after)
            else -> it.toString()
        }
        "v11-intent:" + AssistantGateway.digest(source.toByteArray())
    }
    fun plan(original: String): AssistantTurnPlan = AssistantTurnPlan(
        AssistantTopic.ANALYSIS, AssistantProposal(original, emptyList(), emptyList()), facts,
        (if (intent == null || label == null) emptyList() else listOf(AssistantAction(AssistantActions.REVIEW, label, actionBinding()))) + followUps, explanation)
}

/** Local understanding produces a closed intent; the existing domain executor owns all effects. */
internal object AssistantIntentOrchestrator {
    private fun flat(value: String) = AssistantSignals.flatten(value)
    private fun word(value: String, alternatives: String) = Regex("\\b(?:$alternatives)\\b").containsMatchIn(value)
    private val datePattern = Regex("\\b(\\d{4}-\\d{2}-\\d{2}|\\d{1,2}/\\d{1,2}/\\d{4})\\b")

    fun creation(text: String, world: AssistantWorld, selected: AssistantContextSelection?): AssistantIntentResolution? {
        if (AssistantProgramRequests.candidate(text, selected)) return null
        val request = AssistantAmbitionCreation.read(text, world, selected) ?: return null
        val plan = AssistantAmbitionCreation.plan(request)
        val intent = when {
            !request.allowed || request.existing.size > 1 -> null
            request.existing.size == 1 -> AssistantExecutableIntent.Destination(AssistantNavigation("goal", request.existing.single().id))
            else -> AssistantExecutableIntent.Destination(AssistantNavigation("ambition", request.rawPhrase))
        }
        return AssistantIntentResolution(intent, plan.fallback, plan.facts,
            if (intent == null) null else if (request.existing.isEmpty()) "Préparer cette ambition" else "Ouvrir ce programme",
            if (intent == null) plan.actions else emptyList())
    }

    fun resolve(text: String, world: AssistantWorld, selected: AssistantContextSelection? = null,
        includeSequence: Boolean = true): AssistantIntentResolution? {
        val clean = flat(text)
        AssistantManualHandoffs.resolve(text, selected)?.let { return it }
        if (AssistantHealthRequests.safetyQuestion(text)) return null
        creation(text, world, selected)?.let { return it }
        if (includeSequence) AssistantActionSequences.resolve(text, world, selected)?.let { return it }
        if (AssistantRequestModes.kind(text) != AssistantRequestModes.Kind.INSTRUCTION) return null
        AssistantProgramRequests.resolve(text, world, selected)?.let { return it }
        AssistantOutdoorRequests.resolve(text)?.let { return it }
        AssistantLiveBudget.resolve(text, world, selected)?.let { return it }
        val opening = word(clean, "ouvre|ouvrir|affiche|afficher|montre|accede")
        val preparing = word(clean, "prepare|preparer|adopte|adopter|planifie|planifier|organise")
        if (opening && selected?.id != null && selected.kind in setOf("session", "activity", "route", "test")) {
            val namedKind = when (selected.kind) {
                "session" -> word(clean, "seance")
                "activity" -> word(clean, "activite|sortie")
                "route" -> word(clean, "parcours|itineraire|trajet")
                else -> word(clean, "test|repere")
            }
            if (namedKind) return capability(CapabilityRequest.Navigate(selected.kind, selected.id), world, text, "Ouvrir cet élément")
        }
        if (word(clean,"retire|retirer|enleve|enlever") && word(clean,"exercice|mouvement|etape")) {
            val scoped=AssistantSessionScope.live(text,world,selected)
            val session=scoped.session ?: return AssistantIntentResolution(null,requireNotNull(scoped.unavailable))
            return AssistantIntentResolution(AssistantExecutableIntent.Destination(AssistantNavigation("session",session.id)),
                "Ouvre les outils de cette séance, choisis l’étape exacte à retirer et vérifie la modification. Cette demande ne retire aucune étape et conserve tout le réalisé.",
                label="Ouvrir les outils de la séance")
        }
        AssistantLiveReplacement.resolve(text, world, selected)?.let { return it }
        AssistantNextSession.resolve(text, world, selected)?.let { return it }
        AssistantShortSession.resolve(text, world, selected)?.let { return it }
        AssistantDurableRequests.resolve(text, world, selected)?.let { return it }
        val live = world.input.sessions.singleOrNull { it.finished == null }
        val liveContext = selected?.kind == "session" && selected.id == live?.id ||
            word(clean, "seance|serie|exercice") || clean.trimEnd('.', '!', '?', ' ') in
                setOf("c est trop dur", "trop dur", "je suis fatigue", "je suis fatiguee")
        val hard = clean.contains("trop dur")
        val tired = word(clean, "fatigue|fatiguee|allege|alleger")
        if (live != null && liveContext && (hard || tired) &&
            !word(clean, "demain|semaine|programme|ambition|objectif")) {
            val signal = if (hard) LiveAdaptationSignal.TOO_HARD else LiveAdaptationSignal.FATIGUE
            val proposal = com.programmesport.LiveAdaptation.propose(world.pack, world.input, live, signal, world.now)
            return AssistantIntentResolution(
                if (proposal.edit == null) null else AssistantExecutableIntent.LiveAdaptation(live.id, signal,
                    AssistantGateway.digest(Codec.json.encodeToString(Session.serializer(), live).toByteArray())),
                proposal.unavailableFr ?: "Je peux alléger la suite de ta séance. Vérifie la proposition avant de l’appliquer.",
                proposal.factsFr, if (proposal.edit == null) null else "Vérifier la suite allégée")
        }
        val week = word(clean, "semaine")
        val currentWeek = requireNotNull(AssistantScreenQuestions.week(Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate(), world.zone).selection)
        val currentPeriod = selected?.kind == "period" && selected.from == currentWeek.from && selected.until == currentWeek.until
        if ((selected == null || currentPeriod) && week && (opening || word(clean, "bilan|revue|resume|resumer")) && !preparing &&
            !word(clean, "derniere|passee|precedente") && datePattern.find(text) == null)
            return capability(CapabilityRequest.WeekReview, world, text, "Lire le bilan de ma semaine", selected)
        if (selected == null && week && preparing && !word(clean, "derniere|passee|precedente") && datePattern.find(text) == null)
            return capability(CapabilityRequest.AdoptWeek, world, text, "Vérifier les séances proposées")

        if (word(clean, "repos") && word(clean, "aujourd hui") &&
            word(clean, "mets|mettre|prevois|prevoir|veux|prends|prendre|prepare"))
            return AssistantDurableRequests.rest(world)

        if (opening && word(clean, "sante|mesures"))
            return AssistantIntentResolution(AssistantExecutableIntent.Destination(AssistantNavigation("health")),
                "Tu peux retrouver les mesures et leurs sources dans Santé.", label = "Ouvrir Santé")

        val goalCommand = opening || word(clean, "pause|suspends|suspendre|termine|terminer|prolonge|prolonger|decale|decaler|reporte|reporter")
        val goalNamed = word(clean, "ambition|objectif|programme") || selected?.kind == "goal"
        if (!goalCommand || !goalNamed || word(clean, "seance|activite")) return null
        val goal = AssistantDurableRequests.goal(text, world, selected) ?: return AssistantIntentResolution(null,
            "Choisis l’ambition exacte avec « + Contexte ». Si des noms sont identiques ou proches, reprends « cet objectif » depuis sa fiche ; aucun autre objet n’est choisi.")
        val request = when {
            word(clean, "pause|suspends|suspendre") -> CapabilityRequest.PauseGoal(goal.id)
            word(clean, "termine|terminer") -> CapabilityRequest.CompleteGoal(goal.id)
            word(clean, "prolonge|prolonger|decale|decaler|reporte|reporter") -> {
                val date = declaredDate(text, world) ?: return AssistantIntentResolution(null,
                    "Indique la nouvelle échéance avec une date complète. Rien n’est modifié.")
                CapabilityRequest.ExtendGoalDeadline(goal.id, date.atStartOfDay(world.zone).toInstant().toEpochMilli())
            }
            opening -> CapabilityRequest.Navigate("goal", goal.id)
            else -> return null
        }
        return capability(request, world, text, if (opening) "Voir ce programme" else "Vérifier la modification")
    }

    private fun declaredDate(text: String, world: AssistantWorld): LocalDate? {
        val token = datePattern.findAll(text).toList().singleOrNull()?.value
        if (token != null) return runCatching {
            if ('/' in token) LocalDate.parse(token, DateTimeFormatter.ofPattern("d/M/uuuu", Locale.FRENCH)
                .withResolverStyle(java.time.format.ResolverStyle.STRICT)) else LocalDate.parse(token)
        }.getOrNull()
        val clean = flat(text)
        return if (word(clean, "demain")) Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate().plusDays(1) else null
    }

    private fun capability(request: CapabilityRequest, world: AssistantWorld, text: String, label: String,
        selected: AssistantContextSelection? = null): AssistantIntentResolution {
        val result = CapabilityCatalog.execute(request, CapabilityContext(world, CapabilityCaller.INTERFACE, text))
        val readScope = if (request == CapabilityRequest.WeekReview) {
            val period = requireNotNull(AssistantScreenQuestions.week(Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate(), world.zone).selection)
            "${world.zone.id}:${period.from}:${period.until}"
        } else null
        val intent = if (result.succeeded)
            AssistantExecutableIntent.Capability(request, readScope) else null
        // The selected period is exactly the reviewed week (the review's own Copilot handoff; on
        // Sunday evening it is also the current calendar week): the answer is that review, so it
        // keeps the review's own follow-ups, « Préparer la semaine proposée » first. Any other
        // scope keeps the single reading action.
        val review = (result.value as? CapabilityValue.WeekReview)?.report?.facts
        val reviewedWeek = intent != null && review != null && selected?.kind == "period" &&
            selected.from == review.periodFrom && selected.until == review.periodUntil - 1
        return AssistantIntentResolution(intent, result.message,
            result.plan(text).facts, label.takeIf { intent != null },
            if (reviewedWeek) result.actions else emptyList())
    }
}
