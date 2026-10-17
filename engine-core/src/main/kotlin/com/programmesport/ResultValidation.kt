package com.programmesport

/** Validation of facts, never inferred from a prescription. */
object ResultValidation {
    fun valid(r: SetResult): Boolean {
        val dose = listOfNotNull(r.reps?.toDouble(), r.seconds?.toDouble(), r.distanceM)
        return r.id.isNotBlank() &&
            r.step.isNotBlank() &&
            r.exercise.isNotBlank() &&
            r.ordinal > 0 &&
            r.load.valid() && r.load.kind != LoadKind.EQUIPMENT_UNKNOWN &&
            dose.isNotEmpty() &&
            dose.all { it.isFinite() && it > 0 } &&
            (r.rir == null || r.rir in 0..10) &&
            (r.rpe == null || r.rpe!!.isFinite() && r.rpe!! in 0.0..10.0) &&
            (r.realRest == null || r.realRest!! >= 0) &&
            r.context.isNotBlank()
    }
}
