package com.programmesport

/**
 * CW-ENGINES-002 (CV-MOTEURS-1 §6) — deux estimations de durée coexistent, AUCUNE n'est changée :
 *
 * - [engineMinutes] = `Coach.estimateMinutes` : la formule qui DÉCIDE (budget insuffisant,
 *   composition, « durée estimée < budget ») — inchangée, toutes les décisions en dépendent ;
 * - [presentedSeconds] / [presentedMinutes] = portage exact de `PlanDurations` d'Experience
 *   (Claude, `experience-2027/.../TrainingPrescription.kt` @ 06429c10) : la durée AFFICHÉE
 *   (travail + repos + installation 60 s en MAIN / 30 s ailleurs ; 3,5 s par répétition ou
 *   le tempo ; allure moyenne, 360 s/km par défaut ; arrondi à la minute la plus proche).
 *
 * Adopter l'une pour l'autre changerait des refus « budget insuffisant » : c'est une décision
 * produit, pas un détail. [compare] expose l'écart pour que l'application ne mélange jamais
 * les deux sans le dire.
 */
object SessionDurations {
    data class Comparison(
        val engineMinutes: Int,
        val presentedSeconds: Int,
        val presentedMinutes: Int,
        /** presentedMinutes − engineMinutes. */
        val deltaMinutes: Int,
    )

    fun engineMinutes(plan: Plan): Int = Coach.estimateMinutes(plan)

    fun presentedStepSeconds(step: Step): Int {
        val sides = if (step.perSide) 2 else 1
        val work = when {
            step.seconds != null -> step.seconds!!.toDouble()
            step.distanceM != null -> step.distanceM!! / 1000.0 * (step.paceLow?.let { (it + (step.paceHigh ?: it)) / 2.0 } ?: 360.0)
            step.reps != null -> step.reps!! * (tempoSecondsPerRep(step.tempo) ?: 3.5)
            else -> 30.0
        } * sides
        val sets = step.sets.coerceAtLeast(1)
        val rest = step.rest.coerceAtLeast(0)
        val setup = if (step.block == Block.MAIN) 60 else 30
        return (work * sets + rest * (sets - 1) + setup).toInt()
    }

    fun presentedSeconds(plan: Plan): Int = plan.steps.sumOf { presentedStepSeconds(it) }

    fun presentedMinutes(plan: Plan): Int = ((presentedSeconds(plan) + 30) / 60).coerceAtLeast(1)

    fun compare(plan: Plan): Comparison {
        val e = engineMinutes(plan)
        val p = presentedMinutes(plan)
        return Comparison(e, presentedSeconds(plan), p, p - e)
    }

    /** Même lecture du tempo qu'Experience : toutes les phases chiffrées, sinon inconnu (3,5 s). */
    internal fun tempoSecondsPerRep(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val parts = TempoInput.parts(raw)
        if (parts == null || !TempoInput.valid(raw)) return null
        val seconds = parts.mapIndexed { i, p ->
            if (p.equals("X", true)) null else p.replace(',', '.').toDoubleOrNull()
        }.filterIndexed { i, s -> i < 3 || (s ?: 0.0) > 0 }
        return seconds.takeIf { it.isNotEmpty() && it.all { s -> s != null } }?.sumOf { it!! }
    }
}
