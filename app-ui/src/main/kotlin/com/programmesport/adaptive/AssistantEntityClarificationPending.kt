package com.programmesport.adaptive

import com.programmesport.*

/** RAM only. The original refusal is canonical; these choices contain no authority to write. */
internal data class AssistantEntityClarificationPending(val source:AssistantTurn,
    val request:AssistantEntityClarification.Request,val options:List<AssistantEntityClarification.Option>,
    val heads:Map<String,String>,
    val continuation:AssistantEntityClarification.Continuation = AssistantEntityClarification.Continuation(source.userText,source.userText,heads)) {
    companion object {
        fun prepare(source:AssistantTurn,world:AssistantWorld,rows:List<Entry>,
            continuation:AssistantEntityClarification.Continuation?=null):AssistantEntityClarificationPending? {
            if(source.confirmed || source.actions.any {it.kind==AssistantActions.REVIEW} ||
                AssistantSelectedContext.missing(source.selectedContext,world)!=null)return null
            val heads=AssistantActionSequences.heads(rows)
            if(continuation!=null && continuation.heads!=heads)return null
            val requestText=continuation?.text ?: source.userText
            // A chosen identity is explicit in the resumed text; another attached object must
            // not reinterpret either that choice or the still unresolved clauses.
            val selected=if(continuation==null)source.selectedContext else null
            val candidates=AssistantRequestModes.clauses(requestText).mapNotNull {clause->
                if(clause.kind!=AssistantRequestModes.Kind.INSTRUCTION)return@mapNotNull null
                val kind=if(Regex("\\bprogramme\\b").containsMatchIn(AssistantRequestModes.commandText(clause.text)))
                    AssistantEntityClarification.Kind.PROGRAM else AssistantEntityClarification.Kind.GOAL
                val request=AssistantEntityClarification.request(requestText,clause.text,kind) ?: return@mapNotNull null
                val unknown=when(kind) {
                    AssistantEntityClarification.Kind.GOAL->AssistantDurableRequests.goal(clause.text,world,selected)==null
                    AssistantEntityClarification.Kind.PROGRAM->AssistantProgramRequests.program(AssistantProgramRequests.identityText(clause.text),world,selected)==null
                }
                if(!unknown)return@mapNotNull null // a domain/privacy refusal is not a source question
                val resolved=AssistantIntentOrchestrator.resolve(clause.text,world,selected,includeSequence=false)
                request.takeIf {resolved!=null && resolved.intent==null}
            }
            // Clarify one source at a time; resumed() preserves every other original clause.
            val request=candidates.firstOrNull() ?: return null
            val options=when(request.kind) {
                AssistantEntityClarification.Kind.GOAL->AssistantModelPrivacy.modelGoals(world.goals,world.settings.assistantHealthAccess)
                    .filter { !request.scalarTarget || it.metric!="free" && it.heldPath==null }
                    .map {AssistantEntityClarification.Option(request.kind,it.id,it.name)}
                AssistantEntityClarification.Kind.PROGRAM->AssistantModelPrivacy.modelPrograms(world.programs,world.goals,world.settings.assistantHealthAccess)
                    .map {AssistantEntityClarification.Option(request.kind,it.id,it.title)}
            }
            if(options.isEmpty())return null
            return AssistantEntityClarificationPending(source,request,options,heads,
                continuation ?: AssistantEntityClarification.Continuation(source.userText,source.userText,heads))
        }
        suspend fun refusal(repo:Repository,source:AssistantTurn,lease:AssistantCommitLease,conversation:String):String? {
            val last=repo.conversation(conversation,1).singleOrNull()
            return if(repo.assistantCommitCurrent(lease) && source.conversation==conversation && !source.confirmed &&
                source.actions.none {it.kind==AssistantActions.REVIEW} && last==source)null
                else "La question de clarification ou le fil a changé. Reformule la demande dans son contexte actuel ; aucune proposition n’est reprise."
        }
    }
}
