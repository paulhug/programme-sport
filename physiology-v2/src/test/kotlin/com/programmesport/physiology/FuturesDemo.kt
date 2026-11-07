package com.programmesport.physiology

import java.time.LocalDate

/**
 * Les trois comparaisons de futurs de programme-sport-v2/jumeau/FUTURS.md. La démo
 * imprime ce que l'atelier sort, mot pour mot ; FuturesLockTest verrouille les
 * phrases. Point de départ : un entraînement régulier établi.
 */
object FuturesDemo {
    val day = LocalDate.of(2026, 11, 7)

    /** Habitude établie : 3 séances de 60 min à l'effort 5 ≈ 129 UA de moyenne journalière. */
    fun balance(): LoadBalance =
        LoadBalance(
            day, day.minusDays(1), 129.0, 129.0, 0.0, 0.0,
            Confidence(ConfidenceLevel.HIGH, emptyList()), emptyList(), emptyList(), emptyList(),
        )

    fun comparisonOne(): FutureProjection =
        Futures.project(
            balance(), PhysiologyMoment(day),
            listOf(
                FuturePlan.weekly("3 séances par semaine", 8, 3, 60, 5.0),
                FuturePlan.weekly("4 séances par semaine", 8, 4, 60, 5.0),
            ),
            8,
        )

    fun comparisonTwo(): FutureProjection =
        Futures.project(
            balance(), PhysiologyMoment(day),
            listOf(
                FuturePlan.weekly("bloc dur sans allègement", 12, 4, 75, 7.0),
                FuturePlan.withLightWeekEvery("bloc dur avec une semaine allégée sur quatre", 12, 4, 75, 7.0, 4, PlanWeek(2, 40, 4.0)),
            ),
            12,
        )

    fun comparisonThree(): FutureProjection =
        Futures.project(
            balance(), PhysiologyMoment(day),
            listOf(
                FuturePlan.withPauseFirst("arrêt de deux semaines puis reprise", 2, 6, 3, 60, 5.0),
                FuturePlan.weekly("3 séances par semaine sans arrêt", 8, 3, 60, 5.0),
            ),
            8,
        )

    private fun print(title: String, projection: FutureProjection) {
        println("=== $title ===")
        println("Confiance : " + when (projection.confidence.level) {
            ConfidenceLevel.HIGH -> "haute"
            ConfidenceLevel.MEDIUM -> "moyenne"
            ConfidenceLevel.LOW -> "basse"
            ConfidenceLevel.INSUFFICIENT -> "insuffisante"
        })
        projection.confidence.reasons.forEach { println("  - $it") }
        projection.planLines(129.0).forEach { println("  $it") }
        println("  Comparaison :")
        projection.comparisonLines().forEach { println("    $it") }
        println()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        println("Départ : charge habituelle 129 UA (3 séances de 60 min à l'effort 5 par semaine, équilibre connu, confiance haute).")
        println()
        print("COMPARAISON 1 — trois ou quatre séances par semaine, 8 semaines", comparisonOne())
        print("COMPARAISON 2 — bloc dur, avec ou sans semaine allégée, 12 semaines", comparisonTwo())
        print("COMPARAISON 3 — arrêt de deux semaines ou continuation, 8 semaines", comparisonThree())
    }
}
