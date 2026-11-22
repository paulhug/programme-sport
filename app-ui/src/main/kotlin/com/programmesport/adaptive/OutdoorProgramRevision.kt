package com.programmesport.adaptive

import com.programmesport.Plan
import com.programmesport.Session

/** Session edits retain retired steps for audit; they are not current Outdoor targets. No result is synthesised. */
internal object OutdoorProgramSessions {
    fun find(snapshot:Snapshot,id:String):Plan?=snapshot.takeIf {it.loaded}?.sessions
        ?.singleOrNull {it.id==id && it.finished==null}?.let(::plan)
    fun plan(session:Session):Plan?=session.takeIf {it.finished==null}?.let {source ->
        source.plan.copy(steps=source.plan.steps.filter {it.id !in source.retired && it.id !in source.skipped})
    }
}
