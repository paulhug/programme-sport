package com.programmesport

import kotlin.math.floor
import kotlin.math.max

/** Deterministic preparation of a NEW prescription; never mutates a live or historical session. */
class PrescriptionPlanning(private val pack: Pack, private val now: Long) {
    private val day = 86400000L

    data class Prepared(val plan: Plan, val errors: List<String>)

    fun repeat(session: Session, activity: Activity): Plan {
        val becomesUsual =
            session.plan.calibration &&
                CalibrationPlanning.review(session.plan, activity, now).usable
        val previousName = session.plan.name.removePrefix("Suite · ")
        return session.plan.copy(
            id = "repeat-${session.id}",
            name =
                "Suite · " +
                    if (becomesUsual)
                        previousName.removePrefix("Repères · ").removePrefix("Prise de repères · ")
                    else previousName,
            // Corrections to a completed session are reflected by the visible activity.
            steps =
                activity.targets
                    .ifEmpty { session.plan.steps }
                    .filterNot { it.id in session.retired || it.prepares in session.retired },
            reasons = emptyList(),
            // Only the new proposal changes context; the recorded calibration stays intact.
            calibration = session.plan.calibration && !becomesUsual,
        )
    }

    fun prepare(plan: Plan, input: Input): Prepared {
        val errors = mutableListOf<String>()
        val reasons =
            (if (plan.id.startsWith("custom-calibration-")) listOf(CalibrationPlanning.REASON)
                else emptyList())
                .toMutableList()
        if (
            plan.id.startsWith("repeat-") &&
                !plan.calibration &&
                input.sessions.any {
                    it.id == plan.id.removePrefix("repeat-") && it.plan.calibration
                }
        )
            reasons +=
                "Séance habituelle préparée à partir de repères complets ; les contraintes du jour restent appliquées."
        val explicit = plan.id.startsWith("custom-")
        val steps =
            plan.steps.map { original ->
                if (original.block != Block.MAIN) return@map original
                val name =
                    pack.exercises.find { it.id == original.exercise }?.fr ?: original.exercise
                val history =
                    ExerciseProgress.exposures(input.activities, original.exercise, now).filter {
                        sameEquipment(it, original) && it.sets.any { r -> r.block == Block.MAIN }
                    }
                val latest = history.lastOrNull()
                val previous = latest?.takeIf { it.completed }?.target
                var step = original.copy(adjustment = null)
                if (
                    !explicit &&
                        (!plan.calibration || plan.id.startsWith("repeat-")) &&
                        previous != null
                )
                    step = dose(previous).applyTo(step)
                val recovery = recovery(step, history)
                if (recovery.error != null) {
                    // A generic submaximal calibration remains available, but an old loaded repeat
                    // must not present its previous charge as a current reference.
                    if (!plan.calibration || plan.id.startsWith("repeat-"))
                        errors += "$name : ${recovery.error}"
                    else
                        reasons +=
                            "$name : nouveaux repères ; les anciennes performances restent historiques."
                    return@map step
                }
                if (recovery.step != null) {
                    if (explicit) {
                        if (
                            !plan.calibration &&
                                !(plan.id.startsWith("custom-live-") &&
                                    withinRecovery(step, recovery.step))
                        )
                            errors +=
                                "$name : reprise nécessaire ; utilise une proposition de reprise ou une prise de repères."
                        return@map step
                    }
                    reasons += "$name : ${recovery.step.adjustment!!.reason}"
                    return@map recovery.step
                }
                if (!plan.calibration && !explicit) {
                    val inventory = input.equipment.find { it.id == step.load.equipment }
                    val exercise = pack.exercises.find { it.id == step.exercise }
                    val advice =
                        Progression.advise(
                            step,
                            input.activities,
                            inventory,
                            now,
                            input.pain.any { p ->
                                p.status != "resolved" &&
                                    (p.until == null || p.until!! > now) &&
                                    (p.redFlag ||
                                        BodyLocation.affects(p.zone, exercise?.zones.orEmpty()) ||
                                        "no_heavy" in p.rules ||
                                        ("no_overhead" in p.rules && exercise?.overhead == true))
                            },
                            pack.policy,
                        )
                    if (advice.changed) {
                        val kind = if (advice.load.kg!! > step.load.kg!!) "increase" else "decrease"
                        val explanation =
                            "${step.load.label()} → ${advice.load.label()}. ${advice.reason}"
                        step =
                            step.copy(
                                load = advice.load,
                                adjustment =
                                    PrescriptionAdjustment(
                                        kind,
                                        explanation,
                                        advice.evidence,
                                        dose(step),
                                    ),
                            )
                        reasons += "$name : $explanation"
                    }
                }
                step
            }
        return Prepared(plan.copy(steps = steps, reasons = reasons), errors)
    }

