package com.programmesport.physiology

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Atelier des futurs (PROMPT-GLM-2 §4). Les projections reprennent exactement les
 * EWMA de METHODES.md §2 : un plan constant converge vers sa moyenne journalière
 * (charge de semaine ÷ 7), le scénario prudent en réalise trois quarts.
 */
class FuturesTest {
    private val day = LocalDate.of(2026, 11, 7)

    /** Équilibre établi : aiguë = chronique = 206 UA, confiance haute. */
    private fun establishedBalance(chronic: Double = 206.0): LoadBalance =
        LoadBalance(
            day, day.minusDays(1), chronic, chronic, 0.0, 0.0,
            Confidence(ConfidenceLevel.HIGH, emptyList()), emptyList(), emptyList(), emptyList(),
        )

    @Test
    fun constantPlanConvergesToItsDailyAverage() {
        // 4 séances de 60 min à l'effort 6 par semaine : 1440 UA / 7 ≈ 205,7 UA par
        // jour. Parti de 100 UA, l'EWMA chronique converge vers la moyenne journalière
        // en 16 semaines ; le point hebdomadaire tombe le matin du dernier jour de
        // la semaine du plan, après deux jours sans séance : il oscille un peu sous
        // la moyenne (ondulation ≈ ×(41/43)² ≈ 0,955).
        val plan = FuturePlan.weekly("4 séances par semaine", 16, 4, 60, 6.0)
        val projection = Futures.project(establishedBalance(100.0), PhysiologyMoment(day), listOf(plan), 16)
        val trajectory = projection.plans.single().optimistic
        val last = trajectory.weekly.last()
        assertTrue("chronique convergée (${last.chronic})", last.chronic in 190.0..211.0)
        // L'aiguë oscille au rythme des séances : haute juste après (≈ 300), basse
        // au creux de deux jours sans séance (≈ 145).
        assertTrue("aiguë haute après séance (${trajectory.daily.maxOf { it.acute }})", trajectory.daily.maxOf { it.acute } in 200.0..270.0)
        assertTrue("aiguë basse au creux (${trajectory.daily.minOf { it.acute }})", trajectory.daily.minOf { it.acute } in 110.0..175.0)
    }

    @Test
    fun cautiousScenarioRealizesThreeQuarters() {
        // Une séance sur quatre sautée : la moyenne prudente vaut les trois quarts
        // de la moyenne du plan (1440 × 3/4 / 7 ≈ 154 UA/j).
        val plan = FuturePlan.weekly("4 séances par semaine", 16, 4, 60, 6.0)
        val projection = Futures.project(establishedBalance(), PhysiologyMoment(day), listOf(plan), 16)
        val p = projection.plans.single()
        val optimistic = p.optimistic.weekly.last().chronic
        val cautious = p.cautious.weekly.last().chronic
        assertTrue(cautious < optimistic)
        assertTrue("ratio prudent/optimiste ≈ 0,75 (${cautious / optimistic})", cautious / optimistic in 0.70..0.80)
        assertEquals("Trois séances sur quatre réalisées (une séance sur quatre sautée).", p.cautious.rule)
    }

    @Test
    fun risingPlanGoesOverHalfAboveHabitualAndSaysIt() {
        // Habitude légère (96 UA) puis bloc dur : 4 séances de 75 min à l'effort 7
        // (2100 UA/sem) : la charge récente dépasse la moitié de l'habitude les
        // premières semaines, avant que la charge habituelle ne suive — et le texte
        // le dit sans le juger.
        val plan = FuturePlan.weekly("bloc dur", 8, 4, 75, 7.0)
        val projection = Futures.project(establishedBalance(96.0), PhysiologyMoment(day), listOf(plan), 8)
        val weeksOver = projection.plans.single().optimistic.weeksOverHalf()
        assertTrue("semaines au-dessus de +50 % ($weeksOver)", weeksOver in 1..5)
        val lines = projection.planLines(96.0)
        assertTrue(lines.any { it.startsWith("Ta charge récente dépasserait de plus de la moitié ta charge habituelle") })
    }

    @Test
    fun lightWeekEveryFourthWeekFlattensTheRiseButBounces() {
        // Même bloc dur, une semaine allégée sur quatre (2 × 40 min à l'effort 4).
        // Le modèle montre un arbitrage, pas une hiérarchie : la charge habituelle
        // finale est nettement plus basse (190 contre 282 UA), mais les semaines
        // allégées creusent l'habitude et chaque reprise rebondit au-dessus : 5
        // semaines au-dessus de +50 % contre 3 sans allègement. Valeurs fixées par
        // le modèle EWMA (Murray 2017) ; l'atelier les montre toutes les deux.
        val hard = FuturePlan.weekly("bloc dur", 12, 4, 75, 7.0)
        val relieved = FuturePlan.withLightWeekEvery("bloc dur allégé", 12, 4, 75, 7.0, 4, PlanWeek(2, 40, 4.0))
        val projection = Futures.project(establishedBalance(96.0), PhysiologyMoment(day), listOf(hard, relieved), 12)
        val (hardP, relievedP) = projection.plans
        assertTrue(relievedP.optimistic.weekly.last().chronic < hardP.optimistic.weekly.last().chronic)
        assertTrue(relievedP.optimistic.weekly.last().chronic in 180.0..200.0)
        assertTrue(hardP.optimistic.weekly.last().chronic in 270.0..295.0)
        assertEquals(3, hardP.optimistic.weeksOverHalf())
        assertEquals(5, relievedP.optimistic.weeksOverHalf())
        // La comparaison porte les deux comptes, sans classer les futurs.
        val comparison = projection.comparisonLines()
        assertTrue(comparison[1].contains("3 semaines") && comparison[1].contains("5 semaines"))
    }

