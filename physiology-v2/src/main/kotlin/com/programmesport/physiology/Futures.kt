package com.programmesport.physiology

import java.time.LocalDate

/**
 * Une semaine d'un plan hypothétique : `sessions` séances de `minutesPerSession`
 * minutes à l'effort `rpe` (charge sRPE de chaque séance = minutes × effort).
 */
data class PlanWeek(val sessions: Int, val minutesPerSession: Long, val rpe: Double) {
    init {
        require(sessions in 0..7) { "0 à 7 séances par semaine" }
        require(minutesPerSession > 0) { "durée positive" }
        require(rpe in 0.0..10.0) { "effort entre 0 et 10" }
    }
}

/** Un plan d'entraînement hypothétique, nommé pour les textes. */
data class FuturePlan(val name: String, val weeks: List<PlanWeek>) {
    companion object {
        fun weekly(name: String, weeks: Int, sessions: Int, minutes: Long, rpe: Double): FuturePlan =
            FuturePlan(name, List(weeks) { PlanWeek(sessions, minutes, rpe) })

        /** Une semaine allégée toutes les `every` semaines (la semaine `every`ᵉ, 1-based). */
        fun withLightWeekEvery(name: String, weeks: Int, sessions: Int, minutes: Long, rpe: Double, every: Int, light: PlanWeek): FuturePlan =
            FuturePlan(name, (1..weeks).map { if (it % every == 0) light else PlanWeek(sessions, minutes, rpe) })

        /** Un arrêt complet de `pauseWeeks` semaines, puis la reprise décrite. */
        fun withPauseFirst(name: String, pauseWeeks: Int, weeks: Int, sessions: Int, minutes: Long, rpe: Double): FuturePlan =
            FuturePlan(name, List(pauseWeeks) { PlanWeek(0, minutes, rpe) } + List(weeks) { PlanWeek(sessions, minutes, rpe) })
    }
}

/** État projeté un matin : EWMA aiguë et chronique la veille du jour `day`. */
data class FuturePoint(
    val week: Int,
    val day: LocalDate,
    val acute: Double,
    val chronic: Double,
    /** Position dans la semaine du plan (0–6). */
    val dayOfWeekOfWeek: Int = -1,
) {
    val difference: Double get() = acute - chronic
}

/**
 * Une trajectoire d'un scénario d'adhérence, jour par jour. `rule` dit la règle qui
 * la produit, en clair (PROMPT-GLM-2 §4.2). Les points hebdomadaires (`weekly`)
 * tombent le matin du dernier jour de chaque semaine du plan ; les dépassements se
 * comptent sur les jours (une semaine compte dès qu'un jour dépasse).
 */
data class ScenarioTrajectory(
    val label: String,
    val rule: String,
    val daily: List<FuturePoint>,
) {
    val weekly: List<FuturePoint> get() = daily.filter { it.dayOfWeekOfWeek == 6 }

    /** Semaines (1-based) dont au moins un jour dépasse de moitié la charge habituelle. */
    fun weeksOverHalf(): Int =
        daily.filter { it.chronic > 50.0 && it.difference / it.chronic > 0.5 }.map { it.week }.distinct().size
}

data class PlanProjection(val plan: FuturePlan, val cautious: ScenarioTrajectory, val optimistic: ScenarioTrajectory)

/**
 * Atelier des futurs (PROMPT-GLM-2 §4) : projette forme, fatigue et équilibre pour
 * des plans hypothétiques, **sans jamais prédire une performance, une blessure ou un
 * « niveau »** — seulement des charges et leur équilibre, avec leurs limites.
 *
 * Interdits, rappelés dans chaque sortie : aucun destin, aucun « meilleur choix » ;
 * les futurs se comparent, ils ne se classent pas.
 */
