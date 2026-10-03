package com.programmesport

import com.programmesport.healtharchive.*
import java.time.Instant

/** Read-only adapter from the existing encrypted session journal. No parallel session database. */
object SessionHealthContext {
    fun of(session: Session,revision: String,exerciseNames: Map<String,String> = emptyMap(),exerciseTypes: Map<String,String> = emptyMap()): ActiveSessionContext {
        fun quantity(v: Any?,unit: String,source: String)=v?.let { ContextQuantity(it.toString(),unit,source) }
        val plan=session.initialPlan ?: session.plan
        fun blocks(p:Plan)=p.steps.mapIndexed { index,s->PlannedContextBlock(s.id,index,exerciseNames[s.exercise] ?: s.exercise,
            when(exerciseTypes[s.exercise] ?: p.sport) { "run"->"RUN";"bike","cycling"->"BIKE";"walk"->"WALK";"strength","resistance"->"TRAINING";else->"UNKNOWN" },
            buildMap {
                put("sets",ContextQuantity(s.sets.toString(),"count","prescription"));put("rest",ContextQuantity(s.rest.toString(),"s","prescription"))
                listOf("repetitions" to quantity(s.reps,"count","prescription"),"duration" to quantity(s.seconds,"s","prescription"),
                    "distance" to quantity(s.distanceM,"m","prescription"),"load" to quantity(s.load.kg,"kg","prescription"),
                    "pace_low" to quantity(s.paceLow,"s/km","prescription"),"pace_high" to quantity(s.paceHigh,"s/km","prescription")).forEach { (key,value)->if(value!=null)put(key,value) }
            }) }
        val actions=session.timelineActions.map { a->SessionContextAction(a.id,a.kind.name,Instant.ofEpochMilli(a.at),a.step,buildMap {
            a.result?.let { r->listOf("repetitions" to quantity(r.reps,"count","confirmed_user"),"duration" to quantity(r.seconds,"s","confirmed_user"),
                "distance" to quantity(r.distanceM,"m","confirmed_user"),"load" to quantity(r.load.kg,"kg","confirmed_user"),"rpe" to quantity(r.rpe,"count","confirmed_user"))
                .forEach { (key,value)->if(value!=null)put(key,value) } }
        },a.prescriptionAfter?.let(::blocks)) }
        return ActiveSessionContext(session.id,plan.id,plan.name,Instant.ofEpochMilli(session.started),session.finished?.let(Instant::ofEpochMilli),blocks(plan),actions,
            session.interruptions.map { a->SessionContextAction(a.id,when(a.kind) {
                SessionInterruptionKind.TOILETS->"toilettes";SessionInterruptionKind.WATER->"remplissage gourde";SessionInterruptionKind.MACHINE_WAIT->"attente machine"
                SessionInterruptionKind.DISCUSSION->"discussion / interruption";SessionInterruptionKind.TRAVEL->"déplacement";SessionInterruptionKind.OTHER->"autre"
            },Instant.ofEpochMilli(a.at),null) },revision,session.actions.isEmpty() || session.timelineActions.map { it.id }.containsAll(session.actions))
    }
}
