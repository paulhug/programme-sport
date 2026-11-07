package com.programmesport.physiology

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * EWMA aiguë/chronique (METHODES.md §2). Les séries sont des paliers constants : après
 * un palier à C initialisé à C, puis n jours à D, l'EWMA vaut exactement
 * D − (D − C)·(1 − λ)^n (récurrence téléscopée) — c'est cette formule fermée, justifiée
 * à la main, qui fixe les valeurs attendues.
 */
class FitnessFatigueTest {
    private val start = LocalDate.of(2026, 9, 1)

    /** Une séance de `minutes` à `rpe` chaque jour de [from, to] inclus. */
    private fun plateau(from: LocalDate, days: Int, minutes: Long, rpe: Double): List<SessionLogInput> =
        (0 until days).map { i ->
            val day = from.plusDays(i.toLong())
            SessionLogInput("s-$day", day, minutes * 60, rpe)
        }

    private fun sessionsAt(minutes: Long, rpe: Double, day: LocalDate) = SessionLogInput("s-$day", day, minutes * 60, rpe)

    private fun evaluate(sessions: List<SessionLogInput>, on: LocalDate, dataDays: Set<LocalDate>? = null) =
        FitnessFatigue.evaluate(
            TrainingLoad.dailyLoads(sessions),
            dataDays ?: TrainingLoad.dailyLoads(sessions).keys,
            PhysiologyMoment(on),
        )

    @Test
    fun constantLoadKeepsAcuteEqualChronic() {
        // 60 jours à 360 UA : EWMA initialisée à 360, reste 360 aux deux constantes.
        val balance = evaluate(plateau(start, 60, 60, 6.0), start.plusDays(60))
        assertEquals(360.0, balance.chronic!!, 1e-9)
        assertEquals(360.0, balance.acute!!, 1e-9)
        assertEquals(0.0, balance.difference!!, 1e-9)
        assertEquals(0.0, balance.relative!!, 1e-9)
        assertEquals(ConfidenceLevel.HIGH, balance.confidence.level)
    }

    @Test
    fun risingWeekPushesAcuteAboveChronic() {
        // 35 jours à 300 UA puis 7 jours à 400 UA :
        //   aigu    = 400 − 100·0,75^7      = 386,651611…
        //   chronique = 400 − 100·(41/43)^7 = 328,348…
        val sessions = plateau(start, 35, 60, 5.0) + plateau(start.plusDays(35), 7, 100, 4.0)
        val balance = evaluate(sessions, start.plusDays(42))
        val expectedAcute = 400.0 - 100.0 * Math.pow(0.75, 7.0)
        val expectedChronic = 400.0 - 100.0 * Math.pow(41.0 / 43.0, 7.0)
        assertEquals(expectedAcute, balance.acute!!, 1e-9)
        assertEquals(expectedChronic, balance.chronic!!, 1e-9)
        assertTrue(balance.difference!! > 50.0)
        assertTrue(balance.relative!! in 0.15..0.20)
        assertTrue(balance.reasons.any { it.startsWith("Ta charge récente dépasse de") })
    }

    @Test
    fun lightWeekPullsAcuteBelowChronic() {
        // 35 jours à 300 UA puis 7 jours allégés à 100 UA : l'aiguë passe sous la chronique.
        val sessions = plateau(start, 35, 60, 5.0) + plateau(start.plusDays(35), 7, 20, 5.0)
        val balance = evaluate(sessions, start.plusDays(42))
        val expectedAcute = 100.0 + 200.0 * Math.pow(0.75, 7.0)
        val expectedChronic = 100.0 + 200.0 * Math.pow(41.0 / 43.0, 7.0)
        assertEquals(expectedAcute, balance.acute!!, 1e-9)
        assertEquals(expectedChronic, balance.chronic!!, 1e-9)
        assertTrue(balance.difference!! < 0)
        assertTrue(balance.relative!! in -0.55..-0.40)
        assertTrue(balance.reasons.any { it.contains("sous ton niveau habituel") })
    }

    @Test
    fun singleSessionPublishesAcuteOnly() {
        // Une seule séance, hier : la charge récente existe, aucun niveau habituel.
        val day = LocalDate.of(2026, 11, 6)
        val balance = evaluate(listOf(sessionsAt(60, 6.0, day)), day.plusDays(1))
        assertEquals(360.0, balance.acute!!, 1e-9)
        assertNull(balance.chronic)
        assertNull(balance.difference)
        assertNull(balance.relative)
        assertEquals(ConfidenceLevel.LOW, balance.confidence.level)
        assertTrue(balance.reasons.any { it.contains("Pas encore de niveau habituel") })
        assertTrue(balance.missing.any { it.contains("Seulement 1 séance à charge connue") })
    }