data class FutureProjection(
    val day: LocalDate,
    val horizonWeeks: Int,
    val plans: List<PlanProjection>,
    val confidence: Confidence,
    val reasons: List<String>,
) {
    /** Résumé factuel de chaque futur, mot pour mot (sans jugement). */
    fun planLines(chronicNow: Double): List<String> = plans.flatMap { p ->
        val lastCautious = p.cautious.weekly.last()
        val lastOptimistic = p.optimistic.weekly.last()
        val horizon = French.accord(p.optimistic.weekly.size, "semaine")
        val optimisticChange = (lastOptimistic.chronic - chronicNow) / chronicNow * 100
        val cautiousChange = (lastCautious.chronic - chronicNow) / chronicNow * 100
        val weeksOver = p.optimistic.weeksOverHalf()
        buildList {
            add(
                "Avec « ${p.plan.name} », ta charge habituelle passerait de ${French.number(chronicNow)} UA à environ ${French.number(lastOptimistic.chronic)} UA en $horizon (${signed(optimisticChange)} %) si tu réalises toutes les séances prévues.",
            )
            add(
                "En version prudente (trois séances sur quatre réalisées), elle atteindrait environ ${French.number(lastCautious.chronic)} UA (${signed(cautiousChange)} %).",
            )
            if (weeksOver > 0) {
                add(
                    "Ta charge récente dépasserait de plus de la moitié ta charge habituelle ${French.accord(weeksOver, "semaine")} sur $horizonWeeks — les semaines de montée, avant que ta charge habituelle ne suive.",
                )
            } else {
                add("Ta charge récente ne dépasserait de plus de la moitié ta charge habituelle aucune de ces semaines.")
            }
        }
    }

    /** Comparaisons des futurs entre eux, par paires consécutives, sans jamais les classer. */
    fun comparisonLines(): List<String> =
        plans.zipWithNext().flatMap { (a, b) ->
            val weeksA = a.optimistic.weeksOverHalf()
            val weeksB = b.optimistic.weeksOverHalf()
            buildList {
                add(
                    "« ${a.plan.name} » mène à une charge habituelle d'environ ${French.number(a.optimistic.weekly.last().chronic)} UA ; « ${b.plan.name} », à environ ${French.number(b.optimistic.weekly.last().chronic)} UA.",
                )
                add(
                    "Avec « ${a.plan.name} », ta charge récente dépasserait de plus de la moitié ta charge habituelle ${French.accord(weeksA, "semaine")} ; avec « ${b.plan.name} », ${French.accord(weeksB, "semaine")}.",
                )
            }
        }

    private fun signed(percent: Double): String =
        (if (percent >= 0) "+" else "") + French.number(percent)
}

object Futures {
    const val MIN_HORIZON_WEEKS = 4
    const val MAX_HORIZON_WEEKS = 16

    /**
     * Positions des séances dans la semaine du plan (0 = premier jour de la semaine
     * du plan). Répartition régulière, règle du prototype : les EWMA lissent la
     * semaine, la position exacte pèse peu.
     */
    val WEEK_SPOTS: Map<Int, List<Int>> = mapOf(
        0 to emptyList(),
        1 to listOf(2),
        2 to listOf(0, 3),
        3 to listOf(0, 2, 4),
        4 to listOf(0, 1, 3, 4),
        5 to listOf(0, 1, 2, 3, 4),
        6 to listOf(0, 1, 2, 3, 4, 5),
        7 to listOf(0, 1, 2, 3, 4, 5, 6),
    )

    /**
     * Règle du scénario prudent : trois séances sur quatre réalisées — une séance
     * sur quatre sautée, vie réelle. Règle du prototype, expliquée : elle encadre
     * l'avenir avec le scénario « toutes les séances », sans annoncer de
     * probabilité (R6 : ni destin ni probabilité fabriquée).
     */
    const val CAUTIOUS_RULE = "Trois séances sur quatre réalisées (une séance sur quatre sautée)."
    const val OPTIMISTIC_RULE = "Toutes les séances du plan réalisées."

