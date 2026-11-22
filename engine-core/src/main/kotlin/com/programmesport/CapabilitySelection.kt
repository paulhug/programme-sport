package com.programmesport

import kotlinx.serialization.json.*

/** Only adapts existing binding rules; it neither writes nor invents a second sports planner. */
object CapabilitySelection {
    fun goalChangeMatches(text:String, request:CapabilityRequest, zone:java.time.ZoneId):Boolean = when(request) {
        is CapabilityRequest.CompleteGoal -> text == "Termine l’objectif ${request.id}"
        is CapabilityRequest.ExtendGoalDeadline -> text == "Prolonge l’objectif ${request.id} au ${java.time.Instant.ofEpochMilli(request.deadline).atZone(zone).toLocalDate()}" &&
            request.deadline == java.time.Instant.ofEpochMilli(request.deadline).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        else -> false
    }
    private val openingKinds = mapOf("exercice" to "exercise", "séance" to "session", "activité" to "activity", "itinéraire" to "route", "test" to "test", "fil" to "timeline", "douleur" to "pain-form")
    fun exactOpening(text:String, request:CapabilityRequest.Navigate):Boolean = text == "Ouvre ${openingKinds.entries.firstOrNull { it.value == request.kind }?.key} ${request.id}" ||
        request.id == null && when(request.kind) { "planning" -> text == "Ouvre le planning"; "assistant-settings" -> text == "Ouvre les réglages Assistant"; else -> false }

