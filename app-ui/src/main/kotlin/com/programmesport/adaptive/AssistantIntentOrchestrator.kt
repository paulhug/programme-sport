package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Shared by chat, contextual entries and proactive cards. The model never supplies a mutator. */
internal sealed interface AssistantExecutableIntent {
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
    data class LiveReplacement(val sessionId: String, val targetStepId: String, val exerciseId: String) : AssistantExecutableIntent
    data class ShortSession(val planId: String, val planBinding: String, val minutes: Int,
        val sourceSessionId: String? = null) : AssistantExecutableIntent
    data class GoalTarget(val expected: Goal, val target: Double) : AssistantExecutableIntent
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
    fun actionBinding(): String? = intent?.let { "v11-intent:" + AssistantGateway.digest(it.toString().toByteArray()) }
    fun plan(original: String): AssistantTurnPlan = AssistantTurnPlan(
        AssistantTopic.ANALYSIS, AssistantProposal(original, emptyList(), emptyList()), facts,
        (if (intent == null || label == null) emptyList() else listOf(AssistantAction(AssistantActions.REVIEW, label, actionBinding()))) + followUps, explanation)
}

/** Local understanding produces a closed intent; the existing domain executor owns all effects. */
internal object AssistantIntentOrchestrator {
    private fun flat(value: String) = AssistantSignals.flatten(value)
    private fun word(value: String, alternatives: String) = Regex("\\b(?:$alternatives)\\b").containsMatchIn(value)
    private val datePattern = Regex("\\b(\\d{4}-\\d{2}-\\d{2}|\\d{1,2}/\\d{1,2}/\\d{4})\\b")

    fun resolve(text: String, world: AssistantWorld, selected: AssistantContextSelection? = null): AssistantIntentResolution? {
        val clean = flat(text)
        if (AssistantHealthRequests.safetyQuestion(text)) return null
        AssistantOutdoorRequests.resolve(text)?.let { return it }
        AssistantLiveBudget.resolve(text, world, selected)?.let { return it }
        // Safety and negated commands keep their normal conversational/triage pipeline.
        if (AssistantHealthRequests.safetyQuestion(text) || word(clean, "pas|jamais") ||
            Regex("\\b(?:ne|n)\\b.*\\b(?:pas|plus|jamais)\\b|\\b(?:sans|evite)\\b.*\\b(?:modifier|enregistrer|deplacer|sauvegarder)\\b").containsMatchIn(clean)) return null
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
        AssistantLiveReplacement.resolve(text, world)?.let { return it }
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
            return capability(CapabilityRequest.WeekReview, world, text, "Lire le bilan de ma semaine")
        if (selected == null && week && preparing && !word(clean, "derniere|passee|precedente") && datePattern.find(text) == null)
            return capability(CapabilityRequest.AdoptWeek, world, text, "Vérifier les séances proposées")

        if (word(clean, "repos") && word(clean, "aujourd hui") &&
            word(clean, "mets|mettre|prevois|prevoir|veux|prends|prendre|prepare"))
            return AssistantDurableRequests.rest(world)

        if (word(clean, "sauvegarde|sauvegarder|export|exporter|exporte") &&
            (opening || preparing || word(clean, "lance|lancer|fais|faire|aide|exporte|exporter|sauvegarder") ||
                clean.startsWith("sauvegarde ")) &&
            !word(clean, "restaure|restaurer|supprime|supprimer|efface|effacer"))
            return AssistantIntentResolution(AssistantExecutableIntent.Destination(AssistantNavigation("backup")),
                "Ouvre l’export chiffré, choisis ton mot de passe puis le fichier de destination. La sauvegarde sera confirmée après l’écriture du fichier.",
                listOf("Aucun fichier de sauvegarde n’a encore été écrit."), "Ouvrir l’export chiffré")
        if (opening && word(clean, "sante|mesures"))
            return AssistantIntentResolution(AssistantExecutableIntent.Destination(AssistantNavigation("health")),
                "Tu peux retrouver les mesures et leurs sources dans Santé.", label = "Ouvrir Santé")

        val goalCommand = opening || word(clean, "pause|suspends|suspendre|termine|terminer|prolonge|prolonger|decale|decaler|reporte|reporter")
        val goalNamed = word(clean, "ambition|objectif|programme") || selected?.kind == "goal"
        if (!goalCommand || !goalNamed || word(clean, "seance|activite")) return null
        val namedText = clean.replace(Regex("[^a-z0-9]+"), " ").trim()
        val named = world.goals.filter { goal ->
            val name = flat(goal.name).replace(Regex("[^a-z0-9]+"), " ").trim()
            name.length >= 3 && (" $namedText ").contains(" $name ")
        }
        val attached = selected?.takeIf { it.kind == "goal" }?.id?.let { id -> world.goals.singleOrNull { it.id == id } }
        val candidates = (named + listOfNotNull(attached)).distinctBy { it.id }
        if (candidates.size != 1) return AssistantIntentResolution(null,
            "Choisis l’ambition avec « + Contexte » ou donne son nom exact pour que je prépare la bonne modification. Rien n’est modifié.")
        val goal = candidates.single()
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

    private fun capability(request: CapabilityRequest, world: AssistantWorld, text: String, label: String): AssistantIntentResolution {
        val result = CapabilityCatalog.execute(request, CapabilityContext(world, CapabilityCaller.INTERFACE, text))
        val readScope = if (request == CapabilityRequest.WeekReview) {
            val period = requireNotNull(AssistantScreenQuestions.week(Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate(), world.zone).selection)
            "${world.zone.id}:${period.from}:${period.until}"
        } else null
        val intent = if (result.succeeded)
            AssistantExecutableIntent.Capability(request, readScope) else null
        return AssistantIntentResolution(intent, result.message,
            result.plan(text).facts, label.takeIf { intent != null })
    }
}