    @Test
    fun emptyJournalLeavesEverythingUnknown() {
        val balance = evaluate(emptyList(), start)
        assertNull(balance.acute)
        assertNull(balance.chronic)
        assertNull(balance.difference)
        assertEquals(ConfidenceLevel.INSUFFICIENT, balance.confidence.level)
        assertTrue(balance.reasons.single().contains("aucune séance"))
    }

    @Test
    fun staleJournalAfterFourWeeksIsUnknown() {
        // 40 jours de séances puis 29 jours de silence : la dernière impulsion est
        // éteinte (demi-vie de l'EWMA chronique ≈ 29 jours).
        val sessions = plateau(start, 40, 60, 5.0)
        val balance = evaluate(sessions, start.plusDays(40 + 29))
        assertEquals(ConfidenceLevel.INSUFFICIENT, balance.confidence.level)
        assertNull(balance.acute)
        assertNull(balance.chronic)
        assertTrue(balance.reasons.any { it.contains("pas de séance réalisée depuis 29 jours") })
    }

    @Test
    fun shortHistoryKeepsChronicUnknownButAcutePublished() {
        // 20 jours de séances : historique insuffisant pour un niveau habituel.
        val sessions = plateau(start, 20, 60, 5.0)
        val balance = evaluate(sessions, start.plusDays(20))
        assertNull(balance.chronic)
        assertNotNull(balance.acute)
        assertTrue(balance.missing.any { it.contains("20 jours d'historique") })
    }

    @Test
    fun unknownLoadDaysReduceConfidence() {
        // 42 jours de séances dont 2 sans effort ressenti : la charge de ces jours est
        // inconnue, la confiance descend d'un cran et le dit.
        val sessions = plateau(start, 42, 60, 5.0).toMutableList()
        val d1 = start.plusDays(10)
        val d2 = start.plusDays(20)
        sessions.removeAll { it.day == d1 || it.day == d2 }
        sessions += SessionLogInput("unk1", d1, 3600, null)
        sessions += SessionLogInput("unk2", d2, 3600, null)
        val balance = evaluate(sessions, start.plusDays(42))
        assertEquals(ConfidenceLevel.MEDIUM, balance.confidence.level)
        assertTrue(balance.confidence.reasons.any { it.contains("2 jours avec séance à charge inconnue") })
    }

    @Test
    fun twoWeekDataHoleIsNamedAndReducesConfidence() {
        // 46 jours de séances, un trou de 14 jours sans séance NI mesure Santé au
        // milieu : le calcul continue, la confiance descend et le trou est cité.
        val sessions = plateau(start, 16, 60, 5.0) + plateau(start.plusDays(30), 16, 60, 5.0)
        val dataDays = TrainingLoad.dailyLoads(sessions).keys.toSet()
        val balance = evaluate(sessions, start.plusDays(46), dataDays)
        assertNotNull(balance.chronic)
        assertEquals(ConfidenceLevel.MEDIUM, balance.confidence.level)
        assertTrue(balance.confidence.reasons.any { it.contains("Trou de 14 jours sans aucune donnée") })
    }

    @Test
    fun relativeHiddenWhenChronicTooLow() {
        // Volume habituel très faible (charge 20 UA/jour) : le ratio ne veut rien
        // dire (Impellizzeri 2020) ; seule la différence en UA est publiée.
        val sessions = plateau(start, 60, 10, 2.0)
        val balance = evaluate(sessions, start.plusDays(60))
        assertEquals(20.0, balance.chronic!!, 1e-9)
        assertNull(balance.relative)
        assertNotNull(balance.difference)
    }

    @Test
    fun acuteIncludesYesterdayButNotToday() {
        // La lecture est du matin : une séance aujourd'hui ne compte pas encore,
        // une séance d'hier compte.
        val today = LocalDate.of(2026, 11, 7)
        val balance = evaluate(listOf(sessionsAt(60, 6.0, today)), today)
        assertNull(balance.acute) // journal sans aucune séance passée : rien de publié
        assertEquals(ConfidenceLevel.INSUFFICIENT, balance.confidence.level)
    }
}
