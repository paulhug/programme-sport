package com.programmesport

/** Bind a raw goal to the effective metadata already resolved by the current canonical Input.
 * Only genuinely inherited fields may differ; an individual concurrent edit is never absorbed. */
object CurrentGoalMetadata {
    fun read(raw:Goal,input:Input):Goal {
        val matches=input.goals.filter {it.id==raw.id}
        if(matches.isEmpty() && raw.programId==null)return raw // existing standalone/hypothetical API
        require(matches.size==1) {"Le contexte courant de cet objectif n’est pas disponible : relis son programme avant une projection."}
        val current=matches.single()
        val proof=current.copy(
            priority=if(raw.programId!=null && raw.inheritProgramPriority) raw.priority else current.priority,
            deadline=if(raw.programId!=null && raw.inheritProgramDeadline) raw.deadline else current.deadline)
        require(proof==raw) {"L’objectif a changé : relis sa version et ses métadonnées avant une projection."}
        return current
    }
}
