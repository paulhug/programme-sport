package com.programmesport.adaptive

import com.programmesport.Block
import com.programmesport.programme.ProgramReferences
import com.programmesport.experience.ambition.SessionScene

/** Presentation of real missing references and exact C4 candidates. No plan, dose, date or level is created here. */
internal data class FirstProgramReferenceRead(val unknownLabels: List<String>, val measurementSessions: List<SessionScene>)

internal object FirstProgramReferenceBinding {
    fun read(references: List<ProgramReferences.Reference>, sessions: List<SessionScene>): FirstProgramReferenceRead {
        val unknown = references.filter { it.toMeasure }
        val exercises = unknown.mapNotNull { it.goal.exercise }.toSet()
        val candidates = sessions.filter { session ->
            session.candidate.plan.calibration && session.candidate.plan.steps.any {
                it.block != Block.WARMUP && it.exercise in exercises
            }
        }.distinctBy { it.candidate.id }
        return FirstProgramReferenceRead(unknown.map { it.goal.labelFr }.distinct(), candidates)
    }
}
