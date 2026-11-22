package com.programmesport.cerveau

import com.programmesport.ActivityState
import com.programmesport.EpistemicNature
import com.programmesport.EvidenceStatus
import com.programmesport.ReviewState
import com.programmesport.cerveau.CoachingFixtures.ATLAS
import com.programmesport.cerveau.CoachingFixtures.DAY
import com.programmesport.cerveau.CoachingFixtures.HOUR
import com.programmesport.cerveau.CoachingFixtures.NOW
import com.programmesport.cerveau.CoachingFixtures.UTC
import com.programmesport.cerveau.CoachingFixtures.outing
import com.programmesport.cerveau.CoachingFixtures.regular
import com.programmesport.cerveau.CoachingFixtures.session
import com.programmesport.cerveau.CoachingFixtures.step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionalLoadModelTest {
    private fun ledger(vararg a: com.programmesport.Activity, now: Long = NOW) = RegionalLoadModel.ledger(a.toList(), ATLAS, now, UTC)
    private fun state(ledger: LoadLedger, region: String, at: Long = ledger.now) = RegionalLoadModel.state(ledger, ATLAS, region, at)

    @Test fun `une serie dure sur un muscle principal vaut une unite`() {
        assertEquals(1.0, RegionalLoadModel.phi(9.0), 1e-9)
        assertEquals(0.5, RegionalLoadModel.phi(6.0), 1e-9)
        assertEquals(1.15, RegionalLoadModel.phi(10.0), 1e-9)
        assertEquals(0.15, RegionalLoadModel.phi(1.0), 1e-9)
        val l = ledger(session("a", NOW - HOUR, "squat", 4, rpe = 9.0))
        assertEquals(4.0, l.of("thigh_front").single().dose.mid, 1e-9)
        assertEquals(2.0, l.of("glute").single().dose.mid, 1e-9)
        assertEquals(1.0, l.of("lower_back").single().dose.mid, 1e-9)
        assertTrue(l.of("chest").isEmpty())
    }

    @Test fun `la fatigue locale perd la moitie en 36 heures et les trois quarts en 72`() {
        val l = ledger(session("a", NOW, "squat", 4, rpe = 9.0), now = NOW + 10 * DAY)
        assertEquals(4.0, state(l, "thigh_front", NOW).acute.mid, 1e-9)
        assertEquals(2.0, state(l, "thigh_front", NOW + 36 * HOUR).acute.mid, 1e-9)
        assertEquals(1.0, state(l, "thigh_front", NOW + 72 * HOUR).acute.mid, 1e-9)
    }

    @Test fun `une region passe de chargee a en recuperation puis disponible`() {
        val l = ledger(*regular("squat", 6, weeks = 8, everyDays = 4, lastDaysAgo = 0).toTypedArray(), now = NOW + 10 * DAY)
        assertEquals(Recovery.CHARGEE, state(l, "thigh_front", NOW + 12 * HOUR).recovery)
        assertEquals(Recovery.EN_RECUPERATION, state(l, "thigh_front", NOW + 60 * HOUR).recovery)
        assertEquals(Recovery.DISPONIBLE, state(l, "thigh_front", NOW + 6 * DAY).recovery)
        assertTrue(RegionalLoadModel.hoursUntilAvailable(state(l, "thigh_front", NOW + 12 * HOUR)) > 0.0)
        assertEquals(0.0, RegionalLoadModel.hoursUntilAvailable(state(l, "thigh_front", NOW + 6 * DAY)), 0.0)
    }

    @Test fun `une charge reguliere donne un rapport proche de un meme sur un journal jeune`() {
        val old = state(ledger(*regular("squat", 6, weeks = 20, everyDays = 2, lastDaysAgo = 1).toTypedArray()), "thigh_front")
        assertEquals(1.0, old.ratio!!, 0.2)
        assertEquals(LoadTrend.HABITUELLE, old.trend)
        assertEquals(EvidenceStatus.TENDANCE_CONDITIONNELLE, old.status)
        // Quatre semaines seulement : sans correction du démarrage, le rapport dépasserait 1,5.
        val young = state(ledger(*regular("squat", 6, weeks = 4, everyDays = 2, lastDaysAgo = 1).toTypedArray()), "thigh_front")
        assertEquals(1.0, young.ratio!!, 0.3)
        assertEquals(LoadTrend.HABITUELLE, young.trend)
    }

    @Test fun `une semaine triple apres des semaines calmes est une pointe`() {
        val calm = regular("squat", 4, weeks = 10, everyDays = 7, lastDaysAgo = 8)
        val burst = (0..5).map { session("burst-$it", NOW - it * DAY - HOUR, "squat", 8) }
        val s = state(ledger(*(calm + burst).toTypedArray()), "thigh_front")
        assertTrue("rapport ${s.ratio}", s.ratio!! > RegionalLoadModel.RATIO_SPIKE)
        assertEquals(LoadTrend.POINTE, s.trend)
    }

    @Test fun `donnees rares - le niveau de preuve le dit et la tendance reste inconnue`() {
        val empty = state(ledger(), "thigh_front")
        assertEquals(EvidenceStatus.INSUFFISANT, empty.status)
        assertEquals(LoadTrend.INCONNUE, empty.trend)
        assertNull(empty.ratio)
        assertEquals(Recovery.DISPONIBLE, empty.recovery)
        assertTrue(empty.sources.isEmpty())
        assertTrue(empty.limits.any { "Aucune séance" in it })
        assertEquals(EpistemicNature.ESTIMATION, empty.nature)

        val one = state(ledger(session("a", NOW - 2 * DAY, "squat", 4)), "thigh_front")
        assertEquals(EvidenceStatus.INSUFFISANT, one.status)
        assertTrue(one.typicalSessionIsPrior)
        assertEquals(RegionalLoadModel.PRIOR_SESSION_UA, one.typicalSession, 0.0)
        assertEquals(listOf("a"), one.sources.map { it.id })

        val four = state(ledger(*regular("squat", 4, weeks = 4, everyDays = 9).toTypedArray()), "thigh_front")
        assertEquals(EvidenceStatus.HYPOTHESE, four.status)
    }

    @Test fun `un effort non renseigne elargit l intervalle sans devenir une valeur sure`() {
        val known = ledger(session("a", NOW - HOUR, "squat", 4, rpe = 8.0)).of("thigh_front").single()
        assertEquals(known.dose.low, known.dose.high, 0.0)
        assertEquals(0, known.unknownEffortSets)
        val unknown = ledger(session("a", NOW - HOUR, "squat", 4, rpe = null)).of("thigh_front").single()
        assertEquals(4, unknown.unknownEffortSets)
        assertEquals(4 * RegionalLoadModel.PHI_LOW, unknown.dose.low, 1e-9)
        assertEquals(4 * RegionalLoadModel.PHI_DEFAULT, unknown.dose.mid, 1e-9)
        assertEquals(4 * RegionalLoadModel.PHI_HIGH, unknown.dose.high, 1e-9)
        val s = state(ledger(session("a", NOW - HOUR, "squat", 4, rpe = null)), "thigh_front")
        assertTrue(s.acute.low < s.acute.mid && s.acute.mid < s.acute.high)
        assertTrue(s.limits.any { "sans effort renseigné" in it })
    }

    @Test fun `l effort habituel de la personne remplace le defaut quand il est connu`() {
        val easy = regular("squat", 4, weeks = 3, rpe = 6.0)
        val l = ledger(*(easy + session("x", NOW - HOUR, "squat", 2, rpe = null)).toTypedArray())
        assertFalse(l.habitualPhiIsDefault)
        assertEquals(0.5, l.habitualPhi, 1e-9)
        assertEquals(2 * 0.5, l.of("thigh_front").last().dose.mid, 1e-9)
        // Une série sans effort d'une étape dure est comptée à RPE 9 au moins.
        val hard = session("y", NOW - HOUR, "squat", 2, rpe = null, targets = listOf(step("s-squat", "squat", 2, hard = true)))
        assertEquals(2 * 1.0, ledger(*(easy + hard).toTypedArray()).of("thigh_front").last().dose.mid, 1e-9)
    }

    @Test fun `une seance arretee pese ses series realisees et jamais plus que la seance terminee`() {
        val full = ledger(session("a", NOW - HOUR, "squat", 5, planned = 5)).of("thigh_front").single()
        val stopped = ledger(session("a", NOW - HOUR, "squat", 2, state = ActivityState.PARTIAL, planned = 5)).of("thigh_front").single()
        assertTrue(stopped.partial)
        assertEquals(2, stopped.realizedSets)
        assertEquals(5, stopped.plannedSets)
        assertEquals(full.dose.mid * 2 / 5, stopped.dose.mid, 1e-9)
        // Abandonnée sans série : rien.
        assertTrue(ledger(session("a", NOW - HOUR, "squat", 0, state = ActivityState.ABANDONED, planned = 5)).exposures.isEmpty())
    }

    @Test fun `le futur les doublons et les activites a revoir n entrent pas`() {
        val a = session("a", NOW - DAY, "squat", 4)
        val l = ledger(a, a.copy(), session("futur", NOW + DAY, "squat", 4), session("revoir", NOW - DAY, "squat", 4).copy(reviewState = ReviewState.TO_REVIEW),
            session("conflit", NOW - DAY, "squat", 4).copy(conflicts = mapOf("duration" to listOf(1.0, 2.0))),
            session("prevue", NOW - DAY, "squat", 4, state = ActivityState.PLANNED))
        assertEquals(setOf("a"), l.exposures.map { it.activityId }.toSet())
    }

    @Test fun `une sortie sans serie est dosee par sa duree et un sport sans anatomie reste non localise`() {
        val l = ledger(outing("r", NOW - HOUR, "run", 60, rpe = 6.0), outing("k", NOW - HOUR, "kitesurf", 60), outing("vide", NOW - HOUR, "run", 0))
        assertEquals(10 * 0.5, l.of("calf").single().dose.mid, 1e-9)
        assertEquals(10 * 0.5 * 0.5, l.of("thigh_front").single().dose.mid, 1e-9)
        assertEquals(listOf("k" to UnlocatedReason.NO_ANATOMY, "vide" to UnlocatedReason.NO_MEASURE), l.unlocated.map { it.activityId to it.reason })
    }

    @Test fun `l echauffement ne compte pas et le gainage en duree se convertit`() {
        val warm = CoachingFixtures.set("w", "squat", NOW - HOUR, block = com.programmesport.Block.WARMUP)
        val hold = CoachingFixtures.set("p", "plank", NOW - HOUR, rpe = 9.0, reps = null, seconds = 180, block = com.programmesport.Block.CORE)
        val a = session("a", NOW - HOUR, "squat", 0).copy(sets = listOf(warm, hold))
        val l = ledger(a)
        assertTrue(l.of("thigh_front").isEmpty())
        assertEquals(0.5, l.of("abdomen").single().dose.mid, 1e-9)
    }

    @Test fun `les fenetres comptent en jours civils du fuseau`() {
        val paris = java.time.ZoneId.of("Europe/Paris")
        // 23 h 30 UTC le 14 juin = 1 h 30 le 15 juin à Paris.
        val late = session("late", NOW - 12 * HOUR - 30 * 60_000L, "squat", 4, rpe = 9.0)
        val utc = RegionalLoadModel.ledger(listOf(late), ATLAS, NOW, UTC)
        val fr = RegionalLoadModel.ledger(listOf(late), ATLAS, NOW, paris)
        assertEquals(0.0, utc.windowDose("thigh_front", utc.today, utc.today), 0.0)
        assertEquals(4.0, fr.windowDose("thigh_front", fr.today, fr.today), 1e-9)
    }
}