    @Test
    fun twoWeekPausePullsAcuteBelowChronic() {
        // Arrêt de deux semaines puis reprise : au creux (fin de l'arrêt), la charge
        // récente passe sous la charge habituelle.
        val plan = FuturePlan.withPauseFirst("arrêt puis reprise", 2, 8, 3, 60, 5.0)
        val projection = Futures.project(establishedBalance(), PhysiologyMoment(day), listOf(plan), 8)
        val bottom = projection.plans.single().optimistic.weekly[1] // fin de la semaine 2 (arrêt)
        assertTrue("aiguë sous la chronique (${bottom.acute} vs ${bottom.chronic})", bottom.difference < 0)
    }

    @Test
    fun confidenceDropsWithHorizonButStaysPublishable() {
        val plan = FuturePlan.weekly("3 séances par semaine", 16, 3, 60, 5.0)
        assertEquals(ConfidenceLevel.HIGH, Futures.project(establishedBalance(), PhysiologyMoment(day), listOf(plan), 4).confidence.level)
        assertEquals(ConfidenceLevel.MEDIUM, Futures.project(establishedBalance(), PhysiologyMoment(day), listOf(plan), 8).confidence.level)
        assertEquals(ConfidenceLevel.LOW, Futures.project(establishedBalance(), PhysiologyMoment(day), listOf(plan), 12).confidence.level)
        val far = Futures.project(establishedBalance(), PhysiologyMoment(day), listOf(plan), 16)
        assertEquals(ConfidenceLevel.LOW, far.confidence.level)
        assertTrue(far.confidence.reasons.single().contains("plus l'horizon s'éloigne"))
        assertTrue(far.plans.isNotEmpty()) // une projection publiée reste publiée
    }

    @Test
    fun horizonOutsideBoundsIsRefused() {
        for (weeks in listOf(3, 17)) {
            val projection = Futures.project(establishedBalance(), PhysiologyMoment(day), listOf(FuturePlan.weekly("p", weeks, 3, 60, 5.0)), weeks)
            assertEquals(ConfidenceLevel.INSUFFICIENT, projection.confidence.level)
            assertTrue(projection.plans.isEmpty())
            assertTrue(projection.reasons.single().contains("horizon de"))
        }
    }

    @Test
    fun unknownBalanceRefusesAnyProjection() {
        val unknown = LoadBalance(
            day, null, null, null, null, null,
            Confidence.INSUFFICIENT, emptyList(), emptyList(), listOf("Aucune séance réalisée dans le journal."),
        )
        val projection = Futures.project(unknown, PhysiologyMoment(day), listOf(FuturePlan.weekly("3 séances", 8, 3, 60, 5.0)), 8)
        assertEquals(ConfidenceLevel.INSUFFICIENT, projection.confidence.level)
        assertTrue(projection.plans.isEmpty())
        assertTrue(projection.reasons.single().contains("aucune projection n'est possible"))
    }

    @Test
    fun comparisonLinesCompareWithoutRanking() {
        val three = FuturePlan.weekly("3 séances par semaine", 8, 3, 60, 5.0)
        val four = FuturePlan.weekly("4 séances par semaine", 8, 4, 60, 6.0)
        val projection = Futures.project(establishedBalance(), PhysiologyMoment(day), listOf(three, four), 8)
        val comparison = projection.comparisonLines()
        assertEquals(2, comparison.size)
        assertTrue(comparison[0].startsWith("« 3 séances par semaine » mène à une charge habituelle d'environ"))
        assertTrue(comparison[0].contains("« 4 séances par semaine », à environ"))
        assertTrue(comparison[1].startsWith("Avec « 3 séances par semaine », ta charge récente dépasserait"))
        // Aucun mot de classement.
        assertTrue(comparison.none { it.contains("meilleur") || it.contains("préfère") || it.contains("conseille") })
    }

    @Test
    fun projectionIsDeterministic() {
        val plans = listOf(FuturePlan.weekly("3 séances", 8, 3, 60, 5.0))
        val a = Futures.project(establishedBalance(), PhysiologyMoment(day), plans, 8)
        val b = Futures.project(establishedBalance(), PhysiologyMoment(day), plans, 8)
        assertEquals(a, b)
    }
}