    private data class Recovery(val step: Step? = null, val error: String? = null)

    /** A live edit may retain or reduce the existing return dose, never bypass it. */
    private fun withinRecovery(proposed: Step, allowed: Step): Boolean =
        proposed.load == allowed.load &&
            proposed.perSide == allowed.perSide &&
            proposed.tempo == allowed.tempo &&
            proposed.sets <= allowed.sets &&
            proposed.rest >= allowed.rest &&
            (allowed.rir?.let { limit -> proposed.rir?.let { it >= limit } == true } ?: true) &&
            doseAtMost(proposed.reps, allowed.reps) &&
            doseAtMost(proposed.seconds, allowed.seconds) &&
            doseAtMost(proposed.distanceM, allowed.distanceM)

    private fun <T : Comparable<T>> doseAtMost(value: T?, limit: T?): Boolean =
        if (limit == null) value == null else value != null && value <= limit

    private fun recovery(step: Step, history: List<ExerciseExposure>): Recovery {
        if (history.isEmpty()) return Recovery()
        var anchorIndex = -1
        var gap = 0L
        for (index in 0 until history.lastIndex) {
            val d = (history[index + 1].at - history[index].at) / day
            if (d >= 7) {
                anchorIndex = index
                gap = d
            }
        }
        val currentGap = (now - history.last().at) / day
        if (currentGap >= 7) {
            anchorIndex = history.lastIndex
            gap = currentGap
        }
        if (anchorIndex < 0) return Recovery()
        val anchor = history[anchorIndex]
        val after = history.drop(anchorIndex + 1)
        if (gap >= 28) {
            // Only performances AFTER the interruption can re-establish the current baseline.
            if (after.none { reliable(it) })
                return Recovery(
                    error =
                        "au moins 28 jours sans exposition comparable : nouvelle prise de repères requise."
                )
            return Recovery()
        }
        if (!reliable(anchor)) {
            if (after.count { reliable(it) } >= 2) return Recovery()
            return Recovery(
                error =
                    "dose antérieure ou technique/marge inconnue : prise de repères nécessaire avant une reprise chiffrée."
            )
        }
        val baseline = dose(anchor.target!!)
        if (listOfNotNull(baseline.reps, baseline.seconds, baseline.distanceM).size != 1)
            return Recovery(
                error =
                    "dose mixte : une prise de repères explicite est nécessaire avant une réduction automatique."
            )
        // Comme dans WorkReference : le RIR dit le meme effort, il ne doit pas etre perdu.
        val effort = anchor.sets.mapNotNull { EffortScale.effort(it.rpe, it.rir) }.maxOrNull()
        var completed = 0
        val evidence = mutableListOf(anchor.activity)
        for (exposure in after) {
            if (completed == 3) break
            val phase = completed + 1
            val percent = 60 + phase * 10
            val expected = scaled(baseline, step, percent)
            val marker = exposure.target?.adjustment
            val phaseMatches =
                marker?.kind != "return" ||
                    (marker.episode == anchor.activity && marker.phase == phase)
            if (phaseMatches && confirms(exposure, expected, effort)) {
                completed++
                evidence += exposure.activity
            }
        }
        if (completed == 3) {
            val lastSuccess = history.first { it.activity == evidence.last() }.at
            if (
                after.any {
                    it.at >= lastSuccess &&
                        confirms(it, baseline.applyTo(step), effort) &&
                        it.target?.adjustment?.kind != "return"
                }
            )
                return Recovery()
            val reason =
                "Trois expositions de reprise confirmées : retour à la dose de référence, sans hausse de charge."
            return Recovery(
                baseline
                    .applyTo(step)
                    .copy(
                        adjustment =
                            PrescriptionAdjustment(
                                "restore",
                                reason,
                                evidence,
                                baseline,
                                anchor.activity,
                                4,
                                gap.toInt(),
                                100,
                            )
                    )
            )
        }
        val phase = completed + 1
        val percent = 60 + phase * 10
        val prefix = if (gap >= 14) "Reprise structurée" else "Reprise"
        val quantization =
            if (baseline.reps != null)
                "Répétitions arrondies à l’entier inférieur ; marge cible d’au moins 3 répétitions."
            else "Durée ou distance réduite ; effort réel comparé à la référence déclarée."
        val reason =
            "$prefix · étape $phase/3, cible $percent % de la dose antérieure. " +
                "$quantization Charge conservée ; la suite dépend du réalisé et de la technique déclarée."
        return Recovery(
            scaled(baseline, step, percent)
                .copy(
                    adjustment =
                        PrescriptionAdjustment(
                            "return",
                            reason,
                            evidence,
                            baseline,
                            anchor.activity,
                            phase,
                            gap.toInt(),
                            percent,
                        )
                )
        )
    }

