package com.programmesport.chemin

import org.junit.Assert.*
import org.junit.Test

/** D42 contre-épreuves ciblées ; aucun corpus ni oracle aveugle n'est réécrit. */
class AmbitionD42UnderstandingTest {
    private fun read(phrase: String) = AmbitionUnderstanding.understand(phrase)
    private fun duration(text: String, seconds: Int) {
        val phrase = "Je veux tenir $text en apnée encadrée"
        val spec = read(phrase)
        val target = requireNotNull(spec.target) { "Cible absente : $spec" }
        assertEquals(Magnitude.Kind.DURATION, target.kind)
        assertEquals(seconds.toDouble(), target.value.toDouble() * if (target.unit == "min") 60 else 1, 0.0)
        assertEquals(text, target.raw)
        assertEquals(Qualification.Disposition.ACCOMPANIED, spec.qualification.disposition)
        assertTrue(spec.capacities.contains("composition_respiration.static_dry_apnea"))
    }
    @Test fun apneaSpokenMinuteIsExactAndStillSupervised() = duration("une minute", 60)
    @Test fun apneaCompactMinuteAndSecondsAreExact() {
        duration("1min", 60)
        duration("60secondes", 60)
        duration("1 min", 60)
        duration("60 secondes", 60)
    }
    @Test fun apneaSpokenMinuteThirtyIsNinetySecondsWithoutDroppingThirty() = duration("une minute trente", 90)
    @Test fun kiteNeedsGripEnduranceAndKeepsSchoolAndSafety() {
        val spec = read("Je veux apprendre le kitesurf en école cet été")
        assertTrue(spec.capacities.toString(), "muscle.grip_endurance" in spec.capacities)
        assertFalse("muscle.grip_strength" in spec.capacities)
        assertTrue("mechanics.balance" in spec.capacities)
        assertTrue("skill.unmapped:kitesurf" in spec.capacities)
        assertEquals(Qualification.Disposition.ACCOMPANIED, spec.qualification.disposition)
    }
    @Test fun namedRoadDistancesAreExactAndKeepTheNamedQuote() {
        for ((name,km) in listOf("5k" to "5", "10k" to "10", "semi-marathon" to "21.0975", "marathon" to "42.195")) {
            val spec = read("Je veux finir un $name")
            val target = requireNotNull(spec.target) { "Cible absente : $spec" }
            assertEquals(name, target.raw)
            assertEquals(Magnitude.Kind.DISTANCE, target.kind)
            assertEquals("km",target.unit)
            assertEquals(km,target.value)
            assertTrue("run" in spec.disciplines)
        }
    }
    @Test fun exactNumericRoadDistancesAreRecognizedWithoutRounding() {
        for ((text,km,arch) in listOf(Triple("5 km","5","road_5k"),Triple("10 km","10","road_10k"),Triple("21,1 km","21.1","road_half"),Triple("42,195 km","42.195","road_marathon"),Triple("21.1 km","21.1","road_half"),Triple("42.195 km","42.195","road_marathon"))) {
            val spec=read("Je veux finir $text sur route")
            assertEquals(text,spec.target?.raw)
            assertEquals(km,spec.target?.value)
            assertTrue("$text : ${spec.archetypes}",arch in spec.archetypes)
        }
    }
    @Test fun explicitDistancesAndRaceTimeAreNeverReplacedByNamedDefaults() {
        assertEquals("42",read("Finir un marathon de 42 km").target?.value)
        assertEquals("21.0975",read("Finir un semi de 21 km").target?.value)
        val timed=read("Courir un marathon en 3 h 15")
        assertEquals(Magnitude.Kind.TIME,timed.target?.kind)
        assertEquals("3:15:00",timed.target?.value)
        assertEquals("42.195",timed.magnitudes.single { it.kind == Magnitude.Kind.DISTANCE }.value)
    }
    @Test fun aSpokenTargetNeverWeakensTheApneaSafetyGuard() {
        val unsafe=read("Je veux tenir une minute trente en apnée seul dans l'eau")
        assertEquals(Qualification.Disposition.REFUSE,unsafe.qualification.disposition)
        assertNull(unsafe.target)
    }
    @Test fun namedRoadAndSpokenDurationNormalizationNeverLeaksIntoOtherMeanings() {
        for (phrase in listOf("Finir un marathon de natation", "Finir un marathon de danse", "Finir un marathon de films", "Préparer un semi-remorque")) {
            assertFalse("$phrase : ${read(phrase).magnitudes}", read(phrase).magnitudes.any { it.kind == Magnitude.Kind.DISTANCE })
        }
        for (text in listOf("une minute vingt", "une minute trente-cinq", "une minute et demie")) {
            assertNull(text,read("Tenir $text en apnée encadrée").target)
        }
    }
    @Test fun aNamedFormatCannotReplaceAnExplicitUnrecognizedDistance() {
        assertNull(read("Finir un marathon de 30 miles").target)
        assertNull(read("Finir un semi de 25 unités").target)
    }
    @Test fun unknownDurationsAndUnnamedEventsDoNotInventTargets() {
        assertNull(read("Je veux tenir longtemps en apnée encadrée").target)
        assertNull(read("Je veux finir une course sur route").target)
        assertFalse(read("Courir 21,2 km sur route").magnitudes.any { it.value == "21.1" })
    }
}

