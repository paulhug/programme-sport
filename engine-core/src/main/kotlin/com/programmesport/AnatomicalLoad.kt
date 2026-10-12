package com.programmesport

import kotlin.math.pow

data class AnatomicalZoneLoad(
    val zone: String,
    val score: Double,
    val lastAt: Long,
    val evidence: List<String>,
    val status: String,
)

data class AnatomicalReview(
    val zones: List<AnatomicalZoneLoad>,
    val asymmetryNotices: List<String>,
    val limitations: List<String>,
)

/** A conservative software load indicator from completed work, not a physiological measurement. */
object AnatomicalLoad {
    private const val HOUR = 3_600_000.0
    private const val HALF_LIFE_HOURS = 36.0

    fun review(pack: Pack, input: Input, now: Long): AnatomicalReview {
        data class Exposure(val at: Long, val activity: String, val dose: Double)
        val exposures = mutableMapOf<String,MutableList<Exposure>>()
        input.activities.asSequence().filter { it.at <= now }.distinctBy { it.id }.forEach { activity ->
            activity.sets.filter { it.at <= now && it.block in setOf(Block.MAIN,Block.CORE,Block.MOBILITY) }.groupBy { it.exercise }.forEach { (id, rows) ->
                val exercise = pack.exercises.find { it.id == id } ?: return@forEach
                val planned = activity.planned[id]?.takeIf { it > 0 }
                val completion = if (planned == null) (rows.size / 4.0).coerceIn(.25,1.0) else (rows.size.toDouble()/planned).coerceIn(.0,1.3)
                // Meme relation qu'avant, desormais nommee : EffortScale la porte pour toute
                // l'application, au lieu d'etre ecrite ici seulement — ce qui laissait
                // WorkReference et PrescriptionPlanning ignorer les series renseignees en RIR.
                val effort = rows.mapNotNull { EffortScale.effort(it.rpe, it.rir) }.average().takeIf { it.isFinite() }?.div(10.0) ?: .5
                val dose = completion * effort
                exercise.zones.forEach { zone -> exposures.getOrPut(zone,::mutableListOf) += Exposure(activity.at,activity.id,dose) }
            }
        }
        val zones = exposures.mapNotNull { (zone, rows) ->
            val valid = rows.filter { it.at <= now }
            val score = valid.sumOf { row -> row.dose * .5.pow(((now-row.at)/HOUR)/HALF_LIFE_HOURS) }.coerceAtMost(3.0)
            valid.maxOfOrNull { it.at }?.let { last -> AnatomicalZoneLoad(zone,score,last,valid.map {it.activity}.distinct().takeLast(5),when {
                score >= 1.0 -> "Charge récente élevée dans le modèle"
                score >= .5 -> "Charge récente modérée dans le modèle"
                else -> "Charge récente faible dans le modèle"
            }) }
        }.sortedWith(compareByDescending<AnatomicalZoneLoad> {it.score}.thenBy {it.zone})
        val activePain = input.pain.filter { it.status!="resolved" && it.at<=now && (it.until==null || it.until!!>now) }
        val asymmetry = activePain.filter { it.side in setOf("gauche","droit") }.map {
            "${BodyLocation.label(it)} : côté conservé. Les exercices de l’autre côté ne sont pas déclarés sûrs automatiquement."
        }.distinct()
        return AnatomicalReview(zones,asymmetry,listOf(
            "Indice logiciel calculé depuis les séries réalisées ; ce n’est ni une mesure musculaire ni un diagnostic.",
            "Une série « par côté » est enregistrée comme une dose commune : aucune différence gauche/droite n’est inventée sans résultats séparés."
        ))
    }

    fun hardOverlap(pack: Pack, plan: Plan, review: AnatomicalReview): Set<String> {
        val loaded = review.zones.filter { it.score >= 1.0 }.map {it.zone}.toSet()
        if (loaded.isEmpty() || plan.steps.none {it.hard}) return emptySet()
        return plan.steps.filter {it.hard}.flatMap { step -> pack.exercises.find {it.id==step.exercise}?.zones.orEmpty() }.filter {it in loaded}.toSet()
    }
}
