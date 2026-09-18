package com.programmesport

data class GoalCoverage(
    val goal: Goal,
    val status: String,
    val compatiblePlans: Int,
    val completePlans: Int,
    val missing: List<String>,
)

/** Audits what the current candidate library can actually prescribe for each selected goal. */
object CoachCoverage {
    fun review(pack: Pack, goals: List<Goal>, plans: List<Plan>): List<GoalCoverage> = goals.map { goal ->
        val compatible = plans.filter { Coach.serves(pack,it,goal) }
        val issues = compatible.associateWith(::issues)
        val complete = issues.count {it.value.isEmpty()}
        val missing = when {
            compatible.isEmpty() -> listOf("Aucune prescription candidate ne sert directement cet objectif dans le contexte actuel.")
            complete == 0 -> issues.values.flatten().distinct()
            else -> emptyList()
        }
        GoalCoverage(goal,when {
            compatible.isEmpty() -> "Non couvert maintenant"
            complete == compatible.size -> "Couverture complète disponible"
            complete > 0 -> "Couverture complète partielle"
            else -> "Prescription incomplète écartée"
        },compatible.size,complete,missing)
    }

    fun issues(plan: Plan): List<String> = buildList {
        val blocks=plan.steps.map {it.block}.toSet()
        Block.entries.filter {it !in blocks}.forEach {add("Bloc ${it.name.lowercase()} absent.")}
        plan.steps.filter {it.block==Block.MAIN}.forEach { step ->
            if(step.reps==null && step.seconds==null && step.distanceM==null) add("Dose principale absente pour ${step.exercise}.")
            if(step.rest<0) add("Repos invalide pour ${step.exercise}.")
            if(plan.sport=="run" && step.exercise=="run" && step.paceLow==null) add("Allure chiffrée absente pour ${step.exercise}.")
            if(plan.sport!="run" && step.rir==null && step.rpeTargetMissing()) add("RIR/RPE cible absent pour ${step.exercise}.")
            if(step.load.kind==LoadKind.BAR_TOTAL && step.load.kg==null) add("Charge totale absente pour ${step.exercise}.")
        }
    }.distinct()

    // Step currently stores RIR but no separate target RPE; keep the check explicit for migration later.
    private fun Step.rpeTargetMissing() = true
}
