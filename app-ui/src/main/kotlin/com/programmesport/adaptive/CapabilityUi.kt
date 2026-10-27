package com.programmesport.adaptive

import com.programmesport.*

/** Same executor as the Copilot; fresh snapshot at invocation, no cached permits or database writes. */
internal object CapabilityUi {
    fun invoke(request:CapabilityRequest,state:Snapshot,pack:Pack,now:Long=System.currentTimeMillis()):CapabilityResult =
        CapabilityCatalog.execute(request,CapabilityContext(assistantWorld(state,pack,now),CapabilityCaller.INTERFACE,""))

    fun open(kind:String,id:String?,state:Snapshot,pack:Pack,navigate:(AssistantNavigation)->Unit):CapabilityResult {
        val result=invoke(CapabilityRequest.Navigate(kind,id),state,pack)
        (result.value as? CapabilityValue.Destination)?.let {navigate(it.navigation)}
        return result
    }
    /** Called only by the existing explicit user validation gesture; never a model tool. */
    suspend fun confirmPause(repo:Repository,pack:Pack,goal:Goal) {
        val fresh=Snapshot(repo.current(),true)
        require(fresh.goals.singleOrNull {it.id==goal.id}==goal) {"L’objectif a changé ; relisez sa version actuelle."}
        val result=invoke(CapabilityRequest.PauseGoal(goal.id),fresh,pack)
        val draft=result.value as? CapabilityValue.Draft ?: error(result.message)
        // Existing atomic confirmation checks the bound expected Goal again inside its transaction.
        val bound=repo.prepareAction(draft)
        val gateway=AssistantGateway()
        repo.confirmAction(bound,gateway,gateway.approveReviewed(bound.request,false))
    }
    fun recommendation(state:Snapshot,pack:Pack,now:Long=System.currentTimeMillis()):CopilotRecommendation =
        CopilotRecommendations.current(assistantWorld(state,pack,now))
}
