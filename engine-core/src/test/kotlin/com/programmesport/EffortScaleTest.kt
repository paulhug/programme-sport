package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class EffortScaleTest {

    @Test fun `the correspondence the recette asked to explain holds`() {
        assertEquals(10.0, EffortScale.rpeFromRir(0), 0.001)
        assertEquals(9.0, EffortScale.rpeFromRir(1), 0.001)
        assertEquals(8.0, EffortScale.rpeFromRir(2), 0.001)
        assertEquals(7.0, EffortScale.rpeFromRir(3), 0.001)
    }

    @Test fun `a declared effort always wins over a derived one`() {
        // Sinon une valeur déduite pourrait écraser ce que la personne a réellement ressenti.
        assertEquals(6.0, EffortScale.effort(6.0, 0)!!, 0.001)
        assertFalse(EffortScale.isDerived(6.0, 0))
    }

    @Test fun `a set given in RIR alone still informs the engine`() {
        // Le défaut : WorkReference et PrescriptionPlanning lisaient `rpe` seul, donc une
        // série renseignée en RIR ne comptait pour rien.
        assertEquals(8.0, EffortScale.effort(null, 2)!!, 0.001)
        assertTrue(EffortScale.isDerived(null, 2))
    }

    @Test fun `far from failure the equivalence is not proposed`() {
        // Au-delà de quatre répétitions en réserve, « RPE 5 » ne décrit plus une fin de série.
        assertNull(EffortScale.effort(null, 5))
        assertNull(EffortScale.effort(null, 10))
        assertFalse(EffortScale.isDerived(null, 7))
    }

    @Test fun `nothing declared and nothing to derive stays unknown`() {
        assertNull(EffortScale.effort(null, null))
        assertNull(EffortScale.effort(Double.NaN, null))
        assertNull(EffortScale.effort(42.0, null))
    }

    @Test fun `RIR only applies where there are repetitions to leave in reserve`() {
        assertTrue(EffortScale.rirApplies(8))
        assertFalse(EffortScale.rirApplies(null))
        assertFalse(EffortScale.rirApplies(0))
    }

    @Test fun `the reverse conversion stays inside the scale`() {
        assertEquals(0, EffortScale.rirFromRpe(10.0))
        assertEquals(3, EffortScale.rirFromRpe(7.0))
        assertNull(EffortScale.rirFromRpe(-1.0))
        assertNull(EffortScale.rirFromRpe(11.0))
    }

    @Test fun `the explanation covers what the recette listed`() {
        val text = EffortScale.rpeExplanation.joinToString(" ")
        assertTrue(text.contains("10 est un effort maximal"))
        assertTrue(text.contains("RPE 9 ≈ 1 en réserve"))
        assertTrue(text.contains("le RIR n'a pas de sens"))
        assertTrue("Une estimation n'est pas une mesure", text.contains("pas une mesure"))
    }

    @Test fun `the derived label says it is not a declaration`() {
        val label = EffortScale.derivedLabel(2)
        assertTrue(label.contains("8/10"))
        assertTrue(label.contains("Non déclaré"))
    }
}