    private fun reliable(e: ExerciseExposure): Boolean = WorkReference.issues(e).isEmpty()

    private fun confirms(e: ExerciseExposure, target: Step, effortReference: Double?): Boolean =
        WorkReference.issues(e, target, effortReference).isEmpty()

    private fun sameEquipment(e: ExerciseExposure, s: Step) =
        e.key.perSide == s.perSide && e.key.load.copy(kg = s.load.kg) == s.load

    private fun scaled(base: DoseReference, step: Step, percent: Int): Step {
        val ratio = percent / 100.0
        return base
            .applyTo(step)
            .copy(
                reps = base.reps?.let { max(1, floor(it * ratio).toInt()) },
                seconds = base.seconds?.let { max(1, floor(it * ratio).toInt()) },
                distanceM = base.distanceM?.times(ratio),
                rir = if (base.reps != null) max(3, base.rir ?: 3) else base.rir,
            )
    }

    companion object {
        fun dose(s: Step) =
            DoseReference(
                s.sets,
                s.reps,
                s.seconds,
                s.distanceM,
                s.load,
                s.rest,
                s.tempo,
                s.rir,
            )
    }
}

fun DoseReference.applyTo(step: Step) =
    step.copy(
        sets = sets,
        reps = reps,
        seconds = seconds,
        distanceM = distanceM,
        load = load,
        rest = rest,
        tempo = tempo,
        rir = rir,
        adjustment = null,
    )

object AdjustmentValidation {
    fun valid(step: Step): Boolean {
        if (!SuggestionValidation.valid(step)) return false
        val a = step.adjustment ?: return true
        val d = a.baseline
        val doses = listOfNotNull(d.reps?.toDouble(), d.seconds?.toDouble(), d.distanceM)
        return a.kind in setOf("increase", "decrease", "return", "restore") &&
            a.reason.isNotBlank() &&
            a.evidence.isNotEmpty() &&
            a.evidence.all { it.isNotBlank() } &&
            d.sets > 0 &&
            d.rest >= 0 &&
            d.load.valid() &&
            doses.isNotEmpty() &&
            doses.all { it.isFinite() && it > 0 } &&
            (d.rir == null || d.rir in 0..10) &&
            (a.kind !in setOf("return", "restore") ||
                (!a.episode.isNullOrBlank() &&
                    a.gapDays?.let { it in 7..27 } == true &&
                    if (a.kind == "return") a.phase in 1..3 && a.percent == 60 + a.phase!! * 10
                    else a.phase == 4 && a.percent == 100))
    }
}
