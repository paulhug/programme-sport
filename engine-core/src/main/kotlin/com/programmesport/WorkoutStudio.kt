package com.programmesport

import java.time.Clock

object WorkoutStudio {
    const val DRAFT = "workout_draft"
    const val TEMPLATE = "workout_template"
    const val CURRENT = "current"

    // The pack classifies swimming and cycling as "cardio", not as separate exercise types.
    // Keep their per-session guided confirmations outside this first editor tranche.
    fun editable(e: Exercise) = e.type !in setOf("run", "walk", "recovery", "swim", "bike") &&
        e.id !in setOf("swim_freestyle", "bike_easy") && "pool" !in e.equipment

    private fun stepsValid(steps: List<Step>): Boolean =
        steps.size <= 100 && steps.map { it.id }.distinct().size == steps.size &&
            steps.all { s ->
                s.id.length in 1..200 && s.exercise.length in 1..200 &&
                    s.sets in 1..20 && s.rest in 0..86400 && s.load.valid() &&
                    s.instruction.length in 1..8000 && s.purpose.length in 1..2000 &&
                    (s.tempo?.length ?: 0) <= 200 && (s.rir == null || s.rir in 0..10) &&
                    listOfNotNull(s.reps?.toDouble(), s.seconds?.toDouble(), s.distanceM)
                        .let { it.isNotEmpty() && it.all { dose -> dose.isFinite() && dose > 0 } } &&
                    s.dependsOn.isEmpty() && s.prepares == null && AdjustmentValidation.valid(s)
            }

    fun valid(t: WorkoutTemplate) = t.version == 1 && t.id.length in 1..200 &&
        t.name.isNotBlank() && t.name.length <= 120 && t.steps.isNotEmpty() && stepsValid(t.steps)

    fun valid(d: WorkoutDraft) = d.version == 1 &&
        (d.templateId?.length ?: 0) <= 200 && (d.templateRevision?.length ?: 0) <= 200 &&
        d.name.length <= 120 && d.search.length <= 200 &&
        listOf(d.selected, d.sets, d.reps, d.seconds, d.rest, d.rir, d.tempo, d.loadId, d.kg).all { it.length <= 200 } &&
        (d.editing == null || d.steps.any { it.id == d.editing }) && stepsValid(d.steps)

    fun template(d: WorkoutDraft, id: String): WorkoutTemplate =
        WorkoutTemplate(id, d.name.trim(), d.calibration, d.steps).also {
            require(valid(it)) { "Nommez la séance et ajoutez au moins un exercice valide." }
        }

    /** Reuses ordinary prescription planning, warm-up, recovery and safety rules. */
    fun prepare(t: WorkoutTemplate, pack: Pack, input: Input, now: Long): Plan {
        require(valid(t)) { "Ce modèle doit être corrigé avant utilisation." }
        // Swimming/cycling require their separate, per-session confirmations. Do not bypass them.
        require(t.steps.all { step ->
            pack.exercises.any { it.id == step.exercise && editable(it) }
        }) { "Utilisez la préparation guidée pour cette discipline." }
        val foundation = pack.templates.first { it.id == "foundation" }
        val before = if (t.steps.any { it.block == Block.WARMUP }) emptyList()
            else foundation.steps.filter { it.block == Block.WARMUP }
        val after = if (t.steps.any { it.block == Block.COOLDOWN }) emptyList()
            else foundation.steps.filter { it.block == Block.COOLDOWN }
        val plan = Plan("custom-studio-${t.id}", t.name, "strength", before + t.steps + after,
            calibration = t.calibration)
        val rec = Engine(pack.copy(templates = listOf(plan)), Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
            .recommend(input)
        return requireNotNull(rec.plans.find { it.id == plan.id }) {
            rec.excluded[plan.id]?.joinToString(" ; ") ?: rec.message
        }
    }
}
