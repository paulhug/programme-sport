package com.programmesport.physiology

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SCÉNARIO DE 12 SEMAINES SYNTHÉTIQUE (PROMPT-GLM §7), écrit en clair :
 *
 * - Semaines 1–4  (J−83 → J−57) : base installée, 3 séances/semaine de 45 min à
 *   l'effort 5 (225 UA). La charge habituelle se stabilise bien sous 225 UA ;
 *   l'équilibre oscille au rythme des séances.
 * - Semaines 5–7  (J−56 → J−36) : MONTÉE, bloc dur : 4 séances/semaine de 75 min à
 *   l'effort 7 (525 UA). Dès le vendredi de la première semaine, la charge récente
 *   dépasse la charge habituelle de plus de la moitié : recommandation « alléger »
 *   (état de santé normal : c'est la charge, pas la récupération, qui parle). À la
 *   fin de la troisième semaine, la charge habituelle a suivi : le rapport retombe,
 *   la recommandation redevient « maintenir ».
 * - Semaines 8–9   (J−35 → J−22) : DÉCHARGE, une seule séance douce de 40 min à
 *   l'effort 4 (160 UA) chaque semaine. La charge récente s'effondre sous la charge
 *   habituelle, qui garde encore le poids du bloc dur : l'équilibre devient
 *   nettement négatif.
 * - Semaines 10–12 (J−21 → J−1)  : REPRISE, 3 séances/semaine de 60 min à l'effort 5
 *   (300 UA), au-dessus de la base de départ. L'équilibre se referme sans excès :
 *   recommandation « maintenir ».
 * - Santé : nuits de 7 h 30, FC au repos 54 bpm, VFC 48 ms chaque jour, sauf la
 *   dernière nuit (réveil à J) : MAUVAISE NUIT de 5 h 40, FC au repos 59 bpm le
 *   matin J : jour « fatigué », recommandation « alléger » — cette fois pour la
 *   récupération, pas pour la charge.
 * - Santé : nuits de 7 h 30, FC au repos 54 bpm, VFC 48 ms chaque jour, sauf la
 *   dernière nuit (réveil à J) : MAUVAISE NUIT de 5 h 40, FC au repos 59 bpm le
 *   matin J : jour « fatigué », recommandation « alléger » — cette fois pour la
 *   récupération, pas pour la charge.
 *
 * Le corps ne change jamais d'avis : mêmes entrées, mêmes sorties (vérifié par la
 * façade). Santé stable ⇒ état normal pendant toute la montée : la charge seule ne
 * fait pas basculer l'état du jour ; seuls les signaux du matin le font.
 */
class TwelveWeeksScenarioTest {
    private val day = LocalDate.of(2026, 11, 7) // matin évalué (samedi)

    private fun sessions(): List<SessionLogInput> {
        val out = mutableListOf<SessionLogInput>()
        fun week(from: LocalDate, weekdays: Set<Int>, minutes: Long, rpe: Double) {
            var d = from
            while (d.dayOfWeek.value != 1) d = d.plusDays(1) // lundi suivant
            repeat(7) { w ->
                val weekStart = d.plusDays((w * 7).toLong())
                weekdays.forEach { wd ->
                    val s = weekStart.plusDays((wd - 1).toLong())
                    if (!s.isAfter(day.minusDays(1))) out += SessionLogInput("s-$s", s, minutes * 60, rpe)
                }
            }
        }
        // Semaines 1–4 : base.
        week(day.minusDays(84), setOf(1, 3, 5), 45, 5.0)
        // Semaines 5–7 : montée, bloc dur.
        week(day.minusDays(56), setOf(1, 2, 4, 5), 75, 7.0)
        // Semaines 8–9 : décharge (une séance douce par semaine).
        week(day.minusDays(35), setOf(4), 40, 4.0)
        week(day.minusDays(28), setOf(4), 40, 4.0)
        // Semaines 10–12 : reprise.
        week(day.minusDays(21), setOf(1, 3, 5), 60, 5.0)
        return out
    }

    private fun health(badLastNight: Boolean = true): PhysiologyInputs {
        val rhr = (1..85L).map { RestingHrInput(day.minusDays(it), 54.0) } +
            RestingHrInput(day, if (badLastNight) 59.0 else 54.0)
        val hrv = (1..85L).map { HrvInput(day.minusDays(it), 48.0) } + HrvInput(day, if (badLastNight) 34.0 else 48.0)
        val nights = (1..85L).map { SleepNightInput(day.minusDays(it), 7L * 3600 + 30 * 60) } +
            SleepNightInput(day, if (badLastNight) 5L * 3600 + 40 * 60 else 7L * 3600 + 30 * 60)
        return PhysiologyInputs(sessions(), nights, rhr, hrv)
    }

