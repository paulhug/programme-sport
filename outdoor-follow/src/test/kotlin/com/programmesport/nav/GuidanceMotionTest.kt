package com.programmesport.nav

import com.programmesport.outing.OutdoorGuidanceUse
import com.programmesport.outing.OutdoorUse
import com.programmesport.nav.GuidanceMotion.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Jeu synthétique : des mètres le long d'un curseur et des horloges.
 * Aucune coordonnée, aucune réponse de fournisseur, aucune trace réelle.
 */
class GuidanceMotionTest {
    private fun ledger(max: Double = 30.0) = GuidanceMotion(max)

    @Test fun `arret - la duree sans deplacement n'entre pas dans le mouvement`() {
        val m = ledger()
        m.onFix(0, 0.0, onRoute = true, rejoined = false, paused = false)
        var t = 0L
        repeat(15) {
            t += 3_000
            m.onFix(t, 1.0, true, false, false)
        }
        assertEquals(0L, m.movingMs)
        assertEquals(0.0, m.movingM, 0.001)
        assertEquals(Span.STILL, m.span)
        assertNull(m.reading().measuredSpeedMps)
    }

    @Test fun `marche lente - les pas courts s'additionnent puis se comptent`() {
        val m = ledger()
        m.onFix(0, 0.0, true, false, false)
        for (i in 1..10) m.onFix(i * 1_000L, i * 1.2, true, false, false)
        assertEquals(10.8, m.movingM, 0.001)
        assertEquals(9_000L, m.movingMs)
        assertEquals(1.2, m.reading().measuredSpeedMps!!, 0.05)
    }

    @Test fun `coupure courte comptee - coupure longue refusee puis la suite reprend`() {
        val short = ledger()
        short.onFix(0, 100.0, true, false, false)
        short.onFix(12_000, 136.0, true, false, false)
        assertEquals(Span.MEASURED, short.span)
        assertEquals(36.0, short.movingM, 0.001)
        assertEquals(12_000L, short.movingMs)
        assertEquals(0, short.gapCount)

        val atBound = ledger()
        atBound.onFix(0, 0.0, true, false, false)
        atBound.onFix(30_000, 90.0, true, false, false)
        assertEquals(Span.MEASURED, atBound.span)
        assertEquals(90.0, atBound.movingM, 0.001)

        val cut = ledger()
        cut.onFix(0, 100.0, true, false, false)
        cut.onFix(5 * 60_000, 900.0, true, false, false)
        assertEquals(Span.GAP, cut.span)
        assertEquals(0.0, cut.movingM, 0.001)
        assertEquals(0L, cut.movingMs)
        assertEquals(800.0, cut.recoveredUnmeasuredM, 0.001)
        assertEquals(1, cut.gapCount)
        cut.onFix(5 * 60_000 + 3_000, 909.0, true, false, false)
        assertEquals(Span.MEASURED, cut.span)
        assertEquals(9.0, cut.movingM, 0.001)
        assertEquals(3_000L, cut.movingMs)
        assertEquals(800.0, cut.recoveredUnmeasuredM, 0.001)
    }

    @Test fun `saut - au-dessus du plafond, rien n'est mesure`() {
        val m = ledger()
        m.onFix(0, 0.0, true, false, false)
        m.onFix(3_000, 90.0, true, false, false)
        assertEquals(Span.MEASURED, m.span)
        m.onFix(6_000, 191.0, true, false, false)
        assertEquals(Span.JUMP, m.span)
        assertEquals(90.0, m.movingM, 0.001)
        assertEquals(3_000L, m.movingMs)
        assertTrue(m.recoveredUnmeasuredM >= 100.0)
    }

    @Test fun `hors continuite - le retour ne fabrique pas la distance du trou`() {
        val m = ledger()
        m.onFix(0, 0.0, true, false, false)
        m.onFix(3_000, 400.0, true, false, false)
        val before = m.movingM
        m.onFix(6_000, 400.0, onRoute = false, rejoined = false, paused = false)
        m.onFix(9_000, 400.0, false, false, false)
        assertEquals(before, m.movingM, 0.001)
        m.onFix(12_000, 700.0, true, false, false)
        assertEquals(before, m.movingM, 0.001)
        assertTrue(m.recoveredUnmeasuredM >= 300.0)
        m.onFix(15_000, 709.0, true, false, false)
        assertEquals(before + 9.0, m.movingM, 0.001)
    }

    @Test fun `pause - le temps immobile est exclu, la reprise recompte`() {
        val m = ledger()
        m.onFix(0, 0.0, true, false, false)
        m.onFix(3_000, 9.0, true, false, false)
        val moved = m.movingMs
        var t = 3_000L
        repeat(20) {
            t += 3_000
            m.onFix(t, 9.0 + (it % 2), true, false, paused = true)
        }
        assertEquals(moved, m.movingMs)
        assertEquals(9.0, m.movingM, 0.001)
        m.onFix(t + 3_000, 18.0, true, false, paused = false)
        assertEquals(moved + 3_000, m.movingMs)
        assertEquals(18.0, m.movingM, 1.5)
    }

    @Test fun `reprise de processus - l'interruption n'est pas du mouvement`() {
        val m = ledger()
        m.onFix(0, 0.0, true, false, false)
        m.onFix(10_000, 30.0, true, false, false)
        val snapM = m.movingM
        val snapMs = m.movingMs
        val restored = ledger()
        restored.restore(snapMs, snapM, m.recoveredUnmeasuredM, m.gapCount, 30.0, 10_000)
        restored.onFix(10_000 + 5 * 60_000, 830.0, true, false, false)
        assertEquals(snapM, restored.movingM, 0.001)
        assertEquals(snapMs, restored.movingMs)
        assertEquals(1, restored.gapCount)
        assertEquals(800.0, restored.recoveredUnmeasuredM, 0.001)
        restored.onFix(10_000 + 5 * 60_000 + 3_000, 839.0, true, false, false)
        assertEquals(snapM + 9.0, restored.movingM, 0.001)
    }

    @Test fun `arrivee - vitesse mesuree, vitesse prevue, ou inconnue`() {
        val enough = ledger()
        enough.onFix(0, 0.0, true, false, false)
        var along = 0.0
        var t = 0L
        repeat(40) {
            t += 5_000
            along += 15.0
            enough.onFix(t, along, true, false, false)
        }
        assertEquals(600.0, enough.movingM, 0.001)
        val measured = GuidanceMotion.arrival(1_000.0, enough.reading(), plannedSpeedMps = 2.0)
        assertEquals(GuidanceMotion.Source.MEASURED, measured.source)
        assertEquals(333L, measured.seconds)
        assertNull(measured.whyNotFr)

        val cut = ledger()
        cut.onFix(0, 0.0, true, false, false)
        cut.onFix(300_000, 800.0, true, false, false)
        val unknown = OutdoorGuidanceUse.guidanceArrival(2_000.0, cut.reading(), plannedSpeedMps = null)
        assertNull(unknown.seconds)
        assertNull(unknown.source)
        assertTrue(unknown.whyNotFr!!.contains("inconnue"))
        assertTrue(unknown.whyNotFr!!.contains("retrouvés"))
        val planned = OutdoorGuidanceUse.guidanceArrival(2_000.0, cut.reading(), plannedSpeedMps = 2.0)
        assertEquals(GuidanceMotion.Source.PLANNED, planned.source)
        assertEquals(1_000L, planned.seconds)
        assertNull(planned.whyNotFr)
    }
}
