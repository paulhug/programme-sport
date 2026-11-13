package com.programmesport.adaptive

import com.programmesport.Plan
import com.programmesport.Session
import com.programmesport.Step

internal data class OutdoorProgramPrescription(val planId:String,val sport:String,val segments:List<OutdoorPaceSegment>,val steps:List<Step>)

/** Proposal identity is a RAM nonce. It never authorises a session result or turns old GPS into a new dose. */
internal class OutdoorProgramRevision(val plan:Plan?,val sourceSessionId:String?,val segments:List<OutdoorPaceSegment>,
    val canApply:Boolean,val whyNotFr:String?,val sourceIndex:Int=0)

/** Session edits retain retired steps for audit; they are not current Outdoor targets. No result is synthesised. */
internal object OutdoorProgramSessions {
    fun find(snapshot:Snapshot,id:String):Plan?=snapshot.takeIf {it.loaded}?.sessions
        ?.singleOrNull {it.id==id && it.finished==null}?.let(::plan)
    fun plan(session:Session):Plan?=session.takeIf {it.finished==null}?.let {source ->
        source.plan.copy(steps=source.plan.steps.filter {it.id !in source.retired && it.id !in source.skipped})
    }
}