    @Test
    fun week4BaseIsEstablishedAndBalanced() {
        // Fin de la semaine 4 : la base est installée. La charge habituelle est la
        // moyenne lissée des journées (3×300 UA/semaine), pas la charge d'une séance ;
        // l'équilibre oscille au rythme des séances, négatif un lundi matin (week-end
        // sans séance), positif après une séance — toujours dans une bande étroite.
        val inputs = health()
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day.minusDays(54)))
        val balance = evaluation.balance
        assertTrue("chronique établie (${balance.chronic})", balance.chronic != null)
        assertTrue("chronique sous la charge de séance (${balance.chronic})", balance.chronic!! < 225.0)
        assertTrue("équilibre dans la bande de régime (${balance.difference})", kotlin.math.abs(balance.difference!!) < 100.0)
        assertEquals(RecoveryLabel.NORMAL, evaluation.recovery.state)
        assertEquals(AdviceLabel.MAINTAIN, evaluation.advice.label)
        // Quatre semaines d'historique seulement : la confiance plafonne à moyenne
        // (METHODES.md §5 : l'historique de 42 jours n'est pas encore complet).
        assertEquals(ConfidenceLevel.MEDIUM, evaluation.confidence.level)
    }

    @Test
    fun firstClimbWeekTriggersLightenOnLoadAlone() {
        // Vendredi matin de la première semaine du bloc dur : quatre séances dures
        // en cinq jours contre une base légère — la charge récente dépasse déjà la
        // charge habituelle de plus de la moitié. Recommandation « alléger », alors
        // que l'état du jour reste normal : c'est la charge qui parle, pas la
        // récupération.
        val inputs = health()
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day.minusDays(50)))
        val balance = evaluation.balance
        assertTrue("montée rapide (${balance.relative})", balance.relative!! > 0.5)
        assertEquals(RecoveryLabel.NORMAL, evaluation.recovery.state)
        assertEquals(AdviceLabel.LIGHTEN, evaluation.advice.label)
        assertTrue(evaluation.advice.reasons.first().contains("dépasse de plus de la moitié ton niveau habituel"))
    }

    @Test
    fun thirdClimbWeekChronicCatchesUpAndAdviceReturnsToMaintain() {
        // Fin de la troisième semaine du bloc dur : la charge habituelle a suivi
        // (l'EWMA chronique a glissé vers le haut), le rapport retombe sous le seuil
        // de montée rapide, la recommandation redevient « maintenir ». Le corps
        // s'est adapté au nouveau rythme au sens du modèle.
        val inputs = health()
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day.minusDays(36)))
        val balance = evaluation.balance
        assertTrue("équilibre toujours positif (${balance.difference})", balance.difference!! > 0)
        assertTrue("rapport retombé sous le seuil (${balance.relative})", balance.relative!! < 0.5)
        assertEquals(AdviceLabel.MAINTAIN, evaluation.advice.label)
    }

    @Test
    fun twoLightWeeksFlipTheBalanceNegative() {
        // Fin de la décharge (deux semaines à une séance douce) : la charge récente
        // s'effondre sous la charge habituelle, qui garde encore le poids du bloc
        // dur. L'équilibre devient nettement négatif : c'est la décharge qui parle.
        val inputs = health()
        val afterClimb = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day.minusDays(36))).balance
        val afterLight = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day.minusDays(19))).balance
        assertTrue("recul net (${afterLight.difference} vs ${afterClimb.difference})",
            afterLight.difference!! < afterClimb.difference!! - 50.0)
        assertTrue("équilibre négatif (${afterLight.difference})", afterLight.difference!! < 0)
    }

    @Test
    fun resumedWeeksKeepAModerateBalanceAndMaintain() {
        // Trois semaines de reprise : l'équilibre se referme sans excès dans un sens
        // ou dans l'autre, la recommandation reste « maintenir ».
        val inputs = health()
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day.minusDays(7)))
        val balance = evaluation.balance
        assertTrue("sans excès (${balance.difference})", kotlin.math.abs(balance.difference!!) < 200.0)
        assertTrue("sans montée rapide (${balance.relative})", balance.relative!! < 0.5)
        assertEquals(AdviceLabel.MAINTAIN, evaluation.advice.label)
    }

    @Test
    fun badNightAndHighMorningPulseMakeTiredAndLighten() {
        // Dernière nuit : 5 h 40 (−1 h 50 par rapport à l'habitude) et FC au repos
        // 59 bpm (+5) : deux signaux défavorables → état fatigué → alléger.
        // La VFC, à 34 ms contre 48 en moyenne, est le troisième témoin du même sens.
        val evaluation = PhysiologyTwin.evaluate(health(badLastNight = true), PhysiologyMoment(day))
        assertEquals(RecoveryLabel.TIRED, evaluation.recovery.state)
        assertEquals(AdviceLabel.LIGHTEN, evaluation.advice.label)
        assertTrue(evaluation.advice.reasons.first().contains("allège la séance : ton état de récupération est fatigué"))
        assertTrue(evaluation.recovery.reasons.any { it == "Ta nuit a été courte : 5 h 40, contre 7 h 30 en moyenne." })
        assertTrue(evaluation.recovery.reasons.any { it.startsWith("Ta fréquence au repos : 59 bpm, contre 54 en moyenne") })
        assertTrue(evaluation.recovery.reasons.any { it.startsWith("Ta variabilité cardiaque : 34 ms, contre 48 en moyenne") })
        assertEquals(ConfidenceLevel.HIGH, evaluation.confidence.level)
    }

    @Test
    fun sameScenarioWithoutTheBadNightStaysNormal() {
        // Même entraînement, nuit et mesures normales : jour normal, recommandation
        // « maintenir » — la mauvaise nuit était bien la cause du « fatigué ».
        val evaluation = PhysiologyTwin.evaluate(health(badLastNight = false), PhysiologyMoment(day))
        assertEquals(RecoveryLabel.NORMAL, evaluation.recovery.state)
        assertEquals(AdviceLabel.MAINTAIN, evaluation.advice.label)
    }

    @Test
    fun scenarioIsDeterministicFromStartToEnd() {
        val a = PhysiologyTwin.evaluate(health(), PhysiologyMoment(day))
        val b = PhysiologyTwin.evaluate(health(), PhysiologyMoment(day))
        assertEquals(a, b)
    }
}
