package com.programmesport

/** Display-only duration adopted in CW-TRAINING-006. Never changes Coach filtering,
 * prescriptions, session clocks, completed durations or athletic progression. */
object PlanDurationPresentation {
    data class Timing(val sets: Int, val workSeconds: Double, val restSeconds: Int,
        val setupSeconds: Int, val workIsEstimated: Boolean)

    fun timing(step: Step): Timing {
        val parts = step.tempo?.takeIf(TempoInput::valid)?.let(TempoInput::parts)
        val tempoSeconds = parts?.takeIf { it.isNotEmpty() && it.none { p -> p.equals("X", true) } }
            ?.map { it.replace(',', '.').toDoubleOrNull() }
            ?.takeIf { it.all { p -> p != null } }?.sumOf { it!! }
        val sides = if (step.perSide) 2 else 1
        val work = when {
            step.seconds != null -> step.seconds!!.toDouble()
            step.distanceM != null -> step.distanceM!! / 1000.0 *
                (step.paceLow?.let { (it + (step.paceHigh ?: it)) / 2.0 } ?: 360.0)
            step.reps != null -> step.reps!! * (tempoSeconds ?: 3.5)
            else -> 30.0
        } * sides
        return Timing(step.sets.coerceAtLeast(1), work, step.rest.coerceAtLeast(0),
            if (step.block == Block.MAIN) 60 else 30, step.seconds == null)
    }
    fun stepSeconds(step: Step): Int = timing(step).let {
        (it.workSeconds * it.sets + it.restSeconds * (it.sets - 1) + it.setupSeconds).toInt()
    }
    fun seconds(plan: Plan): Int = plan.steps.sumOf(::stepSeconds)
    fun minutes(plan: Plan): Int = ((seconds(plan) + 30) / 60).coerceAtLeast(1)
}
