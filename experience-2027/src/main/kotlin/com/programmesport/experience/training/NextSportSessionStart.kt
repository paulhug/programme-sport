package com.programmesport.experience.training

import com.programmesport.*

/** Volatile preview provenance only. Neither this request nor its revision set is journal data. */
object NextSportSessionStart {
    private const val PREFIX="next-sport-"
    /** Distinguish this preview's volatile authority from generic planning proposals. */
    fun identify(plan:Plan,kind:SessionKind,minutes:Int,previewAt:Long):Plan {
        require(validMinutes(minutes) && previewAt>=0)
        return plan.copy(id="$PREFIX${kind.name.lowercase()}-$minutes-$previewAt")
    }
    fun requiresPreviewContext(plan:Plan)=plan.id.startsWith(PREFIX)
    data class Request(val source:Session,val requestedMinutes:Int,val shown:Plan,val renderedHeadIds:Set<String>,
        val focus:SessionFocus?=null,val requiredExercise:String?=null)

    /** La plage admissible vient du contrat de la demande sportive, pas des boutons de présentation. */
    fun validMinutes(minutes:Int)=SessionOnDemandRequest(SessionKind.STRENGTH,minutes=minutes,at=0).valid()

    fun containsRequestedWork(plan:Plan,exercise:String)=plan.steps.any {
        it.exercise==exercise && it.block in setOf(Block.MAIN,Block.CORE,Block.MOBILITY) && it.prepares==null
    }

    /** Replay the existing solver against the canonical start snapshot, before any write.
     * Only the generated identity may be retained from the preview; every other plan field must match.
     */
    fun approve(pack:Pack,input:Input,tests:List<TestResult>,source:Session?,currentHeadIds:Set<String>,
        shown:Plan,request:Request,now:Long):Plan? {
        if (shown != request.shown || !validMinutes(request.requestedMinutes) ||
            currentHeadIds != request.renderedHeadIds || source != request.source ||
            source.finished?.let {it in source.started..now} != true) return null
        val kind=NextSportSession.kindOf(source)
        if (request.focus!=null && kind.sport!="strength") return null
        val target=request.requiredExercise
        if (target!=null && pack.exercises.none {it.id==target}) return null
        val prefix="$PREFIX${kind.name.lowercase()}-${request.requestedMinutes}-"
        val previewAt=shown.id.takeIf {it.startsWith(prefix)}?.removePrefix(prefix)?.toLongOrNull() ?: return null
        if (shown.id!="$prefix$previewAt" || previewAt !in requireNotNull(source.finished)..now) return null
        val fresh=NextSportSession.propose(pack,input,now,request.requestedMinutes,
            kind,tests,NextSportSession.observedMinutes(source),focus=request.focus)
        val current=fresh.plan?.copy(id=shown.id) ?: return null
        return current.takeIf {fresh.accepted && it==shown && (target==null || containsRequestedWork(it,target))}
    }
}
