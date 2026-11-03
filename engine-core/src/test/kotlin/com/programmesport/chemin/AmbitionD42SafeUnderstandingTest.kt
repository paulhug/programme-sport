package com.programmesport.chemin

import org.junit.Assert.*
import org.junit.Test

class AmbitionD42SafeUnderstandingTest {
    @Test fun apneaDurationsPreserveTheirSourceAndUnits() {
        for ((text, value, unit) in listOf(Triple("une minute", "1", "min"), Triple("1min", "1", "min"),
            Triple("60secondes", "60", "s"), Triple("une minute trente", "90", "s"))) {
            val spec = AmbitionUnderstanding.understand("Je veux tenir $text en apnée encadrée")
            assertEquals(Magnitude(Magnitude.Kind.DURATION, value, unit, text), spec.target)
            assertEquals(Qualification.Disposition.ACCOMPANIED, spec.qualification.disposition)
            assertTrue("composition_respiration.static_dry_apnea" in spec.capacities)
        }
        for (text in listOf("une minute vingt", "une minute trente-cinq", "une minute et demie"))
            assertNull(AmbitionUnderstanding.understand("Tenir $text en apnée encadrée").target)
        val unsafe = AmbitionUnderstanding.understand("Tenir une minute trente en apnée seul dans l'eau")
        assertEquals(Qualification.Disposition.REFUSE, unsafe.qualification.disposition)
        assertNull(unsafe.target)
    }

    @Test fun incompatibleMillisecondUnitDoesNotBecomeNinetySeconds() {
        for ((text, expected) in listOf("une minute trente" to "90", "une minute trente secondes" to "90",
            "une minute trente millisecondes" to null)) {
            val spec = AmbitionUnderstanding.understand("Tenir $text en apnée encadrée")
            assertEquals(text, expected, spec.target?.value)
            if (expected != null) assertEquals("s", spec.target?.unit)
            assertEquals(Qualification.Disposition.ACCOMPANIED, spec.qualification.disposition)
        }
    }

    @Test fun kiteUsesGripEnduranceWithTheExistingGuard() {
        val spec = AmbitionUnderstanding.understand("Je veux apprendre le kitesurf en école cet été")
        assertTrue("muscle.grip_endurance" in spec.capacities)
        assertFalse("muscle.grip_strength" in spec.capacities)
        assertTrue("mechanics.balance" in spec.capacities)
        assertTrue("skill.unmapped:kitesurf" in spec.capacities)
        assertEquals(Qualification.Disposition.ACCOMPANIED, spec.qualification.disposition)
    }
}
