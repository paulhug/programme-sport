package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.ceil

data class PlanBudgetProposal(val plan: Plan? = null, val estimatedMinutes: Int? = null,
    val reasonsFr: List<String> = emptyList(), val unavailableFr: String? = null)

/** A smaller dose of the same plan, before starting; mandatory steps and all prerequisites stay. */
object PlanBudgetAdaptation {
    private val editable = setOf(Block.MAIN, Block.CORE, Block.MOBILITY)

    fun prepare(pack: Pack, input: Input, plan: Plan, minutes: Int, now: Long): PlanBudgetProposal {
        fun unavailable(message: String, estimate: Int? = null) =
            PlanBudgetProposal(estimatedMinutes = estimate, unavailableFr = message)
        if (minutes !in 1..1440) return unavailable("Indique un budget de 1 à 1 440 minutes.")
        if (input.live || input.sessions.any { it.finished == null })
            return unavailable("Une séance est en cours : adapte sa suite depuis la séance guidée.")
        if (input.declined) return unavailable("Tu as choisi le repos : confirme une nouvelle séance avant de la préparer.")
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val state = engine.replay(input)
        fun errors(p: Plan) = (Validator(pack).errors(p,input.equipment) +
            p.steps.flatMap { engine.stepSafetyErrors(it,input,p.calibration,state) }).distinct()
        val before = errors(plan)
        if (before.isNotEmpty()) return unavailable(before.joinToString(" · "))
        val originalMinutes = Coach.estimateMinutes(plan)
        if (originalMinutes <= minutes) return PlanBudgetProposal(plan,originalMinutes,
            listOf("La séance tient déjà dans ton budget de $minutes min : dose conservée."))

        // Reuse the session composer's existing priority for reducing sets first.
        var candidate = SessionOnDemand.reduceToFit(plan,minutes)
        var steps = candidate.steps
        var guard = 0
        while (Coach.estimateMinutes(candidate.copy(steps = steps)) > minutes && guard++ < 600) {
            val pool = steps.withIndex().filter { (_,s) -> s.block in editable && s.prepares == null &&
                (s.sets > 1 || (s.reps ?: 0) > 1 || (s.seconds ?: 0) > 1 || (s.distanceM ?: 0.0) > 1) }
            val selected = pool.maxByOrNull { (_,s) -> Coach.estimateMinutes(plan.copy(steps=listOf(s))) } ?: break
            val old = selected.value
            val remainingSeconds = (Coach.estimateMinutes(candidate.copy(steps=steps)) - minutes) * 60
            val factor = old.sets * if(old.perSide) 2 else 1
            val reduced = when {
                old.sets > 1 -> old.copy(sets=old.sets-1)
                old.seconds != null && old.seconds!! > 1 -> old.copy(seconds=maxOf(1,old.seconds!! - ceil(remainingSeconds.toDouble()/factor).toInt()))
                old.reps != null && old.reps!! > 1 -> old.copy(reps=maxOf(1,old.reps!! - ceil(remainingSeconds.toDouble()/(factor*4)).toInt()))
                old.distanceM != null && old.distanceM!! > 1 -> old.copy(distanceM=maxOf(1.0,
                    old.distanceM!! - remainingSeconds.toDouble()/factor/(old.paceHigh ?: 600)*1000))
                else -> break
            }
            steps = steps.mapIndexed { index,s -> if(index == selected.index)
                reduced.copy(adjustment=null,suggestion=null) else s }
        }
        candidate = candidate.copy(steps=steps.map { s ->
            if(s != plan.steps.firstOrNull { it.id == s.id }) s.copy(adjustment=null,suggestion=null) else s
        })
        val estimated = Coach.estimateMinutes(candidate)
        if(estimated > minutes) return unavailable(
            "Le minimum conservant tous les mouvements, l'échauffement, les prérequis et le retour au calme dépasse $minutes min. Choisis une séance plus courte.",estimated)
        if(candidate.steps.none { it.block in editable }) return unavailable("Aucun travail ne reste dans cette proposition.")
        val reasons = listOf("Même séance, dose réduite : $originalMinutes min estimées avant, $estimated min après, pour $minutes min disponibles.",
            "Tous les mouvements, l'échauffement, les prérequis et le retour au calme sont conservés. Charges, allures et repos restent ceux de la séance.",
            "Estimation de budget du moteur Coach ; la durée réelle dépend de ce que tu effectues.")
        // Explicit custom plan prevents later preparation from restoring the original larger dose.
        candidate = candidate.copy(id="custom-budget-${plan.id}",name="${plan.name} · version courte",
            reasons=plan.reasons+reasons)
        val after = errors(candidate)
        if(after.isNotEmpty()) return unavailable(after.joinToString(" · "))
        return PlanBudgetProposal(candidate,estimated,reasons)
    }
}