    fun project(balance: LoadBalance, moment: PhysiologyMoment, plans: List<FuturePlan>, horizonWeeks: Int): FutureProjection {
        if (horizonWeeks < MIN_HORIZON_WEEKS || horizonWeeks > MAX_HORIZON_WEEKS) {
            return FutureProjection(
                moment.day, horizonWeeks, emptyList(), Confidence.INSUFFICIENT,
                listOf("Projection inconnue : horizon de ${French.accord(horizonWeeks, "semaine")} (bornes : $MIN_HORIZON_WEEKS à $MAX_HORIZON_WEEKS)."),
            )
        }
        val chronic0 = balance.chronic
        val acute0 = balance.acute
        if (chronic0 == null || acute0 == null) {
            return FutureProjection(
                moment.day, horizonWeeks, emptyList(), Confidence.INSUFFICIENT,
                listOf("Projection inconnue : ton équilibre de charge actuel est inconnu, aucune projection n'est possible."),
            )
        }

        val projected = plans.map { plan -> PlanProjection(plan, trajectory(plan, horizonWeeks, moment.day, acute0, chronic0, cautious = true), trajectory(plan, horizonWeeks, moment.day, acute0, chronic0, cautious = false)) }

        // La confiance baisse avec l'horizon : un cran par tranche de quatre semaines
        // au-delà de quatre, sans descendre sous « basse » — une projection publiée
        // reste une projection (règle du prototype : rien ne valide ce modèle simple
        // à long terme, l'erreur d'une projection croît avec l'éloignement).
        val steps = (horizonWeeks - MIN_HORIZON_WEEKS) / 4
        var level = balance.confidence.level
        val confidenceReasons = mutableListOf<String>()
        if (steps > 0) {
            confidenceReasons.add("Projection à ${French.accord(horizonWeeks, "semaine")} : plus l'horizon s'éloigne, moins la projection est fiable.")
            repeat(steps) { if (level < ConfidenceLevel.LOW) level = lower(level) }
        }
        return FutureProjection(moment.day, horizonWeeks, projected, Confidence(level, confidenceReasons), emptyList())
    }

    private fun trajectory(
        plan: FuturePlan,
        horizonWeeks: Int,
        startDay: LocalDate,
        acute0: Double,
        chronic0: Double,
        cautious: Boolean,
    ): ScenarioTrajectory {
        var acute = acute0
        var chronic = chronic0
        var sessionIndex = 0
        val daily = mutableListOf<FuturePoint>()
        val totalDays = horizonWeeks * 7
        for (offset in 0 until totalDays) {
            val week = offset / 7
            val dayInWeek = offset % 7
            val planWeek = plan.weeks.getOrNull(week) // plan fini : plus de charge
            var load = 0.0
            if (planWeek != null && dayInWeek in WEEK_SPOTS.getValue(planWeek.sessions)) {
                sessionIndex++
                val skipped = cautious && sessionIndex % 4 == 0
                if (!skipped) load = planWeek.minutesPerSession.toDouble() * planWeek.rpe
            }
            acute = FitnessFatigue.ACUTE_LAMBDA * load + (1 - FitnessFatigue.ACUTE_LAMBDA) * acute
            chronic = FitnessFatigue.CHRONIC_LAMBDA * load + (1 - FitnessFatigue.CHRONIC_LAMBDA) * chronic
            daily += FuturePoint(week + 1, startDay.plusDays(offset + 1L), acute, chronic, dayInWeek)
        }
        return ScenarioTrajectory(if (cautious) "prudente" else "optimiste", if (cautious) CAUTIOUS_RULE else OPTIMISTIC_RULE, daily)
    }

    private fun lower(level: ConfidenceLevel): ConfidenceLevel =
        ConfidenceLevel.entries[minOf(level.ordinal + 1, ConfidenceLevel.INSUFFICIENT.ordinal)]
}
