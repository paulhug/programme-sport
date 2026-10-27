package com.programmesport

import kotlinx.serialization.json.*

/** Only adapts existing binding rules; it neither writes nor invents a second sports planner. */
object CapabilitySelection {
    fun cancellationMatches(text:String,id:String,activities:List<Activity> = emptyList()):Boolean {
        val flat=AssistantSignals.flatten(text)
        return (flat=="annule l activite ${AssistantSignals.flatten(id)}" && text.substringAfterLast(' ').trim()==id) ||
            (flat=="annule l activite prevue" && activities.filter {it.state==ActivityState.PLANNED}.singleOrNull()?.id==id)
    }
    fun deterministic(text:String,world:AssistantWorld,previous:List<AssistantTurn>):CapabilityResult? {
        val cancellations=world.activities.filter {cancellationMatches(text,it.id,world.activities)}
        if(cancellations.size==1)return CapabilityCatalog.execute(CapabilityRequest.CancelPlannedActivity(cancellations.single().id),CapabilityContext(world,CapabilityCaller.COPILOT,text,previous))
        val flat=AssistantSignals.flatten(text)
        if(flat=="annule l activite prevue") return CapabilityResult("cancel_planned_activity",error=CapabilityError.AMBIGUOUS,message="Précisez une seule activité planifiée à annuler. Rien n’est modifié.")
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
        if(bound.size>1)return CapabilityResult("selection",error=CapabilityError.AMBIGUOUS,message="Précisez un seul objectif ou programme. Rien n’est modifié.")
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