    fun cancellationMatches(text:String,id:String,activities:List<Activity> = emptyList()):Boolean {
        val flat=AssistantSignals.flatten(text)
        return (flat=="annule l activite ${AssistantSignals.flatten(id)}" && text.substringAfterLast(' ').trim()==id) ||
            (flat=="annule l activite prevue" && activities.filter {it.state==ActivityState.PLANNED}.singleOrNull()?.id==id)
    }
    fun deterministic(text:String,world:AssistantWorld,previous:List<AssistantTurn>):CapabilityResult? {
        if (AssistantRequestModes.kind(text) != AssistantRequestModes.Kind.INSTRUCTION) return null
        val weekly = when {
            text in setOf("Fais la revue de ma semaine", "Revue de semaine") -> CapabilityRequest.WeekReview
            text in setOf("Prépare ma semaine proposée", "Adopte ma semaine proposée") -> CapabilityRequest.AdoptWeek
            text=="Retire mes disponibilités déclarées" -> CapabilityRequest.ReplaceWeeklyBudget(null)
            text.startsWith("Prépare mes disponibilités : ") -> runCatching { CapabilityRequest.ReplaceWeeklyBudget(WeekActions.parseBudget(text.substringAfter(" : "))) }.getOrNull()
            else -> null
        }
        if(weekly!=null) return CapabilityCatalog.execute(weekly,CapabilityContext(world,CapabilityCaller.COPILOT,text,previous))
        val completion = world.goals.singleOrNull { text == "Termine l’objectif ${it.id}" }?.let { CapabilityRequest.CompleteGoal(it.id) }
        val extension = world.goals.singleOrNull { text.startsWith("Prolonge l’objectif ${it.id} au ") }?.let { goal ->
            runCatching { CapabilityRequest.ExtendGoalDeadline(goal.id,java.time.LocalDate.parse(text.substringAfterLast(" au ")).atStartOfDay(world.zone).toInstant().toEpochMilli()) }.getOrNull()
        }
        (completion ?: extension)?.let { return CapabilityCatalog.execute(it,CapabilityContext(world,CapabilityCaller.COPILOT,text,previous)) }
        val openingRequest = openingKinds.entries.firstOrNull { text.startsWith("Ouvre ${it.key} ") }?.let {
            CapabilityRequest.Navigate(it.value,text.removePrefix("Ouvre ${it.key} "))
        } ?: when(text) { "Ouvre le planning" -> CapabilityRequest.Navigate("planning"); "Ouvre les réglages Assistant" -> CapabilityRequest.Navigate("assistant-settings"); else -> null }
        if(openingRequest != null) return CapabilityCatalog.execute(openingRequest,CapabilityContext(world,CapabilityCaller.COPILOT,text,previous))
        val cancelling = Regex("\\b(?:annule|annuler)\\b").containsMatchIn(AssistantSignals.flatten(text)) &&
            Regex("\\b(?:seance|activite|cours|entrainement)\\b").containsMatchIn(AssistantSignals.flatten(text))
        if (cancelling) {
            val source=AssistantPlannedActivities.select(text,world)
                ?: return CapabilityResult("cancel_planned_activity",error=CapabilityError.AMBIGUOUS,
                    message="Choisis une seule activité prévue, son jour et son contexte exacts. Rien n’est annulé.")
            if (source.course != null && Regex("\\bcours\\b").containsMatchIn(AssistantSignals.flatten(text)))
                return CapabilityResult("cancel_planned_activity",error=CapabilityError.UNAVAILABLE,
                    message="Le cours doit être modifié dans son engagement du planning ; aucune activité associée n’est annulée.")
            return CapabilityCatalog.execute(CapabilityRequest.CancelPlannedActivity(source.id),
                CapabilityContext(world,CapabilityCaller.COPILOT,"Annule l’activité ${source.id}",previous))
        }
        val cancellations=world.activities.filter {cancellationMatches(text,it.id,world.activities)}
        if(cancellations.size==1)return CapabilityCatalog.execute(CapabilityRequest.CancelPlannedActivity(cancellations.single().id),CapabilityContext(world,CapabilityCaller.COPILOT,text,previous))
        val flat=AssistantSignals.flatten(text)
        if(flat=="annule l activite prevue") return CapabilityResult("cancel_planned_activity",error=CapabilityError.AMBIGUOUS,message="Précise une seule activité planifiée à annuler. Rien n'est modifié.")
        val opening=Regex("\\b(?:ouvre|ouvrir|affiche|afficher|accede|va)\\b").containsMatchIn(flat)
        val pausing=Regex("\\b(?:pause|suspens|suspends|suspendre|suspendez|stoppe|stopper|arrete|arreter)\\b").containsMatchIn(flat)
        if(!opening && !pausing)return null
        val context=CapabilityContext(world,CapabilityCaller.COPILOT,text,previous)
        val goalNamed=Regex("\\bobjectifs?\\b").containsMatchIn(flat)
        val programNamed=Regex("\\bprogrammes?\\b").containsMatchIn(flat)
        val candidates=if(pausing)world.goals.map {CapabilityRequest.PauseGoal(it.id)} else
            (if(!programNamed)world.goals.map {CapabilityRequest.Navigate("goal",it.id)} else emptyList())+
                (if(!goalNamed)world.programs.map {CapabilityRequest.Navigate("program",it.id)} else emptyList())
        val bound=candidates.map {CapabilityCatalog.execute(it,context)}.filter {it.succeeded}
        if(bound.size==1)return bound.single()
        if(bound.size>1)return CapabilityResult("selection",error=CapabilityError.AMBIGUOUS,message="Précise un seul objectif ou programme. Rien n'est modifié.")
        if(opening) {
            val kinds=mapOf("programmes" to "programs","objectifs" to "goal-projects","progres" to "progress","corps" to "body","profil" to "profile","tests" to "tests","carte" to "routes","coach" to "coach")
            val matches=kinds.filterKeys {Regex("\\b$it\\b").containsMatchIn(flat)}.values
            if(matches.size==1)return CapabilityCatalog.execute(CapabilityRequest.Navigate(matches.single()),context)
        }
        return null
    }
}

/** For Claude's orb/cards: current engine recommendation and executable, closed alternatives.
 * Opening a decision is available here; starting/resuming a session is deliberately not claimed. */
data class CopilotRecommendation(val text:String,val facts:List<String>,val current:CapabilityRequest?,val alternatives:List<CapabilityRequest>,val observedAt:Long)
object CopilotRecommendations {
    fun current(world:AssistantWorld):CopilotRecommendation {
        val permitted=AssistantModelPrivacy.world(world)
        val plan=AssistantTurnPlanner.plan("Que me conseilles-tu aujourd’hui ?",permitted)
        val decision=CapabilityRequest.Navigate("coach")
        val candidates=listOf(decision,CapabilityRequest.Goals,CapabilityRequest.Programs)
        val available=candidates.filter {CapabilityCatalog.execute(it,CapabilityContext(world,CapabilityCaller.INTERFACE,"")).succeeded}
        return CopilotRecommendation(plan.fallback,plan.facts,available.firstOrNull(),available.drop(1),world.now)
    }
}
